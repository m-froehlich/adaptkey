# SPDX-License-Identifier: GPL-3.0-or-later
# The D-654 round-9 service + policy change: the genitive CASE KEYS move to LanguageRules
# (per-language data - GermanRules carries the determiner/preposition inventory; the default is
# empty; the service reads the ACTIVE language's keys). The policy keeps the collapse mechanic.
# CRLF-preserving, exact-marker splices.
import io

# ---- the service: the keys from LanguageRules ----
p = r'app\src\main\kotlin\de\froehlichmedia\adaptkey\AdaptKeyService.kt'
with io.open(p, 'r', encoding='utf-8', newline='') as fh:
    text = fh.read()
nl = '\r\n' if '\r\n' in text else '\n'

old1 = (
    '        val candidates = if (' + nl +
    '            composing.isNotEmpty() && GenitivePromotion.determinerIsGenitive(' + nl +
    '                tokenContextBefore.trimEnd().substringAfterLast(\' \', "")' + nl +
    '            )' + nl +
    '        ) {' + nl
)
new1 = (
    '        val candidates = if (' + nl +
    '            composing.isNotEmpty() && GenitivePromotion.determinerIsGenitive(' + nl +
    '                tokenContextBefore.trimEnd().substringAfterLast(\' \', ""), genitiveCaseKeys' + nl +
    '            )' + nl +
    '        ) {' + nl
)
assert text.count(old1) == 1, ('refresh det', text.count(old1))
text = text.replace(old1, new1)

old2 = (
    '        val collapsedContinuations = if (' + nl +
    '            previous != null && GenitivePromotion.determinerIsGenitive(previous)' + nl +
    '        ) {' + nl
)
new2 = (
    '        val collapsedContinuations = if (' + nl +
    '            previous != null && GenitivePromotion.determinerIsGenitive(previous, genitiveCaseKeys)' + nl +
    '        ) {' + nl
)
assert text.count(old2) == 1, ('word-end det', text.count(old2))
text = text.replace(old2, new2)

# ---- the genitiveCaseKeys field beside the other cached per-refresh values ----
anchor_old = '    private var tokenContextBefore = ""'
anchor_new = (
    '    private var tokenContextBefore = ""' + nl +
    '    // D-654 round 9: the ACTIVE language\'s genitive case keys (the LanguageRules seam -' + nl +
    '    // per-language data, never hardcoded), cached at the language switch and read by the' + nl +
    '    // genitive-pair collapse in both bars.' + nl +
    '    private var genitiveCaseKeys: Set<String> = emptySet()' + nl
)
assert text.count(anchor_old) == 1, ('field anchor', text.count(anchor_old))
text = text.replace(anchor_old, anchor_new)

with io.open(p, 'w', encoding='utf-8', newline='') as fh:
    fh.write(text)
print('service keys ok')

# ---- the policy: the determiner check takes the keys as a parameter ----
p2 = r'app\src\main\kotlin\de\froehlichmedia\adaptkey\prediction\GenitivePromotion.kt'
with io.open(p2, 'r', encoding='utf-8', newline='') as fh:
    t2 = fh.read()

old3 = (
    '    /**' + nl +
    '     * The masculine/neuter genitive determiners whose following noun slot unambiguously takes the' + nl +
    '     * genitive-singular form. The feminine genitive ("der Kunst") inflects the DETERMINER, not the' + nl +
    '     * noun, and the plural genitive ("der Monate") is introduced by "der" - neither is in scope.' + nl +
    '     */' + nl +
    '    val GENITIVE_DETERMINERS = setOf("des", "eines")' + nl +
    '    ' + nl
)
new3 = ''
assert t2.count(old3) == 1, ('policy set', t2.count(old3))
t2 = t2.replace(old3, new3)

old4 = (
    '    /** True when [determiner] (the token before the slot, case-insensitive) demands the genitive. */' + nl +
    '    fun determinerIsGenitive(determiner: String): Boolean {' + nl +
    '        return determiner.lowercase() in GENITIVE_DETERMINERS' + nl +
    '    }' + nl
)
new4 = (
    '    /**' + nl +
    '     * True when [determiner] (the token before the slot, case-insensitive) is one of the ACTIVE' + nl +
    '     * language\'s genitive case keys ([keys] - the LanguageRules seam\'s per-language inventory;' + nl +
    '     * the caller reads [de.froehlichmedia.adaptkey.language.LanguageRules.genitiveCaseKeys]).' + nl +
    '     * The keys are DATA, never hardcoded - the user\'s round-9 objection: the constructions' + nl +
    '     * committing a case are per-language and open-ended (determiners, possessives, genitive' + nl +
    '     * prepositions), and the inventory grows as language-pack data.' + nl +
    '     */' + nl +
    '    fun determinerIsGenitive(determiner: String, keys: Set<String>): Boolean {' + nl +
    '        return determiner.lowercase() in keys' + nl +
    '    }' + nl
)
assert t2.count(old4) == 1, ('policy fun', t2.count(old4))
t2 = t2.replace(old4, new4)

# ---- the policy KDoc: the keys live in LanguageRules ----
old5 = (
    ' * The dictionary answers the question deterministically: the completions already carry BOTH forms' + nl +
    ' * of a noun (the base "Kanzler" and the dict\'s own genitive entry "Kanzlers" with its lemma link' + nl +
    ' * back to the base), and the determiner before the fragment ("des", "eines") demands the genitive.'
)
new5 = (
    ' * The dictionary answers the question deterministically: the completions already carry BOTH forms' + nl +
    ' * of a noun (the base "Kanzler" and the dict\'s own genitive entry "Kanzlers" with its lemma link' + nl +
    ' * back to the base), and the determiner before the fragment demands the genitive - the ACTIVE' + nl +
    ' * language\'s own case keys ([de.froehlichmedia.adaptkey.language.LanguageRules.genitiveCaseKeys],' + nl +
    ' * per-language data: the German inventory carries the determiner/possessive family and the' + nl +
    ' * genitive prepositions).'
)
assert t2.count(old5) == 1, ('policy kdoc', t2.count(old5))
t2 = t2.replace(old5, new5)

old6 = (
    ' * The suffix+lemma double check is what keeps the plural forms out: "Kanzel"+"s" is "Kanzels",' + nl +
    ' * not the delivered "Kanzeln" (the plural, lemma "Kanzel") - the plural never collapses after' + nl +
    ' * "des" (its genitive is "der Kanzeln"). "Monate" (lemma "Monat") fails the same way. Pure,' + nl +
    ' * Android-free, deterministic - the ranking mechanic runs at tier-1 speed (no LLM, no decode).'
)
new6 = (
    ' * The suffix+lemma double check is what keeps the plural forms out: "Kanzel"+"s" is "Kanzels",' + nl +
    ' * not the delivered "Kanzeln" (the plural, lemma "Kanzel") - the plural never collapses after' + nl +
    ' * a genitive determiner (its genitive is "der Kanzeln"). "Monate" (lemma "Monat") fails the same' + nl +
    ' * way. Pure, Android-free, deterministic - the ranking mechanic runs at tier-1 speed (no LLM, no' + nl +
    ' * decode), with the case keys as per-language data at the LanguageRules seam.'
)
assert t2.count(old6) == 1, ('policy kdoc2', t2.count(old6))
t2 = t2.replace(old6, new6)

with io.open(p2, 'w', encoding='utf-8', newline='') as fh:
    fh.write(t2)
print('policy keys ok')

# ---- the LanguageRulesTest-style pin: GermanRules carries the keys ----
p3 = r'app\src\test\kotlin\de\froehlichmedia\adaptkey\language\LanguageRulesTest.kt'
import os
if not os.path.exists(p3):
    print('LanguageRulesTest missing - skip pin file')
else:
    with io.open(p3, 'r', encoding='utf-8', newline='') as fh:
        t3 = fh.read()
    nl3 = '\r\n' if '\r\n' in t3 else '\n'
    # append a pin test before the final closing brace of the class - find the last '}' at col 0
    idx = t3.rstrip().rfind('}')
    pin = (
        '    ' + nl +
        '    @Test' + nl3 +
        '    fun `German carries the genitive case keys - the D-654 deterministic casus machine data`() {' + nl3 +
        '        val rules = LanguageRulesRegistry.rulesFor(Language.GERMAN)' + nl3 +
        '        val keys = rules.genitiveCaseKeys()' + nl3 +
        '        // The determiner family.' + nl3 +
        '        assertTrue("des" in keys)' + nl3 +
        '        assertTrue("eines" in keys)' + nl3 +
        '        // The genitive prepositions (the "andere Schlüsselkonstruktionen" - enumerable' + nl3 +
        '        // per-language data, not code).' + nl3 +
        '        assertTrue("wegen" in keys)' + nl3 +
        '        assertTrue("trotz" in keys)' + nl3 +
        '        assertTrue("während" in keys)' + nl3 +
        '        assertTrue("aufgrund" in keys)' + nl3 +
        '        // Deliberately absent: the ambiguous determiners (der/den/dem - the fem/plural and' + nl3 +
        '        // acc-vs-dat readings need the noun\'s own morphology to resolve).' + nl3 +
        '        assertTrue("der" !in keys)' + nl3 +
        '        assertTrue("den" !in keys)' + nl3 +
        '        assertTrue("dem" !in keys)' + nl3 +
        '        assertTrue("die" !in keys)' + nl3 +
        '    }' + nl3
    )
    t3 = t3[:idx] + pin + t3[idx:]
    with io.open(p3, 'w', encoding='utf-8', newline='') as fh:
        fh.write(t3)
    print('pin ok')
