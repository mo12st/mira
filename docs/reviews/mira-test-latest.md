# Review note: mira-test-latest

This build: spacing sweep, on top of the library, Home and type work already in the tag.

## What changed

Every `padding(...)`, `spacedBy(...)` and `PaddingValues(...)` in the MIRA screens now reads
`MiraScale` instead of a literal. 12 files, 146 call sites: MiraLibrary 29, HomeLayouts 33,
MiraDiscover 22, MiraSettings 15, MiraDownloads 14, MiraSetupLanguage 10, MiraProfile 7,
MiraSetupMedia 7, MiraSyncDialog 4, MiraComponents 3, MiraHistory 1, MiraSettings2 1.

Off-scale values were rounded onto the scale rather than left as exceptions:

| was | is | token |
| --- | --- | --- |
| 3 | 4 | s1 |
| 6, 7, 9 | 8 | s2 |
| 10 | 12 | s3 |
| 14 | 16 | s4 |
| 18 | 16 | s4 |
| 20 | 24 | s5 |

4, 8, 12, 16, 24, 32 and 48 mapped to s1 to s7 directly. Values outside those calls (shapes,
sizes, widths, offsets) were not touched.

## Why

The scale existed and eleven files ignored it. Screen margins already read `MiraSpace.Screen`
(24dp), so the page edges were consistent; what was inconsistent was everything inside: card
padding, row gaps and insets were literals at 3, 6, 7, 9, 10, 14, 18 and 20. That is why two
screens with the same intent did not breathe the same way.

## Threading

None. This is layout only: no coroutine, no dispatcher, no state write.

## Not verified

Nothing here has been seen running. Every changed value is within 4dp of what it replaced, but 146
sites is a lot of small movement, and a dense screen (Discover, Library, the settings rows) is where
a 2dp change can push a row into a wrap. That is the thing to look at on the device.

## Open, carried from the previous note

The 36sp page header, the open guard under a real double tap, the library with the legacy controls
gone, and a saved title opening with no sync API.
