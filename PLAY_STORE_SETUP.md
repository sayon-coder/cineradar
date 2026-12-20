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

## Important signing and migration warning

CineRadar's historical GitHub APKs (including the currently installed build 1074) were signed with a debug keystore that was committed to this public repository. The keystore was removed from the current branch, but it remains in Git history and must be treated as exposed. Do not reuse it as the permanent Play app-signing key.

Android only updates an installed app when the Play-delivered build has the same signing certificate or a valid proof-of-rotation from the installed certificate. Plan the Play App Signing migration before releasing. A Play build with an unrelated signing key will not update the installed sideloaded app in place. Google Play supports app-signing key upgrades; the exact migration must be configured in Play Console and verified on the target device before rollout.

Do not uninstall the working app, install build 1083, or publish a Play release until this signing migration is confirmed. Build 1083 was the experimental self-installer build and should not be installed.

## Google Play account and launch prerequisites

- A Google Play Console developer account requires the owner to be at least 18 years old, complete identity/device verification, and pay a one-time US$25 registration fee.
- New personal Play Console accounts created after 13 November 2023 need a closed test with at least 12 opted-in testers continuously for 14 days before requesting production access.
- Complete Play App Signing setup and confirm the signing migration for the currently installed sideloaded build.
- Complete the store listing, app content, privacy policy, Data safety form, and required declarations.
- Google Play's current target API requirement for new apps and updates is API 36.
- The maintainer must configure the private upload-key secrets, upload the signed AAB, and manage testing/release tracks in Play Console.
- See [PRIVACY_POLICY.md](PRIVACY_POLICY.md) for the current privacy-policy draft. Verify it against the final Play Data safety declaration before publishing.
