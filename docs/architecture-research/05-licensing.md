# 05 Licensing

Everything here is what I found in the repository, at the commit named in the README. Where a licence is absent I say so rather than guessing. This is engineering diligence, not legal advice; a lawyer should confirm anything that ends up shipping.

## The projects

| Project | Identifier found | Where I found it | Reuse in a GPL-3.0 project |
| --- | --- | --- | --- |
| OpenStream | MIT | `LICENSE`, line 1: `MIT License Copyright (c) 2026 Ivor` | allowed, keep the copyright and permission notice |
| Stremio Native Android | none | no `LICENSE`/`COPYING`/`NOTICE` at root, GitHub API `"license": null`, no licence section in `README.md` | not allowed. All rights reserved |
| JellyPlay | GPL-3.0 | `LICENSE`: `GNU GENERAL PUBLIC LICENSE Version 3, 29 June 2007` | allowed, keep notices and state the changes |
| Findroid | GPL-3.0 | `LICENSE`: `GNU GENERAL PUBLIC LICENSE Version 3, 29 June 2007` | allowed, keep notices and state the changes |
| Now in Android | Apache-2.0 | `LICENSE`: `Apache License Version 2.0, January 2004` | allowed, keep the NOTICE and the per-file headers |
| Kodi | GPL-2.0-or-later | `LICENSE.md` line 342: `SPDX-License-Identifier: GPL-2.0-or-later`; `LICENSES/GPL-2.0-or-later` is the authoritative copy; `LICENSES/README.md` states the same | allowed *because of "or later"*, with notices. Practically irrelevant, it is C++ |
| MIRA | GPL-3.0 | `LICENSE`; `README.md` and `app/src/main/assets/licenses/UPSTREAM.txt` say "version 3 ... or (at your option) any later version" | n/a |

## Submodules

| Project | Submodule | Path | Licence status |
| --- | --- | --- | --- |
| Stremio Native | `streamio-core-kotlin` → `perpetus/stremio-core-kotlin` | `streamio-core-kotlin/` | no `LICENSE`, `LICENSE.md`, `LICENSE.txt` or `COPYING` at `master` (all 404); API `"license": null`. Not usable |
| Stremio Native | `stream-server` → `perpetus/stream-server` | `stream-server/` | repository returns 404 from the API, so it could not be checked. Not usable |
| JellyPlay | `jellyfin-plugin-jellyplay` → `raulshma/jellyfin-plugin-jellyplay` | `jellyfin-plugin-jellyplay/` | API `"license": null`, no licence declared. Not usable. It is a Jellyfin server plugin, irrelevant to MIRA |
| Kodi | none | `.gitmodules` returns 404 | no submodules |
| OpenStream, Findroid, Now in Android | none | no `.gitmodules` | no submodules |

## Dependencies I actually checked

Only these. I did not resolve or audit any project's full transitive graph.

| Dependency | Used by | Identifier found | Note |
| --- | --- | --- | --- |
| `org.jellyfin.sdk:jellyfin-core` 1.8.12 / 1.9.4 | JellyPlay, Findroid | LGPL-3.0 (repository metadata for `jellyfin/jellyfin-sdk-kotlin`) | LGPL-3.0 links into a GPL-3.0 app without changing MIRA's licence |
| `dev.jdtech.mpv:libmpv` 1.1.0 | Findroid | wrapper project `jarnedemeulemeester/libmpv-android` is MIT | the mpv core underneath is LGPL-2.1-or-later, and some build configurations enable GPL-only parts. A native audit is required before shipping it |
| `io.github.abdallahmehiz:mpv-android-lib` 0.2.2 | JellyPlay | not verified | same native caveat as above |
| `org.videolan.android:libvlc-all` 3.7.8 | JellyPlay | not verified | VLC's Android SDK is LGPL-2.1-or-later with the usual relinking obligation |
| `mpv-android/mpv-android` (vendored in Stremio) | Stremio Native | MIT, `third_party/mpv-android-lib/LICENSE`, `Copyright (c) 2016 Ilya Zhuravlev`, `Copyright (c) 2016 sfan5` | the wrapper only. The vendored native libraries are mpv itself |
| `com.github.Ivorisnoob.smoothmotion-android:*` 0.1.0 | OpenStream | not verified | a JitPack artifact by the OpenStream author, no licence declared in the version catalog. Do not vendor it |
| `androidx.*`, Compose, Media3, Room, Hilt/Dagger, Paging, WorkManager, DataStore | all Android projects | Apache-2.0 (upstream) | standard, Apache-2.0 into GPL-3.0 is fine |
| `com.google.dagger:hilt-android` 2.60.1 | OpenStream, Findroid, Now in Android, MIRA | Apache-2.0 | |
| `com.squareup.retrofit2`, `com.squareup.okhttp3`, `com.squareup.moshi` (via NIA network) | OpenStream, MIRA | Apache-2.0 | |
| `io.coil-kt.coil3:*` | OpenStream, Findroid, JellyPlay, MIRA, Stremio | Apache-2.0 | |
| `com.mikepenz:aboutlibraries` 15.3.0 | Findroid | Apache-2.0 | generates the licence screen; would replace MIRA's hand-kept list |
| `com.mihon` preference and settings code, vendored in MIRA `:shared` | MIRA | Apache-2.0, and the vendored directory carries its own `LICENSE` file | already handled correctly in the repo |
| `com.google.firebase:*`, `com.posthog:posthog-android`, `com.facebook.android:facebook-login` | Stremio Native | not verified | irrelevant while that project is unusable |

## Compatibility rules that decide reuse

1. **GPL-2.0-only is not compatible with GPL-3.0.** Code under `GPL-2.0-only` cannot be combined with GPL-3.0 code in either direction. This is why the distinction matters, and why I checked Kodi's wording rather than its `LICENSE.md` title: the file opens with the GPL v2 text, but line 342 declares `GPL-2.0-or-later`, and `LICENSES/GPL-2.0-or-later` is the authoritative copy. Kodi is therefore usable in principle. Any Kodi file that is itself marked `GPL-2.0-only` (the identifier exists in `LICENSES/`) would not be.
2. **GPL-2.0-or-later into GPL-3.0 is allowed** by exercising the "or later" option, and it requires MIRA to keep its own "or later" wording. MIRA does, today, in both `README.md` and `UPSTREAM.txt`. If MIRA were ever pinned to GPL-3.0-only, that option disappears for code already taken under 2.0-or-later.
3. **GPL-3.0 into GPL-3.0 is allowed** with attribution. This covers JellyPlay and Findroid.
4. **Apache-2.0 into GPL-3.0 is allowed** (the Free Software Foundation lists Apache-2.0 as compatible with GPLv3, not with GPLv2). Keep the `NOTICE` file, keep the per-file Apache headers, and add the component to the notices MIRA ships.
5. **MIT and BSD into GPL-3.0 are allowed**, keeping the copyright and permission notice.
6. **No licence means no permission.** Stremio Native and its two submodules, and JellyPlay's server-plugin submodule, are all in this category. Reading them for ideas is fine; copying a file, a resource, a drawable or a test is not.
7. **A dependency's licence is not the project's licence.** `jellyfin-core` is LGPL-3.0 inside two GPL-3.0 apps; `libmpv` wrappers are MIT over an LGPL core. Check the artifact, not the app.

## What MIRA must do when it reuses something

- Keep the original copyright notice in every copied file, including the SPDX header if the source has one.
- Add an entry to `app/src/main/assets/licenses/` for each new source, following the existing pattern (`NOTICE-haze.txt`, `NOTICE-reorderable.txt` are good models: source URL, copyright line, licence, what changed).
- State the modification in the commit message and, for a whole component, in `README.md` under "Changes from CloudStream". GPL-3.0 section 5 requires marking modified files.
- Extend `UPSTREAM.txt` if a second upstream project contributes code. The file currently names CloudStream only.
- Do not remove the Apache `NOTICE` content from any Apache-2.0 component (Now in Android build logic, Mihon code, `aboutlibraries`).
- Keep the "or later" wording if any GPL-2.0-or-later code is taken.

The cheap way to keep this honest long term: adopt `aboutlibraries` and let the licence screen be generated from the dependency graph, then keep the hand-written notices only for vendored code that Gradle cannot see.

## Not checked

- Transitive dependency graphs of any project (I read declared dependencies, not resolved ones).
- Native binaries and their build flags (mpv, VLC, ffmpeg decoder).
- Font licences in the other projects (MIRA already ships OFL files for Manrope, Bricolage Grotesque, Cairo and Tajawal).
- Per-file headers inside JellyPlay, Findroid, OpenStream and Now in Android. A file-level audit is needed before copying any specific file, since all three projects may contain third-party files under their own terms.
- Whether any project has a trademark policy that limits reuse of its name or icons.
