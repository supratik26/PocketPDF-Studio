package app.pocketpdf.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Calm Studio Paper warm parchment backdrop (light) and pure OLED black canvas (dark).
 * Replaces grid lines with ultra-soft warm atmospheric light in light mode so cards feel lifted
 * without visual noise.
 */
@Composable
fun BrutalGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.isDark
    val orbTop = PastelButter.copy(alpha = 0.22f)
    val orbSide = PastelPeriwinkle.copy(alpha = 0.14f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        if (!dark) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbTop, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.08f),
                        radius = size.maxDimension * 0.55f,
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.08f),
                    radius = size.maxDimension * 0.55f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbSide, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.62f),
                        radius = size.maxDimension * 0.50f,
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.62f),
                    radius = size.maxDimension * 0.50f,
                )
            }
        }
        content()
    }
}

/**
 * Studio Paper frosted elevated card/pill surface with delicate top specular highlight,
 * soft hardware elevation shadow, and subtle hairline border.
 */
fun Modifier.brutalGlassSurface(
    containerColor: Color,
    borderColor: Color,
    shadowColor: Color,
    cornerRadius: Dp = 22.dp,
    borderWidth: Dp = 1.dp,
    shadowOffset: Dp = 3.dp,
): Modifier = brutalGlassSurfaceInternal(
    containerColor = containerColor,
    borderColor = borderColor,
    shadowColor = shadowColor,
    cornerRadius = cornerRadius,
    borderWidth = borderWidth,
    shadowOffset = shadowOffset,
)

internal fun Modifier.brutalGlassSurfaceInternal(
    containerColor: Color,
    borderColor: Color,
    shadowColor: Color,
    cornerRadius: Dp,
    borderWidth: Dp,
    shadowOffset: Dp,
    sheen: Float = 1f,
): Modifier = composed {
    val dark = MaterialTheme.colorScheme.isDark
    val shape = RoundedCornerShape(cornerRadius)
    val sheenAlpha = (if (dark) 0.05f else 0.55f) * sheen.coerceIn(0f, 1f)
    val sheenTop = Color.White.copy(alpha = sheenAlpha)
    val softElevation = if (shadowOffset > 0.dp) (shadowOffset * 1.8f) else 0.dp
    // Soften legacy heavy 1.5dp brutal borders to refined hairline 1dp unless actively selected (>= 2dp)
    val refinedBorder = if (borderWidth >= 2.dp) borderWidth else 1.dp

    this
        .then(
            if (softElevation > 0.dp && containerColor.alpha > 0.15f) {
                Modifier.shadow(
                    elevation = softElevation,
                    shape = shape,
                    clip = false,
                    ambientColor = shadowColor,
                    spotColor = shadowColor,
                )
            } else {
                Modifier
            },
        )
        .clip(shape)
        .background(containerColor)
        .background(
            Brush.verticalGradient(
                0.0f to sheenTop,
                0.28f to Color.Transparent,
                1.0f to Color.Transparent,
            ),
        )
        .then(
            if (borderColor.alpha > 0.01f) {
                Modifier.border(BorderStroke(refinedBorder, borderColor), shape)
            } else {
                Modifier
            },
        )
}

/**
 * Interactive Studio Paper card with generous corner roundness and zero-latency pointer-down
 * compression (`0ms` snap press-down, crisp `150ms` ease-out release) respectful of Reduce Motion.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrutalGlassCard(
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.hairlineBorder,
    shadowColor: Color = MaterialTheme.colorScheme.brutalShadow,
    cornerRadius: Dp = 22.dp,
    borderWidth: Dp = 1.dp,
    elevationOffset: Dp = 3.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    val interactive = onClick != null || onLongClick != null
    var held by remember { mutableStateOf(false) }

    val press = animateFloatAsState(
        targetValue = if (interactive && held) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else if (held) Motion.pressDownImmediate() else Motion.pressUp(),
        label = "studioCardPress",
    )
    val fill by animateColorAsState(
        targetValue = scheme.cardFill(containerColor),
        animationSpec = Motion.maybeInstant(reduceMotion, Motion.quick()),
        label = "studioCardFill",
    )

    val shape: Shape = RoundedCornerShape(cornerRadius)
    val fillLuminance = fill.compositeOver(scheme.background).luminance()
    val cardInk = if (fillLuminance > 0.45f) InkBlack else scheme.onSurface
    val interaction = remember { MutableInteractionSource() }

    CompositionLocalProvider(LocalContentColor provides cardInk) {
        Column(
            modifier = modifier
                .graphicsLayer {
                    if (!reduceMotion && interactive) {
                        val s = 1f - 0.025f * press.value
                        scaleX = s
                        scaleY = s
                    }
                }
                .brutalGlassSurfaceInternal(
                    containerColor = fill,
                    borderColor = borderColor,
                    shadowColor = shadowColor,
                    cornerRadius = cornerRadius,
                    borderWidth = borderWidth,
                    shadowOffset = elevationOffset,
                )
                .then(
                    if (interactive) {
                        Modifier
                            .clip(shape)
                            .trackPress { held = it }
                            .combinedClickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = { onClick?.invoke() },
                                onLongClick = onLongClick,
                            )
                    } else {
                        Modifier
                    },
                ),
            content = content,
        )
    }
}

/**
 * Quiet editorial section header with monospaced category label and optional subtle pill tag.
 */
@Composable
fun BrutalSectionHeader(
    indexTag: String,
    title: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = if (scheme.isDark) InkPaperFaint else InkFaint,
            modifier = Modifier.weight(1f),
        )
        if (indexTag.isNotBlank() && indexTag != "00" && indexTag != "01") {
            Box(
                modifier = Modifier
                    .background(scheme.studioSoftSurface, CircleShape)
                    .border(1.dp, scheme.hairlineBorder, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = indexTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Spacious rounded pill filter/action chip (`minHeight = 42.dp`) with instant press feedback.
 */
@Composable
fun BrutalFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    var held by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }

    val press = animateFloatAsState(
        targetValue = if (held) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else if (held) Motion.pressDownImmediate() else Motion.pressUp(),
        label = "chipPress",
    )
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.studioPrimaryFill else scheme.surface,
        animationSpec = Motion.maybeInstant(reduceMotion, Motion.quick()),
        label = "chipBg",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) scheme.studioPrimaryInk else scheme.onSurfaceVariant,
        animationSpec = Motion.maybeInstant(reduceMotion, Motion.quick()),
        label = "chipFg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) scheme.studioPrimaryFill else scheme.hairlineBorder,
        animationSpec = Motion.maybeInstant(reduceMotion, Motion.quick()),
        label = "chipBorder",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 42.dp)
            .graphicsLayer {
                if (!reduceMotion) {
                    val s = 1f - 0.045f * press.value
                    scaleX = s
                    scaleY = s
                }
            }
            .brutalGlassSurfaceInternal(
                containerColor = bg,
                borderColor = borderColor,
                shadowColor = scheme.brutalShadow,
                cornerRadius = 999.dp,
                borderWidth = 1.dp,
                shadowOffset = if (selected) 2.5.dp else 1.5.dp,
                sheen = if (selected) 0.25f else 0.7f,
            )
            .clip(CircleShape)
            .trackPress { held = it }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 17.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Generous full-pill primary CTA button (`52.dp` min height). */
@Composable
fun StudioPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.studioPrimaryFill,
    contentColor: Color = MaterialTheme.colorScheme.studioPrimaryInk,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
        modifier = modifier.heightIn(min = 50.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Generous full-pill secondary outlined button (`48.dp` min height). */
@Composable
fun StudioSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val scheme = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(1.dp, scheme.hairlineBorderStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = scheme.surface,
            contentColor = contentColor,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Floating translucent Studio Paper capsule dock shared with Viewer HUD and sub-navigation bars.
 */
@Composable
fun BrutalGlassPillDock(
    modifier: Modifier = Modifier,
    isCompact: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dockHeight = if (isCompact) 66.dp else 74.dp
    val corner = if (isCompact) 33.dp else 37.dp
    val fill = if (scheme.isDark) Color(0xEC131316) else Color(0xEDFFFFFF)
    Row(
        modifier = modifier
            .then(if (isCompact) Modifier.widthIn(max = 500.dp) else Modifier.widthIn(max = 460.dp))
            .fillMaxWidth()
            .height(dockHeight)
            .brutalGlassSurfaceInternal(
                containerColor = fill,
                borderColor = scheme.hairlineBorderStrong,
                shadowColor = scheme.brutalShadow,
                cornerRadius = corner,
                borderWidth = 1.dp,
                shadowOffset = 6.dp,
            )
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun BrutalPillDockItem(
    selected: Boolean,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    var held by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }

    val press = animateFloatAsState(
        targetValue = if (held) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else if (held) Motion.pressDownImmediate() else Motion.pressUp(),
        label = "pillPress",
    )
    val sel by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = Motion.maybeInstant(reduceMotion, Motion.quick()),
        label = "pillSel",
    )
    val iconScale = animateFloatAsState(
        targetValue = if (selected && !reduceMotion) 1.08f else 1f,
        animationSpec = Motion.maybeInstant(reduceMotion, Motion.pop()),
        label = "pillIcon",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
        animationSpec = Motion.maybeInstant(reduceMotion, Motion.quick()),
        label = "pillFg",
    )
    val pillFill = scheme.studioSoftSurface

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxHeight()
            .trackPress { held = it }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 7.dp)
                .fillMaxHeight()
                .graphicsLayer {
                    if (!reduceMotion) {
                        val s = 1f - 0.05f * press.value
                        scaleX = s
                        scaleY = s
                    }
                }
                .clip(CircleShape)
                .background(pillFill.copy(alpha = sel)),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = fg,
                    modifier = Modifier
                        .size(if (label == null) 24.dp else 21.dp)
                        .graphicsLayer {
                            scaleX = iconScale.value
                            scaleY = iconScale.value
                        },
                )
                if (label != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
    }
}

@Composable
fun BrutalCenterPillItem(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showAccentDot: Boolean = true,
    accentDotColor: Color = PastelCoral,
    active: Boolean = false,
    label: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    var held by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }

    val idleBg = scheme.studioPrimaryFill
    val idleFg = scheme.studioPrimaryInk

    val press = animateFloatAsState(
        targetValue = if (held) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else if (held) Motion.pressDownImmediate() else Motion.pressUp(),
        label = "camPress",
    )
    val bg by animateColorAsState(
        targetValue = if (active) scheme.primary else idleBg,
        animationSpec = Motion.maybeInstant(reduceMotion, Motion.quick()),
        label = "centerBg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) scheme.onPrimary else idleFg,
        animationSpec = Motion.maybeInstant(reduceMotion, Motion.quick()),
        label = "centerFg",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxHeight()
            .trackPress { held = it }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(width = 74.dp, height = 56.dp)
                .graphicsLayer {
                    if (!reduceMotion) {
                        val s = 1f - 0.055f * press.value
                        scaleX = s
                        scaleY = s
                    }
                }
                .brutalGlassSurfaceInternal(
                    containerColor = bg,
                    borderColor = Color.Transparent,
                    shadowColor = scheme.brutalShadow,
                    cornerRadius = 28.dp,
                    borderWidth = 0.dp,
                    shadowOffset = 3.5.dp,
                    sheen = 0.25f,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = fg,
                    modifier = Modifier.size(if (label == null) 25.dp else 21.dp),
                )
                if (label != null) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (showAccentDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 12.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentDotColor)
                        .border(1.5.dp, bg, CircleShape),
                )
            }
        }
    }
}

/**
 * Top-level floating dock with a sliding pill indicator between regular navigation slots (slots
 * 0, 1, 3, 4) and a prominent center camera scan pill (slot 2).
 */
@Composable
fun StudioNavPillDock(
    activeSlot: Int, // 0=Library, 1=Tools, 3=Search, 4=Settings, -1=none
    onSelectLibrary: () -> Unit,
    onSelectTools: () -> Unit,
    onScan: () -> Unit,
    onSelectSearch: () -> Unit,
    onSelectSettings: () -> Unit,
    items: List<Pair<ImageVector, String>>,
    centerIcon: ImageVector,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    val dockHeight = if (isCompact) 66.dp else 74.dp
    val fill = if (scheme.isDark) Color(0xEE131316) else Color(0xF0FFFFFF)

    BoxWithConstraints(
        modifier = modifier
            .then(if (isCompact) Modifier.widthIn(max = 500.dp) else Modifier.widthIn(max = 460.dp))
            .fillMaxWidth()
            .height(dockHeight)
            .brutalGlassSurfaceInternal(
                containerColor = fill,
                borderColor = scheme.hairlineBorderStrong,
                shadowColor = scheme.brutalShadow,
                cornerRadius = 37.dp,
                borderWidth = 1.dp,
                shadowOffset = 6.dp,
            )
            .padding(horizontal = 8.dp),
    ) {
        val innerWidth = maxWidth
        val slotWidth = innerWidth / 5f
        val showIndicator = activeSlot in listOf(0, 1, 3, 4)
        val targetOffset = if (showIndicator) slotWidth * activeSlot else 0.dp
        val animatedOffset by animateDpAsState(
            targetValue = targetOffset,
            animationSpec = Motion.maybeInstant(reduceMotion, Motion.slide()),
            label = "dockSlideIndicator",
        )
        val indicatorAlpha by animateFloatAsState(
            targetValue = if (showIndicator) 1f else 0f,
            animationSpec = Motion.maybeInstant(reduceMotion, Motion.quick()),
            label = "dockIndicatorAlpha",
        )

        // Sliding pill highlight moves continuously across tab switches
        if (indicatorAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .offset(x = animatedOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp, vertical = 7.dp)
                    .graphicsLayer { alpha = indicatorAlpha }
                    .clip(CircleShape)
                    .background(scheme.studioSoftSurface)
                    .border(1.dp, scheme.hairlineBorder, CircleShape),
            )
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockSlotButton(
                selected = activeSlot == 0,
                icon = items[0].first,
                label = items[0].second,
                onClick = onSelectLibrary,
                modifier = Modifier.weight(1f),
            )
            DockSlotButton(
                selected = activeSlot == 1,
                icon = items[1].first,
                label = items[1].second,
                onClick = onSelectTools,
                modifier = Modifier.weight(1f),
            )
            BrutalCenterPillItem(
                icon = centerIcon,
                contentDescription = "Scan document",
                label = "Scan",
                showAccentDot = true,
                accentDotColor = if (scheme.isDark) StudioCoralDark else StudioCoral,
                onClick = onScan,
                modifier = Modifier.weight(1f),
            )
            DockSlotButton(
                selected = activeSlot == 3,
                icon = items[2].first,
                label = items[2].second,
                onClick = onSelectSearch,
                modifier = Modifier.weight(1f),
            )
            DockSlotButton(
                selected = activeSlot == 4,
                icon = items[3].first,
                label = items[3].second,
                onClick = onSelectSettings,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DockSlotButton(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    var held by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }

    val press = animateFloatAsState(
        targetValue = if (held) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else if (held) Motion.pressDownImmediate() else Motion.pressUp(),
        label = "dockBtnPress",
    )
    val iconScale = animateFloatAsState(
        targetValue = if (selected && !reduceMotion) 1.08f else 1f,
        animationSpec = Motion.maybeInstant(reduceMotion, Motion.pop()),
        label = "dockIconScale",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
        animationSpec = Motion.maybeInstant(reduceMotion, Motion.quick()),
        label = "dockFg",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxHeight()
            .graphicsLayer {
                if (!reduceMotion) {
                    val s = 1f - 0.05f * press.value
                    scaleX = s
                    scaleY = s
                }
            }
            .trackPress { held = it }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer {
                    scaleX = iconScale.value
                    scaleY = iconScale.value
                },
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}
