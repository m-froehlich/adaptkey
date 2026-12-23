// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

/**
 * D-685: the settings sliders' in-memory change history - the one state every accident-undo path
 * reads (the change snackbar with its resume re-show, and the rows' long-press menu). Deliberately
 * a process-scoped, never-persisted singleton: an accidental change is seconds old when it matters,
 * so surviving process death has no value, and never persisting means the backup export (which reads
 * `prefs.all`) can never carry the history anywhere. The plan is `slider-undo-and-snapping.md` §2.
 *
 * **Burst semantics (the user's own rule, plan §2).** Repeated grabs of the same slider within
 * [SLIDER_BURST_WINDOW_MS] collapse into ONE entry whose [Entry.startValue] is the persisted value
 * before the burst's FIRST grab - the undo returns to the starting point of the whole multi-step
 * action, never to an intermediate result. A grab after the window opens a fresh entry. A
 * "reset to default" is a deliberate action of its own and writes a fresh entry; the undo itself
 * records nothing (the fragment suppresses the recorder around it) and consumes the entry.
 *
 * Recorded exclusively through the settings screen's own [androidx.preference.Preference] change
 * listeners - the seam every direct SharedPreferences writer (the D-303/D-304 backup import, the
 * D-543 keyboard-side live sync, the calibration writes) bypasses by design, so none of them are
 * ever recorded. The bulk writers that CAN leave stale entries behind clear the history instead:
 * [de.froehlichmedia.adaptkey.backup.BackupImporter.import] and [CalibrationProfile.apply] (the
 * calibration screen's own direct write; the settings screen's profile dialog records normally
 * per the D-685 V2 decision, since it goes through the slider instances).
 */
object SettingsChangeHistory {

    /** Consecutive grabs of the same slider within this window collapse into one entry (plan V4). */
    const val SLIDER_BURST_WINDOW_MS = 30_000L

    /** How long the resume re-show keeps offering the newest unconsumed change after a return. */
    const val RESHOW_WINDOW_MS = 120_000L

    /**
     * One undoable change burst: [startValue] is the persisted value before the burst's first grab
     * (what the undo restores), [lastValue] the newest persisted value (what the snackbar shows).
     * Values are the stored strings - the plain sliders' integers as their decimal form, the
     * [LabeledSeekBarPreference]s' stored label values verbatim.
     */
    class Entry(
        val startValue: String,
        var lastValue: String,
        val firstChangeAt: Long,
        var lastChangeAt: Long,
    )

    private val entries = LinkedHashMap<String, Entry>()

    /**
     * Records a user change of [key] to [newValue] (about to persist). [previousValue] is the
     * persisted value before this change, [now] the wall clock in epoch millis. A no-op change
     * (previous == new) records nothing - there is nothing to undo.
     */
    fun record(key: String, previousValue: String, newValue: String, now: Long) {
        if (previousValue == newValue) {
            return
        }
        val existing = entries[key]
        if (existing != null && now - existing.lastChangeAt <= SLIDER_BURST_WINDOW_MS) {
            existing.lastValue = newValue
            existing.lastChangeAt = now
        } else {
            entries[key] = Entry(
                startValue = previousValue,
                lastValue = newValue,
                firstChangeAt = now,
                lastChangeAt = now
            )
        }
    }

    /** The key's current entry, or null when no (unconsumed) change is pending. */
    fun entry(key: String): Entry? = entries[key]

    /**
     * The newest unconsumed entry while it is still within [RESHOW_WINDOW_MS] of its last change -
     * the resume re-show's candidate, or null (also null on expiry: an old fiddle session is not
     * worth interrupting a fresh visit for).
     */
    fun reShowCandidate(now: Long): Pair<String, Entry>? {
        val newest = entries.entries.maxByOrNull { it.value.lastChangeAt } ?: return null
        if (now - newest.value.lastChangeAt > RESHOW_WINDOW_MS) {
            return null
        }
        return newest.key to newest.value
    }

    /** Consumes [key]'s entry - the undo has been acted on (or the history is being cleared). */
    fun consume(key: String) {
        entries.remove(key)
    }

    /** Clears everything - the bulk writers' own reset (backup import, calibration-screen apply). */
    fun clear() {
        entries.clear()
    }
}
