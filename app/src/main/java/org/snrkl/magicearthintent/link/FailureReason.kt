package org.snrkl.magicearthintent.link

/** Failure Reason: why the Failure Alert is shown. */
sealed interface FailureReason {
    /** The link had no coordinates (Name Only with Fallback Mode = Show an alert, or no usable text). */
    data object NoCoordinates : FailureReason

    /** The short link could not be resolved. [cause] is a short human-readable reason. */
    data class ShortLinkUnresolved(val cause: String) : FailureReason

    /**
     * A Short link needs resolving but this app's network access is off (GrapheneOS Network
     * permission, i.e. INTERNET). Display: "Network access is off".
     */
    data object NetworkPermissionMissing : FailureReason

    /** Magic Earth is not installed in this profile. */
    data object MagicEarthNotInstalled : FailureReason

    /** The link is not a Google Maps link this app understands. */
    data object LinkNotRecognised : FailureReason
}
