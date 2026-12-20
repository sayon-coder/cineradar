# CineRadar — Google Play release setup

## Project status

- Application ID: `com.sayon.cineradar`
- Target SDK: Android 16 / API 36
- Google Play upload format: Android App Bundle (`.aab`)
- In-app APK self-installation and `REQUEST_INSTALL_PACKAGES` have been removed. Updates are intended to be delivered by Google Play.
- GitHub Actions builds the release bundle. It does not publish to Play Console automatically.

## Signing configuration

Do not commit any signing keystore or password to this repository.

To produce an upload-signed AAB, configure these GitHub Actions repository secrets:

- `CINERADAR_PLAY_UPLOAD_KEYSTORE_BASE64`: base64-encoded upload keystore
- `CINERADAR_PLAY_UPLOAD_STORE_PASSWORD`
- `CINERADAR_PLAY_UPLOAD_KEY_ALIAS`
- `CINERADAR_PLAY_UPLOAD_KEY_PASSWORD`

Without all four secrets, CI produces an **unsigned preview AAB only**. It is useful for compile validation but cannot be uploaded to Play Console.

Use Google Play App Signing. Keep the upload key separate from the app-signing key held by Google Play.

## Important migration warning

CineRadar's historical GitHub APKs were signed with a debug keystore that was committed to this public repository. That key must not be used as the long-term Play app-signing key. Do not delete the installed app or publish a Play release until the app-signing migration strategy is confirmed. A different app-signing certificate can prevent an in-place update from existing sideloaded installations.

## Google Play account and launch prerequisites

- Complete developer account registration and identity verification.
- Complete Play App Signing setup.
- Complete the store listing, app content, privacy policy, Data safety form, and required declarations.
- New personal Play Console accounts created after 13 November 2023 need a closed test with at least 12 opted-in testers continuously for 14 days before requesting production access.
- Google Play's current target API requirement for new apps and updates is API 36.
- The maintainer must upload the signed AAB and manage testing/release tracks in Play Console.
