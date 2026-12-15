# Changelog

## 0.02.03 — 2026-12-15

- Refreshed app icon: a larger pin, with the route running through its eye. The themed-icon version is redrawn so the route reads as one continuous line.

## 0.02.02 — 2026-12-15

- First public release, signed with the release key. Earlier test builds were signed differently, so uninstall them before installing this one; your settings will need to be set again.
- Smaller download: the release build is optimised.

## 0.02.01 — 2026-12-15

- Google Maps search links (for example "pizza" searched near a spot on the map) now open a Magic Earth search for the text. Previously a search link that carried a map position dropped a pin at the centre of the map. Search links always search, whatever "When a link has no coordinates" is set to.
- New app icon, including a version for Android's themed icons.

## 0.02.00 — 2026-12-15

- Network access check: GrapheneOS can switch off network access per app, which stops short links from working. Link handling now shows Network access (Allowed / Off) with an App settings button, and a short link opened while it is off says so in the Failure Alert instead of failing silently. Any short-link failure also offers App settings.
- Links Android sends to another app: Link handling now shows when another app holds a host as a verified link (Google Photos holds goo.gl), with a button to that app's link settings so you can turn its "Open supported links" off.
- Directions to an address with no coordinates (common in links copied from Google Maps on the web): a notice explains the link can't be opened directly, then Magic Earth searches for the destination. Previously this showed "This link has no coordinates".
- Google Maps' "open in app" links (maps.app.goo.gl/?link=…) are unwrapped on the device, with no network request.
- Failure Alert: long links are shortened on screen; Copy link still copies the whole link.

## 0.01.00 — 2026-12-15

First debug release.

- Opens Google Maps links in Magic Earth: full links (google.com/maps, maps.google.com and the .com.au domains) and short links (maps.app.goo.gl, goo.gl/maps).
- Share Target: "Open in Magic Earth" in the share sheet finds the Google Maps link in shared text.
- Short links are resolved by following redirects (at most 5 hops, 5 s timeouts, no cookies), including Google's consent page.
- Place links show the place; directions links open Magic Earth's directions view to the destination. Links with no coordinates show an alert, or search Magic Earth by name if you choose.
- Failure Alert shows the reason and the link, with Copy link and Open in browser.
- Control Panel: Link handling status per host, Behaviour, Link types, Test a link, About.
