// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media
//
// D-694 (LLM Integration): scores existing word forms as the next word after a context. The model never writes a word here,
// it only says how well each of the given forms fits. Free of JNI, so that the desktop test set runs against the same code.

#pragma once

#include <functional>
#include <string>
#include <vector>

#include "llama.h"

enum class ScoreStatus {
    OK = 0,
    // The abort check said stop. The part of the context that was already read stays usable.
    ABORTED = 1,
    FAILED = 2
};

// D-673 (Proofread Panel): another word at one place of a sentence. The place is given in bytes.
struct SentenceVariant {
    size_t start;
    size_t length;
    std::string word;
};

class FormScorer {
public:
    // Limits of one context: the forms share one batch, every form needs a sequence of its own.
    static constexpr int MAX_SEQUENCES = 40;
    static constexpr int MAX_OUTPUTS = 40;

    // [cached] are the tokens that sequence 0 of [context] holds; shared with every other user of that sequence.
    void attach(llama_context * context, const llama_vocab * vocabulary, std::vector<llama_token> * cached);

    void detach();

    // Scores every form as the next word after [text]: the log probability of the whole form including the end of the word.
    // [shouldAbort] is asked before every decode; the caller also installs it as the abort callback of the context.
    ScoreStatus score(const std::string & text, const std::vector<std::string> & forms,
        const std::function<bool()> & shouldAbort, std::vector<float> & scores);

    // D-673: tells for every variant how much more likely the whole sentence is with it than as written, as a difference of log
    // probabilities. The sentence follows [before], which ends without a space. A variant that is worse by more than [hopeless]
    // after the text up to its own end gets -infinity, just as all but the [best] ones of one place and those that fall behind right
    // after it.
    ScoreStatus scoreSentence(const std::string & before, const std::string & sentence, const std::vector<SentenceVariant> & variants,
        float hopeless, int best, const std::function<bool()> & shouldAbort, std::vector<float> & leads);

private:
    struct Path;

    double logSum(const float * row) const;
    ScoreStatus readSentence(const std::vector<llama_token> & tokens, size_t from, std::vector<Path> & paths, std::vector<double> & written,
        llama_batch_ext * batch, const std::function<bool()> & shouldAbort);
    ScoreStatus readPaths(std::vector<Path *> & paths, bool isTail, llama_batch_ext * batch, const std::function<bool()> & shouldAbort);

    std::vector<llama_token> tokenize(const std::string & text) const;
    ScoreStatus decode(llama_batch_ext * batch, const std::function<bool()> & shouldAbort);
    ScoreStatus sync(const std::string & text, llama_batch_ext * batch, const std::function<bool()> & shouldAbort);
    ScoreStatus scoreForms(const std::vector<std::string> & forms, llama_batch_ext * batch,
        const std::function<bool()> & shouldAbort, std::vector<float> & scores);
    void rowStats(const float * row, double & logSum, double & boundary) const;

    llama_context * ctx = nullptr;
    const llama_vocab * vocab = nullptr;
    std::vector<llama_token> * resident = nullptr;
    int vocabSize = 0;
    // One entry per token: 1 if it starts a new word, i.e. ends the word before it.
    std::vector<char> startsWord;
    // The logits after the last token of the context.
    std::vector<float> root;
};
