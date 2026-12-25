"""Installs the APK on an emulator, walks through the app and saves pictures in shots/."""
import pathlib
import re
import subprocess
import sys
import time

APP = "com.hridoyit.filemanager"
SHOTS = pathlib.Path("shots")
SHOTS.mkdir(exist_ok=True)


def adb(*args, **kwargs):
    return subprocess.run(["adb", *args], check=True, capture_output=True, **kwargs).stdout


def shell(command):
    return adb("shell", command).decode(errors="replace")


def nodes():
    for _ in range(5):
        shell("uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true")
        xml = shell("cat /sdcard/ui.xml 2>/dev/null || true")
        if "<node" in xml:
            return xml
        time.sleep(1)
    return ""


def find(label):
    pattern = r'(?:text|content-desc)="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % re.escape(label)
    return re.search(pattern, nodes())


def tap(label, wait=1.5):
    for _ in range(10):
        found = find(label)
        if found:
            x1, y1, x2, y2 = map(int, found.groups())
            shell(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
            time.sleep(wait)
            return
        time.sleep(1)
    shot("error")
    sys.exit(f"Not on the screen: {label}")


def shot(name):
    (SHOTS / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p"))


def back():
    shell("input keyevent BACK")
    time.sleep(1)


def push(source, target):
    """The shared storage can take a while to appear after the emulator starts."""
    for attempt in range(20):
        try:
            return adb("push", source, target)
        except subprocess.CalledProcessError:
            if attempt == 19:
                raise
            time.sleep(3)


def main():
    pathlib.Path("sample.pdf").write_bytes(b"%PDF-1.4\n" + b"0" * 400_000)
    pathlib.Path("photo.png").write_bytes(adb("exec-out", "screencap", "-p"))
    push("photo.png", "/sdcard/Download/photo.png")
    push("sample.pdf", "/sdcard/Download/Land deed.pdf")
    shell("content call --uri content://media --method scan_volume --arg external_primary || true")
    adb("install", "-r", "FileManagerPro.apk")
    adb("logcat", "-c")
    start = f"am start -W -n {APP}/.MainActivity"

    shell(start)
    time.sleep(3)
    shot("01-language")
    tap("বাংলা", 3)
    shot("02-permission")
    shell(f"appops set --uid {APP} MANAGE_EXTERNAL_STORAGE allow")
    shell(f"am force-stop {APP}")
    shell(start)
    time.sleep(4)
    shot("03-home")
    shell("input swipe 540 1700 540 500 400")
    time.sleep(1)
    shot("03b-home-below")
    shell("input swipe 540 500 540 1900 400")
    time.sleep(1)
    tap("মেনু")
    shot("04-menu")
    tap("Theme")
    shot("05-theme")
    tap("Dark")
    shot("06-theme-dark")
    back()
    shot("07-home-dark")
    tap("Tools")
    shot("08-tools-dark")
    tap("হোম")
    tap("মেনু")
    tap("Theme")
    tap("রাসবেরি")
    tap("Light")
    back()
    shot("09-home-raspberry")
    tap("Tools")
    tap("Apps")
    shot("10-tools-open")
    tap("ফাইল")
    shot("11-coming")
    tap("হোম")
    tap("মেনু")
    tap("ভাষা")
    tap("English", 3)
    shot("12-home-english")

    log = adb("logcat", "-d", "-s", "AndroidRuntime:E").decode(errors="replace")
    (SHOTS / "crash.txt").write_text(log)
    if APP in log:
        sys.exit("The app crashed:\n" + log)


main()
