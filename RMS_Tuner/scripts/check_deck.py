"""Install the development APK and check both orientations on an Android emulator."""
import re
import struct
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = "com.rsgitindy.rmstuner"
REPORTS = Path("app/build/reports/deck")
CONTROLS = ("Settings and help", "A4 reference", "Detection mode", "Sensitivity")


def adb(*args):
    return subprocess.check_output(["adb", *args])


def screen(wide, name):
    for _ in range(15):
        png = adb("exec-out", "screencap", "-p")
        width, height = struct.unpack_from(">II", png, 16)
        if (width > height) == wide:
            (REPORTS / f"{name}.png").write_bytes(png)
            return width, height
        time.sleep(1)
    raise AssertionError(f"{name} did not rotate")


def hierarchy():
    adb("shell", "uiautomator", "dump", "/sdcard/deck.xml")
    return ET.fromstring(adb("exec-out", "cat", "/sdcard/deck.xml"))


def check_controls(width, height, minimum):
    found = {}
    for node in hierarchy().iter("node"):
        label = node.attrib.get("content-desc", "")
        for name in CONTROLS:
            if label.startswith(name) and node.attrib.get("clickable") == "true":
                x0, y0, x1, y1 = map(int, re.findall(r"\d+", node.attrib["bounds"]))
                assert 0 <= x0 < x1 <= width and 0 <= y0 < y1 <= height, (label, node.attrib)
                assert x1 - x0 >= minimum and y1 - y0 >= minimum, (label, node.attrib)
                found[name] = ((x0 + x1) // 2, (y0 + y1) // 2)
    assert set(found) == set(CONTROLS), found
    assert sorted(found, key=lambda key: found[key][1]) == list(CONTROLS), found
    return found


def tap(point):
    adb("shell", "input", "tap", *map(str, point))


def main():
    REPORTS.mkdir(parents=True, exist_ok=True)
    adb("install", "-g", "app/build/outputs/apk/debug/app-debug.apk")
    adb("shell", "input", "keyevent", "82")
    adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
    adb("shell", "settings", "put", "system", "user_rotation", "0")
    adb("shell", "am", "start", "-W", "-n", f"{PACKAGE}/.MainActivity")

    density = int(re.findall(rb"(\d+)", adb("shell", "wm", "density"))[-1])
    minimum = 48 * density // 160
    pid = adb("shell", "pidof", PACKAGE)
    width, height = screen(False, "portrait")
    controls = check_controls(width, height, minimum)
    screen(False, "portrait")
    tap(controls["Settings and help"])
    for elem in hierarchy().iter("node"):
        if elem.attrib.get("text") == "About / Help":
            x0, y0, x1, y1 = map(int, re.findall(r"\d+", elem.attrib["bounds"]))
            tap(((x0 + x1) // 2, (y0 + y1) // 2))
            break
    else:
        raise AssertionError("About / Help menu item missing")
    help_text = [item.attrib.get("text", "") for item in hierarchy().iter("node")]
    assert "About / Help" in help_text and any(
        item.startswith("RMS Tuner 0.4.0 development preview.") for item in help_text
    ), help_text
    adb("shell", "input", "keyevent", "4")

    adb("shell", "settings", "put", "system", "user_rotation", "1")
    width, height = screen(True, "landscape")
    check_controls(width, height, minimum)
    screen(True, "landscape")
    assert adb("shell", "pidof", PACKAGE) == pid
    print("Portrait and landscape controls are visible, ordered, and at least 48 dp. About / Help opens.")


if __name__ == "__main__":
    main()
