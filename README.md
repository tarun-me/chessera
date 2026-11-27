# Chessera ♟️

Chessera is a clean, fast Android chess app built for people who love playing chess without clutter, ads, or bloated downloads. Whether you want a serious match against Stockfish 19 offline on a flight, a quick pass-and-play game across the table with a friend, or a live online match using a room code, Chessera keeps everything smooth and responsive.

Built and maintained by **[@tarun-me](https://github.com/tarun-me)**.

---

## Why Chessera?

Most mobile chess apps either lock basic move review behind subscriptions or struggle to run smoothly on older phones. Chessera was designed around three simple ideas:

1. **Play anywhere, online or completely offline.** Built-in engines work out of the box with zero internet connection, and stronger UCI engines (like Stockfish 19) or the 3D WebGL board can be downloaded on demand whenever you want them—and deleted anytime to save storage.
2. **Looks great on flagships, stays fast on budget phones.** Modern Android 12+ devices get real-time translucent Liquid Glass surfaces, while Android 7–11 and budget devices automatically run a crisp, zero-lag Minimal Mode. Phones, foldables, and tablets are all supported in a single universal APK.
3. **Self-updating right inside the app.** When a new version drops on GitHub Releases, Chessera shows what changed right inside the app and lets you update in one tap, skip that version, or check manually anytime under **Settings → About**.

---

## What's Inside

- **Multiple Ways to Play**
  - **Solo vs Chess Engines:** Progress through 6 unlockable difficulty tiers across built-in offline bots (*Novice Buddy*, *Casual Club Bot*, *Sharp Tactician*) and downloadable UCI engines (*Stockfish 19*, *Stockfish 10 Lite*, *Lozza*).
  - **Online Rooms & Friends:** Sign in with Google or `@username` + email to add friends, see who is online, send live match invites, or jump into a match instantly with a room code. Prefer not to make an account? Guest mode works locally anytime.
  - **Pass & Play (2P) & Freestyle Sandbox:** Play over the board on one device (with optional opposite-facing pieces or 3D camera rotation), or set up custom positions freely in Freestyle mode.
- **Post-Game Move Review**
  - Step through your finished games move by move with centipawn evaluation, player accuracy percentages, move classifications (`!!`, `!`, `?!`, `?`, `??`), and best-line arrows on both the 2D and 3D boards.
- **Full FIDE Rules**
  - Castling, en passant, interactive pawn promotion (Queen, Rook, Bishop, Knight), check/checkmate, stalemate, fifty-move rule, threefold repetition, and insufficient material detection.
- **Deep Customization**
  - **8 Board Themes & 9 Piece Styles** (Neo, CBurnett, Merida, Wood, Royal Gold, Alpha, Crystal, Minimal, Disc).
  - **Customizable Profile Banner, App Logo & Opening Intro:** Pick your favorite gradient backdrop, chess piece, color, and piece style—and mirror it across your profile, app logo, and launch animation.
  - **Custom Synthesized Wooden Audio:** Realistic offline wooden piece sounds and tuned haptics generated in real time.

---

## Device Compatibility

| Spec | Support |
| :--- | :--- |
| **Android Versions** | Android 7.0 Nougat (API 24) up to Android 17 (API 37) |
| **Form Factors** | Compact phones, standard phones, foldables, and tablets |
| **Architectures** | Universal APK (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) |
| **Low-End Optimization** | Automatic Minimal Mode default on Android 11 and below |

---

## Installing & Updating

1. Grab the latest `Chessera-vX.Y.Z-universal.apk` from the [**Releases**](https://github.com/tarun-me/chessera/releases) page and install it on your Android device.
2. From then on, you don't need to visit a browser to update—whenever a new release is published, Chessera will show an **Update Available** prompt with the upgrade notes so you can install directly, cancel, or skip a version. You can also tap **Settings → About → Check Update** anytime.

---

## Building from Source

1. Clone the repository:
   ```bash
   git clone https://github.com/tarun-me/chessera.git
   cd chessera
   ```
2. *(Optional — Online Multiplayer & Google Sign-In)*:
   - Offline gameplay, 2D/3D boards, and engine downloads compile and run **without** `google-services.json`.
   - To enable Firebase Auth and Cloud Firestore online rooms on your own build, create a free Firebase Spark project, enable Authentication (Google, Email/Password, Anonymous) and Firestore, and place your `google-services.json` inside `app/google-services.json`.
3. Build and install:
   ```bash
   ./gradlew :app:assembleDebug
   ```

### Publishing an Auto-Update Release (Maintainer)
Pushing a version tag (e.g. `v2.7.0`) after bumping `versionCode` and `versionName` in `app/build.gradle.kts` triggers `.github/workflows/release.yml` to build and attach the signed universal APK to GitHub Releases. To keep OTA signatures identical between local and CI builds, add these repository secrets in GitHub (**Settings → Secrets and variables → Actions**):
- `SIGNING_KEY_BASE64` (`base64 -i keystore/chessera-release.jks | tr -d '\n'`)
- `SIGNING_STORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`
- `GOOGLE_SERVICES_JSON` *(contents of `app/google-services.json`)*

---

## Credits & Open-Source Notices

- **Developer:** [@tarun-me](https://github.com/tarun-me)
- **Chess Engines:** [Stockfish](https://stockfishchess.org/) (GNU GPL v3), [Lozza](https://github.com/op12no2/lozza) (MIT)
- **3D Rendering & Glass Effects:** [Three.js](https://threejs.org/) (MIT), [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) (Apache 2.0)

If you enjoy playing on Chessera, consider dropping a ⭐ on the [repository](https://github.com/tarun-me/chessera)!
