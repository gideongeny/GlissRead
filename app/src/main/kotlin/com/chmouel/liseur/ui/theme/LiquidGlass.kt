package com.chmouel.liseur.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chmouel.liseur.ui.LocalEInk

/**
 * Design tokens for GlissRead's signature Liquid Glass UI system.
 * Engineered to deliver translucent depth, specular top-edge highlights,
 * luminous gradient borders, and fluid spring motion across light & dark modes.
 */
@Immutable
data class LiquidGlassTokens(
    val isDark: Boolean,
    val baseBackground: Color,
    val auraPrimary: Color,
    val auraSecondary: Color,
    val auraTertiary: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassSpecularTop: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val dockBackground: Color,
    val dockBorderTop: Color,
    val dockSelectedPill: Color,
    val neonCyan: Color,
    val neonViolet: Color,
    val neonEmerald: Color,
    val neonAmber: Color,
)

val DarkLiquidGlass = LiquidGlassTokens(
    isDark = true,
    baseBackground = Color(0xFF070B14),
    auraPrimary = Color(0xFF1F3B73).copy(alpha = 0.48f),
    auraSecondary = Color(0xFF4A1D7A).copy(alpha = 0.36f),
    auraTertiary = Color(0xFF0A4D5E).copy(alpha = 0.30f),
    glassSurface = Color(0xFF151C2C).copy(alpha = 0.68f),
    glassSurfaceElevated = Color(0xFF1E273D).copy(alpha = 0.78f),
    glassSpecularTop = Color.White.copy(alpha = 0.09f),
    glassBorderTop = Color.White.copy(alpha = 0.24f),
    glassBorderBottom = Color.White.copy(alpha = 0.06f),
    dockBackground = Color(0xFF0E1525).copy(alpha = 0.94f),
    dockBorderTop = Color.White.copy(alpha = 0.24f),
    dockSelectedPill = Color(0xFF38BDF8).copy(alpha = 0.18f),
    neonCyan = Color(0xFF38BDF8),
    neonViolet = Color(0xFFA78BFA),
    neonEmerald = Color(0xFF34D399),
    neonAmber = Color(0xFFFBBF24),
)

val LightLiquidGlass = LiquidGlassTokens(
    isDark = false,
    baseBackground = Color(0xFFF2F6FC),
    auraPrimary = Color(0xFFBAE6FD).copy(alpha = 0.65f),
    auraSecondary = Color(0xFFDDD6FE).copy(alpha = 0.55f),
    auraTertiary = Color(0xFFA7F3D0).copy(alpha = 0.40f),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.68f),
    glassSurfaceElevated = Color(0xFFFFFFFF).copy(alpha = 0.84f),
    glassSpecularTop = Color.White.copy(alpha = 0.80f),
    glassBorderTop = Color.White.copy(alpha = 0.92f),
    glassBorderBottom = Color(0xFF94A3B8).copy(alpha = 0.22f),
    dockBackground = Color(0xFFFFFFFF).copy(alpha = 0.94f),
    dockBorderTop = Color.White.copy(alpha = 0.96f),
    dockSelectedPill = Color(0xFF0284C7).copy(alpha = 0.13f),
    neonCyan = Color(0xFF0284C7),
    neonViolet = Color(0xFF7C3AED),
    neonEmerald = Color(0xFF059669),
    neonAmber = Color(0xFFD97706),
)

@Composable
fun liquidGlassTokens(): LiquidGlassTokens {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (isDark) DarkLiquidGlass else LightLiquidGlass
}

/**
 * Full-bleed ambient liquid mesh backdrop behind pages so frosted glass cards
 * naturally catch soft aurora highlights and depth.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val eInk = LocalEInk.current
    if (eInk) {
        Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), content = content)
        return
    }
    val tokens = liquidGlassTokens()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.baseBackground)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.auraPrimary, Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.10f),
                        radius = size.maxDimension * 0.58f,
                    ),
                    radius = size.maxDimension * 0.58f,
                    center = Offset(size.width * 0.15f, size.height * 0.10f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.auraSecondary, Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.26f),
                        radius = size.maxDimension * 0.52f,
                    ),
                    radius = size.maxDimension * 0.52f,
                    center = Offset(size.width * 0.88f, size.height * 0.26f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.auraTertiary, Color.Transparent),
                        center = Offset(size.width * 0.45f, size.height * 0.85f),
                        radius = size.maxDimension * 0.50f,
                    ),
                    radius = size.maxDimension * 0.50f,
                    center = Offset(size.width * 0.45f, size.height * 0.85f),
                )
            },
        content = content,
    )
}

/**
 * Translucent Liquid Glass container with specular highlight gradient,
 * glowing edge border, and soft elevation shadow.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val eInk = LocalEInk.current
    if (eInk) {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        ) {
            Box(content = content)
        }
        return
    }

    val tokens = liquidGlassTokens()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.975f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "liquidScale",
    )

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            accentGlow?.copy(alpha = 0.55f) ?: tokens.glassBorderTop,
            tokens.glassBorderBottom,
            accentGlow?.copy(alpha = 0.25f) ?: tokens.glassBorderBottom,
        ),
        start = Offset(0f, 0f),
        end = Offset(400f, 400f),
    )

    val surfaceTint = if (elevated) tokens.glassSurfaceElevated else tokens.glassSurface
    val sheenBrush = Brush.verticalGradient(
        colors = listOf(
            tokens.glassSpecularTop,
            Color.Transparent,
        ),
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (elevated) 16.dp else 8.dp,
                shape = shape,
                ambientColor = accentGlow ?: Color.Black.copy(alpha = 0.28f),
                spotColor = accentGlow ?: Color.Black.copy(alpha = 0.28f),
            )
            .clip(shape)
            .background(surfaceTint)
            .background(sheenBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            ),
        content = content,
    )
}

/**
 * Spring-animated interactive press bounce modifier for liquid tactile controls.
 */
fun Modifier.liquidPressBounce(
    enabled: Boolean = true,
    targetScale: Float = 0.96f,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) targetScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pressBounce",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Luminous liquid-glass progress bar with gradient fill and frosted track.
 */
@Composable
fun LiquidGlassProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    accentStart: Color? = null,
    accentEnd: Color? = null,
) {
    val tokens = liquidGlassTokens()
    val start = accentStart ?: tokens.neonCyan
    val end = accentEnd ?: tokens.neonViolet
    val clamped = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(
                if (tokens.isDark) Color.White.copy(alpha = 0.12f)
                else Color.Black.copy(alpha = 0.08f)
            )
            .drawBehind {
                if (clamped > 0f) {
                    val fillWidth = size.width * clamped
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(start, end)),
                        size = size.copy(width = fillWidth),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    )
                }
            },
    )
}

/**
 * Glowing format badge (EPUB, PDF, DOCX, CBZ, MD, TXT).
 */
@Composable
fun FormatBadgePill(
    label: String,
    modifier: Modifier = Modifier,
) {
    val tokens = liquidGlassTokens()
    val badgeColor = when (label.uppercase()) {
        "PDF" -> Color(0xFFF43F5E)
        "DOCX", "DOC" -> Color(0xFF3B82F6)
        "CBZ", "CBR" -> Color(0xFFF59E0B)
        "MD", "TXT" -> Color(0xFF10B981)
        else -> tokens.neonCyan
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(badgeColor.copy(alpha = 0.18f))
            .border(0.75.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = label.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = if (tokens.isDark) badgeColor.copy(alpha = 0.95f) else badgeColor,
        )
    }
}
