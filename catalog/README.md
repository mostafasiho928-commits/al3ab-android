# Al3ab Game Catalog

This directory is the temporary bootstrap host for the public game catalog and downloadable HTML5 game packages.

The Android application reads catalog/catalog.json from the raw GitHub URL. Catalog changes therefore do not require a new APK.

The long-term architecture keeps three concerns separate:
- Android application source.
- Individual game source repositories.
- A dedicated public game-library repository containing the catalog, covers, and packaged games.

The library repository is not created yet, so this directory remains a temporary host.

## Current game package

Planet Explorer is packaged as catalog/games/planet-explorer-0.6.0.zip. Its HTML entry point and the pinned Three.js r128 / GLTFLoader dependencies are included locally. The package contains an attribution file and the Three.js MIT license.

The package is listed as available so it can be installed for integration testing. Do not treat the game integration as complete until it has been tested on the target Android device.

## Publishing a game

A game is installable only when all of the following are true:

- availability is available.
- packageUrl points to an HTTPS ZIP package.
- size is the exact ZIP size in bytes.
- sha256 is the exact 64-character SHA-256 digest of that ZIP.
- The ZIP contains index.html at its root.
- Required scripts, styles, models, textures, sounds, and other resources are audited for local/offline operation.
- All third-party assets and libraries have suitable redistribution rights and required attribution.

Do not mark a game as fully validated before testing its download, installation, launch, offline behavior, and removal on a target Android device.
