# Publishing Chessera to F-Droid

Chessera (`io.github.tarunme.chessera`) is structured for both **Official F-Droid (`fdroiddata`)** inclusion and a **Self-Hosted GitHub Pages F-Droid Repository**:

## What Is Already Configured in This Repository
- **Package ID:** `io.github.tarunme.chessera` across [app/build.gradle.kts](file:///Users/apple/AndroidStudioProjects/chessera3/app/build.gradle.kts) and [AndroidManifest.xml](file:///Users/apple/AndroidStudioProjects/chessera3/app/src/main/AndroidManifest.xml).
- **License:** Canonical GNU GPLv3 (`GPL-3.0-or-later`) in `LICENSE`, plus `THIRD_PARTY_NOTICES.md`.
- **Clean Distribution Flavors:**
  - `fdroid`: Sets `BuildConfig.ENABLE_SELF_UPDATE = false` and omits `REQUEST_INSTALL_PACKAGES`.
  - `github` (default for GitHub Releases OTA): Keeps `BuildConfig.ENABLE_SELF_UPDATE = true` and `REQUEST_INSTALL_PACKAGES` isolated to `app/src/github/AndroidManifest.xml`.
- **Reproducible / Binary-Clean Packaging:** `dependenciesInfo { includeInApk = false; includeInBundle = false }` enabled in `app/build.gradle.kts`; human-readable MIT `three.js` & `OrbitControls.js` bundled offline in `app/src/main/assets/board3d/`; explicit user-consent & license dialog shown before downloading optional external UCI engines.
- **Fastlane Store Metadata & Recipe:** Ready under `fastlane/metadata/android/en-US/` and `fdroid/io.github.tarunme.chessera.yml`.

---

## Path A — Official F-Droid Store (`gitlab.com/fdroid/fdroiddata`)

1. Sign in to **GitLab** and fork **`https://gitlab.com/fdroid/fdroiddata`**.
2. Clone your fork, create a branch (e.g. `add-chessera`), and copy `fdroid/io.github.tarunme.chessera.yml` from this repository to `metadata/io.github.tarunme.chessera.yml` in `fdroiddata`.
3. Verify locally with `fdroidserver` (if installed):
   ```bash
   fdroid lint io.github.tarunme.chessera
   fdroid build -v -l io.github.tarunme.chessera
   ```
4. Commit, push to your GitLab fork, and open a **Merge Request** against `fdroid/fdroiddata` (`New app: Chessera (io.github.tarunme.chessera)`).

---

## Path B — Instant Self-Hosted F-Droid Repo on GitHub Pages

The workflow [`.github/workflows/fdroid-repo.yml`](.github/workflows/fdroid-repo.yml) builds `:app:assembleFdroidRelease`, generates a signed F-Droid repository index using `fdroid update`, and deploys it to GitHub Pages whenever a `v*` tag is pushed.

1. In GitHub repository **Settings → Pages**, set **Source** to **GitHub Actions**.
2. In **Settings → Secrets and variables → Actions**, ensure these secrets are set:
   - `SIGNING_KEY_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD` *(your APK release keystore)*
   - *(Optional, recommended for stable repo index keys across updates)*: `FDROID_REPO_KEYSTORE_BASE64`, `FDROID_REPO_KEYSTORE_PASS`, `FDROID_REPO_KEY_PASS`, `FDROID_REPO_KEY_ALIAS`
3. Trigger the workflow (push tag `v2.7.2` or run **Actions → Publish GitHub Pages F-Droid Repo**).
4. Users can then add this repository URL inside the F-Droid client (**Settings → Repositories → +**):
   ```
   https://tarun-me.github.io/chessera/fdroid/repo
   ```
