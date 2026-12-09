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

def dump():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    raw = adb("shell", "cat", "/sdcard/ui.xml").stdout or ""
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
    for _ in range(10):
        nxt = find(dump(), "ابدأ", "اللي بعده", "تخطي الإعداد", "Next", "Skip", "Done", "تم",
                   "متابعة", "Continue")
        if nxt is None:
            break
        tap(nxt["cx"], nxt["cy"])
        time.sleep(4)
        shot("setup")
    for tab, arabic in (("home", "الرئيسية"), ("search", "بحث"), ("library", "المكتبة"),
                        ("you", "أنت")):
        n = find(dump(), tab.capitalize(), arabic)
        if n is None:
            continue
        tap(n["cx"], n["cy"])
        time.sleep(6)
        shot(tab)

if __name__ == "__main__":
    main()
