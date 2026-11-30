# ألعاب — Al3ab Android

A lightweight Android HTML5 game library using Kotlin and Android WebView.

## Current implementation

- Arabic RTL interface with Home, Library, Installed Games, and Settings pages.
- Remote catalog fetch with a private app-storage cache and offline fallback.
- Game detail view and category/search filtering.
- HTTPS ZIP download foundation with SHA-256 verification.
- Safe ZIP extraction checks against path traversal and oversized archives.
- Per-game internal storage and atomic replacement during updates.
- Local game playback through AndroidX WebViewAssetLoader.
- No JavaScript bridge exposed to downloaded games.

## Catalog

The bootstrap catalog is at `catalog/catalog.json`. It is fetched from the raw GitHub URL, so catalog changes do not require an APK update.

The dedicated library repository described in the project plan is still a follow-up infrastructure task.

## Version policy

- Keep `applicationId` equal to `com.al3ab.app`.
- Increase `versionCode` for every distributed update. Never reuse or lower it.
- Update `versionName` for the human-readable release.
- Keep the same signing key for every APK installed as an update. The initial prototype used a temporary GitHub-runner debug key; moving to the permanent Al3ab key requires a one-time uninstall/reinstall transition. Future APKs must use the permanent key.

## Build

GitHub Actions builds the debug APK and uploads it as an artifact. A stable signing key can be supplied using GitHub Actions repository secrets; never commit a keystore or passwords.
