package org.snrkl.magicearthintent.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.snrkl.magicearthintent.link.FailureReason
import org.snrkl.magicearthintent.ui.theme.MagicEarthIntentTheme

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class FailureAlertTest {

    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show(reason: FailureReason, original: String = "https://maps.app.goo.gl/abc", resolved: String? = null) {
        compose.setContent {
            MagicEarthIntentTheme {
                FailureAlert(
                    reason = reason,
                    originalLink = original,
                    resolvedLink = resolved,
                    onCopyLink = { events += "copy" },
                    onOpenInBrowser = { events += "browser" },
                    onClose = { events += "close" },
                    onAppSettings = { events += "settings" },
                )
            }
        }
    }

    @Test
    fun showsTitleReasonAndOriginalLink() {
        show(FailureReason.ShortLinkUnresolved("No network connection"))
        compose.onNodeWithText("Couldn't open in Magic Earth").assertIsDisplayed()
        compose.onNodeWithText("The short link couldn't be resolved: No network connection.").assertIsDisplayed()
        compose.onNodeWithText("https://maps.app.goo.gl/abc").assertIsDisplayed()
    }

    @Test
    fun showsResolvedLinkWhenDifferent() {
        show(FailureReason.NoCoordinates, resolved = "https://www.google.com/maps/place/X/")
        compose.onNodeWithText("This link has no coordinates.").assertIsDisplayed()
        compose.onNodeWithText("Resolved link").assertIsDisplayed()
        compose.onNodeWithText("https://www.google.com/maps/place/X/").assertIsDisplayed()
    }

    @Test
    fun everyReasonHasAMessage() {
        show(FailureReason.MagicEarthNotInstalled)
        compose.onNodeWithText("Magic Earth isn't installed in this profile.").assertIsDisplayed()
    }

    @Test
    fun actionsCallBack() {
        show(FailureReason.LinkNotRecognised)
        compose.onNodeWithText("Copy link").performClick()
        compose.onNodeWithText("Open in browser").performClick()
        compose.onNodeWithText("Close").performClick()
        assertThat(events).containsExactly("copy", "browser", "close").inOrder()
    }

    @Test
    fun emptyLinkHidesLinkActions() {
        show(FailureReason.LinkNotRecognised, original = "")
        compose.onNodeWithText("Copy link").assertDoesNotExist()
        compose.onNodeWithText("Close").assertIsDisplayed()
    }

    @Test
    fun networkOffOffersAppSettings() {
        show(FailureReason.NetworkPermissionMissing)
        compose.onNodeWithText("Network access is off for MapIntentRouter. Short links need it to find where they point. Turn on the Network permission in App settings, or open the link in the browser.")
            .assertIsDisplayed()
        compose.onNodeWithText("App settings").performClick()
        assertThat(events).containsExactly("settings")
    }

    @Test
    fun shortLinkFailureAlsoOffersAppSettings() {
        show(FailureReason.ShortLinkUnresolved("No network connection"))
        compose.onNodeWithText("App settings").assertIsDisplayed()
    }

    @Test
    fun otherReasonsHaveNoAppSettings() {
        show(FailureReason.NoCoordinates)
        compose.onNodeWithText("App settings").assertDoesNotExist()
    }
}
