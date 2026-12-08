# MIRA open source architecture research

Status: research and plan only. No application code was changed. No dependency was added. Nothing in this document was built or tested by me; every claim about a project comes from reading its source tree, its Gradle files and its licence files at the commit listed below.

## What was inspected

| Project | URL | Commit inspected | Licence found |
| --- | --- | --- | --- |
| OpenStream | https://github.com/Ivorisnoob/OpenStream | `5f8f10e8ed057819b07b72b9df62208c9a753d36` (branch `beta`) | MIT |
| Stremio Native Android | https://github.com/stremio-native/stremio-android | `4bdef3b6be1186d9aa22acd8b3ec391c22f0e083` | none found |
| JellyPlay | https://github.com/raulshma/jellyplay | `bba303df859a2e525470fd8556373dcb5bc62710` | GPL-3.0 |
| Findroid | https://github.com/jarnedemeulemeester/findroid | `956574081b37b38776546e73ae322f57a7a577c2` | GPL-3.0 |
| Now in Android | https://github.com/android/nowinandroid | `2982e63cb691ad49cd009aab43dc206fee6699c2` | Apache-2.0 |
| Kodi | https://github.com/xbmc/xbmc | `5e433c2807cd89b4f482afd8e4a1f1b0bf1e52dc` | GPL-2.0-or-later |
| MIRA (baseline) | https://github.com/mo12st/mira | `e138684f833d4966ccbf0787705045caf2068f73` | GPL-3.0 |

Five projects were cloned shallow and read locally (OpenStream, JellyPlay, Stremio, Findroid, Now in Android). Kodi and MIRA were read through the GitHub API because of size and privacy; for those two the file list and the individual files I cite are the ones I fetched.

## Documents

1. [01-project-findings.md](01-project-findings.md): per project architecture, dependencies, player, data layer, UI and navigation, extension system, library and watch history, licence.
2. [02-comparison.md](02-comparison.md): what each project offers, what is reusable, what is inspiration only, what does not fit, integration cost, compatibility and maintenance risk.
3. [03-integration-architecture.md](03-integration-architecture.md): the layer split for MIRA with the interface of each layer and the dependency rules that keep them replaceable.
4. [04-implementation-plan.md](04-implementation-plan.md): ordered steps, the smallest first step, and the decisions that need your call.
5. [05-licensing.md](05-licensing.md): licence identifiers as found, compatibility rules including GPL-2.0-only against GPL-3.0, and the attribution checklist.

## Short version

- MIRA already has three modules (`:app`, `:library`, `:shared`) plus `:desktopApp` and `:docs`. The gap is not a missing foundation, it is that the layers are not separated by interfaces: the plugin runtime lives in `:app`, the player is tied to Media3 inside `:app/ui/player`, and settings live in `:shared`.
- The five areas your README lists as not yet MIRA-shaped (discovery, title details, video player, library, extension store) are exactly the five layers that should be isolated. That is convenient: the work you already planned is the work that creates the seams.
- Reusable as code: Now in Android's build logic and module conventions (Apache-2.0), OpenStream's declarative extension manifest and provider registry (MIT), Findroid's player domain model and layer modules (GPL-3.0), JellyPlay's engine capability contract (GPL-3.0).
- Inspiration only: Kodi (C++, different runtime, but GPL-2.0-or-later so the licence would not block a port), Stremio's local streaming server and its two engine adapters.
- Blocked: Stremio Native Android has no licence file at all, so no code, no files, no resources. Its two submodules are also unlicensed.
- Do not add Kodi or JellyPlay wholesale. JellyPlay is 4,357 Kotlin files across 40+ Gradle modules; Kodi is 1.6 GB of C++. Both are references, not components.
