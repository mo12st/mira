#!/usr/bin/env python3
"""One frame per run: cold start, drive straight to the screen that is owed, photograph it, stop.

The long walk lost the app three runs in a row to a Back or a swipe, and every loss cost a whole
build-and-walk cycle. Nothing here presses Back, opens the app drawer, or tries to recover: if the
screen is not there, the run says so and keeps the frame it got, so a launcher frame can never be
mistaken for the app.

Usage: emulator-frame.py OUT cast|error
"""
import os, re, subprocess, sys, time, pathlib

OUT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "shots")
MODE = (sys.argv[2] if len(sys.argv) > 2 else "cast").strip().lower()
OUT.mkdir(parents=True, exist_ok=True)
STEP = [0]
APP = "com.mivo.app"
LAUNCH = APP + "/com.lagradost.cloudstream3.ui.account.AccountSelectActivity2"
CAST_LABEL = "طاقم العمل"


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True)


def focus():
    out = adb("shell", "dumpsys", "window").stdout or ""
    m = re.search(r"mCurrentFocus=(\S+[^\n]*)", out)
    return (m.group(1).strip() if m else "unknown")


def app_in_front():
    return APP in focus()


def ui_xml():
    for _ in range(4):
        adb("shell", "rm", "-f", "/sdcard/ui.xml")
        r = adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        if "dumped" in ((r.stdout or "") + (r.stderr or "")).lower():
            raw = adb("shell", "cat", "/sdcard/ui.xml").stdout or ""
            if raw.lstrip().startswith("<?xml"):
                return raw
        time.sleep(1.5)
    return ""


def dump():
    nodes = []
    for m in re.finditer(r"<node[^>]*>", ui_xml()):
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
            "clickable": attr("clickable") == "true",
            "area": (int(b.group(3)) - int(b.group(1))) * (int(b.group(4)) - int(b.group(2))),
        })
    return nodes


def tap(x, y):
    adb("shell", "input", "tap", str(x), str(y))


def find(nodes, *texts):
    for n in nodes:
        for t in texts:
            if n["text"] and t in n["text"]:
                return n
    return None


def shot(name):
    STEP[0] += 1
    png = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout
    stem = "%02d-%s" % (STEP[0], name)
    (OUT / (stem + ".png")).write_bytes(png)
    (OUT / (stem + "-ui.xml")).write_text(ui_xml())
    (OUT / (stem + "-focus.txt")).write_text(focus() + "\n")
    print("frame", stem, "focus:", focus())


def screen_size():
    m = re.search(r"(\d+)x(\d+)", adb("shell", "wm", "size").stdout or "")
    return (int(m.group(1)), int(m.group(2))) if m else (320, 640)


def main():
    width, height = screen_size()
    adb("shell", "am", "start", "-W", "-n", LAUNCH)
    time.sleep(10)
    # First run walks its own setup screens; tap the one control each screen offers and nothing
    # else, so no step here can leave the app.
    for _ in range(10):
        nxt = find(dump(), "ابدأ", "اللي بعده", "تخطي الإعداد", "Next", "Skip", "Done", "تم",
                   "متابعة", "Continue")
        if nxt is None:
            break
        tap(nxt["cx"], nxt["cy"])
        time.sleep(4)
    # One dialog can sit over Home, and it is the only thing this script ever dismisses.
    dialog = find(dump(), "Maybe Later", "Maybe later", "Not now", "لا شكرا", "لاحقا")
    if dialog is not None:
        tap(dialog["cx"], dialog["cy"])
        time.sleep(3)
    if not app_in_front():
        print("the app is not in front before the frame:", focus())
    shot("home")

    if MODE == "error":
        adb("shell", "svc", "wifi", "disable")
        adb("shell", "svc", "data", "disable")
        time.sleep(3)

    if MODE == "search":
        # Home's first shelf is games and puzzles, so a card there has no cast to show. A search for
        # a named film lands on a title that carries it, and the search tab is one tap from Home:
        # no Back, nothing to recover from.
        tab = None
        nodes = dump()
        for label in ("بحث", "Search"):
            tab = next((n for n in nodes
                        if n["text"].strip() == label and n["cy"] >= height * 0.8), None)
            if tab is not None:
                break
        if tab is None:
            print("no search tab on the page")
            shot("no-search-tab")
            return
        tap(tab["cx"], tab["cy"])
        time.sleep(5)
        field = next((n for n in dump() if n["cy"] < height * 0.35), None)
        if field is None:
            print("no search field on the page")
            shot("no-search-field")
            return
        tap(field["cx"], field["cy"])
        time.sleep(2)
        subprocess.run(["adb", "shell", "input", "text", "avatar"], capture_output=True)
        time.sleep(2)
        subprocess.run(["adb", "shell", "input", "keyevent", "66"], capture_output=True)
        time.sleep(12)
        results = [n for n in dump()
                   if n["clickable"] and n["area"] > 8000
                   and height * 0.15 < n["cy"] < height * 0.88]
        if not results:
            print("no result to open")
            shot("no-result")
            return
        # Tap the result by its own title, not the top-most box: the top box on that page is the
        # search field's container, and tapping it left the walk on the wrong tab.
        titled = [n for n in results if n["text"].strip()]
        first = next((n for n in titled if "avatar" in n["text"].lower()),
                     titled[0] if titled else None)
        if first is None:
            print("no titled result to open")
            shot("no-result")
            return
        print("opening the result at", first["cx"], first["cy"], "text", first["text"][:60])
        tap(first["cx"], first["cy"])
        time.sleep(12)
        page = dump()
        print("cast row present:", find(page, CAST_LABEL) is not None)
        shot("cast-search")
        print("focus at the end:", focus())
        return

    if MODE == "probe":
        # Which plugin files are on the device, and what the filter refused. The advert came back on
        # a build that carries the filter, so the files themselves are the evidence, not a guess at
        # which repository served it.
        time.sleep(15)
        for label, cmd in (
            ("files", ["shell", "run-as", APP, "ls", "-lR", "files"]),
            ("refused", ["shell", "run-as", APP, "cat", "files/refused-plugins.txt"]),
        ):
            out = adb(*cmd)
            (OUT / ("probe-" + label + ".txt")).write_text(
                ((out.stdout or "") + (out.stderr or ""))[:200000])
        jars = (adb("shell", "run-as", APP, "find", "files", "-name", "*.jar").stdout or "").split()
        jars += (adb("shell", "run-as", APP, "find", "files", "-name", "*.cs3").stdout or "").split()
        (OUT / "probe-jars.txt").write_text("\n".join(jars))
        for index, jar in enumerate(jars[:12]):
            blob = subprocess.run(["adb", "exec-out", "run-as", APP, "cat", jar],
                                  capture_output=True).stdout
            name = re.sub(r"[^A-Za-z0-9_.-]", "_", jar.split("/")[-1])
            (OUT / ("probe-%02d-%s" % (index, name))).write_bytes(blob)
            print("pulled", jar, len(blob), "bytes")
        shot("probe")
        return

    if MODE == "probe2":
        # The refused list proves the filter runs (AllOtt is on it), yet the advert still appeared, so
        # the plugin that posts it is one that got installed. Ask the device which installed file
        # carries the vendor's markers, instead of pulling two hundred files to find it.
        time.sleep(15)
        report = []
        for label, cmd in (
            ("count", "find files -name *.cs3 | wc -l"),
            ("allforu", "grep -rl allforu files | head -30"),
            ("announcer", "grep -rl Announcer files | head -30"),
            ("goal", "grep -rl goal.pages.dev files | head -30"),
            ("discord", "grep -rl Join\ Discord files | head -30"),
        ):
            out = adb("shell", "run-as", APP, "sh", "-c", cmd)
            report.append("== " + label + " ($ " + cmd + ")\n" +
                          ((out.stdout or "") + (out.stderr or "")))
        (OUT / "probe2-report.txt").write_text("\n".join(report))
        hits = []
        for line in (OUT / "probe2-report.txt").read_text().splitlines():
            if line.startswith("files/") and line.endswith(".cs3"):
                hits.append(line)
        for index, jar in enumerate(hits[:6]):
            blob = subprocess.run(["adb", "exec-out", "run-as", APP, "cat", jar],
                                  capture_output=True).stdout
            name = re.sub(r"[^A-Za-z0-9_.-]", "_", jar.split("/")[-1])
            (OUT / ("hit-%02d-%s" % (index, name))).write_bytes(blob)
            print("pulled", jar, len(blob), "bytes")
        shot("probe2")
        return

    if MODE == "probe3":
        # Same question as probe2, but printed to the run log instead of an artifact (which carries a
        # 90 MB APK), and with the grep form tested before it is trusted.
        time.sleep(15)
        for cmd in (
            "echo xallforux | grep allforu",
            "grep -r -l allforu files",
            "find files -name *.cs3 -exec grep -l allforu {} +",
            "find files -maxdepth 2 -type d",
        ):
            out = adb("shell", "run-as", APP, "sh", "-c", cmd)
            print("PROBE3 $", cmd)
            print("PROBE3 >", ((out.stdout or "") + (out.stderr or ""))[:4000])
        shot("probe3")
        return

    if MODE == "probe4":
        # The dialog's own footer named the repository it came from: the raghav repo. Only two
        # plugins were installed from it, and neither is on the refused list, so the filter's
        # Announcer test does not see whatever they do. Pull both and read them.
        time.sleep(15)
        out = adb("shell", "run-as", APP, "sh", "-c",
                  "find files/Extensions -path *raghav* -name *.cs3")
        listing = ((out.stdout or "") + (out.stderr or ""))
        print("PROBE4 listing:", listing[:2000])
        paths = [p for p in listing.split() if p.endswith(".cs3")]
        for index, jar in enumerate(paths[:6]):
            blob = subprocess.run(["adb", "exec-out", "run-as", APP, "cat", jar],
                                  capture_output=True).stdout
            name = re.sub(r"[^A-Za-z0-9_.-]", "_", jar.split("/")[-1])
            (OUT / ("suspect-%02d-%s" % (index, name))).write_bytes(blob)
            print("pulled", jar, len(blob), "bytes")
        shot("probe4")
        return

    if MODE == "sources":
        # The parent asked for the app's own source count rather than arithmetic on the refused list.
        # The count lives on the sources screen, so walk to it by label and photograph the header.
        tab = None
        nodes = dump()
        for label in ("أنت", "You"):
            tab = next((n for n in nodes
                        if n["text"].strip() == label and n["cy"] >= height * 0.8), None)
            if tab is not None:
                break
        if tab is None:
            print("no You tab on the page")
            shot("no-you-tab")
            return
        tap(tab["cx"], tab["cy"])
        time.sleep(5)
        page = dump()
        print("you screen texts:", [n["text"] for n in page if n["text"]][:25])
        row = None
        for want in ("الإضافات", "المصادر", "الاضافات", "Extensions", "Providers", "Sources"):
            row = find(page, want)
            if row is not None:
                break
        if row is None:
            # The sources list lives behind Settings on this build, so open it rather than give up.
            settings = find(page, "الإعدادات", "Settings")
            if settings is not None:
                tap(settings["cx"], settings["cy"])
                time.sleep(6)
                page = dump()
                print("settings texts:", [n["text"] for n in page if n["text"]][:30])
                for want in ("الإضافات", "المصادر", "الاضافات", "Extensions", "Providers", "Sources"):
                    row = find(page, want)
                    if row is not None:
                        break
        if row is None:
            print("no sources row on the You screen or in settings")
            shot("no-sources-row")
            return
        print("opening", row["text"][:60])
        tap(row["cx"], row["cy"])
        time.sleep(8)
        print("sources screen texts:", [n["text"] for n in dump() if n["text"]][:25])
        shot("sources")
        return

    nodes = dump()
    cards = [n for n in nodes
             if n["clickable"] and n["area"] > 8000
             and height * 0.20 < n["cy"] < height * 0.88]
    if not cards:
        print("no card on the page, no frame to take")
        shot("no-card")
        return
    if MODE == "cast":
        # Cast lives on films and series, not on the puzzle games that share the same shelves: take
        # the top-most card, which is the first row of the trending shelf.
        card = min(cards, key=lambda n: n["cy"])
    else:
        card = max(cards, key=lambda n: n["area"])
    print("opening the biggest card at", card["cx"], card["cy"], "area", card["area"])
    tap(card["cx"], card["cy"])
    time.sleep(12)
    if MODE == "cast":
        page = dump()
        print("cast row present:", find(page, CAST_LABEL) is not None)
        shot("cast")
    else:
        shot("error")
        adb("shell", "svc", "wifi", "enable")
        adb("shell", "svc", "data", "enable")
    print("focus at the end:", focus())


main()
