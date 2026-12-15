package org.snrkl.magicearthintent

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.snrkl.magicearthintent.ui.controlpanel.ControlPanelScreen
import org.snrkl.magicearthintent.ui.controlpanel.ControlPanelViewModel
import org.snrkl.magicearthintent.ui.theme.MagicEarthIntentTheme

/** Control Panel: launcher activity. All configuration lives here. */
class ControlPanelActivity : ComponentActivity() {

    private val viewModel: ControlPanelViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MagicEarthIntentTheme {
                val system by viewModel.system.collectAsStateWithLifecycle()
                val defaultAction by viewModel.defaultAction.collectAsStateWithLifecycle()
                val fallbackMode by viewModel.fallbackMode.collectAsStateWithLifecycle()
                val tester by viewModel.tester.collectAsStateWithLifecycle()
                ControlPanelScreen(
                    versionName = BuildConfig.VERSION_NAME,
                    system = system,
                    defaultAction = defaultAction,
                    fallbackMode = fallbackMode,
                    tester = tester,
                    changelog = viewModel.changelog,
                    onOpenByDefaultSettings = { openByDefaultSettings(packageName) },
                    onAppSettings = ::openAppSettings,
                    onOwnerLinkSettings = ::openByDefaultSettings,
                    onDefaultAction = viewModel::setDefaultAction,
                    onFallbackMode = viewModel::setFallbackMode,
                    onFamilyEnabled = viewModel::setFamilyEnabled,
                    onTesterInput = viewModel::onTesterInput,
                    onRunTest = viewModel::runTest,
                    onOpenTested = { viewModel.openTested(::startActivity) },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Open by default approval happens in system settings; re-read on return.
        viewModel.refresh()
    }

    /** Opens the Open by default page of [target]: this app, or another app that owns a host. */
    private fun openByDefaultSettings(target: String) {
        val intent = Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, Uri.parse("package:$target"))
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$target")))
        }
    }

    /** App info for this app, where GrapheneOS shows the Network permission. */
    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }
}
