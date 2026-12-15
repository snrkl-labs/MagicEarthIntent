package org.snrkl.magicearthintent.target

/**
 * Map Target: the small interface the outgoing handoff sits behind, so a second target map app
 * (post-MVP) is an addition rather than a rework of the Link Pipeline.
 *
 * Implementations build URI strings only; they never send an implicit intent. The caller always
 * targets [packageName] explicitly.
 */
interface MapTarget {
    /** Package every outgoing intent is pinned to with `setPackage()`. */
    val packageName: String

    /** Show a single place. */
    fun showPlaceUri(lat: Double, lon: Double, label: String?): String

    /** Directions to a destination from the current location. */
    fun directionsUri(lat: Double, lon: Double, label: String?): String

    /** Search by name or text (Fallback Mode = Name Search). */
    fun nameSearchUri(text: String): String
}
