# MIRA

MIRA is a movie and show app for Android. It is a fork of CloudStream, a free app licensed under the GNU General Public License v3 (GPL-3.0).

MIRA ships with no default extensions and no copyrighted video sources. Extensions are optional and you add them yourself.

## Origin and license

- Original project: https://github.com/recloudstream/cloudstream (CloudStream, GPL v3)
- This project: https://github.com/mo12st/mira

MIRA is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License version 3, as published by the Free Software Foundation, or (at your option) any later version. It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the [LICENSE](LICENSE) file for the full text.

The original copyright notices in the source files are kept. Changes made for MIRA are described below.

## Home layouts

MIRA has three home screen layouts:

- Spotlight (the default): one featured title, then rows of titles.
- Grid: titles in a grid.
- Shelves: titles on shelves.

To change it, open Settings, then Layout, then Home layout, and pick one.

## Extensions

Extensions add sites to the app. They are not included. Open Settings, then Extensions, to add a repository and install extensions.

## Building

Requirements: JDK 17 and the Android SDK.

Create a `local.properties` file in the project folder with `sdk.dir` set to the path of your Android SDK. This file is not committed.

Build the debug APK:

```
./gradlew :app:assemblePrereleaseDebug
```

The APK is written to `app/build/outputs/apk/prerelease/debug/`.

## GitHub build

The workflow in `.github/workflows/home_layouts_build.yml` builds the debug APK on every push to the `home-layouts` branch. It can also be started by hand. The APK is uploaded as the build artifact `home-layouts-debug-apk`.

## Changes from CloudStream

- The app is named MIRA, with the application id `com.mira.app`. The app name and the Arabic translation use MIRA.
- Resource and build references use the `com.mira.app` namespace. The shared module uses the `com.mira.shared` package. Other code package names are unchanged.
- The MIRA colour palette is defined and used in the home layouts.
- Manrope and Bricolage Grotesque fonts are added. Bricolage Grotesque is used for headings in the home layouts.
- New MIRA launcher icons and TV logo.
- Three home layouts (Spotlight, Grid, Shelves) with a picker in Settings.
- Upstream update checks are turned off, so the app does not offer CloudStream updates.
- Settings links point to this repository instead of the upstream project.

## Status

The build is checked by the GitHub workflow on each push to `home-layouts`. Until a run passes, treat the build as unverified.
