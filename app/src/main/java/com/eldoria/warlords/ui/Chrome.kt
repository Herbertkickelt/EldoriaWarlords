package com.eldoria.warlords.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.material3.Text

// ============================================================
//  Ornament-Rahmen im HoMM-6-Stil: dunkles Panel, doppelte
//  Goldlinie, Eckklammern mit Rauten.
// ============================================================

fun DrawScope.drawOrnateFrame(size: Size, r: Float, ornaments: Boolean, accent: Color, fill: Boolean, gloss: Boolean) {
    val o = Offset(1f, 1f)
    val inner = Size(size.width - 2f, size.height - 2f)
    if (fill) drawRoundRect(Brush.verticalGradient(listOf(BgPanelTop, BgPanelBottom), startY = 0f, endY = size.height), o, inner, CornerRadius(r))
    if (fill && gloss) drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent), startY = 0f, endY = size.height * 0.5f), Offset(1f, 1f), Size(inner.width, size.height * 0.5f), CornerRadius(r))
    drawRoundRect(BgDeep, Offset(0.5f, 0.5f), Size(size.width - 1f, size.height - 1f), CornerRadius(r + 1f), style = Stroke(1f))
    drawRoundRect(accent, Offset(1.5f, 1.5f), Size(size.width - 3f, size.height - 3f), CornerRadius(r), style = Stroke(1.5f))
    val i = 4.5f
    drawRoundRect(accent.copy(alpha = 0.3f), Offset(i, i), Size(size.width - 2 * i, size.height - 2 * i), CornerRadius(maxOf(0f, r - 3f)), style = Stroke(1f))
    if (ornaments) {
        val d = r + 2.5f
        val len = minOf(size.width, size.height).coerceAtMost(260f) * 0.22f
        val dia = maxOf(3.5f, r * 0.45f)
        for (sx in listOf(1f, -1f)) for (sy in listOf(1f, -1f)) {
            val px = if (sx > 0) d else size.width - d
            val py = if (sy > 0) d else size.height - d
            drawLine(accent, Offset(px, py), Offset(px + sx * len, py), strokeWidth = 2.5f)
            drawLine(accent, Offset(px, py), Offset(px, py + sy * len), strokeWidth = 2.5f)
            val diamond = Path().apply { moveTo(px, py - dia); lineTo(px + dia, py); lineTo(px, py + dia); lineTo(px - dia, py); close() }
            drawPath(diamond, GoldLight)
            drawPath(diamond, GoldDark, style = Stroke(1f))
            drawCircle(BgDeep, dia * 0.3f, Offset(px, py))
        }
    }
}

fun Modifier.ornate(corner: Dp = 8.dp, ornaments: Boolean = true, accent: Color = Gold, fill: Boolean = true, gloss: Boolean = true): Modifier =
    this.drawWithCache {
        val r = corner.toPx()
        onDrawBehind { drawOrnateFrame(size, r, ornaments, accent, fill, gloss) }
    }

/** Metallbalken (oben/unten am Bildschirmrand). */
fun Modifier.metalBar(top: Boolean = true): Modifier = this.drawWithCache {
    onDrawBehind {
        drawRect(Brush.verticalGradient(if (top) listOf(BarMetalTop, BarMetalBottom) else listOf(BarMetalBottom, BarMetalTop)))
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.Transparent), startY = 0f, endY = size.height * 0.5f))
        val y = if (top) size.height - 1.5f else 0f
        drawLine(Gold, Offset(0f, y + (if (top) -0.75f else 0.75f)), Offset(size.width, y + (if (top) -0.75f else 0.75f)), strokeWidth = 1.5f)
        drawLine(Bronze, Offset(0f, if (top) size.height - 3.5f else 3.5f), Offset(size.width, if (top) size.height - 3.5f else 3.5f), strokeWidth = 1f)
    }
}

@Composable
fun OrnatePanel(
    modifier: Modifier = Modifier,
    corner: Dp = 8.dp,
    ornaments: Boolean = true,
    accent: Color = Gold,
    padding: PaddingValues = PaddingValues(10.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier.ornate(corner, ornaments, accent).padding(padding), content = content)
}

@Composable
fun OrnateColumn(
    modifier: Modifier = Modifier,
    corner: Dp = 8.dp,
    ornaments: Boolean = true,
    accent: Color = Gold,
    padding: PaddingValues = PaddingValues(10.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.ornate(corner, ornaments, accent).padding(padding), verticalArrangement = verticalArrangement, horizontalAlignment = horizontalAlignment, content = content)
}

// ============================================================
//  Buttons
// ============================================================

private fun DrawScope.drawButtonBg(pressed: Boolean, enabled: Boolean, accent: Color, r: Float, glow: Float) {
    drawRoundRect(Brush.verticalGradient(if (pressed) listOf(Color(0xFF414D5B), Color(0xFF1E252E)) else listOf(Color(0xFF2C3540), Color(0xFF141920))), Offset.Zero, size, CornerRadius(r))
    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (pressed) 0.18f else 0.1f), Color.Transparent), startY = 1f, endY = size.height * 0.55f), Offset(0f, 1f), Size(size.width, size.height * 0.55f), CornerRadius(r))
    drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f)), startY = size.height * 0.6f, endY = size.height), Offset(0f, size.height * 0.6f), Size(size.width, size.height * 0.4f), CornerRadius(r))
    if (glow > 0f) drawRoundRect(accent.copy(alpha = 0.35f * glow), Offset(-2f, -2f), Size(size.width + 4f, size.height + 4f), CornerRadius(r + 2f), style = Stroke(2f))
    drawRoundRect(if (enabled) accent else accent.copy(alpha = 0.35f), Offset(1f, 1f), Size(size.width - 2f, size.height - 2f), CornerRadius(r), style = Stroke(1.5f))
    drawRoundRect(accent.copy(alpha = if (pressed) 0.6f else 0.25f), Offset(3.5f, 3.5f), Size(size.width - 7f, size.height - 7f), CornerRadius(maxOf(0f, r - 2f)), style = Stroke(1f))
}

@Composable
fun OrnateButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: GI? = null,
    enabled: Boolean = true,
    accent: Color = Gold,
    big: Boolean = false,
    danger: Boolean = false,
    glow: Boolean = false
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val g = if (glow) 1f else 0f
    Row(
        modifier
            .height(if (big) 46.dp else 36.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
            .drawWithCache { val r = 6.dp.toPx(); onDrawBehind { drawButtonBg(pressed, enabled, accent, r, g) } }
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { GameIcon(icon, (if (big) 20 else 16).dp, tint = if (danger) Negative else accent); Spacer(Modifier.width(7.dp)) }
        Text(
            text, color = when { danger -> Negative; pressed -> GoldLight; !enabled -> TextMuted; else -> TextMain },
            fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = if (big) 16.sp else 13.sp, letterSpacing = 0.6.sp, maxLines = 1
        )
    }
}

@Composable
fun OrnateIconButton(
    icon: GI,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    tint: Color = Gold,
    enabled: Boolean = true,
    glow: Boolean = false
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val g = if (glow) 1f else 0f
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(6.dp))
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
            .drawWithCache { val r = 6.dp.toPx(); onDrawBehind { drawButtonBg(pressed, enabled, tint, r, g) } },
        contentAlignment = Alignment.Center
    ) { GameIcon(icon, iconSize, tint = if (enabled) tint else TextMuted) }
}

// ============================================================
//  Schriften, Linien, Kopfzeilen
// ============================================================

val GoldBrush = Brush.verticalGradient(listOf(Color(0xFFFFF3C4), Gold, Color(0xFFB8892E)))

@Composable
fun GoldText(text: String, fontSize: TextUnit, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start, letterSpacing: TextUnit = 1.sp, shadow: Boolean = true) {
    Text(
        text, modifier, color = Color.White, style = TextStyle(
            brush = GoldBrush, fontFamily = Serif, fontWeight = FontWeight.Black, fontSize = fontSize,
            letterSpacing = letterSpacing, textAlign = align,
            shadow = if (shadow) androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.7f), blurRadius = 6f, offset = androidx.compose.ui.geometry.Offset(0f, 2f)) else null
        )
    )
}

@Composable
fun GoldDivider(modifier: Modifier = Modifier, accent: Color = Gold) {
    androidx.compose.foundation.Canvas(modifier.height(7.dp).fillMaxWidth()) {
        val y = size.height / 2f
        val cy = Offset(size.width / 2f, y)
        val bm = Brush.linearGradient(listOf(Color.Transparent, accent.copy(alpha = 0.8f), Color.Transparent), start = Offset.Zero, end = Offset(size.width, 0f))
        drawLine(bm, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.2f)
        val d = 3.2.dp.toPx()
        val dia = Path().apply { moveTo(cy.x, cy.y - d); lineTo(cy.x + d, cy.y); lineTo(cy.x, cy.y + d); lineTo(cy.x - d, cy.y); close() }
        drawPath(dia, GoldLight); drawPath(dia, GoldDark, style = Stroke(0.8f))
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, accent: Color = Gold, icon: GI? = null) {
    Row(modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Canvas(Modifier.weight(1f).height(1.dp)) {
            drawLine(Brush.linearGradient(listOf(Color.Transparent, accent), start = Offset.Zero, end = Offset(size.width, 0f)), Offset.Zero, Offset(size.width, 0f), strokeWidth = 1.2f)
        }
        if (icon != null) { GameIcon(icon, 14.dp, tint = accent, modifier = Modifier.padding(start = 8.dp)); Spacer(Modifier.width(4.dp)) }
        Text(title, Modifier.padding(horizontal = 8.dp), color = accent, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 2.sp, maxLines = 1)
        androidx.compose.foundation.Canvas(Modifier.weight(1f).height(1.dp)) {
            drawLine(Brush.linearGradient(listOf(accent, Color.Transparent), start = Offset.Zero, end = Offset(size.width, 0f)), Offset.Zero, Offset(size.width, 0f), strokeWidth = 1.2f)
        }
    }
}

/** Bildschirm-Kopfzeile mit Zurück-Knopf und Goldlinie. */
@Composable
fun HeaderBar(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier, subtitle: String? = null, right: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().metalBar(true).padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) { OrnateIconButton(GI.BACK, onBack); Spacer(Modifier.width(6.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, color = Gold, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 0.8.sp, maxLines = 1)
            if (subtitle != null) Text(subtitle, color = TextDim, fontSize = 11.sp, maxLines = 1)
        }
        right()
    }
}

// ============================================================
//  Balken (XP, Bewegung, Mana, KP) mit Goldfassung
// ============================================================

@Composable
fun Bar(value: Int, max: Int, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp, showText: Boolean = false, textColor: Color = TextMain) {
    androidx.compose.foundation.Canvas(modifier.fillMaxWidth().height(height)) {
        val r = size.height / 2f
        drawRoundRect(Color(0xFF07090C), Offset.Zero, size, CornerRadius(r))
        drawRoundRect(Color.White.copy(alpha = 0.05f), Offset(1f, 1f), Size(size.width - 2f, size.height * 0.45f), CornerRadius(r))
        val frac = if (max <= 0) 0f else (value.toFloat() / max).coerceIn(0f, 1f)
        val w = (size.width - 3f) * frac
        if (w > 0f) {
            drawRoundRect(Brush.verticalGradient(listOf(lighten(color, 0.35f), color, darken(color, 0.25f)), startY = 1.5f, endY = size.height - 1.5f), Offset(1.5f, 1.5f), Size(w, size.height - 3f), CornerRadius(r))
            drawRoundRect(Color.White.copy(alpha = 0.2f), Offset(1.5f, 1.5f), Size(w, (size.height - 3f) * 0.4f), CornerRadius(r))
        }
        drawRoundRect(GoldDark.copy(alpha = 0.9f), Offset(0.5f, 0.5f), Size(size.width - 1f, size.height - 1f), CornerRadius(r), style = Stroke(1f))
    }
    if (showText) Text("$value / $max", color = textColor, fontSize = 10.sp, modifier = Modifier.padding(start = 4.dp), maxLines = 1)
}

fun lighten(c: Color, f: Float) = Color(c.red + (1 - c.red) * f, c.green + (1 - c.green) * f, c.blue + (1 - c.blue) * f, c.alpha)
fun darken(c: Color, f: Float) = Color(c.red * (1 - f), c.green * (1 - f), c.blue * (1 - f), c.alpha)

// ============================================================
//  Dialog im Spiel-Look statt Material-AlertDialog
// ============================================================

@Composable
fun EldoriaDialog(
    onDismissRequest: () -> Unit,
    title: String? = null,
    icon: GI? = null,
    titleColor: Color = Gold,
    dismissEnabled: Boolean = true,
    narrow: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
    buttons: @Composable RowScope.() -> Unit
) {
    Dialog(onDismissRequest = { if (dismissEnabled) onDismissRequest() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth(if (narrow) 0.8f else 1f).ornate(corner = 10.dp).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (title != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (icon != null) { GameIcon(icon, 22.dp, tint = titleColor); Spacer(Modifier.width(8.dp)) }
                        Text(title, color = titleColor, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 0.5.sp)
                    }
                    GoldDivider(Modifier.padding(vertical = 8.dp))
                }
                content()
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, content = buttons)
            }
        }
    }
}

/** Spieler-Wappen (Schild in Spielerfarbe mit Goldfassung). */
@Composable
fun PlayerEmblem(color: Color, size: Dp, modifier: Modifier = Modifier, icon: GI? = null) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.size(size)) {
            val w = this.size.width; val h = this.size.height
            val sh = Path().apply { moveTo(w * 0.08f, h * 0.08f); lineTo(w * 0.92f, h * 0.08f); lineTo(w * 0.9f, h * 0.5f); lineTo(w * 0.5f, h * 0.95f); lineTo(w * 0.1f, h * 0.5f); close() }
            drawPath(sh, Brush.verticalGradient(listOf(lighten(color, 0.25f), darken(color, 0.35f))))
            drawPath(sh, Gold, style = Stroke(1.6f))
            drawPath(Path().apply { moveTo(w * 0.2f, h * 0.18f); lineTo(w * 0.8f, h * 0.18f); lineTo(w * 0.78f, h * 0.4f); lineTo(w * 0.5f, h * 0.72f); lineTo(w * 0.22f, h * 0.4f); close() }, Color.White.copy(alpha = 0.12f))
        }
        if (icon != null) GameIcon(icon, size * 0.55f, tint = color)
    }
}

/** Wahlschaltfläche (ausgewählt = Goldrahmen + Glow). */
@Composable
fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: GI? = null, accent: Color = Gold, enabled: Boolean = true) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Row(
        modifier
            .height(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
            .drawWithCache {
                val r = 6.dp.toPx()
                onDrawBehind {
                    drawButtonBg(pressed || selected, enabled, if (selected) accent else accent.copy(alpha = 0.45f), r, if (selected) 1f else 0f)
                }
            }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { GameIcon(icon, 15.dp, tint = accent, modifier = Modifier.padding(end = 6.dp)) }
        Text(text, color = if (selected) GoldLight else if (enabled) TextMain else TextMuted, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, letterSpacing = 0.5.sp, maxLines = 1)
    }
}

/** Stat-Abzeichen: Icon + Wert (+ optionales Label) in kleinem Panel. */
@Composable
fun StatBadge(icon: GI, value: String, modifier: Modifier = Modifier, label: String? = null, accent: Color = Gold, tint: Color? = null, width: Dp = 58.dp) {
    OrnateColumn(modifier.width(width), corner = 6.dp, ornaments = false, accent = accent.copy(alpha = 0.7f), padding = PaddingValues(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GameIcon(icon, 15.dp, tint = tint)
            Spacer(Modifier.width(3.dp))
            Text(value, color = TextMain, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
        }
        if (label != null) Text(label, color = TextMuted, fontSize = 9.sp, letterSpacing = 0.8.sp, maxLines = 1)
    }
}

/** Rechteckiger Porträt-Rahmen mit Goldfassung. */
@Composable
fun PortraitFrame(modifier: Modifier = Modifier, corner: Dp = 6.dp, accent: Color = Gold, selected: Boolean = false, glow: Boolean = false, background: Color = BgPanelTop, content: @Composable () -> Unit) {
    Box(
        modifier.drawWithCache {
            val r = corner.toPx()
            onDrawBehind {
                drawRoundRect(Brush.verticalGradient(listOf(background, darken(background, 0.5f))), Offset.Zero, size, CornerRadius(r))
                if (glow || selected) drawRoundRect(Gold.copy(alpha = if (selected) 0.5f else 0.25f), Offset(-2f, -2f), Size(size.width + 4f, size.height + 4f), CornerRadius(r + 2f), style = Stroke(2f))
                drawRoundRect(if (selected) GoldLight else accent, Offset(1f, 1f), Size(size.width - 2f, size.height - 2f), CornerRadius(r), style = Stroke(1.5f))
                drawRoundRect(accent.copy(alpha = 0.3f), Offset(3.5f, 3.5f), Size(size.width - 7f, size.height - 7f), CornerRadius(maxOf(0f, r - 2f)), style = Stroke(1f))
            }
        }, contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun DimText(text: String, modifier: Modifier = Modifier, size: TextUnit = 12.sp, color: Color = TextDim, align: TextAlign = TextAlign.Start, maxLines: Int = Int.MAX_VALUE) {
    Text(text, modifier, color = color, fontSize = size, lineHeight = size * 1.3f, textAlign = align, maxLines = maxLines)
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = TextDim, size: TextUnit = 10.sp) {
    Text(text, modifier, color = color, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = size, letterSpacing = 1.2.sp, maxLines = 1)
}
