// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

#include "form-scorer.h"

#include <algorithm>
#include <cmath>
#include <map>
#include <utility>

namespace {

// The context is read in small steps. After an abort the finished steps stay, so the next question continues from there.
constexpr size_t SYNC_STEP = 32;

// A longer context is cut at multiples of WINDOW_STEP. The start therefore stays put for many words, and only the new tokens
// have to be read; a window that slides along with every word would be read anew each time.
constexpr size_t WINDOW_MAX = 128;
constexpr size_t WINDOW_STEP = 64;

// Entries this far below the maximum cannot contribute measurably, and the exponential function is the expensive part.
constexpr float NEGLIGIBLE = 20.0f;

// True when a piece ends the previous word: anything that does not start with a letter.
bool startsNewWord(const std::string & piece) {
    if (piece.empty()) {
        return false;
    }
    const auto a = (unsigned char) piece[0];
    if (a < 0x80) {
        return !((a >= 'a' && a <= 'z') || (a >= 'A' && a <= 'Z'));
    }
    // U+0080..U+00BF and the general punctuation block (quotes, dashes, ellipsis) are no letters.
    const auto b = (unsigned char) (piece.size() > 1 ? piece[1] : 0);
    return a == 0xC2 || (a == 0xE2 && (b == 0x80 || b == 0x81));
}

struct Node {
    llama_token token;
    int parent;
    int depth;
    std::vector<int> sequences;
    double edge = 0;
    double boundary = 0;
    int batchIndex = -1;
};

bool addToken(llama_batch_ext * batch, llama_token token, llama_seq_id sequence, llama_pos position, int32_t & index) {
    index = llama_batch_ext_add_token(batch, sequence, token);
    return index >= 0 && llama_batch_ext_set_pos(batch, index, &position);
}

}  // namespace

void FormScorer::attach(llama_context * context, const llama_vocab * vocabulary, std::vector<llama_token> * cached) {
    ctx = context;
    vocab = vocabulary;
    resident = cached;
    vocabSize = llama_vocab_n_tokens(vocab);
    startsWord.assign((size_t) vocabSize, 0);
    std::vector<char> buffer(512);
    for (int t = 0; t < vocabSize; t++) {
        const int n = llama_token_to_piece(vocab, t, buffer.data(), (int) buffer.size(), 0, false);
        startsWord[t] = n > 0 && startsNewWord(std::string(buffer.data(), (size_t) n)) ? 1 : 0;
    }
}

void FormScorer::detach() {
    ctx = nullptr;
    vocab = nullptr;
    resident = nullptr;
    vocabSize = 0;
    startsWord = std::vector<char>();
    root = std::vector<float>();
}

std::vector<llama_token> FormScorer::tokenize(const std::string & text) const {
    std::vector<llama_token> tokens(text.size() + 8);
    const int n = llama_tokenize(vocab, text.data(), (int) text.size(), tokens.data(), (int) tokens.size(), false, false);
    tokens.resize(n > 0 ? (size_t) n : 0);
    return tokens;
}

ScoreStatus FormScorer::decode(llama_batch_ext * batch, const std::function<bool()> & shouldAbort) {
    if (shouldAbort()) {
        return ScoreStatus::ABORTED;
    }
    if (llama_process(ctx, LLAMA_PROCESS_TYPE_DECODE, batch) == 0) {
        return ScoreStatus::OK;
    }
    return shouldAbort() ? ScoreStatus::ABORTED : ScoreStatus::FAILED;
}

// Brings sequence 0 to [text] and keeps the logits after its last token.
ScoreStatus FormScorer::sync(const std::string & text, llama_batch_ext * batch, const std::function<bool()> & shouldAbort) {
    std::vector<llama_token> tokens = tokenize(text);
    if (tokens.empty()) {
        return ScoreStatus::FAILED;
    }
    if (tokens.size() > WINDOW_MAX) {
        const size_t cut = (tokens.size() - WINDOW_MAX + WINDOW_STEP - 1) / WINDOW_STEP * WINDOW_STEP;
        tokens.erase(tokens.begin(), tokens.begin() + (long) cut);
    }
    size_t at = 0;
    while (at < resident->size() && at < tokens.size() && (*resident)[at] == tokens[at]) {
        at++;
    }
    // At least one token has to be decoded to obtain the logits.
    at = std::min(at, tokens.size() - 1);
    if (!llama_memory_seq_rm(llama_get_memory(ctx), 0, (llama_pos) at, -1)) {
        return ScoreStatus::FAILED;
    }
    resident->resize(at);
    while (at < tokens.size()) {
        llama_batch_ext_clear(batch);
        const size_t end = std::min(tokens.size(), at + SYNC_STEP);
        int32_t last = -1;
        for (size_t i = at; i < end; i++) {
            if (!addToken(batch, tokens[i], 0, (llama_pos) i, last)) {
                return ScoreStatus::FAILED;
            }
        }
        if (end == tokens.size() && !llama_batch_ext_set_output_logits(batch, last, true)) {
            return ScoreStatus::FAILED;
        }
        const ScoreStatus status = decode(batch, shouldAbort);
        if (status != ScoreStatus::OK) {
            llama_memory_seq_rm(llama_get_memory(ctx), 0, (llama_pos) at, -1);
            return status;
        }
        if (end == tokens.size()) {
            const float * row = llama_get_logits_ith(ctx, last);
            if (row == nullptr) {
                llama_memory_seq_rm(llama_get_memory(ctx), 0, (llama_pos) at, -1);
                return ScoreStatus::FAILED;
            }
            root.assign(row, row + vocabSize);
        }
        resident->insert(resident->end(), tokens.begin() + (long) at, tokens.begin() + (long) end);
        at = end;
    }
    return ScoreStatus::OK;
}

// log(sum(exp(row))) and the log probability that a new word starts.
void FormScorer::rowStats(const float * row, double & logSum, double & boundary) const {
    const float max = *std::max_element(row, row + vocabSize);
    double sum = 0;
    double ends = 0;
    for (int t = 0; t < vocabSize; t++) {
        if (row[t] > max - NEGLIGIBLE) {
            const double e = std::exp(row[t] - max);
            sum += e;
            ends += startsWord[t] ? e : 0;
        }
    }
    logSum = max + std::log(sum);
    boundary = std::log(std::max(ends / sum, 1e-9));
}

// All forms share one token trie: a common beginning is decoded once.
ScoreStatus FormScorer::scoreForms(const std::vector<std::string> & forms, llama_batch_ext * batch,
    const std::function<bool()> & shouldAbort, std::vector<float> & scores) {
    std::vector<Node> nodes;
    std::vector<int> leaf(forms.size(), -1);
    std::map<std::pair<int, llama_token>, int> index;
    std::map<std::string, size_t> known;
    int sequences = 0;
    for (size_t f = 0; f < forms.size(); f++) {
        const auto same = known.emplace(forms[f], f);
        if (!same.second) {
            leaf[f] = leaf[same.first->second];
            continue;
        }
        const std::vector<llama_token> tokens = forms[f].empty() ? std::vector<llama_token>() : tokenize(" " + forms[f]);
        const int sequence = ++sequences;
        if (tokens.empty() || sequence >= MAX_SEQUENCES) {
            return ScoreStatus::FAILED;
        }
        int parent = -1;
        int depth = 0;
        for (const llama_token token : tokens) {
            const auto found = index.emplace(std::make_pair(parent, token), (int) nodes.size());
            if (found.second) {
                nodes.push_back({token, parent, depth, {}});
            }
            parent = found.first->second;
            nodes[parent].sequences.push_back(sequence);
            depth++;
        }
        leaf[f] = parent;
    }

    std::vector<int> order(nodes.size());
    std::vector<std::vector<int>> children(nodes.size());
    double rootSum = 0;
    double unused = 0;
    rowStats(root.data(), rootSum, unused);
    for (size_t i = 0; i < nodes.size(); i++) {
        order[i] = (int) i;
        if (nodes[i].parent < 0) {
            nodes[i].edge = root[nodes[i].token] - rootSum;
        } else {
            children[nodes[i].parent].push_back((int) i);
        }
    }
    std::stable_sort(order.begin(), order.end(), [&](int a, int b) { return nodes[a].depth < nodes[b].depth; });

    llama_memory_t memory = llama_get_memory(ctx);
    for (int s = 1; s <= sequences; s++) {
        llama_memory_seq_cp(memory, 0, s, -1, -1);
    }
    ScoreStatus status = ScoreStatus::OK;
    for (size_t begin = 0; status == ScoreStatus::OK && begin < order.size(); begin += (size_t) MAX_OUTPUTS) {
        const size_t end = std::min(order.size(), begin + (size_t) MAX_OUTPUTS);
        llama_batch_ext_clear(batch);
        bool ok = true;
        for (size_t i = begin; ok && i < end; i++) {
            Node & node = nodes[order[i]];
            ok = addToken(batch, node.token, node.sequences[0], (llama_pos) (resident->size() + (size_t) node.depth), node.batchIndex);
            for (size_t s = 1; ok && s < node.sequences.size(); s++) {
                ok = llama_batch_ext_add_seq(batch, node.batchIndex, node.sequences[s]);
            }
            ok = ok && llama_batch_ext_set_output_logits(batch, node.batchIndex, true);
        }
        status = ok ? decode(batch, shouldAbort) : ScoreStatus::FAILED;
        for (size_t i = begin; status == ScoreStatus::OK && i < end; i++) {
            Node & node = nodes[order[i]];
            const float * row = llama_get_logits_ith(ctx, node.batchIndex);
            if (row == nullptr) {
                status = ScoreStatus::FAILED;
                break;
            }
            double logSum = 0;
            rowStats(row, logSum, node.boundary);
            for (const int child : children[order[i]]) {
                nodes[child].edge = row[nodes[child].token] - logSum;
            }
        }
    }
    for (int s = 1; s <= sequences; s++) {
        llama_memory_seq_rm(memory, s, -1, -1);
    }
    if (status != ScoreStatus::OK) {
        return status;
    }
    for (const int end : leaf) {
        double total = nodes[end].boundary;
        for (int n = end; n >= 0; n = nodes[n].parent) {
            total += nodes[n].edge;
        }
        scores.push_back((float) total);
    }
    return ScoreStatus::OK;
}

ScoreStatus FormScorer::score(const std::string & text, const std::vector<std::string> & forms,
    const std::function<bool()> & shouldAbort, std::vector<float> & scores) {
    scores.clear();
    if (ctx == nullptr || forms.empty()) {
        return ScoreStatus::FAILED;
    }
    llama_batch_ext * batch = llama_batch_ext_init(ctx);
    if (batch == nullptr) {
        return ScoreStatus::FAILED;
    }
    ScoreStatus status = sync(text, batch, shouldAbort);
    if (status == ScoreStatus::OK) {
        status = scoreForms(forms, batch, shouldAbort, scores);
    }
    llama_batch_ext_free(batch);
    if (status != ScoreStatus::OK) {
        scores.clear();
    }
    return status;
}
