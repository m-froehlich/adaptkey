// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.StringRes
import de.froehlichmedia.adaptkey.R
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * One settings search target: a sub-screen ([preferenceKey] null) or a preference on [screen], with the
 * texts a result row shows. The setup wizard (D-672) belongs to no screen, so its [screen] is null.
 */
data class SettingsSearchItem(
    val id: String,
    val screen: SettingsScreen?,
    val preferenceKey: String?,
    val title: String,
    val breadcrumb: String,
    val summary: String
)

/**
 * The settings search index: every sub-screen and every preference of [SettingsScreens] (including the entry
 * points to the other settings activities) as a [SearchDocument] with its title, summary, list entries,
 * breadcrumb and extra keywords (`R.array.settings_search_keywords`, English always plus the UI locale's own).
 * Build it off the main thread with [load]; [search] is in-memory and fast enough per keystroke.
 */
class SettingsSearchIndex(val items: List<SettingsSearchItem>, private val engine: SettingsSearchEngine) {

    private val byId = items.associateBy { it.id }

    /** @return the best matches for [query], best first */
    fun search(query: String, limit: Int = MAX_RESULTS): List<SettingsSearchItem> =
        engine.search(query, limit).mapNotNull { byId[it.id] }

    companion object {
        const val MAX_RESULTS = 30
        private const val TAG = "SettingsSearchIndex"
        const val BREADCRUMB_SEPARATOR = " › "
        private const val SUMMARY_MAX_CHARS = 110

        // Requirement codes like "(K-01)" carry no meaning for users.
        private val REQUIREMENT_CODE = Regex("\\s*\\([A-Z]{1,2}-\\d+\\)")
        private val SENTENCE_END = Regex("\\. ")

        private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "settings-search-index").apply { isDaemon = true }
        }
        private var cached: Pair<String, Future<SettingsSearchIndex>>? = null

        /**
         * Builds the index for [context]'s configuration on a background thread (once per UI locale, then
         * cached) and hands it to [onReady] on the main thread.
         */
        fun load(context: Context, onReady: (SettingsSearchIndex) -> Unit): Future<SettingsSearchIndex> {
            val configuration = Configuration(context.resources.configuration)
            val localeTag = configuration.locales.toLanguageTags()
            val future = synchronized(this) {
                cached?.takeIf { it.first == localeTag }?.second ?: run {
                    val appContext = context.applicationContext.createConfigurationContext(configuration)
                    executor.submit(Callable { build(appContext) }).also { cached = localeTag to it }
                }
            }
            val mainHandler = Handler(Looper.getMainLooper())
            // Queued behind the build on the same single thread, so this never waits for long.
            executor.execute {
                val index = try {
                    future.get()
                } catch (e: Exception) {
                    // Not cached, so the next load() retries.
                    Log.e(TAG, "Building the settings search index failed", e)
                    synchronized(this) {
                        if (cached?.second === future) {
                            cached = null
                        }
                    }
                    return@execute
                }
                mainHandler.post { onReady(index) }
            }
            return future
        }

        /** Builds the index synchronously; reads resources only (safe off the main thread). */
        fun build(context: Context): SettingsSearchIndex {
            val resources = context.resources
            val keywords = keywordsByKey(context)
            val items = mutableListOf<SettingsSearchItem>()
            val documents = mutableListOf<SearchDocument>()

            fun add(item: SettingsSearchItem, summaryText: String, entries: String) {
                items += item
                documents += SearchDocument(
                    item.id,
                    mapOf(
                        SearchField.TITLE to item.title,
                        SearchField.KEYWORDS to (keywords[item.preferenceKey ?: item.id] ?: ""),
                        SearchField.SUMMARY to summaryText,
                        SearchField.ENTRIES to entries,
                        SearchField.BREADCRUMB to item.breadcrumb
                    )
                )
            }

            val wizardSummary = text(resources, R.string.onboarding_replay_summary)
            add(
                SettingsSearchItem(
                    SettingsScreens.WIZARD_KEY, null, null, text(resources, R.string.onboarding_replay_title), "", wizardSummary
                ),
                wizardSummary, ""
            )
            for (screen in SettingsScreens.all) {
                val path = screenPath(screen).map { text(resources, it.titleRes) }
                val screenSummary = text(resources, screen.summaryRes)
                add(
                    SettingsSearchItem(
                        screen.id, screen, null, path.last(),
                        path.dropLast(1).joinToString(BREADCRUMB_SEPARATOR), shorten(screenSummary)
                    ),
                    screenSummary, ""
                )
                val entries = SettingsScreens.entriesOf(context, screen)
                val groupTitles = entries.filter { it.isGroup && it.titleRes != 0 }
                    .associate { it.key to text(resources, it.titleRes) }
                for (entry in entries) {
                    if (entry.isGroup || entry.titleRes == 0 || !isVisible(entry.key)) {
                        continue
                    }
                    val summary = entry.summaryRes.takeIf { it != 0 }
                        ?.let { text(resources, it) } ?: ""
                    val breadcrumb = (path + listOfNotNull(entry.groupKey?.let { groupTitles[it] }))
                        .joinToString(BREADCRUMB_SEPARATOR)
                    add(
                        SettingsSearchItem(
                            entry.key, screen, entry.key, text(resources, entry.titleRes), breadcrumb,
                            shorten(summary)
                        ),
                        summary, entryLabels(resources, entry).joinToString(", ")
                    )
                }
            }
            return SettingsSearchIndex(items, SettingsSearchEngine(documents))
        }

        private fun text(resources: Resources, @StringRes id: Int): String =
            REQUIREMENT_CODE.replace(resources.getString(id), "")

        /** The screens from the top level down to [screen]. */
        private fun screenPath(screen: SettingsScreen): List<SettingsScreen> =
            generateSequence(screen) { SettingsScreens.byId(it.parentId) }.toList().asReversed()

        /** Mirrors the visibility rules of [SettingsActivity.SettingsFragment]. */
        private fun isVisible(key: String): Boolean =
            key != "d478_ui_language" || Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

        private fun entryLabels(resources: Resources, entry: SettingsScreenEntry): List<String> {
            val labelsRes = entry.entriesRes.takeIf { it != 0 }
                ?: SettingsActivity.SettingsFragment.LABELED_SLIDERS[entry.key]?.first
                ?: return emptyList()
            return resources.getStringArray(labelsRes).toList()
        }

        /** English keywords plus the UI locale's own, per key. */
        private fun keywordsByKey(context: Context): Map<String, String> {
            val englishConfiguration = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
            val english = parseKeywords(
                context.createConfigurationContext(englishConfiguration).resources.getStringArray(R.array.settings_search_keywords)
            )
            val local = parseKeywords(context.resources.getStringArray(R.array.settings_search_keywords))
            return (english.keys + local.keys).associateWith { key ->
                listOfNotNull(english[key], local[key]).distinct().joinToString(", ")
            }
        }

        /** Parses `key|keywords` lines; later lines for the same key are appended. */
        internal fun parseKeywords(lines: Array<String>): Map<String, String> {
            val result = LinkedHashMap<String, String>()
            for (line in lines) {
                val key = line.substringBefore('|', "").trim()
                if (key.isEmpty()) {
                    continue
                }
                val words = line.substringAfter('|').trim()
                result[key] = result[key]?.let { "$it, $words" } ?: words
            }
            return result
        }

        /** The first sentence, or a word-boundary cut with an ellipsis, for a one- or two-line result summary. */
        internal fun shorten(text: String): String {
            val firstLine = text.lineSequence().firstOrNull()?.trim() ?: return ""
            // A sentence ends at ". " unless the word before it is an abbreviation with inner dots ("e.g.").
            val sentenceEnd = SENTENCE_END.findAll(firstLine).map { it.range.first }.firstOrNull { end ->
                !firstLine.substring(0, end).substringAfterLast(' ').contains('.')
            }
            val sentence = if (sentenceEnd != null && sentenceEnd < SUMMARY_MAX_CHARS) {
                firstLine.substring(0, sentenceEnd + 1)
            } else {
                firstLine
            }
            if (sentence.length <= SUMMARY_MAX_CHARS) {
                return sentence
            }
            val cut = sentence.lastIndexOf(' ', SUMMARY_MAX_CHARS).takeIf { it > 0 } ?: SUMMARY_MAX_CHARS
            return sentence.substring(0, cut).trimEnd(',', ';', ':', ' ') + "…"
        }
    }
}
