"""Installs the APK on an emulator, walks through the app and saves pictures in shots/."""
import pathlib
import re
import subprocess
import sys
import time

APP = "com.hridoyit.filemanager"
MAIN = "Main storage"
SEARCH = "খুঁজুন"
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


def find(label, last=False):
    pattern = r'(?:text|content-desc)="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % re.escape(label)
    found = list(re.finditer(pattern, nodes()))
    return (found[-1] if last else found[0]) if found else None


def tap(label, wait=1.5, last=False):
    for _ in range(10):
        found = find(label, last)
        if found:
            x1, y1, x2, y2 = map(int, found.groups())
            shell(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
            time.sleep(wait)
            return
        time.sleep(1)
    shot("error")
    sys.exit(f"Not on the screen: {label}")


def hold(label):
    found = find(label)
    if not found:
        shot("error")
        sys.exit(f"Not on the screen: {label}")
    x1, y1, x2, y2 = map(int, found.groups())
    x, y = (x1 + x2) // 2, (y1 + y2) // 2
    shell(f"input swipe {x} {y} {x} {y} 900")
    time.sleep(1)


def expect(path, there=True):
    """Checks the real file, not only what the app shows."""
    for _ in range(10):
        if (shell(f"[ -e '{path}' ] && echo yes || true").strip() == "yes") == there:
            print("ok:", path, "exists" if there else "is gone")
            return
        time.sleep(1)
    shot("error")
    sys.exit(f"Expected {path} to {'exist' if there else 'be gone'}")


def add_sd_card():
    """A small virtual SD card, to test two storages."""
    shell("sm set-virtual-disk true")
    for _ in range(20):
        disk = shell("sm list-disks").strip()
        if disk:
            shell(f"sm partition {disk.split()[0]} public")
            break
        time.sleep(1)
    for _ in range(30):
        found = re.search(r"public:\S+ mounted (\S+)", shell("sm list-volumes public"))
        if found:
            return "/storage/" + found.group(1)
        time.sleep(1)
    print("no SD card:", shell("sm list-disks"), shell("sm list-volumes all"))
    return None


def file_work():
    d = "/sdcard/Download"
    tap("ফাইল", 2)
    shot("20-files")
    tap("Download", 2)
    shot("21-download")
    hold("Land deed.pdf")
    shot("22-selected")
    tap("Copy")
    tap(MAIN)
    tap("Music")
    shot("23-paste")
    tap("এখানে রাখুন (1টি)", 3)
    shot("24-pasted")
    expect("/sdcard/Music/Land deed.pdf")
    expect(f"{d}/Land deed.pdf")
    tap("নতুন ফোল্ডার")
    shell("input text Bills")
    shot("25-new-folder")
    tap("তৈরি করুন", 2)
    expect("/sdcard/Music/Bills")
    hold("Land deed.pdf")
    tap("Move")
    tap("Bills", 2)
    tap("এখানে রাখুন (1টি)", 3)
    expect("/sdcard/Music/Bills/Land deed.pdf")
    expect("/sdcard/Music/Land deed.pdf", there=False)
    hold("Land deed.pdf")
    tap("আরও")
    shot("26-more")
    tap("Rename")
    shell("input text Old")
    shot("27-rename")
    tap("Rename", 2, last=True)
    expect("/sdcard/Music/Bills/Old.pdf")
    hold("Old.pdf")
    tap("আরও")
    tap("বিস্তারিত", 2)
    shot("28-details")
    tap("ঠিক আছে")
    tap("আরও")
    tap("Favourite-এ রাখুন")
    hold("Old.pdf")
    tap("Delete")
    shot("29-delete")
    tap("Delete", 2)
    expect("/sdcard/Music/Bills/Old.pdf", there=False)
    shot("30-empty")
    tap("হোম", 2)
    tap("মেনু")
    tap("Recycle Bin", 2)
    shot("31-bin")
    tap("Old.pdf")
    shot("32-bin-item")
    tap("ফিরিয়ে আনুন", 2)
    expect("/sdcard/Music/Bills/Old.pdf")
    shot("33-bin-empty")
    back()
    tap("মেনু")
    tap("Favourite", 2)
    shot("34-favourite")
    back()
    tap(SEARCH, 2)
    shell("input text deed")
    time.sleep(3)
    shot("35-search")
    tap("Land deed.pdf", 3)
    shot("36-opened")
    shell(f"am start -n {APP}/.MainActivity")
    time.sleep(2)
    back()
    back()
    tap("হোম") if find("হোম") else None
    tap("ছবি", 3, last=True)
    shot("37-images")
    back()


def sd_card_work():
    card = add_sd_card()
    if not card:
        return
    shell(f"am force-stop {APP}")
    shell(f"am start -W -n {APP}/.MainActivity")
    time.sleep(4)
    shot("40-home-sd")
    tap("ফাইল", 2)
    shot("41-files-sd")
    tap("Download", 2)
    hold("Land deed.pdf")
    tap("Move")
    tap(MAIN)
    tap("SD card", 2)
    tap("এখানে রাখুন (1টি)", 4)
    shot("42-on-sd")
    expect(f"{card}/Land deed.pdf")
    expect("/sdcard/Download/Land deed.pdf", there=False)
    hold("Land deed.pdf")
    tap("Delete")
    tap("Delete", 3)
    expect(f"{card}/Land deed.pdf", there=False)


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
    # The slow emulator's own apps sometimes stop responding; their messages must not cover ours.
    shell("settings put global hide_error_dialogs 1")
    shell("am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS || true")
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
    tap("Cleaner")
    shot("11-coming")
    tap("হোম")
    file_work()
    sd_card_work()
    shell(f"am force-stop {APP}")
    shell(start)
    time.sleep(3)
    tap("মেনু")
    tap("ভাষা")
    tap("English", 3)
    shot("12-home-english")

    log = adb("logcat", "-d", "-s", "AndroidRuntime:E").decode(errors="replace")
    (SHOTS / "crash.txt").write_text(log)
    if APP in log:
        sys.exit("The app crashed:\n" + log)


main()
