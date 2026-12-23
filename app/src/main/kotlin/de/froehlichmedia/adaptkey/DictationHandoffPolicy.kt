// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

/**
 * D-686: the pure decision behind the dictation hand-off - the enter key's long-press hands the field
 * to the system's voice input method (e.g. Google Voice Typing), whose own network permission does the
 * recognition while AdaptKey itself stays completely offline. The headline promise is untouched: no
 * `INTERNET`, no `RECORD_AUDIO`, no `RecognizerIntent`/`SpeechRecognizer` - only an input-method
 * switch, exactly how Gboard's and OpenBoard's mic buttons work. Extracted as a plain decision object
 * (the [DoubleSpacePeriodPolicy] class of seam: pure policy JVM-testable, the service keeps the live
 * reads and the side effects).
 *
 * The decision shape, agreed in the planning chat (2026-12-22):
 *
 * - **Exactly one enabled voice IME -> switch to it directly.** The one-tap dictation mainstream
 *   keyboards teach - the gesture's whole point.
 * - **Two or more -> the system picker.** AdaptKey cannot know which one the user means; the
 *   `showInputMethodPicker()` precedent already exists in `KeyboardSetup`.
 * - **None -> the explanatory toast, nothing else.** No switch, no tip arming, and the composing word
 *   stays composing - there is no hand-off to finalise for.
 *
 * The detection rides `InputMethodManager.getEnabledInputMethodList()` - the *enabled* list: a voice
 * IME installed but unticked in the system settings is as good as absent for a switchable target. An
 * IME counts as a voice IME when any of its subtypes declares `InputMethodSubtype.MODE_VOICE`; the
 * per-IME fold happens upstream (Google Voice Typing's many locale subtypes must count once), so this
 * policy sees one [EnabledIme] per input method. `switchToNextInputMethod` is deliberately never used
 * - its order is the system's, not ours.
 */
object DictationHandoffPolicy {
    
    /**
     * One enabled input method, as the service's snapshot feeds it in: the flat component id and
     * whether any of its subtypes is a voice subtype. AdaptKey itself never appears here with
     * [hasVoiceSubtype] - it declares no voice subtypes.
     */
    data class EnabledIme(val imId: String, val hasVoiceSubtype: Boolean)
    
    /** The hand-off decision for one enter long-press. */
    sealed interface Decision {
        
        /** Exactly one enabled voice IME - switch to it directly (the one-tap dictation). */
        data class Direct(val imId: String) : Decision
        
        /** Two or more enabled voice IMEs - show the system picker, let the user choose. */
        data object ShowPicker : Decision
        
        /** No enabled voice IME - the explanatory toast; no switch, the composing word untouched. */
        data object None : Decision
    }
    
    /**
     * Decides the hand-off from the enabled-IME snapshot. The snapshot is built fresh at every
     * long-press; nothing is cached - a voice IME the user enables in the system settings mid-session
     * must be found on the very next press.
     */
    fun decide(enabled: List<EnabledIme>): Decision {
        val voiceImeIds = enabled.filter { it.hasVoiceSubtype }.map { it.imId }
        return when (voiceImeIds.size) {
            0 -> Decision.None
            1 -> Decision.Direct(voiceImeIds[0])
            else -> Decision.ShowPicker
        }
    }
}
