# CineRadar Privacy Policy

**Effective date: 20 December 2026**

CineRadar is an independent Android application that tracks Bollywood theatrical release dates in India and optionally displays streaming availability. This policy describes information the app stores and the third-party services it contacts.

## Information stored on the device

CineRadar stores the following in app-specific storage on your device:

- Your optional Watchmode API key, which you enter yourself.
- Cached release-feed records, release dates, sync timestamps and app status.
- Cached streaming-availability responses.
- Downloaded movie poster images and poster display-colour values.
- App preferences needed to operate the widget, notifications and refresh schedule.

This information is not sent to a CineRadar-operated server. It remains in the app's private storage until you clear CineRadar's app data or uninstall the app. Android device backup settings may back up some app data; this is controlled by Android and your device settings.

## Third-party services and network requests

CineRadar contacts third-party services directly from your device to provide its features:

- **Watchmode (optional):** If you enter a Watchmode API key, CineRadar sends that key in an API request header together with the movie or series title and release year being checked. This is how Watchmode identifies the request and returns India availability. Watchmode may also receive standard network information such as your IP address and request metadata. Watchmode's own terms and privacy practices apply.
- **Bollywood Hungama:** CineRadar requests the public movie-release-date RSS feed. The publisher's server may receive standard network information such as your IP address and request metadata.
- **The Cine Buzz:** CineRadar requests public OTT and web-series RSS feeds for announcement discovery. The publisher's server may receive standard network information such as your IP address and request metadata.
- **Wikipedia:** If a suitable poster is not found in the linked article, CineRadar may request a Wikipedia page image using the movie title and year. Wikimedia's own privacy practices apply.
- **Linked publishers and streaming services:** When you tap an article, provider or JustWatch link, the destination opens outside CineRadar. That service then handles the request under its own policies.

CineRadar does not operate a backend that receives your Watchmode key or browsing activity.

## Notifications and permissions

CineRadar uses the Internet permission to retrieve public feeds, posters and optional Watchmode availability. It may request Android's notification permission to show local release-date and OTT-announcement alerts. Notifications are generated on the device; notification content is not sent to a CineRadar server.

CineRadar does not request access to your contacts, call history, microphone, camera or precise location.

## Advertising and analytics

The current app does not include advertising SDKs, third-party analytics SDKs, account registration or cross-app tracking features.

## Children's privacy

CineRadar is a general entertainment-information tool and is not designed specifically for children. It does not knowingly collect personal information from children.

## Your choices

- You can choose whether to enter a Watchmode API key. The release tracker and widget work without one.
- You can revoke notification permission in Android settings.
- You can clear the app's stored information by clearing CineRadar's app data or uninstalling it.
- When you use external links, you can review the destination service's privacy policy before continuing.

## Changes to this policy

This policy may be updated when app functionality or third-party integrations change. The effective date at the top indicates the latest revision.

## Contact

For privacy questions or requests, contact the CineRadar maintainer through the [project's GitHub Issues page](https://github.com/sayon-coder/cineradar/issues). Do not post API keys, passwords or other private information in a public issue.
