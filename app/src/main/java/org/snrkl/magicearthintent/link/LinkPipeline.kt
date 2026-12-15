package org.snrkl.magicearthintent.link

import org.snrkl.magicearthintent.settings.DefaultAction
import org.snrkl.magicearthintent.settings.FallbackMode
import org.snrkl.magicearthintent.target.MapTarget

/**
 * Link Pipeline: input URL -> unwrap (consent / app-link wrappers, no network) ->
 * (Short Link Resolver if still Short) -> Maps Link Parser -> Default Action / Fallback Mode ->
 * Map Target URI, or a Failure Reason at any point.
 *
 * Shared by the Link Handler and the Link Tester so the tester shows exactly what would be sent.
 * [process] blocks on the network for short links: call it from Dispatchers.IO.
 *
 * [networkAllowed] reports whether this app may use the network (GrapheneOS lets the user switch
 * it off per app). It is checked before a Short link is resolved, so a blocked app gets the
 * "Network access is off" reason rather than an opaque network error.
 */
class LinkPipeline(
    private val target: MapTarget,
    private val resolve: (String) -> ShortLinkResolver.Outcome = ShortLinkResolver()::resolve,
    private val networkAllowed: () -> Boolean = { true },
) {
    /** Everything the pipeline learned, for the Link Tester, the Failure Alert and the Search Notice. */
    data class Outcome(
        val original: String,
        val resolved: String? = null,
        val parsed: ParsedLocation? = null,
        val intentUri: String? = null,
        val failure: FailureReason? = null,
        /**
         * Non-null when the link cannot be opened directly and [intentUri] is a name search for this
         * text instead (a Directions link whose destination has no coordinates). The Link Handler
         * shows the Search Notice before sending it.
         */
        val searchInstead: String? = null,
    ) {
        /** The resolved link, if it differs from the original. */
        val resolvedIfDifferent: String? get() = resolved?.takeIf { it != original }
    }

    fun process(input: String, defaultAction: DefaultAction, fallbackMode: FallbackMode): Outcome {
        val original = input.trim()
        val found = when {
            MapsLinkParser.isMapsLink(original) -> original
            else -> MapsLinkParser.extractFromSharedText(original)
                ?: return Outcome(original, failure = FailureReason.LinkNotRecognised)
        }
        val url = MapsLinkParser.unwrap(found)
        val resolved = if (MapsLinkParser.isShortLink(url)) {
            if (!networkAllowed()) return Outcome(original, failure = FailureReason.NetworkPermissionMissing)
            when (val r = resolve(url)) {
                is ShortLinkResolver.Outcome.Resolved -> r.url
                is ShortLinkResolver.Outcome.Failed ->
                    return Outcome(original, failure = FailureReason.ShortLinkUnresolved(r.cause))
            }
        } else {
            url
        }
        val parsed = MapsLinkParser.parse(resolved)
        return decide(Outcome(original, resolved, parsed), defaultAction, fallbackMode)
    }

    /** Fills in [Outcome.intentUri] or [Outcome.failure] from [Outcome.parsed]. Pure. */
    internal fun decide(outcome: Outcome, defaultAction: DefaultAction, fallbackMode: FallbackMode): Outcome {
        val parsed = outcome.parsed ?: return outcome.copy(failure = FailureReason.LinkNotRecognised)
        val lat = parsed.lat
        val lon = parsed.lon
        if (lat != null && lon != null) {
            val uri = when {
                parsed.kind == LinkKind.Directions -> target.directionsUri(lat, lon, parsed.label)
                defaultAction == DefaultAction.Directions -> target.directionsUri(lat, lon, parsed.label)
                else -> target.showPlaceUri(lat, lon, parsed.label)
            }
            return outcome.copy(intentUri = uri)
        }
        val text = parsed.label?.takeIf { it.isNotBlank() }
            ?: return outcome.copy(failure = FailureReason.NoCoordinates)
        // Directions to a text-only destination (an address or name): Magic Earth cannot route to
        // text, so search for it instead, after the Search Notice. Fallback Mode does not apply.
        if (parsed.kind == LinkKind.Directions) {
            return outcome.copy(intentUri = target.nameSearchUri(text), searchInstead = text)
        }
        // A Google Maps search link is explicitly a search: always a Name Search.
        if (parsed.searchLink) return outcome.copy(intentUri = target.nameSearchUri(text))
        // Other Name Only links: Fallback Mode.
        return when (fallbackMode) {
            FallbackMode.Alert -> outcome.copy(failure = FailureReason.NoCoordinates)
            FallbackMode.NameSearch -> outcome.copy(intentUri = target.nameSearchUri(text))
        }
    }
}
