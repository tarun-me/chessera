# Third-Party Open-Source Notices

Chessera is free software licensed under the **GNU General Public License v3.0 or later (`GPL-3.0-or-later`)** (see `LICENSE`). This app bundles or interacts with the following free/open-source components:

## Bundled Components
- **Three.js & OrbitControls (`r145` — `app/src/main/assets/board3d/`):**
  Copyright © 2010–2022 Three.js Authors — **MIT License** (`SPDX-License-Identifier: MIT`).
- **Backdrop (`io.github.kyant0:backdrop`):**
  Copyright © Kyant — **Apache License 2.0**.
- **OkHttp (`com.squareup.okhttp3:okhttp`):**
  Copyright © Block / Square, Inc. — **Apache License 2.0**.
- **AndroidX Libraries (`activity`, `appcompat`, `browser`, `webkit`, `compose`, `palette`, `dynamicanimation`, `constraintlayout`, `material`):**
  Copyright © The Android Open Source Project — **Apache License 2.0**.

## Optional User-Consented Engine Downloads
Built-in offline chess engines run completely offline without downloads. Users who explicitly confirm downloading optional external UCI JS engines in **Settings → Downloads** fetch open-source scripts directly from upstream repositories:
- **Stockfish (`Stockfish 19`, `Stockfish 10 Lite`):** **GNU GPL v3**.
- **Lozza (`lozza.js`):** **MIT License**.

## Online Chess Service
- **Lichess (`lichess.org`):** Public OAuth2 PKCE + Open Board/Challenge API (`board:play challenge:write follow:read follow:write`). Zero third-party ads or proprietary SDKs are included.
