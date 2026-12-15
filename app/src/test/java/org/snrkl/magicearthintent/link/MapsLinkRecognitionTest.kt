package org.snrkl.magicearthintent.link

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MapsLinkRecognitionTest {

    @Test
    fun shortLinks() {
        assertThat(MapsLinkParser.isShortLink("https://maps.app.goo.gl/abc123")).isTrue()
        assertThat(MapsLinkParser.isShortLink("https://goo.gl/maps/abc123")).isTrue()
        assertThat(MapsLinkParser.isShortLink("http://goo.gl/maps/abc123")).isTrue()
        assertThat(MapsLinkParser.isShortLink("https://goo.gl/abc123")).isFalse()
        assertThat(MapsLinkParser.isShortLink("https://www.google.com/maps/@1,2,3z")).isFalse()
    }

    @Test
    fun fullLinks() {
        assertThat(MapsLinkParser.isFullLink("https://www.google.com/maps/@1,2,3z")).isTrue()
        assertThat(MapsLinkParser.isFullLink("https://maps.google.com/")).isTrue()
        assertThat(MapsLinkParser.isFullLink("https://google.com.au/maps?q=x")).isTrue()
        assertThat(MapsLinkParser.isFullLink("https://www.google.com/mapsfoo")).isFalse()
        assertThat(MapsLinkParser.isFullLink("https://www.google.com/search?q=maps")).isFalse()
        assertThat(MapsLinkParser.isFullLink("https://consent.google.com/m?continue=https://www.google.com/maps/@1,2,3z")).isTrue()
        assertThat(MapsLinkParser.isFullLink("https://consent.google.com/m?continue=https://www.google.com/search")).isFalse()
    }

    @Test
    fun sharedTextWithNameBeforeUrl() {
        val text = "Sydney Opera House\nBennelong Point, Sydney NSW 2000\nhttps://maps.app.goo.gl/AbC123xyz"
        assertThat(MapsLinkParser.extractFromSharedText(text)).isEqualTo("https://maps.app.goo.gl/AbC123xyz")
    }

    @Test
    fun sharedTextSkipsOtherUrlsAndTrailingPunctuation() {
        val text = "See https://example.com/x and (https://maps.google.com/?q=-33.8568,151.2153)."
        assertThat(MapsLinkParser.extractFromSharedText(text)).isEqualTo("https://maps.google.com/?q=-33.8568,151.2153")
    }

    @Test
    fun sharedTextWithoutMapsLink() {
        assertThat(MapsLinkParser.extractFromSharedText("nothing here https://example.com")).isNull()
    }

    @Test
    fun unwrapsConsent() {
        assertThat(
            MapsLinkParser.unwrap("https://consent.google.com/m?continue=https%3A%2F%2Fwww.google.com%2Fmaps%2F%40-33.8%2C151.2%2C15z&gl=AU"),
        ).isEqualTo("https://www.google.com/maps/@-33.8,151.2,15z")
        assertThat(MapsLinkParser.unwrap("https://www.google.com/maps")).isEqualTo("https://www.google.com/maps")
    }

    @Test
    fun appLinkWrapperIsAFullLinkAndUnwrapsWithoutNetwork() {
        val wrapper = MapsLinkParserTest.ROSA_WRAPPER
        assertThat(MapsLinkParser.isShortLink(wrapper)).isFalse()
        assertThat(MapsLinkParser.isFullLink(wrapper)).isTrue()
        assertThat(MapsLinkParser.unwrap(wrapper)).startsWith("https://www.google.com/maps/dir//Rosa+Italian,+13%2F7-13+Beach+Rd")
    }

    @Test
    fun shortLinkWithoutWrappedTargetStaysShort() {
        assertThat(MapsLinkParser.isShortLink("https://maps.app.goo.gl/?link=https%3A%2F%2Fexample.com")).isTrue()
        assertThat(MapsLinkParser.isShortLink("https://maps.app.goo.gl/AbC123")).isTrue()
    }
}
