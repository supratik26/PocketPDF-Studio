package app.pocketpdf.ui.theme

import androidx.compose.ui.graphics.Color

// Studio Paper (Light) & OLED Ink (Dark) palette tokens
val InkBlack = Color(0xFF181615)
val InkMuted = Color(0xFF5C5851)
val InkFaint = Color(0xFF8C877E)
val PaperLight = Color(0xFFF5F3EE)
val GlassLight = Color(0xE0FFFFFF)
val SurfaceLightSolid = Color(0xFFFFFFFF)
val SurfaceLightSecondary = Color(0xFFECE8DF)
val BorderLightHairline = Color(0x17181615)
val BorderLightStrong = Color(0x28181615)

// Muted Studio pastel & semantic accents
val PastelButter = Color(0xFFEBE0A6)
val PastelSage = Color(0xFFC5DFCE)
val PastelPeriwinkle = Color(0xFF9FB7DE)
val PastelRose = Color(0xFFE8C2D1)
val PastelApricot = Color(0xFFEBC39C)
val PastelCoral = Color(0xFFE29D95)
val PastelLavender = Color(0xFFD0C6E6)
val PastelSeafoam = Color(0xFFBBDCD9)

// Semantic ink tokens (Light / Dark)
val Navy = InkBlack
val PrimaryBlue = Color(0xFF3A5A98)
val PrimaryBlueDark = Color(0xFF82A7E8)
val StudioSage = Color(0xFF387556)
val StudioSageDark = Color(0xFF6BB48E)
val StudioCoral = Color(0xFFD44836)
val StudioCoralDark = Color(0xFFEE7564)
val StudioOchre = Color(0xFFC28419)
val StudioOchreDark = Color(0xFFE4AF4E)

val PageBackground = PaperLight
val FavouriteAmber = StudioOchre

/** Ten muted pastel accent colours for tool tiles and folder swatches. */
val TileColors = listOf(
    PastelCoral,
    PastelApricot,
    PastelButter,
    PastelSage,
    PastelSeafoam,
    PastelPeriwinkle,
    Color(0xFFA8C4DB), // dusty sky
    PastelLavender,
    PastelRose,
    Color(0xFFD9CFB8), // warm stone
)

// OLED Ink dark palette (true black canvas + stepped dark charcoal surfaces)
val AmoledBlack = Color(0xFF000000)
val AmoledSurface = Color(0xFF131316)
val AmoledSurfaceVariant = Color(0xFF1C1C21)
val InkPaper = Color(0xFFF2EFE8)
val InkPaperMuted = Color(0xFFA9A59D)
val InkPaperFaint = Color(0xFF736F68)
val BorderDarkHairline = Color(0x14FFFFFF)
val BorderDarkStrong = Color(0x26FFFFFF)

// Legacy symbol names retained for source compatibility
val DarkBorder = Color(0xFFD9D5CA)
val DarkShadow = Color(0xFF000000)

/** Scales RGB, keeps alpha. Used to soften bright paper fills on OLED canvases. */
fun Color.scaled(k: Float): Color = Color(red * k, green * k, blue * k, alpha)
