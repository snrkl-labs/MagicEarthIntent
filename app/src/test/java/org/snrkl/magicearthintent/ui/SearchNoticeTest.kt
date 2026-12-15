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
import org.snrkl.magicearthintent.ui.theme.MagicEarthIntentTheme

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SearchNoticeTest {

    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show() {
        compose.setContent {
            MagicEarthIntentTheme {
                SearchNotice(
                    searchText = "Rosa Italian, 13/7-13 Beach Rd, Coolum Beach QLD 4573",
                    onSearch = { events += "search" },
                    onCancel = { events += "cancel" },
                )
            }
        }
    }

    @Test
    fun explainsAndShowsTheSearchText() {
        show()
        compose.onNodeWithText("Can't open this link directly").assertIsDisplayed()
        compose.onNodeWithText("Rosa Italian, 13/7-13 Beach Rd, Coolum Beach QLD 4573").assertIsDisplayed()
    }

    @Test
    fun searchAndCancel() {
        show()
        compose.onNodeWithText("Search in Magic Earth").performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertThat(events).containsExactly("search", "cancel").inOrder()
    }
}
