package org.snrkl.magicearthintent.link

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Fixture corpus for the Maps Link Parser: one row per URL shape the parser handles. Each row states
 * the expected kind, coordinates and label, or null for "nothing usable".
 */
@RunWith(Parameterized::class)
class MapsLinkParserTest(private val name: String, private val url: String, private val expected: ParsedLocation?) {

    companion object {
        private fun place(lat: Double, lon: Double, label: String? = null) = ParsedLocation(LinkKind.Place, lat, lon, label)
        private fun dir(lat: Double?, lon: Double?, label: String? = null) = ParsedLocation(LinkKind.Directions, lat, lon, label)
        private fun nameOnly(label: String?) = ParsedLocation(LinkKind.NameOnly, label = label)
        private fun search(label: String?) = ParsedLocation(LinkKind.NameOnly, label = label, searchLink = true)

        /** Real report 2026-12-15: Google Maps web "open in app" wrapper around a directions link. */
        const val ROSA_WRAPPER = "https://maps.app.goo.gl/?utm_campaign=ml-adir&pcampaignid=ml-adir&apn=com.google.android.apps.maps&amv=965100030&link=https%3A%2F%2Fwww.google.com%2Fmaps%2Fdir%2F%2FRosa%2BItalian%2C%2B13%252F7-13%2BBeach%2BRd%2C%2BCoolum%2BBeach%2BQLD%2B4573%2F%40-26.5304445%2C153.0914069%2C16z%2Fdata%3D!4m5!4m4!1m0!1m2!1m1!1s0x6b9371ef4cb7a6cf%3A0x134345fe50ecf7a6%3Fentry%3Dmfs%26utm_campaign%3Dml-adir%26coh%3D230964%26g_ep%3DEg1tbF8yMDI2MTIwOF8wIJvbDyoASAJQAQ%253D%253D&afl=https%3A%2F%2Fwww.google.com%2Fmaps%2Fdir%2F%2FRosa%2BItalian%2C%2B13%252F7-13%2BBeach%2BRd%2C%2BCoolum%2BBeach%2BQLD%2B4573%2F%40-26.5304445%2C153.0914069%2C16z%2Fdata%3D!4m5!4m4!1m0!1m2!1m1!1s0x6b9371ef4cb7a6cf%3A0x134345fe50ecf7a6%3Fentry%3Dmfs%26utm_campaign%3Dml-adir%26coh%3D230964%26g_ep%3DEg1tbF8yMDI2MTIwOF8wIJvbDyoASAJQAQ%253D%253D&isi=585027354&ibi=com.google.Maps&ius=comgooglemapsurl&pt=9008&mt=8&ct=ml-adir&ifl=https%3A%2F%2Fapps.apple.com%2Fapp%2Fid585027354%3Fct%3Dml-adir%26pt%3D9008%26mt%3D8%26ppid%3Da2beb448-b2c7-4ed7-ae8b-78fdcf9f33a8&efr=1"
        const val ROSA_DEST = "Rosa Italian, 13/7-13 Beach Rd, Coolum Beach QLD 4573"

        // Pin (!3d!4d) deliberately differs from the viewport (@...) so the precedence is visible.
        private const val PIN_DATA = "data=!3m1!4b1!4m6!3m5!1s0x6b12ae665e892fdd:0x3133f8d75a1ac251!8m2!3d-33.8567844!4d151.2152967!16zL20vMDZfbms"

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun corpus(): List<Array<Any?>> = listOf(
            // 1. Pin coordinates
            arrayOf("place: pin beats viewport",
                "https://www.google.com/maps/place/Sydney+Opera+House/@-33.8580,151.2140,17z/$PIN_DATA",
                place(-33.8567844, 151.2152967, "Sydney Opera House")),
            arrayOf("place: percent-encoded name",
                "https://www.google.com/maps/place/Caf%C3%A9+%26+Bar/@-33.8580,151.2140,17z/$PIN_DATA",
                place(-33.8567844, 151.2152967, "Café & Bar")),
            arrayOf("place: com.au host",
                "https://www.google.com.au/maps/place/Sydney+Opera+House/@-33.8580,151.2140,17z/$PIN_DATA",
                place(-33.8567844, 151.2152967, "Sydney Opera House")),
            arrayOf("place: maps.google.com path",
                "https://maps.google.com/maps/place/Sydney+Opera+House/@-33.8580,151.2140,17z/$PIN_DATA",
                place(-33.8567844, 151.2152967, "Sydney Opera House")),
            arrayOf("place: pin with percent-encoded !",
                "https://www.google.com/maps/place/Opera/data=%213m1%214b1%213d-33.8567844%214d151.2152967",
                place(-33.8567844, 151.2152967, "Opera")),
            arrayOf("consent wrapper around a place link",
                "https://consent.google.com/m?continue=https://www.google.com/maps/place/Sydney%2BOpera%2BHouse/@-33.85,151.21,17z/data%3D!3m1!4b1!4m6!3m5!1s0x0:0x0!8m2!3d-33.8568!4d151.2153&gl=AU&hl=en",
                place(-33.8568, 151.2153, "Sydney Opera House")),

            // 2. Directions
            arrayOf("dir: api=1 destination coordinates",
                "https://www.google.com/maps/dir/?api=1&destination=-33.8568,151.2153",
                dir(-33.8568, 151.2153)),
            arrayOf("dir: api=1 destination text (encoded comma)",
                "https://www.google.com/maps/dir/?api=1&origin=Central&destination=Sydney+Opera+House%2C+Bennelong+Point",
                dir(null, null, "Sydney Opera House, Bennelong Point")),
            arrayOf("dir: path with data waypoints, origin ignored",
                "https://www.google.com/maps/dir/Central+Station,+Sydney/Sydney+Opera+House/@-33.87,151.21,14z/data=!3m1!4b1!4m14!4m13!1m5!1m1!1s0x6b12ae1b37b7bd4f:0x4c0dc7f5f0fd2b7f!2m2!1d151.2062!2d-33.8833!1m5!1m1!1s0x6b12ae665e892fdd:0x3133f8d75a1ac251!2m2!1d151.2153!2d-33.8568!3e0",
                dir(-33.8568, 151.2153, "Sydney Opera House")),
            arrayOf("dir: path, destination waypoint without coordinates",
                "https://www.google.com/maps/dir/-33.8833,151.2062/Sydney+Opera+House/@-33.87,151.21,14z/data=!4m9!4m8!1m1!4e1!1m5!1m1!1s0x6b12ae665e892fdd:0x3133f8d75a1ac251!3e0",
                dir(null, null, "Sydney Opera House")),
            arrayOf("dir: empty origin, coordinate destination",
                "https://www.google.com/maps/dir//-33.8568,151.2153/@-33.87,151.21,14z",
                dir(-33.8568, 151.2153)),
            arrayOf("dir: legacy daddr coordinates",
                "https://maps.google.com/maps?saddr=Central+Station&daddr=-33.8568,151.2153",
                dir(-33.8568, 151.2153)),
            arrayOf("dir: legacy daddr text",
                "https://maps.google.com/?daddr=Sydney+Opera+House",
                dir(null, null, "Sydney Opera House")),

            arrayOf("dir: app-link wrapper, text destination with place id only (real report)",
                ROSA_WRAPPER, dir(null, null, ROSA_DEST)),
            arrayOf("dir: app-link wrapper with afl only",
                "https://maps.app.goo.gl/?afl=https%3A%2F%2Fwww.google.com%2Fmaps%2Fdir%2F%2F-33.8568%2C151.2153&efr=1",
                dir(-33.8568, 151.2153)),

            // 3. Coordinate query values
            arrayOf("q=lat,lon", "https://maps.google.com/?q=-33.8568,151.2153", place(-33.8568, 151.2153)),
            arrayOf("q=lat,lon with spaces and plus", "https://maps.google.com/?q=-33.8568,+151.2153", place(-33.8568, 151.2153)),
            arrayOf("q=loc:lat,lon", "https://maps.google.com/maps?q=loc:-33.8568,151.2153", place(-33.8568, 151.2153)),
            arrayOf("q=lat,lon(label)", "https://maps.google.com/?q=-33.8568,151.2153(Opera+House)", place(-33.8568, 151.2153, "Opera House")),
            arrayOf("api=1 search query coordinates",
                "https://www.google.com/maps/search/?api=1&query=-33.8568%2C151.2153", place(-33.8568, 151.2153)),
            arrayOf("ll=", "https://maps.google.com/maps?ll=-33.8568,151.2153&z=15", place(-33.8568, 151.2153)),
            arrayOf("center=", "https://www.google.com/maps/@?api=1&map_action=map&center=-33.8568,151.2153&zoom=15",
                place(-33.8568, 151.2153)),
            arrayOf("search path coordinates", "https://www.google.com/maps/search/-33.8568,+151.2153?entry=tts",
                place(-33.8568, 151.2153)),
            arrayOf("place path coordinates (dropped pin)", "https://www.google.com/maps/place/-33.8568,151.2153/@-33.85,151.21,17z",
                place(-33.8568, 151.2153)),

            // 4. Viewport
            arrayOf("viewport only", "https://www.google.com/maps/@-33.8568,151.2153,15z", place(-33.8568, 151.2153)),
            arrayOf("viewport in metres (satellite)", "https://www.google.com/maps/@-33.8568,151.2153,250m/data=!3m1!1e3",
                place(-33.8568, 151.2153)),
            arrayOf("place name with viewport, no pin",
                "https://www.google.com/maps/place/Sydney+Opera+House/@-33.8580,151.2140,17z",
                place(-33.8580, 151.2140, "Sydney Opera House")),
            arrayOf("search text with viewport is a search, not the map centre",
                "https://www.google.com/maps/search/pizza/@-33.8580,151.2140,15z",
                search("pizza")),
            arrayOf("search text with viewport and data",
                "https://www.google.com/maps/search/coffee+near+Coolum/@-26.53,153.09,14z/data=!3m1!4b1?entry=ttu",
                search("coffee near Coolum")),

            // 5. Text only
            arrayOf("q=text", "https://maps.google.com/maps?q=Sydney+Opera+House", nameOnly("Sydney Opera House")),
            arrayOf("q=text percent-encoded", "https://maps.google.com/?q=Caf%C3%A9%20%26%20Bar%20%2B%20Co", nameOnly("Café & Bar + Co")),
            arrayOf("api=1 search query text", "https://www.google.com/maps/search/?api=1&query=Sydney+Opera+House",
                search("Sydney Opera House")),
            arrayOf("place name only", "https://www.google.com/maps/place/Sydney+Opera+House/", nameOnly("Sydney Opera House")),
            arrayOf("search text only", "https://www.google.com/maps/search/coffee+near+me", search("coffee near me")),
            arrayOf("place id with text", "https://maps.google.com/?q=Sydney+Opera+House&ftid=0x6b12ae665e892fdd:0x3133f8d75a1ac251",
                nameOnly("Sydney Opera House")),
            arrayOf("cid only", "https://maps.google.com/?cid=3545450935484072529", nameOnly(null)),
            arrayOf("query text with query_place_id", "https://www.google.com/maps/search/?api=1&query=Opera&query_place_id=ChIJ3S-JXmauEmsRUcIaWtf4MzE",
                search("Opera")),
            arrayOf("query_place_id only", "https://www.google.com/maps/search/?api=1&query_place_id=ChIJ3S-JXmauEmsRUcIaWtf4MzE",
                search(null)),
            arrayOf("q=place_id: prefix", "https://www.google.com/maps/search/?api=1&q=place_id:ChIJ3S-JXmauEmsRUcIaWtf4MzE",
                search(null)),

            // Validation and recognition
            arrayOf("0,0 rejected", "https://maps.google.com/?q=0,0", null),
            arrayOf("out of range rejected", "https://maps.google.com/?q=95.5,200.1", null),
            arrayOf("uppercase scheme and host", "HTTPS://MAPS.GOOGLE.COM/?q=-33.8568,151.2153", place(-33.8568, 151.2153)),
            arrayOf("http scheme", "http://maps.google.com/?q=-33.8568,151.2153", place(-33.8568, 151.2153)),
            arrayOf("google search is not maps", "https://www.google.com/search?q=sydney", null),
            arrayOf("non-google host", "https://example.com/maps/place/Sydney/@-33.85,151.21,17z", null),
            arrayOf("maps with nothing usable", "https://www.google.com/maps", null),
            arrayOf("not a URL", "Sydney Opera House", null),
            arrayOf("short link is not parsed directly", "https://maps.app.goo.gl/abc123", null),
        )
    }

    @Test
    fun parses() {
        assertThat(MapsLinkParser.parse(url)).isEqualTo(expected)
    }
}
