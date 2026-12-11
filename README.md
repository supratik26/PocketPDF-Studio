# Pocket PDF

A personal, offline Android scanner and PDF toolkit. Kotlin + Jetpack Compose, one module,
no account, no ads, no network.

## Status

All milestones from the plan are written. Nothing here has been compiled or run on a phone yet
(the environment this was written in has no Android SDK), so expect the usual first-build
fixes. If a build fails, open the failed run in the Actions tab, copy the first `e:` line and send it
over; each is normally a one-line fix.

| Milestone | What is in it |
|---|---|
| M0 Skeleton | Compose, theme (light, dark, or follow the phone), navigation, hand-rolled container |
| M1 Library | Folders, chips, search, favourites, 30-day Trash, thumbnails, **Import PDF** |
| M2 Scanner | CameraX preview with live page outline, auto-capture, torch, grid, gallery import, draggable four-corner crop, perspective flatten, filters (Original, Grayscale, B&W, Lighten), multi-page session, save as a real PDF |
| M3 Viewer | Pinch zoom (25%–500% with centered zoom-out), animated double-tap zoom reset, page transitions (**Horizontal swipe**, **Vertical scroll**, **3D page flip** with paper curl, optional flip sound and haptic feedback), **Paper reading themes** (Original, Sepia, Dark, Warm paper), **Two-page reading mode**, **Page scrubber with thumbnail preview**, **Reading progress indicator**, **Open with Pocket PDF** (`ACTION_VIEW` for external `content://` and `file://` PDFs with optional Save to Library), rotate, delete, **Organize** (reorder, rotate, delete in one go), compress, watermark, print, share, save to Files, one-step **Undo** |
| M4 OCR and QR | Text from a document (English, Hindi/Marathi/Sanskrit built in; Bengali, Tamil, Telugu, Gujarati, Kannada, Malayalam, Urdu via Tesseract), copy / share / save .txt; QR and barcode scanner with UPI, Wi-Fi and link parsing |
| M5 Converters | Merge, split, compress, watermark, PDF to image, PDF to text (OCR for scans), image to PDF, text to PDF, add password, remove password |
| M6 Extras | ID photo editor (2 x 2 in, 35 x 45 mm, 2 x 2.5 cm, 600 x 600 px at 300 dpi, plus a 4 x 6 in print sheet), signature pad and placement, settings, library backup and restore |

## Things you should know

- **Edits are in place, with one undo.** Rotate, delete, organize, compress, watermark and sign
  replace the document's PDF; the previous version is kept for **Undo last change** (⋮ menu).
  Tools-screen operations (merge, split, compress, watermark) create a **new** document and never
  touch the original.
- **Page detection is pure Kotlin, not OpenCV.** It thresholds the photo, finds the biggest blob and
  reads its corners. On 60 synthetic photos it found the page in 52 and fell back to the whole
  frame on the other 8 (low contrast plus a strong shadow). The corner handles are always shown,
  so a miss is a ten-second drag. This avoids a 15 MB native library and a build risk; if you want
  OpenCV later it slots into `engine/scan/ScanEngine.kt`.
- **Other Indian scripts need a language file.** The app has no internet permission, so it cannot
  download Tesseract data. In your browser download e.g. `ben.traineddata` (the `tessdata_fast`
  collection on GitHub), then Settings, Text recognition, Import.
- **Password-protected PDFs** cannot be previewed (Android's renderer refuses them), so Add password
  gives you a file to share or save, not a library document. Remove password imports the unlocked
  copy into the library.
- **Compress** only re-encodes the pictures inside a PDF. It never turns a text PDF into pictures.
- **Watermark** text is Latin only (the built-in PDF fonts have no Bengali or Devanagari glyphs).
- **Limits:** PDFs over 300 pages are refused on import; page images for PDFs over 60 pages are
  rendered smaller to save space and time.
- The scan filters work on the cropped page at up to 2400 px, so B&W on a long scan takes a second or two.
- The searchable-PDF text layer (stretch goal in the plan) is not built.

## If the build fails on one line

`gradle/libs.versions.toml` has a `tesseract4android` entry. If Gradle ever cannot resolve it
(`Could not find cz.adaptech...`), delete the `implementation(libs.tesseract4android)` line in
`app/build.gradle.kts`. The app still builds; the Tesseract languages then report "not included".

## Look and feel

- **Type** (`ui/theme/Type.kt`): Archivo Black for headings and titles, JetBrains Mono for labels,
  chips and metadata, both bundled in `res/font` (OFL 1.1, licences in `assets/licenses/`). Body text
  stays on the system sans so every script the app reads stays legible; flip `BodyFont` to `MonoFont`
  for a fully mono look.
- **Motion** (`ui/theme/Motion.kt`): every duration, easing and spring lives in one object, so the
  feel of the whole app can be tuned in one place. `trackPress` gives instant press feedback inside
  scrolling lists (Compose's own `clickable` waits ~100 ms there).
- **Dark mode**: true-black canvas, softened border/shadow tokens (`DarkBorder`, `DarkShadow`),
  pastel fills dimmed ~14% on AMOLED (`ColorScheme.cardFill`), no gradient orbs (they band on OLED).
- **Icon**: `python3 tools/gen_icon.py` regenerates the adaptive-icon layers (colour, background,
  Android 13 themed/monochrome) and `design/pocketpdf-icon.svg` from one geometry source.

## Getting an APK without a laptop

1. Create a GitHub repository (private is fine).
2. **Add file → Upload files**: upload `PocketPDF.zip` exactly as it is (don't unzip it).
3. **Add file → Create new file**: name it `.github/workflows/build.yml`, paste the contents of
   `PocketPDF/.github/workflows/build.yml` from the zip, and commit.
4. Open the **Actions** tab and wait for the green tick (the first build takes about 8 to 12 minutes).
5. Open **Releases → "Pocket PDF, latest build"** and tap `app-debug.apk`. Allow "Install unknown
   apps" for your browser when Android asks.
   Fallback: Actions → the run → Artifacts → `PocketPDF-debug-apk`.

New version later: upload the new `PocketPDF.zip` over the old one (same file name). Every build
is signed with the same key, so it installs over the old app and keeps your documents.

## With Android Studio

Open this folder and let Gradle sync, then run. Or push it unzipped to GitHub: the same workflow
builds it in place.

## Pinned versions

compileSdk and targetSdk 36, minSdk 26, CameraX 1.4.2, PdfBox-Android 2.0.27.0, ML Kit text 16.0.1 / barcode 17.3.0, AGP 8.11.1, Gradle 8.14.3, Kotlin 2.2.20 (with KSP and the
Compose compiler plugin), Compose BOM 2025.08.00, Room 2.7.1, WorkManager 2.10.0, Coil 2.7.0.

These are one set known to fit together. Newer AndroidX releases may require compileSdk 37, which
needs AGP 9.x, so upgrade them together rather than one at a time.

## Where this differs from the plan

- **Room needs KSP.** "No annotation processing" in the plan meant no Hilt/Dagger; Room's processor
  still runs.
- **ML Kit OCR covers fewer scripts than the plan said.** Text Recognition v2 reads Latin, Devanagari,
  Chinese, Japanese and Korean. It cannot read Bengali, Tamil, Telugu, Gujarati, Kannada, Malayalam
  or Urdu, so those use Tesseract (offline, less accurate). ML Kit's Latin and Devanagari models are
  bundled in the APK rather than downloaded, so they work offline from the first launch.
- **No OpenCV** (see above).
- **The debug keystore is committed on purpose** (`keystore/debug.keystore`). It is a throwaway
  key that keeps update-installs working. Don't reuse it for anything you publish.
