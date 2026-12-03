#!/usr/bin/env python3
"""Capture P4 390x844 platform screens with metadata.

Debug-only fixture modes are written to files/ui_fixture.mode and every
screenshot taken under them is marked SIMULATED in the sidecar JSON.
"""
import json
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
OUT = Path(__file__).resolve().parent
SCREENS = OUT / "screens"
SCREENS.mkdir(parents=True, exist_ok=True)
ADB = ["adb", "-s", "emulator-5554"]


def run(*args):
    return subprocess.run(ADB + list(args), capture_output=True, text=True,
                          encoding="utf-8", errors="replace")


def sh(*args):
    return run("shell", *args)


def dump(name="ui.xml"):
    sh("uiautomator", "dump", "--compressed", f"/sdcard/{name}")
    run("pull", f"/sdcard/{name}", str(OUT / name))
    root = ET.parse(OUT / name).getroot()
    return [n for n in root.iter("node")]


def center(bounds):
    left, top, right, bottom = map(int, bounds.replace("][", ",").strip("[]").split(","))
    return (left + right) // 2, (top + bottom) // 2


def tap(text=None, desc=None, index=0):
    nodes = dump()
    hits = []
    for n in nodes:
        if text is not None and n.get("text", "").strip() == text:
            hits.append(n)
        if desc is not None and n.get("content-desc", "").strip() == desc:
            hits.append(n)
    if not hits:
        raise RuntimeError(f"not found text={text!r} desc={desc!r}")
    node = hits[min(index, len(hits) - 1)]
    x, y = center(node.get("bounds"))
    sh("input", "tap", str(x), str(y))
    time.sleep(1.2)
    return node


def app_version():
    out = sh("dumpsys", "package", "top.xjunz.tasker").stdout
    for line in out.splitlines():
        if "versionName=" in line:
            return line.split("versionName=", 1)[1].split()[0]
    return "unknown"


def capture(route, state="normal", fixture=None, theme="dark"):
    name = f"{route}-{state}-390x844-{theme}.png"
    sh("screencap", "-p", f"/sdcard/{name}")
    run("pull", f"/sdcard/{name}", str(SCREENS / name))
    meta = {
        "route": route,
        "theme": theme,
        "width": 390,
        "height": 844,
        "fontScale": 1.0,
        "fixture": bool(fixture),
        "fixtureMode": fixture,
        "capturedAt": datetime.now().astimezone().isoformat(timespec="seconds"),
        "appVersion": app_version(),
        "state": state,
    }
    (SCREENS / f"{route}-{state}-390x844-{theme}.json").write_text(
        json.dumps(meta, ensure_ascii=False, indent=2), encoding="utf-8")
    print("captured", name)


def set_fixture(mode):
    tmp = OUT / "fixture.tmp"
    if not mode:
        sh("run-as", "top.xjunz.tasker", "rm", "-f", "files/ui_fixture.mode")
        return
    tmp.write_text(mode, encoding="utf-8")
    run("push", str(tmp), "/data/local/tmp/ui_fixture.mode")
    sh("run-as", "top.xjunz.tasker", "cp", "/data/local/tmp/ui_fixture.mode",
       "files/ui_fixture.mode")


def restart():
    sh("am", "force-stop", "top.xjunz.tasker")
    sh("am", "start", "-n", "top.xjunz.tasker/.ui.EntryRouterActivity")
    time.sleep(4)


def bottom(name):
    tap(desc=name)


def main():
    set_fixture(None)
    restart()
    capture("home")
    bottom("任务")
    capture("tasks")
    bottom("模板")
    capture("templates")
    bottom("工具")
    capture("tools")


if __name__ == "__main__":
    main()
