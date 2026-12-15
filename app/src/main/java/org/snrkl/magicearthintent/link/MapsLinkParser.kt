package org.snrkl.magicearthintent.link

import java.net.URLDecoder

/**
 * Maps Link Parser: turns a full Google Maps URL into a [ParsedLocation].
 *
 * Pure Kotlin, no Android dependencies, so it is fully unit-testable. Precedence,
 * first match wins:
 *  1. Pin coordinates `!3d<lat>!4d<lon>` in the `data=` segment -> Place.
 *  2. Directions: `/maps/dir/.../<dest>`, `api=1` + `destination=`, legacy `daddr=` -> Directions.
 *     When the destination is text, its coordinates are taken from the route's `data=` waypoints
 *     if Google included them. The origin is ignored.
 *  3. Coordinate values: `query=`, `q=`, `ll=`, `center=` (and `/place/<lat,lon>`,
 *     `/search/<lat,lon>`) -> Place.
 *  4. Viewport `@<lat>,<lon>,<zoom>z` -> Place. Ranked below the pin: it is the map centre.
 *     Not for search links (`/maps/search/<text>/@...`): there the viewport is only where the map
 *     was, so the text wins (step 5). (2026-12-15)
 *  5. Text only: `q=`, `query=`, `/maps/place/<name>/`, `/maps/search/<text>/` -> Name Only.
 *     Place-ID-only links (`ftid=`, `cid=`, `query_place_id=`, `q=place_id:`) -> Name Only with
 *     the label if there is one, otherwise Name Only with no label (a "no coordinates" failure).
 *  6. Nothing usable -> null (link not recognised).
 *
 * Short links are not parsed here; they must be resolved by the Short Link Resolver first.
 */
object MapsLinkParser {

    private const val MAX_UNWRAP_DEPTH = 3

    private val tldPattern = """[a-z]{2,3}(?:\.[a-z]{2})?"""
    private val mapsSubdomainHost = Regex("""^maps\.google\.$tldPattern$""")
    private val googleHost = Regex("""^(?:www\.)?google\.$tldPattern$""")
    private val consentHost = Regex("""^consent\.google\.$tldPattern$""")

    private val urlShape = Regex("""^(https?)://([^/?#\s]+)([^?#\s]*)(?:\?([^#\s]*))?(?:#\S*)?$""", RegexOption.IGNORE_CASE)
    private val pin = Regex("""!3d([+-]?\d+(?:\.\d+)?)!4d([+-]?\d+(?:\.\d+)?)""")
    private val viewport = Regex("""^@([+-]?\d+(?:\.\d+)?),([+-]?\d+(?:\.\d+)?)(?:,|$)""")
    private val coordinatePair = Regex("""^([+-]?\d{1,2}(?:\.\d+)?)\s*,\s*([+-]?\d{1,3}(?:\.\d+)?)\s*(?:\((.*)\))?$""")
    private val urlInText = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private const val TRAILING_PUNCTUATION = ".,;:!?)]}>'\""

    // ---------------------------------------------------------------- link recognition

    /** True for a Short link (`maps.app.goo.gl`, `goo.gl/maps`), which must be resolved first. */
    fun isShortLink(url: String): Boolean {
        val u = split(url) ?: return false
        if (u.host == "maps.app.goo.gl" && (u.param("link") != null || u.param("afl") != null) && isFullLink(url)) return false
        return u.host == "maps.app.goo.gl" ||
            (u.host == "goo.gl" || u.host == "www.goo.gl") && u.path.startsWith("/maps")
    }

    /** True for a Full Google Maps link (or a consent wrapper around one). */
    fun isFullLink(url: String): Boolean {
        val u = split(url) ?: return false
        if (consentHost.matches(u.host)) {
            val target = u.param("continue") ?: return false
            return isFullLink(target)
        }
        if (u.host == "maps.app.goo.gl") {
            return listOfNotNull(u.param("link"), u.param("afl")).any { isFullLink(it) }
        }
        return isFullMapsHost(u)
    }

    /** True for any Google Maps link this app handles. */
    fun isMapsLink(url: String): Boolean = isShortLink(url) || isFullLink(url)

    /**
     * Share Target: returns the first Google Maps URL in shared text. Shared text often carries the
     * place name before the URL, e.g. "Sydney Opera House https://maps.app.goo.gl/abc".
     */
    fun extractFromSharedText(text: String): String? =
        urlInText.findAll(text)
            .map { it.value.trimEnd { c -> c in TRAILING_PUNCTUATION } }
            .firstOrNull { isMapsLink(it) }

    /**
     * Unwraps links that carry the real Google Maps link inside them, without any network request:
     *  - `consent.google.*?continue=<target>` (cookie consent interstitial);
     *  - Google's app-link wrapper on the short-link host, `maps.app.goo.gl/?link=<target>&afl=...`
     *    (shown by Google Maps on the web as "open in app").
     * Returns [url] unchanged when it is not such a wrapper, or the wrapped target is not a Full link.
     */
    fun unwrap(url: String): String {
        var current = url.trim()
        repeat(MAX_UNWRAP_DEPTH) {
            val u = split(current) ?: return current
            val target = when {
                consentHost.matches(u.host) -> u.param("continue")
                u.host == "maps.app.goo.gl" ->
                    listOfNotNull(u.param("link"), u.param("afl")).firstOrNull { isFullLink(it) }
                else -> null
            } ?: return current
            current = target.trim()
        }
        return current
    }

    // ---------------------------------------------------------------- parsing

    /** Parses a full Google Maps link. Returns null when nothing usable is found. */
    fun parse(url: String): ParsedLocation? {
        val u = split(unwrap(url)) ?: return null
        if (!isFullMapsHost(u)) return null

        val segments = u.path.split('/').filter { it.isNotEmpty() }
        val mapsSegments = if (segments.firstOrNull() == "maps") segments.drop(1) else segments
        val dataSegment = segments.firstOrNull { it.startsWith("data=") }?.let(::decodePercent)

        val isSearchLink = mapsSegments.firstOrNull() == "search"
        val placeName = segmentAfter(mapsSegments, "place")
        val searchText = segmentAfter(mapsSegments, "search")
        val textParams = listOf("q", "query").mapNotNull { u.param(it) }
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("place_id:") && !looksLikeCoordinates(it) }

        val label: String? = placeName?.takeIf { !looksLikeCoordinates(it) }
            ?: textParams.firstOrNull()

        // 1. Pin coordinates.
        val pinSource = decodePercent(u.path)
        pin.findAll(pinSource).forEach { m ->
            val lat = m.groupValues[1].toDouble()
            val lon = m.groupValues[2].toDouble()
            if (valid(lat, lon)) return ParsedLocation(LinkKind.Place, lat, lon, label)
        }

        // 2. Directions.
        directions(u, mapsSegments, dataSegment)?.let { return it }

        // 3. Explicit coordinate values.
        for (key in listOf("query", "q", "ll", "center")) {
            val value = u.param(key) ?: continue
            coordinates(value)?.let { (lat, lon, inlineLabel) ->
                return ParsedLocation(LinkKind.Place, lat, lon, inlineLabel ?: label)
            }
        }
        for (segment in listOfNotNull(placeName, searchText)) {
            coordinates(segment)?.let { (lat, lon, _) -> return ParsedLocation(LinkKind.Place, lat, lon, label) }
        }

        // 4. Viewport (not for search links with text).
        val searchHasText = isSearchLink && (label != null || searchText?.let { !looksLikeCoordinates(it) } == true)
        if (!searchHasText) segments.firstOrNull { it.startsWith("@") }?.let { at ->
            viewport.find(at)?.let { m ->
                val lat = m.groupValues[1].toDouble()
                val lon = m.groupValues[2].toDouble()
                if (valid(lat, lon)) return ParsedLocation(LinkKind.Place, lat, lon, label ?: searchText)
            }
        }

        // 5. Text only.
        val text = label ?: searchText?.takeIf { !looksLikeCoordinates(it) }
        if (text != null) return ParsedLocation(LinkKind.NameOnly, label = text, searchLink = isSearchLink)
        val placeIdOnly = listOf("ftid", "cid", "query_place_id").any { u.param(it) != null } ||
            listOf("q", "query").any { u.param(it)?.startsWith("place_id:") == true }
        if (placeIdOnly) return ParsedLocation(LinkKind.NameOnly, searchLink = isSearchLink)

        // 6. Nothing usable.
        return null
    }

    private fun directions(u: Url, mapsSegments: List<String>, dataSegment: String?): ParsedLocation? {
        val dirIndex = mapsSegments.indexOf("dir")
        val apiDestination = if (u.param("api") == "1") u.param("destination") else null
        val daddr = u.param("daddr")
        if (dirIndex < 0 && apiDestination == null && daddr == null) return null

        val pathDestination = if (dirIndex >= 0) {
            mapsSegments.drop(dirIndex + 1)
                .filterNot { it.startsWith("@") || it.startsWith("data=") || it.startsWith("am=") }
                .map(::decodeComponent)
                .lastOrNull { it.isNotBlank() }
        } else {
            null
        }
        val destination = (apiDestination ?: daddr ?: pathDestination)?.trim()?.takeIf { it.isNotEmpty() }

        coordinates(destination)?.let { (lat, lon, inlineLabel) ->
            return ParsedLocation(LinkKind.Directions, lat, lon, inlineLabel)
        }
        val fromData = dataSegment?.let(::lastWaypoint)
        return when {
            destination != null && fromData != null ->
                ParsedLocation(LinkKind.Directions, fromData.first, fromData.second, destination)
            destination != null -> ParsedLocation(LinkKind.Directions, label = destination)
            fromData != null -> ParsedLocation(LinkKind.Directions, fromData.first, fromData.second)
            else -> null
        }
    }

    // ---------------------------------------------------------------- data= waypoints

    /**
     * Google's `data=` segment is a flattened message tree: tokens `!<field><type><value>`, where a
     * type `m` token's value is the number of descendant tokens that follow it. A route lists its
     * waypoints as consecutive field-1 messages; a waypoint with known coordinates carries a
     * `2m2!1d<lon>!2d<lat>` child. Returns (lat, lon) of the last waypoint, if it has them.
     */
    private fun lastWaypoint(data: String): Pair<Double, Double>? {
        val tokens = data.removePrefix("data=").split('!').filter { it.isNotEmpty() }
        val tree = runCatching { buildTree(tokens, 0, tokens.size).first }.getOrNull() ?: return null
        val waypoints = findWaypointList(tree) ?: return null
        val last = waypoints.last()
        val point = last.children.firstOrNull { it.field == 2 && it.type == 'm' } ?: return null
        val lon = point.children.firstOrNull { it.field == 1 && it.type == 'd' }?.value?.toDoubleOrNull()
        val lat = point.children.firstOrNull { it.field == 2 && it.type == 'd' }?.value?.toDoubleOrNull()
        return if (lat != null && lon != null && valid(lat, lon)) lat to lon else null
    }

    private class Node(val field: Int, val type: Char, val value: String, val children: List<Node>)

    private val tokenShape = Regex("""^(\d+)([a-z])(.*)$""")

    /** Builds nodes from tokens[start until end]. Returns the nodes and the index after them. */
    private fun buildTree(tokens: List<String>, start: Int, end: Int): Pair<List<Node>, Int> {
        val nodes = mutableListOf<Node>()
        var i = start
        while (i < end) {
            val m = tokenShape.find(tokens[i]) ?: error("bad token")
            val field = m.groupValues[1].toInt()
            val type = m.groupValues[2][0]
            val value = m.groupValues[3]
            i++
            if (type == 'm') {
                val count = value.toInt()
                require(i + count <= end) { "message overruns parent" }
                val (children, _) = buildTree(tokens, i, i + count)
                nodes += Node(field, type, value, children)
                i += count
            } else {
                nodes += Node(field, type, value, emptyList())
            }
        }
        return nodes to i
    }

    private fun findWaypointList(nodes: List<Node>): List<Node>? {
        val waypoints = nodes.filter { it.field == 1 && it.type == 'm' }
        val looksLikeRoute = waypoints.size >= 2 && waypoints.all { w ->
            w.children.isEmpty() || w.children.any { it.field == 2 && it.type == 'm' } ||
                w.children.any { it.field == 1 && it.type == 'm' }
        }
        if (looksLikeRoute) return waypoints
        for (n in nodes) {
            if (n.type == 'm') findWaypointList(n.children)?.let { return it }
        }
        return null
    }

    // ---------------------------------------------------------------- helpers

    private class Url(val host: String, val path: String, val query: List<Pair<String, String>>) {
        fun param(key: String): String? = query.firstOrNull { it.first == key }?.second
    }

    private fun split(url: String): Url? {
        val m = urlShape.find(url.trim()) ?: return null
        val authority = m.groupValues[2].substringAfterLast('@').substringBefore(':').lowercase()
        val query = m.groupValues[4].split('&').filter { it.isNotEmpty() }.map { pair ->
            val key = decodeComponent(pair.substringBefore('='))
            val value = if ('=' in pair) decodeComponent(pair.substringAfter('=')) else ""
            key to value
        }
        return Url(authority, m.groupValues[3], query)
    }

    private fun isFullMapsHost(u: Url): Boolean =
        mapsSubdomainHost.matches(u.host) ||
            googleHost.matches(u.host) && (u.path == "/maps" || u.path.startsWith("/maps/"))

    private fun segmentAfter(segments: List<String>, name: String): String? {
        val i = segments.indexOf(name)
        if (i < 0 || i + 1 >= segments.size) return null
        val next = segments[i + 1]
        if (next.startsWith("@") || next.startsWith("data=")) return null
        return decodeComponent(next).trim().takeIf { it.isNotEmpty() }
    }

    private data class CoordinateText(val lat: Double, val lon: Double, val label: String?)

    /** Parses "lat,lon" or "lat,lon(Label)", with an optional "loc:" prefix. Validates ranges. */
    private fun coordinates(value: String?): CoordinateText? {
        val v = value?.trim()?.removePrefix("loc:")?.trim() ?: return null
        val m = coordinatePair.find(v) ?: return null
        val lat = m.groupValues[1].toDouble()
        val lon = m.groupValues[2].toDouble()
        if (!valid(lat, lon)) return null
        return CoordinateText(lat, lon, m.groupValues[3].trim().takeIf { it.isNotEmpty() })
    }

    /** Coordinate-shaped, valid or not. Such values are never used as a label or search text. */
    private fun looksLikeCoordinates(value: String): Boolean =
        coordinatePair.containsMatchIn(value.trim().removePrefix("loc:").trim())

    private fun valid(lat: Double, lon: Double): Boolean =
        lat in -90.0..90.0 && lon in -180.0..180.0 && !(lat == 0.0 && lon == 0.0)

    /** URL-decodes a component, `+` to space. Malformed escapes are left as they are. */
    private fun decodeComponent(s: String): String =
        runCatching { URLDecoder.decode(s, "UTF-8") }.getOrElse { s.replace('+', ' ') }

    /** Decodes `%XX` escapes only, keeping `+`. Used before matching `!3d`/`!4d` tokens. */
    private fun decodePercent(s: String): String =
        runCatching { URLDecoder.decode(s.replace("+", "%2B"), "UTF-8") }.getOrElse { s }
}
