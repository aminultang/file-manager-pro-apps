"""Installs the APK on an emulator, walks through the app and saves pictures in shots/."""
import pathlib
import re
import subprocess
import sys
import time
import wave

APP = "com.hridoyit.filemanager"
MAIN = "Internal Storage"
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
            return xml.replace("&#176;", "°")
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


FAILED = []
DOCS = "/sdcard/Documents/File Manager Pro"
PICTURES = "/sdcard/Pictures/File Manager Pro"
MOVIES = "/sdcard/Movies/File Manager Pro"
MUSIC = "/sdcard/Music/File Manager Pro"


def restart():
    shell(f"am force-stop {APP}")
    shell(f"am start -W -n {APP}/.MainActivity")
    time.sleep(2)


def check(name, work):
    """One broken tool must not hide the others."""
    restart()
    try:
        work()
        print("passed:", name)
    except (SystemExit, subprocess.CalledProcessError) as problem:
        shot(f"error-{name}")
        print("FAILED:", name, problem)
        FAILED.append(f"{name}: {problem}")


def seek(label, wait=1.5, last=False):
    """Scrolls down until the label can be seen, then taps it."""
    for _ in range(6):
        if find(label, last):
            return tap(label, wait, last)
        shell("input swipe 25 1500 25 800 300")
        time.sleep(1)
    tap(label, wait, last)


def write(label, text, last=False):
    tap(label, 1, last)
    shell(f"input text '{text}'")
    if "mInputShown=true" in shell("dumpsys input_method"):
        back()


def tool(name, *files, section=None):
    tap("Tools", 2)
    if section:
        closed = {"ZIP ও ফাইল": "ZIP, Rename, Editor, Duplicate", "ভিডিও ও অডিও": "Edit, শব্দ বের করা, Player"}[section]
        for _ in range(3):
            if find(closed):
                tap(closed, 2)
                break
            shell("input swipe 25 1500 25 900 300")
            time.sleep(1)
    seek(name, 3)
    for file in files:
        tap(file, 0.7)


def wait_for(path, seconds=60):
    for _ in range(seconds):
        found = shell(f"ls -d {path} 2>/dev/null || true").strip()
        if found:
            size = shell(f"stat -c %s {path}").split()[0]
            print("ok:", found, size)
            return int(size)
        time.sleep(1)
    sys.exit(f"Never appeared: {path}")


def quote(folder, name):
    return f"'{folder}/{name}'"


def pdf(pages):
    """A small real PDF."""
    objects = ["<</Type/Catalog/Pages 2 0 R>>"]
    kids = " ".join(f"{3 + 2 * i} 0 R" for i in range(pages))
    font = 3 + 2 * pages
    objects.append(f"<</Type/Pages/Count {pages}/Kids[{kids}]>>")
    for i in range(pages):
        text = f"BT /F1 48 Tf 72 700 Td (Page {i + 1}) Tj ET"
        objects.append(f"<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]/Contents {4 + 2 * i} 0 R/Resources<</Font<</F1 {font} 0 R>>>>>>")
        objects.append(f"<</Length {len(text)}>>stream\n{text}\nendstream")
    objects.append("<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>")
    out, places = "%PDF-1.4\n", []
    for number, body in enumerate(objects, 1):
        places.append(len(out))
        out += f"{number} 0 obj{body}endobj\n"
    start = len(out)
    out += f"xref\n0 {len(objects) + 1}\n0000000000 65535 f \n" + "".join(f"{p:010} 00000 n \n" for p in places)
    return (out + f"trailer<</Size {len(objects) + 1}/Root 1 0 R>>\nstartxref\n{start}\n%%EOF").encode()


def samples():
    pathlib.Path("three.pdf").write_bytes(pdf(3))
    with wave.open("tone.wav", "wb") as sound:
        sound.setnchannels(1)
        sound.setsampwidth(2)
        sound.setframerate(44100)
        sound.writeframes(b"".join(int(9000 * ((i // 50) % 2 * 2 - 1)).to_bytes(2, "little", signed=True) for i in range(44100 * 3)))
    push("three.pdf", "/sdcard/Download/three.pdf")
    push("tone.wav", "/sdcard/Music/tone.wav")
    push("shots/05-theme.png", "/sdcard/Pictures/text.png")
    push("shots/05-theme.png", "/sdcard/Pictures/text again.png")
    shell("screenrecord --time-limit 5 --size 720x1600 /sdcard/Movies/clip.mp4 & sleep 1; input keyevent HOME; sleep 5; true")
    shell("content call --uri content://media --method scan_volume --arg external_primary || true")
    time.sleep(3)


def tools_work():
    samples()

    def images_pdf():
        tool("ছবি → PDF", "photo.png", "text.png", "পরের ধাপ (2টি)")
        shot("50-chosen")
        tap("PDF বানান")
        wait_for(f"'{DOCS}'/Images*.pdf")
        time.sleep(1)
        shot("51-made")

    def merge():
        tool("Merge", "three.pdf")
        shell("true")
        found = shell(f"ls '{DOCS}'").split("\n")[0].strip()
        tap(found)
        tap("পরের ধাপ (2টি)")
        tap("এক করুন")
        wait_for(f"'{DOCS}'/Merged*.pdf")

    def split():
        tool("Split", "three.pdf")
        write("পাতা, যেমন 1-3, 5", "2-3")
        tap("আলাদা করুন")
        wait_for(quote(DOCS, "three pages.pdf"))

    def password():
        tool("Password", "three.pdf")
        write("Password", "abc123", last=True)
        shot("52-password")
        tap("Password দিন", last=True)
        wait_for(quote(DOCS, "three locked.pdf"))
        restart()
        tool("Password", "three locked.pdf")
        tap("Password তুলুন")
        write("Password", "abc123", last=True)
        tap("Password তুলুন", last=True)
        wait_for(quote(DOCS, "three locked unlocked.pdf"))

    def compress():
        found = [f.strip() for f in shell(f"ls '{DOCS}'").split("\n") if f.startswith("Images")][0]
        tool("ছোট করা", found)
        tap("সবচেয়ে ছোট")
        tap("ছোট করুন")
        size = wait_for(quote(DOCS, found[:-4] + " small.pdf"))
        before = wait_for(quote(DOCS, found))
        if size >= before:
            sys.exit("The PDF did not get smaller")

    def sign():
        tool("Signature", "three.pdf")
        pad = find("এখানে আঙুল দিয়ে স্বাক্ষর করুন", last=True)
        x1, y1, x2, y2 = map(int, pad.groups())
        shell(f"input swipe {x1 + 150} {y1 + 100} {x2 - 200} {y2 - 100} 500")
        shell(f"input swipe {x1 + 200} {y2 - 120} {x2 - 150} {y1 + 150} 500")
        shot("53-sign")
        tap("পরের ধাপ", 4)
        shot("54-sign-place")
        seek("স্বাক্ষর বসান")
        wait_for(quote(DOCS, "three signed.pdf"))

    def nid():
        tool("NID print")
        shot("55-nid")
        tap("2টা ছবি বাছুন", 3)
        tap("photo.png")
        tap("text.png")
        tap("পরের ধাপ (2টি)")
        wait_for(f"'{DOCS}'/NID*.pdf")

    def ocr():
        tool("ছবির লেখা", "text.png")
        tap("লেখা পড়ুন", 5)
        for _ in range(40):
            if find("Text ফাইল করে রাখুন"):
                break
            time.sleep(2)
        shot("56-ocr")
        seek("Text ফাইল করে রাখুন")
        wait_for(quote(DOCS, "text.txt"))
        print("read:", shell(f"cat '{DOCS}/text.txt'"))

    def resize():
        tool("ছবি ছোট করা", "photo.png", "পরের ধাপ (1টি)")
        tap("ছবি 300×300")
        write("সর্বোচ্চ কত KB (লাগলে)", "15")
        shot("57-resize")
        seek("ছোট করুন")
        if wait_for(quote(PICTURES, "photo small.jpg")) > 15 * 1024:
            sys.exit("The picture is too large")

    def convert():
        tool("Format বদল", "photo.png", "পরের ধাপ (1টি)")
        tap("WEBP")
        tap("বদলান")
        wait_for(quote(PICTURES, "photo.webp"))

    def qr():
        tool("QR code")
        tap("বানান")
        write("লেখা, link বা ফোন নম্বর", "https://hridoyit.com")
        tap("QR code বানান", 3)
        shot("58-qr")
        seek("ছবি Save করুন")
        wait_for(f"'{PICTURES}'/QR*.png")
        time.sleep(3)
        name = shell(f"ls '{PICTURES}'").split("QR", 1)[1].split("\n")[0].strip()
        restart()
        tool("QR code")
        tap("ছবি থেকে পড়ুন", 3)
        tap("QR " + name, 3)
        if not find("https://hridoyit.com"):
            sys.exit("The code was not read")
        shot("59-qr-read")

    def zip_work():
        tap("ফাইল", 2)
        tap("Download", 2)
        hold("three.pdf")
        tap("আরও")
        shot("60-more-tools")
        tap("ZIP করুন", 2)
        write("Password (থাকলে)", "abc123")
        tap("ZIP বানান")
        wait_for(quote("/sdcard/Download", "three.zip"))
        time.sleep(1)
        tap("three.zip", 2)
        shot("61-extract")
        tap("বের করুন", 4)
        if shell("ls -d /sdcard/Download/three 2>/dev/null || true").strip():
            sys.exit("Opened without the password")
        write("Password (থাকলে)", "abc123")
        tap("বের করুন")
        wait_for(quote("/sdcard/Download/three", "three.pdf"))

    def rename():
        shell("cp /sdcard/Download/photo.png /sdcard/Download/a.png; cp /sdcard/Download/photo.png /sdcard/Download/b.png")
        tap("ফাইল", 2)
        tap("Download", 2)
        hold("a.png")
        tap("b.png")
        tap("আরও")
        tap("Batch rename", 2)
        write("নতুন নাম, যেমন Trip", "Trip")
        shot("62-rename")
        tap("Rename")
        wait_for(quote("/sdcard/Download", "Trip 01.png"))
        wait_for(quote("/sdcard/Download", "Trip 02.png"))

    def editor():
        tool("Text editor", section="ZIP ও ফাইল")
        tap("নতুন Text ফাইল", 2)
        tap("তৈরি করুন", 3)
        shell("input tap 500 700; sleep 1; input text 'hello'")
        time.sleep(1)
        shot("63-editor")
        tap("Save", 2)
        if "hello" not in shell(f"cat '{DOCS}/note.txt'"):
            sys.exit("The text was not saved")

    def duplicate():
        tool("Duplicate", section="ZIP ও ফাইল")
        tap("খোঁজা শুরু করুন", 5)
        shot("64-duplicates")
        if not find("text again.png"):
            sys.exit("The copy was not found")

    def video_edit():
        tool("Video edit", "clip.mp4", section="ভিডিও ও অডিও")
        time.sleep(2)
        shot("65-video-edit")
        # The player keeps the screen busy, so that labels cannot be read here: 90°, other sound, tone.wav, 480p, save.
        shell("input tap 249 1811; sleep 2; input tap 707 2068; sleep 5")
        shot("65b-sound")
        shell("input tap 540 530; sleep 3; input swipe 25 1500 25 500 300; sleep 2; input tap 643 2044; sleep 2")
        shot("66-video-edit-below")
        shell("input tap 540 2208")
        wait_for(quote(MOVIES, "clip edited.mp4"), 150)
        time.sleep(3)
        shot("67-video-made")
        restart()
        tool("ভিডিও → Audio", "clip edited.mp4", section="ভিডিও ও অডিও")
        tap("শব্দ বের করুন")
        wait_for(quote(MUSIC, "clip edited.m4a"), 90)

    def video_join():
        tool("ভিডিও জোড়া", "clip.mp4", "clip edited.mp4", "পরের ধাপ (2টি)", section="ভিডিও ও অডিও")
        tap("জোড়া দিন")
        wait_for(f"'{MOVIES}'/Joined*.mp4", 200)

    def player():
        tap("ভিডিও", 3, last=True)
        shot("68-videos")
        tap("clip.mp4", 3)
        shot("69-player")
        size = re.search(r"mCurrentAppOrientation|orientation=(\d)", shell("dumpsys window displays | grep -i 'mCurrentRotation\\|orientation=' || true"))
        print("screen:", size and size.group(0))
        back()
        back()
        tap("অডিও", 3, last=True)
        tap("tone.wav", 3)
        shot("70-music")
        print(shell("dumpsys media_session | grep -A3 filemanager | head -5 || true"))

    def apps():
        tap("Apps", 4, last=True)
        shot("71-apps")
        tap("Settings", 2)
        shot("72-app")
        tap("APK backup")
        wait_for("'/sdcard/Download/File Manager Pro'/*.apk*", 90)

    def cleaner():
        tap("Cleaner", 5)
        shot("73-cleaner")
        seek("বড় ফাইল", 3)
        back()
        seek("APK ফাইল", 3)
        shot("74-apk-files")

    for work in (images_pdf, merge, split, password, compress, sign, nid, ocr, resize, convert, qr, zip_work, rename,
                 editor, duplicate, video_edit, video_join, player, apps, cleaner):
        check(work.__name__, work)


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
    tap("SD Card", 2)
    tap("Documents", 2)
    tap("এখানে রাখুন (1টি)", 4)
    shot("42-on-sd")
    expect(f"{card}/Documents/Land deed.pdf")
    expect("/sdcard/Download/Land deed.pdf", there=False)
    hold("Land deed.pdf")
    tap("Delete")
    tap("Delete", 3)
    expect(f"{card}/Documents/Land deed.pdf", there=False)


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
    tap("হোম")
    check("tools", tools_work)
    restart()
    file_work()
    sd_card_work()
    shell(f"am force-stop {APP}")
    shell(start)
    time.sleep(3)
    tap("মেনু")
    tap("ভাষা")
    tap("English", 3)
    shot("12-home-english")

    shell(f"appops set {APP} GET_USAGE_STATS allow")
    tap("Apps", 4)
    shot("75-apps-full")
    if FAILED:
        (SHOTS / "log.txt").write_text(adb("logcat", "-d").decode(errors="replace")[-400000:])
        (SHOTS / "failed.txt").write_text("\n".join(FAILED))

    log = adb("logcat", "-d", "-s", "AndroidRuntime:E").decode(errors="replace")
    (SHOTS / "crash.txt").write_text(log)
    if APP in log:
        sys.exit("The app crashed:\n" + log)
    if FAILED:
        sys.exit("\n".join(FAILED))


main()
