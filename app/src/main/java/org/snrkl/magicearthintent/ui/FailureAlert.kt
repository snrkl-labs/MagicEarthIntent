package org.snrkl.magicearthintent.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.snrkl.magicearthintent.R
import org.snrkl.magicearthintent.link.FailureReason
import org.snrkl.magicearthintent.ui.theme.MagicEarthIntentTheme

/** The Failure Reason as a user-facing sentence. */
@Composable
fun FailureReason.message(): String = when (this) {
    FailureReason.NoCoordinates -> stringResource(R.string.failure_reason_no_coordinates)
    is FailureReason.ShortLinkUnresolved -> stringResource(R.string.failure_reason_short_link, cause)
    FailureReason.NetworkPermissionMissing -> stringResource(R.string.failure_reason_network_off)
    FailureReason.MagicEarthNotInstalled -> stringResource(R.string.failure_reason_not_installed)
    FailureReason.LinkNotRecognised -> stringResource(R.string.failure_reason_not_recognised)
}

/**
 * Failure Alert ("Couldn't open in Magic Earth"): MD3 dialog over the translucent Link Handler.
 * Always shows the original link (and the resolved link if different) with Copy link and Open in
 * browser, so a failed open never strands the link.
 *
 * A basic dialog rather than AlertDialog because MD3 dialogs allow more than two actions only
 * through the basic container; tokens match AlertDialog (extra-large shape, container colour,
 * tonal elevation, 24dp padding).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FailureAlert(
    reason: FailureReason,
    originalLink: String,
    resolvedLink: String?,
    onCopyLink: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onClose: () -> Unit,
    onAppSettings: (() -> Unit)? = null,
) {
    BasicAlertDialog(onDismissRequest = onClose) {
        Surface(
            shape = AlertDialogDefaults.shape,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
            Column(Modifier.padding(24.dp)) {
                Icon(
                    Icons.Outlined.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.failure_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .semantics { heading() },
                )
                Spacer(Modifier.height(16.dp))
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        reason.message(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (originalLink.isNotBlank()) {
                        LinkBlock(stringResource(R.string.failure_original_link), originalLink)
                    }
                    if (resolvedLink != null) {
                        LinkBlock(stringResource(R.string.failure_resolved_link), resolvedLink)
                    }
                }
                Spacer(Modifier.height(24.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    if (originalLink.isNotBlank()) {
                        TextButton(onClick = onCopyLink) { Text(stringResource(R.string.action_copy_link)) }
                        TextButton(onClick = onOpenInBrowser) { Text(stringResource(R.string.action_open_in_browser)) }
                    }
                    // Network-related reasons offer App settings: on GrapheneOS the Network
                    // permission may be off even when the pre-check could not tell.
                    val networkRelated = reason is FailureReason.NetworkPermissionMissing ||
                        reason is FailureReason.ShortLinkUnresolved
                    if (networkRelated && onAppSettings != null) {
                        TextButton(onClick = onAppSettings) { Text(stringResource(R.string.action_app_settings)) }
                    }
                    TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) }
                }
            }
        }
    }
}

@Composable
private fun LinkBlock(title: String, link: String) {
    Spacer(Modifier.height(16.dp))
    Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    SelectionContainer {
        // Long wrapped links are capped; Copy link always copies the whole link.
        Text(
            link,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview
@Composable
private fun FailureAlertPreview() {
    MagicEarthIntentTheme {
        FailureAlert(
            reason = FailureReason.ShortLinkUnresolved("No network connection"),
            originalLink = "https://maps.app.goo.gl/abc123",
            resolvedLink = null,
            onCopyLink = {},
            onOpenInBrowser = {},
            onClose = {},
        )
    }
}
