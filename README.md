# CineRadar

CineRadar is a native Android Bollywood release tracker for India. It does not use TMDB, require an API key, or depend on a paid movie-data API.

## Data sources
- **Bollywood Hungama – Release Dates RSS:** dedicated release-date feed. The widget countdown uses only a full date extracted from this feed.
- **NDTV Movies – Bollywood RSS:** announcement and news discovery.
- **The Cine Buzz – OTT and Web Series RSS:** OTT and series announcement discovery. This is a news signal, not a verified catalogue of titles currently playable in a streaming service.

Publisher feeds can change, be delayed, or become unavailable. CineRadar stores source links and keeps the publisher attached to every announcement. A news publication date is never substituted for a theatrical release date.

## Features
- Fixed 4×2 Android home-screen widget rendered as a single cinematic image, with rounded corners, a poster panel, custom countdown typography, and TalkBack description.
- Compose app dashboard with a nearest-release hero, sorted upcoming releases, date-TBA announcements, cached movie posters, and deterministic gradient fallbacks.
- Local calendar-day countdowns and a separate local-midnight widget refresh; the existing RSS scan remains on its daily schedule.
- Daily background RSS polling around 08:00 local time, plus an initial sync on first launch. A separate widget-only refresh is scheduled for local midnight.
- New release-listing notifications.
- Release-date change notifications when a publisher updates the same feed item with a different explicit date.
- OTT announcement notifications, distinguished from confirmed streaming availability.
- One shared local poster cache for the next eight dated releases: article og:image first, Wikipedia page-image fallback, with failed lookups retried after three days.
- Bebas Neue display font bundled under the SIL Open Font License; the licence is included in app assets.
- No TMDB token, account, backend, or paid API required.

Android WorkManager is battery-aware and may defer a scheduled run. Android force-stop behavior can also pause background work until the app is opened again.

## Build
1. Open the repository in Android Studio.
2. Sync Gradle and run the app configuration.
3. Grant notification permission.
4. Add the CineRadar widget from the Android widget picker.

No local.properties secret is required.

## Data accuracy and limits
- A date is shown only when the dedicated release-date feed contains an explicit full date.
- The RSS feed does not guarantee every announcement is covered or every date is final.
- A changed RSS item is detected when the publisher preserves its GUID/link while updating the date. If a publisher replaces the item with a new GUID, it may appear as a new listing instead.
- OTT RSS coverage reports news and platform announcements. It does not independently verify current India catalogue availability or future OTT premiere dates. Do not interpret an OTT-news notification as proof that a title is watchable now.
- The first sync establishes a quiet baseline; notifications begin on later syncs.
- Posters are fetched only from the linked RSS article's og:image or a title-matched Wikipedia page image. If no suitable image is found, CineRadar retains its designed gradient artwork. Publisher RSS content is linked, not republished as a poster catalogue.

## Publisher terms and attribution
- Bollywood Hungama provides RSS/XML feeds for reader use: https://www.bollywoodhungama.com/rss-feed/
- NDTV Movies provides RSS headlines for personal, non-commercial use and requires NDTV.com attribution: https://movies.ndtv.com/rss
- The Cine Buzz OTT RSS endpoint: https://www.thecinebuzz.in/rss/category/ott

Use feeds only in accordance with each publisher's current terms. CineRadar is an independent reader and is not endorsed by these publishers.
