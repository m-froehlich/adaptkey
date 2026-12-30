// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.children
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.google.android.material.button.MaterialButton
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.dictionary.LanguagePackCatalog
import de.froehlichmedia.adaptkey.download.DownloadSources
import de.froehlichmedia.adaptkey.download.bridge.BridgeClient
import de.froehlichmedia.adaptkey.download.bridge.BridgeDownload
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.downloadbridge.IDownload
import de.froehlichmedia.downloadbridge.IDownloadBridge
import de.froehlichmedia.downloadbridge.IDownloadCallback
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.io.File

/** D-679: getting language packs and the model through a download bridge, played by [FakeBridge]. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BridgeRoboTest {
    
    /** Records the requests; the test answers them. */
    private class FakeBridge : IDownloadBridge.Stub() {
        val requests = mutableListOf<Pair<String, Long>>()
        lateinit var callback: IDownloadCallback
        var cancelled = false
        
        override fun getVersion() = IDownloadBridge.VERSION
        
        override fun fetch(url: String, offset: Long, callback: IDownloadCallback): IDownload {
            requests += url to offset
            this.callback = callback
            return object : IDownload.Stub() {
                override fun cancel() {
                    cancelled = true
                }
            }
        }
    }
    
    private val app: Application = RuntimeEnvironment.getApplication()
    private val bridge = FakeBridge()
    private val component = ComponentName("com.example.bridge", "com.example.bridge.BridgeService")
    private val swahili = DownloadSources.PACKS.getValue(Language.SWAHILI)
    private val archive = listOf("../language-packs", "language-packs").map { File(it, "adaptkey-lang-sw.zip") }.first { it.exists() }
    private val parts = File(app.noBackupFilesDir, "downloads")
    private val part = File(parts, swahili.sha256!!)
    
    @Before
    fun installBridge() {
        val packages = shadowOf(app.packageManager)
        packages.addOrUpdateService(ServiceInfo().apply {
            packageName = component.packageName
            name = component.className
        })
        packages.addIntentFilterForService(component, IntentFilter(BridgeClient.ACTION))
        shadowOf(app).setComponentNameAndServiceForBindService(component, bridge)
    }
    
    @After
    fun endDownload() {
        BridgeDownload.cancel()
        BridgeDownload.takeOutcome(true)
        BridgeDownload.takeOutcome(false)
        BridgeDownload.observer = null
    }
    
    @Test
    fun aPackIsDownloadedAndInstalled() {
        val activity = open()
        tap(activity, R.string.d679_get)
        assertEquals(listOf(swahili.url to 0L), bridge.requests)
        deliver(archive, 0)
        waitUntil { BridgeDownload.job == null }
        assertTrue(Language.SWAHILI in InstalledLanguagesStore.load(app))
        assertEquals(LanguagePackCatalog.entryFor(Language.SWAHILI)!!.version, InstalledLanguagesStore.installedVersion(app, Language.SWAHILI))
        assertFalse(part.exists())
        // It is up to date now, so there is nothing to get.
        assertNull(button(activity, R.string.d679_get))
        assertNull(button(activity, R.string.d701_update))
        assertEquals(listOf(R.string.d679_import_file, R.string.d280_remove).map(app::getString), menu(activity)!!.menuTitles())
    }
    
    @Test
    fun aDownloadOutlivesThePage() {
        val first = Robolectric.buildActivity(LanguagePacksActivity::class.java).setup()
        tap(first.get(), R.string.d679_get)
        first.pause().stop().destroy()
        val second = open()
        assertNotNull(button(second, android.R.string.cancel))
        deliver(archive, 0)
        waitUntil { BridgeDownload.job == null }
        assertTrue(Language.SWAHILI in InstalledLanguagesStore.load(app))
    }
    
    @Test
    fun anInterruptedDownloadIsResumed() {
        val bytes = archive.readBytes()
        parts.mkdirs()
        part.writeBytes(bytes.copyOf(1000))
        tap(open(), R.string.d679_get)
        assertEquals(listOf(swahili.url to 1000L), bridge.requests)
        deliver(temporary(bytes.copyOfRange(1000, bytes.size)), 1000)
        waitUntil { BridgeDownload.job == null }
        assertTrue(Language.SWAHILI in InstalledLanguagesStore.load(app))
    }
    
    @Test
    fun aCompletePartIsInstalledWithoutAnotherDownload() {
        parts.mkdirs()
        archive.copyTo(part)
        tap(open(), R.string.d679_get)
        bridge.callback.onFinished(IDownloadBridge.STATUS_INVALID_OFFSET, 0)
        waitUntil { BridgeDownload.job == null }
        assertTrue(Language.SWAHILI in InstalledLanguagesStore.load(app))
        assertEquals(1, bridge.requests.size)
    }
    
    @Test
    fun aUselessPartIsDroppedAndTheDownloadStartsAgain() {
        parts.mkdirs()
        part.writeText("useless")
        tap(open(), R.string.d679_get)
        bridge.callback.onFinished(IDownloadBridge.STATUS_INVALID_OFFSET, 0)
        waitUntil { bridge.requests.size == 2 }
        assertEquals(0L, bridge.requests[1].second)
    }
    
    @Test
    fun aManipulatedFileIsNeverInstalled() {
        tap(open(), R.string.d679_get)
        deliver(temporary("manipulated".toByteArray()), 0)
        waitUntil { BridgeDownload.job == null }
        assertFalse(Language.SWAHILI in InstalledLanguagesStore.load(app))
        assertFalse(part.exists())
        assertEquals(app.getString(R.string.d679_wrong_checksum), dialogMessage())
    }
    
    @Test
    fun aFailureLeadsToTheBrowser() {
        val activity = open()
        tap(activity, R.string.d679_get)
        bridge.callback.onFinished(IDownloadBridge.STATUS_DECLINED, 0)
        waitUntil { BridgeDownload.job == null }
        assertEquals(app.getString(R.string.d679_declined), dialogMessage())
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(AlertDialog.BUTTON_NEUTRAL).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(swahili.url, intent.dataString)
    }
    
    @Test
    fun thePageOpensTheQuestionOfTheBridge() {
        val activity = open()
        tap(activity, R.string.d679_get)
        val question = Intent(app, SettingsActivity::class.java)
        bridge.callback.onConfirmationRequired(PendingIntent.getActivity(app, 0, question, PendingIntent.FLAG_IMMUTABLE))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(question.component, shadowOf(app).nextStartedActivity?.component)
        assertNull(BridgeDownload.takeConfirmation())
    }
    
    @Test
    fun cancellingKeepsThePart() {
        val activity = open()
        parts.mkdirs()
        part.writeText("part")
        tap(activity, R.string.d679_get)
        tap(activity, android.R.string.cancel)
        assertTrue(bridge.cancelled)
        assertNull(BridgeDownload.job)
        assertNull(ShadowDialog.getLatestDialog())
        assertTrue(part.exists())
        assertNotNull(button(activity, R.string.d679_get))
    }
    
    @Test
    fun onlyPartsInUseAreKept() {
        parts.mkdirs()
        part.writeText("part")
        val old = File(parts, DownloadSources.MODEL.sha256!!).apply { writeText("part") }
        old.setLastModified(System.currentTimeMillis() - 8 * 24 * 60 * 60 * 1000L)
        File(parts, "of another version").writeText("part")
        BridgeDownload.deleteOldParts(app)
        assertEquals(listOf(part), parts.listFiles().orEmpty().toList())
    }
    
    @Test
    fun theModelPageAsksForTheModel() {
        val activity = Robolectric.buildActivity(Tier3ModelActivity::class.java).setup().get()
        val button = activity.findViewById<Button>(R.id.tier3_get)
        assertEquals(label(R.string.d679_get), button.contentDescription)
        button.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf(DownloadSources.MODEL.url to 0L), bridge.requests)
        assertEquals(app.getString(android.R.string.cancel), button.contentDescription)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.tier3_progress).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.tier3_menu).visibility)
        button.performClick()
        assertEquals(label(R.string.d679_get), button.contentDescription)
        assertEquals(listOf(app.getString(R.string.d679_import_file)), activity.findViewById<Button>(R.id.tier3_menu).menuTitles())
    }
    
    @Test
    fun withoutABridgeTheBrowserDownloads() {
        shadowOf(app.packageManager).removeService(component)
        val activity = open()
        assertNotNull(button(activity, R.string.d280_download))
        assertEquals(listOf(R.string.d280_download, R.string.d679_import_file).map(app::getString), menu(activity)!!.menuTitles())
        assertNull(button(activity, R.string.d679_get))
        assertEquals(View.GONE, info(activity).visibility)
        val model = Robolectric.buildActivity(Tier3ModelActivity::class.java).setup().get()
        assertEquals(app.getString(R.string.d280_download), model.findViewById<Button>(R.id.tier3_get).contentDescription)
    }
    
    @Test
    fun theCardOpensThePageOfFetchling() {
        shadowOf(app.packageManager).removeService(component)
        val activity = open()
        assertEquals(View.VISIBLE, hint(activity).visibility)
        activity.findViewById<Button>(R.id.bridge_hint_view).performClick()
        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(DownloadSources.FETCHLING_PAGE, intent.dataString)
        assertEquals(View.VISIBLE, hint(activity).visibility)
    }
    
    @Test
    fun decliningTheCardHidesItOnBothPagesButNotABridge() {
        shadowOf(app.packageManager).removeService(component)
        val model = Robolectric.buildActivity(Tier3ModelActivity::class.java).setup().get()
        assertEquals(View.VISIBLE, hint(model).visibility)
        model.findViewById<Button>(R.id.bridge_hint_decline).performClick()
        assertEquals(View.GONE, hint(model).visibility)
        assertEquals(View.GONE, hint(open()).visibility)
        assertEquals(View.GONE, hint(Robolectric.buildActivity(Tier3ModelActivity::class.java).setup().get()).visibility)
        installBridge()
        assertNotNull(button(open(), R.string.d679_get))
    }
    
    @Test
    fun withABridgeAnotherCardTellsWhoDownloads() {
        for (activity in listOf(open(), openModelPage())) {
            assertEquals(View.GONE, hint(activity).visibility)
            assertEquals(View.VISIBLE, info(activity).visibility)
            val title = activity.findViewById<TextView>(R.id.bridge_info_title).text.toString()
            assertEquals(app.getString(R.string.d701_info_title, component.packageName), title)
        }
        // These speak of the browser.
        assertEquals(View.GONE, open().findViewById<View>(R.id.language_packs_intro).visibility)
        assertEquals(View.GONE, openModelPage().findViewById<View>(R.id.tier3_privacy).visibility)
    }
    
    @Test
    fun anOutdatedPackIsUpdatedThroughTheBridge() {
        InstalledLanguagesStore.add(app, Language.SWAHILI, 0)
        val activity = open()
        assertNull(button(activity, R.string.d679_get))
        tap(activity, R.string.d701_update)
        assertEquals(listOf(swahili.url to 0L), bridge.requests)
    }
    
    /** D-710. */
    @Test
    fun installedLanguagesComeFirstAndThoseWithAnUpdateAtTheTop() {
        InstalledLanguagesStore.add(app, Language.GERMAN, LanguagePackCatalog.entryFor(Language.GERMAN)!!.version, Int.MAX_VALUE)
        InstalledLanguagesStore.add(app, Language.SWAHILI, 0)
        val activity = open()
        val container = activity.findViewById<ViewGroup>(R.id.language_packs_container)
        val expected = listOf(Language.SWAHILI, Language.GERMAN, Language.ENGLISH).map { packRow(activity, it) }
        assertEquals(expected, container.children.toList().subList(1, 4))
        val headings = listOf(0, 4).map { (container.getChildAt(it) as TextView).text.toString() }
        assertEquals(listOf(R.string.d710_installed, R.string.d710_available).map(app::getString), headings)
        assertTrue(packRow(activity, Language.ENGLISH).buttons().isEmpty())
    }
    
    @Test
    fun afterTheBrowserTheButtonImports() {
        shadowOf(app.packageManager).removeService(component)
        tap(open(), R.string.d280_download)
        val activity = open()
        assertNull(button(activity, R.string.d280_download))
        tap(activity, R.string.d280_import)
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, shadowOf(activity).nextStartedActivity.action)
        assertFalse(BrowserDownloads.contains(app, DownloadSources.MODEL.url))
        openModelPage().findViewById<Button>(R.id.tier3_get).performClick()
        val model = openModelPage()
        val button = model.findViewById<Button>(R.id.tier3_get)
        assertEquals(app.getString(R.string.d280_import), button.contentDescription)
        button.performClick()
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, shadowOf(model).nextStartedActivity.action)
        // With a bridge, the button takes the short way again.
        installBridge()
        assertNotNull(button(open(), R.string.d679_get))
    }
    
    /** The icon tells what the button does: without a bridge, an update begins with a mere download. */
    @Test
    fun theIconOfAnUpdateTellsTheNextStep() {
        InstalledLanguagesStore.add(app, Language.SWAHILI, 0)
        assertEquals(R.drawable.ic_action_update, icon(button(open(), R.string.d701_update)))
        shadowOf(app.packageManager).removeService(component)
        assertEquals(R.drawable.ic_action_download, icon(button(open(), R.string.d280_download)))
        BrowserDownloads.add(app, swahili.url)
        assertEquals(R.drawable.ic_action_import, icon(button(open(), R.string.d280_import)))
    }
    
    private fun icon(button: Button?): Int = shadowOf((button as MaterialButton).icon).createdFromResId
    
    @Test
    fun aFileIsImportedFromTheMenu() {
        val activity = open()
        menu(activity)!!.choose(app.getString(R.string.d679_import_file))
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, shadowOf(activity).nextStartedActivity.action)
    }
    
    @Test
    fun installingABridgeRemovesTheCard() {
        shadowOf(app.packageManager).removeService(component)
        val page = Robolectric.buildActivity(LanguagePacksActivity::class.java).setup()
        assertEquals(View.VISIBLE, hint(page.get()).visibility)
        page.pause().stop()
        installBridge()
        page.restart().start().resume()
        assertEquals(View.GONE, hint(page.get()).visibility)
        assertEquals(View.VISIBLE, info(page.get()).visibility)
    }
    
    @Test
    fun theSettingsKeepALineThatOpensThePageOfFetchling() {
        val activity = Robolectric.buildActivity(SettingsActivity::class.java, SettingsActivity.intentFor(app, SettingsScreens.INFO)).setup().get()
        activity.supportFragmentManager.executePendingTransactions()
        val fragment = activity.supportFragmentManager.findFragmentById(R.id.settings_container) as PreferenceFragmentCompat
        fragment.findPreference<Preference>("d679_fetchling")!!.performClick()
        assertEquals(DownloadSources.FETCHLING_PAGE, shadowOf(activity).nextStartedActivity.dataString)
    }
    
    private fun hint(activity: Activity): View = activity.findViewById(R.id.bridge_hint)
    
    private fun info(activity: Activity): View = activity.findViewById(R.id.bridge_info)
    
    private fun openModelPage(): Tier3ModelActivity = Robolectric.buildActivity(Tier3ModelActivity::class.java).setup().get()
    
    /** The text of a button; the fake bridge has no label, so its package name stands for it. */
    private fun label(text: Int): String = if (text == R.string.d679_get) app.getString(text, component.packageName) else app.getString(text)
    
    private fun open(): LanguagePacksActivity = Robolectric.buildActivity(LanguagePacksActivity::class.java).setup().get()
    
    private fun temporary(bytes: ByteArray): File = File.createTempFile("bridge", null, app.cacheDir).apply { writeBytes(bytes) }
    
    private fun deliver(file: File, offset: Long) {
        val stream = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        bridge.callback.onStarted(stream, offset, offset + file.length())
        bridge.callback.onFinished(IDownloadBridge.STATUS_OK, file.length())
    }
    
    /** The button with this text in the row for Swahili. */
    private fun button(activity: Activity, text: Int): Button? {
        return packRow(activity, Language.SWAHILI).buttons().find { it.does(label(text)) }
    }
    
    /** The button with the three dots in the row for Swahili. */
    private fun menu(activity: Activity): Button? = packRow(activity, Language.SWAHILI).menuButton()
    
    private fun tap(activity: Activity, text: Int) {
        assertTrue(button(activity, text)!!.performClick())
        shadowOf(Looper.getMainLooper()).idle()
    }
    
    private fun dialogMessage(): String =
        (ShadowDialog.getLatestDialog() as AlertDialog).findViewById<TextView>(android.R.id.message)!!.text.toString()
    
    /** Reading and installing run on threads of their own. */
    private fun waitUntil(condition: () -> Boolean) {
        val end = System.nanoTime() + 30_000_000_000
        while (!condition()) {
            check(System.nanoTime() < end) { "timeout" }
            Thread.sleep(10)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
}
