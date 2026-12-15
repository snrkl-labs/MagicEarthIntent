package org.snrkl.magicearthintent.link

import android.content.ComponentName
import android.content.Context
import android.Manifest
import android.content.pm.PackageManager

/**
 * Link Family ("Link types"): a group of intent filters switched on or off together, implemented
 * as one `activity-alias` per family targeting the Link Handler.
 *
 * Enabled state lives in PackageManager component state and is read back from PackageManager, so
 * the Control Panel and the system never disagree. It is not mirrored into DataStore.
 */
enum class LinkFamily(private val aliasClassName: String, val hosts: List<String>) {
    /** "Full Google Maps links". Keep [hosts] in step with the manifest. */
    Full(
        "org.snrkl.magicearthintent.LinkFamilyFull",
        listOf("maps.google.com", "maps.google.com.au", "google.com", "www.google.com", "google.com.au", "www.google.com.au"),
    ),

    /** "Short links". Require network resolution. */
    Short("org.snrkl.magicearthintent.LinkFamilyShort", listOf("maps.app.goo.gl", "goo.gl")),
    ;

    /** A URL on [host] that this family's filters match; used to ask Android which app opens it. */
    fun sampleUrl(host: String): String = when {
        this == Short && host == "goo.gl" -> "https://goo.gl/maps/x"
        this == Short -> "https://$host/x"
        host.startsWith("maps.") -> "https://$host/"
        else -> "https://$host/maps"
    }

    fun component(context: Context): ComponentName = ComponentName(context.packageName, aliasClassName)

    /** Reads the live component state. DEFAULT means the manifest value, which is enabled. */
    fun isEnabled(context: Context): Boolean =
        when (context.packageManager.getComponentEnabledSetting(component(context))) {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
            -> false
            else -> true
        }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            component(context),
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }
}

/**
 * Whether this app may use the network. GrapheneOS implements its per-app Network toggle on the
 * INTERNET permission, so a revoked toggle reads as not granted. Short links need it.
 */
fun Context.hasNetworkPermission(): Boolean =
    checkSelfPermission(Manifest.permission.INTERNET) == PackageManager.PERMISSION_GRANTED
