// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Locale

/** Unit tests for [LayoutRegistry]. */
class LayoutRegistryTest {
    
    @Test
    fun `kindFor a language alone returns its own compiled-in layout, QWERTY for everything else`() {
        assertEquals(LayoutKind.LATIN_QWERTZ, LayoutRegistry.kindFor(Language.GERMAN))
        assertEquals(LayoutKind.LATIN_QWERTZ, LayoutRegistry.kindFor(Language.SLOVENIAN))
        assertEquals(LayoutKind.LATIN_QWERTZ, LayoutRegistry.kindFor(Language.CROATIAN))
        assertEquals(LayoutKind.LATIN_QWERTZ, LayoutRegistry.kindFor(Language.BOSNIAN))
        assertEquals(LayoutKind.LATIN_AZERTY, LayoutRegistry.kindFor(Language.FRENCH))
        assertEquals(LayoutKind.LATIN_AZERBAIJANI, LayoutRegistry.kindFor(Language.AZERBAIJANI))
        assertEquals(LayoutKind.GREEK, LayoutRegistry.kindFor(Language.GREEK))
        assertEquals(LayoutKind.SERBIAN_CYRILLIC, LayoutRegistry.kindFor(Language.SERBIAN))
        assertEquals(LayoutKind.RUSSIAN_CYRILLIC, LayoutRegistry.kindFor(Language.RUSSIAN))
        assertEquals(LayoutKind.UKRAINIAN_CYRILLIC, LayoutRegistry.kindFor(Language.UKRAINIAN))
        assertEquals(LayoutKind.LATIN_QWERTY, LayoutRegistry.kindFor(Language.ENGLISH))
        assertEquals(LayoutKind.LATIN_QWERTY, LayoutRegistry.kindFor(Language.SPANISH))
        // Uzbek needs no new layout at all - its own real standard is Latin-QWERTY-compatible (confirmed via
        // research, not assumed - see the D-450-followup session note in AdaptKey-Progress.md).
        assertEquals(LayoutKind.LATIN_QWERTY, LayoutRegistry.kindFor(Language.UZBEK))
    }
    
    @Test
    fun `scriptFor groups layouts by writing system, not by exact physical arrangement`() {
        assertEquals(Script.LATIN, LayoutRegistry.scriptFor(Language.GERMAN))
        assertEquals(Script.LATIN, LayoutRegistry.scriptFor(Language.FRENCH))
        assertEquals(Script.LATIN, LayoutRegistry.scriptFor(Language.AZERBAIJANI))
        assertEquals(Script.GREEK, LayoutRegistry.scriptFor(Language.GREEK))
        // Serbian, Russian, and Ukrainian each have their own distinct LayoutKind (real, different physical
        // layouts - see JcukenLayout's own KDoc for why Serbian is NOT a variant of the other two) but all
        // three share one Script.
        assertEquals(Script.CYRILLIC, LayoutRegistry.scriptFor(Language.SERBIAN))
        assertEquals(Script.CYRILLIC, LayoutRegistry.scriptFor(Language.RUSSIAN))
        assertEquals(Script.CYRILLIC, LayoutRegistry.scriptFor(Language.UKRAINIAN))
    }
    
    @Test
    fun `NON_LATIN_LANGUAGES contains every non-Latin script`() {
        assertEquals(
            setOf(Language.GREEK, Language.SERBIAN, Language.RUSSIAN, Language.UKRAINIAN),
            LayoutRegistry.NON_LATIN_LANGUAGES
        )
    }
    
    @Test
    fun `D-513 consumesLatinHintOverlay is exactly the three shared Latin geometries`() {
        // QWERTY/QWERTZ/AZERTY consume the shared overlay WITH the reform's left corners - union merge.
        assertTrue(LayoutRegistry.consumesLatinHintOverlay(Language.GERMAN))
        assertTrue(LayoutRegistry.consumesLatinHintOverlay(Language.ENGLISH))
        assertTrue(LayoutRegistry.consumesLatinHintOverlay(Language.FRENCH))
        assertTrue(LayoutRegistry.consumesLatinHintOverlay(Language.POLISH))
        assertTrue(LayoutRegistry.consumesLatinHintOverlay(Language.UZBEK))
        // Azerbaijani shares the overlay builder but keeps the pre-reform replace semantics (section 2.12
        // - its letters page receives no reform data; its digit row already did, in D-511).
        assertFalse(LayoutRegistry.consumesLatinHintOverlay(Language.AZERBAIJANI))
        // Greek/Cyrillic never read the Latin hint map at all.
        assertFalse(LayoutRegistry.consumesLatinHintOverlay(Language.GREEK))
        assertFalse(LayoutRegistry.consumesLatinHintOverlay(Language.SERBIAN))
        assertFalse(LayoutRegistry.consumesLatinHintOverlay(Language.RUSSIAN))
        assertFalse(LayoutRegistry.consumesLatinHintOverlay(Language.UKRAINIAN))
    }
    
    @Test
    fun `CYRILLIC_LANGUAGES is exactly the Script CYRILLIC subset of NON_LATIN_LANGUAGES`() {
        assertEquals(setOf(Language.SERBIAN, Language.RUSSIAN, Language.UKRAINIAN), LayoutRegistry.CYRILLIC_LANGUAGES)
        assertEquals(
            LayoutRegistry.NON_LATIN_LANGUAGES.filter { LayoutRegistry.scriptFor(it) == Script.CYRILLIC }.toSet(),
            LayoutRegistry.CYRILLIC_LANGUAGES
        )
    }
    
    @Test
    fun `D-450-followup resolved - the Cyrillic-sibling gap this canary used to document now has real data behind it`() {
        // This test replaces the original gap-documenting canary (it asserted the three Cyrillic siblings'
        // shared Script with a comment explaining WHY AdaptKeyService.resolveDict() could not yet tell them
        // apart: no per-language Cyrillic language_profiles.tsv trigram data existed for any of them). That
        // gap is now closed - Russian's and Ukrainian's own real dict.tsv-derived profiles landed with their
        // language packs (§442/§443), and Serbian's own profile (deliberately skipped when its pack shipped,
        // §440) was built the same way once the classifier this test set out to unblock actually needed it.
        // AdaptKeyService.resolveDict() now runs its own Cyrillic-scoped LanguageClassifier instance (built
        // from exactly CYRILLIC_LANGUAGES's own profiles) instead of trusting the active language
        // unconditionally - see that function's own KDoc for the real mechanism. Nothing here can directly
        // exercise resolveDict() itself (Android Service internals stay instrumented-test territory, per this
        // project's own established policy), but this file's own LayoutRegistry surface - CYRILLIC_LANGUAGES
        // existing at all - is the real, pure prerequisite that test once waited on, so asserting it here
        // keeps this the one place a future reader finds the whole story.
        assertEquals(3, LayoutRegistry.CYRILLIC_LANGUAGES.size)
    }
    
    @Test
    fun `D-400 the layout follows the system language, not the active dictionary language`() {
        // System German, active English (D-130 auto-switch or a manual G-01 swipe) - stays QWERTZ.
        assertEquals(LayoutKind.LATIN_QWERTZ, LayoutRegistry.kindFor(Locale.GERMANY, Language.ENGLISH))
        // System German, active French - still QWERTZ, not AZERTY: the system language always wins for an
        // ordinary Latin-to-Latin switch.
        assertEquals(LayoutKind.LATIN_QWERTZ, LayoutRegistry.kindFor(Locale.GERMANY, Language.FRENCH))
        // System French, active German - AZERTY, matching the system language.
        assertEquals(LayoutKind.LATIN_AZERTY, LayoutRegistry.kindFor(Locale.FRANCE, Language.GERMAN))
        // System English (no dedicated entry), active German - falls back to the shared QWERTY default.
        assertEquals(LayoutKind.LATIN_QWERTY, LayoutRegistry.kindFor(Locale.US, Language.GERMAN))
    }
    
    @Test
    fun `D-400 an explicit switch into a non-Latin active language always wins, regardless of system language`() {
        assertEquals(LayoutKind.GREEK, LayoutRegistry.kindFor(Locale.GERMANY, Language.GREEK))
        assertEquals(LayoutKind.GREEK, LayoutRegistry.kindFor(Locale("el"), Language.GREEK))
        assertEquals(LayoutKind.SERBIAN_CYRILLIC, LayoutRegistry.kindFor(Locale.GERMANY, Language.SERBIAN))
        assertEquals(LayoutKind.SERBIAN_CYRILLIC, LayoutRegistry.kindFor(Locale("sr"), Language.SERBIAN))
    }
    
    @Test
    fun `D-400 a non-Latin or unrecognised system language falls back to the active language's own layout`() {
        // System Greek, explicitly switched (G-01) to German or French - lands on that language's own real
        // layout directly, since "follow the system language" has no sensible Latin answer to give here.
        assertEquals(LayoutKind.LATIN_QWERTZ, LayoutRegistry.kindFor(Locale("el"), Language.GERMAN))
        assertEquals(LayoutKind.LATIN_AZERTY, LayoutRegistry.kindFor(Locale("el"), Language.FRENCH))
        assertEquals(LayoutKind.LATIN_QWERTY, LayoutRegistry.kindFor(Locale("el"), Language.ENGLISH))
        // A system language this app has no Language entry for at all behaves the same way.
        assertEquals(LayoutKind.LATIN_QWERTZ, LayoutRegistry.kindFor(Locale("ja"), Language.GERMAN))
    }
    
    @Test
    fun `D-615 an explicit switch takes the active language's own layout with it, overriding the D-400 pin`() {
        // The community finding behind D-615: the D-400 pin had also swallowed the layout change the
        // manual G-01 swipe always performed before D-400. With explicit = true (the caller only sets it
        // for the G-01 swipe / D-502 fresh install AND the D-615 setting on), the active language's own
        // layout wins for Latin languages too - system German, explicit switch to English: QWERTY.
        assertEquals(LayoutKind.LATIN_QWERTY, LayoutRegistry.kindFor(Locale.GERMANY, Language.ENGLISH, explicit = true))
        // System German, explicit switch to French: AZERTY, not the pinned QWERTZ.
        assertEquals(LayoutKind.LATIN_AZERTY, LayoutRegistry.kindFor(Locale.GERMANY, Language.FRENCH, explicit = true))
        // System English (no dedicated layout), explicit switch to German: QWERTZ, not plain QWERTY.
        assertEquals(LayoutKind.LATIN_QWERTZ, LayoutRegistry.kindFor(Locale.US, Language.GERMAN, explicit = true))
        // The same-language case is unchanged either way - explicit German on a German system: QWERTZ.
        assertEquals(LayoutKind.LATIN_QWERTZ, LayoutRegistry.kindFor(Locale.GERMANY, Language.GERMAN, explicit = true))
    }
    
    @Test
    fun `D-615 the non-Latin override holds for an explicit switch too, and the default keeps D-400's pin`() {
        // The non-Latin override is a physical necessity, not a preference - it wins with or without
        // explicit, so an explicit switch into Greek/Cyrillic behaves exactly as before D-615.
        assertEquals(LayoutKind.GREEK, LayoutRegistry.kindFor(Locale.GERMANY, Language.GREEK, explicit = true))
        assertEquals(LayoutKind.SERBIAN_CYRILLIC, LayoutRegistry.kindFor(Locale.GERMANY, Language.SERBIAN, explicit = true))
        // The parameter defaults to false: every pre-existing two-argument call (the D-400 tests above
        // included) keeps pinning the layout to the system language, so automatic switches (the D-130
        // promotion, the removed-language fallback) never rearrange keys.
        assertEquals(LayoutKind.LATIN_QWERTZ, LayoutRegistry.kindFor(Locale.GERMANY, Language.ENGLISH))
        assertEquals(LayoutKind.GREEK, LayoutRegistry.kindFor(Locale.GERMANY, Language.GREEK))
    }
}
