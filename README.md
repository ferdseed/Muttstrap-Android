# Muttstrap Mobile (Android)

This is a **full-port-attempt Android scaffold**, not a complete port of Muttstrap. It includes a best-effort **Android Layer 1** `ClientAppSettings.json` writer; **Layer 2 live memory injection is not implemented**.

The original project is **Muttstrap 1.0.0**, a Windows 10/11 x64 Rust + Slint app. This directory adds a minimal Android app shell, copies the original assets, preserves MIT licensing and third-party notices, and documents what is portable versus unsupported in `PORTING.md`.

It is **not official**, **not tested on Android**, and **does not implement full feature parity**. No Roblox account, Layer 2 live-memory, macro, system-tweak, or update-signing behavior is performed by this scaffold. Android Layer 1 can write `ClientAppSettings.json` only through root/`su`, backs up and verifies bytes, exports JSON, and requests Roblox restart; it is unverified on a real device and current Roblox may ignore it.

## Current contents

- Android `com.muttstrap.mobile` app shell.
- Android Layer 1 FastFlag JSON editor + rooted writer in `app/src/main/java/com/muttstrap/mobile/Layer1Applier.kt`.
- Launcher icon copied from upstream `assets/muttstrap_icon.png`.
- Original upstream assets copied under `app/src/main/assets/muttstrap`.
- `LICENSE` and `THIRD_PARTY_NOTICES.md` preserved.
- `PORTING.md` feature-parity checklist for a full port attempt.

## Android Layer 1

`Layer1Applier.apply(context, flagsJson, restartRoblox = true)`:

1. Parses JSON and emits Muttstrap-style string values.
2. Keeps recognized FastFlag names, normalizes `DFlag` → `DFFlag`, drops unknown/blank/null/array/object values, strips FPS-cap flags.
3. Writes app-local `files/layer1/ClientAppSettings.json`.
4. With root/`su`, creates `/data/data/com.roblox.client/files/exe/ClientSettings`, backs up `ClientAppSettings.json`, copies normalized JSON to `/data/data/com.roblox.client/files/exe/ClientSettings/ClientAppSettings.json`, `chmod 0644`, verifies with `cmp`.
5. Requests `am force-stop com.roblox.client` and restarts `com.roblox.client`.
6. Also exports app-local `files/layer1/ClientAppSettings.export.json`.

**Stock no-root Android cannot perform the root write.** Roblox Android sandbox, root/ROM differences, current Roblox builds, and whether Roblox reads this file can affect whether it works. Not verified on device.

## Build

Requires JDK 17, Android SDK 35, and Gradle/Android tooling. A Gradle wrapper is not included in this scaffold.

```bash
gradle :app:assembleDebug
```

## Safety/status

Do not add Roblox credentials or memory-editing behavior to this scaffold without an explicit security review and a check of Roblox's current terms. The original Windows-only `src/win/` layer is not portable as-is.
