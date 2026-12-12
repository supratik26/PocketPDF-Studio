<div align="center">
  <img src="./design/pocketpdf-icon.svg" alt="PocketPDF Studio icon" width="76" height="76" />
  <h1>PocketPDF Studio</h1>
  <p>
    A personal, offline-first Android PDF scanner, reader, and 26-tool document studio.<br />
    Built in pure Kotlin + Jetpack Compose — zero accounts, zero ads, zero telemetry.
  </p>
  <p>
    <a href="https://github.com/supratik26/PocketPDF-Studio/releases/tag/latest"><strong>Download Latest APK →</strong></a>
    &nbsp;·&nbsp;
    <a href="https://github.com/supratik26/PocketPDF-Studio/actions/workflows/build.yml">
      <img src="https://github.com/supratik26/PocketPDF-Studio/actions/workflows/build.yml/badge.svg" alt="Build APK Status" align="center" />
    </a>
  </p>
</div>

---

## Overview

**PocketPDF Studio** combines a Studio Paper UI redesign (Archivo Black + JetBrains Mono, true-black AMOLED dark mode, spring-driven `Motion` system) with an all-local document engine (`minSdk 26`, `compileSdk 36`).

### Core Modules

| Area | Highlights |
| :--- | :--- |
| **Library** | Folder hierarchy, search, tag chips, favourites, 30-day auto-purged Trash (`WorkManager`), thumbnail generation, external `ACTION_VIEW` PDF support, library backup & restore |
| **CameraX Scanner** | Pure-Kotlin contour page detector (`ScanEngine.kt` — no OpenCV dependency), auto-capture, torch, grid, gallery import, 4-corner perspective warp, Original / Grayscale / B&W / Lighten filters |
| **Reader** | Pinch zoom (`25%–500%`), horizontal swipe, vertical scroll, 3D paper-curl page flip with optional sound & haptics, 4 reading themes (Original, Sepia, Dark, Warm Paper), two-page layout, thumbnail scrubber, outline & search, TTS reading, one-step Undo |
| **Offline OCR & QR** | Bundled ML Kit Latin & Devanagari OCR + Tesseract support for Bengali, Tamil, Telugu, Gujarati, Kannada, Malayalam & Urdu; QR/barcode scanner parsing UPI, Wi-Fi, and links |

---

## 26-Tool Studio (`ToolsScreen`)

- **Edit & Organize:** Merge PDFs, Split Pages (visual picker), Compress (image re-encoder + size estimator), Watermark & Background tint, Page Numbers / Headers & Footers, Extract Images, Repair PDF, Searchable OCR
- **Convert From PDF:** PDF to Word (`.docx`), PDF to Excel (`.xlsx`), PDF to PPT (`.pptx`), PDF to PNG Images, Stitched Long Image, Plain Text
- **Convert To PDF:** Office (`.docx`, `.xlsx`, `.pptx`) to PDF, Images to PDF, Text to PDF, Web / Cloud URL import
- **Security & Sign:** Lock PDF (open/owner permissions), Unlock PDF, PKCS#12 `.p12` Digital Cert signing, Signature & Initials wallet
- **Utilities:** QR Scanner (UPI, Wi-Fi, links), ID & Passport Photo maker (`2×2 in`, `35×45 mm`, `2×2.5 cm`, `600×600 px @ 300 dpi`, plus `4×6 in` print sheet)

---

## Engineering & Design Notes

- **In-place edits with Undo:** Rotate, delete, organize, compress, watermark, and sign keep the previous PDF version for one-step **Undo last change**. Tools-screen workflows output a **new** document without mutating the source file.
- **Pure-Kotlin page detection:** Avoids a ~15 MB native OpenCV dependency (`engine/scan/ScanEngine.kt`). Thresholds the frame, detects the largest contour, falls back gracefully to full-frame bounds, and exposes draggable corner handles.
- **Additional Indian OCR scripts:** Because the app avoids network permissions by default, `.traineddata` packs (e.g., `ben.traineddata` from `tessdata_fast`) can be imported locally via **Settings → Text recognition → Import**.
- **Password-protected PDFs:** Locked outputs are exported directly for sharing/saving since Android's `PdfRenderer` cannot preview encrypted files. **Unlock PDF** imports unlocked copies into your library.
- **Look & feel:** `Archivo Black` headings and `JetBrains Mono` metadata chips (`assets/licenses/`), system sans body text for multi-script clarity, true-black AMOLED canvas, and unified `Motion.kt` spring/reduced-motion tokens. Adaptive launcher icons and `design/pocketpdf-icon.svg` regenerate from `python3 tools/gen_icon.py`.

---

## Download & Build

### Install Prebuilt APK

1. Open [**Releases → Pocket PDF, latest build**](https://github.com/supratik26/PocketPDF-Studio/releases/tag/latest) and download `app-debug.apk`.
2. Allow **"Install unknown apps"** when prompted by Android.
3. Every CI build uses the committed throwaway `keystore/debug.keystore` so update installs preserve your local library (do not reuse that debug keystore for Play Store signing).

### Build Locally

Open the repository in Android Studio (JDK 17, Android SDK 36) or run Gradle directly:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

### Pinned Toolchain

- `compileSdk` / `targetSdk`: `36` (`minSdk 26`)
- Kotlin `2.2.20` + KSP `2.2.20-2.0.4` · AGP `8.11.1` · Gradle `8.14.3`
- Jetpack Compose BOM `2025.08.00` · Room `2.7.1` · WorkManager `2.10.0` · Coil `2.7.0`
- CameraX `1.4.2` · PdfBox-Android `2.0.27.0` · ML Kit Text `16.0.1` / Barcode `17.3.0` · Tesseract4Android `4.7.0`
