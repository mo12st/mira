# MIRA

MIRA is a private media app for Android. It is a derived copy of CloudStream, which is licensed under the GNU General Public License v3.

By default the app ships with no video sources. Extensions are optional and are installed by the user.

## Origin and license

- Original project: https://github.com/recloudstream/cloudstream (CloudStream, GPL v3)
- This project: https://github.com/mo12st/mira

MIRA is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License version 3, as published by the Free Software Foundation, or (at your option) any later version. It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the [LICENSE](LICENSE) file for the full text.

The original copyright notices in the source files are kept. Changes made for MIRA are described below.

## Changes from CloudStream

- App name, application id (`com.mira.app`), and visible strings changed to MIRA, including Arabic translations.
- Resource and build references updated to the `com.mira.app` namespace. The shared module now uses the `com.mira.shared` package.
- MIRA colour palette applied to the theme (Obsidian, Graphite, Crimson, Vivid Red, Ruby, Ivory).
- Manrope (text) and Bricolage Grotesque (headings) fonts added and used in the styles.
- New MIRA logo for the launcher icon, round icon, TV icon and splash.
- Upstream in-app update checks disabled, so the app does not offer CloudStream updates.
- Settings and extension links point to this repository instead of the upstream project.

Screens still to be brought in line with the MIRA design (home, discovery, title details, video player, library, extensions store) are not finished yet.

## Planned

- Ratings from public sources (not implemented yet).

## Building

Requirements: JDK 17 and the Android SDK.

```
./gradlew assembleDebug
```

Create a `local.properties` file with `sdk.dir` pointing to your Android SDK. This file is not committed.

## Status

The full build and the test suite have not yet been run on the development machine because it did not have enough memory for the Gradle and Kotlin compile. Treat the build as unverified until it passes on a machine with enough memory.
