# 04 Implementation plan

Ordered so that each step only depends on steps above it, and so that stopping after any step leaves the app working and buildable. No step requires a new third-party dependency. No step changes the extension ABI.

Estimates assume one developer working in the existing repository, and they are estimates, not commitments. Nothing here has been built or run by me.

## Step 0: decisions before code

These are the things that change the plan, so they come first. Details and my recommendation are in the table at the end.

1. Where do new modules live in the namespace: `com.mira.core.*` for new modules, or continue inside `com.lagradost.cloudstream3.*`?
2. Does a second extension runtime (declarative manifests) get built, or does MIRA stay APK-plugins-only?
3. Is a second playback engine (mpv) in scope for the next year, or is Media3 final?
4. Does the Gradle build logic migration happen now, and can it be scheduled away from UI branches?
5. Does the licence screen move to a generated one (`aboutlibraries`), replacing the hand-kept `app/src/main/assets/licenses/`?

## Step 1: the first seam, one interface deep (smallest viable step)

**Goal:** prove the pattern on the layer that everything else depends on, with no behaviour change.

**Add:**
- `:core:model` (multiplatform, `commonMain` only): `MediaId`, `MediaRef`, `MediaKind`, `MediaDetails`, `Season`, `Episode`, `StreamSource`, `SubtitleTrack`, `SourceOrigin`.
- `:core:contract` (multiplatform): `ContentProvider`, `ContentProviderRegistry`, `Paged`, `HomeRow`.
- `:data:provider`: `MainApiContentProvider` wrapping one CloudStream `MainAPI` instance, `PluginContentProviderRegistry` reading the existing installed-plugin set through `APIHolder`.

**Change:** the home screen's list of providers reads from `ContentProviderRegistry` instead of reaching into `APIHolder` directly. Nothing else.

**Do not:** touch the player, the extension store, settings, or the theme.

**Files touched:** 3 new module build files, `settings.gradle.kts`, one ViewModel in `:app`, one Hilt module.

**Verify:** `./gradlew :app:assembleDebug` plus the existing unit tests; open the app, confirm the provider list and search results are identical; add one unit test that `PluginContentProviderRegistry.all()` returns the same count as the old path for a fixture set.

**Rollback:** delete the three modules and revert the ViewModel. Nothing else refers to them.

**Estimate:** 1 to 2 days.

## Step 2: settings behind a typed key store

**Depends on:** nothing.

**Add:** `SettingKey<T>`, `KeyValueStore` in `:core:contract`; `MihonKeyValueStore` in `:core:settings` over the existing `com.mihon.common.preference.PreferenceStore`; a `SettingsRegistry` listing the keys that already exist (the home layout picker, the weak-title filter, the player preferences).

**Change:** move the MIRA settings screen (`ui/mira/MiraSettings.kt`) onto the registry for the keys that exist, leaving the rest of CloudStream's `PreferenceFragment` untouched.

**Verify:** each migrated setting round-trips through a restart, and the old screen still opens.

**Estimate:** 2 to 3 days.

## Step 3: design system isolation

**Depends on:** nothing, but it conflicts with the `mira-look` branch, so schedule it with that in mind.

**Add:** `:core:designsystem` built from the current `com.mira.shared.theme` and `com.mira.shared.compose` files, with tokens split from components and one screenshot test per component.

**Change:** `ui/mira/*` imports only from `:core:designsystem`.

**Verify:** screenshot tests pass; the three home layouts look identical before and after (compare screenshots, do not trust the eye).

**Estimate:** 3 to 5 days, most of it screenshot test setup.

## Step 4: library and progress behind stores

**Depends on:** step 1 (needs `MediaId`).

**Add:** `LibraryStore` and `ProgressStore` in `:core:contract`; `RoomLibraryStore` and `RoomProgressStore` in `:data:library`, reading the existing CloudStream tables where they exist so no data is migrated.

**Change:** `ui/mira/MiraHistory.kt` and the continue-watching rail read through `ProgressStore`.

**Verify:** existing watch history still appears; a new playback writes progress and the rail updates; the old screens still work.

**Estimate:** 3 to 4 days.

## Step 5: metadata behind a source interface

**Depends on:** step 1.

**Add:** `MetadataSource`, `MetadataQuery`, `MetadataMatch`, `MetadataPatch`; `TmdbMetadataSource` wrapping the existing `TmdbProvider` / `CrossTmdbProvider`.

**Change:** details screens ask `MetadataSource` instead of calling the provider directly. One screen at a time.

**Verify:** details for three known titles render the same fields as before.

**Estimate:** 2 days.

## Step 6: playback contract

**Depends on:** steps 1 and 4 (progress writes on the same events).

**Add:** `PlaybackEngine`, `PlaybackEngineFactory`, `PlaybackRequest`, `EngineCapabilities`, `PlaybackState` in `:core:contract`; `Media3PlaybackEngine` in `:data:playback` wrapping the existing `CS3IPlayer` and `PlayerView`; a `CapabilityDefaults` object with the Media3 values.

**Change:** the player screen talks to `PlaybackEngine`. The UI checks capabilities for the controls it shows.

**Verify:** play, pause, seek, track switch, subtitle load, PiP, background audio, and a live stream; plus the existing player unit tests.

**Estimate:** 4 to 6 days. This is the step where a hidden Media3 assumption in the current player will surface; expect one or two of them.

## Step 7: extension host over the existing plugin runtime

**Depends on:** steps 1 and 6.

**Add:** `ExtensionRuntime`, `ExtensionHost`, `InstalledExtension`; `ApkExtensionRuntime` wrapping `PluginManager`, `Plugin.kt` and `BasePlugin` registration.

**Change:** the extension store (`ui/settings/extensions/`) lists, installs, enables and removes through `ExtensionRuntime`. The plugin ABI itself does not change.

**Verify:** install a real plugin, confirm its provider appears and plays; uninstall; update.

**Estimate:** 3 to 5 days, mostly because plugin install and update paths have edge cases (signature, version comparison, failed downloads).

## Step 8: declarative manifest runtime, if decision 2 is yes

**Depends on:** step 7 (the host interface must exist).

**Add:** `ManifestExtensionRuntime`, a manifest schema (inspired by OpenStream's `ExtensionManifest` and `ExtensionEngineType`), a repository index parser, and two or three built-in engines that MIRA can actually resolve today.

**Change:** the store shows both kinds of extension, with a source label.

**Verify:** add a repository URL, install a manifest extension, resolve a stream, and confirm the source label shows the extension key and version.

**Estimate:** 4 to 6 days, plus ongoing work per engine.

## Step 9: build logic and module conventions

**Depends on:** nothing, but it touches every `build.gradle.kts`, so it must not run in parallel with any other branch that edits Gradle files.

**Add:** `build-logic/convention` with the plugins MIRA actually needs (library, application, compose, room, hilt, feature). Convention plugins ported from Now in Android with the Apache header kept.

**Change:** each module's build file drops to a plugin id plus its own dependencies.

**Verify:** a clean build, and a diff of the resolved dependency graph before and after that shows no version changes.

**Estimate:** 2 to 4 days.

## Step 10: feature api/impl split, only when it pays

**Depends on:** step 9, and on having three or more feature modules.

Not before. The `api`/`impl` split doubles the module count and buys compile isolation, which is worth it at 24 modules and pure overhead at 4.

**Estimate:** 1 day per feature, mechanical.

## Order in one line

`1 (provider seam) -> 2 (settings) -> 3 (design system) -> 4 (library) -> 5 (metadata) -> 6 (playback) -> 7 (extensions) -> 8 (manifest runtime) -> 9 (build logic) -> 10 (feature split)`

Steps 2, 3 and 9 are independent of the rest and can be reordered around whatever the UI work is doing. Steps 4, 5, 6 and 7 all depend on step 1, and step 1 is deliberately the cheapest thing in the list.

## Risks and the decisions they need

| # | Risk | Why it needs your call | Options | My recommendation |
| --- | --- | --- | --- | --- |
| R1 | The CloudStream plugin ABI is load-bearing for every installed extension | Changing it breaks users' extensions, and no refactor is worth that | freeze it and adapt; or version it and support two ABIs | freeze it. The adapter costs a week; a break costs the extension ecosystem |
| R2 | Namespace for new modules | Your rule is no package rename, so this is a choice about where new code lives, not a rename | `com.mira.core.*` for new modules; or stay in `com.lagradost.cloudstream3.*` | new modules under `com.mira.*`, adapters stay in the old namespace. Nothing is renamed, and the boundary is visible in the import line |
| R3 | A second extension runtime means two trust models | Declarative manifests let a remote JSON document choose where streams resolve, which is a smaller but real security surface | plugins only; or plugins plus manifests | add manifests only if the store is a priority, and validate `apiVersion`, `https` endpoints and an allow-list of engine types |
| R4 | mpv as a second engine | It adds native libraries per ABI (roughly 10 to 20 MB), a GPL/LGPL question about the build, and a second codec path to maintain | Media3 only; or plan an engine slot and fill it later | build the contract now (step 6), decide the engine when a real file fails to play. The contract is cheap, the engine is not |
| R5 | Compose migration scope in a Views app | The player and library are Views today; the new screens are Compose | new screens in Compose only; or migrate old screens opportunistically | new screens in Compose, old screens when they are rewritten anyway. No migration project |
| R6 | Licence wording: `GPL-3.0-only` versus "or later" | Your README and `UPSTREAM.txt` say "version 3 or any later version". That is what makes GPL-2.0-or-later code (Kodi) usable at all. Relicensing to 3.0-only would block it | keep "or later"; or pin to 3.0-only | keep "or later". It costs nothing and preserves options |
| R7 | Parallel branches | The UI work on `mira-look` and any Gradle or theme refactor will conflict | sequence them; or freeze one | run steps 1, 4, 5, 6, 7 (no theme, no Gradle) while `mira-look` is active; schedule steps 3 and 9 after it merges |
| R8 | Test claims | I built nothing, so nothing here is verified by execution | n/a | treat every step's "verify" line as the acceptance test, and do not describe a step as done until it has been run |

## What I did not do

- I did not build any of the six projects. Cloning and reading is not building, and a Gradle file that looks consistent can still fail.
- I did not run MIRA's build either. The module and package facts in these documents come from the repository tree and the files I fetched.
- I did not audit transitive dependency licences for any project. `05-licensing.md` lists exactly what I checked.
