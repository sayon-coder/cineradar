# CineRadar

A native Android Bollywood release tracker focused on India-first release dates, a cinematic medium home-screen widget, and once-daily discovery.

## Product decisions
- Coverage: Bollywood / Hindi-language cinema.
- Widget: medium (resizable, poster-led, high-contrast cinematic design).
- Sync cadence: once daily; user-triggered refresh is also available.
- Alerts: newly discovered releases, release-date changes, and OTT availability changes.
- Region: India (`IN`).

## Technical direction
- Kotlin + Jetpack Compose for the app experience.
- Jetpack Glance for the Android home-screen widget.
- WorkManager for best-effort daily background refresh (Android may defer work under battery restrictions).
- TMDB for metadata, Indian release records, posters, and current watch-provider availability.
- Room for local persistence and notification deduplication.

## Accuracy rules
- Never substitute a worldwide release date for an Indian release date without clearly labelling it.
- Treat missing Indian dates as unconfirmed.
- Record source and last-checked time for release information.
- TMDB watch-provider availability indicates current availability, not a guaranteed future OTT premiere date.
- Widget animations must respect Android launcher widget limitations. Use rich motion in the app; keep the widget lightweight and battery-safe.

## Setup
1. Obtain a TMDB API Read Access Token from your TMDB account.
2. Put `TMDB_ACCESS_TOKEN=your_token` in `local.properties` (never commit this file).
3. Open the project in Android Studio and sync Gradle.
4. Run the `app` configuration on an Android device.

## Current status
Initial project scaffold is being built. Daily discovery and widget foundations are the first milestone. Push notifications and a cloud scheduler require separate Firebase/backend configuration and are not represented as complete yet.

## Attribution
This product uses the TMDB API but is not endorsed or certified by TMDB. Watch-provider data is powered by JustWatch where supplied by TMDB; appropriate attribution must be shown in the app.