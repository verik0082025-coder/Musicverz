# VERZU MUSIC

Android music player powered by the Audius open music catalog.

## Features in this first build
- Search public tracks in the Audius catalog
- Stream available tracks
- Trending tracks
- Local favorites
- Local on-device profile (not cloud-synced yet)
- GitHub Actions debug APK build

## Build
GitHub Actions runs **Build VERZU MUSIC APK** on pushes to `main` and manual dispatch. Download the `VERZU-MUSIC-APK` artifact from the completed workflow run.

## Music catalog
Uses the Audius REST API. Availability and playback rights are controlled by each track's publisher and the catalog. This app does not bypass gated content or DRM.

## Account note
The initial profile implementation is local to one device. It is not a secure server-backed account system and does not sync across devices. Do not reuse passwords from other services.
