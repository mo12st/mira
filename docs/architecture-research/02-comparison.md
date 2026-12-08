# 02 Comparison

## At a glance

| | OpenStream | Stremio Native | JellyPlay | Findroid | Now in Android | Kodi |
| --- | --- | --- | --- | --- | --- | --- |
| Licence | MIT | none | GPL-3.0 | GPL-3.0 | Apache-2.0 | GPL-2.0-or-later |
| Language and runtime | Kotlin, Compose, Android only | Kotlin + Rust core + C++ (mpv) | Kotlin, Compose Multiplatform, Android + JVM desktop | Kotlin, Compose, Android phone + TV | Kotlin, Compose, Android | C++ / CMake, native |
| Size | 279 kt files, 1 module | 82 kt files, 1 module + 1 vendored + 2 submodules | 4,357 kt files, 40+ modules | 347 kt files, 11 modules | 310 kt files, 24 modules | 1.6 GB |
| Content model | TMDB metadata + extensions as sources | Stremio add-ons + account library | Jellyfin server | Jellyfin server | none (news) | own library database |
| Player | Media3 only | Media3 + mpv behind one abstraction | Media3 + mpv + VLC behind one contract | mpv only, engine-free domain model | none | native |
| DI | Hilt | manual container | Koin | Hilt | Hilt | n/a |
| Extension system | declarative JSON manifests + engine registry | remote add-on protocol in Rust | none | none | none | binary addon ABI, Python addons, skins, JSON-RPC |
| Value for MIRA | extension model, provider seam | engine abstraction idea, local streaming server | playback contract, capability matrix | module layout, player domain model, licence screen | build logic, module boundaries, api/impl | addon ABI and library schema as reference |

## What each project actually offers

### OpenStream: the extension model, and a marketplace that already works

Reusable as code (MIT):
- `ExtensionManifest`, `ExtensionEngine`, `ExtensionEngineType`, `ExtensionStatus` and the `apiVersion` gate. This is a declarative extension format that a repository can serve as JSON, with no APK, no code loading, no per-extension review of bytecode. The comment in the source says the shape deliberately mirrors CloudStream's plugin-list `apiVersion` convention, which makes it a natural second runtime next to CloudStream's plugin APKs rather than a competitor.
- `StreamProvider` (6 members, one suspend function) and `ExtensionStreamProvider`, which stamps the extension key, version and origin on every server it returns. Small enough to reimplement from the idea in an afternoon; small enough that copying it is also fine.
- `ExtensionRepository` plus `ExtensionRepoClient`, `ExtensionIndexParser`, `RepoUrlNormalizer`, `ExtensionCacheStore`, `ExtensionStateStore`, `MarketplaceRanker`, `BundledExtensionCatalog`. That is the whole store: repos, index parsing, caching, install state, ranking, bundled fallback.
- `ServerRanker`, `StreamProbe`, `DeadStreamLinks`, `ResolvedStreamCache`: server quality ranking and dead-link memory, which MIRA does not have in this shape.

Inspiration only: the single-module Compose MVVM layout, the TV surface, `LibraryBackup`.

Does not fit: it is one module with no plugin code loading, no multi-language content model, no TV and phone split, no download manager comparable to CloudStream's. Its player is Media3 with a JitPack gesture library; MIRA already has its own player surface and should not swap it.

Cost if adopted: the extension model is roughly 400 to 700 lines of Kotlin plus a repository JSON format. Two to four days including tests, if the engine set is limited to what MIRA can actually resolve today.

Risk: low on licence, low on compatibility (no shared code), medium on product: a second extension runtime means two places where "where does this stream come from" is decided.

### Stremio Native: blocked, and its best ideas are cheap to rebuild

No licence file, `"license": null` from the API, no licence statement in the README, and both submodules unlicensed (`perpetus/stremio-core-kotlin` has no licence file at `master`; `perpetus/stream-server` is not publicly reachable). Nothing may be copied: not code, not resources, not the `VENDORED.md` layout.

The ideas worth rebuilding independently:
- two engines behind one interface with per-engine track parsing (`ExoTrackId`, `MpvTrackParser`, `MpvResizeMapper`) and per-engine unit tests;
- a local streaming server process controlled from Kotlin (`StreamingServerController` with a `JniStreamingServerController` implementation, a foreground `ServerService`, and a `BootReceiver`), which is how torrent and P2P playback is normally done on Android;
- a `PlayerFactory` that picks an engine by content, not by a global setting.

Cost: zero to adopt (blocked). Rebuilding the engine abstraction independently is already covered by JellyPlay and Findroid, both of which are licensed for it.

Risk: none to compatibility; the risk is only that someone later copies a file from it without noticing there is no licence.

### JellyPlay: the playback contract, and a warning about scale

Reusable as code (GPL-3.0, same family as MIRA):
- the shape of `MediaEngine`, `PlaybackRequest`, `EngineCapabilities` and `EngineCapabilityMatrix`. This is the best answer I found to "how do you let the UI talk to three different players without `when (engine)` scattered everywhere". The capability matrix idea, with the documented rule that a `false` capability means the engine no-ops the call, is the part worth taking.
- `PlaybackOutboxRepository` (queue progress writes when offline), `UserDataMutator`, `MediaRepositoryCacheInvalidation`.

Inspiration only: the module graph (`shared:core:*` plus one `shared:feature:*` per screen area), Koin wiring, Navigation3 usage, the mpv state-folding units (`MpvEventFold`, `MpvPropertyIntake`, `MpvStallWatchdog`, `MpvErrorTaxonomy`).

Does not fit: the size. 4,357 files and 40+ modules, a JVM desktop target, VLC and mpv native dependencies, a Jellyfin-specific data layer, JNA for desktop. Taking the module graph into MIRA would be exactly the "giant project added wholesale" you ruled out, and it would import three native player stacks into an app that currently has one.

Cost if the contract shape is adapted: one to two days for the interfaces plus a Media3 adapter, since the Media3 side already exists in MIRA's `ui/player`.

Risk: medium. GPL-3.0 is compatible, but the capability matrix is large (about thirty flags) and if it is copied verbatim it becomes a maintenance surface MIRA did not choose. Take the idea and a trimmed flag set.

### Findroid: the module layout MIRA should aim at, at a size MIRA can reach

Reusable as code (GPL-3.0):
- the layer split itself: `:core`, `:data`, `:settings`, `:player:core`, `:player:local`, one app module per form factor. 11 modules for 347 files is a ratio MIRA can live with.
- `PlayerItem`, `Track`, `ExternalSubtitle`, `PlayerChapter`, `TrickplayInfo`: a `Parcelable` playback item with no engine type in it. This is the piece MIRA's player currently lacks (MIRA's `IPlayer`/`CS3IPlayer` are engine-shaped).
- `JellyfinRepository` with `JellyfinRepositoryImpl` and `JellyfinRepositoryOfflineImpl` behind one interface: the offline-first repository pattern MIRA needs for downloads and library.
- `:settings` with `AppPreferences`, typed `Preference` models and a state/event/action ViewModel triple.
- `aboutlibraries` 15.3.0 for a generated licence screen. MIRA currently maintains `app/src/main/assets/licenses/` by hand (`APACHE-2.0.txt`, `GPL-3.0.txt`, `NOTICE-haze.txt`, `NOTICE-reorderable.txt`, four OFL font files, `UPSTREAM.txt`). A generated screen is the honest long-term answer, and `aboutlibraries` is a single library, not a project.

Inspiration only: Navigation3 with per-shell `Navigator`/`NavigationState`, the `:modes:film` module, the MPV call queue and device workarounds.

Does not fit: Jellyfin-specific everything (server model, `JellyfinApi`, the DTO set), mpv-only playback, no content provider or extension layer at all.

Cost: the layout is free to imitate (module boundaries are not copyrightable expression, and no code needs to be copied). Copying `PlayerItem` and friends with attribution is a day's work.

Risk: low. Same licence family, small modules, active project (4,324 stars, commits this week).

### Now in Android: build logic and module boundaries, and nothing else

Reusable as code (Apache-2.0):
- `build-logic/convention/` plugins. `AndroidFeatureApiConventionPlugin` is 15 lines and encodes the whole api/impl idea. `AndroidRoomConventionPlugin`, `HiltConventionPlugin`, `AndroidLibraryComposeConventionPlugin` and the rest are mechanical and save real configuration drift.
- `core:designsystem` structure: one component per file, one screenshot test per component, `NiaIcons` for the icon set. MIRA's `com.mira.shared.compose` is already the same idea without the tests.
- `core:navigation` with `Navigator` and `NavigationState` over `NavKey`.
- `sync:work`: `SyncWorker`, `DelegatingWorker`, `SyncInitializer`, `WorkManagerSyncManager`, `SyncSubscriber`. Relevant if MIRA ever syncs library or progress to a server.
- `core:screenshot-testing`: the component-level visual check that would have caught layout regressions in the MIRA look work.

Inspiration only: `core:domain` use cases, `core:analytics`, `core:notifications`, the `api`/`impl` feature split (worth adopting only once MIRA has three or more feature modules).

Does not fit: the news content model, Firebase, Proto DataStore (a protobuf toolchain is a dependency MIRA does not need for key-value settings), the sample's brand and assets.

Cost: two to four days to stand up `build-logic` and migrate the existing modules without changing behaviour. It is configuration work, and it touches every `build.gradle.kts`, so it should not run at the same time as UI work on `mira-look`.

Risk: low on licence (Apache-2.0 into GPL-3.0 is fine, keep notices), medium on churn: a build-logic migration conflicts with any parallel branch touching Gradle files.

### Kodi: reference only, and the licence question has a clean answer

Nothing to copy: C++, CMake, its own windowing, its own skin engine, its own addon ABI. Even the addon model does not transfer, because CloudStream's plugins are APK/dex and Kodi's binary addons are C ABI shared objects.

Worth reading before designing two layers:
- `addons/kodi.binary.instance.*` and `kodi.binary.global.*`: an explicit, versioned ABI surface between the host and an addon, split by capability. That is the alternative to CloudStream's "plugin links against the whole app API" model, and it explains why Kodi addons survive major versions better.
- `xbmc/video/VideoDatabase.cpp`: the library schema. Movies, episodes, versions, stream details, resume points and play counts are separated, which is the difference between a library that can hold two cuts of a film and one that cannot.
- `xbmc/interfaces/json-rpc`: a remote-control surface that is a first-class part of the product.

Licence: GPL-2.0-or-later (`LICENSE.md` line 342, `LICENSES/GPL-2.0-or-later`). If MIRA ever needed to port a Kodi file, the "or later" option makes that lawful, provided MIRA keeps its own "or later" wording. It currently does: `README.md` and `app/src/main/assets/licenses/UPSTREAM.txt` both say "version 3 ... or (at your option) any later version".

Cost: zero to adopt, a few hours to read the two files above.

Risk: none. The risk would appear only if someone started porting C++ into a Kotlin app.

## Comparison of the specific problem MIRA has

MIRA's problem is not "which project should we become". It is: five layers are entangled in `:app`, and every future feature pays for it. Mapping the problem to the six projects:

| MIRA layer that needs a seam | Best reference | Why |
| --- | --- | --- |
| Content provider | OpenStream `StreamProvider` + `ExtensionRepository`; CloudStream `MainAPI` as the adapter source | OpenStream separates "where streams come from" from "how they are resolved", and its store already handles repos, versions and ranking |
| Metadata | MIRA's own `library/metaproviders` (TMDB, Trakt, MyDramaList) | already exists and is already behind interfaces; only the seam is missing |
| Playback | JellyPlay `MediaEngine` + `EngineCapabilityMatrix`; Findroid `:player:core` domain model | one contract, capability flags instead of engine checks, engine-free item model |
| Library and watch history | Findroid `:data` offline/online split; Kodi `VideoDatabase` schema for the data model | local-first with a server sync path, and a schema that survives versions and multiple sources |
| Local storage | Now in Android `core:database` / `core:datastore` split | Room for entities, key-value for settings, separate modules |
| Extensions | OpenStream declarative manifests; Kodi binary addon ABI for the versioning lesson | two runtimes can coexist if the host interface is small and versioned |
| Settings | Findroid `:settings` typed preferences; MIRA's `com.mihon.common.preference` as the current backend | typed keys, one store, no scattered `SharedPreferences` |
| Design system | Now in Android `core:designsystem` with per-component screenshot tests; MIRA's `com.mira.shared.compose` as the base | the components exist, the tests and the isolation do not |
| Presentation | Findroid per-form-factor app modules; NIA `api`/`impl` features | phone and TV shells over shared features |

## Maintenance risk in one table

| Project | Activity | Risk of adopting code |
| --- | --- | --- |
| OpenStream | 77 stars, last push 2026-11-29, single maintainer | medium: a one-person project, but the extension model is a data format, so it survives even if the project stops |
| Stremio Native | 58 stars, last push 2026-07-23 | not applicable, no licence |
| JellyPlay | 47 stars, last push today, one maintainer, very fast moving | high if code is vendored: the API surface changes often (see the `MediaEngine` KDoc about moving packages) |
| Findroid | 4,324 stars, last push 2026-12-07 | low: stable, layered, widely used, slow-moving interfaces |
| Now in Android | 22,179 stars, pushed today, Google-maintained | low: it is a sample, so it breaks on purpose when Android APIs change, which is a feature for a reference and a hazard for a vendored copy |
| Kodi | 21,600 stars, pushed today, 20+ years old | not applicable |

The rule that follows: vendor the small things (a data class set, a 15-line convention plugin, a repository parser), imitate the large things (module graphs, contracts), and never vendor a whole module graph from a fast-moving single-maintainer project.
