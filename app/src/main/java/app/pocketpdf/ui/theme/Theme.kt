package app.pocketpdf.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = InkBlack,
    onPrimaryContainer = SurfaceLightSolid,
    secondary = StudioSage,
    onSecondary = Color.White,
    secondaryContainer = Color(0x1F387556),
    onSecondaryContainer = InkBlack,
    tertiary = PastelPeriwinkle,
    onTertiary = InkBlack,
    background = PaperLight,
    onBackground = InkBlack,
    surface = SurfaceLightSolid,
    onSurface = InkBlack,
    surfaceVariant = SurfaceLightSecondary,
    onSurfaceVariant = InkMuted,
    outline = BorderLightStrong,
    outlineVariant = BorderLightHairline,
    surfaceContainerLowest = SurfaceLightSolid,
    surfaceContainerLow = Color(0xFFFAF8F4),
    surfaceContainer = SurfaceLightSecondary,
    surfaceContainerHigh = Color(0xFFE5E0D5),
    surfaceContainerHighest = Color(0xFFDDD7CA),
    error = StudioCoral,
    onError = Color.White,
)

private val AmoledColors = darkColorScheme(
    primary = PrimaryBlueDark,
    onPrimary = Color(0xFF0B1220),
    primaryContainer = InkPaper,
    onPrimaryContainer = InkBlack,
    secondary = StudioSageDark,
    onSecondary = Color(0xFF0A1610),
    secondaryContainer = Color(0x296BB48E),
    onSecondaryContainer = InkPaper,
    tertiary = PastelRose,
    onTertiary = InkBlack,
    background = AmoledBlack,
    onBackground = InkPaper,
    surface = AmoledSurface,
    onSurface = InkPaper,
    surfaceVariant = AmoledSurfaceVariant,
    onSurfaceVariant = InkPaperMuted,
    outline = BorderDarkStrong,
    outlineVariant = BorderDarkHairline,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = Color(0xFF0E0E11),
    surfaceContainer = AmoledSurface,
    surfaceContainerHigh = AmoledSurfaceVariant,
    surfaceContainerHighest = Color(0xFF25252B),
    scrim = Color(0xCC000000),
    error = StudioCoralDark,
    onError = InkBlack,
)

/** Generously rounded Studio Paper geometry across buttons, cards, dialogs, and sheets. */
private val PocketShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val PocketTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.35).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = MonoFont,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = MonoFont,
        fontWeight = FontWeight.Bold,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = MonoFont,
        fontWeight = FontWeight.Bold,
        fontSize = 10.5.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun PocketPdfTheme(
    darkTheme: Boolean = false,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
        MaterialTheme(
            colorScheme = if (darkTheme) AmoledColors else LightColors,
            shapes = PocketShapes,
            typography = PocketTypography,
            content = content,
        )
    }
}

/** True for OLED Ink dark mode. */
val ColorScheme.isDark: Boolean
    get() = background.luminance() < 0.1f

val ColorScheme.hairlineBorder: Color
    get() = if (isDark) BorderDarkHairline else BorderLightHairline

val ColorScheme.hairlineBorderStrong: Color
    get() = if (isDark) BorderDarkStrong else BorderLightStrong

val ColorScheme.brutalBorder: Color
    get() = hairlineBorderStrong

val ColorScheme.brutalShadow: Color
    get() = if (isDark) Color(0xA6000000) else Color(0x17181615)

val ColorScheme.studioSoftSurface: Color
    get() = if (isDark) AmoledSurfaceVariant else SurfaceLightSecondary

val ColorScheme.studioAccentSoft: Color
    get() = if (isDark) Color(0x2882A7E8) else Color(0x1C3A5A98)

val ColorScheme.studioSage: Color
    get() = if (isDark) StudioSageDark else StudioSage

val ColorScheme.studioSageSoft: Color
    get() = if (isDark) Color(0x296BB48E) else Color(0x1F387556)

val ColorScheme.studioCoral: Color
    get() = if (isDark) StudioCoralDark else StudioCoral

val ColorScheme.studioCoralSoft: Color
    get() = if (isDark) Color(0x29EE7564) else Color(0x1CD44836)

val ColorScheme.studioOchre: Color
    get() = if (isDark) StudioOchreDark else StudioOchre

val ColorScheme.studioOchreSoft: Color
    get() = if (isDark) Color(0x29E4AF4E) else Color(0x21C28419)

val ColorScheme.studioPrimaryFill: Color
    get() = if (isDark) InkPaper else InkBlack

val ColorScheme.studioPrimaryInk: Color
    get() = if (isDark) InkBlack else SurfaceLightSolid

/** Softens bright pastel swatches on OLED dark canvases to prevent glare. */
fun ColorScheme.cardFill(color: Color): Color =
    if (isDark && color.alpha >= 0.9f && color.luminance() > 0.55f) color.scaled(0.84f) else color

val ColorScheme.glassSurface: Color
    get() = if (isDark) Color(0xE0131316) else Color(0xE0FFFFFF)

val ColorScheme.appBar: Color
    get() = if (isDark) Color(0xEB000000) else Color(0xEBF5F3EE)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun appBarColors(): TopAppBarColors {
    val scheme = MaterialTheme.colorScheme
    return TopAppBarDefaults.topAppBarColors(
        containerColor = scheme.appBar,
        scrolledContainerColor = scheme.appBar,
        navigationIconContentColor = scheme.onSurface,
        titleContentColor = scheme.onSurface,
        actionIconContentColor = scheme.onSurface,
    )
}
