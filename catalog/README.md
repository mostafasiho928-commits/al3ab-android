# Al3ab Game Catalog

This directory is the temporary bootstrap host for the public game catalog and a small installation smoke-test package.

The Android application reads `catalog/catalog.json` from the raw GitHub URL. Catalog changes therefore do not require a new APK.

The long-term project plan calls for separating the catalog and game packages into a dedicated game-library repository. This bootstrap location is temporary.

## Temporary smoke test

`games/platform-smoke-test.zip` is a self-contained offline HTML5 test package. It exists only to validate the app's real download, SHA-256 verification, safe extraction, local WebView playback, touch input, and offline behavior. It may be removed from the public catalog after validation.

## Publishing a real game

A game is installable only when all of the following are true:

- `availability` is `available`.
- `packageUrl` points to an HTTPS ZIP package.
- `size` is the exact ZIP size in bytes.
- `sha256` is the exact 64-character SHA-256 digest of that ZIP.
- The ZIP contains `index.html` at its root.
- All required scripts, styles, models, textures, and other resources have been audited for local/offline operation.

Do not mark a game as available before its package has been tested on a target Android device.
