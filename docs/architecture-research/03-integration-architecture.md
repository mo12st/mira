# 03 Integration architecture for MIRA

The goal is not a new architecture. MIRA already has the parts: `:library` is the provider and extractor core, `:shared` is the design system and settings, `:app` is the UI. What is missing is that nothing is behind an interface, so every layer reaches into the others. This document proposes the seams, in the order they should be cut.

Three rules hold the whole thing together:

1. **Interfaces live in a module that depends on nothing.** `:core:contract` may depend on `:core:model` only. If an interface needs Android, it is not an interface.
2. **Dependencies point one way.** `:app` depends on features; features depend on contracts and the design system; implementations depend on contracts. No feature ever imports an implementation.
3. **Existing code is wrapped, not rewritten.** CloudStream's `MainAPI`, `BasePlugin`, `PluginManager` and `CS3IPlayer` become adapters behind the new interfaces. Nothing is deleted to create a seam.

## Module map

```mermaid
graph TD
    app[:app<br/>composition root, DI, navigation host, phone + TV shells]
    f1[:feature:home]
    f2[:feature:details]
    f3[:feature:player]
    f4[:feature:library]
    f5[:feature:extensions]
    f6[:feature:settings]
    ds[:core:designsystem<br/>theme tokens + components]
    ct[:core:contract<br/>interfaces only]
    md[:core:model<br/>pure data]
    impl[:data:*<br/>provider, metadata, playback, library, storage]
    ext[:core:extensions<br/>runtime + host]
    legacy[:library<br/>CloudStream MainAPI, extractors, plugins]
    app --> f1 & f2 & f3 & f4 & f5 & f6
    f1 & f2 & f3 & f4 & f5 & f6 --> ct
    f1 & f2 & f3 & f4 & f5 & f6 --> ds
    f1 & f2 & f3 & f4 & f5 & f6 --> md
    app --> impl
    impl --> ct
    impl --> ext
    ext --> ct
    impl --> legacy
    ct --> md
```

`:library` and `:shared` stay. `:library` becomes an implementation detail behind `data:provider` and `core:extensions`. `:shared` splits into `:core:designsystem` (theme and components) and `:core:settings` (the Mihon preference store and the typed settings that sit on it).

## Layer by layer

### 1. `:core:model`, pure data

No Android, no Compose, no serialization annotations that leak. Kotlin Multiplatform `commonMain`, since `:library` is already multiplatform.

```kotlin
data class MediaId(val providerId: String, val providerItemId: String)
data class MediaRef(val id: MediaId, val kind: MediaKind, val title: String, val year: Int?)
enum class MediaKind { MOVIE, SERIES, EPISODE, ANIME, LIVE }
data class MediaDetails(val ref: MediaRef, val synopsis: String?, val poster: String?, val backdrop: String?, val runtimeMinutes: Int?, val genres: List<String>, val metadata: MetadataPatch)
data class Season(val id: String, val number: Int, val title: String?)
data class Episode(val id: String, val seasonNumber: Int, val number: Int, val title: String?, val airDate: String?)
data class StreamSource(val url: String, val label: String, val quality: Int?, val headers: Map<String, String>, val subtitles: List<SubtitleTrack>, val origin: SourceOrigin)
data class SubtitleTrack(val url: String, val language: String, val label: String?)
data class ProgressState(val mediaId: MediaId, val episodeId: String?, val positionMs: Long, val durationMs: Long, val updatedAt: Long)
data class LibraryEntry(val mediaId: MediaId, val addedAt: Long, val lastWatchedAt: Long?, val favorite: Boolean)
```

`SourceOrigin(providerId, extensionKey, extensionVersion)` is the OpenStream idea that a source should always know where it came from, and it is what makes "this stream is dead" and "this extension is unreliable" answerable later.

### 2. `:core:contract`, interfaces only

**Content provider.** The seam between the app and any source of content, whether that is a CloudStream `MainAPI` plugin, a declarative manifest, or a built-in provider.

```kotlin
interface ContentProvider {
    val id: String
    val label: String
    val languages: Set<String>
    suspend fun search(query: String, page: Int): Result<Paged<MediaRef>>
    suspend fun home(): Result<List<HomeRow>>
    suspend fun details(ref: MediaRef): Result<MediaDetails>
    suspend fun seasons(ref: MediaRef): Result<List<Season>>
    suspend fun episodes(ref: MediaRef, season: Int): Result<List<Episode>>
    suspend fun sources(ref: MediaRef, episode: Episode?): Result<List<StreamSource>>
}

interface ContentProviderRegistry {
    fun all(): List<ContentProvider>
    fun enabled(): List<ContentProvider>
    fun setEnabled(id: String, enabled: Boolean)
    fun setOrder(ids: List<String>)
    fun recordOutcome(id: String, producedSource: Boolean)
}
```

`recordOutcome` is the smallest possible reliability signal, and it is the input that `ServerRanker`-style ranking needs.

**Metadata.**

```kotlin
interface MetadataSource {
    val id: String
    suspend fun match(query: MetadataQuery): MetadataMatch?
    suspend fun details(externalId: String): MetadataPatch
}
data class MetadataQuery(val title: String, val year: Int?, val kind: MediaKind, val language: String?)
data class MetadataMatch(val externalId: String, val confidence: Double, val patch: MetadataPatch)
data class MetadataPatch(val synopsis: String? = null, val poster: String? = null, val backdrop: String? = null, val genres: List<String> = emptyList(), val rating: Double? = null, val runtimeMinutes: Int? = null)
```

MIRA already has `TmdbProvider`, `CrossTmdbProvider`, `TraktProvider`, `MyDramaList` in `library/metaproviders`. They become implementations of this interface. `MetadataPatch` is nullable-per-field on purpose: several sources merge into one record without fighting.

**Playback.** One engine contract, capability flags instead of engine checks.

```kotlin
interface PlaybackEngine {
    val id: EngineId
    val displayName: String
    val capabilities: EngineCapabilities
    suspend fun load(request: PlaybackRequest): Result<Unit>
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun stop()
    fun release()
    fun selectTrack(type: TrackType, index: Int)
    val state: StateFlow<PlaybackState>
}

interface PlaybackEngineFactory {
    fun available(): List<EngineId>
    fun create(id: EngineId): PlaybackEngine?
}

data class PlaybackRequest(
    val url: String,
    val title: String,
    val headers: Map<String, String> = emptyMap(),
    val startPositionMs: Long = 0L,
    val subtitles: List<SubtitleTrack> = emptyList(),
    val preferredAudioLanguage: String? = null,
    val preferredSubtitleLanguage: String? = null,
    val maxVideoBitrate: Int? = null,
    val extras: Map<String, String> = emptyMap(),
)

data class EngineCapabilities(
    val pip: Boolean = false,
    val backgroundAudio: Boolean = false,
    val audioDelay: Boolean = false,
    val subtitleDelay: Boolean = false,
    val subtitleStyling: Boolean = false,
    val audioPassthrough: Boolean = false,
    val hdrPassthrough: Boolean = false,
    val liveSeek: Boolean = false,
    val externalSubtitles: Boolean = false,
    val trackSelection: Boolean = false,
)
```

The contract with the UI is the capability set, not the engine identity: if `audioDelay` is false, the engine no-ops `setAudioDelay` and the UI hides the control. That is JellyPlay's rule, with ten flags instead of thirty. `PlaybackState` carries `isPlaying`, `positionMs`, `durationMs`, `bufferedMs`, `videoTrack`, `audioTracks`, `subtitleTracks`, `error`.

MIRA's existing `IPlayer` / `CS3IPlayer` / `PlayerView` become the Media3 implementation of this contract, not a parallel path.

**Library and watch history.**

```kotlin
interface LibraryStore {
    fun observe(): Flow<List<LibraryEntry>>
    suspend fun add(mediaId: MediaId)
    suspend fun remove(mediaId: MediaId)
    suspend fun setFavorite(mediaId: MediaId, favorite: Boolean)
}

interface ProgressStore {
    fun observeContinueWatching(limit: Int): Flow<List<ProgressState>>
    fun observe(mediaId: MediaId): Flow<ProgressState?>
    suspend fun record(state: ProgressState)
    suspend fun clear(mediaId: MediaId)
}
```

Two interfaces, not one, because progress is written on every 10 seconds of playback and library membership is written rarely; keeping them apart keeps the write path cheap and lets progress go to a different store later (a server, or an outbox).

**Local storage.**

```kotlin
interface KeyValueStore {
    fun <T> observe(key: SettingKey<T>): Flow<T>
    suspend fun <T> get(key: SettingKey<T>): T
    suspend fun <T> set(key: SettingKey<T>, value: T)
}
data class SettingKey<T>(val name: String, val default: T)
```

Room stays behind the repository implementations, not behind an interface of its own. Adding a `Database` interface over Room is the classic over-abstraction: nobody replaces SQLite, and the interface would just re-export DAOs.

**Extensions.**

```kotlin
interface ExtensionRuntime {
    val id: String
    fun installed(): Flow<List<InstalledExtension>>
    suspend fun install(source: ExtensionSource): Result<InstalledExtension>
    suspend fun uninstall(key: String): Result<Unit>
    suspend fun setEnabled(key: String, enabled: Boolean)
    fun host(): ExtensionHost
}

interface ExtensionHost {
    fun registerProvider(provider: ContentProvider)
    fun registerExtractor(extractor: Extractor)
    fun log(level: LogLevel, message: String)
}
```

`ApkExtensionRuntime` wraps today's `PluginManager` and `BasePlugin` (`registerMainAPI` becomes `host.registerProvider(MainApiContentProvider(api))`, `registerExtractorAPI` becomes `host.registerExtractor(...)`). `ManifestExtensionRuntime` would be the OpenStream-style one: fetch JSON, validate `apiVersion`, instantiate a built-in engine, register the resulting `ContentProvider`. Two runtimes, one host interface, and the store UI does not care which one produced an entry.

**Settings.** Settings are data, not a layer with behaviour. `KeyValueStore` plus a `SettingsRegistry` listing every key with its type, default and section is enough, and it is what makes a settings screen generated instead of hand-written. MIRA's current `com.mihon.common.preference.PreferenceStore` in `:shared` becomes the backend of `KeyValueStore`; nothing needs to move at once.

### 3. `:core:designsystem`

`com.mira.shared.theme` (Theme, Palette, Scheme, Font, DeviceTheme) plus `com.mira.shared.compose` (Button, Chip, Dialog, Layout, LazyList, Modifiers, Screen, TextField, colorpicker) already are a design system. What is missing:

- a single entry point (`MiraTheme { }` applied once in `:app`) so a screen cannot half-apply the palette;
- tokens separated from components, so a component file cannot hard-code a colour;
- one screenshot test per component, following the Now in Android pattern. This is the layer that makes the MIRA look work reviewable instead of a manual checklist.

The rule that matters for replaceability: features import components from the design system only. No feature declares a colour, a font or a spacing constant.

### 4. `:feature:*` and `:app`

Features are screens plus their ViewModels. They receive contracts by constructor, never an implementation type. `:app` is the only module that knows which implementation is bound to which interface, which is one Hilt module per layer:

```kotlin
@Module @InstallIn(SingletonComponent::class)
abstract class ContentModule {
    @Binds abstract fun providers(impl: MainApiProviderRepository): ContentProviderRegistry
}
```

Navigation lives in `:app` (one `Navigator` per shell, as Findroid does with phone and TV), not in features, so a feature does not know whether it is on a phone or a TV.

## How each layer gets replaced later

This is the test of the design: name the replacement, and check that only one module changes.

| Replace | Change only | Everything else keeps working because |
| --- | --- | --- |
| CloudStream plugins for declarative manifests | add `ManifestExtensionRuntime`, register it in the `:app` Hilt module | the host interface is unchanged |
| Media3 for mpv | add `MpvPlaybackEngine`, bind it in `PlaybackEngineFactory` | the UI branches on `EngineCapabilities`, not on the engine |
| TMDB for another metadata source | add a `MetadataSource` implementation | metadata is merged as `MetadataPatch` |
| Room for another store | change the `LibraryStore` / `ProgressStore` implementation | features only see `Flow` |
| The Mihon preference store | change the `KeyValueStore` backend | settings are `SettingKey` values |
| The design system | change `:core:designsystem` | features import components, not colours |
| Phone-only for phone plus TV | add a shell module in `:app` | features are form-factor agnostic |

If a change requires touching two layers, the seam is wrong. That is the review question for every future PR.

## What this costs MIRA in the near term

- About six new small modules and a `build-logic`. No new third-party dependency is required for any of it. Everything above is interfaces and moves.
- One unavoidable period where the same screen is reachable through both an old and a new path. That period should be one screen at a time, and each screen should be deleted from the old path as it moves, or the codebase ends up with both forever.
- A DI graph that is bigger and more explicit. That is the price of the seams, and it is paid once per layer.

## What this deliberately does not do

- No rewrite of `:library`. `MainAPI` and the 114 extractors stay, behind an adapter.
- No change to the extension ABI. Installed plugins keep working; that is a hard constraint, not a preference.
- No Kotlin Multiplatform expansion. `:library` and `:shared` are already multiplatform; the new `:core:model` and `:core:contract` should be multiplatform to match, and nothing else needs to be.
- No new player stack. Media3 remains the only engine until there is a concrete codec or container problem that Media3 cannot solve.
