# <img src="screenshots/app-icon.png" height="56" alt=""> MapIntentRouter

Opens Google Maps links in [Magic Earth](https://www.magicearth.com/).

Tap a Google Maps link in a message, an email or a web page, and the place, route or search opens in Magic Earth instead of a browser tab. Built for Android without Google apps, such as GrapheneOS profiles without Google Play services, where those links otherwise go nowhere useful.

[<img src=".github/badge_obtainium.png" height="56" alt="Get it on Obtainium">](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22org.snrkl.magicearthintent%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fsnrkl-labs%2FMagicEarthIntent%22%2C%22author%22%3A%22snrkl-labs%22%2C%22name%22%3A%22MapIntentRouter%22%7D)

## What it does

- **Places** open as a pin on the map, ready to route to. Or set it to start directions straight away.
- **Directions links** open as a route in Magic Earth, ready to start.
- **Searches** open as a Magic Earth search for the same text.
- **Short links** (`maps.app.goo.gl`, `goo.gl/maps`) are followed to see where they point, then opened the same way.
- **Shared text** works too: share a message or note containing a Maps link to **Open in Magic Earth**.
- **Links with only an address** and no coordinates, which is common in directions copied from Google Maps on the web, show a short notice and then search Magic Earth for the address.
- **When a link can't be opened**, an alert says why, with Copy link and Open in browser.

There is no main screen to use day to day. The app only appears when you open a link. Opening it from the launcher shows the settings and a link tester.

<img src="screenshots/link-handling.png" width="220" alt="Link handling: Magic Earth installed, network access allowed, every Google Maps host allowed"> <img src="screenshots/behaviour.png" width="220" alt="Behaviour settings and link types"> <img src="screenshots/link-tester.png" width="220" alt="Link tester showing a parsed place link and the Magic Earth intent">

<img src="screenshots/search-notice.png" width="220" alt="Notice before searching for a directions destination that has no coordinates"> <img src="screenshots/failure-alert.png" width="220" alt="Alert for a link with no coordinates, with Copy link and Open in browser">

Screenshots are from an emulator.

## Install

Requires Android 12 or later and Magic Earth.

### With Obtainium (recommended: gets updates)

1. Install [Obtainium](https://github.com/ImranR98/Obtainium).
2. Tap the **Get it on Obtainium** badge above on your phone. Or, in Obtainium, tap **Add app** and paste `https://github.com/snrkl-labs/MagicEarthIntent`.
3. Install. Obtainium offers each new release as it is published.

### By hand

Download `MagicEarthIntent-vX.YY.ZZ.apk` from the [latest release](https://github.com/snrkl-labs/MagicEarthIntent/releases/latest) and open it. Updates won't arrive by themselves.

## Setup (once in each profile)

Android only sends Google Maps links to an app after you allow it. On GrapheneOS, every user profile has its own apps and settings, so do this in each profile you use:

1. Open **MapIntentRouter** and tap **Open by default settings**.
2. Turn on **Open supported links** and tick every link listed.
3. Back in MapIntentRouter, **Link handling** should show each host as **Allowed**.

Things that can get in the way, all shown under Link handling:

- **Network access.** Short links need the network to find where they point. GrapheneOS lets you turn network access off per app; if it is off, the app says so and links to its settings. Full links never use the network.
- **Another app owns a link.** An app can claim a website as its own, and Android then sends that site's links to it whatever you allow here. Google Photos does this with `goo.gl`. Link handling shows **Opened by Photos** with a button to that app's link settings, where you can switch its "Open supported links" off.
- **Magic Earth not installed** in this profile.

Sharing a link to **Open in Magic Earth** works without any of this setup.

## Privacy

The only network request the app makes is following a short link to Google's redirect server, to find where it points. No cookies are sent or kept. Nothing else leaves the phone: no analytics, no telemetry, no accounts. The only permission is network access.

## Supported links

| Link | Example |
|---|---|
| Full links | `google.com/maps/…`, `www.google.com/maps/…`, `maps.google.com/…` and the `.com.au` versions |
| Short links | `maps.app.goo.gl/…`, `goo.gl/maps/…` |
| Shared text | any text containing one of the above |

Inside those, it understands places (`/maps/place/…`), pins, coordinates (`q=`, `ll=`, `@lat,lon`), searches (`/maps/search/…`), directions (`/maps/dir/…`, `api=1&destination=…`, `daddr=`), and the "open in app" links Google Maps on the web shares. Each link type can be switched off in the app.

## How it hands over to Magic Earth

Every link becomes one of these, sent only to Magic Earth (package `com.generalmagic.magicearth`):

| Case | URI |
|---|---|
| Place | `magicearth://?show_on_map&lat=<lat>&lon=<lon>[&name=<label>]` |
| Directions | `magicearth://?get_directions&lat=<lat>&lon=<lon>` |
| Search | `magicearth://?q=<text>` |

These come from Magic Earth's developer documentation and were checked against the current Magic Earth app.

## Verifying a download

Every release is signed with the same key. Its certificate SHA-256 is printed in each release's notes and is:

```
18:62:78:2A:FE:F9:48:C8:C0:63:D8:05:83:91:D1:92:2F:6C:5C:FF:E5:6A:F2:18:3D:BD:84:6A:85:B1:A9:A7
```

Android refuses an update signed by any other key, so once the app is installed, a substituted APK can't replace it. To check a download before installing it, compare that fingerprint against `apksigner verify --print-certs <apk>`, or use [AppVerifier](https://github.com/soupslurpr/AppVerifier).

## Building

Requires JDK 17 and an Android SDK with platform 34. `local.properties` must point at the SDK (`sdk.dir=...`).

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # minified, unsigned
./gradlew testDebugUnitTest    # parser, short link resolver and UI tests
./gradlew lintDebug
```

A build of your own is signed with your own key, so it can't update a published build: remove one before installing the other.

The test suite covers the link parser (a corpus of real link shapes), the short link resolver (against a local mock server), the decision logic and the screens. What a build can't verify is Magic Earth itself acting on the hand-over, which was checked by hand on a phone.

## Licence

GNU General Public License v3.0 only (GPL-3.0-only). See [LICENSE](LICENSE).

The icon sources (Affinity Designer file and master SVG) are in `assets/icons/`, under the same licence.

The Obtainium badge is from the [Obtainium](https://github.com/ImranR98/Obtainium) project, hosted here as its documentation asks.

MapIntentRouter is an independent project, not affiliated with or endorsed by Magic Lane (the company behind Magic Earth) or Google. Magic Earth is a trademark of Magic Lane. Google Maps is a trademark of Google LLC.
