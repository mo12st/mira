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
            "cls": attr("class"),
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
            "cls": attr("class"),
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


def go_search(query):
    """Search is the only route that reaches a named source without knowing where it sits."""
    width, height = screen_size()
    nodes = dump()
    search = find([n for n in nodes if n["cy"] >= height * 0.8], "بحث", "search")
    if search is not None:
        tap(search["cx"], search["cy"])
        time.sleep(4)
    nodes = dump()
    # The query field, by what it is, not by where it happens to sit: the first node above the
    # fold is a header on this screen, and tapping that typed into nothing.
    field = next((n for n in nodes if "EditText" in n["cls"]), None)
    if field is None:
        field = next((n for n in nodes if n["cy"] < height * 0.35 and n["clickable"]), None)
    if field is None:
        SAID.append("search: no field on the screen")
        shot("no-search-field")
        return False
    tap(field["cx"], field["cy"])
    time.sleep(2)
    adb("shell", "input", "text", query)
    time.sleep(2)
    adb("shell", "input", "keyevent", "66")
    time.sleep(15)
    return True


def open_a_stream():
    """Search, open a result, pick a source on the details page, play.

    The results screen has no per-source header to aim at, so the route is the ordinary one a
    person takes: a card, then the source list the details page shows, then play.
    """
    width, height = screen_size()
    go_search("avatar")
    shot("results")
    nodes = dump()
    # A category chip ("مسلسلات", "أفلام", "Live") is not a result: it was tapped first and left
    # the walk on the search screen for all four frames.
    chips = ("أفلام", "مسلسلات", "أنيمي", "الكل", "live", "others", "الرئيسية", "بحث", "مكتبتي",
             "أنت", "اكتشف")
    # The chips sit above the grid, and "Documentary" is a chip that reads like a title, so a
    # length test alone picked it and the walk never left the search screen. Only the lower part
    # of the screen holds results, and a real result carries a year.
    cards = [n for n in nodes
             if n["cy"] > height * 0.45
             and len(bare(n["text"]).strip()) > 6
             and bare(n["text"]).strip().lower() not in chips
             and not re.search(r"من المصادر|sources", bare(n["text"]))]
    dated = [n for n in cards if re.search(r"\(\d{4}\)", bare(n["text"]))]
    if not (dated or cards):
        SAID.append("results: no card to open")
        return False
    card = (dated or cards)[0]
    SAID.append("opening result: %s" % bare(card["text"])[:60])
    tap(card["cx"], card["cy"])
    time.sleep(10)
    shot("details")

    nodes = dump()
    # The details page lists the sources that have this title; the first one is a real source.
    # The page's own actions (share, my list, download) sit high; the sources and episodes are
    # below them. Tapping an action would leave the app for a share sheet.
    # The play control is not a source row. With it in this list, the walk pressed play at the
    # "streams" step and then pressed again on whatever the player showed, so the frame that
    # should have shown the player showed the details page it had gone back to.
    actions = ("مشاركة", "تحميل", "my list", "share", "download", "رجوع", "back",
               "شغّل", "شغل", "تشغيل", "play", "شاهد", "watch")
    # A synopsis is prose, not a row: it sits in the same band as the sources and was tapped as
    # one after the details page moved the plot above the controls.
    rows = [n for n in nodes if height * 0.45 < n["cy"] < height * 0.95
            and 2 < len(bare(n["text"]).strip()) < 60
            and bare(n["text"]).strip().lower() not in actions]
    if not rows:
        SAID.append("details: nothing listed")
        return False
    tap(rows[0]["cx"], rows[0]["cy"])
    time.sleep(8)
    shot("streams")

    nodes = dump()
    # The page's own control says "شغّل", with a shadda. Without it here the walk tapped whatever
    # else was in the band and never pressed play at all.
    play = find(nodes, "play", "تشغيل", "شغّل", "شغل", "شاهد", "watch", "hd")
    if play is not None:
        tap(play["cx"], play["cy"])
    else:
        rows = [n for n in nodes if height * 0.2 < n["cy"] < height * 0.95
                and len(bare(n["text"]).strip()) > 2]
        if rows:
            tap(rows[0]["cx"], rows[0]["cy"])
    time.sleep(14)
    shot("player")
    where, marks = player_evidence()
    SAID.append("focused window after play: %s" % where)
    SAID.append("decoder lines: %s" % marks)
    print("focus:", where)
    return True


def check_legacy_failure_surface():
    """The old page's failure surface must never sit behind the MIRA controls.

    The walk has just been through a real error path: the stream did not resolve. Come back to
    the details page and read the tree. "Retry connection..." and its open-in-browser button are
    the old page's, and the MIRA page owns this screen.
    """
    for _ in range(3):
        nodes = dump()
        if any(bare(n["text"]).strip() in ("شغّل", "قائمتي") for n in nodes):
            break
        adb("shell", "input", "keyevent", "4")
        time.sleep(3)
    nodes = dump()
    legacy = [bare(n["text"]) for n in nodes
              if "Retry connection" in bare(n["text"])
              or "Open In Browser" in bare(n["text"])
              or "فتح في المتصفح" in bare(n["text"])]
    controls = [bare(n["text"]).strip() for n in nodes
                if bare(n["text"]).strip() in ("شغّل", "قائمتي")]
    shot("details-no-legacy-failure")
    SAID.append("legacy failure surface: nodes=%s controls=%s" % (legacy, controls))
    return not legacy


NO_POSTER = ("مفيش صورة", "لا توجد صورة", "No poster")


def find_no_poster_title():
    """Photograph the details page of a title whose provider returns no poster.

    The card now says so instead of showing an empty surface, so the label is the signal: open
    the result cards in turn and photograph the first page that carries it.
    """
    for index in range(5):
        if not open_first_card(index):
            break
        nodes = dump()
        texts = [bare(n["text"]).strip() for n in nodes]
        if any(t in NO_POSTER for t in texts):
            shot("details-no-poster")
            SAID.append("no poster title: %s" % texts[:6])
            return True
        adb("shell", "input", "keyevent", "4")
        time.sleep(3)
    SAID.append("no poster: none of the first five results came back without a poster")
    return False


def open_first_card(index=0):
    """Search, then open a result card. The rule is the stream route's: a card is not a chip."""
    width, height = screen_size()
    go_search("avatar")
    chips = ("أفلام", "مسلسلات", "أنيمي", "الكل", "live", "others", "الرئيسية", "بحث", "مكتبتي",
             "أنت", "اكتشف", "Documentary")
    # The grid fills after the query returns, and a dump taken too early shows the chips alone.
    # That is what made this step report "no card to save" on a screen that had cards.
    nodes, picked = [], []
    for _ in range(4):
        nodes = dump()
        cards = [n for n in nodes
                 if n["cy"] > height * 0.18
                 and "EditText" not in n["cls"]
                 and len(bare(n["text"]).strip()) > 6
                 and bare(n["text"]).strip().lower() not in chips
                 and not re.search(r"من المصادر|sources", bare(n["text"]))]
        dated = [n for n in cards if re.search(r"\(\d{4}\)", bare(n["text"]))]
        picked = dated or cards
        if len(picked) > index:
            break
        time.sleep(4)
    if len(picked) <= index:
        SAID.append("library: no card to save, screen said %s"
                    % [bare(n["text"]) for n in nodes if n["text"].strip()][:10])
        return False
    tap(picked[index]["cx"], picked[index]["cy"])
    time.sleep(10)
    return True


def dismiss_webview():
    """A provider's WebView can land on top of the details page and take the taps.

    It has no business swallowing the page's controls, but until that is fixed in the app the walk
    has to clear it: back until the tree no longer carries a WebView or its retry chrome.
    """
    for _ in range(3):
        nodes = dump()
        raw = ui_xml()
        covered = ("WebView" in raw
                   or any(w in bare(n["text"]) for n in nodes
                          for w in ("Retry connection", "Open In Browser", "إعادة")))
        if not covered:
            return True
        adb("shell", "input", "keyevent", "4")
        time.sleep(2)
    return False


def back_to_the_bar():
    """The bottom bar is what carries مكتبتي; the details page does not have one."""
    height = screen_size()[1]
    for _ in range(4):
        nodes = dump()
        if any(n["cy"] >= height * 0.8 and bare(n["text"]).strip() in
               ("الرئيسية", "بحث", "مكتبتي", "أنت") for n in nodes):
            return True
        adb("shell", "input", "keyevent", "4")
        time.sleep(2)
    return False


def save_a_title_and_open_library():
    """Save one real title through the app, then photograph the library with its toggles on it.

    An empty library has no view toggles, so the icon set cannot be judged from it: the sweep
    needs a library that actually holds something.
    """
    width, height = screen_size()
    if not back_to_the_bar():
        SAID.append("library: no bottom bar to start from")
        return False

    # A provider overlay can take the back presses one screen too far, so this retries from the
    # bar with a fresh card instead of assuming the first details page survives. It also stops
    # pressing back the moment قائمتي is on screen.
    save = None
    for attempt in range(3):
        if attempt > 0:
            if not back_to_the_bar():
                break
            if not open_first_card(attempt % 2):
                break
        elif not open_first_card():
            break
        waited = 0
        for _ in range(5):
            nodes = dump()
            texts = [bare(n["text"]).strip() for n in nodes]
            save = find(nodes, "قائمتي", "my list", "أضف")
            # The control is on screen before the page has its title; tapping then saves nothing,
            # which is what the last run did (the library still read "nothing saved yet").
            titled = any(len(t) > 8 and t != "مفيش صورة" and "·" not in t and t not in
                         ("Retry connection", "Open In Browser") for t in texts)
            if save is not None:
                if titled:
                    break
                # The page's own title is not always exposed in the tree, so a control that is
                # there after a few seconds is taken as ready rather than never pressed.
                waited = waited + 1
                if waited >= 3:
                    break
            save = None
            covered = ("WebView" in ui_xml()
                       or any(w in bare(n["text"]) for n in nodes
                              for w in ("Retry connection", "Open In Browser", "إعادة")))
            SAID.append("library: attempt %d, covered=%s" % (attempt + 1, covered))
            if covered:
                adb("shell", "input", "keyevent", "4")
                time.sleep(2)
            else:
                time.sleep(3)
        if save is not None:
            break
    if save is None:
        SAID.append("library: no save control on the details page")
        return False
    tap(save["cx"], save["cy"])
    time.sleep(4)
    shot("saved")

    if not back_to_the_bar():
        SAID.append("library: never got back to a screen with the bottom bar")
        return False
    nodes = dump()
    tab = find([n for n in nodes if n["cy"] >= height * 0.8], "مكتبتي", "library")
    if tab is None:
        SAID.append("library: no library tab in the bar")
        return False
    tap(tab["cx"], tab["cy"])
    time.sleep(6)
    shot("library")
    nodes = dump()
    SAID.append("library says: %s" % [bare(n["text"]) for n in nodes if n["text"].strip()][:14])
    return True


# Only the You screen carries these. "Accounts" is no marker: the Settings page
# has an Accounts row too, and that is how a Settings screen got photographed as
# the You screen once already.
YOU_ROWS = ("سجل المشاهدة", "الملف الشخصي")


def on_you_root(nodes):
    texts = [bare(n["text"]).strip() for n in nodes]
    return any(t in YOU_ROWS for t in texts)


def dismiss_key_offer(nodes):
    """A fresh start can come up on the keys offer before anything else."""
    for n in nodes:
        if bare(n["text"]).strip() in ("مش دلوقتي", "Not now"):
            tap(n["cx"], n["cy"])
            time.sleep(2)
            return True
    return False


def press_you():
    """Press the You tab from whatever tab screen is on show."""
    height = screen_size()[1]
    nodes = dump()
    you = find([n for n in nodes if n["cy"] >= height * 0.8], "أنت", "you")
    if you is None:
        SAID.append("you: no You tab in the bar")
        return False
    tap(you["cx"], you["cy"])
    time.sleep(6)
    return True


def open_you_tab():
    """Two frames: the page the You tab restores, then the You root after a clean start.

    The first one is the tab-bar case: a page inside the You tab must show أنت as the
    selected tab, not whichever tab was marked before. The second is the You screen
    itself, which carries the drawn row chevrons.
    """
    if not press_you():
        return False
    nodes = dump()
    if not on_you_root(nodes):
        shot("you-restored")
        SAID.append("you-restored says: %s"
                    % [bare(n["text"]) for n in nodes if n["text"].strip()][:10])

    # A cold start clears the tab stacks, so the tab opens on its root.
    adb("shell", "am", "force-stop", "com.mira.app")
    time.sleep(2)
    adb("shell", "am", "start", "-n", "com.mira.app/com.lagradost.cloudstream3.MainActivity")
    time.sleep(10)
    height = screen_size()[1]
    you = None
    for _ in range(14):
        nodes = dump()
        dismiss_key_offer(nodes)
        you = find([n for n in nodes if n["cy"] >= height * 0.8], "أنت", "you")
        if you is not None:
            break
        time.sleep(5)
    if you is None:
        SAID.append("you: no You tab in the bar after a restart, screen says: %s"
                    % [bare(n["text"]) for n in nodes if n["text"].strip()][:8])
        return False
    tap(you["cx"], you["cy"])
    time.sleep(6)
    nodes = dump()
    for _ in range(4):
        if on_you_root(nodes):
            break
        SAID.append("you tab restored another page: %s"
                    % [bare(n["text"]) for n in nodes if n["text"].strip()][:6])
        adb("shell", "input", "keyevent", "4")
        time.sleep(3)
        nodes = dump()
    if not on_you_root(nodes):
        SAID.append("you: never reached the You root, no frame taken")
        return False
    shot("you")
    SAID.append("you says: %s" % [bare(n["text"]) for n in nodes if n["text"].strip()][:14])
    return True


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

    open_a_stream()
    try:
        check_legacy_failure_surface()
    except Exception as exc:
        SAID.append("legacy surface check failed: %r" % (exc,))
    runCatchingLibrary = True
    if runCatchingLibrary:
        try:
            save_a_title_and_open_library()
        except Exception as exc:  # the sweep is a report, not a reason to lose the walk
            SAID.append("library step failed: %r" % (exc,))
    # The You tab lives in the bottom bar, so it can only be pressed from a tab
    # screen. The library step leaves the walk there.
    try:
        open_you_tab()
    except Exception as exc:
        SAID.append("you step failed: %r" % (exc,))
    (OUT / "playback.txt").write_text("\n".join(SAID) + "\n")


if __name__ == "__main__":
    main()
