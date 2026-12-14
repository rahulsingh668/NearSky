# NearSky for Android TV / Google TV

Developed by **Rahul Singh** · Current version: **1.6.1**

**[Step-by-step how-to guide](docs/HOW_TO.md)** — build from source, install on a TV, configure location and radius, enable the screensaver, customize liveries and troubleshoot.

A native Android screensaver showing up to three nearby airborne aircraft with complete display information in three large cards across the full width of a horizontal TV. Defaults to **Ghaziabad (28.6692, 77.4538), within 50 km**. Android 8.0 or newer. No account, GPS permission, API key, backend or subscription required for the current personal-use data sources.

Each card shows a detailed SVG aircraft illustration with enlarged airline lettering on the aircraft and a smaller, plain sans-serif airline name below the image. **91 airlines have bundled illustrations: 24 existing schemes and 67 new review drafts**, including the approved IndiGo design, Air India, SpiceJet, Akasa Air, Air India Express, the major international carriers listed in the [livery catalogue](docs/LIVERIES.md), and UPS/FedEx cargo carriers. Other operator codes keep a labeled concept design. These are representative airline illustrations on a shared airliner silhouette, not exact fleet/type drawings or a guarantee of the paint currently on the reported aircraft. English wordmarks and simplified tail motifs are approximations, not official brand master assets.

Cards also show callsign, aircraft model, origin/destination airport codes with city names, registration, distance, altitude (with climbing/descending), ground speed and heading. Each card says **where to look** (compass direction and angle above the horizon, for example *LOOK NE · 28° UP*) and **when it passes closest** (for example *3.2 km, closest · N in 2 min*, or *Moving away*). Distances move smoothly between the 15-second position updates. Emergency squawks (7700, 7600, 7500) get a red badge and outline; A380s, 747s, Belugas, helicopters and military aircraft get a small badge. Optional reference photos matched to the aircraft hex identifier replace the SVG when available. With fewer than three aircraft in range, remaining slots show an empty state.

## Screenshots

Version 1.5 adds the real-airline code inventory and 67 illustration drafts. Card names retain the smaller, plain sans-serif style. **[Browse the code list](docs/AIRLINES.md)**, **[open the offline searchable gallery](docs/AIRLINES.html)** or **[see the artwork catalogue](docs/LIVERIES.md)** or **[browse the TV screenshots](docs/SCREENSHOTS.md)** for settings, city presets, sample mode, photos and setup. Earlier settings captures remain from version 1.3.1.

![Live NearSky app with settings gear, blinking LIVE indicator, routes and flight details](docs/screenshots/complete-flights-live.png)

| Main menu | Location and radius |
| --- | --- |
| ![NearSky main menu](docs/screenshots/main-menu.png) | ![Editable location coordinates and search radius](docs/screenshots/location-settings.png) |

| City presets | Photo preference |
| --- | --- |
| ![City preset selector](docs/screenshots/city-presets.png) | ![SVG or reference-photo preference](docs/screenshots/photo-preference.png) |

Live routes are provider reference data and may be outdated. The gallery labels sample mode separately and includes photo credits where applicable.

## Install

Download `NearSky-vX.Y.Z-debug.apk` from the repository's **Releases** page (published automatically when a `v*` tag is pushed), or download the APK artifact from the latest **Build and test** run under **Actions**. It is a debug-signed, sideloadable build. It is not a Play Store release. Install it using a TV file-transfer application or ADB. On the TV, authorize installation from the file-transfer application if prompted.

With Android Platform Tools on your computer, enable Developer Options and the TV's ADB / wireless debugging option. Follow the TV's pairing instructions if it uses wireless pairing:

```sh
adb pair TV_IP:PAIRING_PORT
adb connect TV_IP:DEBUGGING_PORT
adb devices
adb install -r NearSky-v1.6.1-debug.apk
adb shell am start -n com.nearsky.tv/.MainActivity
```

Older TVs may use `adb connect TV_IP:5555` without `adb pair`. Use the address/ports shown by your TV; pairing and debugging ports may differ. These commands assume one connected Android device; otherwise add `-s YOUR_TV_SERIAL` after `adb`.

## Configure and preview

1. Open **NearSky** from the TV's apps list.
2. Set your location, either way:
   - **Set up from your phone** (easiest): scan the QR code with a phone on the same Wi-Fi, tap your home on the map, set the radius and press **Save to TV**. The TV serves this page itself on your home network for up to 15 minutes, under a random address shown only in the QR code, and stops when you close the window.
   - **Location & radius**: **Search for a city** (Open-Meteo place search), choose a preset, or type a display name and coordinates. Your home's map-pin coordinates are more accurate than a city centre.
3. Leave the radius at 50 km or change it between 1 and 200 km. Save.
4. Select **Full-screen preview**. Use the bottom-left settings gear and press **OK** to reopen the panel. Back and Menu also open it.
5. **Display options** sets units (feet/km/h/km, metric, imperial or aviation) and night dimming from 10 PM to 6 AM (on by default).
6. **Try sample flights** demonstrates the three-card layout. A prominent DEMO label remains visible. Sample mode only applies to the app preview; the actual screensaver always uses live positions.

The remote's directional pad and OK navigate settings. Menu opens the settings panel. Custom SVG liveries are the default. Turn on **Prefer photos instead of custom SVG liveries** only if you want reference photos. Version 1.1 starts with SVG mode on upgrade as well; the saved location and radius remain unchanged. The setup menu opens as a centered overlay. Full-screen preview and the screensaver use the entire landscape display without that menu.

## Select as the idle screensaver

Select **Set as screensaver**, then choose **NearSky · Nearby aircraft** in your TV's Screen saver / Ambient Mode settings and set the start delay. Some Google TV devices hide third-party screensaver selection. On these devices, the following shell settings may work; availability is controlled by the TV manufacturer and OS.

First record your current values so you can restore them:

```sh
adb shell settings get secure screensaver_components
adb shell settings get secure screensaver_default_component
adb shell settings get secure screensaver_enabled
adb shell settings get secure screensaver_activate_on_sleep
```

Then select NearSky:

```sh
adb shell settings put secure screensaver_components com.nearsky.tv/.FlightDreamService
adb shell settings put secure screensaver_default_component com.nearsky.tv/.FlightDreamService
adb shell settings put secure screensaver_enabled 1
adb shell settings put secure screensaver_activate_on_sleep 1
```

To restore the previous screensaver, repeat the `put` commands with the values you recorded. If a previous value was `null`, use `adb shell settings delete secure THE_SETTING_NAME` for that setting. The app itself does not change these system settings. Power / energy-saving settings may turn the TV off before the screensaver starts; set the TV's idle screensaver delay earlier than its power-off delay. Also turn off Developer Options → Stay awake if enabled. A fullscreen app preview stays awake intentionally; return to the launcher to test automatic idle activation.

For an immediate screensaver test on OS versions that offer it:

```sh
adb shell cmd dreams help
adb shell cmd dreams start-dreaming
adb shell cmd dreams stop-dreaming
```

If those shell commands are unavailable or return `Must be root`, use **Start now** / **Preview** in the TV's screensaver settings instead; root access is not needed to use the app. A normal remote key exits the screensaver. Reboots or manufacturer updates can reset third-party screensaver selection.

## Data behavior and privacy

- Default location is a Ghaziabad city-center approximation; edit it for your actual viewing position.
- Distance is horizontal great-circle distance to the aircraft's reported position, not slant distance or a prediction of its current position.
- Between refreshes, each aircraft is projected forward along its reported track at its ground speed for at most 30 seconds, so distance and direction move smoothly. Closest pass assumes a straight track; turns, holds and approaches change it. *Where to look* assumes you are near sea level and ignores terrain and buildings.
- The whole layout orbits slowly by about 22 pixels every 20 minutes to reduce burn-in on panels that retain static images.
- Positions refresh 15 seconds after the previous request finishes. Network timeouts and failed requests can extend that interval. The feed is not guaranteed to be instantaneous.
- Grounded aircraft, invalid coordinates, duplicate identifiers and positions older than 60 seconds are excluded. Cached positions continue aging during an outage and disappear when too old. The app shows delayed / empty states instead of inserting sample flights.
- Aircraft reference photos and metadata load separately and are kept in a bounded memory cache. Photos are not requested while SVG mode is selected; aircraft metadata still supports model and operator lookup. They are never bundled into the APK. Image source URLs appear in **Sources & photo credits**.
- Location settings stay in private app preferences, excluded from Android backups. Coordinates are sent over HTTPS to adsb.fi for the nearby-aircraft query. Aircraft hex identifiers, flight callsigns and operator codes are sent to adsbdb; image requests go to Airport-data.com. Those services also receive your IP address. Place searches send the typed name to Open-Meteo. The phone-setup page runs only while its window is open (at most 15 minutes) and accepts changes only under its random address; the phone's browser loads the map from unpkg.com and OpenStreetMap. No analytics, GPS collection or background polling when the display stops.
- Route lookups use the exact reported callsign, including provider-returned ICAO/IATA aliases. Airport IATA codes are preferred, with ICAO codes as fallback; city names fall back to airport names. Missing coverage or lookup failures show Route unavailable. Routes are provider reference data, not verified real-time departure/arrival information, and may differ during diversions or callsign reuse. Results stay in a bounded memory cache for 30 minutes; unavailable results retry after 5 minutes while visible. Sample mode does not query routes for its fictional flights.
- Flights may lack callsigns, aircraft information or photos. No inferred origin/destination or airline is invented. Times follow the TV's configured clock and timezone.
- Dark colors and slight horizontal drift suit an ambient display; brightness and panel protection remain controlled by the TV. Not for aviation navigation.

## Build from source

Open this folder in Android Studio or use JDK 17 and an Android SDK with Platform 35 and Build Tools 36.0.0. Set `ANDROID_HOME` to the SDK path or create a private `local.properties` containing `sdk.dir=/your/android/sdk`.

```sh
./gradlew testDebugUnitTest assembleDebug lintDebug assembleDebugAndroidTest
```

`testDebugUnitTest` runs the JVM unit tests in `app/src/test` (geometry, units, parsing, selection, settings, place search and the phone-setup server) without a device. GitHub Actions runs the same command on every push and uploads the APKs. To make CI-built APKs upgrade an existing install in place, add your debug keystore as a repository secret named `NEARSKY_DEBUG_KEYSTORE_BASE64` (`base64 -w0 ~/.android/debug.keystore`); otherwise uninstall the old build first, which clears saved settings.

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. The Gradle wrapper uses Gradle 8.11.1 and Android Gradle Plugin 8.9.1. This app uses native Android APIs and Java, with the bundled Apache-licensed AndroidSVG 1.4 library for SVG parsing and vector rendering. See `THIRD_PARTY.md`.

Run the dependency-free instrumentation checks on a connected emulator or TV:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.nearsky.tv.test/com.nearsky.tv.SmokeInstrumentation
```

See `VALIDATION.md` for the checks actually performed and their limitations.

## Airline SVG liveries

The original approved-style batch covers **24 airlines**: IndiGo, Air India, SpiceJet, Akasa Air, Air India Express, British Airways, Lufthansa, Etihad, Qatar Airways, Singapore Airlines, Turkish Airlines, Emirates, Korean Air, UPS, FedEx Express, Air France, ANA, Japan Airlines, Saudia, Thai Airways, SriLankan Airlines, Oman Air, flydubai and Gulf Air.

- Airline colours, larger English lettering and simplified tail motifs follow representative standard schemes. Air India Express tail artwork varies; fleets may have transitional, leased or special paint. There is no per-registration livery matching.
- The approved IndiGo paths are preserved. Other English lettering is outlined using open-source Liberation fonts, with serif or sans-serif styling and selected italic/mixed-colour lettering. These are redrawn approximations; official wordmark master files and Arabic lettering are not supplied.
- `app/src/main/assets/liveries/CODE.svg` contains each editable 1200 × 440 transparent aircraft illustration. `wordmarks/CODE.svg` contains the corresponding brand outline reference. The live card heading uses a simple 38px sans-serif font (at the 1920 × 1080 design scale). Outlines keep typography consistent across TVs without downloading fonts.
- `livery-catalogue.json` records airline identifiers, colours, references and limitations. [LIVERIES.md](docs/LIVERIES.md) lists the catalogue and regeneration instructions.
- Unknown codes retain a deterministic original concept illustration and the explicit CONCEPT LIVERY label. Registrations such as `N123AB` and `VT-ANB` are not interpreted as airline codes.
- Airline names for the 91 bundled carriers are available offline; exact-code adsbdb lookups extend metadata for other carriers. An aircraft's registered owner is never substituted for an airline name.
- The full `NearSky-SVG-liveries.zip` export includes all 17,576 AAA–ZZZ identifiers. The 91 bundled illustrations (including 67 drafts) override the generator; all other entries are concept artwork. This is code coverage, not a claim that all entries are real airlines or verified paint schemes.

Rebuild the bundled catalogue with Python 3 and JDK 17:

```sh
python3 tools/generate-liveries.py
```

Regenerate the full identifier pack:

```sh
./tools/export-liveries.sh /absolute/path/NearSky-SVG-liveries.zip
```

## Sources

- Live positions: [adsb.fi](https://adsb.fi), [open data API and personal/non-commercial use terms](https://github.com/adsbfi/opendata). Requests stay well below one per second. Review provider terms before distribution or commercial use.
- Routes, airline names, aircraft metadata and photo lookup: [adsbdb](https://www.adsbdb.com/), [API source and documentation](https://github.com/mrjackwills/adsbdb).
- Aircraft reference photographs: [Airport-data.com](https://www.airport-data.com/), copyright their respective photographers. Images remain remotely hosted; credits and individual image URLs are available in the app.
- Place search: [Open-Meteo geocoding API](https://open-meteo.com/en/docs/geocoding-api), based on GeoNames data (CC BY 4.0).
- Phone setup map: [Leaflet](https://leafletjs.com/) and [OpenStreetMap](https://www.openstreetmap.org/copyright) tiles, loaded by the phone's browser. QR codes: [Nayuki QR Code generator](https://www.nayuki.io/page/qr-code-generator-library) (MIT), bundled source.
- Screensaver platform: Android [DreamService](https://developer.android.com/reference/android/service/dreams/DreamService).
- Aircraft illustrations: 24 existing representative schemes, 67 airline-colour review drafts and original concept fallbacks. Airline names and marks remain the property of their owners; no airline endorsement is implied.

NearSky has been installed and opened on your TCL TV. Manufacturer-specific screensaver selection and idle behavior still need to be checked there.

Airline-name provenance and public brand spellings are recorded in `app/src/main/assets/airline-names-provenance.json`. Airline names are resolved by operator code, never by substituting the registered aircraft owner's name. Cached names share the app's backup exclusions.

## Version 1.5.1 controls and status

The bottom-left gear is a focusable settings button in both the app preview and the actual screensaver. In full-screen preview, press remote OK to open settings; Back and Menu also reopen the panel. In the screensaver, OK on the gear opens the app settings panel, including when the app already has an existing preview activity. Back exits the interactive screensaver.

A small red dot blinks beside **LIVE** while the feed is fresh. It is absent in connecting, delayed and demo states. The distance disclaimer has been removed; the footer credit reads **Developed by Rahul Singh Copyright 2026.**

## Version 1.5.2 — quieter controls and route labels

The bottom-left settings gear is smaller and muted, with no filled tile and a faint focus ring. Its 48 dp input target remains remote- and touch-accessible. The footer uses **Developed by Rahul Singh © 2026.**

Aircraft-card labels show the **airline company country / Domestic or International** instead of an operator/livery-type label. Company country comes from exact ICAO airline metadata, with source-linked offline seeds for all 91 bundled airlines. It is not derived from the aircraft registration or the TV location. A route is domestic when both endpoint airports have the same valid country ISO code, and international when those country codes differ. Missing route/country data shows **Route unknown**; missing company data shows **Country unknown**. Reference routes may be outdated.

## Version 1.5.3 — hide incomplete live flights

Live cards now require an identified airline and company country, a callsign, aircraft model/type and registration, finite altitude/speed/heading, and a callsign-matched route with both airport codes/city names and valid countries for Domestic/International classification. Unknown or unavailable fields are not filled with guesses.

Filtering happens before the three-card limit: the next-nearest complete flight fills each slot. Pending metadata is resolved in the background; cached complete flights can remain visible while nearer candidates are checked. If fewer than three complete flights are available, remaining slots say that details are being checked or no more complete flights are available. Incomplete flights are never used as filler. Sample mode remains clearly labeled and retains its illustrative sample positions and explicit route-unavailable explanation.

Enrichment scans allow at most six pending candidates before using cache-only checks for farther aircraft. Route requests stay deduplicated with bounded caches and negative caching. Feed freshness, location and radius rules remain in force.

## Version 1.6.0 — where to look, smoother motion and easier setup

- **Where to look and closest pass.** Each card shows the compass direction and elevation angle, and the time and distance of the closest straight-line pass (or *Moving away*). The closest-pass metric replaces the separate heading metric; heading moves into the ground-speed label.
- **Smooth motion.** Distances, directions and angles are projected between position updates (capped at 30 seconds).
- **Badges.** Emergency squawks get a red badge and outline; notable aircraft get an amber badge. Climbing and descending show beside altitude.
- **Easier location setup.** Search for a city by name, choose from more presets, or set the location from a phone by scanning a QR code.
- **Display options.** Units (default unchanged) and night dimming from 10 PM to 6 AM.
- **Display robustness.** Flight selection and lookups no longer run inside drawing; the screen redraws from a snapshot. Accessibility descriptions update only when flights change or every 30 seconds. Corrupt saved settings fall back to defaults instead of stopping the screensaver. A slow whole-layout orbit reduces burn-in.
- **Maintenance.** Java sources are formatted, user-facing text lives in `strings.xml`, JVM unit tests cover the core logic, and GitHub Actions builds, lints and tests every push and publishes tagged releases.

## Version 1.6.1 — version in the footer

The bottom-right corner shows the running version and build commit, for example `v1.6.1 · 3f2a9c1` (`local` for builds made outside GitHub Actions).

### Testing new builds on the TV

Every successful push to `main` or `improvements-1.6` replaces the **tv-latest** pre-release on the Releases page. To install it on the TV (needs only `curl` and `adb` on your computer):

```sh
curl -fsSL https://raw.githubusercontent.com/rahulsingh668/NearSky/improvements-1.6/tools/update-tv.sh | bash
```

The TV address defaults to `192.168.1.8:5555`; pass another as an argument (`… | bash -s 192.168.1.20:5555`) or set `NEARSKY_TV`. If the new build's signing key differs from the installed app's, the script removes the old app first, which clears its settings. The footer's commit shows which build is running.
