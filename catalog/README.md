# Al3ab Game Catalog

This directory is the initial, temporary host for the public game catalog.

The Android application reads `catalog/catalog.json` from the raw GitHub URL. Catalog changes therefore do not require a new APK.

The long-term project plan calls for separating the catalog and game packages into a dedicated game-library repository. This bootstrap location is retained until that repository is created and the catalog URL is switched.

## Publishing a game

A game is installable only when all of the following are true:

- `availability` is `available`.
- `packageUrl` points to an HTTPS ZIP package.
- `size` is the exact ZIP size in bytes.
- `sha256` is the exact 64-character SHA-256 digest of that ZIP.
- The ZIP contains `index.html` at its root.

Do not mark a game as available before its package has been tested.
