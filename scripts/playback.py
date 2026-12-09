#!/usr/bin/env python3
"""Opens a real stream on a source that reads the app's activity global, and lands on the player.

The activity global now refuses a source, and some of the sources that read it are live TV and M3U
providers that may have been reading it to start playback. So this step is not a browse: it opens
one of those sources, opens something from it, and photographs what the app actually shows.

Every step is by what the screen says, and each step leaves a frame plus its tree behind, so a
failure explains itself instead of leaving a gap.
"""
import re, subprocess, sys, time, pathlib

OUT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "shots")
OUT.mkdir(parents=True, exist_ok=True)
STEP = [0]
SAID = []


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True)


def ui_xml():
    for _ in range(4):
        adb("shell", "rm", "-f", "/sdcard/ui.xml")
        r = adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        said = ((r.stdout or "") + (r.stderr or "")).lower()
        if "dumped" in said:
            raw = adb("shell", "cat", "/sdcard/ui.xml").stdout or ""
            if raw.lstrip().startswith("<?xml"):
                return raw
        time.sleep(1.5)
    return ""


def dump():
    raw = ui_xml()
    nodes = []
    for m in re.finditer(r"<node[^>]*>", raw):
        t = m.group(0)

        def attr(name):
            a = re.search(name + r'="([^"]*)"', t)
            return a.group(1) if a else ""

        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', t)
        if not b:
            continue
        nodes.append({
            "text": attr("text"),
            "desc": attr("content-desc"),
            "clickable": attr("clickable") == "true",
            "cx": (int(b.group(1)) + int(b.group(3))) // 2,
            "cy": (int(b.group(2)) + int(b.group(4))) // 2,
        })
    return nodes


def bare(text):
    return "".join(c for c in text if c not in "\u2066\u2067\u2068\u2069\u202a\u202b\u202c")


def tap(x, y):
    subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)], capture_output=True)


def shot(name):
    STEP[0] += 1
    png = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout
    (OUT / ("p%02d-%s.png" % (STEP[0], name))).write_bytes(png)
    tree = ui_xml()
    (OUT / ("p%02d-%s-ui.xml" % (STEP[0], name))).write_text(tree)
    seen = [bare(n["text"]) for n in parse(tree) if n["text"].strip()][:14]
    print("frame", name, "says:", seen)
    SAID.append("%s: %s" % (name, seen))


def parse(raw):
    nodes = []
    for m in re.finditer(r"<node[^>]*>", raw):
        t = m.group(0)

        def attr(name):
            a = re.search(name + r'="([^"]*)"', t)
            return a.group(1) if a else ""

        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', t)
        if not b:
            continue
        nodes.append({
            "text": attr("text"),
            "desc": attr("content-desc"),
            "cx": (int(b.group(1)) + int(b.group(3))) // 2,
            "cy": (int(b.group(2)) + int(b.group(4))) // 2,
        })
    return nodes


def screen_size():
    out = adb("shell", "wm", "size").stdout
    m = re.search(r"(\d+)x(\d+)", out)
    return (int(m.group(1)), int(m.group(2))) if m else (320, 640)


def find(nodes, *words):
    for n in nodes:
        hay = (bare(n["text"]) + " " + n["desc"]).lower()
        for w in words:
            if w.lower() in hay:
                return n
    return None


def focus():
    out = adb("shell", "dumpsys", "window").stdout or ""
    m = re.search(r"mCurrentFocus=([^\n]+)", out)
    return m.group(1).strip() if m else "unknown"


def player_evidence():
    """What the device itself says about playback: the focused window and the decoder."""
    log = adb("shell", "logcat", "-d", "-t", "600").stdout or ""
    marks = [ln.strip() for ln in log.splitlines()
             if re.search(r"ExoPlayer|MediaCodec.*(configure|started)|AudioTrack|PlayerActivity|PlaybackException",
                          ln)]
    return focus(), marks[-8:]


def main():
    width, height = screen_size()
    nodes = dump()
    bar = ("الرئيسية", "بحث", "مكتبتي", "أنت", "Home", "Search", "Library", "You")
    for _ in range(4):
        if any(n["cy"] >= height * 0.8 and bare(n["text"]).strip() in bar for n in nodes):
            break
        adb("shell", "input", "keyevent", "4")
        time.sleep(2)
        nodes = dump()

    home = find([n for n in nodes if n["cy"] >= height * 0.8], "الرئيسية", "home")
    if home is not None:
        tap(home["cx"], home["cy"])
        time.sleep(4)
    shot("home")

    # The source that reads the activity the most, then a live/M3U one.
    for source in ("QuickPlay", "QuickIPTV", "LIVETV", "M3U"):
        nodes = dump()
        chip = find(nodes, source)
        if chip is None:
            SAID.append("source %s: not on the screen" % source)
            print("source", source, "not on the screen")
            continue
        tap(chip["cx"], chip["cy"])
        time.sleep(8)
        shot("source-" + source)

        # Something to open: a card in the content area, not the bar and not the header.
        nodes = dump()
        cards = [n for n in nodes
                 if height * 0.2 < n["cy"] < height * 0.8 and len(bare(n["text"]).strip()) > 2]
        if not cards:
            SAID.append("source %s: nothing to open" % source)
            print("source", source, "had nothing to open")
            continue
        tap(cards[0]["cx"], cards[0]["cy"])
        time.sleep(8)
        shot("detail-" + source)

        nodes = dump()
        play = find(nodes, "play", "تشغيل", "شاهد", "watch")
        if play is not None:
            tap(play["cx"], play["cy"])
            time.sleep(12)
        else:
            # A live list plays the item itself: tap the first row again.
            rows = [n for n in nodes if height * 0.2 < n["cy"] < height * 0.85
                    and len(bare(n["text"]).strip()) > 2]
            if rows:
                tap(rows[0]["cx"], rows[0]["cy"])
                time.sleep(12)
        shot("player-" + source)
        where, marks = player_evidence()
        SAID.append("source %s: focused window %s" % (source, where))
        SAID.append("source %s: decoder lines %s" % (source, marks))
        print("source", source, "focus:", where)

    (OUT / "playback.txt").write_text("\n".join(SAID) + "\n")


if __name__ == "__main__":
    main()
