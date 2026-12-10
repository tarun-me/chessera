<p align="center">
  <img src="docs/chessera-logo.png" alt="Chessera Logo" width="140" />
</p>

<h1 align="center">Chessera</h1>

<p align="center">
  <strong>A refined, ad-free Android chess app featuring dual iOS 26 Liquid Glass &amp; Minimal UI modes, offline Stockfish/Lozza engines, and Lichess-powered online multiplayer.</strong>
</p>

<p align="center">
  Built and maintained by <a href="https://github.com/tarun-me">@tarun-me</a> • GPL-3.0-or-later FOSS • Android 7.0 – 17
</p>

---

## Introduction

Most mobile chess apps lock game review behind paywalls, flood screens with clutter, or feel sluggish on mid-range hardware. **Chessera** focuses on a cleaner, calmer, better-crafted chess UI and fast gameplay:

- **Two Purpose-Built Visual Experiences:**
  - **iOS 26 Liquid Glass UI:** Real-time refractive translucent glass cards, layered depth, dynamic warm wood palettes matched to your board finish, and fluid spring motion on modern devices.
  - **Minimal UI Mode:** Crisp, zero-blur matte Dark &amp; Light Minimal themes designed for battery life, distraction-free focus, and snappy performance on older or lower-RAM phones.
- **Lichess Online Engine &amp; Multiplayer:** Connect with **Lichess OAuth2 PKCE** (tokens encrypted on-device with `AndroidKeyStore`) to queue Rapid &amp; Classical matchmaking pools, browse online friends, send direct challenges, or share Room Codes &amp; Open Web links—with zero Firebase, zero Google Play Services, and zero tracking SDKs.
- **Play Offline Anywhere:** Includes built-in bots plus downloadable UCI engines (**Stockfish 19**, **Stockfish 10 Lite**, **Lozza**) and an optional **WebGL 3D Chessboard** pack—downloadable on demand and removable anytime.

---

## What's New in v2.7.1 &amp; Recent Releases

- **Dual Liquid Glass &amp; Minimal UI Refinement:**
  - Redesigned **Play on Lichess** popups, segmented Multiplayer tabs (`Quick Match | Friends | Room Code`), Friend Invite sheets, and iPhone-inspired color accents for crisp button contrast in both dark and light themes.
  - Silenced redundant click audio when switching bottom tabs and Settings/Profile sub-tabs while keeping board, capture, and check audio tactile.
- **3D Chessboard &amp; Silky-Smooth Staunton Pieces:**
  - Replaced flat procedural geometry with smooth `SplineCurve` lathe silhouettes, sculpted Staunton Knights, mitered Bishops, crenellated Rooks, and optional drop-in `.glb` / `.stl` piece loading offline via `WebViewAssetLoader`.
  - Bundled human-readable MIT-licensed `three.js` (`r145`) &amp; `OrbitControls.js` directly inside the APK so 3D mode works 100% offline out of the box with zero external CDN fetches.
  - Tuned `ACESFilmicToneMapping`, three-point studio lighting (warm key + hemisphere fill + cool back-rim), matte-satin ivory/walnut PBR materials, and dark felt base rings for sharp piece silhouettes on every square.
  - Added physical 3D capture animations (**Knock-Off + Dust Sparks** &amp; **Shatter Burst** with micro camera shake &amp; haptics) and made **Face-to-Face** the default 3D Pass &amp; Play camera orientation.
- **App Logo &amp; Opening Intro Sync (`Match Board &amp; Pieces Style`):**
  - The customizable App Logo and Launch Animation now mirror your active **Board Style** and **Chess Pieces Style** automatically while keeping your chosen King/Queen/Knight emblem &amp; piece color.
- **Offline Settings Export &amp; Import (`Settings → Backup &amp; Restore`):**
  - Export and restore your board theme, piece style, 3D camera options, sound, haptics, and local profile setup as a portable `.json` file (`chessera_settings_v1`) via Android's Storage Access Framework—offline and without touching private OAuth tokens.
- **Player Progression, Origin Markers &amp; Lichess Room Upgrades:**
  - Local player profile progression (`ChesseraAchievementsUi` XP levels &amp; medals), local SQLite match history (`LocalHistoryDb`), post-game move evaluation with best-move arrows, and starting-square departure markers (`YOU` / `OPP` / `W` / `B`).
  - Lichess Fair-Play guard automatically disables engine hints and Undo during rated/online Lichess games.

---

## Challenges Faced &amp; How We Fixed Them

Building a multi-engine 2D/3D chess client with zero proprietary SDKs surfaced several real engineering challenges:

1. **Release R8 `IllegalAccessError` Crash (`v2.7` Hotfix):**
   - *Problem:* Release builds minified with R8 hit an `IllegalAccessError` involving `packageScope` Kotlin/OkHttp internals at runtime.
   - *Fix:* Added explicit `-keep` rules in `app/src/main/keepRules/rules.keep` and aligned `app/build.gradle.kts` shrinking rules cleanly.
2. **Android WebView Blocking Local 3D Assets (`CORS` / `file://`):**
   - *Problem:* Loading Three.js helpers and local `.glb` / `.stl` piece meshes over `file:///android_asset/` failed CORS security checks inside Android `WebView`.
   - *Fix:* Integrated `androidx.webkit` `WebViewAssetLoader` in `ChessBoard3DView.java` so local assets serve securely from `https://appassets.androidplatform.net/assets/` 100% offline.
3. **3D White Piece Highlight Blowout &amp; Low Contrast Silhouettes:**
   - *Problem:* Top-down lighting clipped white ivory pieces to flat `#FFFFFF` while dark walnut pieces blended into dark squares.
   - *Fix:* Recalibrated `ACESFilmicToneMapping` exposure (`0.88`), switched pieces to matte-satin ivory/walnut PBR roughness, introduced three-point studio lighting (45° front key + hemisphere fill + cool back rim), softened square contrast, and thickened dark felt base rings (`#1B201E`).
4. **ANR Freezes &amp; Smooth Responsive Navigation:**
   - *Problem:* Heavy synchronous UI updates during transitions and active engine/timer work risked ANR responsiveness stalls.
   - *Fix:* Audited main-thread lifecycle tickers (`MainActivity.java`) and UI state updates, kept heavy evaluation off the main thread, and removed distracting click audio on tab/sub-tab switches.
5. **OTA Update `"App not installed as package appears to be invalid"`:**
   - *Problem:* Local debug APKs signed with a different debug keystore clashed with GitHub Release APKs signed with the release key, causing Android's installer to reject OTA upgrades.
   - *Fix:* Guarded `.github/workflows/release.yml` against publishing unsigned APKs and configured `app/build.gradle.kts` to sign debug builds with the same `keystore.properties` key locally *(note: users migrating once from an older mismatched-key APK should uninstall first before installing `v2.7.1`)*.
6. **Zero-Backend Offline Settings Backup Without External Dependencies:**
   - *Problem:* Supporting full settings export/import on Android while avoiding external dependencies or JVM/Android `org.json` test issues.
   - *Fix:* Implemented a lightweight pure-Java JSON codec (`SettingsBackupCodec.java`) paired with Android Storage Access Framework (`CreateDocument` / `OpenDocument`) and full JVM unit tests.
7. **F-Droid Compliance, Clean Namespace &amp; Self-Updater Isolation (`v2.7.2`):**
   - *Problem:* Official F-Droid rejects `com.example.*` package IDs, flags `REQUEST_INSTALL_PACKAGES` / in-app APK updaters, embeds Google-encrypted `dependenciesInfo` metadata unless disabled, and prohibits pre-minified third-party JS (`three.min.js`) fetched or checked in without readable source.
   - *Fix:* Renamed `applicationId` to `io.github.tarunme.chessera`, added `dependenciesInfo { includeInApk = false }`, split Gradle into `fdroid` (self-updater stripped) and `github` OTA flavors, bundled human-readable MIT `three.js` + `OrbitControls.js` offline, added an explicit UCI engine download consent dialog, added GNU GPLv3 (`LICENSE`), Fastlane metadata, and `fdroid/io.github.tarunme.chessera.yml`.

---

## Device Compatibility

| Spec | Support |
| :--- | :--- |
| **Android Versions** | Android 7.0 Nougat (API 24) up to Android 17 (API 37) |
| **Form Factors** | Compact phones, standard phones, foldables, and tablets |
| **Architectures** | Universal APK (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) |
| **Low-End Optimization** | Automatic Minimal Mode defaults on Android 11 and below / &lt;3 GB RAM |

---

## Installing &amp; Updating (F-Droid &amp; GitHub)

### Option 1 — F-Droid &amp; GitHub Pages F-Droid Repo (`v2.7.2+`)
- **Official F-Droid Readiness:** Metadata, GNU GPLv3 license, Fastlane listing (`fastlane/metadata/android/en-US/`), and `fdroiddata` recipe ([`fdroid/io.github.tarunme.chessera.yml`](fdroid/io.github.tarunme.chessera.yml)) are ready for submission to `gitlab.com/fdroid/fdroiddata`. See [`docs/FDROID_PUBLISHING.md`](docs/FDROID_PUBLISHING.md) for the exact submission &amp; GitHub Pages steps.
- **Self-Hosted F-Droid Repo:** Once GitHub Pages + Actions secrets are enabled, users can install and update directly inside the F-Droid client by adding:
  `https://tarun-me.github.io/chessera/fdroid/repo`

### Option 2 — Direct GitHub APK (with In-App OTA Updates)
1. Download the latest `Chessera-v2.7.2-universal.apk` from [**GitHub Releases**](https://github.com/tarun-me/chessera/releases) and install it on your Android device.
2. Future updates on the `github` flavor work inside the app via **Settings → About → Check Update** (with release notes, one-tap download, and version-skip support).
3. *Note on upgrading:* Because `v2.7.2` migrated from `com.example.chessera` to `io.github.tarunme.chessera` for F-Droid compliance, uninstall any older `com.example.chessera` build after exporting your settings (**Settings → Export Settings**), install `v2.7.2`, and import your settings back.

---

## Building from Source

1. Clone the repository:
   ```bash
   git clone https://github.com/tarun-me/chessera.git
   cd chessera
   ```
2. Build and run unit tests (no proprietary SDKs or `google-services.json` required—offline bots, bundled 3D board, and Lichess OAuth2 PKCE work out of the box):
   ```bash
   ./gradlew :app:testFdroidDebugUnitTest :app:assembleFdroidDebug   # Clean F-Droid build
   ./gradlew :app:testGithubDebugUnitTest :app:assembleGithubDebug   # Direct GitHub OTA build
   ```

### Publishing an Auto-Update Release (Maintainer)
Bump `versionCode` and `versionName` in `app/build.gradle.kts`, push your commit, and push a version tag (e.g. `v2.7.2`) to trigger both `.github/workflows/release.yml` (GitHub OTA Release) and `.github/workflows/fdroid-repo.yml` (GitHub Pages F-Droid Repo) using repository secrets (`SIGNING_KEY_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`).

---

## Credits &amp; Open-Source Notices

- **Developer:** [@tarun-me](https://github.com/tarun-me)
- **Online Chess Platform &amp; API:** [Lichess](https://lichess.org/) Open Board &amp; Challenge API (OAuth2 PKCE)
- **Chess Engines:** [Stockfish](https://stockfishchess.org/) (GNU GPL v3), [Lozza](https://github.com/op12no2/lozza) (MIT)
- **3D Rendering &amp; Glass Effects:** [Three.js](https://threejs.org/) (MIT), [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) (Apache 2.0)

If you enjoy playing on Chessera, consider dropping a ⭐ on the [repository](https://github.com/tarun-me/chessera)!
