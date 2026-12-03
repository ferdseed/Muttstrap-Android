# What still needs to be added for a working mobile build

## Required to build on Android

- JDK 17
- Android SDK 35 (`compileSdk = 35`, `targetSdk = 35`; `minSdk = 26`)
- Android Gradle Plugin 8.7.3 + Kotlin Android 2.0.21
- Gradle executable or Gradle wrapper (`gradle-wrapper.jar`, `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.properties`)
- `local.properties` or `ANDROID_HOME` pointing at the SDK
- Android release signing for release builds

## Required for Android Layer 1 to actually affect Roblox

- Rooted Android device with working `su`
- Roblox Android app `com.roblox.client`
- `/data/data/com.roblox.client/files/exe/ClientSettings/ClientAppSettings.json` writable inside Roblox sandbox
- Android `am` + `monkey` available to restart `com.roblox.client`
- `cp`, `chmod`, `cmp`, `mkdir`, `sh` available in root shell
- Current Roblox Android build verified to read `ClientAppSettings.json`
- Test that requested FastFlags are not overridden by server-side dynamic flag fetching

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

## Not implemented: full original Muttstrap feature parity

Original source is preserved in `reference/upstream`, not converted. `PORTING.md` lists remaining portable/not-ported/unsupported features. Windows-only `src/win/` features, live memory injection, macros, DPAPI, system optimizer, registry, protocol/installer, multi-instance/window tiling, etc. are not working mobile features.

## To verify no errors

```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
gradle :app:lint
```

No Android build/test/lint has been run in this environment.
