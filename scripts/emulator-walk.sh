#!/bin/sh
# Walks the installed MIRA build and keeps what it draws. Every step is one line: the emulator
# runner hands each line to sh separately, so loops and functions must live in this file.
set -x
OUT="${1:-shots}"
mkdir -p "$OUT"
# The first run's own lines are what the report is made of, and the walk that follows logs enough
# to push them out of the default buffer: one run came back with an empty bootstrap log and looked
# like a first run that never happened. Ask for a bigger buffer before anything is logged.
adb logcat -G 16M > "$OUT/logcat-size.txt" 2>&1 || true
adb install -r "$OUT/app.apk" > "$OUT/install.txt" 2>&1
# The emulator comes up at a different size run to run, so every tap is computed from what it is.
adb shell wm size > "$OUT/screen.txt" 2>&1
SIZE=$(adb shell wm size | tr -d '\r' | sed 's/.*: //')
W=$(echo "$SIZE" | cut -dx -f1)
H=$(echo "$SIZE" | cut -dx -f2)
echo "screen $W x $H" >> "$OUT/screen.txt"
BTN_X=$(( W / 2 )); BTN_Y=$(( H * 78 / 100 ))
TAB_Y=$(( H - 60 ))
# Pre-grant what the app asks for at first run, so the walk does not stop on a system dialog.
for p in POST_NOTIFICATIONS READ_EXTERNAL_STORAGE WRITE_EXTERNAL_STORAGE ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION READ_MEDIA_VIDEO READ_MEDIA_IMAGES; do adb shell pm grant com.mira.app android.permission.$p; done
adb shell pm grant com.mira.app android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell pm list packages | grep mira > "$OUT/packages.txt" || true
adb shell am start -W -n com.mira.app/com.lagradost.cloudstream3.ui.account.AccountSelectActivity2 > "$OUT/launch.txt" 2>&1
sleep 12
adb shell dumpsys window | grep -E 'mCurrentFocus' >> "$OUT/launch.txt" || true
adb logcat -d -t 400 > "$OUT/logcat-launch.txt" || true
adb exec-out screencap -p > "$OUT/01-launch.png"
adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' > "$OUT/01-focus.txt"
adb exec-out uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/01-ui.xml" || true
# If the app is not in front, ask the launcher for it instead of tapping a home screen.
if ! adb shell dumpsys window | grep -q 'com.mira.app'; then adb shell monkey -p com.mira.app -c android.intent.category.LAUNCHER 1 > "$OUT/monkey.txt" 2>&1; sleep 10; fi
adb exec-out screencap -p > "$OUT/02-after-launch.png"
# The walk itself is scripts/emulator-walk.py: it taps what the screen actually says. Blind taps
# at a fixed height only ever hit the intro's empty space, so the app sat on the wordmark for the
# whole run and none of the screens behind it were ever photographed.
python3 scripts/emulator-walk.py "$OUT" || true
# The activity global now refuses a source, and some sources that read it are live TV and M3U
# providers. This opens one of those and lands on the player, so "playback still works" is a frame
# and not a hope.
python3 scripts/playback.py "$OUT" || true
# The extensions screen, with the cap already full: does an update-all action exist, and what does
# it do when there is no room.
python3 scripts/extensions.py "$OUT" || true

# The four screens that are built but have never been seen: Downloads, Watch history, the Keys
# page and the sync dialog. One frame each, no build behind them.
python3 scripts/screens.py "$OUT" || true
adb logcat -d -t 800 > "$OUT/logcat.txt" || true
# The first-run install logs its own lines, and a tail of the whole buffer loses them: read the
# tag on its own so the count and the timing survive whatever else the app logged.
adb logcat -d -s MiraBootstrap > "$OUT/bootstrap.txt" || true
# The plugin loader names every plugin it refuses (the ones carrying the ad vendor's announcer),
# and a tail of the whole buffer loses those lines, so read that tag on its own too.
adb logcat -d -s PluginManager > "$OUT/plugins.txt" || true
# The same list, from the app's own files, because the log buffer rolls: this is the copy that
# cannot be evicted by the walk's own noise.
adb shell run-as com.mira.app cat files/refused-plugins.txt > "$OUT/refused-plugins.txt" 2>&1 || true
adb shell run-as com.mira.app ls files/Extensions > "$OUT/installed-plugins.txt" 2>&1 || true
# On disk versus actually loaded. A plugin that is on disk and never loaded is a source the app
# silently dropped, which is what the app-context load may be doing.
adb shell run-as com.mira.app sh -c "find files/Extensions -name '*.cs3' | wc -l" > "$OUT/on-disk.txt" 2>&1 || true
adb logcat -d -s PluginManager | grep -c "Loaded plugin" > "$OUT/loaded-count.txt" 2>&1 || true
adb logcat -d -s PluginManager | grep "Failed to load" > "$OUT/load-failures.txt" 2>&1 || true
echo "installed files: $(adb shell run-as com.mira.app ls files/Extensions 2>/dev/null | wc -l)" >> "$OUT/installed-plugins.txt"
