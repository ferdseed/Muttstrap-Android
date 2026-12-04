# What still needs attention

## Build status

Verified in this workspace:

- `:app:assembleDebug` builds `app/build/outputs/apk/debug/app-debug.apk`.
- `:app:testDebugUnitTest` passes.
- `:app:lintDebug` completes with no lint errors.

Build inputs:

- JDK 17
- Android SDK 35 (`compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`)
- Android Gradle Plugin 8.7.3
- Kotlin Android 2.0.21
- Gradle 8.14.1 wrapper

## Android Layer 1 runtime testing

Still required on a real device:

- Install Shizuku and start it (ADB or root/Sui).
- Grant Muttstrap Shizuku access.
- Confirm `/data/local/tmp/ClientAppSettings.json` is created and readable.
- Confirm Roblox `com.roblox.client` reads the file on launch.
- Confirm the chosen FastFlags are not allowlisted away or overridden by server-side dynamic flags.
- Test both Shizuku uid 2000 and uid 0 if possible.

The app can verify that the write and restart commands ran. It cannot verify Roblox's internal flag handling from outside the game.

## UI parity

The Android shell follows the Muttstrap palette, navigation sections, footer
actions and card layout, but it is a native mobile recreation rather than the
Slint UI running unchanged. These desktop pages render an in-app explanation
instead of their Windows feature:

- Shop
- Integrations
- Global flag sets
- Mods
- FastFlag Settings / importer / FFM
- Macro
- Optimizer
- Console
- Roblox account switching, friends and server browser
- Discord RPC and deep protocol handlers

## Not implemented: Android Layer 2

- Rooted `ptrace` memory read/write adapter
- Android process discovery + `/proc/<pid>/maps`
- `com.roblox.client` module base + size
- Android-ARM FastFlag map/value layout discovery
- Android-Roblox per-build offsets
- Android FastFlag type decoding
- Android reapplication/watchdog
- Android readback verification
- Android shipped-default capture/revert
- Strict Android build alignment

Layer 2 remains Windows-only in the upstream source. It is not exposed by this app.

## Not implemented: full original Muttstrap feature parity

The original source is preserved in `reference/upstream`; it is not converted. `PORTING.md` lists what is portable, not ported, or not applicable. Windows-only installer, live memory injection, macros, DPAPI account storage, system optimizer, registry tweaks, protocol handlers, multi-instance launching, and window tiling are not working mobile features.

## Release signing

Debug APKs are signed with the Android debug key and are installable for testing. A public release should use a private upload key and its own signed APK/AAB. Never commit the keystore or its passwords.
