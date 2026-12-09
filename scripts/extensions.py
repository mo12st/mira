#!/usr/bin/env python3
"""Opens the extensions screen with the cap already full and presses whatever "update all" is there.

Two questions, one walk:
  - does an update-all action exist, and what does it do when there is no room for anything;
  - how many plugins are on disk versus how many actually loaded, which is what decides whether the
    app-context load is dropping sources silently.

Every step leaves a frame and its tree, so the answer is what the device showed.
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
        if "dumped" in ((r.stdout or "") + (r.stderr or "")).lower():
            raw = adb("shell", "cat", "/sdcard/ui.xml").stdout or ""
            if raw.lstrip().startswith("<?xml"):
                return raw
        time.sleep(1.5)
    return ""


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


def dump():
    return parse(ui_xml())


def bare(text):
    return "".join(c for c in text if c not in "\u2066\u2067\u2068\u2069\u202a\u202b\u202c")


def tap(x, y):
    subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)], capture_output=True)


def shot(name):
    STEP[0] += 1
    png = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout
    (OUT / ("x%02d-%s.png" % (STEP[0], name))).write_bytes(png)
    tree = ui_xml()
    (OUT / ("x%02d-%s-ui.xml" % (STEP[0], name))).write_text(tree)
    said = [bare(n["text"]) for n in parse(tree) if n["text"].strip()][:16]
    print("frame", name, "says:", said)
    SAID.append("%s: %s" % (name, said))


def find(nodes, *words):
    for n in nodes:
        hay = (bare(n["text"]) + " " + n["desc"]).lower()
        for w in words:
            if w.lower() in hay:
                return n
    return None


def shell_count(cmd):
    out = adb("shell", "run-as", "com.mira.app", "sh", "-c", cmd).stdout or ""
    return out.strip().splitlines()[-1] if out.strip() else "?"


def main():
    on_disk = shell_count("find files/Extensions -name '*.cs3' | wc -l")
    SAID.append("plugins on disk: %s" % on_disk)
    print("plugins on disk:", on_disk)

    nodes = dump()
    settings = find(nodes, "الإعدادات", "Settings")
    if settings is None:
        # Settings is behind the You tab on this screen, and the walk usually ends on search.
        pass
    if settings is None:
        # The settings row lives behind the You tab.
        width, height = 1920, 1080
        m = re.search(r"(\d+)x(\d+)", adb("shell", "wm", "size").stdout or "")
        if m:
            width, height = int(m.group(1)), int(m.group(2))
        you = find([n for n in nodes if n["cy"] >= height * 0.8], "أنت", "you")
        if you is not None:
            tap(you["cx"], you["cy"])
            time.sleep(3)
            nodes = dump()
            settings = find(nodes, "الإعدادات", "Settings")
    if settings is None:
        SAID.append("settings: not reachable from here")
        shot("no-settings")
        return
    tap(settings["cx"], settings["cy"])
    time.sleep(5)
    shot("settings")

    nodes = dump()
    ext = find(nodes, "الإضافات", "Extensions")
    if ext is None:
        SAID.append("extensions row: not on the settings screen")
        shot("no-extensions-row")
        return
    tap(ext["cx"], ext["cy"])
    time.sleep(7)
    shot("extensions")

    nodes = dump()
    update = find(nodes, "تحديث الكل", "update all", "تحديث", "update")
    if update is None:
        SAID.append("update-all: no such action on the extensions screen")
        shot("no-update-action")
    else:
        SAID.append("update-all: found '%s'" % bare(update["text"] or update["desc"]))
        tap(update["cx"], update["cy"])
        time.sleep(25)
        shot("after-update-all")

    after = shell_count("find files/Extensions -name '*.cs3' | wc -l")
    SAID.append("plugins on disk after: %s" % after)
    SAID.append("installed bytes: %s" % shell_count(
        "find files/Extensions -type f -exec stat -c %s {} + | awk '{s+=$1} END {print s}'"))
    print("after:", after)

    (OUT / "extensions.txt").write_text("\n".join(SAID) + "\n")


if __name__ == "__main__":
    main()
