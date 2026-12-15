package org.snrkl.magicearthintent.link

import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import java.net.ServerSocket

/** Short Link Resolver against a local mock HTTP server. No live network. */
class ShortLinkResolverTest {

    private val server = MockHttpServer()
    private val base = server.base

    @After
    fun stop() = server.close()

    private fun redirect(code: Int, location: String, cookie: Boolean = false): (MockHttpServer.Seen) -> Pair<Int, Map<String, String>> = {
        code to buildMap {
            put("Location", location)
            if (cookie) put("Set-Cookie", "NID=tracking; Path=/")
        }
    }

    private val full = "https://www.google.com/maps/place/Sydney+Opera+House/@-33.85,151.21,17z/data=!3d-33.8568!4d151.2153"

    @Test
    fun followsRelativeAndAbsoluteRedirectsAndStopsAtFullLink() {
        server.route("/a", redirect(302, "/b", cookie = true))
        server.route("/b", redirect(301, full))
        val outcome = ShortLinkResolver().resolve("$base/a")
        assertThat(outcome).isEqualTo(ShortLinkResolver.Outcome.Resolved(full))
        // Two requests to the redirect server; Google's map page itself is never fetched.
        assertThat(server.requests.map { it.path }).containsExactly("/a", "/b").inOrder()
    }

    @Test
    fun storesNoCookies() {
        server.route("/a", redirect(302, "/b", cookie = true))
        server.route("/b", redirect(302, full))
        ShortLinkResolver().resolve("$base/a")
        assertThat(server.requests.map { it.headers["cookie"] }).containsExactly(null, null)
    }

    @Test
    fun takesConsentContinueTarget() {
        val consent = "https://consent.google.com/m?continue=https%3A%2F%2Fwww.google.com%2Fmaps%2F%40-33.8%2C151.2%2C15z&gl=AU"
        server.route("/a", redirect(302, consent))
        val outcome = ShortLinkResolver().resolve("$base/a")
        assertThat(outcome).isEqualTo(ShortLinkResolver.Outcome.Resolved("https://www.google.com/maps/@-33.8,151.2,15z"))
        assertThat(server.requests).hasSize(1)
    }

    @Test
    fun stopsAfterFiveHops() {
        server.route("/loop", redirect(302, "/loop"))
        val outcome = ShortLinkResolver().resolve("$base/loop")
        assertThat(outcome).isEqualTo(ShortLinkResolver.Outcome.Failed("Too many redirects"))
        assertThat(server.requests).hasSize(5)
    }

    @Test
    fun okWithoutRedirectIsUnexpected() {
        server.route("/a") { 200 to emptyMap() }
        assertThat(ShortLinkResolver().resolve("$base/a"))
            .isEqualTo(ShortLinkResolver.Outcome.Failed("Unexpected response (HTTP 200)"))
    }

    @Test
    fun notFoundIsUnexpected() {
        assertThat(ShortLinkResolver().resolve("$base/missing"))
            .isEqualTo(ShortLinkResolver.Outcome.Failed("Unexpected response (HTTP 404)"))
    }

    @Test
    fun redirectWithoutLocationIsUnexpected() {
        server.route("/a") { 302 to emptyMap() }
        assertThat(ShortLinkResolver().resolve("$base/a"))
            .isEqualTo(ShortLinkResolver.Outcome.Failed("Unexpected response (HTTP 302)"))
    }

    @Test
    fun readTimeout() {
        server.route("/slow") {
            Thread.sleep(1_000)
            302 to mapOf("Location" to full)
        }
        val outcome = ShortLinkResolver(readTimeoutMs = 200).resolve("$base/slow")
        assertThat(outcome).isEqualTo(ShortLinkResolver.Outcome.Failed("The request timed out"))
    }

    @Test
    fun connectionRefused() {
        val port = ServerSocket(0).use { it.localPort }
        val outcome = ShortLinkResolver().resolve("http://127.0.0.1:$port/a")
        assertThat(outcome).isInstanceOf(ShortLinkResolver.Outcome.Failed::class.java)
        assertThat((outcome as ShortLinkResolver.Outcome.Failed).cause).startsWith("Network error")
    }

    @Test
    fun defaultLimitsMatchSpec() {
        // 5 hops, 5 s connect, 5 s read. Guards against accidental edits.
        val resolver = ShortLinkResolver()
        val fields = ShortLinkResolver::class.java.declaredFields
            .filter { it.type == Int::class.javaPrimitiveType }
            .associate { f -> f.isAccessible = true; f.name to f.getInt(resolver) }
        assertThat(fields).containsAtLeast("maxHops", 5, "connectTimeoutMs", 5_000, "readTimeoutMs", 5_000)
    }
}
