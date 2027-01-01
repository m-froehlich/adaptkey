// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.Manifest
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.CheckedTextView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.annotation.VisibleForTesting
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.PopupMenu
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.FragmentManager
import androidx.core.animation.doOnEnd
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceScreen
import androidx.preference.SeekBarPreference
import androidx.preference.SwitchPreferenceCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.clipboard.ClipboardHistoryStore
import de.froehlichmedia.adaptkey.codemode.CodeModeAppStore
import de.froehlichmedia.adaptkey.keyboard.ExtraRowView
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.ForeignWordLevel
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.language.SecondLanguage
import de.froehlichmedia.adaptkey.onboarding.WizardStep
import de.froehlichmedia.adaptkey.touch.OffsetStore
import de.froehlichmedia.adaptkey.touch.TypingPattern
import kotlin.math.roundToInt

/**
 * Settings entry point for the configurable parameters (C-01 … C-09).
 * 
 * D-671: two tabs - "Try it out" ([TryItOutView], the start tab) and "Set up" with a version footer.
 * 
 * The latter hosts the {@code androidx.preference} settings hierarchy (a root page listing [SettingsScreens], each
 * sub-screen pushed onto the back stack in the same activity) and is wired as both the launcher activity
 * and the IME settings activity (see {@code res/xml/method.xml}). The controls write to the default shared
 * preferences, which {@link SettingsStore} reads back and the running keyboard applies live. C-05
 * (blacklist) opens its own editor.
 * 
 * D-191: also the only place the {@code READ_CONTACTS} runtime permission is ever requested - deliberately
 * not from the keyboard itself. An {@code InputMethodService} has no {@code Activity} of its own and cannot
 * show the system permission dialog; only an {@code Activity} (like this one) can, which is also why the
 * "ask the first time an email field is focused" convenience that was considered is not built - it would
 * mean launching this settings screen out from under whatever app the user is actually typing in, mid-edit.
 */
class SettingsActivity : SettingsScreenActivity(), PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {
    
    // D-484: the root has the title but no up arrow - back here leaves the app. Sub-screens turn the
    // arrow on via [onScreenShown].
    override val showUpButton: Boolean
        get() = false
    
    /** The sub-screen currently shown, or null on the root page (the only page with the search field). */
    private var shownScreen: SettingsScreen? = null
    
    private var searchItem: MenuItem? = null
    
    /** The search index once built (off the main thread); until then queries wait for it. */
    @VisibleForTesting
    internal var searchIndex: SettingsSearchIndex? = null
        private set
    
    /** A search query to restore once the menu exists (after recreation). */
    private var pendingSearchQuery: String? = null
    
    // While the search field is open, back closes it (restoring the root entries) instead of leaving.
    private val closeSearchOnBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            searchItem?.collapseActionView()
        }
    }
    
    // D-671: back on the try-it-out tab leaves the app; without this it would pop the hidden setup tab's
    // sub-screens unseen.
    private val leaveOnBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            finish()
        }
    }
    
    private lateinit var tabs: TabLayout
    private lateinit var tryItOut: TryItOutView
    private lateinit var settingsContainer: View
    private lateinit var versionFooter: TextView
    
    /** Whether the setup tab (the settings hierarchy) is the shown one. */
    internal val isSetupShown: Boolean
        get() = tabs.selectedTabPosition == TAB_SETUP
    
    /** Shows the selected tab's content and lets the toolbar, back and the keyboard follow it. */
    private fun showSelectedTab() {
        val setup = isSetupShown
        if (setup) {
            tryItOut.onLeft()
        } else {
            searchItem?.collapseActionView()
        }
        tryItOut.isVisible = !setup
        settingsContainer.isVisible = setup
        leaveOnBack.isEnabled = !setup && supportFragmentManager.backStackEntryCount > 0
        updateToolbar()
        updateFooter(ViewCompat.getRootWindowInsets(versionFooter))
        if (setup) {
            settingsFragment()?.takeIf { it.isResumed }?.onShown()
        }
    }
    
    private fun selectSetupTab() {
        tabs.selectTab(tabs.getTabAt(TAB_SETUP))
    }
    
    /** The app icon in the shape the launcher gives it, or the icon the shown screen has in the list. */
    private fun titleIcon(screen: SettingsScreen?): Drawable? {
        if (screen != null) {
            return GlyphIconDrawable(this, screen.glyph, SCREEN_ICON_DP)
        }
        val icon = AppCompatResources.getDrawable(this, R.mipmap.ic_launcher) ?: return null
        val size = dp(APP_ICON_DP)
        return LayerDrawable(arrayOf(icon)).apply {
            setLayerSize(0, size, size)
            // Without an arrow, the toolbar takes the title's margin out of its own inset, which leaves no gap.
            setLayerInsetEnd(0, dp(ICON_GAP_DP))
        }
    }
    
    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()
    
    /** Makes up for the width the icon takes, so that a title has as much room as without it. */
    private fun setUpToolbar() {
        toolbar.titleMarginStart = dp(ICON_GAP_DP)
        toolbar.contentInsetStartWithNavigation = dp(56f)
        toolbar.setContentInsetsRelative(toolbar.contentInsetStart, dp(4f))
    }
    
    /** Title, icon, up arrow and search follow the shown tab and, on the setup tab, the shown screen. */
    private fun updateToolbar() {
        val screen = shownScreen.takeIf { isSetupShown }
        title = getString(screen?.titleRes ?: R.string.settings_title)
        toolbar.logo = titleIcon(screen)
        supportActionBar?.setDisplayHomeAsUpEnabled(screen != null)
        searchItem?.isVisible = isSetupShown && screen == null
    }
    
    /** The installed build's version name and code, read live like the Info screen's version entry. */
    private fun versionText(): String {
        val info = packageManager.getPackageInfo(packageName, 0)
        return "${getString(R.string.app_name)} ${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})"
    }
    
    /**
     * Shows the footer on the setup tab only, as [TryItOutView] shows the version itself, and hides it while the
     * keyboard is open, which leaves the room to the content.
     */
    private fun updateFooter(insets: WindowInsetsCompat?) {
        val visible = isSetupShown && insets?.isVisible(WindowInsetsCompat.Type.ime()) != true
        if (versionFooter.isVisible != visible) {
            versionFooter.isVisible = visible
        }
    }
    
    private fun setUpInsets() {
        val shell = findViewById<View>(R.id.settings_shell)
        // Edge-to-edge: the insets arrive here. Where the system resizes the window itself, they are already
        // consumed and nothing is padded twice.
        ViewCompat.setOnApplyWindowInsetsListener(shell) { v, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime()).bottom
            v.updatePadding(bottom = bottom)
            updateFooter(insets)
            insets
        }
        // Fully consumed insets are not dispatched on older versions; there the resize is the only cue.
        shell.addOnLayoutChangeListener { v, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) {
                v.post { updateFooter(ViewCompat.getRootWindowInsets(v)) }
            }
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        // D-483: the manifest label (= launcher label) is the plain app name, so the screen's own title is
        // set here.
        title = getString(R.string.settings_title)
        setUpToolbar()
        toolbar.logo = titleIcon(null)
        onBackPressedDispatcher.addCallback(this, closeSearchOnBack)
        onBackPressedDispatcher.addCallback(this, leaveOnBack)
        tabs = findViewById(R.id.settings_tabs)
        tryItOut = findViewById(R.id.try_it_out)
        settingsContainer = findViewById(R.id.settings_container)
        versionFooter = findViewById(R.id.settings_version_footer)
        versionFooter.text = versionText()
        tryItOut.setVersion(versionFooter.text)
        setUpInsets()
        if (savedInstanceState?.getInt(STATE_TAB) == TAB_SETUP) {
            selectSetupTab()
        }
        showSelectedTab()
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                showSelectedTab()
                if (!isSetupShown) {
                    tryItOut.openKeyboard()
                }
            }
            
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
        pendingSearchQuery = savedInstanceState?.getString(STATE_SEARCH_QUERY)
        SettingsSearchIndex.load(this) { index ->
            if (!isDestroyed) {
                searchIndex = index
                refreshSearchResults()
            }
        }
        if (savedInstanceState == null) {
            supportFragmentManager
                .beginTransaction()
                .replace(R.id.settings_container, SettingsFragment())
                .commit()
            showRequestedPage(intent)
            if (!isSetupShown) {
                tryItOut.openKeyboard()
            }
        }
    }
    
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (SettingsScreens.byId(intent.getStringExtra(EXTRA_SCREEN)) != null) {
            // Restores the root entries while the root is still the shown page.
            searchItem?.collapseActionView()
            supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        }
        showRequestedPage(intent)
    }
    
    /** Shows what [intent] asks for: one of the tabs as it stands, a sub-screen of the setup tab, or nothing particular. */
    private fun showRequestedPage(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_SHOW_SETUP, false)) {
            selectSetupTab()
        } else if (intent.getBooleanExtra(EXTRA_SHOW_TRY_IT_OUT, false)) {
            tabs.selectTab(tabs.getTabAt(TAB_TRY_IT_OUT))
        }
        openDeepLink(intent)
    }
    
    /** Direct entry into a sub-screen (e.g. from a settings search); back still leads to the root. */
    private fun openDeepLink(intent: Intent) {
        SettingsScreens.byId(intent.getStringExtra(EXTRA_SCREEN))?.let { screen ->
            selectSetupTab()
            openScreen(screen, intent.getStringExtra(EXTRA_PREFERENCE_KEY))
        }
    }
    
    override fun onPreferenceStartFragment(caller: PreferenceFragmentCompat, pref: Preference): Boolean {
        val screen = SettingsScreens.byId(pref.extras.getString(SettingsFragment.ARG_SCREEN)) ?: return false
        openScreen(screen, null)
        return true
    }
    
    private fun openScreen(screen: SettingsScreen, preferenceKey: String?) {
        supportFragmentManager
            .beginTransaction()
            .replace(R.id.settings_container, SettingsFragment.newInstance(screen, preferenceKey))
            .addToBackStack(screen.id)
            .commit()
    }
    
    /**
     * Called by the resumed [SettingsFragment], also while its tab is hidden: toolbar title, up arrow and
     * search field follow the shown screen.
     */
    internal fun onScreenShown(screen: SettingsScreen?) {
        shownScreen = screen
        updateToolbar()
        // The root never comes back showing results of a search that is no longer open.
        if (screen == null && searchItem?.isActionViewExpanded != true) {
            rootFragment()?.showRootEntries()
        }
    }
    
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.settings_search, menu)
        val item = menu.findItem(R.id.settings_search)
        val searchView = item.actionView as SearchView
        searchView.queryHint = getString(R.string.settings_search_hint)
        searchView.maxWidth = Int.MAX_VALUE
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextChange(newText: String): Boolean {
                showSearchResults(newText)
                return true
            }
            
            override fun onQueryTextSubmit(query: String): Boolean {
                // Enter opens the top result.
                val top = searchIndex?.search(query, 1)?.firstOrNull()
                if (top != null) {
                    openSearchResult(top)
                } else {
                    searchView.clearFocus()
                }
                return true
            }
        })
        item.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem): Boolean {
                closeSearchOnBack.isEnabled = true
                return true
            }
            
            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                closeSearchOnBack.isEnabled = false
                rootFragment()?.showRootEntries()
                return true
            }
        })
        searchItem = item
        updateToolbar()
        pendingSearchQuery?.let { query ->
            pendingSearchQuery = null
            item.expandActionView()
            searchView.setQuery(query, false)
        }
        return true
    }
    
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_TAB, tabs.selectedTabPosition)
        val item = searchItem
        if (item != null && item.isActionViewExpanded) {
            outState.putString(STATE_SEARCH_QUERY, (item.actionView as SearchView).query.toString())
        }
    }
    
    private fun settingsFragment(): SettingsFragment? =
        supportFragmentManager.findFragmentById(R.id.settings_container) as? SettingsFragment
    
    /** The root page's fragment, if it is the one shown. */
    private fun rootFragment(): SettingsFragment? = settingsFragment()?.takeIf { it.isRoot }
    
    private fun refreshSearchResults() {
        val item = searchItem ?: return
        if (item.isActionViewExpanded) {
            showSearchResults((item.actionView as SearchView).query.toString())
        }
    }
    
    /** Replaces the root entries with the results for [query]; a blank query restores them. */
    private fun showSearchResults(query: String) {
        val fragment = rootFragment() ?: return
        if (query.isBlank()) {
            fragment.showRootEntries()
            return
        }
        // Not built yet: the index's ready callback re-runs the current query.
        val index = searchIndex ?: return
        fragment.showSearchResults(index.search(query))
    }
    
    /** Closes the search and opens [item]'s screen, scrolled to and highlighting its preference, or the setup wizard. */
    internal fun openSearchResult(item: SettingsSearchItem) {
        searchItem?.collapseActionView()
        if (item.screen == null) {
            startWizard()
        } else {
            openDeepLink(intentFor(this, item.screen, item.preferenceKey))
        }
    }
    
    /** D-672: opens the setup wizard at its first step. */
    internal fun startWizard() = startActivity(wizardIntent(this, WizardStep.entries.first()))
    
    override fun onResume() {
        super.onResume()
        tryItOut.refresh()
    }
    
    // The input-method picker is a dialog over this activity, so choosing a keyboard there does not pass
    // through onResume - the regained window focus is the cue to re-check the setup card instead.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            tryItOut.refresh()
        }
    }
    
    companion object {
        /** [SettingsScreen.id] of the sub-screen to open directly. */
        const val EXTRA_SCREEN = "de.froehlichmedia.adaptkey.settings.EXTRA_SCREEN"
        
        /** Optional preference key to scroll to (and briefly highlight) within [EXTRA_SCREEN]. */
        const val EXTRA_PREFERENCE_KEY = "de.froehlichmedia.adaptkey.settings.EXTRA_PREFERENCE_KEY"
        
        /** Whether to show the setup tab instead of the start tab, leaving its current screen as it is. */
        const val EXTRA_SHOW_SETUP = "de.froehlichmedia.adaptkey.settings.EXTRA_SHOW_SETUP"
        
        /** Whether to show the start tab, also if the activity is already open on the setup tab (D-725). */
        const val EXTRA_SHOW_TRY_IT_OUT = "de.froehlichmedia.adaptkey.settings.EXTRA_SHOW_TRY_IT_OUT"
        
        private const val STATE_SEARCH_QUERY = "search_query"
        private const val STATE_TAB = "tab"
        
        // The tabs' positions in activity_settings.xml.
        private const val TAB_TRY_IT_OUT = 0
        private const val TAB_SETUP = 1
        
        private const val APP_ICON_DP = 32f
        private const val ICON_GAP_DP = 12f
        
        /** A little smaller than in the list, so that it does not crowd the arrow and the title. */
        private const val SCREEN_ICON_DP = 24f
        
        /** @return an intent opening [screen] (above the root page), scrolled to [preferenceKey] if given */
        fun intentFor(context: Context, screen: SettingsScreen, preferenceKey: String? = null): Intent =
            Intent(context, SettingsActivity::class.java)
                .putExtra(EXTRA_SCREEN, screen.id)
                .putExtra(EXTRA_PREFERENCE_KEY, preferenceKey)
    }
    
    /**
     * Hosts every page of the hierarchy: without [ARG_SCREEN] the root page (one entry per
     * [SettingsScreens.all] screen), otherwise that screen's XML. All programmatic wiring below
     * null-checks its preference, so it applies on whichever screen declares the key.
     */
    class SettingsFragment : PreferenceFragmentCompat() {
        
        companion object {
            const val ARG_SCREEN = "screen"
            const val ARG_PREFERENCE_KEY = "preference_key"
            private const val KEY_FORGET_CODE_MODE_APPS = "d729_forget_code_mode_apps"
            private const val STATE_PENDING_CONTACTS_TOGGLE = "pending_contacts_toggle"
            
            /** The [LabeledSeekBarPreference]s: key to (labels array, values array); also indexed by the settings search. */
            internal val LABELED_SLIDERS: Map<String, Pair<Int, Int>> = mapOf(
                SettingsStore.KEY_AUTOCORRECT_AGGRESSIVENESS to
                    (R.array.d353_autocorrect_aggressiveness_labels to R.array.d353_autocorrect_aggressiveness_values),
                SettingsStore.KEY_AUTO_SPLIT_MODE to
                    (R.array.d352_auto_split_mode_labels to R.array.d352_auto_split_mode_values),
                SettingsStore.KEY_AUTO_MERGE_AGGRESSIVENESS to
                    (R.array.d391_auto_merge_aggressiveness_labels to R.array.d391_auto_merge_aggressiveness_values),
                SettingsStore.KEY_BACKSPACE_REPEAT_SPEED to
                    (R.array.d508_backspace_repeat_speed_labels to R.array.d508_backspace_repeat_speed_values)
            )
            
            /**
             * D-685: the plain sliders' display suffix for the snackbar/menu value text - the mock's
             * "410 ms" form (the user's call: with unit, mockgetreu). The days suffix is the one
             * localised unit (d685_suffix_days) and is resolved at display time; the C-01 weights
             * (hundredths of a float weight) and the two counters carry no unit. The Labeled sliders'
             * value text is their position label, resolved from the preference itself.
             */
            internal val SLIDER_VALUE_SUFFIXES: Map<String, String> = mapOf(
                SettingsStore.KEY_LONGPRESS_DELAY to " ms",
                SettingsStore.KEY_ALT_POPUP_HYSTERESIS_DP to " dp",
                SettingsStore.KEY_DOUBLE_TAP_DELAY to " ms",
                SettingsStore.KEY_BACKSPACE_REPEAT_INITIAL_DELAY to " ms",
                SettingsStore.KEY_SPACE_SWIPE_SCALE to " %",
                SettingsStore.KEY_FIELD_SWIPE_SCALE to " %",
                SettingsStore.KEY_SPACE_BELOW_NUMBER_ROW to " dp",
                SettingsStore.KEY_SPACE_ABOVE_SPACE_ROW to " dp",
                SettingsStore.KEY_BACKSPACE_EXTRA to " %",
                SettingsStore.KEY_SHIFT_EXTRA to " %",
                SettingsStore.KEY_RESORT_DELAY to " ms",
                SettingsStore.KEY_SHIFT_GRACE to " ms"
            )
            
            private const val HIGHLIGHT_ATTEMPTS = 20
            private const val HIGHLIGHT_RETRY_MS = 50L
            private const val HIGHLIGHT_DURATION_MS = 1400L
            private const val HIGHLIGHT_ALPHA = 80
            
            fun newInstance(screen: SettingsScreen, preferenceKey: String? = null): SettingsFragment =
                SettingsFragment().apply {
                    arguments = Bundle().apply {
                        putString(ARG_SCREEN, screen.id)
                        putString(ARG_PREFERENCE_KEY, preferenceKey)
                    }
                }
        }
        
        /** The shown sub-screen, or null on the root page. */
        private val screen: SettingsScreen?
            get() = SettingsScreens.byId(arguments?.getString(ARG_SCREEN))
        
        /** Whether this is the root page (which hosts the search results). */
        internal val isRoot: Boolean
            get() = screen == null
        
        /** The root page's own entries, kept while search results replace them. */
        private var rootEntries: PreferenceScreen? = null
        
        /** The deep-link target to highlight once the list is laid out. */
        private var pendingHighlightKey: String? = null
        
        /** The preference most recently highlighted. */
        @VisibleForTesting
        internal var lastHighlightedKey: String? = null
            private set
        
        // D-543: live-syncs the switches this screen renders with the keyboard-side extra-row
        // toggles - the extra row's glide toggle writes the same preference this screen shows, but
        // an androidx preference fragment does not re-read SharedPreferences on resume, so a screen
        // kept open across a keyboard-side toggle would render a stale switch (the reported "der
        // Toggle wirkt sich nicht auf die Settings aus"). Registered in the existing onResume /
        // unregistered in onPause (the documented androidx pattern; also sidesteps the framework's
        // weak listener storage), and the update only mirrors what the file already holds - the
        // framework's own re-write of the same value on setting isChecked is harmless.
        private val keyboardSideToggleListener =
            SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
                if (key == SettingsStore.KEY_GLIDE_TYPING_ENABLED) {
                    findPreference<SwitchPreferenceCompat>(SettingsStore.KEY_GLIDE_TYPING_ENABLED)
                        ?.isChecked = prefs.getBoolean(key, false)
                }
            }
        
        // D-191: must be registered unconditionally during Fragment initialisation (the documented
        // androidx.activity.result contract - registering it later, e.g. inside onCreatePreferences, would
        // risk missing the callback if the process is recreated mid-request).
        private val contactsPermissionLauncher: ActivityResultLauncher<String> =
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                val toggle = findPreference<SwitchPreferenceCompat>(pendingContactsToggleKey)
                if (granted) {
                    toggle?.isChecked = true
                } else {
                    toggle?.isChecked = false
                    Toast.makeText(requireContext(), R.string.d191_contacts_permission_denied, Toast.LENGTH_SHORT).show()
                }
            }
        
        // Which contacts switch (D-191 emails or contact names) asked for READ_CONTACTS; both share the launcher.
        private var pendingContactsToggleKey = SettingsStore.KEY_CONTACTS_SUGGESTIONS_ENABLED
        
        // D-685: the undo path re-applies a stored value through the same callChangeListener seam the
        // recorder listens on - suppressed there so the restore cannot record itself. The deliberate
        // programmatic applies (the menu's reset-to-default, the D-508 profile dialog) DO record; only
        // their snackbar is suppressed - the acting menu/dialog is their own visible confirmation.
        private var recordingSuppressed = false
        private var snackbarSuppressed = false
        
        /** The list's bottom padding before the snackbar grew it (plan §3's cover rule); -1 = not grown. */
        private var snackbarBasePadding = -1
        
        override fun onSaveInstanceState(outState: Bundle) {
            super.onSaveInstanceState(outState)
            outState.putString(STATE_PENDING_CONTACTS_TOGGLE, pendingContactsToggleKey)
        }
        
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            // Before inflating: the list preferences would otherwise persist their defaults over a legacy value.
            SettingsStore.migrateLegacyPrefs(SettingsStore.prefs(requireContext()))
            val screen = screen
            if (screen == null) {
                buildRootScreen()
                return
            }
            setPreferencesFromResource(screen.xmlRes, rootKey)
            // Only on first creation, so a recreated screen keeps the user's own scroll position.
            if (savedInstanceState == null) {
                arguments?.getString(ARG_PREFERENCE_KEY)?.let {
                    scrollToPreference(it)
                    pendingHighlightKey = it
                }
            }
            savedInstanceState?.getString(STATE_PENDING_CONTACTS_TOGGLE)?.let { pendingContactsToggleKey = it }
            // D-478: the system's per-app language screen only exists from Android 13 (API 33).
            findPreference<Preference>("d478_ui_language")?.isVisible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            
            // D-361-followup: monochrome glyph icons (GlyphIconDrawable) for the settings screen's own
            // sub-screen entry points, plus (v3) every PreferenceCategory header and two further individual
            // preferences the user specifically asked for by name - no longer strictly "sub-screens only",
            // the user extended scope directly. D-361-followup (v2): the original entry-point set drew from
            // the Mathematical Operators/Supplemental Arrows blocks, which read as thin, faint line-art
            // rather than proper icons on a real device - replaced with bolder, more solidly-shaped
            // characters from the Miscellaneous Symbols/Dingbats blocks (alongside GlyphIconDrawable's own
            // larger size/textSize). D-361-followup (v3): three icons are genuine colour emoji, not
            // monochrome symbols, per the user's own explicit request (flags for the two language-related
            // entries, a graduation cap for Learned Words) - a deliberate, disclosed exception to the
            // otherwise-monochrome set, not an oversight. D-361-followup (v4): the language-packs flag was a
            // hardcoded 🇩🇪 (arbitrary, since the app is not exclusively for German speakers) - now resolved
            // from the device's own system locale instead (SystemFlag), so it never needs picking again as
            // more languages/regions are used; the automatic-language-switch icon's own "Ausgangsflagge"
            // (starting flag) reuses the identical value, per the user's own explicit requirement that the
            // two stay in sync whenever one changes.
            val systemFlag = SystemFlag.glyph(resources.configuration.locales.get(0))
            mapOf(
                // Sub-screen entry points (unchanged from v2 unless noted).
                "k01_calibration" to "◎",
                "d280_language_packs" to systemFlag, // v3: was 文; v4: was a hardcoded 🇩🇪
                "c05_blacklist" to "✗",
                "d177_learned_words" to "🎓", // v3: was ✒ - the user's own "Akademiker-Hut" request
                "d142_credentials" to "⚿",
                "d677_snippets" to "✎",
                "d278_backup" to GlyphIconDrawable.DRUM,
                "d_diag_log" to "☰",
                "d89_feature_overview" to "ℹ",
                // D-361-followup (v3): a plain setting, not a sub-screen entry - the user asked for it by
                // name regardless ("Automatischer Sprachwechsel könnte eine Ligatur aus zwei Flaggen sein").
                // Unicode has no true single-glyph flag ligature, so this is simply two flag sequences drawn
                // as one string; GlyphIconDrawable's own shrink-to-fit keeps it from overflowing its bounds.
                // v4: the starting flag is now systemFlag too (was a hardcoded 🇩🇪); the target flag (English,
                // G-01's own "always available" language) stays fixed.
                "d398_sustained_language_switch_threshold" to "$systemFlag🇬🇧",
                // D-532: the glide-typing switch's own icon - the same wavy-dash glyph the extra row's
                // glide toggle button uses (ExtraRowView.GLIDE_ICON), so the setting and its keyboard
                // shortcut read as one function.
                "d516_glide_typing" to ExtraRowView.GLIDE_ICON,
                // Category headers (v3) - PreferenceCategory is a Preference too, and its own Material
                // layout already reserves the identical icon-frame column. The other topics' glyphs now
                // sit on their root entries (SettingsScreens).
                "cat_backup_group" to GlyphIconDrawable.DRUM,
                "cat_diagnostics_group" to "☰"
            ).forEach { (key, glyph) ->
                findPreference<Preference>(key)?.icon = GlyphIconDrawable(requireContext(), glyph)
            }
            
            // D-407/D-408: labels/values aren't XML attributes on LabeledSeekBarPreference (no custom-
            // attribute declaration exists for it, unlike ListPreference's built-in android:entries/
            // entryValues) - set here instead, the same place info_version/d89_feature_overview's own
            // programmatic setup lives.
            for ((key, arrays) in LABELED_SLIDERS) {
                setupLabeledSlider(key, arrays.first, arrays.second)
            }
            
            // D-685: records every slider's user changes (the accident-undo seam) and arms the rows'
            // long-press undo/reset menu. One walk over the inflated screen - no hand-kept key list
            // (the D-301 discipline): the seams ride on the preference instances, so anything
            // bypassing them (the backup import, the D-543 keyboard-side live sync, the calibration
            // writes) stays unrecorded by construction.
            wireSliders()
            
            // Read live from the actual installed package rather than a hand-maintained string resource,
            // which would inevitably drift out of sync with the real versionName in app/build.gradle.kts.
            findPreference<Preference>("info_version")?.summary = runCatching {
                requireContext().packageManager.getPackageInfo(requireContext().packageName, 0).versionName
            }.getOrNull()
            
            // D-192: appends a coloured "Learn more" hint to the feature-overview entry's own summary, so
            // it visibly reads as a link rather than blending into the surrounding plain-text preferences -
            // set programmatically (like info_version above) since a plain XML summary string cannot carry
            // a partial colour span on its own.
            findPreference<Preference>("d89_feature_overview")?.let { preference ->
                val base = getString(R.string.d89_summary)
                val learnMore = getString(R.string.d89_learn_more)
                val full = "$base\n\n$learnMore"
                preference.summary = SpannableString(full).apply {
                    setSpan(
                        ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.link_text)),
                        base.length + 2,
                        full.length,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
            }
            
            // D-508: the input-tempo profiles - an apply-once dialog over the delay/swipe sliders in this
            // category (apply-once, no persistent profile state; see [CalibrationProfile]).
            findPreference<Preference>("d508_calibration_profile")?.setOnPreferenceClickListener {
                showCalibrationProfileDialog()
                true
            }
            
            findPreference<Preference>("d679_fetchling")?.setOnPreferenceClickListener {
                BridgeUi.openFetchlingPage(requireContext())
                true
            }
            
            updateCalibrationSummary()
            
            // D-302: the C-04 highlight-colour preference shows its own colour as the summary's text
            // colour (and, via [onDisplayPreferenceDialog], as each dialog entry's text colour too) - a
            // direct visual preview instead of just a colour name.
            updateHighlightColorSummary()
            findPreference<ListPreference>(SettingsStore.KEY_HIGHLIGHT_COLOR)?.setOnPreferenceChangeListener { _, newValue ->
                updateHighlightColorSummary(newValue as String)
                true
            }
            
            // D-419: every plain ListPreference must show its own currently selected entry in the main
            // list, not only once its dialog is opened - explicit user request. c04_highlight_color above
            // already shows its current value (its own bespoke coloured-summary mechanism); every other
            // plain ListPreference in this screen goes through the shared helper below instead.
            setupListPreferenceCurrentValueSummary(SettingsStore.KEY_LEARNED_WORD_EXPIRY_WINDOW, R.string.d389_summary)
            // D-486: same treatment as the other plain ListPreferences.
            setupListPreferenceCurrentValueSummary(SettingsStore.KEY_BOTTOM_INSET_MODE, R.string.d486_summary)
            setupListPreferenceCurrentValueSummary(SettingsStore.KEY_KEYBOARD_HEIGHT, R.string.d681_keyboard_height_summary)
            setupListPreferenceCurrentValueSummary(SettingsStore.KEY_SPLIT_MODE, R.string.d716_split_summary)
            // D-507: same treatment as the other plain ListPreferences.
            setupListPreferenceCurrentValueSummary(SettingsStore.KEY_COMBINED_KEY_MODE, R.string.d507_combined_key_summary)
            setupListPreferenceCurrentValueSummary(SettingsStore.KEY_APOSTROPHE_KEY_MODE, R.string.d515_apostrophe_key_mode_summary)
            setupListPreferenceCurrentValueSummary(SettingsStore.KEY_KEYBOARD_SKIN, R.string.d644_keyboard_skin_summary)
            setupForeignWords()
            setupClipboardHistory()
            
            // D-191: the runtime permission dialog only appears the moment the user actually opts in here,
            // never proactively - turning the toggle on with the permission not yet granted blocks the
            // immediate switch flip (returning false) and requests it instead; the launcher callback above
            // resolves the switch to its final state once Android answers. Already-granted (the ordinary
            // case once turned on before) and turning it off both go straight through - neither needs the
            // system dialog, and a previously-granted permission is never asked for again.
            // The contact-names switch shares the same flow.
            for (key in listOf(SettingsStore.KEY_CONTACTS_SUGGESTIONS_ENABLED, SettingsStore.KEY_CONTACT_NAMES_ENABLED)) {
                findPreference<SwitchPreferenceCompat>(key)?.setOnPreferenceChangeListener { _, newValue ->
                    val wantsOn = newValue as Boolean
                    val alreadyGranted = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_CONTACTS) ==
                        PackageManager.PERMISSION_GRANTED
                    if (wantsOn && !alreadyGranted) {
                        pendingContactsToggleKey = key
                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        false
                    } else {
                        true
                    }
                }
            }
        }
        
        /** The root page: the setup wizard (D-672), then one entry per sub-screen, with its glyph and a summary of its contents. */
        private fun buildRootScreen() {
            val context = preferenceManager.context
            // Inflating every screen once persists their XML defaults, as opening the former single page
            // did - backups (which export prefs.all) then include settings on never-opened screens.
            for (screen in SettingsScreens.all) {
                preferenceManager.inflateFromResource(context, screen.xmlRes, null)
            }
            val root = preferenceManager.createPreferenceScreen(context)
            root.addPreference(Preference(context).apply {
                key = SettingsScreens.WIZARD_KEY
                setTitle(R.string.onboarding_replay_title)
                setSummary(R.string.onboarding_replay_summary)
                icon = GlyphIconDrawable(context, SettingsScreens.WIZARD_GLYPH)
                setOnPreferenceClickListener {
                    (activity as? SettingsActivity)?.startWizard()
                    true
                }
            })
            for (child in SettingsScreens.childrenOf(null)) {
                root.addPreference(Preference(context).apply {
                    key = child.id
                    setTitle(child.titleRes)
                    setSummary(child.summaryRes)
                    icon = GlyphIconDrawable(context, child.glyph)
                    fragment = SettingsFragment::class.java.name
                    extras.putString(ARG_SCREEN, child.id)
                })
            }
            preferenceScreen = root
            rootEntries = root
        }
        
        /** Shows [results] (or a "nothing found" row) in place of the root entries. */
        internal fun showSearchResults(results: List<SettingsSearchItem>) {
            val context = preferenceManager.context
            val accent = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.GRAY)
            val screen = preferenceManager.createPreferenceScreen(context)
            if (results.isEmpty()) {
                screen.addPreference(Preference(context).apply {
                    setTitle(R.string.settings_search_no_results)
                    isSelectable = false
                })
            }
            for (item in results) {
                screen.addPreference(Preference(context).apply {
                    title = item.title
                    summary = SpannableStringBuilder().apply {
                        if (item.breadcrumb.isNotEmpty()) {
                            append(item.breadcrumb, ForegroundColorSpan(accent), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                            if (item.summary.isNotEmpty()) {
                                append('\n')
                            }
                        }
                        append(item.summary)
                    }
                    icon = GlyphIconDrawable(context, item.screen?.glyph ?: SettingsScreens.WIZARD_GLYPH)
                    isPersistent = false
                    setOnPreferenceClickListener {
                        (activity as? SettingsActivity)?.openSearchResult(item)
                        true
                    }
                })
            }
            preferenceScreen = screen
        }
        
        /** Restores the root entries after a search. */
        internal fun showRootEntries() {
            val root = rootEntries ?: return
            if (preferenceScreen !== root) {
                preferenceScreen = root
            }
        }
        
        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            pendingHighlightKey?.let { key ->
                pendingHighlightKey = null
                highlightPreference(key, 0)
            }
        }
        
        /** Flashes [key]'s row once the scroll has brought it on screen (retrying while it is laid out). */
        private fun highlightPreference(key: String, attempt: Int) {
            val list = listView ?: return
            list.postDelayed({
                val position = (list.adapter as? PreferenceGroup.PreferencePositionCallback)
                    ?.getPreferenceAdapterPosition(key) ?: -1
                val row = list.findViewHolderForAdapterPosition(position)?.itemView
                when {
                    position < 0 -> Unit
                    row != null -> flash(list, row, position, key)
                    attempt < HIGHLIGHT_ATTEMPTS -> highlightPreference(key, attempt + 1)
                }
            }, HIGHLIGHT_RETRY_MS)
        }
        
        /** Two short pulses of the theme's primary colour over [row], stopped once the row shows another position. */
        private fun flash(list: RecyclerView, row: View, position: Int, key: String) {
            lastHighlightedKey = key
            val overlay = ColorDrawable(MaterialColors.getColor(row, androidx.appcompat.R.attr.colorPrimary))
            overlay.alpha = 0
            row.foreground = overlay
            ValueAnimator.ofInt(0, HIGHLIGHT_ALPHA, 0, HIGHLIGHT_ALPHA, 0).apply {
                duration = HIGHLIGHT_DURATION_MS
                addUpdateListener {
                    // Scrolled away or recycled for another preference.
                    if (list.getChildAdapterPosition(row) != position) {
                        it.cancel()
                    } else {
                        overlay.alpha = it.animatedValue as Int
                    }
                }
                doOnEnd {
                    if (row.foreground === overlay) {
                        row.foreground = null
                    }
                }
                start()
            }
        }
        
        // ── D-685: the sliders' accident undo ──────────────────────────────────────────────────
        
        /**
         * D-685: arms every slider of this screen with the two accident-undo seams - the change
         * recorder (fed by [Preference.callChangeListener], which only the UI paths fire) and the
         * row's long-press menu. Plain [SeekBarPreference]s and [LabeledSeekBarPreference]s alike
         * (the Labeled type extends [Preference] directly, so it needs its own branch); categories
         * are walked recursively. The root page carries no sliders and walks an empty set.
         */
        private fun wireSliders(group: PreferenceGroup = preferenceScreen) {
            for (index in 0 until group.preferenceCount) {
                val preference = group.getPreference(index)
                if (preference is PreferenceGroup) {
                    wireSliders(preference)
                } else if (preference is SeekBarPreference || preference is LabeledSeekBarPreference) {
                    installSliderSeams(preference)
                }
            }
        }
        
        private fun installSliderSeams(preference: Preference) {
            preference.setOnPreferenceChangeListener { changing, newValue ->
                if (!recordingSuppressed) {
                    // callChangeListener fires BEFORE the persist - storedValueOf still reads the
                    // previous value, exactly what a fresh burst's start must capture.
                    SettingsChangeHistory.record(
                        changing.key,
                        storedValueOf(changing),
                        newValue.toString(),
                        System.currentTimeMillis()
                    )
                    if (!snackbarSuppressed) {
                        showChangeSnackbar(changing, formatSliderValue(changing, newValue.toString()))
                    }
                }
                true
            }
            // androidx Preference has no long-click seam (plan correction, found by the compiler:
            // setOnPreferenceLongClickListener does not exist in preference 1.2.1) - the hook rides
            // the slider classes' own row binding instead (SliderRowLongPress).
            (preference as? SliderRowLongPress)?.onRowLongPress = {
                showSliderMenu(preference)
            }
        }
        
        /** The stored value of [preference] as the history sees it (plain sliders: decimal string). */
        @VisibleForTesting
        internal fun storedValueOf(preference: Preference): String = when (preference) {
            is LabeledSeekBarPreference -> preference.storedValue()
            is SeekBarPreference -> preference.value.toString()
            else -> ""
        }
        
        /** The display text for a stored slider value - the mock's "410 ms" / the label's own word. */
        @VisibleForTesting
        internal fun formatSliderValue(preference: Preference, stored: String): String = when (preference) {
            is LabeledSeekBarPreference -> preference.displayValue(stored) ?: stored
            is SeekBarPreference -> stored + suffixFor(preference.key)
            else -> stored
        }
        
        private fun suffixFor(key: String): String = when (key) {
            SettingsStore.KEY_PENDING_BLACKLIST_EXPIRY_DAYS -> " " + getString(R.string.d685_suffix_days)
            else -> SLIDER_VALUE_SUFFIXES[key] ?: ""
        }
        
        /**
         * D-685: the change snackbar - the undo offer shown at the very moment a slider change
         * persists, and the same method [onResume] calls for the re-show after the accidental swipe
         * carried the user out of the app. The bottom-slider rule (plan §3): while the snackbar is
         * up, the list gains the snackbar's height as bottom padding, and the changed row is
         * scrolled above it only when it would actually be covered - the snackbar never overlays
         * the row just changed, so the bottom-most slider stays operable.
         */
        private fun showChangeSnackbar(preference: Preference, newValueText: String) {
            val list = listView ?: return
            val title = preference.title ?: return
            val key = preference.key
            val snackbar = Snackbar.make(
                list,
                getString(R.string.d685_snackbar_changed, title, newValueText),
                Snackbar.LENGTH_LONG
            )
            snackbar.setAction(R.string.d685_undo) { undoSlider(key) }
            snackbar.addCallback(object : Snackbar.Callback() {
                override fun onShown(shown: Snackbar) {
                    if (snackbarBasePadding < 0) {
                        snackbarBasePadding = list.paddingBottom
                    }
                    list.updatePadding(bottom = snackbarBasePadding + shown.view.height)
                    keepChangedRowVisible(key, shown.view)
                }
                
                override fun onDismissed(dismissed: Snackbar, event: Int) {
                    if (snackbarBasePadding >= 0) {
                        list.updatePadding(bottom = snackbarBasePadding)
                        snackbarBasePadding = -1
                    }
                }
            })
            snackbar.show()
        }
        
        /** Scrolls [key]'s row above [snackbarView] only when the snackbar would cover it, then flashes it. */
        private fun keepChangedRowVisible(key: String, snackbarView: View) {
            val list = listView ?: return
            val position = (list.adapter as? PreferenceGroup.PreferencePositionCallback)
                ?.getPreferenceAdapterPosition(key) ?: return
            val row = list.findViewHolderForAdapterPosition(position)?.itemView ?: return
            val rowLocation = IntArray(2)
            row.getLocationInWindow(rowLocation)
            val barLocation = IntArray(2)
            snackbarView.getLocationInWindow(barLocation)
            val overlap = rowLocation[1] + row.height - barLocation[1]
            if (overlap > 0) {
                list.smoothScrollBy(0, overlap + list.height / 20)
            }
            highlightPreference(key, 0)
        }
        
        /**
         * D-685: the undo itself - restores the burst's START value (the value before the burst's
         * first grab, per the user's own rule - never an intermediate result) through the ordinary
         * seam, suppressed so it cannot record itself, and consumes the entry. The snackbar's
         * dismissal rides the action tap; its padding callback restores the list's bottom padding.
         */
        @VisibleForTesting
        internal fun undoSlider(key: String) {
            val entry = SettingsChangeHistory.entry(key) ?: return
            val preference = findPreference<Preference>(key) ?: return
            recordingSuppressed = true
            try {
                when (preference) {
                    is LabeledSeekBarPreference -> {
                        val index = preference.values.indexOf(entry.startValue)
                        if (index >= 0) {
                            preference.setIndex(index, notify = true)
                        }
                    }
                    is SeekBarPreference -> {
                        entry.startValue.toIntOrNull()?.let { value ->
                            if (preference.callChangeListener(value)) {
                                preference.setValue(value)
                            }
                        }
                    }
                }
            } finally {
                recordingSuppressed = false
            }
            SettingsChangeHistory.consume(key)
        }
        
        /**
         * D-685: the long-press menu's "reset to default" - the XML default (the single source, the
         * `DEF_*` constants are deliberately not consulted) applied as a fresh recorded burst entry,
         * so the menu's own "Rückgängig" afterwards restores the value the user had before the
         * reset. Recorded, but deliberately without a snackbar: the acting menu is the confirmation.
         */
        private fun resetSliderToDefault(preference: SeekBarPreference) {
            val storedDefault = SliderDefaults.get(preference.key) ?: return
            snackbarSuppressed = true
            try {
                when (preference) {
                    is LabeledSeekBarPreference -> {
                        val index = preference.values.indexOf(storedDefault)
                        if (index >= 0) {
                            preference.setIndex(index, notify = true)
                        }
                    }
                    else -> {
                        storedDefault.toIntOrNull()?.let { value ->
                            if (preference.callChangeListener(value)) {
                                preference.setValue(value)
                            }
                        }
                    }
                }
            } finally {
                snackbarSuppressed = false
            }
        }
        
        /**
         * D-685: the rows' long-press menu, anchored at the pressed row itself (a long-press only
         * ever happens on a visible row, so the view holder exists). "Rückgängig" restores the
         * burst's start, "Standard" the XML default - each offered only when it actually differs
         * from the current value, and the menu never opens empty.
         */
        private fun showSliderMenu(preference: Preference) {
            val list = listView ?: return
            val position = (list.adapter as? PreferenceGroup.PreferencePositionCallback)
                ?.getPreferenceAdapterPosition(preference.key) ?: return
            val row = list.findViewHolderForAdapterPosition(position)?.itemView ?: return
            val stored = storedValueOf(preference)
            val popup = PopupMenu(requireContext(), row, menuAnchorGravity(row, list))
            var offered = 0
            SettingsChangeHistory.entry(preference.key)?.let { entry ->
                if (entry.startValue != stored) {
                    popup.menu.add(
                        getString(R.string.d685_menu_undo, formatSliderValue(preference, entry.startValue))
                    ).setOnMenuItemClickListener {
                        undoSlider(preference.key)
                        true
                    }
                    offered++
                }
            }
            SliderDefaults.get(preference.key)?.let { storedDefault ->
                if (storedDefault != stored) {
                    popup.menu.add(
                        getString(R.string.d685_menu_default, formatSliderValue(preference, storedDefault))
                    ).setOnMenuItemClickListener {
                        if (preference is SeekBarPreference) {
                            resetSliderToDefault(preference)
                        }
                        true
                    }
                    offered++
                }
            }
            if (offered > 0) {
                popup.show()
            }
        }
        
        /** A menu anchored at a row in the list's lower half drops upward, staying on screen. */
        private fun menuAnchorGravity(row: View, list: RecyclerView): Int {
            val rowLocation = IntArray(2)
            row.getLocationInWindow(rowLocation)
            val listLocation = IntArray(2)
            list.getLocationInWindow(listLocation)
            val rowIsInLowerHalf = rowLocation[1] + row.height / 2 > listLocation[1] + list.height / 2
            return if (rowIsInLowerHalf) {
                Gravity.TOP or Gravity.START
            } else {
                Gravity.NO_GRAVITY
            }
        }
        
        /**
         * D-407/D-408: wires a [LabeledSeekBarPreference]'s [LabeledSeekBarPreference.labels]/
         * [LabeledSeekBarPreference.values] from the given string-array resources - shared by every such
         * slider in this screen (C-22 autocorrect, D-352 word splitting, D-391 cross-word merge) rather than
         * duplicated per site.
         * 
         * @param key the preference's own key
         * @param labelsRes the localised, displayed labels array (slider order)
         * @param valuesRes the persisted value array, same order as [labelsRes]
         */
        private fun setupLabeledSlider(key: String, labelsRes: Int, valuesRes: Int) {
            findPreference<LabeledSeekBarPreference>(key)?.apply {
                labels = resources.getStringArray(labelsRes).toList()
                values = resources.getStringArray(valuesRes).toList()
            }
        }
        
        /**
         * D-302: intercepts the C-04 highlight-colour preference's own dialog to show each entry in its
         * own colour instead of the default [ListPreference] dialog's plain-text list; every other
         * preference dialog is untouched.
         */
        override fun onDisplayPreferenceDialog(preference: Preference) {
            if (preference.key == SettingsStore.KEY_HIGHLIGHT_COLOR && preference is ListPreference) {
                showHighlightColorDialog(preference)
                return
            }
            super.onDisplayPreferenceDialog(preference)
        }
        
        override fun onResume() {
            super.onResume()
            // D-543: live-sync for the keyboard-side extra-row toggles (the glide switch) - see
            // keyboardSideToggleListener's own KDoc.
            preferenceManager.sharedPreferences
                ?.registerOnSharedPreferenceChangeListener(keyboardSideToggleListener)
            val host = activity as? SettingsActivity
            host?.onScreenShown(screen)
            // D-237: refreshes after returning from CalibrationActivity with a newly (or re-)chosen style -
            // onCreatePreferences() alone would only ever show whatever was current the moment the screen
            // was first built.
            updateCalibrationSummary()
            // D-729: an app may have been remembered or forgotten on the keyboard meanwhile.
            showCodeModeApps()
            // D-433-followup: identical reasoning for Tier3ModelPreference's own status-aware setup button -
            // the install state only ever changes via the separate Tier3ModelActivity, so returning from it
            // must re-bind this row's view to pick up a fresh Tier3ModelStorage.isModelInstalled() read.
            findPreference<Tier3ModelPreference>("c06_model")?.refresh()
            if (host?.isSetupShown == true) {
                onShown()
            }
        }
        
        /** D-694: whenever the screen is shown, as the counters may have changed while the user was typing elsewhere. */
        private fun showLlmStatistics() {
            val group = findPreference<PreferenceCategory>("cat_llm_statistics_group") ?: return
            group.removeAll()
            val rows = LlmStatisticsText.rows(requireContext()).ifEmpty { listOf(null to getString(R.string.d694_stats_none)) }
            for ((label, value) in rows) {
                group.addPreference(Preference(preferenceManager.context).apply {
                    title = label
                    summary = value
                    isSelectable = false
                    isPersistent = false
                    isSingleLineTitle = false
                })
            }
        }
        
        /** The resumed screen became visible to the user: on resume, or when its tab is switched to (D-671). */
        internal fun onShown() {
            showLlmStatistics()
            // D-685: the accident moment is the swipe LEAVING the app - the re-show of the newest
            // unconsumed change on return is the undo offer exactly when it is needed (plan §3).
            // Dismiss deliberately does not consume: the entry stays until acted on, expired, or
            // cleared by a bulk writer, so a second return within the window offers it again. The
            // screen holding the changed slider is the one showing it (the root page has none).
            SettingsChangeHistory.reShowCandidate(System.currentTimeMillis())?.let { (key, entry) ->
                val preference = findPreference<Preference>(key) ?: return@let
                showChangeSnackbar(preference, formatSliderValue(preference, entry.lastValue))
            }
        }
        
        override fun onPause() {
            // D-543: the mirror of onResume's own registration - unregistering here (not onDestroy)
            // keeps the listener out of the framework's weak storage while the screen is gone.
            preferenceManager.sharedPreferences
                ?.unregisterOnSharedPreferenceChangeListener(keyboardSideToggleListener)
            super.onPause()
        }
        
        /**
         * D-237: appends the currently selected typing style to the `k01_calibration` entry's summary
         * (programmatic, like [onCreatePreferences]'s own `info_version`/`d89_feature_overview` handling
         * above - a plain XML summary string cannot carry a runtime-read value on its own).
         */
        private fun updateCalibrationSummary() {
            val pattern = OffsetStore.loadDetectedPattern(requireContext())
            val base = getString(R.string.k01_summary)
            val current = getString(R.string.k01_current_style, getString(patternLabelRes(pattern)))
            findPreference<Preference>("k01_calibration")?.summary = "$base\n$current"
        }
        
        private fun patternLabelRes(pattern: TypingPattern): Int {
            return when (pattern) {
                TypingPattern.LEFT_INDEX_FINGER -> R.string.t04_pattern_left_index
                TypingPattern.RIGHT_INDEX_FINGER -> R.string.t04_pattern_right_index
                TypingPattern.LEFT_THUMB -> R.string.t04_pattern_left_thumb
                TypingPattern.RIGHT_THUMB -> R.string.t04_pattern_right_thumb
                TypingPattern.TWO_THUMBS -> R.string.t04_pattern_two_thumbs
                TypingPattern.UNKNOWN -> R.string.t04_pattern_unknown
            }
        }
        
        /**
         * D-508: the input-tempo profile picker. Applying writes the profiled values into the existing
         * delay/swipe preferences (apply-once, no persistent profile state - see [CalibrationProfile]);
         * the resident service picks the change up live through its own preference listener, and a later
         * manual slider change simply overrides the profiled values.
         */
        private fun showCalibrationProfileDialog() {
            val labels = arrayOf(
                getString(R.string.d508_profile_standard),
                getString(R.string.d508_profile_deliberate),
                getString(R.string.d508_profile_quick)
            )
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.d508_profile_title)
                .setItems(labels) { _, which ->
                    val profile = when (which) {
                        0 -> CalibrationProfile.STANDARD
                        1 -> CalibrationProfile.DELIBERATE
                        else -> CalibrationProfile.QUICK
                    }
                    applyCalibrationProfile(profile)
                    Toast.makeText(requireContext(), R.string.d508_profile_applied, Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        
        /**
         * D-685 V2 (the question round's decision): the profile apply goes through the slider
         * instances - [Preference.callChangeListener] first, so the D-685 recorder records each
         * profiled slider as a fresh burst entry and an applied profile is undoable via the rows'
         * long-press menu. Their snackbar is deliberately suppressed: the dialog's own "applied"
         * toast is the confirmation, and five stacked undo offers for one deliberate tap would be
         * noise. [androidx.preference.SeekBarPreference.setValue] persists and the visible rows
         * re-render through the library's own notify path - the old `editor.putInt` bulk write the
         * recorder could never see is gone.
         */
        private fun applyCalibrationProfile(profile: CalibrationProfile) {
            snackbarSuppressed = true
            try {
                for ((key, value) in CalibrationProfile.settingsFor(profile)) {
                    val preference = findPreference<SeekBarPreference>(key) ?: continue
                    if (preference.callChangeListener(value)) {
                        preference.setValue(value)
                    }
                }
            } finally {
                snackbarSuppressed = false
            }
        }
        
        /**
         * D-302: colours the C-04 preference row's own summary in the currently selected highlight
         * colour, so the label itself previews what it names (no colour for the "no highlighting"
         * sentinel, whose entry has nothing to preview).
         * 
         * @param value the newly chosen stored value, or null to re-derive from the preference's current
         *        (already-persisted) value - used both from [onCreatePreferences] and from the preference's
         *        own change listener
         */
        private fun updateHighlightColorSummary(value: String? = null) {
            val preference = findPreference<ListPreference>(SettingsStore.KEY_HIGHLIGHT_COLOR) ?: return
            val current = value ?: preference.value ?: return
            val index = preference.findIndexOfValue(current)
            val label = if (index >= 0) preference.entries[index].toString() else current
            val color = colorForEntryValue(current)
            preference.summary = if (color != null) {
                SpannableString(label).apply {
                    setSpan(ForegroundColorSpan(color), 0, label.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            } else {
                label
            }
        }
        
        /**
         * D-419: wires [key]'s summary to show its own static description plus the currently selected
         * entry's label - the initial render here, and a change listener that keeps it live afterwards,
         * mirroring [updateCalibrationSummary]'s own "base description + live current value" shape (that
         * one is a plain [Preference], not a [ListPreference], so it cannot share this exact helper).
         * 
         * @param key the [ListPreference]'s own key
         * @param baseSummaryRes the setting's own static description string resource
         */
        private fun setupListPreferenceCurrentValueSummary(key: String, baseSummaryRes: Int) {
            updateListPreferenceCurrentValueSummary(key, baseSummaryRes)
            findPreference<ListPreference>(key)?.setOnPreferenceChangeListener { _, newValue ->
                updateListPreferenceCurrentValueSummary(key, baseSummaryRes, newValue as String)
                true
            }
        }
        
        /**
         * D-684: the level for foreign words, the second language that belongs to [ForeignWordLevel.SUGGEST] only, and the automatic
         * switch, which has no effect at [ForeignWordLevel.CORRECT].
         */
        private fun setupForeignWords() {
            val levels = findPreference<ListPreference>(SettingsStore.KEY_FOREIGN_WORDS) ?: return
            val languages = findPreference<ListPreference>(SettingsStore.KEY_SECOND_LANGUAGE) ?: return
            val installed = (InstalledLanguagesStore.load(requireContext()) + Language.ENGLISH).sorted()
            val hasChoice = installed.size > 1
            languages.entries = installed.map { it.endonym }.toTypedArray()
            languages.entryValues = installed.map { it.code }.toTypedArray()
            languages.isEnabled = hasChoice
            if (hasChoice) {
                val chosen = languages.value?.let(Language::fromCode)
                val current = SecondLanguage.of(chosen, installed.toSet(), ActiveLanguageStore.load(requireContext())) ?: chosen
                setupListPreferenceCurrentValueSummary(SettingsStore.KEY_SECOND_LANGUAGE, R.string.d684_second_language_summary)
                updateListPreferenceCurrentValueSummary(SettingsStore.KEY_SECOND_LANGUAGE, R.string.d684_second_language_summary, current?.code)
            } else {
                languages.setSummary(R.string.d684_second_language_none)
            }
            
            fun show(level: ForeignWordLevel) {
                languages.isVisible = level == ForeignWordLevel.SUGGEST
                findPreference<Preference>(SettingsStore.KEY_SUSTAINED_LANGUAGE_SWITCH_THRESHOLD)?.isEnabled = level.isProtecting
            }
            show(ForeignWordLevel.fromKey(levels.value))
            updateListPreferenceCurrentValueSummary(SettingsStore.KEY_FOREIGN_WORDS, R.string.d684_foreign_words_summary)
            levels.setOnPreferenceChangeListener { _, newValue ->
                updateListPreferenceCurrentValueSummary(SettingsStore.KEY_FOREIGN_WORDS, R.string.d684_foreign_words_summary, newValue as String)
                show(ForeignWordLevel.fromKey(newValue))
                true
            }
        }
        
        /** D-676: the clipboard history's switch and how long clips are kept, which only matters while it is on. */
        private fun setupClipboardHistory() {
            val history = findPreference<SwitchPreferenceCompat>(SettingsStore.KEY_CLIPBOARD_HISTORY) ?: return
            val retention = findPreference<ListPreference>(SettingsStore.KEY_CLIPBOARD_RETENTION) ?: return
            setupListPreferenceCurrentValueSummary(SettingsStore.KEY_CLIPBOARD_RETENTION, R.string.d676_retention_summary)
            retention.isVisible = history.isChecked
            history.setOnPreferenceChangeListener { _, newValue ->
                retention.isVisible = newValue == true
                if (newValue != true) {
                    // The keyboard does it as well, but it need not be running.
                    ClipboardHistoryStore.deleteFile(requireContext())
                }
                true
            }
        }
        
        /** D-729: forgets all apps that start in code mode, and shows how many there are. */
        private fun showCodeModeApps() {
            val preference = findPreference<Preference>(KEY_FORGET_CODE_MODE_APPS) ?: return
            val apps = CodeModeAppStore.of(requireContext())
            preference.summary = getString(R.string.d729_forget_summary, apps.size)
            preference.isEnabled = apps.size > 0
            preference.setOnPreferenceClickListener {
                apps.clear()
                showCodeModeApps()
                true
            }
        }
        
        /**
         * D-419-followup: the "Currently: X" line is rendered fully bold, so it visibly stands apart from
         * the plain-text description above it instead of blending in - explicit user request.
         * 
         * @param key the [ListPreference]'s own key
         * @param baseSummaryRes the setting's own static description string resource
         * @param value the newly chosen stored value, or null to re-derive from the preference's current
         *        (already-persisted) value - the same parameter shape [updateHighlightColorSummary] uses
         */
        private fun updateListPreferenceCurrentValueSummary(key: String, baseSummaryRes: Int, value: String? = null) {
            val preference = findPreference<ListPreference>(key) ?: return
            val current = value ?: preference.value ?: return
            val index = preference.findIndexOfValue(current)
            val label = if (index >= 0) preference.entries[index] else current
            val base = getString(baseSummaryRes)
            val currentLine = getString(R.string.pref_current_value, label)
            val full = "$base\n$currentLine"
            preference.summary = SpannableString(full).apply {
                setSpan(StyleSpan(Typeface.BOLD), base.length + 1, full.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        
        /**
         * D-302: shows the C-04 colour list as a plain [AlertDialog] (bypassing the default
         * [ListPreference] dialog flow entirely) whose [android.widget.CheckedTextView] rows are tinted in
         * their own colour via a custom [ArrayAdapter]. Applying a choice goes through
         * [Preference.callChangeListener] / [ListPreference.setValue] exactly like the standard dialog
         * would, so persistence and [updateHighlightColorSummary] (wired as the change listener in
         * [onCreatePreferences]) both still fire normally.
         * 
         * @param preference the C-04 list preference
         */
        private fun showHighlightColorDialog(preference: ListPreference) {
            val entries = preference.entries ?: return
            val entryValues = preference.entryValues ?: return
            val defaultTextColor = resolveDefaultListItemTextColor()
            val adapter = object : ArrayAdapter<CharSequence>(requireContext(), android.R.layout.simple_list_item_single_choice, entries) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val view = super.getView(position, convertView, parent) as CheckedTextView
                    view.setTextColor(colorForEntryValue(entryValues[position].toString()) ?: defaultTextColor)
                    return view
                }
            }
            AlertDialog.Builder(requireContext())
                .setTitle(preference.title)
                .setSingleChoiceItems(adapter, preference.findIndexOfValue(preference.value)) { dialog, which ->
                    val value = entryValues[which].toString()
                    if (preference.callChangeListener(value)) {
                        preference.value = value
                    }
                    dialog.dismiss()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        
        /**
         * @param value a C-04 stored entry value
         * @return the parsed ARGB colour, or null for the "no highlighting" sentinel / an unparseable value
         */
        private fun colorForEntryValue(value: String): Int? {
            if (value == SettingsStore.NO_HIGHLIGHT_VALUE) {
                return null
            }
            return runCatching { Color.parseColor(value) }.getOrNull()
        }
        
        /** @return the current theme's own default alert-dialog list-item text colour. */
        private fun resolveDefaultListItemTextColor(): Int {
            val typedValue = TypedValue()
            val resolved = requireContext().theme.resolveAttribute(android.R.attr.textColorAlertDialogListItem, typedValue, true)
            if (!resolved) {
                return ContextCompat.getColor(requireContext(), android.R.color.black)
            }
            return if (typedValue.resourceId != 0) ContextCompat.getColor(requireContext(), typedValue.resourceId) else typedValue.data
        }
    }
}
