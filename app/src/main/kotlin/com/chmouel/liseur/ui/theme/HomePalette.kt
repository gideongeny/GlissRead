package com.chmouel.liseur.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.chmouel.liseur.ui.LocalEInk

/** One shelf tile's colours: the card, the lighter sweep across it, and its icon and count. */
@Immutable
data class TileTint(val container: Color, val glow: Color, val content: Color)

/**
 * The fixed colours of the Home tab and the tab bar, in a light and a dark
 * cut. Kept apart from the Material scheme on purpose: the shelf tiles keep
 * their own hues whatever the wallpaper is, and everything else on the
 * screen still follows the theme.
 */
@Immutable
data class HomePalette(
    val accent: Color,
    val onAccent: Color,
    val progress: Color,
    val track: Color,
    val pill: Color,
    val onPill: Color,
    val card: Color,
    val cardBorder: Color,
    val heroWash: Color,
    val reading: TileTint,
    val toRead: TileTint,
    val series: TileTint,
    val finished: TileTint,
    val tabBar: Color,
    val tabBarBorder: Color,
    val tabSelected: Color,
    val onTabSelected: Color,
    val onTab: Color,
)

val LightHomePalette = HomePalette(
    accent = Color(0xFF0284C7),
    onAccent = Color.White,
    progress = Color(0xFF38BDF8),
    track = Color(0xFFCBD5E1).copy(alpha = 0.55f),
    pill = Color(0xFFE0F2FE).copy(alpha = 0.90f),
    onPill = Color(0xFF0369A1),
    card = Color(0xFFFFFFFF).copy(alpha = 0.72f),
    cardBorder = Color(0xFFFFFFFF).copy(alpha = 0.92f),
    heroWash = Color(0xFFE0F2FE).copy(alpha = 0.65f),
    reading = TileTint(Color(0xFFFFFFFF).copy(alpha = 0.70f), Color(0xFFBAE6FD).copy(alpha = 0.55f), Color(0xFF0284C7)),
    toRead = TileTint(Color(0xFFFFFFFF).copy(alpha = 0.70f), Color(0xFFDDD6FE).copy(alpha = 0.55f), Color(0xFF6D28D9)),
    series = TileTint(Color(0xFFFFFFFF).copy(alpha = 0.70f), Color(0xFFA7F3D0).copy(alpha = 0.55f), Color(0xFF059669)),
    finished = TileTint(Color(0xFFFFFFFF).copy(alpha = 0.70f), Color(0xFFFDE68A).copy(alpha = 0.55f), Color(0xFFD97706)),
    tabBar = Color(0xFFFFFFFF).copy(alpha = 0.86f),
    tabBarBorder = Color(0xFFFFFFFF).copy(alpha = 0.96f),
    tabSelected = Color(0xFF0284C7).copy(alpha = 0.14f),
    onTabSelected = Color(0xFF0369A1),
    onTab = Color(0xFF475569),
)

val DarkHomePalette = HomePalette(
    accent = Color(0xFF38BDF8),
    onAccent = Color(0xFF041322),
    progress = Color(0xFF38BDF8),
    track = Color(0xFFFFFFFF).copy(alpha = 0.12f),
    pill = Color(0xFF38BDF8).copy(alpha = 0.18f),
    onPill = Color(0xFF7DD3FC),
    card = Color(0xFF151C2C).copy(alpha = 0.70f),
    cardBorder = Color(0xFFFFFFFF).copy(alpha = 0.18f),
    heroWash = Color(0xFF1E3A5F).copy(alpha = 0.55f),
    reading = TileTint(Color(0xFF151C2C).copy(alpha = 0.72f), Color(0xFF0EA5E9).copy(alpha = 0.24f), Color(0xFF7DD3FC)),
    toRead = TileTint(Color(0xFF151C2C).copy(alpha = 0.72f), Color(0xFF8B5CF6).copy(alpha = 0.24f), Color(0xFFC4B5FD)),
    series = TileTint(Color(0xFF151C2C).copy(alpha = 0.72f), Color(0xFF10B981).copy(alpha = 0.24f), Color(0xFF6EE7B7)),
    finished = TileTint(Color(0xFF151C2C).copy(alpha = 0.72f), Color(0xFFF59E0B).copy(alpha = 0.24f), Color(0xFFFCD34D)),
    tabBar = Color(0xFF111726).copy(alpha = 0.88f),
    tabBarBorder = Color(0xFFFFFFFF).copy(alpha = 0.20f),
    tabSelected = Color(0xFF38BDF8).copy(alpha = 0.20f),
    onTabSelected = Color(0xFF7DD3FC),
    onTab = Color(0xFF94A3B8),
)

/**
 * The cut that suits the theme in force, read from the surface rather than
 * from the system's night setting, which the app's own may overrule. Null on
 * e-ink, where tints dither into grey and the screens keep their outlines.
 */
@Composable
fun homePalette(): HomePalette? {
    if (LocalEInk.current) return null
    return if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) DarkHomePalette else LightHomePalette
}
