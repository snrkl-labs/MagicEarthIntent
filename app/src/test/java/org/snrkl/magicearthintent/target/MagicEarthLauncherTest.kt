package org.snrkl.magicearthintent.target

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** URIs must match the forms verified against Magic Earth on a phone on 2026-12-15. */
class MagicEarthLauncherTest {

    @Test
    fun packageName() {
        assertThat(MagicEarthLauncher.packageName).isEqualTo("com.generalmagic.magicearth")
    }

    @Test
    fun showPlaceWithLabel() {
        assertThat(MagicEarthLauncher.showPlaceUri(-33.8568, 151.2153, "Sydney Opera House"))
            .isEqualTo("magicearth://?show_on_map&lat=-33.8568&lon=151.2153&name=Sydney%20Opera%20House")
    }

    @Test
    fun showPlaceEncodesLikeTheVerifiedProbe() {
        // Probe 6: name=Caf%C3%A9%20%26%20Bar%20%2B%20Co displayed correctly.
        assertThat(MagicEarthLauncher.showPlaceUri(-33.8568, 151.2153, "Café & Bar + Co"))
            .isEqualTo("magicearth://?show_on_map&lat=-33.8568&lon=151.2153&name=Caf%C3%A9%20%26%20Bar%20%2B%20Co")
    }

    @Test
    fun showPlaceWithoutLabelOmitsName() {
        assertThat(MagicEarthLauncher.showPlaceUri(-33.8568, 151.2153, null))
            .isEqualTo("magicearth://?show_on_map&lat=-33.8568&lon=151.2153")
        assertThat(MagicEarthLauncher.showPlaceUri(-33.8568, 151.2153, "  "))
            .isEqualTo("magicearth://?show_on_map&lat=-33.8568&lon=151.2153")
    }

    @Test
    fun directions() {
        assertThat(MagicEarthLauncher.directionsUri(-33.8568, 151.2153, "ignored"))
            .isEqualTo("magicearth://?get_directions&lat=-33.8568&lon=151.2153")
    }

    @Test
    fun nameSearch() {
        assertThat(MagicEarthLauncher.nameSearchUri("Sydney Opera House")).isEqualTo("magicearth://?q=Sydney%20Opera%20House")
    }

    @Test
    fun coordinatesAreLocaleIndependentAndTrimmed() {
        val previous = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY) // decimal comma locale
            assertThat(MagicEarthLauncher.showPlaceUri(48.85649, 2.0, null))
                .isEqualTo("magicearth://?show_on_map&lat=48.85649&lon=2")
            assertThat(MagicEarthLauncher.directionsUri(-33.123456789, 151.1, null))
                .isEqualTo("magicearth://?get_directions&lat=-33.123457&lon=151.1")
        } finally {
            java.util.Locale.setDefault(previous)
        }
    }
}
