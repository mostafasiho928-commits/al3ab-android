# ألعاب — Al3ab Android

A lightweight Android HTML5 game library using Kotlin and Android WebView.

## Current implementation

- Arabic RTL interface with Home, Library, Installed Games, and Settings pages.
- Remote catalog fetch with private app-storage cache and offline fallback.
- Game detail view, category filtering, and search.
- HTTPS ZIP downloads with SHA-256 verification.
- Safe ZIP extraction checks against path traversal and oversized archives.
- Per-game internal storage and atomic replacement during updates.
- Local game playback through AndroidX WebViewAssetLoader.
- No JavaScript bridge exposed to downloaded games.

## Current game package

Planet Explorer 0.6.0 is packaged at catalog/games/planet-explorer-0.6.0.zip. The ZIP includes its HTML entry point and pinned Three.js r128 / GLTFLoader dependencies, so these scripts do not need to load from a CDN at runtime.

The package is listed in the live catalog for device integration testing. The smoke-test package was removed after the download, install, local playback, touch, offline, and deletion checks passed on the test device. Planet Explorer itself still needs its own WebGL, performance, and offline verification on the target Android device.

The game includes an embedded sound attributed to SoundFX.studio under CC BY-NC 4.0. Commercial use or monetization involving that sound requires separate permission or replacement with a commercially permitted asset. Full attribution is included in the ZIP.

## Catalog and library hosting

The bootstrap catalog is at catalog/catalog.json. It is fetched from the raw GitHub URL, so catalog changes do not require an APK update.

The long-term architecture keeps the Android app, game source repositories, and public game library separate. A dedicated library repository is still a follow-up infrastructure task; the current catalog and package location are temporary.

## Game packaging workflow

- Workflow: .github/workflows/package-planet-explorer.yml
- Script: tools/package_planet_explorer.py

The workflow fetches the source game, downloads the pinned runtime libraries, replaces CDN script URLs with local paths, builds and verifies the ZIP, computes its size and SHA-256, and updates the game catalog and project status.

## Version policy

- Keep applicationId equal to com.al3ab.app.
- Increase versionCode for every distributed APK update. Never reuse or lower it.
- Update versionName for the human-readable release.
- Keep the same signing key for every APK installed as an update. The initial prototype used a temporary GitHub-runner debug key; moving to the permanent Al3ab key requires a one-time uninstall/reinstall transition. Future APKs must use the permanent key.

## Build

GitHub Actions builds the debug APK and uploads it as an artifact. A stable signing key can be supplied using GitHub Actions repository secrets; never commit a keystore or passwords.
