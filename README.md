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

## Automatic app updates (optional)

CineRadar's automatic updater is supplied as a one-time patch archive named `cineradar-autoupdate.zip`. **The updater is not active in the original v0.7.0 build.** Apply this patch, build the updated app, and install that first updated APK before expecting the **APP UPDATES** card or background update checks to appear.

### One-time setup

1. Extract `cineradar-autoupdate.zip` directly into the root of this repository. Preserve the folder structure and allow the existing files to be overwritten.
2. The patch replaces these four files:
   - `.github/workflows/android.yml` — assigns a CI-generated `versionCode` to each build.
   - `app/build.gradle.kts` — reads the generated `versionCode`.
   - `app/src/main/AndroidManifest.xml` — adds the package-install permission and update receivers.
   - `app/src/main/java/app/cineradar/MainActivity.kt` — adds the updater entry point.
   
   It also adds four Kotlin files under `app/src/main/java/app/cineradar/update/`.
3. Commit and push the changes to `main`. In GitHub, wait for the **Android build** workflow to finish successfully.
4. Download and install the APK produced by that build as an update over the existing CineRadar installation. This is the one-time bootstrap installation; normally, uninstalling the old app should not be necessary. The package ID must remain `com.sayon.cineradar`, and the APK must be signed with the same signing certificate as the installed app. The repository's CI workflow is configured to use a stable signing key, so do not replace it with a different key.
5. Open CineRadar, scroll to **APP UPDATES**, tap **CHECK FOR UPDATES**, and allow CineRadar to install app updates when Android asks for that permission.

If Android reports that the app cannot be installed, a signing-certificate mismatch is one possible cause, but it is not the only one. Also check that the package ID is unchanged and that the downloaded APK is compatible with the device.

### After the first setup

- Each push to `main` starts a new Android build and publishes the resulting APK.
- CineRadar checks for updates when it is opened and approximately every six hours in the background. Android may defer background work because of battery, network, or device restrictions.
- When network conditions and Android's install rules permit, CineRadar can download and start installing an update automatically.
- When Android requires user action, CineRadar posts a **CineRadar update ready** notification. Tap it and choose **UPDATE NOW** to continue.
- To check immediately, open **APP UPDATES**, tap **CHECK FOR UPDATES**, then choose **UPDATE NOW** when an update is available.

### Android installation notes

Android controls whether an app update can be installed without another confirmation. Even after allowing installs for CineRadar, some Android versions or device manufacturers may display an **Update** confirmation or a Play Protect scan. The updater cannot bypass Android's package-signature checks or force the operating system to suppress those prompts. See the [Android PackageInstaller documentation](https://developer.android.com/reference/android/content/pm/PackageInstaller.SessionParams#setRequireUserAction(int)) for the conditions under which Android may allow an update without user action.

The updater is designed to preserve the existing app data and home-screen widget. The widget is refreshed after a successful update; its exact redraw timing can depend on the Android launcher.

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
