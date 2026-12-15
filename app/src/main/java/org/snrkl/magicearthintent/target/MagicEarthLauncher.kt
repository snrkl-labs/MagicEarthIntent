package org.snrkl.magicearthintent.target

import android.content.Intent
import android.net.Uri
import java.net.URLEncoder
import java.util.Locale

/**
 * Magic Earth Launcher: the Magic Earth [MapTarget].
 *
 * URI contract. Source: Magic Earth's developer page (https://www.magicearth.com/developers/, now
 * 404; Wayback Machine snapshot of 2025-02-19), checked on a phone on 2026-12-15 against the
 * current Magic Earth build:
 *  - `magicearth://?show_on_map&lat=..&lon=..[&name=..]`  map pin with a route button
 *  - `magicearth://?get_directions&lat=..&lon=..`        route ready, "Navigation" to start
 *  - `magicearth://?q=..`                                name search pre-filled
 * `daddr=` (documented) does nothing in the current build, so text-only destinations go through
 * Fallback Mode instead. Values are percent-encoded with `%20` for spaces (verified with
 * "Cafe & Bar + Co").
 */
object MagicEarthLauncher : MapTarget {

    override val packageName: String = "com.generalmagic.magicearth"

    override fun showPlaceUri(lat: Double, lon: Double, label: String?): String {
        val name = label?.takeIf { it.isNotBlank() }?.let { "&name=${encode(it)}" } ?: ""
        return "magicearth://?show_on_map&lat=${format(lat)}&lon=${format(lon)}$name"
    }

    override fun directionsUri(lat: Double, lon: Double, label: String?): String =
        "magicearth://?get_directions&lat=${format(lat)}&lon=${format(lon)}"

    override fun nameSearchUri(text: String): String = "magicearth://?q=${encode(text)}"

    /** The explicit, package-pinned VIEW intent for [uri]. Never an implicit chooser. */
    fun buildIntent(uri: String): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(uri))
            .setPackage(packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun format(value: Double): String = String.format(Locale.ROOT, "%.6f", value)
        .trimEnd('0').trimEnd('.')

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
