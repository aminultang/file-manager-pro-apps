# File Manager Pro

Android file manager in Bangla and English, by hridoyit.com.

- **Download:** the newest `FileManagerPro.apk` is on the [Releases](../../releases) page.
- **Needs:** Android 8.0 or newer.

## Steps

1. **Base** – home, menu, 5 themes, dark mode, Bangla / English, APK builds *(this version)*
2. **Files** – browser, copy / move / delete / rename, SD card, search, recycle bin
3. **Cleaner and apps** – large files, duplicates, APK backup
4. **PDF, images, ZIP** – all PDF and image tools, QR, ZIP / RAR
5. **Vault and media** – PIN, fingerprint, players, video edit, video to MP3
6. **Transfer and cloud** – PC, phone to phone, Google Drive, FTP
7. **Licensed version** – with a hridoyit.com licence key

## Build

Every push to `main` builds a signed APK on GitHub Actions. To build on a computer: `./gradlew assembleRelease` (JDK 17).

The signing key is kept in the repository secrets `SIGNING_KEYSTORE_BASE64` and `SIGNING_PASSWORD`. It must never be lost or committed: without it, new versions cannot update installed ones.

## Font

Anek Bangla, under the SIL Open Font License 1.1 (see `licenses/AnekBangla-OFL.txt`).
