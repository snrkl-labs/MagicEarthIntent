package org.snrkl.magicearthintent.link

import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * Short Link Resolver: follows HTTP redirects manually to turn a Short link into a Full link.
 *
 * Plain [HttpURLConnection]. No dependency; `instanceFollowRedirects = false` gives per-hop
 * control; no CookieHandler is installed, so nothing is stored; per-connection timeouts.
 *
 * Limits: at most [maxHops] hops, 5 s connect and 5 s read timeouts. A hop landing on
 * `consent.google.*` yields its `continue` target. Resolution stops as soon as a hop's target
 * [isFinal] (by default: a Full Google Maps link), so Google's map page itself is never fetched.
 * The only requests made are to the redirect servers.
 */
class ShortLinkResolver(
    private val maxHops: Int = 5,
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 5_000,
    private val isFinal: (String) -> Boolean = MapsLinkParser::isFullLink,
) {
    /** Outcome of a resolution: the full URL, or a short cause for the Failure Alert. */
    sealed interface Outcome {
        data class Resolved(val url: String) : Outcome
        data class Failed(val cause: String) : Outcome
    }

    /** Blocking. Call from Dispatchers.IO. */
    fun resolve(shortUrl: String): Outcome {
        var current = shortUrl
        repeat(maxHops) {
            val location = try {
                nextHop(current)
            } catch (e: SocketTimeoutException) {
                return Outcome.Failed("The request timed out")
            } catch (e: UnknownHostException) {
                return Outcome.Failed("No network connection")
            } catch (e: IOException) {
                return Outcome.Failed("Network error: ${e.javaClass.simpleName}")
            } catch (e: SecurityException) {
                // Stock Android without INTERNET, or GrapheneOS with the Network permission off.
                return Outcome.Failed("Network access is blocked for this app")
            } catch (e: HttpStatus) {
                return Outcome.Failed("Unexpected response (HTTP ${e.code})")
            }
            val target = MapsLinkParser.unwrap(location)
            if (isFinal(target)) return Outcome.Resolved(target)
            current = target
        }
        return Outcome.Failed("Too many redirects")
    }

    private class HttpStatus(val code: Int) : Exception()

    /** Requests [url] once and returns the absolute redirect target. */
    private fun nextHop(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.useCaches = false
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "MapIntentRouter")
            val code = connection.responseCode
            val location = connection.getHeaderField("Location")
            if (code !in 300..399 || location.isNullOrBlank()) throw HttpStatus(code)
            return URL(URL(url), location).toString()
        } finally {
            connection.disconnect()
        }
    }
}
