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

## Update notifications

CineRadar checks the public GitHub release when the app opens and approximately every six hours in the background. When a newer build is available, it shows an in-app update card or a notification.

1. Open **APP UPDATES** or tap the **CineRadar update available** notification.
2. Tap **OPEN APK DOWNLOAD**. CineRadar opens the official GitHub release asset in your browser.
3. Download the APK and install it yourself through Android's installer.

CineRadar does not request permission to install other apps, does not download APKs in the background, and does not install updates by itself. Android may display its normal installation confirmation and Play Protect scan.

The package ID remains \`com.sayon.cineradar\`. The GitHub Actions workflow assigns a higher versionCode to each build and signs releases using the repository's existing stable signing key, so a compatible build can update the installed app without uninstalling it. Do not change the package ID or signing key.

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
