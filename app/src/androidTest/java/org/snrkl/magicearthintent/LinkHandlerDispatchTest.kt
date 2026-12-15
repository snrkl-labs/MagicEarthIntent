package org.snrkl.magicearthintent

import android.app.Instrumentation
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.net.Uri
import android.os.SystemClock
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.snrkl.magicearthintent.link.LinkFamily

/**
 * Dispatch on the AVD: a real implicit VIEW intent reaches the Link Handler through the Link
 * Family alias, and the intent it sends to Magic Earth is captured (not delivered) by an
 * ActivityMonitor. Magic Earth is not installed on the AVD; the not-installed path is real.
 */
@RunWith(AndroidJUnit4::class)
class LinkHandlerDispatchTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val pkg = context.packageName

    private val captured = mutableListOf<Intent>()
    private val monitor = object : Instrumentation.ActivityMonitor() {
        override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
            if (intent.data?.scheme != "magicearth") return null
            synchronized(captured) { captured += Intent(intent) }
            return Instrumentation.ActivityResult(0, null) // block: Magic Earth is not on the AVD
        }
    }

    private fun shell(command: String): String =
        instrumentation.uiAutomation.executeShellCommand(command).use { fd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().readText()
        }

    @Before
    fun setUp() {
        // Stand-in for the user approving the hosts under Open by default.
        shell("pm set-app-links-user-selection --user cur --package $pkg true all")
        LinkFamily.entries.forEach { it.setEnabled(context, true) }
    }

    @After
    fun tearDown() {
        instrumentation.removeMonitor(monitor)
        LinkFamily.entries.forEach { it.setEnabled(context, true) }
    }

    private fun view(url: String) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun awaitCapture(timeoutMs: Long = 5_000): Intent {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            synchronized(captured) { captured.firstOrNull()?.let { return it } }
            SystemClock.sleep(50)
        }
        error("no intent to Magic Earth was sent")
    }

    @Test
    fun approvedHostsReadBackAsSelected() {
        val state = context.getSystemService(DomainVerificationManager::class.java)
            .getDomainVerificationUserState(pkg)!!
        assertThat(state.hostToStateMap["maps.google.com"]).isEqualTo(DomainVerificationUserState.DOMAIN_STATE_SELECTED)
        assertThat(state.hostToStateMap["maps.app.goo.gl"]).isEqualTo(DomainVerificationUserState.DOMAIN_STATE_SELECTED)
        assertThat(state.hostToStateMap.keys).containsAtLeastElementsIn(LinkFamily.Full.hosts + LinkFamily.Short.hosts)
    }

    @Test
    fun implicitViewResolvesToFullAlias() {
        val resolved = context.packageManager.queryIntentActivities(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/@-33.85,151.21,15z")).addCategory(Intent.CATEGORY_BROWSABLE),
            PackageManager.ResolveInfoFlags.of(0),
        ).map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) }
        assertThat(resolved).contains(LinkFamily.Full.component(context))
    }

    @Test
    fun placeLinkSendsPinnedShowOnMapIntent() {
        instrumentation.addMonitor(monitor)
        view("https://www.google.com/maps/place/Sydney+Opera+House/@-33.858,151.214,17z/data=!3m1!4b1!4m6!3m5!1s0x0:0x0!8m2!3d-33.8568!4d151.2153")
        val sent = awaitCapture()
        assertThat(sent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(sent.`package`).isEqualTo("com.generalmagic.magicearth")
        assertThat(sent.dataString).isEqualTo("magicearth://?show_on_map&lat=-33.8568&lon=151.2153&name=Sydney%20Opera%20House")
    }

    @Test
    fun directionsLinkSendsGetDirections() {
        instrumentation.addMonitor(monitor)
        view("https://www.google.com/maps/dir/?api=1&destination=-33.8568,151.2153")
        val sent = awaitCapture()
        assertThat(sent.`package`).isEqualTo("com.generalmagic.magicearth")
        assertThat(sent.dataString).isEqualTo("magicearth://?get_directions&lat=-33.8568&lon=151.2153")
    }

    @Test
    fun shareTargetExtractsUrlFromText() {
        instrumentation.addMonitor(monitor)
        context.startActivity(
            Intent(Intent.ACTION_SEND)
                .setComponent(ComponentName(pkg, "$pkg.ShareTarget"))
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "Sydney Opera House\nhttps://maps.google.com/?q=-33.8568,151.2153")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        val sent = awaitCapture()
        assertThat(sent.dataString).isEqualTo("magicearth://?show_on_map&lat=-33.8568&lon=151.2153")
    }

    @Test
    fun nameOnlyLinkShowsFailureAlertByDefault() {
        view("https://maps.google.com/?q=Sydney+Opera+House")
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("This link has no coordinates.")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Couldn't open in Magic Earth").assertExists()
        compose.onNodeWithText("https://maps.google.com/?q=Sydney+Opera+House").assertExists()
        compose.onNodeWithText("Close").performClick()
    }

    @Test
    fun magicEarthAbsentShowsNotInstalled() {
        // No monitor: the real startActivity fails because Magic Earth is not on the AVD.
        view("https://maps.google.com/?q=-33.8568,151.2153")
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("Magic Earth isn't installed in this profile.")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Copy link").assertExists()
        compose.onNodeWithText("Close").performClick()
    }

    @Test
    fun disablingFullFamilyStopsResolution() {
        LinkFamily.Full.setEnabled(context, false)
        assertThat(LinkFamily.Full.isEnabled(context)).isFalse()
        val resolved = context.packageManager.queryIntentActivities(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=1,2")).addCategory(Intent.CATEGORY_BROWSABLE),
            PackageManager.ResolveInfoFlags.of(0),
        ).map { it.activityInfo.packageName }
        assertThat(resolved).doesNotContain(pkg)
        // Short family is unaffected.
        val short = context.packageManager.queryIntentActivities(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.app.goo.gl/abc")).addCategory(Intent.CATEGORY_BROWSABLE),
            PackageManager.ResolveInfoFlags.of(0),
        ).map { it.activityInfo.packageName }
        assertThat(short).contains(pkg)
    }

    @Test
    fun textOnlyDirectionsShowSearchNoticeThenSearch() {
        // Real reported link: Google Maps web "open in app" wrapper; unwrapped locally, no network.
        instrumentation.addMonitor(monitor)
        view("https://maps.app.goo.gl/?utm_campaign=ml-adir&pcampaignid=ml-adir&apn=com.google.android.apps.maps&amv=965100030&link=https%3A%2F%2Fwww.google.com%2Fmaps%2Fdir%2F%2FRosa%2BItalian%2C%2B13%252F7-13%2BBeach%2BRd%2C%2BCoolum%2BBeach%2BQLD%2B4573%2F%40-26.5304445%2C153.0914069%2C16z%2Fdata%3D!4m5!4m4!1m0!1m2!1m1!1s0x6b9371ef4cb7a6cf%3A0x134345fe50ecf7a6%3Fentry%3Dmfs%26utm_campaign%3Dml-adir%26coh%3D230964%26g_ep%3DEg1tbF8yMDI2MTIwOF8wIJvbDyoASAJQAQ%253D%253D&afl=https%3A%2F%2Fwww.google.com%2Fmaps%2Fdir%2F%2FRosa%2BItalian%2C%2B13%252F7-13%2BBeach%2BRd%2C%2BCoolum%2BBeach%2BQLD%2B4573%2F%40-26.5304445%2C153.0914069%2C16z%2Fdata%3D!4m5!4m4!1m0!1m2!1m1!1s0x6b9371ef4cb7a6cf%3A0x134345fe50ecf7a6%3Fentry%3Dmfs%26utm_campaign%3Dml-adir%26coh%3D230964%26g_ep%3DEg1tbF8yMDI2MTIwOF8wIJvbDyoASAJQAQ%253D%253D&isi=585027354&ibi=com.google.Maps&ius=comgooglemapsurl&pt=9008&mt=8&ct=ml-adir&ifl=https%3A%2F%2Fapps.apple.com%2Fapp%2Fid585027354%3Fct%3Dml-adir%26pt%3D9008%26mt%3D8%26ppid%3Da2beb448-b2c7-4ed7-ae8b-78fdcf9f33a8&efr=1")
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("Can't open this link directly")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Rosa Italian, 13/7-13 Beach Rd, Coolum Beach QLD 4573").assertExists()
        synchronized(captured) { assertThat(captured).isEmpty() } // nothing sent before the user agrees
        compose.onNodeWithText("Search in Magic Earth").performClick()
        val sent = awaitCapture()
        assertThat(sent.`package`).isEqualTo("com.generalmagic.magicearth")
        assertThat(sent.dataString)
            .isEqualTo("magicearth://?q=Rosa%20Italian%2C%2013%2F7-13%20Beach%20Rd%2C%20Coolum%20Beach%20QLD%204573")
    }
}
