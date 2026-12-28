// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media
//
// D-673 (Proofread Panel): compares a sentence with variants of itself. The sentence is read once; that tells the probability of its
// own words and of the first token of every variant. Only what is still promising after that is read further, many variants at once.

#include "form-scorer.h"

#include <algorithm>
#include <cmath>
#include <limits>
#include <map>

namespace {

constexpr float DROPPED = -std::numeric_limits<float>::infinity();

// Context and sentence together. The rest of the 512 cells holds the variants of one batch.
constexpr size_t SENTENCE_MAX = 256;
constexpr size_t CUT_STEP = 64;

constexpr size_t BATCH_TOKENS = 128;
constexpr size_t SENTENCE_STEP = 32;

// So many tokens after the changed word are compared at most. Most variants are out after the first few already: only those that are
// not far behind by then are read on. Dropping all that are behind at all would lose some that win in the end.
constexpr size_t TAIL_MAX = 24;
constexpr size_t TAIL_FIRST = 2;
constexpr double TAIL_SLACK = 4;

constexpr float NEGLIGIBLE = 20.0f;

bool addToken(llama_batch_ext * batch, llama_token token, llama_seq_id sequence, llama_pos position, bool needsLogits, int32_t & index) {
    index = llama_batch_ext_add_token(batch, sequence, token);
    return index >= 0 && llama_batch_ext_set_pos(batch, index, &position) && (!needsLogits || llama_batch_ext_set_output_logits(batch, index, true));
}

}  // namespace

// The tokens of the sentence with one variant in it.
struct FormScorer::Path {
    std::vector<llama_token> tokens;
    size_t variant = 0;
    // The first token that differs from the sentence, the end of the changed part, and the end of what is compared.
    size_t first = 0;
    size_t changedEnd = 0;
    size_t end = 0;
    // The log probability of the changed part, and of the tail up to [end]. Without a changed part, the sentence as written already
    // tells the first token of the tail.
    double changed = 0;
    double tail = 0;
    double tailStart = 0;
    // The same for the sentence as written.
    double writtenChanged = 0;
    double writtenTail = 0;
};

double FormScorer::logSum(const float * row) const {
    const float max = *std::max_element(row, row + vocabSize);
    double sum = 0;
    for (int t = 0; t < vocabSize; t++) {
        if (row[t] > max - NEGLIGIBLE) {
            sum += std::exp(row[t] - max);
        }
    }
    return max + std::log(sum);
}

// Reads [tokens] into sequence 0. [written] receives the log probability of every token after [from], the paths the one of their
// first differing token.
ScoreStatus FormScorer::readSentence(const std::vector<llama_token> & tokens, size_t from, std::vector<Path> & paths,
    std::vector<double> & written, llama_batch_ext * batch, const std::function<bool()> & shouldAbort) {
    size_t at = 0;
    while (at < resident->size() && at < tokens.size() && (*resident)[at] == tokens[at]) {
        at++;
    }
    at = std::min(at, from);
    llama_memory_t memory = llama_get_memory(ctx);
    if (!llama_memory_seq_rm(memory, 0, (llama_pos) at, -1)) {
        return ScoreStatus::FAILED;
    }
    resident->resize(at);
    while (at < tokens.size()) {
        const size_t end = std::min(tokens.size(), at + SENTENCE_STEP);
        std::vector<int32_t> index(end - at, -1);
        llama_batch_ext_clear(batch);
        for (size_t i = at; i < end; i++) {
            if (!addToken(batch, tokens[i], 0, (llama_pos) i, i >= from, index[i - at])) {
                return ScoreStatus::FAILED;
            }
        }
        ScoreStatus status = decode(batch, shouldAbort);
        for (size_t i = std::max(at, from); status == ScoreStatus::OK && i < end; i++) {
            const float * row = llama_get_logits_ith(ctx, index[i - at]);
            if (row == nullptr) {
                status = ScoreStatus::FAILED;
                break;
            }
            const double sum = logSum(row);
            if (i + 1 < tokens.size()) {
                written[i + 1] = row[tokens[i + 1]] - sum;
            }
            for (Path & path : paths) {
                if (path.first == i + 1 && path.first < path.end) {
                    (path.first < path.changedEnd ? path.changed : path.tailStart) += row[path.tokens[path.first]] - sum;
                }
            }
        }
        if (status != ScoreStatus::OK) {
            llama_memory_seq_rm(memory, 0, (llama_pos) at, -1);
            return status;
        }
        resident->insert(resident->end(), tokens.begin() + (long) at, tokens.begin() + (long) end);
        at = end;
    }
    return ScoreStatus::OK;
}

// Adds the rest of the changed part or, with [isTail], of the tail to every path. The first differing token is known already.
ScoreStatus FormScorer::readPaths(std::vector<Path *> & paths, bool isTail, llama_batch_ext * batch,
    const std::function<bool()> & shouldAbort) {
    struct Output {
        Path * path;
        size_t next;
        int32_t index;
    };
    llama_memory_t memory = llama_get_memory(ctx);
    size_t at = 0;
    while (at < paths.size()) {
        llama_batch_ext_clear(batch);
        std::vector<Output> outputs;
        size_t used = 0;
        int sequence = 0;
        bool ok = true;
        for (; ok && at < paths.size(); at++) {
            Path & path = *paths[at];
            const size_t begin = isTail ? std::max(path.changedEnd, path.first + 1) : path.first + 1;
            const size_t end = isTail ? path.end : path.changedEnd;
            if (begin >= end) {
                continue;
            }
            const size_t count = end - 1 - path.first;
            if (count > BATCH_TOKENS || end - begin > (size_t) MAX_OUTPUTS) {
                return ScoreStatus::FAILED;
            }
            if (sequence + 1 >= MAX_SEQUENCES || used + count > BATCH_TOKENS || outputs.size() + end - begin > (size_t) MAX_OUTPUTS) {
                break;
            }
            sequence++;
            used += count;
            llama_memory_seq_cp(memory, 0, sequence, 0, (llama_pos) path.first);
            for (size_t i = path.first; ok && i + 1 < end; i++) {
                const bool needsLogits = i + 1 >= begin;
                int32_t index = -1;
                ok = addToken(batch, path.tokens[i], sequence, (llama_pos) i, needsLogits, index);
                if (needsLogits) {
                    outputs.push_back({&path, i + 1, index});
                }
            }
        }
        ScoreStatus status = !ok ? ScoreStatus::FAILED : outputs.empty() ? ScoreStatus::OK : decode(batch, shouldAbort);
        for (size_t i = 0; status == ScoreStatus::OK && i < outputs.size(); i++) {
            const float * row = llama_get_logits_ith(ctx, outputs[i].index);
            if (row == nullptr) {
                status = ScoreStatus::FAILED;
                break;
            }
            (isTail ? outputs[i].path->tail : outputs[i].path->changed) += row[outputs[i].path->tokens[outputs[i].next]] - logSum(row);
        }
        for (int s = 1; s <= sequence; s++) {
            llama_memory_seq_rm(memory, s, -1, -1);
        }
        if (status != ScoreStatus::OK) {
            return status;
        }
    }
    return ScoreStatus::OK;
}

ScoreStatus FormScorer::scoreSentence(const std::string & before, const std::string & sentence, const std::vector<SentenceVariant> & variants,
    float hopeless, int best, const std::function<bool()> & shouldAbort, std::vector<float> & leads) {
    leads.clear();
    if (ctx == nullptr || before.empty() || sentence.empty()) {
        return ScoreStatus::FAILED;
    }
    // The line break tells the model that the last word is complete.
    const std::string head = before + " ";
    std::vector<llama_token> tokens = tokenize(head + sentence + "\n");
    const std::vector<llama_token> context = tokenize(before);
    size_t from = 0;
    while (from < context.size() && from < tokens.size() && context[from] == tokens[from]) {
        from++;
    }
    const size_t cut = tokens.size() > SENTENCE_MAX ? (tokens.size() - SENTENCE_MAX + CUT_STEP - 1) / CUT_STEP * CUT_STEP : 0;
    if (from < cut + 1) {
        return ScoreStatus::FAILED;
    }
    tokens.erase(tokens.begin(), tokens.begin() + (long) cut);
    from -= cut + 1;

    std::vector<Path> paths;
    for (size_t v = 0; v < variants.size(); v++) {
        const SentenceVariant & variant = variants[v];
        if (variant.start + variant.length > sentence.size()) {
            return ScoreStatus::FAILED;
        }
        Path path;
        path.variant = v;
        path.tokens = tokenize(head + sentence.substr(0, variant.start) + variant.word + sentence.substr(variant.start + variant.length) + "\n");
        if (path.tokens.size() <= cut) {
            return ScoreStatus::FAILED;
        }
        path.tokens.erase(path.tokens.begin(), path.tokens.begin() + (long) cut);
        const size_t shorter = std::min(path.tokens.size(), tokens.size());
        while (path.first < shorter && path.tokens[path.first] == tokens[path.first]) {
            path.first++;
        }
        size_t same = 0;
        while (same < shorter - path.first && path.tokens[path.tokens.size() - 1 - same] == tokens[tokens.size() - 1 - same]) {
            same++;
        }
        if (path.first <= from) {
            return ScoreStatus::FAILED;
        }
        path.changedEnd = path.tokens.size() - same;
        path.end = path.changedEnd + std::min(same, TAIL_FIRST);
        paths.push_back(std::move(path));
    }

    llama_batch_ext * batch = llama_batch_ext_init(ctx);
    if (batch == nullptr) {
        return ScoreStatus::FAILED;
    }
    std::vector<double> written(tokens.size(), 0);
    std::vector<Path *> open;
    const auto changedLead = [](const Path * path) { return path->changed - path->writtenChanged; };
    const auto lead = [](const Path * path) { return path->changed + path->tail - path->writtenChanged - path->writtenTail; };
    // Compares the tail of all open paths up to their [end].
    const auto compareTails = [&]() {
        for (Path * path : open) {
            const size_t begin = path->changedEnd + tokens.size() - path->tokens.size();
            path->tail = path->tailStart;
            path->writtenTail = 0;
            for (size_t i = begin; i < begin + path->end - path->changedEnd; i++) {
                path->writtenTail += written[i];
            }
        }
        return readPaths(open, true, batch, shouldAbort);
    };

    ScoreStatus status = readSentence(tokens, from, paths, written, batch, shouldAbort);
    if (status == ScoreStatus::OK) {
        for (Path & path : paths) {
            for (size_t i = path.first; i < path.changedEnd + tokens.size() - path.tokens.size(); i++) {
                path.writtenChanged += written[i];
            }
            if (changedLead(&path) >= -hopeless) {
                open.push_back(&path);
            }
        }
        status = readPaths(open, false, batch, shouldAbort);
    }
    if (status == ScoreStatus::OK) {
        std::stable_sort(open.begin(), open.end(), [&](const Path * a, const Path * b) { return changedLead(a) > changedLead(b); });
        std::map<size_t, int> taken;
        open.erase(std::remove_if(open.begin(), open.end(), [&](const Path * path) {
            return changedLead(path) < -hopeless || taken[variants[path->variant].start]++ >= best;
        }), open.end());
        status = compareTails();
    }
    if (status == ScoreStatus::OK) {
        open.erase(std::remove_if(open.begin(), open.end(), [&](const Path * path) { return lead(path) < -TAIL_SLACK; }), open.end());
        for (Path * path : open) {
            path->end = std::min(path->tokens.size(), path->changedEnd + TAIL_MAX);
        }
        status = compareTails();
    }
    llama_batch_ext_free(batch);
    if (status != ScoreStatus::OK) {
        return status;
    }
    leads.assign(variants.size(), DROPPED);
    for (const Path * path : open) {
        leads[path->variant] = (float) lead(path);
    }
    return ScoreStatus::OK;
}
