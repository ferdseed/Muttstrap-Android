# Muttstrap Mobile (Android)

Android Layer 1 FastFlag writer for Roblox, built around **Shizuku**. The app itself never asks for root. Shizuku runs the privileged write as either ADB shell (uid 2000) or root (uid 0).

This is **not** a full port of the Windows Muttstrap app. The original Muttstrap 1.0.0 source is preserved under `reference/upstream` for reference and licensing. Full feature parity and Android Layer 2 live-memory injection are **not implemented**.

## What works

- Android app `com.muttstrap.mobile`, minSdk 26, targetSdk 35.
- Muttstrap-style dark shell with the original drawer navigation: Home, Shop, Integrations, Global, Mods, FastFlag, Preset Flags, FastFlag Settings, Macro, Optimizer, Console, Appearance, Settings, About.
- Home page with a place-ID join box and game shortcuts into the bundled preset catalog.
- Uses Shizuku's one-shot process API with a bound `UserService` fallback, so the app never holds root itself.
- Shizuku status, permission request, and UID display.
- FastFlag JSON editor.
- JSON normalization:
  - boolean `true` / `false` become `"True"` / `"False"`;
  - numbers become strings;
  - null, empty, array, and object values are dropped;
  - the common `DFlag...` typo is repaired to `DFFlag...`;
  - unknown flag-looking keys are kept.
- Writes Roblox's external settings file:

  ```text
  /data/local/tmp/ClientAppSettings.json
  ```

  Roblox on Android reads this file at launch. This is the same path used by Voidstrap for Android.

- Backs up the previous file once to:

  ```text
  /data/local/tmp/ClientAppSettings.json.muttstrap-backup
  ```

- Uses a temp file, `chmod 0644`, optional `chcon`, atomic `mv`, size verification, and `am force-stop` + relaunch of `com.roblox.client`.
- Exports a copy of the normalized JSON to the app's private files for inspection.

## Requirements

1. Android 8.0 or newer.
2. Roblox installed as `com.roblox.client`.
3. [Shizuku](https://shizuku.rikka.app/) installed and running.
   - Shizuku started through ADB gives uid 2000. This is enough to write `/data/local/tmp/ClientAppSettings.json` and restart Roblox.
   - Shizuku with root/Sui gives uid 0.
4. Grant Muttstrap access when Shizuku asks.

## Use

1. Open Muttstrap Mobile.
2. Tap the ☰ button and choose **FastFlag** (or tap the footer **Save and Launch** button after editing).
3. In the FastFlag page, tap **Check** and then **Grant access**; approve Shizuku's prompt.
4. Paste or edit your FastFlag JSON, or load a preset from **Preset Flags**.
5. Tap the footer **Save and Launch** button.
6. Roblox is stopped and relaunched. Check the in-game FPS display or the flag's visible effect.

The footer **Save** button only exports the normalized JSON to app-private storage; it does not touch Roblox.

If the write fails, the status line shows the Shizuku exit code and shell output. The exported JSON is still written to the app's private files.

## Build

The repository includes a Gradle wrapper.

```bash
./gradlew :app:assembleDebug
```

Output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Verified with JDK 17, Android SDK 35, Gradle 8.14.1, Android Gradle Plugin 8.7.3, and Kotlin 2.0.21.

On ARM64 Linux, Google's `aapt2` build-tool binary is x86_64. Build on an x86_64 host, or run that one binary through `qemu-x86_64` and pass:

```bash
./gradlew :app:assembleDebug \
  -Pandroid.aapt2FromMavenOverride=/path/to/aapt2-wrapper
```

The wrapper should execute the SDK's x86_64 `aapt2` under QEMU. Do not commit a host-specific path to `gradle.properties`.

## Tests and lint

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

Unit tests cover FastFlag normalization, JSON serialization, and the generated shell writer (executed against a temporary file).

## Status and limits

- **APK build: verified** in this workspace; debug APK produced and signed with the debug key.
- **Unit tests: passing.**
- **Android lint: passing** (warnings only where noted by AGP; no lint errors).
- **On-device Roblox test: not performed here.** Shizuku behavior depends on the device, Android version, Shizuku mode, and current Roblox build.
- **Layer 2 live-memory injection: not implemented.** That is Windows-specific in the upstream project and is not safe or equivalent on Android.
- **Full original Muttstrap feature parity: not implemented.** See `PORTING.md` and `WHATS_MISSING.md`.
- Roblox may ignore or allowlist specific FastFlags. A successful file write does not guarantee a specific flag has an effect.
- Keep `ClientAppSettings.json` small and use flags Roblox currently accepts. Server-side dynamic flags can override local values.

## Safety

Do not add Roblox credentials, account tokens, or memory-editing behavior without an explicit security review and a check of Roblox's current terms. The Windows-only `src/win/` layer is not portable as-is.

## License

MIT. Original Muttstrap attribution and third-party notices are preserved in `LICENSE` and `THIRD_PARTY_NOTICES.md`.
