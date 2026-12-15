package org.snrkl.magicearthintent.link

/** Link Kind: what a Google Maps link describes. */
enum class LinkKind {
    /** A single location with coordinates. */
    Place,

    /** A route link. Destination only; the origin is ignored. */
    Directions,

    /** A place name or search text with no coordinates. Subject to Fallback Mode. */
    NameOnly,
}

/**
 * Parsed Location: the result of parsing a full Google Maps link.
 *
 * [lat]/[lon] are both present or both null. A [LinkKind.NameOnly] result with a null [label]
 * means the link was recognised but carries neither coordinates nor usable text (for example a
 * place-ID-only link); it can only end in the "no coordinates" Failure Alert.
 */
data class ParsedLocation(
    val kind: LinkKind,
    val lat: Double? = null,
    val lon: Double? = null,
    val label: String? = null,
    /**
     * True for a Google Maps search link (`/maps/search/...`). A search link with no coordinates is
     * always handed off as a Name Search: it is explicitly a search, so Fallback Mode does not apply.
     */
    val searchLink: Boolean = false,
) {
    val hasCoordinates: Boolean get() = lat != null && lon != null
}
