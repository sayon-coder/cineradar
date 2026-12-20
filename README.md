# CineRadar

CineRadar is a native Android Bollywood release tracker for India. Release dates, countdowns and posters work without an API key. The optional **Where to Watch** feature uses a personal Watchmode API key to check streaming availability in India.

## Data sources

- **Bollywood Hungama – Release Dates RSS:** the dedicated release-date feed. CineRadar shows a date only when this feed contains an explicit full date.
- **The Cine Buzz – OTT and Web Series RSS:** announcement discovery and OTT notifications. These feeds are not treated as proof that a title is currently streamable.
- **Watchmode (optional):** current streaming, rental, purchase and free-platform listings for India, when the user's plan allows India-region access.
- **JustWatch India:** an external search link shown as a fallback. It does not require a Watchmode key.

Publisher feeds can change, be delayed, or become unavailable. A news publication date is never substituted for a theatrical release date.

## Features

- Fixed 4×2 Android home-screen widget rendered as a single cinematic image, with rounded corners, poster artwork, custom countdown typography and a TalkBack description.
- Compose dashboard with the nearest-release hero and a sorted upcoming-release list.
- Shared local poster cache for the next eight dated releases: the linked article's og:image is tried first, followed by a title-matched Wikipedia page image. Missing images are retried after three days; the gradient design remains the fallback.
- **Where to Watch** platform chips on the nearest release, compact platform labels in the upcoming list, and a platform badge on the widget when a listing is available.
- Tappable provider links and a JustWatch India search link for each release.
- Optional Watchmode setup card. The user's API key is stored only in the app's private local preferences; it is not included in the repository or sent to CineRadar's own servers.
- Watchmode successful results are cached for three days. Failed key, region, quota or network checks are cached for one hour, and the availability worker stops after the first such error to avoid repeatedly consuming credits.
- Local calendar-day countdowns and a separate local-midnight widget refresh.
- Daily background RSS polling around 08:00 local time, plus an initial sync on first launch.
- New release-listing and release-date-change notifications, plus OTT announcement notifications.
- Bebas Neue display font bundled under the SIL Open Font License; the licence is included in app assets.

Android WorkManager is battery-aware and may defer scheduled work. Android force-stop behavior can also pause background work until the app is opened again.

## Enable Where to Watch

1. Create a free personal API key at [Watchmode](https://api.watchmode.com/requestApiKey/).
2. Open CineRadar and scroll to **WHERE TO WATCH SETUP**.
3. Paste the key and tap **SAVE AND CHECK**.
4. The status below the button reports the result after the next release sync and availability check.

Watchmode's search and title-sources requests each use API credits. CineRadar checks at most the next eight dated releases and caches successful results for three days. **India-region access depends on the Watchmode plan**; a free key does not guarantee that India is enabled. If Watchmode rejects the key or India region, CineRadar still works as a release tracker and the JustWatch India link remains available.

A theatrical-only upcoming title may correctly show **“No streaming platform listed in India yet.”** Platforms appear only when Watchmode has a current India listing; CineRadar does not guess future streaming deals.

## Build

1. Open the repository in Android Studio.
2. Sync Gradle and run the app configuration.
3. Grant notification permission.
4. Add the CineRadar widget from the Android widget picker.

No `local.properties` secret is required. A Watchmode key is entered by the user on the device and is never committed to this repository.

## Automatic app updates

Automatic updating is now included in the CineRadar app source and is enabled by the updater-enabled build produced by this repository's GitHub Actions workflow.

### One-time setup

1. Wait for the **Android build** workflow to finish successfully after the updater integration commit.
2. Download the latest APK from the [CineRadar mobile-build release](https://github.com/sayon-coder/cineradar/releases/tag/mobile-build).
3. Install that APK over the existing CineRadar app. **Do not uninstall the old app.** This is the one-time bootstrap update that adds the updater to the phone.
4. Open CineRadar, scroll to **APP UPDATES**, tap **CHECK FOR UPDATES**, and tap **ALLOW INSTALLS** when Android asks. Enable the automatic-update switch.

The package ID remains com.sayon.cineradar. The CI workflow signs each APK with the same repository-stored signing key used for the existing build, so the updater-enabled APK is intended to install over the current v0.7.0 app while preserving its data and widget. Do not change the package ID or signing key.

### After the first setup

- Every push to main starts an Android build, assigns a higher CI-generated versionCode, and publishes the new APK to the mobile-build release.
- CineRadar checks for updates when opened and approximately every six hours in the background.
- When automatic updates are enabled, the phone is on an unmetered network such as ordinary Wi-Fi, installs are allowed, and Android permits the operation, CineRadar can download and start installing the APK while the app is not in the foreground.
- Otherwise, CineRadar displays a **CineRadar update ready** notification. Tap it, then choose **UPDATE NOW**.
- To check immediately, open **APP UPDATES** and tap **CHECK FOR UPDATES**.

### Android installation notes

Android controls whether an update can be installed without another confirmation. Even after allowing installs for CineRadar, some Android versions and device manufacturers may display an **Update** confirmation or a Play Protect scan. The updater cannot bypass Android's package-signature checks or force the operating system to suppress those prompts. Android permits a no-user-action update only when its documented installer, target-SDK, update ownership/installer-of-record, and permission requirements are satisfied; the app must still handle a pending-user-action result.

The updater is designed to preserve app data and the home-screen widget. The package-replaced receiver schedules a feed refresh and redraws the widget after an update; the exact redraw timing can depend on the Android launcher.

## Data accuracy and limits

- A theatrical release date is displayed only when the dedicated release-date feed contains an explicit full date.
- The release RSS feed does not guarantee every announcement is covered or every date is final.
- A changed RSS item is detected when the publisher preserves its GUID/link while updating the date. If a publisher replaces the item with a new GUID, it may appear as a new listing instead.
- Watchmode provides availability data and links; it does not host or stream titles. Its catalogue may be incomplete or out of date, and plan access varies by region.
- JustWatch is an external search fallback and its results are controlled by JustWatch.
- OTT RSS notifications report announcements. They do not independently verify current streaming availability or future OTT premiere dates.
- The first sync establishes a quiet baseline; notifications begin on later syncs.
- Posters are fetched only from the linked RSS article's og:image or a title-matched Wikipedia page image. If no suitable image is found, CineRadar retains its designed gradient artwork.

## Publisher terms and attribution

- Bollywood Hungama provides RSS/XML feeds for reader use: https://www.bollywoodhungama.com/rss-feed/
- The Cine Buzz OTT RSS endpoint: https://www.thecinebuzz.in/rss/category/ott
- The Cine Buzz Web Series RSS endpoint: https://www.thecinebuzz.in/rss/category/web-series
- Watchmode API documentation: https://api.watchmode.com/docs

Use feeds and APIs only in accordance with their current terms. CineRadar is an independent reader and is not endorsed by these publishers or services.
