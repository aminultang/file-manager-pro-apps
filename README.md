# File Manager Pro

Android file manager in Bangla and English, by hridoyit.com.

- **Download:** the newest `FileManagerPro.apk` is on the [Releases](../../releases) page.
- **Needs:** Android 8.0 or newer.

## Steps

1. **Base** – home, menu, 5 themes, dark mode, Bangla / English, APK builds *(done)*
2. **Files** – browser, copy / move / delete / rename, SD card, search, recycle bin, favourites *(done)*
3. **Cleaner and apps** – large files, duplicates, APK backup *(done)*
4. **PDF, images, ZIP** – all PDF and image tools, QR, ZIP / RAR *(done)*
5. **Media** – players, video edit, sound from video *(done)*; **Vault** – PIN, fingerprint
6. **Transfer and cloud** – PC, phone to phone, Google Drive, FTP
7. **Licensed version** – with a hridoyit.com licence key

## Build

Every push to `main` builds a signed APK on GitHub Actions. To build on a computer: `./gradlew assembleRelease` (JDK 17).

`keystore/personal.jks` is a shared key for the owner's own build only. It lets a new APK install over the old one and is not a secret. The licensed version will use its own secret key, which must never be committed.

## Font

Anek Bangla, under the SIL Open Font License 1.1 (see `licenses/AnekBangla-OFL.txt`).
