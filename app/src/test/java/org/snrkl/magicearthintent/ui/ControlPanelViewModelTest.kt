package org.snrkl.magicearthintent.ui

import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.snrkl.magicearthintent.ui.controlpanel.ControlPanelViewModel

/** Host owner detection: another app that Android sends a host's links to (goo.gl -> Photos). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ControlPanelViewModelTest {

    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun handler(pkg: String, label: String) = ResolveInfo().apply {
        activityInfo = ActivityInfo().apply {
            packageName = pkg
            name = "$pkg.Main"
            applicationInfo = ApplicationInfo().apply { packageName = pkg; nonLocalizedLabel = label }
        }
        nonLocalizedLabel = label
    }

    private fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)

    @Test
    fun detectsVerifiedOwnerButIgnoresBrowserAndSelf() {
        val pm = shadowOf(app.packageManager)
        pm.addResolveInfoForIntent(view("https://example.com"), handler("org.browser", "Browser"))
        pm.addResolveInfoForIntent(view("https://goo.gl/maps/x"), handler("com.google.android.apps.photos", "Photos"))
        pm.addResolveInfoForIntent(view("https://www.google.com/maps"), handler("org.browser", "Browser"))
        pm.addResolveInfoForIntent(view("https://maps.app.goo.gl/x"), handler(app.packageName, "MapIntentRouter"))

        val vm = ControlPanelViewModel(app)
        vm.refresh()
        val owners = vm.system.value.hostOwners
        assertThat(owners).containsExactly("goo.gl", "com.google.android.apps.photos" to "Photos")
    }
}
