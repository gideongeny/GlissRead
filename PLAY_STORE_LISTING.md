# GlissRead — Google Play Console Deployment Guide

**Package Name (`applicationId`):** `com.glissread.app`  
**Developer Account:** Gideongeny Labs (`https://play.google.com/store/apps/developer?id=Gideongeny+Labs`)  
**Current Version:** `1.0.0` (`versionCode = 1`)  
**Min SDK:** 26 (Android 8.0) | **Target SDK:** 37

---

## Build Artifacts

| Artifact | Purpose | Path |
|---|---|---|
| **Play Console App Bundle (`.aab`)** | Upload to Google Play Console (Internal / Closed / Production) | `app/build/outputs/bundle/playRelease/app-play-release.aab` |
| **Play Release APK (`.apk`)** | Direct sideload / testing of minified Play build | `app/build/outputs/apk/play/release/app-play-release.apk` |
| **FOSS Release APK (`.apk`)** | Direct sideload / GitHub Release (no Play Services/ML Kit) | `app/build/outputs/apk/foss/release/app-foss-release.apk` |

---

## Store Listing Copy

- **App Name:** `GlissRead – Book & Document Reader`
- **Short Description (≤80 chars):**
  `Read EPUB, PDF, comics & docs with a sleek Liquid Glass design.`
- **Full Description:**
  GlissRead by Gideongeny Labs is a fast, distraction-free reader for all your books, comics, and documents.

  **Read Every Format**
  • EPUB2 & EPUB3 with customizable fonts, themes, margins, footnotes, highlights, and read-aloud TTS
  • Native PDF reader with smooth zoom and page navigation
  • CBZ comic & manga reader
  • Automatic on-device conversion for DOCX, Markdown, HTML, and TXT

  **Discover & Sync**
  • Browse free public-domain libraries including Standard Ebooks and Project Gutenberg
  • Connect to Calibre-web, Komga, OPDS catalogs, and KOReader Sync
  • Track your reading time, daily streaks, and completion stats

  **Designed for Comfort**
  • Liquid Glass dark & light themes
  • Dedicated high-contrast E-Ink mode for e-paper tablets and phones
  • Local-first privacy — your books and notes stay on your device

- **Category:** Books & Reference
- **Tags / Keywords:** epub reader, pdf reader, ebook reader, comic reader, cbz reader, offline book reader, opds, calibre

---

## Play Console Checklist

1. Upload `app/build/outputs/bundle/playRelease/app-play-release.aab` to **Release → Testing / Production**.
2. Keep `glissread-release.jks` and `keystore.properties` backed up securely (never commit them to GitHub).
3. Link `PRIVACY_POLICY.md` (raw GitHub URL or hosted page) under **App Content → Privacy Policy**.
4. In **Data Safety**, declare optional Google Drive app-data backup and no third-party data sale.
