#!/usr/bin/env python3
"""Drives the installed app by what is actually on screen, and keeps a screenshot of every step.

Text matching, not coordinates: the emulator changes resolution between runs, so a tap at a fixed
point lands somewhere else every time.
"""
import re, subprocess, sys, time, pathlib

OUT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "shots")
OUT.mkdir(parents=True, exist_ok=True)
STEP = [0]

def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True)

def ui_xml():
    """The window tree as it is right now.

    uiautomator refuses to dump a window it does not consider idle, and when it refuses it leaves
    the previous file on the device, so the next read describes an earlier screen: that is how a
    dump of the language setup ended up filed next to a frame of the library. Delete the file
    first, check the dump actually happened, and retry, so a stale tree is never written next to
    a frame.
    """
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
            "cx": (int(b.group(1)) + int(b.group(3))) // 2,
            "cy": (int(b.group(2)) + int(b.group(4))) // 2,
        })
    return nodes

def tap(x, y):
    subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)], capture_output=True)

def shot(name):
    STEP[0] += 1
    png = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout
    (OUT / ("%02d-%s.png" % (STEP[0], name))).write_bytes(png)
    # The dump is taken right after the frame, so the two describe the same moment. An empty
    # file means the dump failed: it is left empty on purpose instead of holding an older tree.
    (OUT / ("%02d-%s-ui.xml" % (STEP[0], name))).write_text(ui_xml())

def ime_shown():
    out = subprocess.run(["adb", "shell", "dumpsys", "input_method"],
                         capture_output=True, text=True).stdout or ""
    return "mInputShown=true" in out


def hide_ime():
    """A keyboard over the button a step wants to tap swallows the tap: the language step's
    filter field opened one over Next, and the walk sat there for ten rounds tapping keys."""
    if ime_shown():
        adb("shell", "input", "keyevent", "4")
        time.sleep(1)


def screen_size():
    out = subprocess.run(["adb", "shell", "wm", "size"], capture_output=True, text=True).stdout
    m = re.search(r"(\d+)x(\d+)", out)
    return (int(m.group(1)), int(m.group(2))) if m else (320, 640)


def bare(text):
    """The text without the bidi embedding marks Android wraps around it: the tab labels come back
    as \u2066Home\u2069, which is not the word "home" to a comparison."""
    return "".join(c for c in text if c not in "\u2066\u2067\u2068\u2069\u202a\u202b\u202c")


OVERLAY_MARKERS = ("not affiliated with the cloudstream", "support allforu",
                   "monthly support goal", "premium streaming plugins")
OVERLAYS = []


def foreign_overlay(nodes):
    """A window a source posted over the app is not part of the app, and it covers the bar the
    walk is looking for. It is not a step of the walk either, so it is photographed, named in the
    artifact, and closed before the walk carries on."""
    for n in nodes:
        t = bare(n["text"]).strip().lower()
        if any(m in t for m in OVERLAY_MARKERS):
            return n
    return None


def dismiss_foreign_overlay(nodes):
    marker = foreign_overlay(nodes)
    if marker is None:
        return nodes
    said = bare(marker["text"]).strip()
    print("foreign overlay on screen:", said[:70])
    OVERLAYS.append(said[:200])
    shot("foreign-overlay")
    close = next((n for n in nodes if bare(n["text"]).strip() in ("\u2715", "x", "X")), None)
    if close is None:
        close = next((n for n in nodes if n["cy"] < 120 and n["cx"] < 100), None)
    if close is not None:
        tap(close["cx"], close["cy"])
        time.sleep(2)
        return dump()
    return nodes


def find_tab(nodes, label, height):
    """A tab label is the exact word, sitting in the bar at the bottom. Anything else that
    contains the word (the search hint, a section title) is not the tab."""
    want = bare(label).strip().lower()
    for n in nodes:
        if bare(n["text"]).strip().lower() == want and n["cy"] >= height * 0.8:
            return n
    return None


def find(nodes, *texts):
    for n in nodes:
        for t in texts:
            if n["text"] and t in n["text"]:
                return n
    return None

def main():
    subprocess.run(["adb", "shell", "am", "start", "-W", "-n",
                    "com.mira.app/com.lagradost.cloudstream3.ui.account.AccountSelectActivity2"],
                   capture_output=True)
    time.sleep(8)
    shot("launch")
    # The first run installs its providers in the background for about half a minute, and while it
    # runs the app is busy and a source can be showing its own page. Walking into that photographs
    # an install in progress, not the app: wait for the run to report that it is done.
    for _ in range(40):
        log = subprocess.run(["adb", "shell", "logcat", "-d", "-s", "MiraBootstrap"],
                             capture_output=True, text=True).stdout or ""
        if "installed" in log and "providers," in log:
            break
        time.sleep(3)
    time.sleep(3)
    for _ in range(10):
        hide_ime()
        nxt = find(dump(), "ابدأ", "اللي بعده", "تخطي الإعداد", "Next", "Skip", "Done", "تم",
                   "متابعة", "Continue")
        if nxt is None:
            break
        tap(nxt["cx"], nxt["cy"])
        time.sleep(4)
        shot("setup")
    # Settings, so the extensions list and the repository MIRA seeds are on the record. The row
    # lives behind the You tab, and the walk usually arrives here on a screen without it.
    width0, height0 = screen_size()
    nodes = dump()
    you = find_tab(nodes, "أنت", height0) or find_tab(nodes, "you", height0)
    if you is not None and find(nodes, "الإعدادات", "Settings") is None:
        tap(you["cx"], you["cy"])
        time.sleep(3)
        nodes = dump()
    settings = find(nodes, "Settings", "الإعدادات")
    if settings is not None:
        tap(settings["cx"], settings["cy"])
        time.sleep(5)
        shot("settings")
        nodes = dump()
        ext = find(nodes, "Extensions", "الإضافات")
        if ext is not None:
            tap(ext["cx"], ext["cy"])
            time.sleep(6)
            shot("extensions")
            nodes = dump()
            repo = find(nodes, "MegaRepo", "Mega")
            if repo is not None:
                tap(repo["cx"], repo["cy"])
                time.sleep(8)
                shot("repository")

    width, height = screen_size()

    # Home with no source chosen is an empty state, and a picture of an empty state proves
    # nothing. If the app is offering to pick one, pick the first real source it lists.
    home_tab = find_tab(dump(), "الرئيسية", height) or find_tab(dump(), "home", height)
    if home_tab is not None:
        tap(home_tab["cx"], home_tab["cy"])
        time.sleep(3)
    nodes = dump()
    pick = find(nodes, "اختيار مصدر", "إضافة مصدر", "Add a source", "Choose a source")
    if pick is not None:
        tap(pick["cx"], pick["cy"])
        time.sleep(4)
        shot("source-list")
        nodes = dump()
        rows = [n for n in nodes
                if height * 0.2 < n["cy"] < height * 0.85
                and len(bare(n["text"]).strip()) > 2]
        if rows:
            tap(rows[0]["cx"], rows[0]["cy"])
            time.sleep(10)
            shot("home-with-source")

    # The settings detour ends inside the extensions list, not on a screen with the tab bar, and
    # every tab after it was filed as missing for that reason: the bar was not on the screen at
    # all. Come back out before looking for it.
    for _ in range(4):
        nodes = dump()
        if any(n["cy"] >= height * 0.8 and bare(n["text"]).strip() in
               ("الرئيسية", "بحث", "مكتبتي", "أنت", "Home", "Search", "Library", "You")
               for n in nodes):
            break
        adb("shell", "input", "keyevent", "4")
        time.sleep(2)

    # The library tab is labelled "مكتبتي" (my library), not "المكتبة": the walk looked for the
    # wrong word and never found the tab it was photographing.
    for tab, arabic in (("home", "الرئيسية"), ("search", "بحث"), ("library", "مكتبتي"),
                        ("you", "أنت")):
        nodes = dismiss_foreign_overlay(dump())
        n = find_tab(nodes, tab, height) or find_tab(nodes, arabic, height)
        if n is None and tab == "library":
            n = find_tab(nodes, "المكتبة", height)
        if n is None:
            # Nothing to tap: photograph where the walk actually is, and say what was on screen,
            # so a stuck run explains itself instead of leaving a gap in the frames.
            seen = [x["text"] for x in nodes if x["text"].strip()][:12]
            print("tab", tab, "not found, screen says:", seen)
            shot("no-" + tab)
            continue
        tap(n["cx"], n["cy"])
        time.sleep(5)
        shot(tab)
        if tab == "search":
            # A query, so the walk photographs results and not only the empty screen.
            nodes = dump()
            field = next((x for x in nodes if x["cy"] < height * 0.35), None)
            if field is not None:
                tap(field["cx"], field["cy"])
                time.sleep(2)
                subprocess.run(["adb", "shell", "input", "text", "avatar"],
                               capture_output=True)
                time.sleep(2)
                subprocess.run(["adb", "shell", "input", "keyevent", "66"],
                               capture_output=True)
                time.sleep(12)
                shot("search-results")
        # The screen's own title, so the file name says what was actually on screen.
        for node in dump():
            if node["cy"] < height * 0.2 and len(node["text"]) > 2:
                print("tab", tab, "->", node["text"])
                break

    # What the sources themselves did, when the build records it (the audit build does).
    audit = subprocess.run(["adb", "shell", "logcat", "-d", "-s", "MiraUiAudit"],
                           capture_output=True, text=True).stdout or ""
    (OUT / "ui-audit.txt").write_text(audit)
    (OUT / "foreign-overlay.txt").write_text("\n".join(OVERLAYS) or "none\n")

if __name__ == "__main__":
    main()
