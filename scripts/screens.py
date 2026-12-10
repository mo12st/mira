#!/usr/bin/env python3
"""The four MIRA screens that are built but have never been seen.

Downloads, Watch history, the Keys page and the sync dialog. One frame each, reached by what the
screen says, so a failure explains itself instead of leaving a gap. Run after the main walk, which
leaves the app on a tab screen.
"""
import re, subprocess, sys, time, pathlib

OUT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "shots")
OUT.mkdir(parents=True, exist_ok=True)
STEP = [0]
SAID = []

BAR = ("الرئيسية", "بحث", "مكتبتي", "أنت")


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


def bare(text):
    return "".join(c for c in text if c not in "\u2066\u2067\u2068\u2069\u202a\u202b\u202c")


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
            "clickable": attr("clickable") == "true",
            "checkable": attr("checkable") == "true",
            "checked": attr("checked") == "true",
            "cx": (int(b.group(1)) + int(b.group(3))) // 2,
            "cy": (int(b.group(2)) + int(b.group(4))) // 2,
        })
    return nodes


def dump():
    return parse(ui_xml())


def tap(x, y):
    subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)], capture_output=True)


def back():
    adb("shell", "input", "keyevent", "4")


def said(nodes):
    return [bare(n["text"]) for n in nodes if n["text"].strip()][:10]


def find(nodes, text, below=None):
    for n in nodes:
        if bare(n["text"]).strip() == text and (below is None or n["cy"] >= below):
            return n
    for n in nodes:
        if text in bare(n["text"]) and (below is None or n["cy"] >= below):
            return n
    return None


def shot(name):
    STEP[0] += 1
    png = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout
    (OUT / ("q%02d-%s.png" % (STEP[0], name))).write_bytes(png)
    tree = ui_xml()
    (OUT / ("q%02d-%s-ui.xml" % (STEP[0], name))).write_text(tree)
    print("frame", name, "says:", said(parse(tree)))
    SAID.append("%s: %s" % (name, said(parse(tree))))


def has_bar(nodes):
    return any(bare(n["text"]).strip() in BAR for n in nodes if n["cy"] >= 560)


def back_to_bar():
    for _ in range(7):
        nodes = dump()
        if has_bar(nodes):
            return True
        back()
        time.sleep(2)
    SAID.append("never found the bottom bar: %s" % said(nodes))
    return False


def press(text, below=None):
    nodes = dump()
    n = find(nodes, text, below)
    if n is None:
        return False
    tap(n["cx"], n["cy"])
    time.sleep(5)
    return True


def climb_to(text, tries=5):
    """Come up out of a tab's saved stack until the screen carries this label."""
    for _ in range(tries):
        nodes = dump()
        if find(nodes, text):
            return True
        back()
        time.sleep(3)
    return False


def scroll_to(text, tries=5):
    if find(dump(), text):
        return True
    for _ in range(tries):
        adb("shell", "input", "swipe", "160", "520", "160", "220", "300")
        time.sleep(2)
        if find(dump(), text):
            return True
    return False


def ensure_app():
    """The step before this one can leave the app behind the launcher, so ask for it."""
    focus = adb("shell", "dumpsys", "window").stdout or ""
    if "mCurrentFocus" in focus and "com.mira.app" in focus.split("mCurrentFocus")[-1][:200]:
        return True
    adb("shell", "monkey", "-p", "com.mira.app", "-c", "android.intent.category.LAUNCHER", "1")
    for _ in range(10):
        time.sleep(4)
        nodes = dump()
        if has_bar(nodes):
            return True
    SAID.append("the app never came to the front, screen says %s" % said(dump()))
    return False


def sandbox(*cmd):
    """One command inside the app's sandbox, as its own adb call.

    No nested `sh -c`: the quoting does not survive adb, and a probe that quietly runs in the wrong
    directory reports a missing file that is really a missing command.
    """
    r = adb("shell", "run-as", "com.mira.app", *cmd)
    return (r.stdout or "") + (r.stderr or "")


SETUP_FILE = "shared_prefs/rebuild_preference.xml"


def prefs(name):
    """The app's settings, read from inside its sandbox, before and after a restart.

    CloudStream keeps every key in one SharedPreferences file, rebuild_preference.xml (PREFERENCES_NAME
    in DataStore.kt), so this lists the directory and reads that file by name. The setup flag is
    printed on its own line so the answer does not depend on reading a whole XML dump.
    """
    lines = ["== ls -la shared_prefs", sandbox("ls", "-la", "shared_prefs").strip(), ""]
    lines += ["== cat " + SETUP_FILE, sandbox("cat", SETUP_FILE).strip(), ""]
    whole = sandbox("cat", SETUP_FILE)
    # setKey stores the JSON literal as a string, so the flag lands as
    # <string name="HAS_DONE_SETUP">true</string>, not as a boolean attribute.
    m = re.search(r'name="HAS_DONE_SETUP">\s*(true|false)', whole) or \
        re.search(r'name="HAS_DONE_SETUP"[^/>]*value="(true|false)"', whole)
    lines.append("== HAS_DONE_SETUP = " + (m.group(1) if m else "ABSENT"))
    text = "\n".join(lines) + "\n"
    (OUT / name).write_text(text)
    return text


def setup_flag(text):
    m = re.search(r"== HAS_DONE_SETUP = (\w+)", text or "")
    return m.group(1) if m else "unknown"


ADVANCE = ("اللي بعده", "التالي", "Done", "تم", "Next", "متابعة", "Continue", "ابدأ")


def finish_setup():
    """Walk the setup steps to their end, so the flag is written the way a person writes it.

    The language step's next button writes nothing; only the final layout step's next does. The walk
    therefore has to reach that step rather than stop when the labels it knows run out. Each control
    pressed is recorded, so a run that stops early says which step it stopped on.
    """
    for _ in range(10):
        nodes = dump()
        if has_bar(nodes):
            SAID.append("finish setup: already at the main screen")
            return
        nxt = None
        for label in ADVANCE:
            nxt = find(nodes, label)
            if nxt is not None:
                SAID.append("finish setup: pressed %s" % label)
                break
        if nxt is None:
            SAID.append("finish setup: no advance control on this step, stopped")
            return
        tap(nxt["cx"], nxt["cy"])
        time.sleep(4)
        shot("setup")


def checkables(nodes):
    """The switches on the Extensions screen: Compose exposes them as checkable nodes."""
    return [n for n in nodes if n.get("checkable") and n["clickable"]]


def loaded_plugins():
    out = adb("shell", "logcat", "-d").stdout or ""
    return [line for line in out.splitlines() if "Loading plugin:" in line]


def disabled_repos():
    whole = sandbox("cat", SETUP_FILE)
    m = re.search(r'name="MIRA_DISABLED_REPOS">([^<]*)', whole)
    return m.group(1) if m else "(no key)"


def PluginManager_folder(url):
    """The folder name an installed plugin from this repository sits in.

    PluginManager.getPluginSanitizedFileName: the url with everything but letters and digits
    dropped, then a dot and the string hash. Good enough to find the repository's own plugins in
    the loader log without running the app's code.
    """
    import re as _re
    cleaned = _re.sub(r"[^A-Za-z0-9]", "", url)
    h = 0
    for ch in url:
        h = (31 * h + ord(ch)) & 0xFFFFFFFF
    if h >= 0x80000000:
        h -= 0x100000000
    return cleaned + "." + str(h)


def switch_test():
    """Turn one repository off, restart, and show what that actually did.

    The claim under test is not that the switch moves. It is that a repository the user turned
    off stops contributing providers: its plugins are not loaded, so its sites are not in the app
    at all. The proof is the plugin loader's own log plus the switch still being off after a
    restart, on one install.
    """
    if not ensure_app() or not back_to_bar():
        return
    if not press("أنت", below=560):
        SAID.append("switch test: no You tab")
        return
    if not climb_to("الإعدادات") or not press("الإعدادات"):
        SAID.append("switch test: never reached Settings, says %s" % said(dump()))
        return
    if not scroll_to("الإضافات") or not press("الإضافات"):
        SAID.append("switch test: no Extensions row, says %s" % said(dump()))
        return
    time.sleep(3)

    before_loaded = len(loaded_plugins())
    SAID.append("switch test: plugins loaded before the toggle: %d" % before_loaded)
    SAID.append("switch test: disabled repos before: %s" % disabled_repos())

    nodes = dump()
    switches = checkables(nodes)
    if not switches:
        SAID.append("switch test: no switch on the Extensions screen, says %s" % said(nodes))
        return
    row = switches[0]
    names = [bare(n["text"]) for n in nodes
             if n["text"].strip() and abs(n["cy"] - row["cy"]) < 70]
    SAID.append("switch test: turning off the row for %s" % (names[:2] or ["?"]))
    tap(row["cx"], row["cy"])
    time.sleep(3)
    shot("switch-off")
    SAID.append("switch test: disabled repos after the toggle: %s" % disabled_repos())

    # The log buffer accumulates across the whole run, so counting it later would count plugins
    # loaded long before the toggle. Clear it here: everything after this line belongs to the
    # launch that follows the switch.
    adb("shell", "logcat", "-c")
    adb("shell", "am", "force-stop", "com.mira.app")
    time.sleep(3)
    adb("shell", "monkey", "-p", "com.mira.app", "-c", "android.intent.category.LAUNCHER", "1")
    time.sleep(20)
    shot("switch-restart-home")
    nodes = dump()
    SAID.append("switch test: after the restart the app shows %s" % said(nodes)[:8])
    lines = loaded_plugins()
    SAID.append("switch test: plugins loaded after the restart: %d" % len(lines))
    off = disabled_repos()
    for url in re.findall(r'&quot;([^&]+)&quot;', off):
        folder = PluginManager_folder(url)
        hit = [l for l in lines if folder in l]
        SAID.append("switch test: loaded plugins from the repository that is off: %d" % len(hit))
    SAID.append("switch test: disabled repos after the restart: %s" % disabled_repos())

    if press("أنت", below=560) and climb_to("الإعدادات") and press("الإعدادات") \
            and scroll_to("الإضافات") and press("الإضافات"):
        time.sleep(3)
        shot("switch-off-persisted")
        nodes = dump()
        still = [n for n in checkables(nodes) if not n.get("checked")]
        SAID.append("switch test: switches still off after the restart: %d" % len(still))


def setup_survives_restart():
    """Does a finished setup survive a force-stop and relaunch, on one install?

    Nothing is reinstalled here: this is the same APK that was set up earlier in the run, so the
    answer is what a person would get on their own phone. The prefs are read on both sides of the
    restart so a missing flag can be told apart from a flag that was never written.
    """
    finish_setup()
    before = prefs("prefs-before-restart.txt")
    SAID.append("flag before the restart: %s" % setup_flag(before))
    adb("shell", "am", "force-stop", "com.mira.app")
    time.sleep(3)
    adb("shell", "monkey", "-p", "com.mira.app", "-c", "android.intent.category.LAUNCHER", "1")
    time.sleep(15)
    nodes = dump()
    shot("after-restart")
    on_setup = find(nodes, "لغة التطبيق") is not None or find(nodes, "ابدأ") is not None
    SAID.append("after a force-stop and relaunch the app shows: %s"
                % ("the setup language step" if on_setup else "the main screen"))
    after = prefs("prefs-after-restart.txt")
    SAID.append("flag after the restart: %s" % setup_flag(after))


def main():
    try:
        run()
    finally:
        # Always leave a record, even when a step gives up: a missing frame has to explain itself.
        (OUT / "screens.txt").write_text("\n".join(SAID) + "\n")


def run():
    if not ensure_app():
        return
    if not back_to_bar():
        return
    # Downloads: the icon beside the library's search, leftmost of the two in the header.
    if press("مكتبتي", below=560):
        time.sleep(2)
        nodes = dump()
        icons = sorted(
            [n for n in nodes if n["clickable"] and 40 < n["cy"] < 110 and n["cx"] < 160],
            key=lambda n: n["cx"],
        )
        if icons:
            tap(icons[0]["cx"], icons[0]["cy"])
            time.sleep(6)
            shot("downloads")
        else:
            SAID.append("downloads: no header icon on the library screen, says %s" % said(nodes))
    back_to_bar()

    # Watch history sits on the You root.
    if press("أنت", below=560):
        if climb_to("سجل المشاهدة"):
            if press("سجل المشاهدة"):
                shot("history")
        else:
            SAID.append("history: never reached the You root, says %s" % said(dump()))
    back_to_bar()

    # Keys and the sync dialog both hang off the settings hub, reached from the You root.
    if press("أنت", below=560):
        if climb_to("الإعدادات"):
            if press("الإعدادات"):
                if scroll_to("المفاتيح") and press("المفاتيح"):
                    time.sleep(2)
                    shot("keys")
                    back()
                    time.sleep(3)
                else:
                    SAID.append("keys: no keys row on the settings screen, says %s" % said(dump()))
                if scroll_to("المزامنة") and press("المزامنة"):
                    time.sleep(2)
                    shot("sync")
                else:
                    SAID.append("sync: no sync row on the settings screen, says %s" % said(dump()))
        else:
            SAID.append("settings: never reached the You root, says %s" % said(dump()))
    # Last, because these deliberately kill the session the frames above needed.
    switch_test()
    setup_survives_restart()


if __name__ == "__main__":
    main()
