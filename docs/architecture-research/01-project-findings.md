# 01 Project findings

Each section follows the same order: architecture, dependencies, player, data layer, UI and navigation, extension system, library and watch history, licence. Files I read are named. Where I did not read something, I say so.

---

## 1. OpenStream (Ivorisnoob/OpenStream)

**Architecture.** One Gradle module. `settings.gradle.kts` contains `include(":app")` and nothing else; `rootProject.name = "OpenStream"`. Package `com.ivor.openstream`, 279 Kotlin files, 20.5 MB. The code is organised by layer inside the single module:

- `domain/model`, `domain/repository`, `domain/matching`
- `data/streaming` (33 files), `data/extensions` (14), `data/local` (19), `data/repository` (17), `data/settings` (10), `data/remote`, `data/playback`, `data/subtitles`, `data/downloads`, `data/cast`, `data/cache`, `data/notifications`, `data/service`, `data/backup`
- `presentation/player` (23), `presentation/tv` (16), `presentation/settings`, `presentation/components`, `presentation/home`, `presentation/details`, `presentation/search`, `presentation/marketplace`, `presentation/navigation`, `presentation/profiles`, `presentation/watch_history`, `presentation/watch_later`, `presentation/lists`, `presentation/calendar`, `presentation/downloads`, `presentation/update`, `presentation/shortcuts`, `presentation/welcome`, `presentation/person`
- `di/` with `NetworkModule.kt`, `RepositoryModule.kt`, `StreamingModule.kt`, `LoggingInterceptorFactory.kt`
- `ui/theme`

Clean MVVM with constructor injection, no framework beyond Hilt.

**Dependencies** (from `app/build.gradle.kts` and `gradle/libs.versions.toml`): Hilt 2.60.1 with KSP, Room 2.8.5, Retrofit 2.11.0 with the kotlinx-serialization converter, OkHttp (plus `okhttp-dnsoverhttps`), kotlinx.serialization, Coil 3.0.0-rc01 (`coil-compose`, `coil-network-okhttp`), Compose BOM 2026.09.00 with Material 3 and `material-icons-extended`, Navigation Compose `2.8.0-alpha08` (pinned for shared element transitions), `androidx.tv.material`, Media3 1.3.1 (`exoplayer`, `exoplayer-hls`, `exoplayer-dash`, `ui`, `cast`, `session`), and two JitPack artifacts `com.github.Ivorisnoob.smoothmotion-android:smoothmotion-media3` and `smoothmotion-ui` 0.1.0. `minSdk 26`, `compileSdk 37`, Java 17.

**Player.** `presentation/player/` holds `PlayerScreen.kt`, `PlayerViewModel.kt`, `PlaybackService.kt` (a Media3 media session service), `PlayerSourcePresentation.kt`, `PictureInPicture.kt`, plus `components/` and `session/`. Decoding is Media3 only; there is no mpv or VLC path. The gesture and control surface comes from the author's own `smoothmotion` library rather than hand-written Composables.

**Data layer.** Retrofit interfaces in `data/remote`, repositories in `data/repository` behind interfaces in `domain/repository`, Room entities and DAOs in `data/local/{dao,entity}`, and a cache layer in `data/cache` plus `data/streaming/ResolvedStreamCache.kt`. `data/settings` holds `AppSettingsStore.kt` together with per-area preference files (`AppDns.kt`, `AppLocale.kt`, `CaptionStyleSettings.kt`, `HomeRows.kt`, `PlayerPreferences.kt`, `ProfilePin.kt`, `VideoGestureCustomization.kt`, `VideoShaderCustomization.kt`). The module declares no DataStore artifact, so the backing store is internal to those files; I did not open them one by one.

**UI and navigation.** Compose Material 3 throughout with a separate TV surface (`presentation/tv`). Navigation Compose with routes in `presentation/navigation`. Home is a row-based feed (`presentation/home/ContinueWatchingRail.kt`), details/search/person screens are Compose screens with their own ViewModels.

**Extension system.** This is the most interesting part for MIRA, and it is declarative rather than code-loading. Read `domain/model/ExtensionMarketplace.kt`:

- `const val EXTENSION_API_VERSION: Int = 1`, with a comment that extensions declaring a higher `apiVersion` are listed but cannot be installed, "mirroring the `apiVersion` gate CloudStream uses in its plugin lists".
- `ExtensionStatus` with `DOWN(0) / OK(1) / SLOW(2) / BETA(3)`, again matching CloudStream's repository status codes.
- `enum class ExtensionEngineType` with keys `vidking-direct`, `vidking-webview`, `web-embed`, `anikoto`, `reanime`, `animepahe`, `fouranimo`, `animegg`, `anipm`, `anipm-default`, `stremio`, `unsupported`.
- `data class ExtensionEngine(type, endpoint, priority, language, qualityFilter, movieUrl, tvUrl)` with an `isRunnable` check per engine type.
- `data class ExtensionManifest(id, repoId, name, description, authors, versionName, versionCode, apiVersion, language, iconUrl, tags, status, engines...)`.

So an extension is a JSON document saying *where* streams come from, and the app supplies the engine that talks the protocol. The runtime pieces are `data/extensions/ExtensionRepoClient.kt`, `ExtensionIndexParser.kt`, `RepoUrlNormalizer.kt`, `ExtensionCacheStore.kt`, `ExtensionStateStore.kt`, `BundledExtensionCatalog.kt`, `MarketplaceRanker.kt` and the interface `domain/repository/ExtensionRepository.kt`:

```kotlin
interface ExtensionRepository {
    val catalog: StateFlow<ExtensionCatalog>
    suspend fun refresh(force: Boolean = false)
    suspend fun addRepo(url: String): Result<ExtensionRepo>
    suspend fun removeRepo(repoId: String): Result<Unit>
    fun install(key: String)
    fun uninstall(key: String)
    fun setEnabled(key: String, enabled: Boolean)
    fun update(key: String)
    fun updateAll(): Int
    fun activeExtensions(): List<MarketplaceExtension>
    fun setSourceOrder(keys: List<String>)
    fun recordOutcome(key: String, success: Boolean)
}
```

The provider seam is `data/streaming/StreamProvider.kt`:

```kotlin
interface StreamProvider {
    val id: String
    val displayName: String
    val priority: Int
    val isEnabled: Boolean
    val isFallback: Boolean get() = false
    suspend fun resolve(identity: MediaIdentity): Result<List<VideoServer>>
}
```

`data/streaming/ExtensionProviderRegistry.kt` wraps every extension-provided provider in `ExtensionStreamProvider(extensionKey, delegate, priority, versionCode, origin)` so the player can show which extension produced a stream, and `ServerRanker.kt` / `StreamProbe.kt` / `DeadStreamLinks.kt` rank and blacklist servers.

**Library and watch history.** `data/local/dao/WatchLaterDao.kt` and `entity/WatchLaterEntity.kt` behind `domain/repository/WatchLaterRepository.kt`, `presentation/watch_later`, `presentation/watch_history` with its own ViewModel, `presentation/home/ContinueWatchingRail.kt`, `presentation/lists`, `presentation/profiles`, and `data/backup/LibraryBackup.kt` for export and import. Local-only; there is no server.

**Licence.** `LICENSE` is the MIT text, first line `MIT License Copyright (c) 2026 Ivor`. MIT is compatible with GPL-3.0: code may be copied into MIRA provided the copyright notice and permission notice are kept. Dependency licences I checked: Media3, Compose, Hilt/Dagger, Room, Retrofit, OkHttp, Coil, kotlinx are Apache-2.0; `smoothmotion-*` is a JitPack artifact by the same author and the version catalog declares no licence for it, so I could not verify its licence and would not vendor it.

---

## 2. Stremio Native Android (stremio-native/stremio-android)

**Licence first, because it decides everything else.** There is no `LICENSE`, `COPYING` or `NOTICE` file at the repository root (directory listing of the shallow clone shows only `.github`, `app`, `gradle`, `gradlew`, `gradlew.bat`, `README.md`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.gitmodules`, screenshots). The GitHub API reports `"license": null`. `README.md` has no licence section (grep for `licen|GPL|copyright|reserved` returns nothing). Under default copyright, that means all rights reserved: **no code, no resources, no files may be copied into MIRA.** Everything below is therefore inspiration only.

**Architecture.** One app module plus one vendored module and two git submodules. `settings.gradle.kts`: `rootProject.name = "StremioMobile"`, `include(":app")`, `include(":mpv-android-lib")` mapped to `third_party/mpv-android-lib/app`, and `includeBuild("streamio-core-kotlin/stremio-core-kotlin")`. 82 Kotlin files. Packages: `presentation/{screens,components,state,viewmodel,navigation}`, `data/{model,repository}`, `core/{theme,utils,extensions}`, `player/`, `server/`, `auth/`, `update/`, `di/AppContainer.kt` (manual dependency container, no Hilt).

**Submodules** (`.gitmodules`): `streamio-core-kotlin` → https://github.com/perpetus/stremio-core-kotlin (Rust, exposed to Kotlin), and `stream-server` → https://github.com/perpetus/stream-server. Both submodule directories are empty in a shallow clone. `perpetus/stremio-core-kotlin` reports `"license": null` and has no `LICENSE`, `LICENSE.md`, `LICENSE.txt` or `COPYING` at `master` (all four return 404). `perpetus/stream-server` returns 404 from the API, so I could not check it at all. Neither may be used.

**Dependencies** (from `app/build.gradle.kts`): Media3 1.10.1 (`exoplayer`, `ui`, `session`), the local `:mpv-android-lib` module, `com.github.Stremio:stremio-core-kotlin:1.15.0`, Coil 3.4.0, Navigation Compose 2.9.8, Firebase BoM 34.15.0 (analytics, crashlytics, perf), PostHog 3.51.0, Facebook login 18.2.3, `pro.streem.pbandk:pbandk-runtime` (protobuf), Timber, LeakCanary in debug, and a checked-in `libs/rustls-platform-verifier-0.1.1.aar`.

**Player.** A real engine abstraction, which is the one idea worth borrowing. `player/Player.kt`, `player/PlaybackManager.kt`, `player/PlayerFactory.kt` sit above `player/ExoStreamPlayer.kt` (Media3) and `player/MpvStreamPlayer.kt` (JNI through `is/xyz/mpv/MPVLib.kt`). Track handling is per engine: `ExoTrackId.kt`, `MpvTrackParser.kt`, `MpvResizeMapper.kt`, `LanguageCatalog.kt`, and there are unit tests for each (`ExoTrackIdTest`, `MpvTrackParserTest`, `MpvResizeMapperTest`, `PlayerEngineTest`).

**Data layer.** `data/model` (9 files) and `data/repository` (5 files). No Room dependency at all: state is held in repositories and preferences, which is thin compared with what MIRA needs.

**UI and navigation.** Compose with `presentation/navigation` and Navigation Compose. `core/theme` for the theme.

**Extension system.** Stremio add-ons are remote JSON manifests resolved over HTTP, and the heavy lifting happens inside the Rust `stremio-core` through JNI (`core/StremioCore.kt`). There is also a local streaming server: `server/StreamingServerController.kt`, `JniStreamingServerController.kt`, `ServerService.kt`, `BootReceiver.kt`, built from the `stream-server` Rust crate per ABI with `vcpkg` through Gradle `Exec` tasks. This is torrent streaming, not a plugin runtime.

**Library and watch history.** Through Stremio account/library via the core; no local database.

**Vendored third party.** `third_party/mpv-android-lib/` carries `LICENSE` (MIT, `Copyright (c) 2016 Ilya Zhuravlev`, `Copyright (c) 2016 sfan5`) and `VENDORED.md` pinning upstream `mpv-android/mpv-android` at tag `2026-04-25`, commit `3018d47277d5b3ca02acdd96466f261c1d23ee08`, with prebuilt native libraries for four ABIs. The wrapper is MIT, but the mpv core underneath it is LGPL-2.1-or-later (GPL-2.0-or-later in some build configurations), so a MIRA port would need its own audit of the native build, not a copy of theirs.

---

## 3. JellyPlay (raulshma/jellyplay)

**Architecture.** The most modularised of the six, and the largest: 4,357 Kotlin files, 63.8 MB. `settings.gradle.kts` declares 40+ modules with `includeBuild("build-logic-convention")`:

- `:app`, `:apps:desktop`, `:baselineprofile`
- `:shared:core:{concurrency,model,designsystem,datastore,database,network,data,ui,player-contract,i18n-tools,test-fixtures}`
- `:shared:feature:{home,search,details,library,downloads,settings,auth,onboarding,shell,player-video,player-audio,player-live,player-book,livetv,music,photos,admin,arrqueue,calendar,editor,insights,newsletter,requests,shortcuts,subtitle-tester,syncplay}`

It is Kotlin Multiplatform with an Android target and JVM desktop targets (`apps/desktop`, `jvmMain`/`jvmTest` source sets in the player modules), using Compose Multiplatform 1.12.2.

**Dependencies** (`gradle/libs.versions.toml`): Koin for DI, `androidx.navigation3` 1.2.2 with `material3-adaptive-navigation-suite`, Room 3 (`androidx.room3` 3.0.3), DataStore, Paging 3.5.3, WorkManager 2.12.0, Coil 3.6.3, Media3 1.11.1 (exoplayer, hls, dash, ui, session, cast, datasource-okhttp, database, effect, extractor), `org.jellyfin.media3:media3-ffmpeg-decoder` 1.9.0+1, `io.github.abdallahmehiz:mpv-android-lib` 0.2.2, `org.videolan.android:libvlc-all` 3.7.8 (pinned to the 3.x line; the catalog comment says the 4.x entries on Maven are EAP builds), `org.jellyfin.sdk:jellyfin-core` 1.8.12, OkHttp, kotlinx-serialization, JNA for the desktop mpv binding.

**Player.** Three engines behind one contract. `PlayerType` in `shared/core/model/.../PreferenceModelsVideo.kt`:

```kotlin
enum class PlayerType(val displayName: String, val description: String) {
    EXO_PLAYER("ExoPlayer", "Built-in Media3 player with full controls"),
    MPV("mpv", "Embedded libmpv engine with broad codec & HDR support"),
    LIBVLC("LibVLC", "Embedded VLC engine for maximum format compatibility"),
    EXTERNAL("External", "Open in an external app (e.g. MX Player)"),
}
```

The contract module `shared/core/player-contract` is the piece worth studying closely:

- `MediaEngine` (`commonMain/.../engine/MediaEngine.kt`, around line 654) extends `PlayerLifecycleCallbacks` and a remote-playable contract, and declares `release/play/pause/stop/seekTo/isPlaying: StateFlow<Boolean>/currentPositionMs/selectTrack/setMaxVideoBitrate/displayName/load(PlaybackRequest)`, plus an advisory `onScrubbingChanged(active: Boolean)` that Media3 maps to `setScrubbingModeEnabled` and other engines no-op.
- `PlaybackRequest` is one data class carrying `uri`, `title`, `startPositionMs`, `artworkUri`, `externalSubtitles`, `headers`, preferred audio and subtitle languages, `preferAudioDescription`, `maxVideoBitrate`, `serverUrl`, `authToken`, `playMethod`, `minBufferMs`/`maxBufferMs`, `serverDurationMs`, and a single `engineSpecific` escape hatch.
- `EngineCapabilities` (around line 279) is a data class of roughly thirty flags (`supportsPip`, `supportsMiniMode`, `supportsCues`, `supportsAudioDelay`, `supportsSubtitleDelay`, `supportsAudioPassthrough`, `supportsSubtitleStyle`, `supportsDialogueBoost`, `supportsNightMode`, `supportsAudioNormalization`, `supportsChannelMixing`, `supportsVideoFilters`, `supportsLiveQualitySwitch`, `supportsBandwidthEstimate`, `supportsAssOverride`, `supportsAssStyleOverride`, ...).
- `EngineCapabilityMatrix` is an object holding the single authoritative `EngineCapabilities` per `PlayerType`, with a documented rule that an engine whose flag is `false` must silently no-op the related call so the UI can branch on capabilities instead of on engine identity.

Concrete engines live in `shared/feature/player-video/src/androidMain/.../engine/`: `ExoPlayerEngine.kt`, `MpvPlayerEngine.kt`, `LibVlcPlayerEngine.kt`, `BasePlayerEngine.kt`, `AndroidPlayerEngineFactory.kt`, `MediaEngineSessionPlayer.kt`, `ReloadablePlayerEngine.kt`, `NoOpEngine.kt`, `EngineDeviceProfile.kt`. There are also focused units for mpv state handling (`MpvEventFold`, `MpvPropertyIntake`, `MpvLoadOptionsPlan`, `MpvStallWatchdog`, `MpvErrorTaxonomy`, `MpvSubtitleSideLoadPlan`), HDR output policy, DRM session provider, and a `MediaEngineContractLawTest`.

**Data layer.** `:shared:core:data` api-exposes `model`, `network`, `concurrency`, `database`, `datastore`, `player-contract` and uses Koin. Repositories in `shared/core/data/src/commonMain/.../repository/` include `PlaybackRepository.kt`, `PlaybackOutboxRepository.kt` (an outbox for progress writes when offline), `UserDataMutator.kt`, `ProfileSyncRepository.kt`, `MediaRepositoryCacheInvalidation.kt`. `:shared:core:network` wraps OkHttp with the Jellyfin SDK; `:shared:core:database` is Room 3.

**UI and navigation.** Navigation3 with Material 3 adaptive navigation, Compose Multiplatform, one `shared:feature:*` module per screen area, a `:shared:core:designsystem` and a `:shared:core:ui` module holding player chrome.

**Extension system.** None in the app. There is one git submodule, `.gitmodules` → `jellyfin-plugin-jellyplay` → https://github.com/raulshma/jellyfin-plugin-jellyplay, which is a Jellyfin *server* plugin, not an app extension. Its GitHub API record reports `"license": null`, so it must not be copied either. It is irrelevant to MIRA.

**Library and watch history.** Server-side through Jellyfin user data, with the offline outbox pattern for progress writes, plus `:shared:feature:library` and `:shared:feature:downloads`.

**Licence.** `LICENSE` is the GNU GPL v3 text (`GNU GENERAL PUBLIC LICENSE Version 3, 29 June 2007`). GPL-3.0 is the same licence family as MIRA, so code can be taken with attribution. Per-file headers were not audited.

---

## 4. Findroid (jarnedemeulemeester/findroid)

**Architecture.** Eleven modules, split by layer with two app shells. `settings.gradle.kts` (with `enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")`): `:app:phone`, `:app:tv`, `:core`, `:data`, `:player:core`, `:player:local`, `:modes:film`, `:setup`, `:settings`, plus `buildSrc`. 347 Kotlin files, 67 MB, package root `dev.jdtech.jellyfin`.

**Dependencies.** `jellyfin-core` 1.9.4 (SPDX LGPL-3.0), Media3 1.11.1, `dev.jdtech.mpv:libmpv` 1.1.0, `org.jellyfin.media3:media3-ffmpeg-decoder` 1.9.0+1, Room 3.0.3, Paging 3.5.3, Coil 3.6.3, Hilt 2.60.1 with `hilt-work`, `androidx.navigation3` 1.2.2, `aboutlibraries` 15.3.0 (`aboutlibraries-core` and `aboutlibraries-compose-m3`), Material 1.14.0, `androidx.tv:tv-material3` 1.1.0, Timber, slf4j.

Module dependencies are worth noting because they show a clean direction: `:app:phone` depends on `:core`, `:data`, `:player:core`, `:player:local`, `:setup`, `:modes:film`, `:settings`; `:core` depends on `:data`, `:player:core`, `:settings`; `:player:local` depends on `:player:core`, `:data`, `:settings`; `:settings` depends on nothing internal.

**Player.** Two modules with a hard split. `:player:core` holds only the domain: `PlayerItem.kt`, `Track.kt`, `ExternalSubtitle.kt`, `PlayerChapter.kt`, `Trickplay.kt`, `TrickplayInfo.kt`. `PlayerItem` is a `@Parcelize data class` with `name`, `itemId`, `mediaSourceId`, `playbackPosition`, `mediaSourceUri`, `parentIndexNumber`, `indexNumber`, `indexNumberEnd`, `externalSubtitles`, `chapters`, `trickplayInfo`. `:player:local` holds the engine and its plumbing: `MPVPlayer.kt`, `PlaylistManager.kt`, `PlayerViewModel.kt`, `MPVDeviceWorkarounds.kt`, `MpvCallQueue.kt`, `MPVTrackType.kt`. The domain model has no engine type in it, which is exactly the property MIRA needs.

**Data layer.** `:data` contains `JellyfinRepository.kt` with two implementations, `JellyfinRepositoryImpl.kt` and `JellyfinRepositoryOfflineImpl.kt`, plus `ItemsPagingSource.kt`, `api/JellyfinApi.kt`, and a large set of mappers into `Findroid*` models (`FindroidItem`, `FindroidMovie`, `FindroidShow`, `FindroidSeason`, `FindroidEpisode`, `FindroidSources`, `FindroidUserDataDto`, `FindroidTrickplayInfo`, `FindroidSegment`, ...). Online and offline behind one interface is the offline-first pattern MIRA needs for downloads.

**UI and navigation.** Navigation3 with `NavBackStack.kt` in `:core` and `Navigator.kt`, `NavigationState.kt`, `NavigationRoot.kt`, `NavigationRoutes.kt` per app shell (phone and TV). `:settings` holds `AppPreferences.kt`, `Preference.kt`, `PermissionDefinitions.kt` and a state/event/action MVVM triple (`SettingsState`, `SettingsEvent`, `SettingsAction`, `SettingsViewModel`).

**Extension system.** None. Jellyfin clients do not have one.

**Library and watch history.** Server-side through Jellyfin user data; offline downloads handled by the offline repository implementation. I looked for a local watch history table and did not find one (grep for `getNextUp|getResumeItems|UserData|PlaybackPosition` in `JellyfinApi.kt` returned nothing, so those calls go through the SDK inside the repository).

**Licence.** `LICENSE` is the GNU GPL v3 text. GPL-3.0, compatible with MIRA. `aboutlibraries` is the one dependency that matters for compliance work: it generates the licence screen from the dependency graph, which is a better answer than MIRA's current hand-maintained `app/src/main/assets/licenses/` folder.

---

## 5. Now in Android (android/nowinandroid)

**Architecture.** The reference for module boundaries and build logic. 310 Kotlin files. `settings.gradle.kts` declares `includeBuild("build-logic")` and around 24 modules: `:app`, `:app-nia-catalog`, `:benchmarks`, `:lint`, `:ui-test-hilt-manifest`, `:core:{analytics,common,data,data-test,database,datastore,datastore-proto,datastore-test,designsystem,domain,model,navigation,network,notifications,screenshot-testing,testing,ui}`, `:feature:{foryou,interests,bookmarks,topic,search,settings}` each as `api` and `impl`, and `:sync:{work,sync-test}`.

**Build logic.** `build-logic/convention/src/main/kotlin/` holds one plugin per concern: `AndroidApplicationConventionPlugin`, `AndroidApplicationComposeConventionPlugin`, `AndroidApplicationFirebaseConventionPlugin`, `AndroidApplicationFlavorsConventionPlugin`, `AndroidApplicationJacocoConventionPlugin`, `AndroidFeatureApiConventionPlugin`, `AndroidFeatureImplConventionPlugin`, `AndroidLibraryConventionPlugin`, `AndroidLibraryComposeConventionPlugin`, `AndroidLibraryJacocoConventionPlugin`, `AndroidLintConventionPlugin`, `AndroidRoomConventionPlugin`, `AndroidTestConventionPlugin`, `HiltConventionPlugin`, `JvmLibraryConventionPlugin`, `RootPlugin`. `AndroidFeatureApiConventionPlugin` is 15 lines: apply the library plugin, apply kotlinx-serialization, and `api(project(":core:navigation"))`. That is the whole api/impl trick, and it is small enough to copy with attribution.

**Dependencies.** `:core:data` api-exposes `core:common`, `core:database`, `core:datastore`, `core:network`, and implements `core:analytics` and `core:notifications`. Room for the database, Proto DataStore for user preferences, Retrofit/OkHttp for the network, Hilt for DI, WorkManager for sync.

**Player.** None. This is a news reader, so there is nothing to take for playback.

**Data layer.** Offline-first: `core:database` (Room), `core:datastore` (Proto DataStore), `core:data` exposing `Flow`s, `sync:work` (`SyncWorker.kt`, `DelegatingWorker.kt`, `SyncInitializer.kt`, `SyncWorkHelpers.kt`, `WorkManagerSyncManager.kt`, `SyncSubscriber.kt`) to keep the local copy fresh. `core:domain` holds use cases (`GetFollowableTopicsUseCase`, `GetSearchContentsUseCase`, `GetRecentSearchQueriesUseCase`).

**UI and navigation.** `core:designsystem` holds the components (`Button`, `Tabs`, `TopAppBar`, `Chip`, `Tag`, `IconButton`, `Background`, `LoadingWheel`, `ViewToggle`, `DynamicAsyncImage`, scrollbar helpers) plus `NiaIcons` and a screenshot test per component (`ButtonScreenshotTests`, `TabsScreenshotTests`, `ThemeTest`, ...). `core:navigation` holds `Navigator.kt` and `NavigationState.kt` over Navigation3 `NavKey`s.

**Extension system.** None.

**Library and watch history.** Bookmarks and followed topics only; the offline-first shape is the transferable part, not the feature.

**Licence.** `LICENSE` is the Apache License 2.0 (`Apache License Version 2.0, January 2004`). Apache-2.0 code can be included in a GPL-3.0 work; keep the Apache notices and add an entry to the notices you ship. Google's brand and the sample's assets are not covered by the code licence, so do not reuse the NIA name or artwork.

---

## 6. Kodi (xbmc/xbmc)

**Architecture.** C++ with CMake, 1.6 GB, version `23.0` `ALPHA1` with `ADDON_API 22.90.701` (`version.txt`). Top level: `xbmc/`, `addons/`, `cmake/`, `lib/` (only `libUPnP` remains vendored there), `media/`, `project/`, `system/`, `tools/`, `docs/`, `userdata/`. Inside `xbmc/`: `addons`, `application`, `cores`, `dbwrappers`, `dialogs`, `filesystem`, `games`, `guilib`, `imagefiles`, `input`, `interfaces`, `jobs`, `media`, `music`, `network`, `peripherals`, `pictures`, `platform`, `playlists`, `powermanagement`, `profiles`, `programs`, `pvr`, `rendering`, `resources`, `settings`, `speech`, `storage`, `threads`, `utils`, `video`, `view`, `weather`, `windowing`, `windows`. There are no git submodules (`.gitmodules` returns 404).

**Player.** `xbmc/cores/VideoPlayer/` (`VideoPlayer.cpp` confirmed present), plus `xbmc/rendering/`, `xbmc/cores/` for the other players (DVD, audio, RetroPlayer for games). Native decoding, hardware acceleration per platform, its own render pipeline.

**Data layer and library.** `xbmc/video/VideoDatabase.cpp` (confirmed present) is the video library: movies, episodes, versions, stream details, resume points, play counts. `xbmc/music` holds the music library. `xbmc/dbwrappers` wraps SQLite.

**UI and navigation.** `xbmc/guilib` plus the skin engine: skins are XML, not code, and the window/dialog model is Kodi's own.

**Extension systems.** Several, all interesting as models:

- binary addons: `addons/` holds 51 addon definitions including the instance ABI surfaces `kodi.binary.instance.{audiodecoder,audioencoder,game,imagedecoder,inputstream,peripheral,pvr,screensaver,shaderpreset,vfs,videocodec,visualization}` and the global API `kodi.binary.global.{audioengine,filesystem,general,gui,main,network,tools}`;
- Python addons: `xbmc/interfaces/python` with `swig` bindings;
- JSON-RPC remote control: `xbmc/interfaces/json-rpc`;
- skins and service addons as first-class addon types.

**Watch history.** Resume points and play counts live in the video database per item, which is the schema idea worth borrowing when MIRA's library layer is designed.

**Licence.** `LICENSE.md` is the GPL v2 text, and at line 342 it states `SPDX-License-Identifier: GPL-2.0-or-later`, with `LICENSES/GPL-2.0-or-later` as the authoritative copy. `LICENSES/` also carries `GPL-2.0-only`, `LGPL-2.1-or-later`, `BSD-3-Clause`, `BSD-4-Clause`, `MIT` and `Unlicense`, and `LICENSES/README.md` says individual files may carry a different but GPL-2.0-compatible licence. So Kodi is **GPL-2.0-or-later, not GPL-2.0-only**, and the "or later" option is what would make a port into GPL-3.0 MIRA lawful. Practically it does not matter: C++ against a different runtime and a different windowing and addon model. Inspiration only.

---

## 7. MIRA baseline (what the architecture has to fit)

Read from the repository tree and the files named below.

- `:app`, Android, 284 Kotlin files, application id `com.mira.app`, package `com.lagradost.cloudstream3`. Views-based (appcompat, fragment-ktx, material, `preference-ktx`, the `navigation` bundle) with Compose present for the newer screens. Player code in `app/src/main/java/com/lagradost/cloudstream3/ui/player/` (38 files): `IPlayer.kt`, `CS3IPlayer.kt`, `AbstractPlayerFragment.kt`, `PlayerView.kt`, `FullScreenPlayer.kt`, `PlayerGestureHelper.kt`, `PlayerPipHelper.kt`, `PlayerSubtitleHelper.kt`, `LinkGenerator.kt`, `ExtractorLinkGenerator.kt`, `GeneratorPlayer.kt`, `DownloadFileGenerator.kt`, `live/LiveManager.kt`, `source_priority/*`. Plugin runtime in `app/src/main/java/com/lagradost/cloudstream3/plugins/`: `Plugin.kt`, `PluginManager.kt`, `RepositoryManager.kt`, `VotingApi.kt`, with the UI in `ui/settings/extensions/` (`PluginsFragment`, `PluginDetailsFragment`, `PluginAdapter`, `PluginsViewModel`).
- `:library`, Kotlin Multiplatform (`commonMain`, `androidMain`, `jvmMain`, `webMain`). `MainAPI.kt`, `MainActivity.kt`, 114 extractors, `metaproviders/` (`CrossTmdbProvider.kt`, `TmdbProvider.kt`, `TraktProvider.kt`, `MyDramaList.kt`, `SyncRedirector.kt`), `plugins/BasePlugin.kt` (`registerMainAPI`, `registerExtractorAPI`, `beforeUnload`), `plugins/CloudstreamPlugin.kt` (the marker annotation), `network/`, `syncproviders/`, `utils/`.
- `:shared`, Kotlin Multiplatform with Compose Multiplatform and `composeResources`. `com.mira.shared.theme` (`Theme.kt`, `Palette.kt`, `Scheme.kt`, `Font.kt`, `ColorPreference.kt`, `DeviceTheme.kt` plus android/jvm actuals), `com.mira.shared.compose` (`ComposeFragment.kt`, `Layout.kt`, `Button.kt`, `Chip.kt`, `Dialog.kt`, `LazyList.kt`, `Modifiers.kt`, `Screen.kt`, `TextField.kt`, `ColorDialog.kt`, `colorpicker/`), `com.mira.shared.DevicePreferenceStore.kt`, and the imported Mihon preference layer `com.mihon.common.preference` plus `com.mihon.presentation.settings` (17 files), which carries its own `LICENSE` file (Apache-2.0 Mihon code).
- `:docs`, `:desktopApp`.
- MIRA-only UI today: `app/src/main/java/com/lagradost/cloudstream3/ui/mira/` (`MiraTheme.kt`, `MiraComponents.kt`, `MiraDiscover.kt`, `MiraHistory.kt`, `MiraDownloads.kt`, `MiraProfile.kt`, `MiraSettings.kt`, `MiraIntro.kt`, `MiraSetupLanguage.kt`, `MiraSetupMedia.kt`, `HistoryFragment.kt`, `ProfileFragment.kt`).
- `README.md` says the following are not yet in MIRA shape: discovery, title details, video player, library, extension store.
- Dependencies that constrain any architecture: Media3 1.9.3, Compose Multiplatform 1.12.0, Kotlin 2.4.0, Rhino 1.8.1 and Zipline 1.27.0 (plugin JavaScript), Jackson and Gson, jsoup and ksoup, Coil 3.3.0, torrentserver, newpipeextractor, anime.db.
