package org.snrkl.magicearthintent.ui.controlpanel

import android.content.pm.verify.domain.DomainVerificationUserState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.snrkl.magicearthintent.R
import org.snrkl.magicearthintent.link.LinkFamily
import org.snrkl.magicearthintent.link.LinkKind
import org.snrkl.magicearthintent.settings.DefaultAction
import org.snrkl.magicearthintent.settings.FallbackMode
import org.snrkl.magicearthintent.target.MagicEarthLauncher
import org.snrkl.magicearthintent.ui.message
import org.snrkl.magicearthintent.ui.theme.MagicEarthIntentTheme

/** Content max width on large windows (MD3: constrain to 840dp, avoid endless lines). */
private val MaxContentWidth = 840.dp

/**
 * Control Panel ("MapIntentRouter"). Stateless: all state and callbacks come in, so previews and
 * Compose tests can drive it without a ViewModel.
 */
@Composable
fun ControlPanelScreen(
    versionName: String,
    system: ControlPanelViewModel.SystemState,
    defaultAction: DefaultAction,
    fallbackMode: FallbackMode,
    tester: ControlPanelViewModel.TesterState,
    changelog: String,
    onOpenByDefaultSettings: () -> Unit,
    onAppSettings: () -> Unit,
    onOwnerLinkSettings: (packageName: String) -> Unit,
    onDefaultAction: (DefaultAction) -> Unit,
    onFallbackMode: (FallbackMode) -> Unit,
    onFamilyEnabled: (LinkFamily, Boolean) -> Unit,
    onTesterInput: (String) -> Unit,
    onRunTest: () -> Unit,
    onOpenTested: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().testTag("controlPanel"),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                linkHandling(system, onOpenByDefaultSettings, onAppSettings, onOwnerLinkSettings)
                behaviour(defaultAction, fallbackMode, onDefaultAction, onFallbackMode)
                linkTypes(system, onFamilyEnabled)
                linkTester(tester, onTesterInput, onRunTest, onOpenTested)
                about(versionName, changelog)
            }
        }
    }
}

// ------------------------------------------------------------------ sections

private fun LazyListScope.sectionHeader(titleRes: Int, first: Boolean = false) {
    item(key = "header-$titleRes") {
        if (!first) HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            stringResource(titleRes),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp)
                .semantics { heading() },
        )
    }
}

private fun LazyListScope.linkHandling(
    system: ControlPanelViewModel.SystemState,
    onOpenByDefaultSettings: () -> Unit,
    onAppSettings: () -> Unit,
    onOwnerLinkSettings: (String) -> Unit,
) {
    sectionHeader(R.string.section_link_handling, first = true)
    item(key = "magic-earth") {
        ListItem(
            headlineContent = { Text(stringResource(R.string.magic_earth_status_title)) },
            supportingContent = {
                Text(
                    stringResource(
                        if (system.magicEarthInstalled) R.string.magic_earth_installed else R.string.magic_earth_missing,
                    ),
                )
            },
            leadingContent = {
                if (system.magicEarthInstalled) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                } else {
                    Icon(Icons.Outlined.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
    item(key = "network") {
        Column {
            ListItem(
                headlineContent = { Text(stringResource(R.string.network_access_title)) },
                supportingContent = {
                    Text(stringResource(if (system.networkAllowed) R.string.network_access_on else R.string.network_access_off))
                },
                leadingContent = {
                    if (system.networkAllowed) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    } else {
                        Icon(Icons.Outlined.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    }
                },
                modifier = Modifier.testTag("network"),
            )
            if (!system.networkAllowed) {
                FilledTonalButton(
                    onClick = onAppSettings,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).testTag("networkSettings"),
                ) { Text(stringResource(R.string.action_app_settings)) }
            }
        }
    }
    item(key = "explainer") {
        Text(
            stringResource(R.string.link_handling_explainer),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
    LinkFamily.entries.forEach { family ->
        family.hosts.forEach { host ->
            item(key = "host-$host") {
                val enabled = system.familyEnabled[family] ?: true
                val state = system.hostStates[host]
                val owner = system.hostOwners[host]
                val stateText = when {
                    !enabled || state == null -> stringResource(R.string.host_state_family_off)
                    owner != null -> stringResource(R.string.host_state_owned_by, owner.second)
                    state == DomainVerificationUserState.DOMAIN_STATE_VERIFIED -> stringResource(R.string.host_state_verified)
                    state == DomainVerificationUserState.DOMAIN_STATE_SELECTED -> stringResource(R.string.host_state_selected)
                    else -> stringResource(R.string.host_state_none)
                }
                val approved = enabled && owner == null && (
                    state == DomainVerificationUserState.DOMAIN_STATE_SELECTED ||
                        state == DomainVerificationUserState.DOMAIN_STATE_VERIFIED
                    )
                ListItem(
                    headlineContent = { Text(host) },
                    supportingContent = { Text(stateText) },
                    leadingContent = {
                        if (approved) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        } else {
                            Icon(Icons.Outlined.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    modifier = Modifier.testTag("host-$host"),
                )
                if (enabled && owner != null) {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                        Text(
                            stringResource(R.string.host_owner_explainer, owner.second),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FilledTonalButton(
                            onClick = { onOwnerLinkSettings(owner.first) },
                            modifier = Modifier.padding(top = 8.dp).testTag("owner-$host"),
                        ) { Text(stringResource(R.string.host_owner_settings, owner.second)) }
                    }
                }
            }
        }
    }
    item(key = "open-by-default") {
        FilledTonalButton(
            onClick = onOpenByDefaultSettings,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) { Text(stringResource(R.string.link_handling_open_settings)) }
    }
}

private fun LazyListScope.behaviour(
    defaultAction: DefaultAction,
    fallbackMode: FallbackMode,
    onDefaultAction: (DefaultAction) -> Unit,
    onFallbackMode: (FallbackMode) -> Unit,
) {
    sectionHeader(R.string.section_behaviour)
    item(key = "default-action") {
        RadioGroup(
            titleRes = R.string.default_action_title,
            options = listOf(
                DefaultAction.ShowPlace to R.string.default_action_show_place,
                DefaultAction.Directions to R.string.default_action_directions,
            ),
            selected = defaultAction,
            onSelect = onDefaultAction,
            noteRes = R.string.default_action_note,
        )
    }
    item(key = "fallback-mode") {
        RadioGroup(
            titleRes = R.string.fallback_mode_title,
            options = listOf(
                FallbackMode.Alert to R.string.fallback_mode_alert,
                FallbackMode.NameSearch to R.string.fallback_mode_name_search,
            ),
            selected = fallbackMode,
            onSelect = onFallbackMode,
        )
    }
}

@Composable
private fun <T> RadioGroup(
    titleRes: Int,
    options: List<Pair<T, Int>>,
    selected: T,
    onSelect: (T) -> Unit,
    noteRes: Int? = null,
) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(
            stringResource(titleRes),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Column(Modifier.selectableGroup()) {
            options.forEach { (value, labelRes) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .selectable(selected = value == selected, onClick = { onSelect(value) }, role = Role.RadioButton)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = value == selected, onClick = null)
                    Spacer(Modifier.width(16.dp))
                    Text(stringResource(labelRes), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        if (noteRes != null) {
            Text(
                stringResource(noteRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

private fun LazyListScope.linkTypes(
    system: ControlPanelViewModel.SystemState,
    onFamilyEnabled: (LinkFamily, Boolean) -> Unit,
) {
    sectionHeader(R.string.section_link_types)
    LinkFamily.entries.forEach { family ->
        item(key = "family-${family.name}") {
            val enabled = system.familyEnabled[family] ?: true
            val (titleRes, detailRes) = when (family) {
                LinkFamily.Full -> R.string.link_family_full to R.string.link_family_full_detail
                LinkFamily.Short -> R.string.link_family_short to R.string.link_family_short_detail
            }
            ListItem(
                headlineContent = { Text(stringResource(titleRes)) },
                supportingContent = { Text(stringResource(detailRes)) },
                trailingContent = { Switch(checked = enabled, onCheckedChange = null) },
                modifier = Modifier
                    .toggleable(value = enabled, role = Role.Switch, onValueChange = { onFamilyEnabled(family, it) })
                    .testTag("family-${family.name}"),
            )
        }
    }
}

private fun LazyListScope.linkTester(
    tester: ControlPanelViewModel.TesterState,
    onTesterInput: (String) -> Unit,
    onRunTest: () -> Unit,
    onOpenTested: () -> Unit,
) {
    sectionHeader(R.string.section_link_tester)
    item(key = "tester-input") {
        Column(Modifier.padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = tester.input,
                onValueChange = onTesterInput,
                label = { Text(stringResource(R.string.link_tester_field)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onRunTest() }),
                modifier = Modifier.fillMaxWidth().testTag("testerInput"),
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(
                    onClick = onRunTest,
                    enabled = tester.input.isNotBlank() && !tester.running,
                    modifier = Modifier.testTag("testerRun"),
                ) { Text(stringResource(R.string.link_tester_run)) }
                if (tester.running) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    Text(stringResource(R.string.link_tester_working), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    val outcome = tester.outcome ?: return
    item(key = "tester-result") {
        val none = stringResource(R.string.link_tester_none)
        val parsed = outcome.parsed
        Column(Modifier.padding(top = 8.dp).testTag("testerResult")) {
            ResultRow(R.string.link_tester_resolved, outcome.resolvedIfDifferent ?: outcome.resolved ?: none)
            ResultRow(
                R.string.link_tester_kind,
                when (parsed?.kind) {
                    LinkKind.Place -> stringResource(R.string.kind_place)
                    LinkKind.Directions -> stringResource(R.string.kind_directions)
                    LinkKind.NameOnly -> stringResource(R.string.kind_name_only)
                    null -> none
                },
            )
            ResultRow(
                R.string.link_tester_coordinates,
                if (parsed?.lat != null && parsed.lon != null) "${parsed.lat}, ${parsed.lon}" else none,
            )
            ResultRow(R.string.link_tester_label, parsed?.label ?: none)
            val failure = outcome.failure
            if (failure != null) {
                ResultRow(R.string.link_tester_result, failure.message())
            } else {
                ResultRow(
                    R.string.link_tester_intent,
                    "VIEW ${outcome.intentUri}\npackage ${MagicEarthLauncher.packageName}",
                )
                Button(
                    onClick = onOpenTested,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).testTag("testerOpen"),
                ) { Text(stringResource(R.string.link_tester_open)) }
            }
        }
    }
}

@Composable
private fun ResultRow(labelRes: Int, value: String) {
    ListItem(
        overlineContent = { Text(stringResource(labelRes)) },
        headlineContent = { SelectionContainer { Text(value, style = MaterialTheme.typography.bodyMedium) } },
    )
}

private fun LazyListScope.about(versionName: String, changelog: String) {
    sectionHeader(R.string.section_about)
    item(key = "version") {
        ListItem(headlineContent = { Text(stringResource(R.string.about_version, versionName)) })
    }
    item(key = "privacy") {
        Text(
            stringResource(R.string.about_privacy),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
    if (changelog.isNotBlank()) {
        item(key = "changelog") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    stringResource(R.string.about_changelog),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                ChangelogText(changelog)
            }
        }
    }
}

/**
 * Renders the subset of Markdown CHANGELOG.md uses: the "# " document title is dropped, "## "
 * version headings become titles, "- " items become bullets, other lines are body text.
 */
@Composable
private fun ChangelogText(markdown: String) {
    markdown.lines().map { it.trimEnd() }.filter { it.isNotBlank() && !it.startsWith("# ") }.forEach { line ->
        when {
            line.startsWith("## ") -> Text(
                line.removePrefix("## "),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            )
            line.startsWith("- ") -> Row(Modifier.padding(vertical = 2.dp)) {
                Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text(line.removePrefix("- "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> Text(
                line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 2.dp),
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 1800)
@Composable
private fun ControlPanelPreview() {
    MagicEarthIntentTheme {
        ControlPanelScreen(
            versionName = "0.01.00",
            system = ControlPanelViewModel.SystemState(
                magicEarthInstalled = true,
                hostStates = mapOf(
                    "maps.google.com" to DomainVerificationUserState.DOMAIN_STATE_SELECTED,
                    "goo.gl" to DomainVerificationUserState.DOMAIN_STATE_SELECTED,
                ),
                networkAllowed = false,
                hostOwners = mapOf("goo.gl" to ("com.google.android.apps.photos" to "Photos")),
            ),
            defaultAction = DefaultAction.ShowPlace,
            fallbackMode = FallbackMode.Alert,
            tester = ControlPanelViewModel.TesterState(),
            changelog = "## 0.01.00\n- First release.",
            onOpenByDefaultSettings = {},
            onAppSettings = {},
            onOwnerLinkSettings = {},
            onDefaultAction = {},
            onFallbackMode = {},
            onFamilyEnabled = { _, _ -> },
            onTesterInput = {},
            onRunTest = {},
            onOpenTested = {},
        )
    }
}
