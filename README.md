# GlissRead

**A modern, Liquid Glass book & document reader for Android — built with Kotlin, Jetpack Compose, and Material 3.**

Developed by **Gideongeny Labs** ([Google Play Store](https://play.google.com/store/apps/developer?id=Gideongeny+Labs)).

---

## Features

### Multi-Format Reading
- **EPUB2 / EPUB3** — Powered by Readium Kotlin Toolkit with rich typography, custom fonts, reading themes, footnotes, search, highlights, notes, and read-aloud TTS.
- **PDF** — Native `PdfRenderer` reader with pinch-to-zoom, page scrubber, and instant page jump.
- **CBZ / Comics** — Smooth native comic & manga viewer with page-by-page navigation.
- **TXT, Markdown (`.md`), HTML, DOCX** — Automatic on-device conversion into EPUB3 via `UniversalDocumentConverter`, bringing full typography, bookmarks, and highlights to every document.

### Library & Free Book Discovery
- **5-Tab Navigation**: **Home** (reading dashboard & onboarding), **Library** (Classic, Shelves, List, Series views), **Explore** (catalog browser), **Stats** (reading analytics & streaks), and **Settings**.
- **Built-In Free Catalogs (OPDS)**: Standard Ebooks, Project Gutenberg, ManyBooks, Gallica, and Textos.info.
- **Self-Hosted & Cloud Sync**: Calibre-web, Komga, OPDS, KOReader Sync, Google Drive backup, and Hardcover tracking.
- **E-Ink Mode**: Automatically switches to high-contrast flat monochrome/colour surfaces without gradients or shadows on e-paper devices.

### Liquid Glass Design
- Frosted Arctic Frost (light) & Liquid Obsidian Aurora (dark) palettes.
- Translucent floating navigation dock with soft fade scrim and spring press physics.
- Format badges (`PDF`, `CBZ`, `DOCX`, `MD`, `TXT`) and luminous reading progress bars.

---

## Tech Stack
- **Language**: Kotlin 2.4+
- **UI**: Jetpack Compose + Material 3 + Navigation 3
- **Reader Engine**: Readium Kotlin Toolkit 3.4, Android `PdfRenderer`
- **Persistence**: Room + Jetpack DataStore
- **Networking**: OkHttp 5, Jsoup
- **Widgets**: Jetpack Glance

---

## Building from Source

### Prerequisites
- JDK 21
- Android SDK (compileSdk 37, minSdk 26)

### Build Commands
```powershell
# Debug APK (FOSS flavor — no proprietary Play dependencies)
.\gradlew assembleFossDebug

# Debug APK (Play flavor)
.\gradlew assemblePlayDebug

# Signed Release APK & Play Console AAB (requires keystore.properties)
.\gradlew bundlePlayRelease assemblePlayRelease assembleFossRelease
```

### Release Signing
Create `keystore.properties` in the project root (gitignored):
```properties
storeFile=glissread-release.jks
storePassword=your-store-password
keyAlias=glissread
keyPassword=your-key-password
```

---

## License

GlissRead is released under the [MIT License](LICENSE).
