package org.snrkl.magicearthintent.ui

import android.content.pm.verify.domain.DomainVerificationUserState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.snrkl.magicearthintent.link.LinkFamily
import org.snrkl.magicearthintent.link.LinkKind
import org.snrkl.magicearthintent.link.LinkPipeline
import org.snrkl.magicearthintent.link.ParsedLocation
import org.snrkl.magicearthintent.settings.DefaultAction
import org.snrkl.magicearthintent.settings.FallbackMode
import org.snrkl.magicearthintent.ui.controlpanel.ControlPanelScreen
import org.snrkl.magicearthintent.ui.controlpanel.ControlPanelViewModel
import org.snrkl.magicearthintent.ui.theme.MagicEarthIntentTheme

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ControlPanelScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val toggles = mutableListOf<Pair<LinkFamily, Boolean>>()
    private var openedSettings = 0
    private var opened = 0
    private var appSettings = 0
    private val ownerSettings = mutableListOf<String>()

    private fun show(
        system: ControlPanelViewModel.SystemState = ControlPanelViewModel.SystemState(),
        tester: ControlPanelViewModel.TesterState = ControlPanelViewModel.TesterState(),
    ) {
        compose.setContent {
            var defaultAction by mutableStateOf(DefaultAction.ShowPlace)
            var fallbackMode by mutableStateOf(FallbackMode.Alert)
            MagicEarthIntentTheme {
                ControlPanelScreen(
                    versionName = "0.01.00",
                    system = system,
                    defaultAction = defaultAction,
                    fallbackMode = fallbackMode,
                    tester = tester,
                    changelog = "## 0.01.00\n- First debug release.",
                    onOpenByDefaultSettings = { openedSettings++ },
                    onAppSettings = { appSettings++ },
                    onOwnerLinkSettings = { ownerSettings += it },
                    onDefaultAction = { defaultAction = it },
                    onFallbackMode = { fallbackMode = it },
                    onFamilyEnabled = { f, on -> toggles += f to on },
                    onTesterInput = {},
                    onRunTest = {},
                    onOpenTested = { opened++ },
                )
            }
        }
    }

    private fun scrollTo(text: String) {
        compose.onNodeWithTag("controlPanel").performScrollToNode(hasText(text))
    }

    @Test
    fun linkHandlingShowsMagicEarthAndHostStates() {
        show(
            ControlPanelViewModel.SystemState(
                magicEarthInstalled = false,
                hostStates = mapOf(
                    "maps.google.com" to DomainVerificationUserState.DOMAIN_STATE_SELECTED,
                    "www.google.com" to DomainVerificationUserState.DOMAIN_STATE_NONE,
                ),
                familyEnabled = mapOf(LinkFamily.Full to true, LinkFamily.Short to false),
            ),
        )
        compose.onNodeWithText("Link handling").assertIsDisplayed()
        compose.onNodeWithText("Not installed in this profile").assertIsDisplayed()
        compose.onNode(hasTestTag("host-maps.google.com")).assertIsDisplayed()
        scrollTo("maps.app.goo.gl")
        compose.onNode(hasTestTag("host-maps.app.goo.gl")).assertIsDisplayed()
        scrollTo("Open by default settings")
        compose.onNodeWithText("Open by default settings").performClick()
        assertThat(openedSettings).isEqualTo(1)
    }

    @Test
    fun behaviourDefaultsAndSelection() {
        show()
        scrollTo("Show the place")
        compose.onNodeWithText("Show the place").assertIsSelected()
        compose.onNodeWithText("Start directions").performClick()
        compose.onNodeWithText("Start directions").assertIsSelected()
        scrollTo("Show an alert")
        compose.onNodeWithText("Show an alert").assertIsSelected()
        compose.onNodeWithText("Search Magic Earth by name").performClick()
        compose.onNodeWithText("Search Magic Earth by name").assertIsSelected()
    }

    @Test
    fun linkTypeSwitchesReflectAndToggleState() {
        show(ControlPanelViewModel.SystemState(familyEnabled = mapOf(LinkFamily.Full to true, LinkFamily.Short to false)))
        scrollTo("Short links")
        compose.onNodeWithTag("family-Full").assertIsOn()
        compose.onNodeWithTag("family-Short").assertIsOff()
        compose.onNodeWithTag("family-Full").performClick()
        compose.onNodeWithTag("family-Short").performClick()
        assertThat(toggles).containsExactly(LinkFamily.Full to false, LinkFamily.Short to true).inOrder()
    }

    @Test
    fun testerShowsIntentAndOpens() {
        show(
            tester = ControlPanelViewModel.TesterState(
                input = "https://maps.google.com/?q=-33.8568,151.2153",
                outcome = LinkPipeline.Outcome(
                    original = "https://maps.google.com/?q=-33.8568,151.2153",
                    resolved = "https://maps.google.com/?q=-33.8568,151.2153",
                    parsed = ParsedLocation(LinkKind.Place, -33.8568, 151.2153),
                    intentUri = "magicearth://?show_on_map&lat=-33.8568&lon=151.2153",
                ),
            ),
        )
        compose.onNodeWithTag("controlPanel").performScrollToNode(hasTestTag("testerOpen"))
        compose.onNodeWithText("VIEW magicearth://?show_on_map&lat=-33.8568&lon=151.2153\npackage com.generalmagic.magicearth")
            .assertExists()
        compose.onNodeWithTag("testerOpen").performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    fun aboutShowsVersionPrivacyAndChangelog() {
        show()
        scrollTo("Version 0.01.00")
        compose.onNodeWithText("Version 0.01.00").assertIsDisplayed()
        scrollTo("First debug release.")
        compose.onNodeWithText("0.01.00").assertExists()
        compose.onNodeWithText("First debug release.").assertExists()
    }

    @Test
    fun networkOffShowsRowAndAppSettings() {
        show(ControlPanelViewModel.SystemState(networkAllowed = false))
        compose.onNodeWithText("Off. Short links can't be opened until the Network permission is on.").assertIsDisplayed()
        compose.onNodeWithTag("networkSettings").performClick()
        assertThat(appSettings).isEqualTo(1)
    }

    @Test
    fun networkAllowedHidesButton() {
        show(ControlPanelViewModel.SystemState(networkAllowed = true))
        compose.onNodeWithTag("networkSettings").assertDoesNotExist()
    }

    @Test
    fun hostOwnedByAnotherAppIsExplainedWithItsSettings() {
        show(
            ControlPanelViewModel.SystemState(
                hostStates = mapOf("goo.gl" to DomainVerificationUserState.DOMAIN_STATE_SELECTED),
                hostOwners = mapOf("goo.gl" to ("com.google.android.apps.photos" to "Photos")),
            ),
        )
        compose.onNodeWithTag("controlPanel").performScrollToNode(hasTestTag("owner-goo.gl"))
        compose.onNodeWithText("Opened by Photos").assertIsDisplayed()
        compose.onNodeWithText("Photos link settings").performClick()
        assertThat(ownerSettings).containsExactly("com.google.android.apps.photos")
    }
}
