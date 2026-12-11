#!/bin/sh
# Walks the installed MIRA build and keeps what it draws. Every step is one line: the emulator
# runner hands each line to sh separately, so loops and functions must live in this file.
set -x
OUT="${1:-shots}"
NETWORK="${2:-on}"
mkdir -p "$OUT"
# A device that came up in safe mode draws none of the app's own surface, so a frame taken on it
# means nothing. Leave safe mode first, and stop the run loudly if it will not leave.
safe_mode() {
  A=$(adb shell getprop ro.boot.safeboot | tr -d '\r')
  B=$(adb shell getprop persist.sys.safemode | tr -d '\r')
  if [ "$A" = "1" ] || [ "$B" = "1" ]; then echo 1; else echo 0; fi
}
SM=$(safe_mode)
echo "safe mode at start: $SM" > "$OUT/safe-mode.txt"
if [ "$SM" = "1" ]; then
  adb shell setprop persist.sys.safemode 0 >> "$OUT/safe-mode.txt" 2>&1 || true
  adb reboot >> "$OUT/safe-mode.txt" 2>&1 || true
  adb wait-for-device >> "$OUT/safe-mode.txt" 2>&1 || true
  i=0
  while [ "$i" -lt 60 ]; do
    B=$(adb shell getprop sys.boot_completed | tr -d '\r')
    [ "$B" = "1" ] && break
    i=$((i + 1)); sleep 5
  done
  sleep 20
  SM=$(safe_mode)
  echo "safe mode after reboot: $SM" >> "$OUT/safe-mode.txt"
fi
if [ "$SM" = "1" ]; then
  echo "device is in safe mode; the app cannot be framed" >&2
  exit 1
fi
adb install -r "$OUT/app.apk" > "$OUT/install.txt" 2>&1
# A walk with the network cut is the control: same build, same taps, and no provider can be reached,
# so a hang that needs a provider request cannot happen.
if [ "$NETWORK" = "off" ]; then
  adb shell svc wifi disable > "$OUT/network.txt" 2>&1 || true
  adb shell svc data disable >> "$OUT/network.txt" 2>&1 || true
  adb shell settings put global airplane_mode_on 1 >> "$OUT/network.txt" 2>&1 || true
  adb shell am broadcast -a android.intent.action.AIRPLANE_MODE --ez state true >> "$OUT/network.txt" 2>&1 || true
fi
echo "network $NETWORK" >> "$OUT/network.txt"
# The buffers wrap: on a long walk the app's own first lines are pushed out before the dump at the
# end, and a guard that logs once at launch then looks like it never logged. Keep the stream.
adb logcat -v time > "$OUT/logcat-live.txt" 2>&1 &
LOGCAT_PID=$!
# The emulator comes up at a different size run to run, so every tap is computed from what it is.
# Every frame set says whether a TMDB key was on the device, so a keyless run is never read as the
# design. The key itself is never printed, only whether one is stored.
# With a deadline, and to a file rather than through a pipe: this call sat for twenty minutes on
# one walk and the run never got past it, so the answer now comes from a file that is either there
# or is not.
timeout 25 adb shell run-as com.mivo.app sh -c 'cat /data/data/com.mivo.app/shared_prefs/*.xml' > "$OUT/prefs.xml" 2>/dev/null || true
if grep -q 'mira_key_tmdb' "$OUT/prefs.xml" 2>/dev/null; then
  echo "tmdb key present on device: yes" > "$OUT/tmdb-key.txt"
else
  echo "tmdb key present on device: no" > "$OUT/tmdb-key.txt"
fi
adb shell wm size > "$OUT/screen.txt" 2>&1
SIZE=$(adb shell wm size | tr -d '\r' | sed 's/.*: //')
W=$(echo "$SIZE" | cut -dx -f1)
H=$(echo "$SIZE" | cut -dx -f2)
echo "screen $W x $H" >> "$OUT/screen.txt"
BTN_X=$(( W / 2 )); BTN_Y=$(( H * 78 / 100 ))
TAB_Y=$(( H - 60 ))
# Pre-grant what the app asks for at first run, so the walk does not stop on a system dialog.
for p in POST_NOTIFICATIONS READ_EXTERNAL_STORAGE WRITE_EXTERNAL_STORAGE ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION READ_MEDIA_VIDEO READ_MEDIA_IMAGES; do adb shell pm grant com.mivo.app android.permission.$p; done
adb shell pm grant com.mivo.app android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell pm list packages | grep mira > "$OUT/packages.txt" || true
# The launcher proof: the app's own icon, in the drawer, in place next to its neighbours. Taken
# before the app is opened, so nothing of ours is in front of the launcher.
adb shell input keyevent KEYCODE_HOME > /dev/null 2>&1 || true
sleep 3
adb shell input swipe $(( W / 2 )) $(( H * 85 / 100 )) $(( W / 2 )) $(( H / 3 )) 300 > /dev/null 2>&1 || true
sleep 5
adb exec-out screencap -p > "$OUT/00-drawer.png" 2>/dev/null || true
adb exec-out uiautomator dump /sdcard/drawer.xml > /dev/null 2>&1; adb pull /sdcard/drawer.xml "$OUT/00-drawer-ui.xml" > /dev/null 2>&1 || true
adb shell input keyevent KEYCODE_HOME > /dev/null 2>&1 || true
sleep 2
adb shell am start -W -n com.mivo.app/com.lagradost.cloudstream3.ui.account.AccountSelectActivity2 > "$OUT/launch.txt" 2>&1
sleep 12
adb shell dumpsys window | grep -E 'mCurrentFocus' >> "$OUT/launch.txt" || true
adb logcat -d -t 400 > "$OUT/logcat-launch.txt" || true
adb logcat -d -s MiraWindowGuard:V > "$OUT/guard-launch.txt" || true
adb exec-out screencap -p > "$OUT/01-launch.png"
adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' > "$OUT/01-focus.txt"
adb exec-out uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/01-ui.xml" || true
# The first dump is also the safe-mode check: if the words are on the screen, the frame is junk.
if grep -q 'Safe mode on' "$OUT/01-ui.xml" 2>/dev/null; then
  echo "device is in safe mode; the app cannot be framed" >&2
  exit 1
fi
# If the app is not in front, ask the launcher for it instead of tapping a home screen.
if ! adb shell dumpsys window | grep -q 'com.mivo.app'; then adb shell monkey -p com.mivo.app -c android.intent.category.LAUNCHER 1 > "$OUT/monkey.txt" 2>&1; sleep 10; fi
adb exec-out screencap -p > "$OUT/02-after-launch.png"
# One frame per run when MIRA_FRAME is set: cold start, straight to the screen that is owed, one
# photograph, stop. No Back, no drawer, no recovery: three runs in a row lost the app to a Back or
# a swipe and framed the launcher instead.
if [ -n "${MIRA_FRAME:-}" ]; then
  python3 scripts/emulator-frame.py "$OUT" "$MIRA_FRAME" || true
  # When the app stops answering, the stack that was running lives in /data/anr, which needs root.
# Pull the traces before the buffers are read, so the walk keeps the stack and not only the symptom.
adb root > "$OUT/anr-root.txt" 2>&1 || true
sleep 3
adb shell ls -l /data/anr >> "$OUT/anr-root.txt" 2>&1 || true
mkdir -p "$OUT/anr"
for f in $(adb shell ls /data/anr 2>/dev/null | tr -d '\r'); do adb pull "/data/anr/$f" "$OUT/anr/$f" >> "$OUT/anr-root.txt" 2>&1 || true; done
adb shell dumpsys activity processes > "$OUT/processes.txt" 2>&1 || true
adb logcat -d > "$OUT/logcat.txt" || true
  adb logcat -b crash -d > "$OUT/logcat-crash.txt" || true
  exit 0
fi
# The walk itself is scripts/emulator-walk.py: it taps what the screen actually says. Blind taps
# at a fixed height only ever hit the intro's empty space, so the app sat on the wordmark for the
# whole run and none of the screens behind it were ever photographed.
python3 scripts/emulator-walk.py "$OUT" || true
# When the app stops answering, the stack that was running lives in /data/anr, which needs root.
# Pull the traces before the buffers are read, so the walk keeps the stack and not only the symptom.
adb root > "$OUT/anr-root.txt" 2>&1 || true
sleep 3
adb shell ls -l /data/anr >> "$OUT/anr-root.txt" 2>&1 || true
mkdir -p "$OUT/anr"
for f in $(adb shell ls /data/anr 2>/dev/null | tr -d '\r'); do adb pull "/data/anr/$f" "$OUT/anr/$f" >> "$OUT/anr-root.txt" 2>&1 || true; done
adb shell dumpsys activity processes > "$OUT/processes.txt" 2>&1 || true
adb logcat -d > "$OUT/logcat.txt" || true
adb logcat -b crash -d > "$OUT/logcat-crash.txt" || true
adb logcat -b events -d -v time > "$OUT/logcat-events.txt" || true
# The first-run install logs its own lines, and a tail of the whole buffer loses them: read the
# tag on its own so the count and the timing survive whatever else the app logged.
adb logcat -d -s MiraBootstrap > "$OUT/bootstrap.txt" || true
adb logcat -d -s MiraWindowGuard:V > "$OUT/guard.txt" || true
kill $LOGCAT_PID 2>/dev/null || true
