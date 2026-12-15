package org.snrkl.magicearthintent.ui.controlpanel

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.content.pm.verify.domain.DomainVerificationManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snrkl.magicearthintent.link.FailureReason
import org.snrkl.magicearthintent.link.LinkFamily
import org.snrkl.magicearthintent.link.LinkPipeline
import org.snrkl.magicearthintent.link.hasNetworkPermission
import org.snrkl.magicearthintent.settings.DefaultAction
import org.snrkl.magicearthintent.settings.FallbackMode
import org.snrkl.magicearthintent.settings.SettingsRepository
import org.snrkl.magicearthintent.target.MagicEarthLauncher

/** Control Panel View Model: state holder for the Control Panel. */
class ControlPanelViewModel(application: Application) : AndroidViewModel(application) {

    /** Live system state, re-read on every resume (the user may have changed Open by default). */
    data class SystemState(
        val magicEarthInstalled: Boolean = false,
        /** Host -> DomainVerificationUserState.DOMAIN_STATE_*; a host is absent while its Link Family is off. */
        val hostStates: Map<String, Int> = emptyMap(),
        val familyEnabled: Map<LinkFamily, Boolean> = LinkFamily.entries.associateWith { true },
        /** Whether this app may use the network (GrapheneOS Network permission). Short links need it. */
        val networkAllowed: Boolean = true,
        /**
         * Host -> (package, label) of another app that Android sends the host's links to instead of
         * this one, other than the default browser. Typically a verified App Link owner, which always
         * wins over a user approval (goo.gl is held by Google Photos).
         */
        val hostOwners: Map<String, Pair<String, String>> = emptyMap(),
    )

    /** Link Tester state. */
    data class TesterState(
        val input: String = "",
        val running: Boolean = false,
        val outcome: LinkPipeline.Outcome? = null,
    )

    private val app get() = getApplication<Application>()
    private val settings = SettingsRepository(application)
    private val pipeline = LinkPipeline(MagicEarthLauncher, networkAllowed = { app.hasNetworkPermission() })

    val defaultAction: StateFlow<DefaultAction> =
        settings.defaultAction.stateIn(viewModelScope, SharingStarted.Eagerly, DefaultAction.ShowPlace)
    val fallbackMode: StateFlow<FallbackMode> =
        settings.fallbackMode.stateIn(viewModelScope, SharingStarted.Eagerly, FallbackMode.Alert)

    private val _system = MutableStateFlow(SystemState())
    val system: StateFlow<SystemState> = _system.asStateFlow()

    private val _tester = MutableStateFlow(TesterState())
    val tester: StateFlow<TesterState> = _tester.asStateFlow()

    /** The in-app changelog: the repo-root CHANGELOG.md, packaged as an asset at build time. */
    val changelog: String by lazy {
        runCatching { app.assets.open("CHANGELOG.md").bufferedReader().use { it.readText() } }.getOrDefault("")
    }

    fun refresh() {
        _system.value = SystemState(
            magicEarthInstalled = isInstalled(MagicEarthLauncher.packageName),
            hostStates = hostStates(),
            familyEnabled = LinkFamily.entries.associateWith { it.isEnabled(app) },
            networkAllowed = app.hasNetworkPermission(),
            hostOwners = hostOwners(),
        )
    }

    fun setDefaultAction(value: DefaultAction) {
        viewModelScope.launch { settings.setDefaultAction(value) }
    }

    fun setFallbackMode(value: FallbackMode) {
        viewModelScope.launch { settings.setFallbackMode(value) }
    }

    fun setFamilyEnabled(family: LinkFamily, enabled: Boolean) {
        family.setEnabled(app, enabled)
        refresh()
    }

    fun onTesterInput(value: String) {
        _tester.update { it.copy(input = value, outcome = null) }
    }

    fun runTest() {
        val input = _tester.value.input
        if (input.isBlank()) return
        _tester.update { it.copy(running = true, outcome = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                pipeline.process(input, defaultAction.value, fallbackMode.value)
            }
            _tester.update { it.copy(running = false, outcome = result) }
        }
    }

    /** Sends the tested intent; shows the not-installed reason if Magic Earth is absent. */
    fun openTested(start: (Intent) -> Unit) {
        val uri = _tester.value.outcome?.intentUri ?: return
        try {
            start(MagicEarthLauncher.buildIntent(uri))
        } catch (e: ActivityNotFoundException) {
            _tester.update { s ->
                s.copy(outcome = s.outcome?.copy(failure = FailureReason.MagicEarthNotInstalled))
            }
        }
    }

    private fun isInstalled(packageName: String): Boolean = try {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            app.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            app.packageManager.getPackageInfo(packageName, 0)
        }
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    /** Asks Android which app would open each host's links, ignoring this app and the browser. */
    private fun hostOwners(): Map<String, Pair<String, String>> {
        val pm = app.packageManager
        fun winner(url: String) = pm.resolveActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE),
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        val browser = winner("https://example.com")?.activityInfo?.packageName
        val ignored = setOf(app.packageName, "android", browser)
        return LinkFamily.entries.flatMap { family -> family.hosts.map { host -> family to host } }
            .mapNotNull { (family, host) ->
                val info = winner(family.sampleUrl(host)) ?: return@mapNotNull null
                val pkg = info.activityInfo.packageName
                if (pkg in ignored) null else host to (pkg to info.activityInfo.applicationInfo.loadLabel(pm).toString())
            }
            .toMap()
    }

    private fun hostStates(): Map<String, Int> = try {
        val manager = app.getSystemService(DomainVerificationManager::class.java)
        manager?.getDomainVerificationUserState(app.packageName)?.hostToStateMap.orEmpty()
    } catch (e: PackageManager.NameNotFoundException) {
        emptyMap()
    }
}
