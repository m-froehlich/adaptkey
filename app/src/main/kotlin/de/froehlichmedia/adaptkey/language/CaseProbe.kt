// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

/**
 * D-694 (LLM Integration): the words of one language with which the mini-LLM is asked for the case of the next word. Their
 * forms are compared as the next word; what fits them fits every other word in the same place. The forms themselves come
 * from the dictionary.
 *
 * @property nouns common nouns, at least one per gender. The first one of a gender decides for the nouns of that gender; all
 *           of them together decide where its forms look alike, e.g. "Kunde" between nominative and accusative.
 * @property adjective a common adjective whose declined forms are all distinct
 * @property compoundLinks how the first part of a compound noun may differ from a word of its own, see
 *           [de.froehlichmedia.adaptkey.dictionary.WordFamilies]. Empty if unknown nouns keep their form.
 * @property keepsOtherForms D-698: true for languages with many cases, in which the model errs too often to offer only one form.
 *           The fitting form of a noun is then placed before the others instead of replacing them, and only while typing.
 */
data class CaseProbe(
    val nouns: List<String>,
    val adjective: String,
    val compoundLinks: List<Pair<String, String>> = emptyList(),
    val keepsOtherForms: Boolean = false
)
