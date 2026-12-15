package org.snrkl.magicearthintent.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.snrkl.magicearthintent.R
import org.snrkl.magicearthintent.ui.theme.MagicEarthIntentTheme

/**
 * Search Notice ("Can't open this link directly"): shown before handing a Directions link whose
 * destination has no coordinates to Magic Earth as a name search, so the user knows a search, not
 * a route, is about to open.
 */
@Composable
fun SearchNotice(
    searchText: String,
    onSearch: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        icon = { Icon(Icons.Outlined.Info, contentDescription = null) },
        title = { Text(stringResource(R.string.search_notice_title)) },
        text = {
            Column {
                Text(stringResource(R.string.search_notice_body), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(16.dp))
                Text(searchText, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        confirmButton = { TextButton(onClick = onSearch) { Text(stringResource(R.string.search_notice_confirm)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.search_notice_cancel)) } },
    )
}

@Preview
@Composable
private fun SearchNoticePreview() {
    MagicEarthIntentTheme {
        SearchNotice("Rosa Italian, 13/7-13 Beach Rd, Coolum Beach QLD 4573", onSearch = {}, onCancel = {})
    }
}
