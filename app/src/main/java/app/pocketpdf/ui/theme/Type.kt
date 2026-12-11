package app.pocketpdf.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.pocketpdf.R

/**
 * Brutalist type pairing, bundled in the APK (no network, no Google Play services needed).
 *
 *  - Archivo Black: one heavy, wide grotesque weight for headings, titles and anything that
 *    should hit like a stamp. Declared as Black so Compose never fakes a bold on top of it.
 *  - JetBrains Mono: tabular, engineered-looking mono for labels, chips, metadata and captions.
 *
 * Both are SIL Open Font License 1.1; the licence texts ship in assets/licenses/.
 */
val DisplayFont = FontFamily(
    Font(R.font.archivo_black, FontWeight.Black),
)

val MonoFont = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
)

/**
 * Reading text (descriptions, dialogs, long strings). Left on the system sans on purpose so long
 * lines and every script the app supports (Devanagari, Bengali, Tamil, ...) stay legible.
 * Swap this to [MonoFont] for a fully mono, terminal-brutalist look.
 */
val BodyFont: FontFamily = FontFamily.Default
