package app.pocketpdf.core

import android.content.Context
import app.pocketpdf.engine.ocr.OcrLanguage
import app.pocketpdf.engine.scan.ScanFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode(val label: String) { System("Follow the phone"), Light("Light"), Dark("Dark (AMOLED black)") }

enum class PageTransition(val label: String) {
    HorizontalSwipe("Horizontal swipe"),
    VerticalScroll("Vertical scroll"),
    PageFlip3D("3D page flip"),
}

enum class ReadingTheme(val label: String) {
    Original("Original"),
    Sepia("Sepia"),
    Dark("Dark"),
    WarmPaper("Warm paper"),
}

/** Small preferences kept in SharedPreferences (no extra library needed). */
class SettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("pocketpdf_settings", Context.MODE_PRIVATE)

    private val themeFlow = MutableStateFlow(readTheme())
    val theme: StateFlow<ThemeMode> = themeFlow

    private val pageTransitionFlow = MutableStateFlow(readPageTransition())
    val pageTransition: StateFlow<PageTransition> = pageTransitionFlow

    private val readingThemeFlow = MutableStateFlow(readReadingTheme())
    val readingTheme: StateFlow<ReadingTheme> = readingThemeFlow

    private val flipSoundFlow = MutableStateFlow(prefs.getBoolean(KEY_FLIP_SOUND, true))
    val flipSoundEnabled: StateFlow<Boolean> = flipSoundFlow

    private val hapticFlow = MutableStateFlow(prefs.getBoolean(KEY_HAPTIC, true))
    val hapticEnabled: StateFlow<Boolean> = hapticFlow

    private val twoPageFlow = MutableStateFlow(prefs.getBoolean(KEY_TWO_PAGE, false))
    val twoPageMode: StateFlow<Boolean> = twoPageFlow

    private val reduceMotionFlow = MutableStateFlow(prefs.getBoolean(KEY_REDUCE_MOTION, false))
    val reduceMotion: StateFlow<Boolean> = reduceMotionFlow

    private fun readTheme(): ThemeMode =
        ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY_THEME, null) } ?: ThemeMode.System

    private fun readPageTransition(): PageTransition =
        PageTransition.entries.firstOrNull { it.name == prefs.getString(KEY_TRANSITION, null) }
            ?: PageTransition.VerticalScroll

    private fun readReadingTheme(): ReadingTheme =
        ReadingTheme.entries.firstOrNull { it.name == prefs.getString(KEY_READING_THEME, null) }
            ?: ReadingTheme.Original

    fun setTheme(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        themeFlow.value = mode
    }

    fun setPageTransition(transition: PageTransition) {
        prefs.edit().putString(KEY_TRANSITION, transition.name).apply()
        pageTransitionFlow.value = transition
    }

    fun setReadingTheme(theme: ReadingTheme) {
        prefs.edit().putString(KEY_READING_THEME, theme.name).apply()
        readingThemeFlow.value = theme
    }

    fun setFlipSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FLIP_SOUND, enabled).apply()
        flipSoundFlow.value = enabled
    }

    fun setHapticEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTIC, enabled).apply()
        hapticFlow.value = enabled
    }

    fun setTwoPageMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TWO_PAGE, enabled).apply()
        twoPageFlow.value = enabled
    }

    fun setReduceMotion(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCE_MOTION, enabled).apply()
        reduceMotionFlow.value = enabled
    }

    var defaultFilter: ScanFilter
        get() = ScanFilter.entries.firstOrNull { it.name == prefs.getString(KEY_FILTER, null) } ?: ScanFilter.Original
        set(value) = prefs.edit().putString(KEY_FILTER, value.name).apply()

    var ocrLanguage: OcrLanguage
        get() = OcrLanguage.fromName(prefs.getString(KEY_OCR, null))
        set(value) = prefs.edit().putString(KEY_OCR, value.name).apply()

    var autoCapture: Boolean
        get() = prefs.getBoolean(KEY_AUTO, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO, value).apply()

    var showGrid: Boolean
        get() = prefs.getBoolean(KEY_GRID, false)
        set(value) = prefs.edit().putBoolean(KEY_GRID, value).apply()

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_FILTER = "default_filter"
        const val KEY_OCR = "ocr_language"
        const val KEY_AUTO = "auto_capture"
        const val KEY_GRID = "show_grid"
        const val KEY_TRANSITION = "page_transition"
        const val KEY_READING_THEME = "reading_theme"
        const val KEY_FLIP_SOUND = "flip_sound"
        const val KEY_HAPTIC = "haptic"
        const val KEY_TWO_PAGE = "two_page"
        const val KEY_REDUCE_MOTION = "reduce_motion"
    }
}
