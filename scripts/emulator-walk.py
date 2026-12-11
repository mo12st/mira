#!/usr/bin/env python3
"""Drives the installed app by what is actually on screen, and keeps a screenshot of every step.

Text matching, not coordinates: the emulator changes resolution between runs, so a tap at a fixed
point lands somewhere else every time.
"""
import os, re, subprocess, sys, time, pathlib

OUT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "shots")
OUT.mkdir(parents=True, exist_ok=True)
STEP = [0]

def _run(args, text=True, timeout=180):
    """adb with a deadline. A hung emulator or a frozen app used to leave a walk sitting on one
    call for as long as the job allowed, and a job that never ends says nothing about what broke.
    Now the call that stopped answering is named and the walk ends."""
    try:
        return subprocess.run(["adb", *args], capture_output=True, text=text, timeout=timeout)
    except subprocess.TimeoutExpired:
        raise SystemExit("adb " + " ".join(args[:3]) + " did not answer in " + str(timeout) +
                         "s: the emulator or the app is stuck, and this walk stops here")

def adb(*args):
    return _run(list(args))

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
            # A card is a clickable view with an area; a section heading is not clickable at all,
            # so the area and the click flag are what tell a poster from a label.
            "clickable": attr("clickable") == "true",
            "area": (int(b.group(3)) - int(b.group(1))) * (int(b.group(4)) - int(b.group(2))),
        })
    return nodes

def tap(x, y):
    _run(["shell", "input", "tap", str(x), str(y)], text=False)

def shot(name):
    STEP[0] += 1
    png = _run(["exec-out", "screencap", "-p"], text=False).stdout
    (OUT / ("%02d-%s.png" % (STEP[0], name))).write_bytes(png)
    # The dump is taken right after the frame, so the two describe the same moment. An empty
    # file means the dump failed: it is left empty on purpose instead of holding an older tree.
    (OUT / ("%02d-%s-ui.xml" % (STEP[0], name))).write_text(ui_xml())

def ime_shown():
    out = _run(["shell", "dumpsys", "input_method"]).stdout or ""
    return "mInputShown=true" in out


def hide_ime():
    """A keyboard over the button a step wants to tap swallows the tap: the language step's
    filter field opened one over Next, and the walk sat there for ten rounds tapping keys."""
    if ime_shown():
        adb("shell", "input", "keyevent", "4")
        time.sleep(1)


def screen_size():
    out = _run(["shell", "wm", "size"]).stdout
    m = re.search(r"(\d+)x(\d+)", out)
    return (int(m.group(1)), int(m.group(2))) if m else (320, 640)


def find_tab(nodes, label, height):
    """A tab label is the exact word, sitting in the bar at the bottom. Anything else that
    contains the word (the search hint, a section title) is not the tab.

    On a 1080x2400 device the bar's nodes come back with bounds [0,0][0,0], so a position test
    finds nothing and the whole phone-size walk reported that the app had no tabs. When no node
    has usable bounds the exact label is taken wherever it is."""
    want = label.strip().lower()
    for n in nodes:
        if n["text"].strip().lower() == want and n["cy"] >= height * 0.8:
            return n
    # On a phone-size device the bar's nodes report bounds [0,0][0,0] while the rest of the screen
    # reports real ones, so a "nothing has bounds" test never fires. Fall back to the exact label
    # itself, taking the last match in the tree, which is the bar rather than a screen title.
    matches = [n for n in nodes if n["text"].strip().lower() == want]
    if matches:
        return max(matches, key=lambda n: n["cy"])
    return None


def find(nodes, *texts):
    for n in nodes:
        for t in texts:
            if n["text"] and t in n["text"]:
                return n
    return None

def app_in_front():
    out = _run(["shell", "dumpsys", "window"]).stdout or ""
    return re.search(r"mCurrentFocus=.*?com\.mivo\.app", out) is not None

def ensure_app():
    """The walk presses Back in a few places, and a Back from Home leaves the app entirely, so
    the next tap lands on the launcher and every frame after it is the home screen. Bring the app
    back before the next step reads the page, and check that it actually came back: one run asked
    once, waited eight seconds, gave up silently and framed the launcher for the rest of the walk.
    Two ways in, the activity by name and then the launcher intent, and a poll between them."""
    if app_in_front():
        return True
    print("the app is not in front, bringing it back")
    for attempt in range(3):
        # The account-select activity is the app's cold-start door, but a process that is already
        # alive does not always come back through it, and the logcat shows the process still
        # running while the launcher stayed in front for the rest of a run. MainActivity is the
        # activity that is actually on screen, so try that as well.
        for component in (
            "com.mivo.app/com.lagradost.cloudstream3.ui.account.AccountSelectActivity2",
            "com.mivo.app/com.lagradost.cloudstream3.MainActivity",
        ):
            adb("shell", "am", "start", "-W", "-n", component)
            for _ in range(5):
                time.sleep(2)
                if app_in_front():
                    return True
        adb("shell", "monkey", "-p", "com.mivo.app", "-c",
            "android.intent.category.LAUNCHER", "1")
        for _ in range(6):
            time.sleep(2)
            if app_in_front():
                return True
        print("attempt", attempt + 1, "did not bring the app back")
    return False


def open_search_field(height):
    """The app's own search field, opened, or None. A tap that leaves the app has found the
    launcher's search bar rather than ours: two runs typed their query into the Google app and
    framed Google's results as if they were the app's. Every candidate is checked for the app still
    being in front and the keyboard actually coming up before anything is typed."""
    ensure_app()
    nodes = dump()
    hints = ("دوّر", "ابحث", "بحث", "Search")
    cand = [x for x in nodes if any(w in x["text"] for w in hints)]
    if not cand:
        cand = [x for x in nodes if int(height * 0.08) <= x["cy"] <= int(height * 0.32)]
    for c in cand:
        tap(c["cx"], c["cy"])
        time.sleep(2)
        if not app_in_front():
            print("that tap left the app: not the search field")
            ensure_app()
            continue
        if ime_shown():
            return c
        adb("shell", "input", "keyevent", "4")
        time.sleep(2)
    return None


def dismiss_system_dialog():
    """A system dialog in front of the app makes every frame the dialog. Chrome came up in safe
    mode on a probe and put "All extensions were turned off due to a crash" over the whole walk,
    which then reported that the app had no tabs. Clear the ones we know, by their own button."""
    nodes = dump()
    for text in ("Ok", "OK", "Close app", "Wait", "حسناً"):
        node = find(nodes, text)
        if node is not None and any(
            marker in n["text"]
            for n in nodes
            for marker in ("Safe mode", "not responding", "keeps stopping", "crash")
        ):
            print("dismissing a system dialog with", text)
            tap(node["cx"], node["cy"])
            time.sleep(3)
            return True
    return False


def main():
    dismiss_system_dialog()
    adb("shell", "am", "start", "-W", "-n",
        "com.mivo.app/com.lagradost.cloudstream3.ui.account.AccountSelectActivity2")
    time.sleep(8)
    shot("launch")
    for _ in range(10):
        hide_ime()
        nxt = find(dump(), "ابدأ", "اللي بعده", "تخطي الإعداد", "Next", "Skip", "Done", "تم",
                   "متابعة", "Continue")
        if nxt is None:
            break
        tap(nxt["cx"], nxt["cy"])
        time.sleep(4)
        shot("setup")
    # A plugin's own dialog ("Support My Work", "Maybe Later") can sit over the app right after
    # setup and swallow every tap that follows. Dismiss it before the walk goes anywhere.
    for _ in range(3):
        nodes = dump()
        later = find(nodes, "Maybe Later", "Maybe later", "Not now", "لا شكرا", "لاحقا", "تخطي")
        if later is None:
            break
        tap(later["cx"], later["cy"])
        time.sleep(3)

    width, height = screen_size()
    for tab, arabic in (("home", "الرئيسية"), ("search", "بحث"), ("library", "مكتبتي"),
                        ("you", "أنت")):
        nodes = dump()
        n = find_tab(nodes, tab, height) or find_tab(nodes, arabic, height)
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
        if tab == "home":
            # The chips row: several short labels sharing one height, above the content. A tap
            # anywhere else on this screen opens a title, which is what the first attempt did.
            nodes = dump()
            rows = {}
            for node in nodes:
                t = node["text"].strip()
                if 0 < len(t) <= 16 and height * 0.30 < node["cy"] < height * 0.80:
                    rows.setdefault(round(node["cy"] / 12), []).append(node)
            # A category chip is the one the frame has to show selected, so prefer it by name.
            categories = ("أفلام", "مسلسلات", "أنمي", "بث مباشر")
            chip = next((n for n in nodes if n["text"].strip() in categories), None)
            if chip is None:
                # The chip row sits under the hero, so it can start below the fold.
                for _ in range(3):
                    adb("shell", "input", "swipe", str(width // 2), str(int(height * 0.75)),
                        str(width // 2), str(int(height * 0.40)), "300")
                    time.sleep(2)
                    nodes = dump()
                    chip = next((n for n in nodes if n["text"].strip() in categories), None)
                    if chip is not None:
                        break
            if chip is None:
                for key in sorted(rows):
                    group = rows[key]
                    if len(group) >= 3:
                        chip = group[1]
                        break
            if chip is not None:
                print("chip tapped:", chip["text"])
                tap(chip["cx"], chip["cy"])
                time.sleep(5)
                # A provider can put its own dialog up when the filtered page asks it for its front
                # page. Clear it, then photograph the page underneath: the frame has to show the
                # filter, not somebody's donation pitch.
                for _ in range(2):
                    dialog = find(dump(), "Maybe Later", "Maybe later", "Not now", "لا شكرا",
                                  "لاحقا", "Donate")
                    if dialog is None:
                        break
                    tap(dialog["cx"], dialog["cy"])
                    time.sleep(3)
                shot("home-chip")
                # The real view tree, with sizes: the bottom bar's height could not be settled
                # from the accessibility dump, which reports clipped bounds and no parents.
                (OUT / "viewtree.txt").write_text(
                    adb("shell", "dumpsys", "activity", "top").stdout or ""
                )

                # A series page, reached the way a person reaches it: the مسلسلات chip, then a
                # title on the filtered page. The search screen never opens its input for the walk,
                # so this is the road that actually leads to episode rows.
                series_chip = find(dump(), "مسلسلات", "Series")
                if series_chip is not None:
                    tap(series_chip["cx"], series_chip["cy"])
                    time.sleep(6)
                    for _ in range(2):
                        dialog = find(dump(), "Maybe Later", "Maybe later", "Not now",
                                      "لا شكرا", "لاحقا", "Donate")
                        if dialog is None:
                            break
                        tap(dialog["cx"], dialog["cy"])
                        time.sleep(3)
                    shot("home-series-chip")
                    cards = [n for n in dump()
                             if n["clickable"] and 8000 < n["area"] < 90000
                             and n["cy"] > height * 0.70]
                    if cards:
                        card = sorted(cards, key=lambda n: n["cy"], reverse=True)[0]
                        print("opening a series card at", card["cx"], card["cy"])
                        tap(card["cx"], card["cy"])
                        time.sleep(10)
                        if app_in_front():
                            shot("series-details")
                            for index in range(2):
                                adb("shell", "input", "swipe", str(width // 2),
                                    str(int(height * 0.80)), str(width // 2),
                                    str(int(height * 0.30)), "400")
                                time.sleep(3)
                                shot("series-scrolled-" + str(index + 1))
                        else:
                            print("the app is not in front after the series card")
                    else:
                        print("no card found on the series-filtered page")

                # A chip that filters leaves Home in place; one that navigates does not. Only go
                # back when the bar is gone, so a filtering build is not walked out of the app.
                after = dump()
                if not any(find_tab(after, l, height) for l in ("Home", "Search", "Library", "You", "الرئيسية", "بحث", "مكتبتي", "أنت")):
                    adb("shell", "input", "keyevent", "4")
                    time.sleep(3)
            else:
                print("no chip row found on home")
            ensure_app()
            # The shelves are below the hero, and a page of rails is exactly what the frames have
            # never shown. Scroll and photograph what the rows actually look like.
            for index in range(2):
                adb("shell", "input", "swipe", str(width // 2), str(int(height * 0.80)),
                    str(width // 2), str(int(height * 0.25)), "400")
                time.sleep(3)
                shot("home-shelves-" + str(index + 1))
            # Open a card from the shelf, which is how a person reaches the Details page, and
            # photograph it there. The search route needs a provider to answer; this one only
            # needs a shelf, so the Details frame stops depending on a search result existing.
            nodes = dump()
            card = next((n for n in nodes
                         if n["text"].strip()
                         and height * 0.30 < n["cy"] < height * 0.78), None)
            if card is not None:
                print("shelf card tapped:", card["text"][:40])
                tap(card["cx"], card["cy"])
                time.sleep(10)
                shot("details")
                for index in range(2):
                    adb("shell", "input", "swipe", str(width // 2), str(int(height * 0.80)),
                        str(width // 2), str(int(height * 0.30)), "400")
                    time.sleep(3)
                    shot("details-scrolled-" + str(index + 1))
                more = find(dump(), "Show more", "المزيد", "شوف أكتر")
                if more is not None:
                    tap(more["cx"], more["cy"])
                    time.sleep(3)
                    shot("details-synopsis-open")
                adb("shell", "input", "keyevent", "4")
                time.sleep(4)
            else:
                print("no card on the home shelves to open")
            # Open a title from Home, where the page always has cards, so the details screen gets
            # frames: a search for a word some sources do not carry can land on an empty page.
            ensure_app()
            opened = None
            cast_seen = False
            # The top of Home is the hero and the film shelves; a series lives further down. Two
            # swipes put the series shelf on screen, so the card the loop picks can be a series and
            # the episode rows can be framed at all.
            for _ in range(2):
                adb("shell", "input", "swipe", str(width // 2), str(int(height * 0.75)),
                    str(width // 2), str(int(height * 0.30)), "300")
                time.sleep(2)
            nodes = dump()
            # The biggest clickable thing on the page that is not the tab bar is a poster card.
            # A shelf card, not the hero: the hero is one huge clickable area and its page came
            # back with no title and no art twice, so the frame was of an empty page instead of
            # the details screen. Cards are the smaller targets inside the rails.
            cards = [n for n in nodes
                     if n.get("clickable") and 8000 < n.get("area", 0) < 60000
                     and height * 0.20 < n["cy"] < height * 0.88]
            cards = sorted(cards, key=lambda n: n["area"], reverse=True)[:4]
            # A source that carries no cast draws no row at all, so a page without the label is
            # not a page the row can be proved on: open the next card instead of framing a page
            # that never had the row.
            # A page that carries both the cast row and an episode list proves the most at once:
            # the row, the season selector and the episode rows. A page with only the cast is kept
            # as a fallback rather than framed straight away, because a film cannot show what the
            # episode rows look like.
            fallback = None
            for card in cards:
                print("opening a card at", card["cx"], card["cy"], "area", card["area"])
                tap(card["cx"], card["cy"])
                time.sleep(9)
                nodes = dump()
                has_cast = find(nodes, "طاقم العمل", "Cast") is not None
                has_episodes = find(nodes, "الحلقة", "حلقة", "الموسم", "Season", "Episode") is not None
                print("cast:", has_cast, "episodes:", has_episodes)
                if not app_in_front():
                    print("the app is not in front after tapping a card; not framing a page")
                    opened = None
                    break
                if has_cast and has_episodes:
                    opened, cast_seen = card, True
                    break
                if has_cast and fallback is None:
                    fallback = card
                adb("shell", "input", "keyevent", "4")
                time.sleep(4)
            if opened is None and fallback is not None:
                # No reachable page carried episodes. Frame the one that carried the cast and say
                # in the log that the episode rows were not proved.
                print("no page with both, framing the page that carried the cast")
                tap(fallback["cx"], fallback["cy"])
                time.sleep(9)
                opened, cast_seen = fallback, True
            elif opened is None and cards:
                tap(cards[0]["cx"], cards[0]["cy"])
                time.sleep(9)
                opened = cards[0]
            print("cast row on the page that gets framed:", cast_seen)
            if opened is not None:
                shot("details")
                for index in range(2):
                    adb("shell", "input", "swipe", str(width // 2), str(int(height * 0.80)),
                        str(width // 2), str(int(height * 0.30)), "400")
                    time.sleep(3)
                    shot("details-scrolled-" + str(index + 1))
                more = find(dump(), "Show more", "المزيد", "شوف أكتر")
                if more is not None:
                    tap(more["cx"], more["cy"])
                    time.sleep(3)
                    shot("details-synopsis-open")
                else:
                    print("no show-more control on the details page")
                # The same page with the network cut, so the error state is the app's own answer
                # to a real failure instead of a drawn mock. The last walk pressed Back from a
                # page it had already scrolled and photographed the launcher: the app was not in
                # front any more, so the tap went to the home screen. Bring the app forward by
                # name and pick the card from the page it is actually showing.
                adb("shell", "input", "keyevent", "4")
                time.sleep(3)
                adb("shell", "svc", "wifi", "disable")
                adb("shell", "svc", "data", "disable")
                time.sleep(2)
                adb("shell", "am", "start", "-W", "-n",
                    "com.mivo.app/com.lagradost.cloudstream3.ui.account.AccountSelectActivity2")
                time.sleep(8)
                offline = dump()
                target = None
                cands = [n for n in offline
                         if n.get("clickable") and n.get("area", 0) > 8000
                         and height * 0.20 < n["cy"] < height * 0.88]
                if cands:
                    target = max(cands, key=lambda n: n["area"])
                if target is None:
                    print("no card on the page with the network off: no error frame")
                else:
                    tap(target["cx"], target["cy"])
                    time.sleep(12)
                shot("details-error")
                # Name what the frame holds, so an error state is never claimed from a frame of
                # something else. Launcher icons are the giveaway the last walk ignored.
                check = dump()
                print("error frame is the launcher, not the app:",
                      find(check, "Chrome", "Messages") is not None)
                adb("shell", "svc", "wifi", "enable")
                adb("shell", "svc", "data", "enable")
                time.sleep(3)
                adb("shell", "input", "keyevent", "4")
                time.sleep(3)
        if tab == "search":
            if not ensure_app():
                print("search: the app could not be brought to the front, skipping this step")
                continue
            # A query, so the walk photographs results and not only the empty screen.
            field = open_search_field(height)
            if field is not None:
                adb("shell", "input", "text", "avatar")
                time.sleep(2)
                adb("shell", "input", "keyevent", "66")
                time.sleep(12)
                shot("search-results")
                # A series page is what proves the episode rows, and the shelves hand it films most
                # of the time. A search for a series is the surest way to reach one: clear the
                # field, ask for a series the provider carries, and open the largest card.
                field = open_search_field(height)
                if field is not None:
                    for _ in range(14):
                        adb("shell", "input", "keyevent", "67")
                    adb("shell", "input", "text", "breaking bad")
                    time.sleep(2)
                    adb("shell", "input", "keyevent", "66")
                    time.sleep(12)
                    shot("search-series")
                    results = [n for n in dump()
                               if n.get("clickable") and n.get("area", 0) > 8000
                               and height * 0.25 < n["cy"] < height * 0.85]
                    if results:
                        first = sorted(results, key=lambda n: n["area"], reverse=True)[0]
                        print("opening a series result at", first["cx"], first["cy"])
                        tap(first["cx"], first["cy"])
                        time.sleep(10)
                        if app_in_front():
                            shot("series-details")
                            for index in range(2):
                                adb("shell", "input", "swipe", str(width // 2),
                                    str(int(height * 0.80)), str(width // 2),
                                    str(int(height * 0.30)), "400")
                                time.sleep(3)
                                shot("series-scrolled-" + str(index + 1))
                        else:
                            print("the app is not in front, so no series page is framed")
                    else:
                        print("no clickable result on the series search page")
                else:
                    print("could not open the search field for the series query")
            else:
                print("could not open the search field")
        # The screen's own title, so the file name says what was actually on screen.
        for node in dump():
            if node["cy"] < height * 0.2 and len(node["text"]) > 2:
                print("tab", tab, "->", node["text"])
                break

    # Last, so a navigation that ends deep in a page cannot cost the tabs their frames: the
    # Credits row and the extensions list are photographed after Home, not before it.
    dismiss_system_dialog()
    if not ensure_app():
        print("settings: the app is not in front, skipping the settings and keys steps")
        return
    nodes = dump()
    for _ in range(4):
        if any(find_tab(nodes, l, height) or find_tab(nodes, a, height)
               for l, a in (("You", "أنت"), ("Home", "الرئيسية"))):
            break
        adb("shell", "input", "keyevent", "4")
        time.sleep(3)
        nodes = dump()
    settings = find(nodes, "Settings", "الإعدادات")
    if settings is not None:
        tap(settings["cx"], settings["cy"])
        time.sleep(5)
        shot("settings")
        # The Credits row, and the page behind it: the TMDB mark and their notice. The row sits
        # below the first screenful, so scroll for it and photograph what a person sees on the way.
        nodes = dump()
        credits = find(nodes, "Credits", "شكر وتقدير", "الاعتمادات")
        for step in range(4):
            if credits is not None:
                break
            adb("shell", "input", "swipe", str(width // 2), str(int(height * 0.8)),
                str(width // 2), str(int(height * 0.3)), "400")
            time.sleep(2)
            nodes = dump()
            credits = find(nodes, "Credits", "شكر وتقدير", "الاعتمادات")
            if credits is None and step == 1:
                shot("settings-scrolled")
        if credits is None:
            print("credits row not found after scrolling settings")
        if credits is not None:
            tap(credits["cx"], credits["cy"])
            time.sleep(4)
            shot("credits")
            adb("shell", "input", "keyevent", "4")
            time.sleep(3)

        # The Keys page, opened in place from its own row in Settings. The row is the only way in,
        # so the frame has to be the page that row opens, with the field and the saved state, not
        # the settings list.
        nodes = dump()
        keys = find(nodes, "المفاتيح", "Keys")
        for _ in range(3):
            if keys is not None:
                break
            adb("shell", "input", "swipe", str(width // 2), str(int(height * 0.8)),
                str(width // 2), str(int(height * 0.3)), "400")
            time.sleep(2)
            keys = find(dump(), "المفاتيح", "Keys")
        if keys is not None:
            tap(keys["cx"], keys["cy"])
            time.sleep(4)
            shot("keys")
            print("keys page framed")
            # The page has to react to a save without a restart, and that is provable without a
            # real key: a dummy value is stored, the state line flips, and it is cleared again.
            field = find(dump(), "الصق المفتاح هنا", "Paste the key here", "TMDB")
            if field is not None:
                tap(field["cx"], field["cy"])
                time.sleep(2)
                adb("shell", "input", "text", "not-a-real-key")
                time.sleep(2)
                hide_ime()
                save = find(dump(), "احفظ", "Save", "استبدل", "Replace")
                if save is not None:
                    tap(save["cx"], save["cy"])
                    time.sleep(4)
                    shot("keys-saved")
                    print("keys saved frame taken")
                    # Clear it again: the state line has to go back on its own.
                    field = find(dump(), "الصق المفتاح هنا", "TMDB")
                    if field is not None:
                        tap(field["cx"], field["cy"])
                        time.sleep(2)
                        for _ in range(24):
                            adb("shell", "input", "keyevent", "67")
                        hide_ime()
                        clear = find(dump(), "امسح", "Clear", "احفظ", "Save", "استبدل", "Replace")
                        if clear is not None:
                            tap(clear["cx"], clear["cy"])
                            time.sleep(4)
                            shot("keys-cleared")
                            print("keys cleared frame taken")
                else:
                    print("no save control on the keys page")
        else:
            print("keys row not found on the settings page")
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

def diagnostics():
    """What the app can tell us about itself, written where the run keeps it.

    A person using the app reports lag and ads; these are the numbers behind that, taken from
    the same session: a cold start timed by the system, the frame statistics, the heap, and the
    inventory of installed plugins with the ones the advert filter refused.
    """
    report = []

    def run(args, label=None):
        try:
            result = subprocess.run(["adb"] + args, capture_output=True, text=True, timeout=180)
        except subprocess.TimeoutExpired:
            raise SystemExit("adb " + " ".join(args[:3]) + " did not answer in 180s")
        text = (result.stdout or "") + (result.stderr or "")
        report.append("$ adb " + " ".join(args))
        report.append(text.strip())
        report.append("")
        return text

    # Cold start, three times: the first is the one a person feels when they open the app.
    for index in range(3):
        adb("shell", "am", "force-stop", "com.mivo.app")
        time.sleep(2)
        text = run(["shell", "am", "start", "-W", "-n", "com.mivo.app/com.lagradost.cloudstream3.ui.account.AccountSelectActivity2"])
        total = re.search(r"TotalTime:\s*(\d+)", text)
        report.append("cold start %d: %s ms" % (index + 1, total.group(1) if total else "not reported"))
        report.append("")
        time.sleep(3)

    # Scroll the feed the way a person does, then read the frame statistics. A system trace runs
    # across the scroll: scheduler states for every thread plus the app's view and gfx slices, so
    # the stalls can be attributed to work on the main thread (or to it waiting, or being starved)
    # instead of described.
    # The trace has to cover the launch itself: the heaviest work happens while the page is still
    # filling, and a window that starts after the page settles measures the wrong phase. Launch,
    # let the page fill, then scroll inside the same window.
    adb("shell", "am", "force-stop", "com.mivo.app")
    time.sleep(2)
    config = """
buffers { size_kb: 65536 fill_policy: RING_BUFFER }
data_sources { config { name: "linux.ftrace" ftrace_config {
  ftrace_events: "sched/sched_switch"
  ftrace_events: "sched/sched_wakeup"
  ftrace_events: "sched/sched_waking"
  ftrace_events: "task/task_newtask"
  ftrace_events: "task/task_rename"
  atrace_categories: "view"
  atrace_categories: "gfx"
  atrace_categories: "dalvik"
  atrace_categories: "input"
  atrace_apps: "com.mivo.app"
} } }
data_sources { config { name: "linux.process_stats" } }
duration_ms: 34000
"""
    tracer = subprocess.Popen(
        ["adb", "shell", "perfetto", "-c", "-", "--txt", "-o", "/data/misc/perfetto-traces/mira.pftrace"],
        stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    tracer.stdin.write(config)
    tracer.stdin.close()
    time.sleep(2)
    run(["shell", "am", "start", "-W", "-n",
         "com.mivo.app/com.lagradost.cloudstream3.ui.account.AccountSelectActivity2"])
    time.sleep(15)
    # A plugin's own interstitial can appear while the page fills. Clear it before the scroll so the
    # scroll measures the app and not a vendor's donation pitch.
    for _ in range(3):
        nodes = dump()
        later = find(nodes, "Maybe Later", "Maybe later", "Not now", "لا شكرا", "لاحقا")
        if later is None:
            break
        tap(later["cx"], later["cy"])
        time.sleep(2)
    adb("shell", "dumpsys", "gfxinfo", "com.mivo.app", "reset")
    for _ in range(8):
        adb("shell", "input", "swipe", "160", "560", "160", "180", "250")
        time.sleep(1.2)
    run(["shell", "dumpsys", "gfxinfo", "com.mivo.app"])
    try:
        out, _ = tracer.communicate(timeout=45)
        report.append("perfetto: " + (out or "").strip())
    except Exception as error:
        report.append("perfetto did not finish: %s" % error)
    run(["pull", "/data/misc/perfetto-traces/mira.pftrace", str(OUT / "mira.pftrace")])

    # What the memory is made of, taken with Home loaded and just after the scroll. The app is not
    # debuggable, so the emulator's userdebug adbd is restarted as root to dump its heap. A phone
    # cannot do this: it is evidence about composition, not about speed.
    # Off unless asked for: the dump is a quarter of a gigabyte, and an artifact that size makes
    # every later download of the frames slow for no gain.
    heap_wanted = os.environ.get("MIRA_HEAP") == "1"
    if not heap_wanted:
        report.append("heap dump: skipped (set MIRA_HEAP=1 to take one)")
    if heap_wanted:
        run(["root"])
        time.sleep(4)
        run(["wait-for-device"])
    heap_pid = (adb("shell", "pidof", "com.mivo.app").stdout or "").strip().split() if heap_wanted else []
    heap_pid = heap_pid[-1] if heap_pid else ""
    report.append("pid for the heap dump: " + (heap_pid or "(none)"))
    if heap_pid:
        adb("shell", "rm", "-f", "/data/local/tmp/mira.hprof")
        report.append("$ adb shell am dumpheap " + heap_pid)
        report.append((adb("shell", "am", "dumpheap", heap_pid,
                           "/data/local/tmp/mira.hprof").stdout or "").strip())
        heap_size = ""
        for _ in range(40):
            heap_size = (adb("shell", "stat", "-c", "%s",
                             "/data/local/tmp/mira.hprof").stdout or "").strip()
            if heap_size.isdigit() and int(heap_size) > 1_000_000:
                break
            time.sleep(2)
        report.append("hprof bytes on device: " + heap_size)
        run(["pull", "/data/local/tmp/mira.hprof", str(OUT / "mira.hprof")])
    if heap_wanted:
        run(["unroot"])
        time.sleep(3)
        run(["wait-for-device"])

    # Back at the root: the app must go to the background with its process alive, not finish.
    adb("shell", "input", "keyevent", "4")
    time.sleep(3)
    run(["shell", "pidof", "com.mivo.app"])
    run(["shell", "dumpsys", "activity", "activities"])
    report.append("(above: process id after Back, and the activity stack; a pid means it survived)")

    # The heap, and the plugins on disk with the ones the filter refused.
    run(["shell", "dumpsys", "meminfo", "com.mivo.app"])
    run(["shell", "run-as", "com.mivo.app", "ls", "-l", "files/plugins"])
    run(["shell", "run-as", "com.mivo.app", "cat", "files/refused-plugins.txt"])

    (OUT / "diagnostics.txt").write_text("\n".join(report), encoding="utf-8")
    print("diagnostics written to", OUT / "diagnostics.txt")


if __name__ == "__main__":
    main()
    try:
        diagnostics()
    except Exception as error:  # a diagnostics failure must not lose the frames
        print("diagnostics failed:", error)
