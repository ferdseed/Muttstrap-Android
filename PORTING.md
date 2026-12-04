# Android full-port attempt checklist

Original upstream: `https://github.com/4anti/Muttstrap` v1.0.0, MIT licensed.

This is not complete feature parity. "Portable" means the data or concept can be reused; it does not mean it is already wired into the Android app.

| Original feature | Android status | Notes |
|---|---|---|
| Native Rust + Slint UI | Recreated natively | The Android app rebuilds the Muttstrap dark shell, drawer navigation, cards, footer actions and theme tokens in Kotlin; the Slint runtime itself is not embedded. |
| Windows 10/11 bootstrapper | Not applicable as-is | Android Roblox is a separate app; cannot replicate Windows package install/isolation. |
| Version profiles / channel switching | Needs rewrite | No Android Roblox version-channel API is wired. |
| Optional background Roblox updates | Not applicable as-is | Android app updates are handled by Play/Store or Roblox itself. |
| Atomic Park-and-Rename build isolation | Windows-only | Requires filesystem semantics not available for Android Roblox. |
| `roblox:` / `roblox-player:` protocol handling | Not ported | Android deep links differ; not registered in this scaffold. |
| FastFlag JSON editor | Implemented for Layer 1 | Mobile editor normalizes JSON and writes string values through Shizuku; full original `src/fastflags.rs` mod/FFM pipeline is not ported. |
| Live in-memory FastFlag engine | Not ported | Windows process-memory behavior; not safe or equivalent on Android. |
| Multi-source offsets / offset discovery | Not ported | Windows/Roblox process-memory specific. |
| Shipped-default capture/revert | Not ported | No backup/revert engine in this scaffold. |
| 56 curated preset packs across 19 games | Surfaced | Upstream assets are bundled and browsable in the Android Preset Flags page, with game shortcuts on Home; individual flags are not validated against Android Roblox. |
| Per-game `PlaceId` auto-profiles | Not wired | Needs game detection and Android data model. |
| `ClientAppSettings.json` sync | Android Layer 1 implemented with Shizuku | Writes `/data/local/tmp/ClientAppSettings.json` through a Shizuku UserService (uid 2000 or 0), backup, size verification, Roblox restart; APK build/test/lint verified; on-device Roblox behavior still needs testing. |
| GlobalBasicSettings XML editor | Not ported | Needs Android-appropriate storage/export. |
| Optional FFM Companion coexistence | Not wired | No FFM Android bridge. |
| DPAPI-encrypted multi-account switcher | Not ported | Windows DPAPI is not available; Android Keystore design needed. |
| Cross-Device Login | Not ported | No Roblox auth/token handling. |
| Multi-instance launching | Not applicable as-is | Android Roblox is a single app instance. |
| Auto window tiling | Not applicable | No desktop window management. |
| Bootstrapper config importer | Not wired | Needs Android file picker and schema validation. |
| Custom font picker | Not wired | Android font resources/APIs differ. |
| Checksum-pinned emoji sets | Data copied | Not surfaced in the mobile UI. |
| Bundled classic sounds / old avatar background | Data copied | No mod injection; Android Roblox compatibility unverified. |
| Visual theme presets / backdrops | Partial | The default Muttstrap palette, background art, logo and game tiles are used in the mobile shell; user-selectable theme presets are not wired. |
| Custom splash screen designer | Not wired | Android splash API differs. |
| About video player | Not wired | Android Media3/VideoView not added. |
| Server browser | Not wired | Needs Roblox API/network layer. |
| Lowest-ping city finder | Not wired | Needs network probing and permissions review. |
| Recent servers | Not wired | No persistence/API. |
| Discord Rich Presence | Not wired | Discord Android/Rich Presence support differs. |
| Server region toasts | Not wired | Android notifications not added. |
| Macro profiles | Not ported | Android accessibility/input restrictions; TOS review needed. |
| Reversible Windows optimizer | Not applicable | No Windows registry/GPU/power/cleanup controls. |
| Avatar Shop browser | Not wired | Needs Roblox API and Android WebView/browser handling. |
| System tray controls | Not applicable | Android notifications/quick settings differ. |
| Playtime tracker | Not wired | Needs Android usage-stats permission review. |
| Health Check | Not wired | Needs Android/Roblox-specific checks. |
| Crash Analyzer | Not wired | No crash collection. |
| Scrubbed runtime console | Not wired | No runtime log scrubber in this scaffold. |
| 26 languages / RTL | Data copied | Original translations copied; the mobile shell is English-only for now and does not generate Android string resources. |
| Signed auto-updater (SHA-256 + Ed25519) | Not implemented | No release signing/updater in this scaffold. |
| Signed web installer | Not applicable | Android distribution uses APK/AAB/store signing, not `MuttstrapSetup.exe`. |
| Static MSVC runtime | Not applicable | Windows-only. |
| MIT license / attribution | Preserved | `LICENSE` and `THIRD_PARTY_NOTICES.md` copied. |

## Minimum viable next steps

1. Decide which portable features are in scope; do not claim full parity.
2. Split original code into platform-neutral core vs `src/win/` adapters.
3. Remove/replace Windows-only `windows-sys` and `windows` dependencies for Android builds.
4. Add Android Keystore account storage only if account features are explicitly in scope; never log tokens.
5. Surface copied translation assets and add Android string resources; preset assets are already browsable.
6. Add local persistence and backup/revert before any settings sync.
7. Add Android release signing and update verification before distributing.
8. Build/test on Android SDK 35 with `gradle :app:assembleDebug`, `gradle :app:testDebugUnitTest`, and lint.
9. Test the built APK on a real device with Shizuku and current Roblox.
10. Review Roblox terms before any live-memory, FastFlag injection, macro, mod, multi-instance, or account features.
