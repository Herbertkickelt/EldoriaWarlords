package com.eldoria.warlords.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.GameState

// ============================================================
//  Farbwelt – orientiert am HoMM-6-Interface:
//  dunkles Schiefer-Blau, Gold-Leisten, Pergament-Text,
//  Tränen (Teal) und Blut (Rot) als Magie-Akzente.
// ============================================================

val BgDeep = Color(0xFF0A0D12)
val BgDeep2 = Color(0xFF10151B)
val BgPanelTop = Color(0xFF1F2630)
val BgPanelBottom = Color(0xFF12171E)
val BgPanelLight = Color(0xFF2A323D)
val BarMetalTop = Color(0xFF262E38)
val BarMetalBottom = Color(0xFF12171D)

val Gold = Color(0xFFD4AF5A)
val GoldLight = Color(0xFFF7E3A4)
val GoldDark = Color(0xFF8A6A26)
val Bronze = Color(0xFF6B5320)

val TextMain = Color(0xFFEDE3CB)
val TextDim = Color(0xFFADA38E)
val TextMuted = Color(0xFF746F63)

val Tears = Color(0xFF45C6D8)
val TearsDark = Color(0xFF1E7F90)
val Blood = Color(0xFFC8352C)
val BloodDark = Color(0xFF7A1C17)

val Positive = Color(0xFF7FC97E)
val Negative = Color(0xFFD9604E)
val ManaBlue = Color(0xFF5B9BE6)
val MoveGreen = Color(0xFF8ACB6E)
val HpRed = Color(0xFFD24A3E)
val SteelLight = Color(0xFFE3E8EE)
val SteelDark = Color(0xFF7E8791)
val Ink = Color(0xFF0B0D10)

/** Spieler-Farben (HoMM-6-Palette: Blau, Rot, Grün, Gelb, Teal, Purpur). */
val PLAYER_COLORS = mapOf(
    "BLUE" to Color(0xFF3D7FD9),
    "RED" to Color(0xFFD4403D),
    "GREEN" to Color(0xFF4FB85E),
    "YELLOW" to Color(0xFFE2B53D),
    "TEAL" to Color(0xFF3FB8C4),
    "PURPLE" to Color(0xFF9B5FD0)
)

fun playerColor(state: GameState, player: Int): Color =
    PLAYER_COLORS[state.player(player).color] ?: Color(0xFFD0C8B0)

// ============================================================
//  Typografie: Serifen-Titel im Gold, gut lesbare Sans für Kleintext
// ============================================================

val Serif = FontFamily.Serif

val StyleTitle = TextStyle(
    fontFamily = Serif, fontWeight = FontWeight.Black, fontSize = 40.sp,
    letterSpacing = 3.sp, textAlign = TextAlign.Center
)
val StyleHeadline = TextStyle(
    fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp,
    letterSpacing = 1.sp
)
val StyleSubHeadline = TextStyle(
    fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 17.sp,
    letterSpacing = 0.5.sp
)
val StyleLabel = TextStyle(
    fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 13.sp,
    letterSpacing = 1.5.sp
)
val StyleBody = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 13.sp, lineHeight = 18.sp)
val StyleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 11.sp, lineHeight = 15.sp)
val StyleTiny = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 9.5.sp, lineHeight = 12.sp)

val EldoriaTypography = Typography(
    headlineLarge = StyleTitle,
    headlineMedium = StyleHeadline,
    headlineSmall = StyleSubHeadline,
    titleLarge = StyleHeadline,
    titleMedium = StyleSubHeadline,
    titleSmall = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 14.sp),
    bodyLarge = StyleBody,
    bodyMedium = StyleBody.copy(fontSize = 12.sp, lineHeight = 16.sp),
    bodySmall = StyleSmall,
    labelLarge = StyleLabel,
    labelMedium = StyleSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp),
    labelSmall = StyleTiny
)

val EldoriaShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun EldoriaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Gold,
            onPrimary = BgDeep,
            primaryContainer = Color(0xFF3A2F16),
            onPrimaryContainer = GoldLight,
            secondary = Tears,
            onSecondary = BgDeep,
            tertiary = Blood,
            onTertiary = TextMain,
            background = BgDeep,
            onBackground = TextMain,
            surface = BgPanelBottom,
            onSurface = TextMain,
            surfaceVariant = BgPanelTop,
            onSurfaceVariant = TextDim,
            surfaceContainer = BgPanelBottom,
            surfaceContainerHigh = BgPanelTop,
            surfaceContainerHighest = BgPanelLight,
            outline = GoldDark,
            outlineVariant = Bronze,
            error = Negative,
            scrim = Color(0xB0000000)
        ),
        typography = EldoriaTypography,
        shapes = EldoriaShapes,
        content = content
    )
}
