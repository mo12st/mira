# MIRA Design Audit, stage 1

Build audited: `53136150` (the build in flight, mira-test-latest), branch `mira-sync`.
Method: reading the shipping code and the navigation graph, plus the five screenshots from his phone at 2:08-2:10.
Not covered here: anything that needs the app running. I have no Android SDK or emulator in my environment and CI only compiles, so every "looks right" claim in this document is a code claim, not a device claim. Section 8 lists what he should photograph to turn these into evidence.

---

## 1. What ships today, screen by screen

| Screen | Host | Renderer | Verdict |
|---|---|---|---|
| Home | `ui/home/HomeFragment` | MIRA (`MiraHome.kt`) | MIRA, broken at the data step, fix in this build |
| Library | `ui/library/LibraryFragment` | MIRA (`MiraLibrary.kt`) | MIRA, content area was unbounded, fix in this build |
| Downloads | `ui/download/DownloadFragment` | MIRA (`MiraDownloads.kt`) | MIRA, has the failure flag |
| You | `ui/mira/ProfileFragment` | MIRA (`MiraProfile.kt`) | MIRA |
| History | `ui/mira/HistoryFragment` | MIRA (`MiraHistory.kt`) | MIRA |
| Settings root | `ui/settings/SettingsFragment2` | MIRA (`MiraSettings2.kt`) | MIRA |
| Search / Discover | `ui/search/SearchFragment` | MIRA field plus stock results | mixed |
| Quick search | `ui/quicksearch/QuickSearchFragment` | stock | inherited |
| Content details | `ui/result/ResultFragment` | stock | inherited |
| Player | `ui/player/GeneratorPlayer` | stock | inherited |
| Settings detail screens | `SettingsGeneral2`, `SettingsPlayer2`, `SettingsProviders2`, `SettingsAccount2`, `SettingsUI2`, `SettingsUpdates2`, extensions, plugins, test | stock mihon preference renderer | inherited (MIRA rewrite written, parked on branch `settings-renderer`) |
| Source priority + source profile | `ui/player/source_priority/SourcePriorityDialog`, `SourceProfileSettingsDialog` | old XML views | inherited, teal screen in his shot 4 |
| Onboarding | `setup/SetupFragmentLanguage`, `Layout`, `Media`, `ProviderLanguage`, `Extensions` | stock | inherited |
| Account picker | `ui/account/AccountSelectActivity2` | stock activity | inherited |
| Subtitles, chromecast subtitles, webview, download child, download queue, monke | various | stock | inherited |

Count: 7 MIRA surfaces, 1 mixed, 14 inherited.

## 2. Component inventory

MIRA, reusable today: `MiraText`, `MiraPoster`, `MiraPosterTitle`, `MiraSectionHeader`, `MiraProgressBar`, `MiraBottomBar`, the mark set (grid, rows, download, bookmark, chevrons) drawn from one 24 grid.

MIRA, local to one screen and should not be: the sort pill and view toggle in Library, the selection bar in Downloads, the stat tile in You, the settings row and the switch in Settings root. Four screens, four private copies of the same shapes.

Inherited and visible: the whole mihon preference row and switch (every settings detail screen), every stock Material button and dialog in the player and the setup flow, the stock result page.

## 3. Contradictions, with evidence

1. Two design token sets are live at the same time. `MiraColors`/`MiraSpace`/`MiraType` (MiraTheme.kt) and `MiraToken`/`MiraScale`/`MiraTypeTokens` (MiraTokens.kt). They overlap and disagree in places. Per file usage: MiraLibrary 6 uses of set A and 10 of set B, MiraDownloads 6 and 6, MiraProfile 9 and 4, MiraComponents 5 and 3. A third set exists on the parked branch for the shared settings renderer. Three systems, one product.
2. Rows are drawn three ways: the MIRA settings row, the mihon preference row, and the old XML rows in the player dialogs. His shot 4 is the third one.
3. The library title is English on an Arabic screen ("My library"), the discover subtitle and field placeholder are English ("Search titles and sources"), the search screen shows "Clear" and "Recent searches" in English. 103 MIRA strings exist in the default file, 91 in Egyptian Arabic, 56 in the generic Arabic file.
4. Provider names still reach the screen where he asked for none: the discover chips read OVA, AnimeMovie, Anim, All, which are source names, not genres. The rule "do not split content by source" was applied to Home bands and search cards, not to the search chips.
5. The loading state has no timeout and no failure path of its own on Home: a pending load and a dead load look identical, which is exactly how he read it as a broken app.
6. Empty and error states exist on Library, Downloads and You, but not on Home or Search. Search has no no-results state of its own.
7. The search field's placeholder does not fit its field and collides with the bottom edge in his shot 2, so a text field is drawing outside its own bounds.
8. Motion: none implemented. No page transitions, no content entrance, no press feedback beyond the platform ripple, and no reduced-motion respect.

## 4. Tokens, concretely

Set A: colours Obsidian, Graphite, Crimson, Red, Ivory, Muted, Line; spacing Screen/RailGap/Block/Bottom; type Screen/Hero/Section/RowTitle/PosterTitle/Body/Meta/Button.
Set B: colours bgCanvas, bgSunken, bgSurface, bgSurface2, bgAccent, textPrimary/Secondary/Tertiary/OnIvory, borderSubtle/Strong/Focus, interactivePrimary/Pressed, signal; spacing s1..s6 plus ScreenMargin; type Label/List/Caption.
Where they disagree: Set A has no pressed or focus states at all, Set B has no display sizes. Neither is complete, which is why screens borrow from both.

## 5. Navigation, and every legacy route as a decision

Graph: one `mobile_navigation.xml`. Bottom bar: Home, Search, Library, You.

| Legacy route | Decision | Cost |
|---|---|---|
| Source priority dialog + source profile dialog | remove from every route, rewrite later only if the feature is wanted | small to remove (2 call sites), medium to rewrite (2 XML dialogs to Compose) |
| Settings detail screens (9) | rewrite the one shared renderer, already written, parked on `settings-renderer` | small, one file set, needs its own build and his eyes |
| Content details (`ResultFragment`) | rewrite | large, the biggest single screen: backdrop, metadata, actions, episodes, similar |
| Player (`GeneratorPlayer`) | skin the controls only, keep the engine | medium |
| Onboarding (5 setup screens) | rewrite onto the MIRA intro already present | medium |
| Account picker activity | rewrite as a MIRA sheet | small |
| Quick search | fold into the MIRA search, delete the separate screen | small |
| Subtitles, chromecast subtitles, webview, download child, queue, test, monke | leave as-is, restyle only if he uses them | small each |

## 6. States

| Screen | Loading | Empty | Error |
|---|---|---|---|
| Home | skeleton shimmer, no timeout (fixed this build) | none | error state exists but only for a provider failure, not for an empty page |
| Library | shimmer | yes, with the find-something action | yes |
| Downloads | no | yes | per-row failure flag |
| You | no | tiles read zero, rail hides | no |
| Search | none | recent searches only | none |
| Details | stock | stock | stock |

## 7. Localization

Arabic is the default experience and it is not complete. 12 MIRA strings are missing from Egyptian Arabic and 47 from the generic Arabic file. The three most visible leaks are the library title, the search subtitle and the search placeholder.

## 8. What to photograph, so this becomes evidence

1. Home after the fix, cold start, first frame and again after ten seconds. If it is still skeletons, that tells me the provider itself returns nothing, which is a different fix.
2. Settings root in the new build, top and bottom, so I can see whether the row labels still clip.
3. Settings, then one detail screen (downloads), to confirm the stock rows he called "still the same".
4. Library with more than one saved title, top of the page, so I can see whether content starts under the tabs.
5. Search with the keyboard open, so I can see the field and the chips.
6. The player's source priority screen, if it opens from where he found it, so I can name the route to remove.

## 9. What this audit says to do first

The single highest-value change is not a screen: it is collapsing the three token sets into one and building the shared row, switch, chip, field and sheet on top of it. That removes contradictions 1, 2 and 7 at once, and it is the prerequisite for every remaining screen. Everything else in section 3 is then a small, verifiable change per screen instead of a redesign.

## 10. Known limitations, recorded rather than worked around

**A provider can hand us its own error text as a title.** One history record on the emulator is named "Login Diperlukan", which is the provider's Indonesian login wall, parsed as the title of a search result. History stores what the provider returned, and at save time the app has only the provider's word that the string is a name. There is no reliable way to tell an error string from a real title, so no rule tries to: a guess would blank real titles too. What the app does instead is handle the case it can be sure of. A blank title is stored blank (`ResultViewModel2`, the bookmark write), and the history screen shows `بدون عنوان` for it while the row still opens (`HistoryFragment`). A title that arrives as an error string is a known limitation, not a defect with a hidden fix. Catching it would need a rule at the provider boundary, and that rule is the product's call, not a heuristic to invent.

## 11. The Extensions toggle, and what it can honestly switch

Concept page 29 asks for one thing the app does not have: each repository has one toggle. Stock CloudStream has no per-repository switch at all. What it shows as "disabled" is the provider author marking a plugin down (`PROVIDER_STATUS_DOWN`), which is not the user's choice and must not be repurposed as one. So the toggle is new state, and this is where it has to live for it to mean anything.

**What the toggle owns.** A set of repository URLs the user has turned off, stored as one key in the app's own preferences (`MIRA_DISABLED_REPOS`), next to the other MIRA settings. Default empty, so an existing install changes nothing on update.

**Why a repository is knowable for an installed plugin.** Installed plugins are files under `filesDir/<ONLINE_PLUGINS_FOLDER>/<sanitized repositoryUrl>/<plugin>.cs3` (`PluginManager.getPluginPath`). The repository a plugin came from is therefore already on disk in its path: `getPluginSanitizedFileName(repositoryUrl)` names the folder. A disabled repository's installed plugins are the ones whose `filePath` contains that folder, so the toggle can act on real files rather than on a guess about which site belongs where.

**What "off" means, in order of what a person expects.**
1. The repository's sites do not appear as sources anywhere the app asks a provider for content: Home, Search, Discover, Library lookups. This is the visible half and the reason the toggle exists.
2. Its plugins stop being offered for update and stop being installed by "install all".
3. Nothing is deleted. Turning the toggle back on restores the sites without a re-download.

**What it must not do.** It must not uninstall, must not touch the plugin files, and must not be conflated with the provider's own down status: a site the author marked down stays down whatever the toggle says, and the screen should not claim otherwise.

**Where the filter belongs.** One place, at the point the app turns installed plugin files into providers, not scattered across screens. If it is applied in more than one place the app will disagree with itself about which sources exist, which is the failure mode this whole stage is trying to remove.

**The screen itself.** Header with the title and the add action in it, no floating button over the list. One row per repository: name, how many of its sites are installed, one switch. The note at the bottom is the plainest text on the screen and carries the warning in a person's words: sites come from the repositories you add, add only the ones you trust. No legend row, no progress bar: both are stock shapes that report bookkeeping the screen does not need, and the progress bar is broken in the stock layout anyway. The repository page and the plugin pages that share these components follow the same rules.
