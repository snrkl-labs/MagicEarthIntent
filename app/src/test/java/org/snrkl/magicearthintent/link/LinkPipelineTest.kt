package org.snrkl.magicearthintent.link

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.snrkl.magicearthintent.settings.DefaultAction
import org.snrkl.magicearthintent.settings.FallbackMode
import org.snrkl.magicearthintent.target.MagicEarthLauncher

class LinkPipelineTest {

    private val placeLink = "https://www.google.com/maps/place/Sydney+Opera+House/@-33.85,151.21,17z/data=!3d-33.8568!4d151.2153"
    private val dirLink = "https://www.google.com/maps/dir/?api=1&destination=-33.8568,151.2153"
    private val dirTextLink = "https://www.google.com/maps/dir/?api=1&destination=Sydney+Opera+House"
    private val nameLink = "https://maps.google.com/?q=Sydney+Opera+House"

    private val noNetwork: (String) -> ShortLinkResolver.Outcome = { error("network must not be used") }
    private fun pipeline(resolve: (String) -> ShortLinkResolver.Outcome = noNetwork) = LinkPipeline(MagicEarthLauncher, resolve)

    private fun run(input: String, action: DefaultAction = DefaultAction.ShowPlace, fallback: FallbackMode = FallbackMode.Alert) =
        pipeline().process(input, action, fallback)

    @Test
    fun placeShowsPlaceByDefault() {
        assertThat(run(placeLink).intentUri)
            .isEqualTo("magicearth://?show_on_map&lat=-33.8568&lon=151.2153&name=Sydney%20Opera%20House")
    }

    @Test
    fun placeStartsDirectionsWhenDefaultActionIsDirections() {
        assertThat(run(placeLink, action = DefaultAction.Directions).intentUri)
            .isEqualTo("magicearth://?get_directions&lat=-33.8568&lon=151.2153")
    }

    @Test
    fun directionsLinkAlwaysOpensAsDirections() {
        for (action in DefaultAction.entries) {
            assertThat(run(dirLink, action = action).intentUri)
                .isEqualTo("magicearth://?get_directions&lat=-33.8568&lon=151.2153")
        }
    }

    @Test
    fun nameOnlyAlertsByDefault() {
        val outcome = run(nameLink)
        assertThat(outcome.failure).isEqualTo(FailureReason.NoCoordinates)
        assertThat(outcome.intentUri).isNull()
        assertThat(outcome.parsed?.kind).isEqualTo(LinkKind.NameOnly)
    }

    @Test
    fun nameOnlySearchesByNameWhenChosen() {
        assertThat(run(nameLink, fallback = FallbackMode.NameSearch).intentUri)
            .isEqualTo("magicearth://?q=Sydney%20Opera%20House")
    }

    @Test
    fun textOnlyDirectionsSearchAfterNoticeWhateverTheFallbackMode() {
        for (fallback in FallbackMode.entries) {
            val outcome = run(dirTextLink, fallback = fallback)
            assertThat(outcome.failure).isNull()
            assertThat(outcome.intentUri).isEqualTo("magicearth://?q=Sydney%20Opera%20House")
            assertThat(outcome.searchInstead).isEqualTo("Sydney Opera House")
        }
    }

    @Test
    fun reportedWrapperIsSearchedWithoutNetwork() {
        val outcome = run(MapsLinkParserTest.ROSA_WRAPPER) // noNetwork throws if the resolver is called
        assertThat(outcome.searchInstead).isEqualTo(MapsLinkParserTest.ROSA_DEST)
        assertThat(outcome.intentUri)
            .isEqualTo("magicearth://?q=Rosa%20Italian%2C%2013%2F7-13%20Beach%20Rd%2C%20Coolum%20Beach%20QLD%204573")
        assertThat(outcome.parsed?.kind).isEqualTo(LinkKind.Directions)
    }

    @Test
    fun searchLinksAlwaysSearchWhateverTheFallbackMode() {
        for (fallback in FallbackMode.entries) {
            val withViewport = run("https://www.google.com/maps/search/pizza/@-33.8580,151.2140,15z", fallback = fallback)
            assertThat(withViewport.intentUri).isEqualTo("magicearth://?q=pizza")
            assertThat(withViewport.searchInstead).isNull()
            val plain = run("https://www.google.com/maps/search/coffee+near+me", fallback = fallback)
            assertThat(plain.intentUri).isEqualTo("magicearth://?q=coffee%20near%20me")
        }
    }

    @Test
    fun searchLinkWithCoordinatesIsStillAPlace() {
        assertThat(run("https://www.google.com/maps/search/-33.8568,+151.2153").intentUri)
            .startsWith("magicearth://?show_on_map&lat=-33.8568&lon=151.2153")
    }

    @Test
    fun placeIdOnlySearchCannotSearch() {
        assertThat(run("https://www.google.com/maps/search/?api=1&query_place_id=ChIJ3S").failure)
            .isEqualTo(FailureReason.NoCoordinates)
    }

    @Test
    fun nameOnlySearchHasNoNotice() {
        assertThat(run(nameLink, fallback = FallbackMode.NameSearch).searchInstead).isNull()
    }

    @Test
    fun networkOffStopsBeforeResolving() {
        val outcome = LinkPipeline(MagicEarthLauncher, noNetwork, networkAllowed = { false })
            .process("https://maps.app.goo.gl/abc", DefaultAction.ShowPlace, FallbackMode.Alert)
        assertThat(outcome.failure).isEqualTo(FailureReason.NetworkPermissionMissing)
    }

    @Test
    fun networkOffDoesNotAffectFullLinks() {
        val outcome = LinkPipeline(MagicEarthLauncher, noNetwork, networkAllowed = { false })
            .process(placeLink, DefaultAction.ShowPlace, FallbackMode.Alert)
        assertThat(outcome.intentUri).startsWith("magicearth://?show_on_map")
    }

    @Test
    fun placeIdWithoutLabelCannotSearch() {
        val outcome = run("https://maps.google.com/?cid=3545450935484072529", fallback = FallbackMode.NameSearch)
        assertThat(outcome.failure).isEqualTo(FailureReason.NoCoordinates)
    }

    @Test
    fun unrecognisedLink() {
        assertThat(run("https://example.com/").failure).isEqualTo(FailureReason.LinkNotRecognised)
        assertThat(run("").failure).isEqualTo(FailureReason.LinkNotRecognised)
        assertThat(run("https://www.google.com/maps").failure).isEqualTo(FailureReason.LinkNotRecognised)
    }

    @Test
    fun sharedTextWithNameBeforeUrl() {
        val outcome = run("Sydney Opera House\n$placeLink")
        assertThat(outcome.intentUri).startsWith("magicearth://?show_on_map&lat=-33.8568&lon=151.2153")
        assertThat(outcome.original).isEqualTo("Sydney Opera House\n$placeLink")
    }

    @Test
    fun shortLinkIsResolvedThenParsed() {
        val seen = mutableListOf<String>()
        val outcome = pipeline { url -> seen += url; ShortLinkResolver.Outcome.Resolved(placeLink) }
            .process("https://maps.app.goo.gl/abc", DefaultAction.ShowPlace, FallbackMode.Alert)
        assertThat(seen).containsExactly("https://maps.app.goo.gl/abc")
        assertThat(outcome.resolved).isEqualTo(placeLink)
        assertThat(outcome.resolvedIfDifferent).isEqualTo(placeLink)
        assertThat(outcome.intentUri).startsWith("magicearth://?show_on_map")
    }

    @Test
    fun shortLinkFailureCarriesCause() {
        val outcome = pipeline { ShortLinkResolver.Outcome.Failed("No network connection") }
            .process("https://goo.gl/maps/abc", DefaultAction.ShowPlace, FallbackMode.Alert)
        assertThat(outcome.failure).isEqualTo(FailureReason.ShortLinkUnresolved("No network connection"))
        assertThat(outcome.original).isEqualTo("https://goo.gl/maps/abc")
    }

    @Test
    fun fullLinkNeverUsesNetwork() {
        // noNetwork throws if called.
        run(placeLink)
        run("https://consent.google.com/m?continue=$placeLink")
    }
}
