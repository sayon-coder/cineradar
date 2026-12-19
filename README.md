# CineRadar

CineRadar is a native Android Bollywood release tracker for India, with a poster-led medium home-screen widget and a once-daily discovery pass.

## Product configuration
- Scope: Hindi-language / Bollywood cinema.
- Region: India (IN).
- Widget: medium by default, resizable.
- Daily scan: scheduled around 08:00 local device time (Android WorkManager is battery-aware and may defer execution).
- Alerts: newly discovered releases, Indian theatrical date changes, and newly listed India OTT availability.

## Stack
- Kotlin, Jetpack Compose, Material 3.
- Jetpack Glance for the home-screen widget.
- WorkManager for daily on-device background sync.
- TMDB API for discovery, explicit country release records, posters and watch-provider availability.
- OkHttp for API and poster requests.

## Setup
1. Create a TMDB account and request an API Read Access Token: https://www.themoviedb.org/settings/api
2. In the project root, create an untracked local.properties file:
   properties: TMDB_ACCESS_TOKEN=your_read_access_token
3. Open the project in Android Studio, sync Gradle, and run the app configuration.
4. Grant notification permission when Android asks.
5. Add the CineRadar widget from the Android widget picker.

Never commit local.properties or expose the token in screenshots/logs.

## Release-data accuracy
- Discovery is restricted to original-language Hindi films.
- Each candidate's release dates are checked against TMDB's explicit IN country record.
- Only Indian theatrical release types are used for the widget countdown.
- If no Indian theatrical date exists, the title is excluded from the confirmed countdown instead of borrowing a worldwide date.
- TMDB watch-provider results represent current availability, not a guaranteed future OTT premiere date. The app alerts when an India provider listing first appears; it does not invent future streaming dates.

## Widget design
The widget uses a high-contrast midnight/rose/gold palette and a cached poster image. Poster requests use TMDB's original artwork endpoint where available, then are downsampled for Android widget memory limits. Original artwork is not guaranteed to be 4K. A widget does not have a fixed 4K pixel canvas: the launcher renders it at the device's actual density and allocated size. The full app can display larger source artwork.

Android home-screen widgets are RemoteViews-backed surfaces. They do not support unrestricted continuous Compose animations. CineRadar uses lightweight widget updates and reserves richer entrance/motion effects for the app UI, avoiding battery-draining fake animation loops.

## Current implementation status
- [x] Native Android project scaffold.
- [x] Medium Glance widget with cached poster.
- [x] Daily WorkManager discovery schedule.
- [x] India-specific theatrical-date verification.
- [x] Local notification channels for release and OTT changes.
- [ ] Full movie detail and watchlist screens.
- [ ] Persistent structured database and robust first-run onboarding.
- [ ] Future OTT premiere-date sources (TMDB provider listings alone do not supply reliable future dates).
- [ ] Cloud monitoring / FCM push delivery while the phone is offline.
- [ ] Verified release APK and device testing.

## Attribution
This product uses the TMDB API but is not endorsed or certified by TMDB. Streaming-provider data returned by TMDB is powered by JustWatch; display the required JustWatch attribution when presenting that data.
