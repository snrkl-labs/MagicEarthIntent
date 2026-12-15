package org.snrkl.magicearthintent

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Parcelable
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.snrkl.magicearthintent.link.FailureReason
import org.snrkl.magicearthintent.link.LinkFamily
import org.snrkl.magicearthintent.link.LinkPipeline
import org.snrkl.magicearthintent.link.hasNetworkPermission
import org.snrkl.magicearthintent.settings.SettingsRepository
import org.snrkl.magicearthintent.target.MagicEarthLauncher
import org.snrkl.magicearthintent.ui.FailureAlert
import org.snrkl.magicearthintent.ui.SearchNotice
import org.snrkl.magicearthintent.ui.theme.MagicEarthIntentTheme

/**
 * Link Handler: translucent, no-history trampoline. Receives a Google Maps link (VIEW via a Link
 * Family alias, or SEND via the Share Target alias), runs the Link Pipeline, hands off to Magic
 * Earth and finishes. Shows UI only for progress (after [PROGRESS_DELAY_MS]) or failure.
 */
class LinkHandlerActivity : ComponentActivity() {

    private var showProgress by mutableStateOf(false)
    private var outcome by mutableStateOf<LinkPipeline.Outcome?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val input = readInput(intent)
        val pipeline = LinkPipeline(MagicEarthLauncher, networkAllowed = { hasNetworkPermission() })

        setContent {
            MagicEarthIntentTheme {
                val current = outcome
                val failure = current?.failure
                val searchText = current?.searchInstead
                val uri = current?.intentUri
                when {
                    current != null && failure != null -> FailureAlert(
                        reason = failure,
                        originalLink = current.original,
                        resolvedLink = current.resolvedIfDifferent,
                        onCopyLink = { copyLink(current.original) },
                        onOpenInBrowser = { openInBrowser(current.resolved ?: current.original) },
                        onClose = { finish() },
                        onAppSettings = { openAppSettings() },
                    )
                    current != null && searchText != null && uri != null -> SearchNotice(
                        searchText = searchText,
                        onSearch = { handOff(current, uri) },
                        onCancel = { finish() },
                    )
                    showProgress -> ResolvingIndicator()
                }
            }
        }

        lifecycleScope.launch {
            val settings = SettingsRepository(this@LinkHandlerActivity)
            val defaultAction = settings.currentDefaultAction()
            val fallbackMode = settings.currentFallbackMode()
            val progress = launch {
                delay(PROGRESS_DELAY_MS)
                showProgress = true
            }
            val result = withContext(Dispatchers.IO) { pipeline.process(input, defaultAction, fallbackMode) }
            progress.cancel()
            showProgress = false
            val uri = result.intentUri
            if (uri == null || result.searchInstead != null) {
                outcome = result // Failure Alert, or the Search Notice before a name search
                return@launch
            }
            handOff(result, uri)
        }
    }

    /** Hands [uri] to Magic Earth, or shows the not-installed Failure Alert. */
    private fun handOff(result: LinkPipeline.Outcome, uri: String) {
        try {
            startActivity(MagicEarthLauncher.buildIntent(uri))
            finish()
        } catch (e: ActivityNotFoundException) {
            outcome = result.copy(intentUri = null, searchInstead = null, failure = FailureReason.MagicEarthNotInstalled)
        }
    }

    private fun openAppSettings() {
        startActivity(
            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finish()
    }

    private fun readInput(intent: Intent?): String = when (intent?.action) {
        Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        else -> intent?.dataString.orEmpty()
    }

    private fun copyLink(link: String) {
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.failure_original_link), link))
    }

    /**
     * Opens [link] in the default browser, never in this app (which claims the same links). Falls
     * back to a chooser that excludes this app's components when there is no default browser.
     */
    private fun openInBrowser(link: String) {
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(link))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val probe = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
        val browser = packageManager
            .resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
        try {
            if (browser != null && browser != packageName && browser != "android") {
                startActivity(view.setPackage(browser))
            } else {
                val exclude: Array<Parcelable> = LinkFamily.entries.map { it.component(this) }.toTypedArray()
                startActivity(
                    Intent.createChooser(view, null)
                        .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, exclude)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            finish()
        } catch (e: ActivityNotFoundException) {
            // No browser at all: keep the alert open so the link can still be copied.
        }
    }

    companion object {
        /** Show progress only if resolution takes longer than roughly 300 ms. */
        const val PROGRESS_DELAY_MS = 300L
    }
}

@Composable
private fun ResolvingIndicator() {
    val description = stringResource(R.string.progress_resolving)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            CircularProgressIndicator(
                modifier = Modifier
                    .padding(24.dp)
                    .semantics { contentDescription = description },
            )
        }
    }
}
