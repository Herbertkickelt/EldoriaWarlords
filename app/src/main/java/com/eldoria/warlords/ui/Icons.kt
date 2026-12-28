package com.eldoria.warlords.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.eldoria.warlords.core.Resource

/** Prozedurale Spiel-Icons – ersetzen die bisherigen Emojis durch ein einheitliches Vektor-Set. */
enum class GI {
    GOLD, WOOD, ORE, CRYSTAL, GEMS, AETHER,
    ATTACK, DEFENSE, POWER, KNOWLEDGE, MORALE, LUCK, MOVEMENT, MANA, XP, HP,
    TOWN, HERO, END_TURN, LOG, SPELL, WAIT, AUTO, FLEE, CLOSE, BACK, PLAY, PAUSE,
    IMPORT, EXPORT, BUILD, RECRUIT, TAVERN, MARKET, GARRISON, CARAVAN, SKULL, CROWN,
    TEARS, BLOOD, TALENT, MAP, CAMPAIGN, DICE, OPTIONS, SINGLE, MULTI, DYNASTY, SAVE,
    SOUND, MUSIC, CHEST, ARTIFACT, MINE, GUARD, INFO, LANGUAGE, STAR, LOCK, CHECK,
    PLUS, MINUS, ARROW_RIGHT, REFRESH, TRASH, TARGET, EYE, SWORDS, FLAG, SLEEP, FIRE, LEAF, SNOW, SHIELD, BOOK, SIEGE
}

fun resourceIcon(r: Resource): GI = when (r) {
    Resource.GOLD -> GI.GOLD
    Resource.WOOD -> GI.WOOD
    Resource.ORE -> GI.ORE
    Resource.CRYSTAL -> GI.CRYSTAL
    Resource.GEMS -> GI.GEMS
    Resource.AETHER -> GI.AETHER
}

// ---------- kleine Zeichen-Helfer (datei-privat) ----------
private fun pl(o: List<Offset>): Path = Path().apply { moveTo(o[0].x, o[0].y); for (i in 1 until o.size) lineTo(o[i].x, o[i].y); close() }
private fun p(a: Offset, b: Offset): Path = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); close() }
private fun p(a: Offset, b: Offset, c: Offset): Path = pl(listOf(a, b, c))
private fun p(a: Offset, b: Offset, c: Offset, d: Offset): Path = pl(listOf(a, b, c, d))
private fun p(a: Offset, b: Offset, c: Offset, d: Offset, e: Offset): Path = pl(listOf(a, b, c, d, e))
private fun p(a: Offset, b: Offset, c: Offset, d: Offset, e: Offset, f: Offset): Path = pl(listOf(a, b, c, d, e, f))
private fun p(a: Offset, b: Offset, c: Offset, d: Offset, e: Offset, f: Offset, g: Offset): Path = pl(listOf(a, b, c, d, e, f, g))
private fun p(a: Offset, b: Offset, c: Offset, d: Offset, e: Offset, f: Offset, g: Offset, h: Offset): Path = pl(listOf(a, b, c, d, e, f, g, h))
private fun DrawScope.line(a: Offset, b: Offset, c: Color, w: Float) = drawLine(c, a, b, strokeWidth = w, cap = StrokeCap.Round)
private fun DrawScope.rr(x: Float, y: Float, w: Float, h: Float, r: Float, b: Brush) = drawRoundRect(b, Offset(x, y), Size(w, h), androidx.compose.ui.geometry.CornerRadius(r))
private fun DrawScope.rrs(x: Float, y: Float, w: Float, h: Float, r: Float, c: Color, sw: Float) = drawRoundRect(c, Offset(x, y), Size(w, h), androidx.compose.ui.geometry.CornerRadius(r), style = Stroke(sw))
private fun DrawScope.star4(cx: Float, cy: Float, r: Float, inner: Float, c: Color) {
    val p = p(Offset(cx, cy - r), Offset(cx + inner, cy - inner), Offset(cx + r, cy), Offset(cx + inner, cy + inner), Offset(cx, cy + r), Offset(cx - inner, cy + inner), Offset(cx - r, cy), Offset(cx - inner, cy - inner))
    drawPath(p, c)
}
private fun DrawScope.star5(cx: Float, cy: Float, r: Float, c: Color) {
    val inner = r * 0.45f
    val pts = ArrayList<Offset>()
    for (i in 0 until 10) {
        val ang = -Math.PI / 2 + i * Math.PI / 5
        val rad = if (i % 2 == 0) r else inner
        pts.add(Offset(cx + (rad * Math.cos(ang)).toFloat(), cy + (rad * Math.sin(ang)).toFloat()))
    }
    drawPath(pl(pts), c)
}
private fun DrawScope.sword(cx: Float, cy: Float, s: Float, angle: Float, tint: Color?) {
    rotate(angle, Offset(cx, cy)) {
        drawPath(p(Offset(cx, cy - s * 0.48f), Offset(cx + s * 0.09f, cy - s * 0.3f), Offset(cx + s * 0.09f, cy + s * 0.12f), Offset(cx - s * 0.09f, cy + s * 0.12f), Offset(cx - s * 0.09f, cy - s * 0.3f)),
            lg(SteelLight, SteelDark, cx - s * 0.1f, cy, cx + s * 0.1f, cy))
        line(Offset(cx, cy - s * 0.38f), Offset(cx, cy + s * 0.08f), Color.White.copy(alpha = 0.55f), s * 0.025f)
        val gc = tint ?: Gold
        rr(cx - s * 0.22f, cy + s * 0.1f, s * 0.44f, s * 0.08f, s * 0.03f, vg(GoldLight, GoldDark, cy, cy + s * 0.2f))
        rr(cx - s * 0.04f, cy + s * 0.18f, s * 0.08f, s * 0.2f, s * 0.02f, vg(Color(0xFF8A5A2A), Color(0xFF4A2C12), cy, cy + s * 0.4f))
        drawCircle(gc, s * 0.06f, Offset(cx, cy + s * 0.4f))
    }
}
private fun DrawScope.shield(cx: Float, cy: Float, s: Float, tint: Color?) {
    val body = p(Offset(cx - s * 0.34f, cy - s * 0.38f), Offset(cx + s * 0.34f, cy - s * 0.38f), Offset(cx + s * 0.32f, cy + s * 0.05f), Offset(cx, cy + s * 0.44f), Offset(cx - s * 0.32f, cy + s * 0.05f))
    val c1 = tint ?: SteelLight
    val c2 = if (tint != null) darken(tint, 0.4f) else SteelDark
    drawPath(body, vg(c1, c2, cy - s * 0.4f, cy + s * 0.45f))
    drawPath(body, Gold, style = Stroke(s * 0.05f))
    drawPath(p(Offset(cx, cy - s * 0.3f), Offset(cx, cy + s * 0.3f)), Color.White.copy(alpha = 0.25f), style = Stroke(s * 0.03f))
    drawCircle(Gold, s * 0.09f, Offset(cx, cy - s * 0.03f))
    drawCircle(GoldLight, s * 0.05f, Offset(cx, cy - s * 0.05f))
}

/** Zeichnet ein Icon zentriert in (cx, cy) mit Kantenlänge s. */
fun DrawScope.drawIcon(icon: GI, cx: Float, cy: Float, s: Float, tint: Color? = null) {
    val f = s / 100f
    when (icon) {
        GI.GOLD -> {
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF4B8), Color(0xFFEBC24A), Color(0xFFA57A18)), center = Offset(cx - 14 * f, cy - 14 * f), radius = 46 * f), 44 * f, Offset(cx, cy))
            drawCircle(Color(0xFF7A5610), 44 * f, Offset(cx, cy), style = Stroke(5 * f))
            drawCircle(Color(0x66FFF6C8), 31 * f, Offset(cx, cy), style = Stroke(3 * f))
            drawArc(Color(0xAAFFFFFF), 205f, 70f, false, Offset(cx - 30 * f, cy - 30 * f), Size(60 * f, 60 * f), style = Stroke(5 * f))
        }
        GI.WOOD -> {
            for (i in 0..1) {
                val y = cy + (if (i == 0) 8f else -14f) * f
                rr(cx - 40 * f, y - 11 * f, 80 * f, 22 * f, 11 * f, vg(Color(0xFFB07A42), Color(0xFF6B4520), y - 11 * f, y + 11 * f))
                drawCircle(Color(0xFFE0BC84), 10 * f, Offset(cx + 30 * f, y))
                drawCircle(Color(0xFFA97A45), 10 * f, Offset(cx + 30 * f, y), style = Stroke(1.5f * f))
                drawCircle(Color(0xFFA97A45), 4 * f, Offset(cx + 30 * f, y), style = Stroke(1.5f * f))
                line(Offset(cx - 34 * f, y - 3 * f), Offset(cx + 10 * f, y - 3 * f), Color(0x553A1E0A), 2 * f)
            }
        }
        GI.ORE -> {
            val rock = p(Offset(cx - 42 * f, cy + 28 * f), Offset(cx - 32 * f, cy - 16 * f), Offset(cx - 6 * f, cy - 38 * f), Offset(cx + 30 * f, cy - 22 * f), Offset(cx + 44 * f, cy + 26 * f))
            drawPath(rock, lg(Color(0xFFB4BAC2), Color(0xFF5B6068), cx - 40 * f, cy - 40 * f, cx + 40 * f, cy + 40 * f))
            drawPath(p(Offset(cx - 32 * f, cy - 16 * f), Offset(cx - 6 * f, cy - 38 * f), Offset(cx + 2 * f, cy - 2 * f), Offset(cx - 30 * f, cy + 6 * f)), Color(0x88FFFFFF))
            drawPath(p(Offset(cx + 2 * f, cy - 2 * f), Offset(cx + 30 * f, cy - 22 * f), Offset(cx + 44 * f, cy + 26 * f), Offset(cx + 10 * f, cy + 28 * f)), Color(0x66000000))
            drawPath(rock, Color(0xFF2A2E33), style = Stroke(3 * f))
        }
        GI.CRYSTAL -> {
            val shards = listOf(listOf(Offset(cx - 28 * f, cy + 34 * f), Offset(cx - 34 * f, cy - 4 * f), Offset(cx - 18 * f, cy - 20 * f), Offset(cx - 8 * f, cy + 34 * f)),
                listOf(Offset(cx - 10 * f, cy + 36 * f), Offset(cx - 2 * f, cy - 46 * f), Offset(cx + 14 * f, cy - 10 * f), Offset(cx + 14 * f, cy + 36 * f)),
                listOf(Offset(cx + 14 * f, cy + 34 * f), Offset(cx + 18 * f, cy - 10 * f), Offset(cx + 36 * f, cy + 2 * f), Offset(cx + 40 * f, cy + 34 * f)))
            for (sh in shards) {
                val path = pl(sh)
                drawPath(path, vg(Color(0xFFD9BCFF), Color(0xFF7A4FC4), cy - 46 * f, cy + 36 * f))
                drawPath(path, Color(0xFF4B2A80), style = Stroke(2.5f * f))
                line(sh[1], sh[0], Color.White.copy(alpha = 0.5f), 2 * f)
            }
        }
        GI.GEMS -> {
            val gem = p(Offset(cx - 34 * f, cy - 6 * f), Offset(cx - 18 * f, cy - 36 * f), Offset(cx + 18 * f, cy - 36 * f), Offset(cx + 34 * f, cy - 6 * f), Offset(cx, cy + 38 * f))
            drawPath(gem, vg(Color(0xFF8FFFF0), Color(0xFF1F9E9A), cy - 36 * f, cy + 38 * f))
            drawPath(p(Offset(cx - 18 * f, cy - 36 * f), Offset(cx + 18 * f, cy - 36 * f), Offset(cx + 10 * f, cy - 10 * f), Offset(cx - 10 * f, cy - 10 * f)), Color(0xCCFFFFFF))
            drawPath(gem, Color(0xFF0D5F5F), style = Stroke(3 * f))
            val small = p(Offset(cx + 18 * f, cy + 10 * f), Offset(cx + 28 * f, cy + 2 * f), Offset(cx + 40 * f, cy + 10 * f), Offset(cx + 28 * f, cy + 30 * f))
            drawPath(small, vg(Color(0xFFFF9A8E), Color(0xFFB32A2A), cy, cy + 30 * f))
            drawPath(small, Color(0xFF6E1414), style = Stroke(2 * f))
        }
        GI.AETHER -> {
            drawCircle(rg(Color(0x997FE8FF), cx, cy, 50 * f), 50 * f, Offset(cx, cy))
            drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFF7FE8FF), Color(0xFF2E8FD1)), center = Offset(cx - 6 * f, cy - 6 * f), radius = 26 * f), 24 * f, Offset(cx, cy))
            drawCircle(Color(0xFFD6FBFF), 24 * f, Offset(cx, cy), style = Stroke(2 * f))
            star4(cx - 30 * f, cy - 22 * f, 9 * f, 3 * f, Color.White); star4(cx + 32 * f, cy + 10 * f, 7 * f, 2.5f, Color.White); star4(cx + 14 * f, cy - 36 * f, 6 * f, 2f * f, Color.White)
        }
        GI.ATTACK -> sword(cx, cy, s, 45f, null)
        GI.DEFENSE, GI.SHIELD -> shield(cx, cy, s, null)
        GI.POWER -> {
            drawCircle(rg(Color(0x66B48CFF), cx, cy, 50 * f), 50 * f, Offset(cx, cy))
            star4(cx, cy, 44 * f, 13 * f, Color(0xFFC9A6FF))
            star4(cx, cy, 30 * f, 9 * f, Color.White)
        }
        GI.KNOWLEDGE, GI.BOOK -> {
            rr(cx - 44 * f, cy - 26 * f, 88 * f, 56 * f, 6 * f, vg(Color(0xFF7A4420), Color(0xFF3E1F0C), cy - 26 * f, cy + 30 * f))
            val left = p(Offset(cx - 38 * f, cy - 22 * f), Offset(cx - 2 * f, cy - 14 * f), Offset(cx - 2 * f, cy + 22 * f), Offset(cx - 38 * f, cy + 14 * f))
            val right = p(Offset(cx + 2 * f, cy - 14 * f), Offset(cx + 38 * f, cy - 22 * f), Offset(cx + 38 * f, cy + 14 * f), Offset(cx + 2 * f, cy + 22 * f))
            drawPath(left, vg(Color(0xFFF6EDD4), Color(0xFFCDB98F), cy - 22 * f, cy + 22 * f))
            drawPath(right, vg(Color(0xFFEFE3C6), Color(0xFFBFA87C), cy - 22 * f, cy + 22 * f))
            for (i in 0..2) {
                val y = cy - 8 * f + i * 9 * f
                line(Offset(cx - 32 * f, y), Offset(cx - 8 * f, y + 2 * f), Color(0xFF6B5A3A), 2 * f)
                line(Offset(cx + 8 * f, y + 2 * f), Offset(cx + 32 * f, y), Color(0xFF6B5A3A), 2 * f)
            }
            line(Offset(cx, cy - 16 * f), Offset(cx, cy + 24 * f), Color(0xFF4A2A12), 3 * f)
        }
        GI.MORALE, GI.FLAG -> {
            val fc = tint ?: Color(0xFFD9473B)
            line(Offset(cx - 24 * f, cy + 42 * f), Offset(cx - 24 * f, cy - 44 * f), Color(0xFF8A6A3A), 6 * f)
            drawCircle(Gold, 5 * f, Offset(cx - 24 * f, cy - 44 * f))
            drawPath(p(Offset(cx - 24 * f, cy - 40 * f), Offset(cx + 40 * f, cy - 32 * f), Offset(cx + 22 * f, cy - 12 * f), Offset(cx + 40 * f, cy + 8 * f), Offset(cx - 24 * f, cy)), vg(lighten(fc, 0.25f), darken(fc, 0.6f), cy - 40 * f, cy + 8 * f))
        }
        GI.LUCK -> {
            for ((dx, dy) in listOf(-16f to -16f, 16f to -16f, -16f to 16f, 16f to 16f)) {
                drawCircle(Brush.radialGradient(listOf(Color(0xFFB8F58A), Color(0xFF2F8F2F)), center = Offset(cx + (dx - 6) * f, cy + (dy - 6) * f), radius = 20 * f), 17 * f, Offset(cx + dx * f, cy + dy * f))
            }
            line(Offset(cx, cy), Offset(cx + 12 * f, cy + 42 * f), Color(0xFF2F7A2F), 5 * f)
            drawCircle(Color.White.copy(alpha = 0.35f), 5 * f, Offset(cx - 20 * f, cy - 20 * f))
        }
        GI.MOVEMENT -> {
            for (i in 0..1) {
                val y = cy + 24 * f - i * 32 * f
                drawPath(p(Offset(cx - 36 * f, y), Offset(cx, y - 30 * f), Offset(cx + 36 * f, y), Offset(cx + 36 * f, y + 12 * f), Offset(cx, y - 18 * f), Offset(cx - 36 * f, y + 12 * f)),
                    vg(lighten(MoveGreen, 0.3f), darken(MoveGreen, 0.6f), y - 30 * f, y + 12 * f))
            }
        }
        GI.MANA -> {
            val drop = Path().apply { moveTo(cx, cy - 44 * f); cubicTo(cx + 30 * f, cy - 8 * f, cx + 34 * f, cy + 14 * f, cx, cy + 42 * f); cubicTo(cx - 34 * f, cy + 14 * f, cx - 30 * f, cy - 8 * f, cx, cy - 44 * f); close() }
            drawPath(drop, lg(Color(0xFFB8E0FF), Color(0xFF2D6FD1), cx - 20 * f, cy - 20 * f, cx + 20 * f, cy + 40 * f))
            drawCircle(Color.White.copy(alpha = 0.55f), 7 * f, Offset(cx - 10 * f, cy + 2 * f))
        }
        GI.XP, GI.STAR -> { drawCircle(rg(Color(0x66F7E3A4), cx, cy, 50 * f), 50 * f, Offset(cx, cy)); star5(cx, cy, 42 * f, Color(0xFFF3D678)); star5(cx, cy, 28 * f, Color(0xFFFFF6C8)) }
        GI.HP -> {
            val h = Path().apply { moveTo(cx, cy + 40 * f); cubicTo(cx - 60 * f, cy - 4 * f, cx - 30 * f, cy - 44 * f, cx, cy - 14 * f); cubicTo(cx + 30 * f, cy - 44 * f, cx + 60 * f, cy - 4 * f, cx, cy + 40 * f); close() }
            drawPath(h, vg(Color(0xFFFF8A80), Color(0xFFB3201A), cy - 40 * f, cy + 40 * f))
            drawCircle(Color.White.copy(alpha = 0.45f), 7 * f, Offset(cx - 16 * f, cy - 18 * f))
        }
        GI.TOWN -> {
            val roof = tint ?: Color(0xFF3F7FCF)
            drawCircle(rg(roof.copy(alpha = 0.25f), cx, cy, 50 * f), 50 * f, Offset(cx, cy))
            for (dx in listOf(-36f, 16f)) {
                val tx = cx + dx * f
                rr(tx, cy - 22 * f, 20 * f, 60 * f, 3 * f, vg(Color(0xFFE6E1D4), Color(0xFF9B9380), cy - 22 * f, cy + 38 * f))
                val stone = Brush.verticalGradient(listOf(Color(0xFFD9D2C2), Color(0xFFD9D2C2)))
                for (k in 0..2) rr(tx + k * 8 * f, cy - 28 * f, 5 * f, 8 * f, 1 * f, stone)
                drawPath(p(Offset(tx, cy - 28 * f), Offset(tx + 10 * f, cy - 48 * f), Offset(tx + 20 * f, cy - 28 * f)), vg(lighten(roof, 0.2f), darken(roof, 0.6f), cy - 48 * f, cy - 28 * f))
                drawCircle(Color(0xFFFFE9A0), 3 * f, Offset(tx + 10 * f, cy - 4 * f))
            }
            rr(cx - 16 * f, cy + 4 * f, 32 * f, 34 * f, 3 * f, vg(Color(0xFFDDD7C8), Color(0xFF8A8270), cy + 4 * f, cy + 38 * f))
            drawPath(p(Offset(cx - 18 * f, cy + 6 * f), Offset(cx, cy - 26 * f), Offset(cx + 18 * f, cy + 6 * f)), vg(GoldLight, Gold, cy - 26 * f, cy + 6 * f))
            drawPath(Path().apply { moveTo(cx - 7 * f, cy + 38 * f); lineTo(cx - 7 * f, cy + 26 * f); arcTo(androidx.compose.ui.geometry.Rect(cx - 7 * f, cy + 16 * f, cx + 7 * f, cy + 30 * f), 180f, 180f, false); lineTo(cx + 7 * f, cy + 38 * f); close() }, Color(0xFF2A1E12))
        }
        GI.HERO -> {
            val dome = p(Offset(cx - 30 * f, cy + 14 * f), Offset(cx - 26 * f, cy - 26 * f), Offset(cx, cy - 40 * f), Offset(cx + 26 * f, cy - 26 * f), Offset(cx + 30 * f, cy + 14 * f))
            drawPath(dome, lg(SteelLight, SteelDark, cx - 30 * f, cy - 40 * f, cx + 30 * f, cy + 14 * f))
            drawPath(dome, Gold, style = Stroke(3 * f))
            rr(cx - 24 * f, cy - 4 * f, 48 * f, 8 * f, 3 * f, Brush.verticalGradient(listOf(Ink, Ink)))
            rr(cx - 2 * f, cy - 4 * f, 4 * f, 24 * f, 1 * f, Brush.verticalGradient(listOf(Gold, Gold)))
            val pc = tint ?: Color(0xFFD4403D)
            drawPath(Path().apply { moveTo(cx, cy - 40 * f); cubicTo(cx - 4 * f, cy - 60 * f, cx + 34 * f, cy - 58 * f, cx + 30 * f, cy - 34 * f); cubicTo(cx + 20 * f, cy - 44 * f, cx + 10 * f, cy - 44 * f, cx, cy - 40 * f); close() }, vg(lighten(pc, 0.3f), darken(pc, 0.6f), cy - 60 * f, cy - 34 * f))
        }
        GI.END_TURN -> {
            rr(cx - 28 * f, cy - 46 * f, 56 * f, 10 * f, 3 * f, vg(GoldLight, GoldDark, cy - 46 * f, cy - 36 * f))
            rr(cx - 28 * f, cy + 36 * f, 56 * f, 10 * f, 3 * f, vg(GoldLight, GoldDark, cy + 36 * f, cy + 46 * f))
            val glass = p(Offset(cx - 24 * f, cy - 36 * f), Offset(cx + 24 * f, cy - 36 * f), Offset(cx + 4 * f, cy), Offset(cx + 24 * f, cy + 36 * f), Offset(cx - 24 * f, cy + 36 * f), Offset(cx - 4 * f, cy))
            drawPath(glass, Color(0x55BFE6FF))
            drawPath(glass, Color(0xFFD9F4FF), style = Stroke(2.5f * f))
            drawPath(p(Offset(cx - 18 * f, cy - 30 * f), Offset(cx + 18 * f, cy - 30 * f), Offset(cx + 2 * f, cy - 2 * f), Offset(cx - 2 * f, cy - 2 * f)), Color(0xFFF1D27A))
            drawPath(p(Offset(cx - 16 * f, cy + 34 * f), Offset(cx + 16 * f, cy + 34 * f), Offset(cx + 10 * f, cy + 20 * f), Offset(cx - 10 * f, cy + 20 * f)), Color(0xFFF1D27A))
            line(Offset(cx, cy), Offset(cx, cy + 18 * f), Color(0xFFF1D27A), 3 * f)
        }
        GI.LOG -> {
            rr(cx - 32 * f, cy - 40 * f, 64 * f, 80 * f, 6 * f, vg(Color(0xFFF3E9CF), Color(0xFFC4AE82), cy - 40 * f, cy + 40 * f))
            for ((x, y) in listOf(cx - 32f to cy - 40f, cx + 32f to cy + 40f)) drawOval(vg(Color(0xFFE6D7B4), Color(0xFF9E865A), y - 10 * f, y + 10 * f), Offset(x - 7 * f, y - 10 * f), Size(14 * f, 20 * f))
            for (i in 0..3) line(Offset(cx - 20 * f, cy - 22 * f + i * 13 * f), Offset(cx + 20 * f, cy - 22 * f + i * 13 * f), Color(0xFF6B5A3A), 2.5f * f)
        }
        GI.SPELL -> {
            drawCircle(rg(Color(0x8845C6D8), cx, cy, 50 * f), 50 * f, Offset(cx, cy))
            star4(cx, cy, 44 * f, 12 * f, Color(0xFFBFF4FF)); star4(cx, cy, 30 * f, 8 * f, Color.White)
            star4(cx + 30 * f, cy - 26 * f, 10 * f, 3.5f * f, Color.White); star4(cx - 30 * f, cy + 22 * f, 8 * f, 3 * f, Color.White)
        }
        GI.WAIT -> {
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF6DC), Color(0xFFD9C79A)), center = Offset(cx - 8 * f, cy - 8 * f), radius = 40 * f), 40 * f, Offset(cx, cy))
            drawCircle(Gold, 40 * f, Offset(cx, cy), style = Stroke(5 * f))
            for (i in 0 until 12) { val a = i * Math.PI / 6; line(Offset(cx + (34 * Math.cos(a)).toFloat() * f, cy + (34 * Math.sin(a)).toFloat() * f), Offset(cx + (30 * Math.cos(a)).toFloat() * f, cy + (30 * Math.sin(a)).toFloat() * f), Color(0xFF6B5A3A), 2 * f) }
            line(Offset(cx, cy), Offset(cx, cy - 24 * f), Color(0xFF2A2E33), 4 * f); line(Offset(cx, cy), Offset(cx + 18 * f, cy + 8 * f), Color(0xFF2A2E33), 4 * f)
            drawCircle(Blood, 4 * f, Offset(cx, cy))
        }
        GI.AUTO, GI.SWORDS -> { sword(cx, cy, s, 45f, null); sword(cx, cy, s, -45f, null) }
        GI.FLEE -> {
            drawPath(p(Offset(cx - 40 * f, cy - 14 * f), Offset(cx + 6 * f, cy - 14 * f), Offset(cx + 6 * f, cy - 30 * f), Offset(cx + 42 * f, cy), Offset(cx + 6 * f, cy + 30 * f), Offset(cx + 6 * f, cy + 14 * f), Offset(cx - 40 * f, cy + 14 * f)), vg(Color(0xFFFFB0A0), Color(0xFFB3352A), cy - 30 * f, cy + 30 * f))
            line(Offset(cx - 40 * f, cy - 26 * f), Offset(cx - 10 * f, cy - 26 * f), Color(0x88FFFFFF), 4 * f); line(Offset(cx - 44 * f, cy + 26 * f), Offset(cx - 14 * f, cy + 26 * f), Color(0x88FFFFFF), 4 * f)
        }
        GI.CLOSE -> { line(Offset(cx - 24 * f, cy - 24 * f), Offset(cx + 24 * f, cy + 24 * f), Gold, 10 * f); line(Offset(cx + 24 * f, cy - 24 * f), Offset(cx - 24 * f, cy + 24 * f), Gold, 10 * f) }
        GI.BACK -> { drawPath(p(Offset(cx + 16 * f, cy - 30 * f), Offset(cx - 18 * f, cy), Offset(cx + 16 * f, cy + 30 * f)), Gold, style = Stroke(10 * f, cap = StrokeCap.Round)) }
        GI.ARROW_RIGHT -> { line(Offset(cx - 30 * f, cy), Offset(cx + 26 * f, cy), Gold, 8 * f); drawPath(p(Offset(cx + 10 * f, cy - 18 * f), Offset(cx + 34 * f, cy), Offset(cx + 10 * f, cy + 18 * f)), Gold) }
        GI.PLAY -> { drawPath(p(Offset(cx - 22 * f, cy - 34 * f), Offset(cx + 36 * f, cy), Offset(cx - 22 * f, cy + 34 * f)), vg(GoldLight, Gold, cy - 34 * f, cy + 34 * f)) }
        GI.PAUSE -> { rr(cx - 24 * f, cy - 30 * f, 16 * f, 60 * f, 3 * f, vg(GoldLight, Gold, cy - 30 * f, cy + 30 * f)); rr(cx + 8 * f, cy - 30 * f, 16 * f, 60 * f, 3 * f, vg(GoldLight, Gold, cy - 30 * f, cy + 30 * f)) }
        GI.IMPORT, GI.EXPORT -> {
            val up = icon == GI.EXPORT
            drawPath(p(Offset(cx - 36 * f, cy + 2 * f), Offset(cx - 24 * f, cy + 2 * f), Offset(cx - 24 * f, cy + 28 * f), Offset(cx + 24 * f, cy + 28 * f), Offset(cx + 24 * f, cy + 2 * f), Offset(cx + 36 * f, cy + 2 * f), Offset(cx + 36 * f, cy + 40 * f), Offset(cx - 36 * f, cy + 40 * f)), vg(Color(0xFFB48A4A), Color(0xFF6B4520), cy, cy + 40 * f))
            val dir = if (up) -1f else 1f
            line(Offset(cx, cy - dir * 36 * f), Offset(cx, cy + dir * 14 * f), Gold, 8 * f)
            drawPath(p(Offset(cx - 16 * f, cy + dir * 2 * f), Offset(cx, cy + dir * 22 * f), Offset(cx + 16 * f, cy + dir * 2 * f)), Gold)
        }
        GI.BUILD -> {
            rotate(-40f, Offset(cx, cy)) { rr(cx - 5 * f, cy - 10 * f, 10 * f, 52 * f, 3 * f, vg(Color(0xFFB07A42), Color(0xFF5A3818), cy - 10 * f, cy + 42 * f)); rr(cx - 26 * f, cy - 36 * f, 52 * f, 24 * f, 5 * f, vg(SteelLight, SteelDark, cy - 36 * f, cy - 12 * f)) }
        }
        GI.RECRUIT -> { drawCircle(vg(Color(0xFF3A4552), Color(0xFF1C222A), cy - 40 * f, cy + 40 * f), 40 * f, Offset(cx, cy)); drawCircle(Gold, 40 * f, Offset(cx, cy), style = Stroke(4 * f)); line(Offset(cx - 20 * f, cy), Offset(cx + 20 * f, cy), Gold, 8 * f); line(Offset(cx, cy - 20 * f), Offset(cx, cy + 20 * f), Gold, 8 * f) }
        GI.TAVERN -> {
            rr(cx - 26 * f, cy - 26 * f, 44 * f, 64 * f, 8 * f, vg(Color(0xFFD9A05A), Color(0xFF8A5424), cy - 26 * f, cy + 38 * f))
            drawArc(Color(0xFF8A5424), -90f, 180f, false, Offset(cx + 6 * f, cy - 12 * f), Size(36 * f, 40 * f), style = Stroke(8 * f))
            for (t in listOf(Triple(-16f, -30f, 12f), Triple(0f, -34f, 14f), Triple(16f, -30f, 12f))) { val (dx, dy, r) = t; drawCircle(Color(0xFFFFFBE8), r * f, Offset(cx + dx * f, cy + dy * f)) }
        }
        GI.MARKET -> {
            line(Offset(cx, cy - 40 * f), Offset(cx, cy + 40 * f), Color(0xFFB48A4A), 6 * f); line(Offset(cx - 36 * f, cy - 30 * f), Offset(cx + 36 * f, cy - 30 * f), Color(0xFFB48A4A), 6 * f); rr(cx - 20 * f, cy + 36 * f, 40 * f, 8 * f, 2 * f, vg(Gold, GoldDark, cy + 36 * f, cy + 44 * f))
            for (dx in listOf(-34f, 34f)) {
                line(Offset(cx + dx * f, cy - 30 * f), Offset(cx + dx * f - 14 * f, cy + 4 * f), Gold, 2.5f * f); line(Offset(cx + dx * f, cy - 30 * f), Offset(cx + dx * f + 14 * f, cy + 4 * f), Gold, 2.5f * f)
                drawArc(Gold, 0f, 180f, false, Offset(cx + (dx - 16) * f, cy - 2 * f), Size(32 * f, 24 * f), style = Stroke(5 * f))
            }
        }
        GI.GARRISON, GI.SIEGE -> {
            rr(cx - 22 * f, cy - 32 * f, 44 * f, 76 * f, 3 * f, vg(Color(0xFFE2DED3), Color(0xFF8A8270), cy - 32 * f, cy + 44 * f))
            for (k in 0..2) rr((cx - 22 + k * 17) * f, (cy - 40) * f, 10 * f, 10 * f, 1 * f, vg(Color(0xFFD9D2C2), Color(0xFFD9D2C2), cy - 40 * f, cy - 30 * f))
            drawPath(Path().apply { moveTo((cx - 8) * f, (cy + 44) * f); lineTo((cx - 8) * f, (cy + 26) * f); arcTo(androidx.compose.ui.geometry.Rect((cx - 8) * f, (cy + 10) * f, (cx + 8) * f, (cy + 26) * f), 180f, 180f, false); lineTo((cx + 8) * f, (cy + 44) * f); close() }, Color(0xFF2A1E12))
            drawCircle(Color(0xFFFFE9A0), 3.5f * f, Offset(cx * f, (cy - 12) * f))
        }
        GI.CARAVAN -> {
            drawPath(p(Offset(cx - 34 * f, cy - 10 * f), Offset(cx - 26 * f, cy - 36 * f), Offset(cx + 26 * f, cy - 36 * f), Offset(cx + 34 * f, cy - 10 * f)), vg(Color(0xFFF0E4C4), Color(0xFFB9A578), cy - 36 * f, cy - 10 * f))
            rr(cx - 38 * f, cy - 12 * f, 76 * f, 26 * f, 3 * f, vg(Color(0xFFB07A42), Color(0xFF6B4520), cy - 12 * f, cy + 14 * f))
            for (dx in listOf(-22f, 22f)) { drawCircle(vg(Color(0xFF5A3A1A), Color(0xFF2A1A0A), cy + 10 * f, cy + 36 * f), 13 * f, Offset(cx + dx * f, cy + 24 * f)); drawCircle(Gold, 13 * f, Offset(cx + dx * f, cy + 24 * f), style = Stroke(2.5f * f)) }
        }
        GI.SKULL -> {
            val sc = tint ?: Color(0xFFEFEAE0)
            drawCircle(vg(lighten(sc, 0.1f), darken(sc, 0.65f), cy - 40 * f, cy + 16 * f), 36 * f, Offset(cx, cy - 6 * f))
            rr(cx - 22 * f, cy + 16 * f, 44 * f, 22 * f, 6 * f, vg(sc, darken(sc, 0.6f), cy + 16 * f, cy + 38 * f))
            for (dx in listOf(-15f, 15f)) drawCircle(Ink, 10 * f, Offset(cx + dx * f, cy - 8 * f))
            drawPath(p(Offset(cx, cy + 2 * f), Offset(cx - 5 * f, cy + 12 * f), Offset(cx + 5 * f, cy + 12 * f)), Ink)
            for (k in 0..3) line(Offset((cx - 15 + k * 10) * f, cy + 22 * f), Offset((cx - 15 + k * 10) * f, cy + 34 * f), darken(sc, 0.5f), 2 * f)
        }
        GI.CROWN -> {
            val cr = p(Offset(cx - 40 * f, cy + 26 * f), Offset(cx - 46 * f, cy - 28 * f), Offset(cx - 20 * f, cy - 2 * f), Offset(cx, cy - 36 * f), Offset(cx + 20 * f, cy - 2 * f), Offset(cx + 46 * f, cy - 28 * f), Offset(cx + 40 * f, cy + 26 * f))
            drawPath(cr, vg(GoldLight, GoldDark, cy - 36 * f, cy + 26 * f)); drawPath(cr, Color(0xFF4A3410), style = Stroke(2.5f * f))
            for (dx in listOf(-28f, 0f, 28f)) drawCircle(if (dx == 0f) Blood else Tears, 5 * f, Offset(cx + dx * f, cy + 12 * f))
        }
        GI.TEARS -> {
            val sh = p(Offset(cx, cy - 44 * f), Offset(cx + 22 * f, cy - 4 * f), Offset(cx, cy + 44 * f), Offset(cx - 22 * f, cy - 4 * f))
            drawCircle(rg(Color(0x6645C6D8), cx, cy, 50 * f), 50 * f, Offset(cx, cy))
            drawPath(sh, vg(Color(0xFFD6FBFF), Color(0xFF2E9FB3), cy - 44 * f, cy + 44 * f)); drawPath(sh, Color(0xFF1E6F80), style = Stroke(2.5f * f))
            drawPath(p(Offset(cx, cy - 40 * f), Offset(cx - 16 * f, cy - 4 * f), Offset(cx, cy + 4 * f)), Color(0xAAFFFFFF))
        }
        GI.BLOOD -> {
            val drop = Path().apply { moveTo(cx, cy - 44 * f); cubicTo(cx + 30 * f, cy - 8 * f, cx + 34 * f, cy + 14 * f, cx, cy + 42 * f); cubicTo(cx - 34 * f, cy + 14 * f, cx - 30 * f, cy - 8 * f, cx, cy - 44 * f); close() }
            drawCircle(rg(Color(0x66C8352C), cx, cy, 50 * f), 50 * f, Offset(cx, cy))
            drawPath(drop, vg(Color(0xFFFF9A8E), Color(0xFF8E1A14), cy - 44 * f, cy + 42 * f))
            drawCircle(Color.White.copy(alpha = 0.5f), 6 * f, Offset(cx - 10 * f, cy + 2 * f))
        }
        GI.TALENT -> { drawCircle(vg(Color(0xFF3A2F16), Color(0xFF1A1408), cy - 40 * f, cy + 40 * f), 40 * f, Offset(cx, cy)); drawCircle(Gold, 40 * f, Offset(cx, cy), style = Stroke(4 * f)); star5(cx, cy, 26 * f, GoldLight) }
        GI.MAP -> {
            drawPath(p(Offset(cx - 42 * f, cy - 30 * f), Offset(cx - 14 * f, cy - 38 * f), Offset(cx + 14 * f, cy - 30 * f), Offset(cx + 42 * f, cy - 38 * f), Offset(cx + 42 * f, cy + 30 * f), Offset(cx + 14 * f, cy + 38 * f), Offset(cx - 14 * f, cy + 30 * f), Offset(cx - 42 * f, cy + 38 * f)), vg(Color(0xFFF3E9CF), Color(0xFFB9A578), cy - 38 * f, cy + 38 * f))
            line(Offset(cx - 14 * f, cy - 30 * f), Offset(cx - 14 * f, cy + 30 * f), Color(0xFF8A7250), 2 * f); line(Offset(cx + 14 * f, cy - 30 * f), Offset(cx + 14 * f, cy + 30 * f), Color(0xFF8A7250), 2 * f)
            drawPath(Path().apply { moveTo(cx - 30 * f, cy + 20 * f); cubicTo(cx - 10 * f, cy - 10 * f, cx + 10 * f, cy + 24 * f, cx + 30 * f, cy - 16 * f) }, Blood, style = Stroke(3 * f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5 * f, 4 * f))))
            drawCircle(Blood, 4 * f, Offset(cx + 30 * f, cy - 16 * f))
        }
        GI.CAMPAIGN -> {
            rr(cx - 36 * f, cy - 40 * f, 72 * f, 80 * f, 6 * f, vg(Color(0xFF7A2E24), Color(0xFF3A120C), cy - 40 * f, cy + 40 * f))
            rr(cx - 36 * f, cy - 40 * f, 14 * f, 80 * f, 6 * f, vg(Color(0xFF5A1E16), Color(0xFF2A0A06), cy - 40 * f, cy + 40 * f))
            drawPath(p(Offset(cx - 8 * f, cy - 36 * f), Offset(cx + 28 * f, cy - 36 * f), Offset(cx + 28 * f, cy + 10 * f), Offset(cx + 10 * f, cy - 2 * f), Offset(cx - 8 * f, cy + 10 * f)), vg(GoldLight, Gold, cy - 36 * f, cy + 10 * f))
            rr(cx - 4 * f, cy + 22 * f, 28 * f, 5 * f, 2 * f, vg(TextDim, TextDim, cy, cy + 5 * f)); rr(cx - 4 * f, cy + 31 * f, 18 * f, 4 * f, 2 * f, vg(TextMuted, TextMuted, cy, cy + 4 * f))
        }
        GI.DICE -> {
            rr(cx - 38 * f, cy - 38 * f, 76 * f, 76 * f, 14 * f, vg(Color(0xFFF3EBDD), Color(0xFFB9AE96), cy - 38 * f, cy + 38 * f)); rrs(cx - 38 * f, cy - 38 * f, 76 * f, 76 * f, 14 * f, Color(0xFF5A4A30), 3 * f)
            for ((dx, dy) in listOf(0f to 0f, -20f to -20f, 20f to -20f, -20f to 20f, 20f to 20f)) drawCircle(Ink, 6 * f, Offset(cx + dx * f, cy + dy * f))
        }
        GI.OPTIONS -> {
            for (i in 0 until 8) rotate(i * 45f, Offset(cx, cy)) { rr(cx - 7 * f, cy - 46 * f, 14 * f, 22 * f, 3 * f, vg(SteelLight, SteelDark, cy - 46 * f, cy - 24 * f)) }
            drawCircle(vg(SteelLight, SteelDark, cy - 36 * f, cy + 36 * f), 30 * f, Offset(cx, cy)); drawCircle(BgDeep, 12 * f, Offset(cx, cy))
        }
        GI.SINGLE -> drawIcon(GI.HERO, cx, cy, s, tint)
        GI.MULTI -> { drawIcon(GI.HERO, cx + 14 * f, cy + 10 * f, s * 0.7f, tint); drawIcon(GI.HERO, cx - 12 * f, cy - 8 * f, s * 0.85f, null) }
        GI.DYNASTY -> drawIcon(GI.CROWN, cx, cy, s, tint)
        GI.SAVE -> drawIcon(GI.CHEST, cx, cy, s, tint)
        GI.SOUND -> {
            drawPath(p(Offset(cx - 36 * f, cy - 12 * f), Offset(cx - 18 * f, cy - 12 * f), Offset(cx + 4 * f, cy - 34 * f), Offset(cx + 4 * f, cy + 34 * f), Offset(cx - 18 * f, cy + 12 * f), Offset(cx - 36 * f, cy + 12 * f)), vg(GoldLight, Gold, cy - 34 * f, cy + 34 * f))
            drawArc(Gold, -60f, 120f, false, Offset(cx + 4 * f, cy - 22 * f), Size(44 * f, 44 * f), style = Stroke(5 * f))
            drawArc(Gold, -60f, 120f, false, Offset(cx + 4 * f, cy - 38 * f), Size(76 * f, 76 * f), style = Stroke(4 * f))
        }
        GI.MUSIC -> {
            line(Offset(cx - 12 * f, cy + 26 * f), Offset(cx - 12 * f, cy - 34 * f), Gold, 5 * f); line(Offset(cx + 24 * f, cy + 18 * f), Offset(cx + 24 * f, cy - 40 * f), Gold, 5 * f)
            drawPath(p(Offset(cx - 12 * f, cy - 34 * f), Offset(cx + 24 * f, cy - 40 * f), Offset(cx + 24 * f, cy - 26 * f), Offset(cx - 12 * f, cy - 20 * f)), Gold)
            drawOval(Gold, Offset(cx - 30 * f, cy + 16 * f), Size(26 * f, 18 * f)); drawOval(Gold, Offset(cx + 8 * f, cy + 8 * f), Size(26 * f, 18 * f))
        }
        GI.CHEST -> {
            drawPath(Path().apply { moveTo(cx - 40 * f, cy); lineTo(cx - 40 * f, cy - 10 * f); arcTo(androidx.compose.ui.geometry.Rect(cx - 40 * f, cy - 40 * f, cx + 40 * f, cy + 20 * f), 180f, 180f, false); lineTo(cx + 40 * f, cy); close() }, vg(Color(0xFFB07A42), Color(0xFF6B4520), cy - 30 * f, cy))
            rr(cx - 40 * f, cy, 80 * f, 34 * f, 4 * f, vg(Color(0xFF9E6A36), Color(0xFF5A3818), cy, cy + 34 * f))
            rr(cx - 40 * f, cy - 6 * f, 80 * f, 8 * f, 2 * f, vg(GoldLight, GoldDark, cy - 6 * f, cy + 2 * f)); rr(cx - 6 * f, cy - 12 * f, 12 * f, 30 * f, 2 * f, vg(GoldLight, GoldDark, cy - 12 * f, cy + 18 * f))
            drawRoundRect(Color(0xFF2A1A0A), Offset(cx - 40 * f, cy), Size(80 * f, 34 * f), androidx.compose.ui.geometry.CornerRadius(4 * f), style = Stroke(2 * f))
            drawCircle(rg(Color(0x55F7E3A4), cx, cy - 4 * f, 30 * f), 30 * f, Offset(cx, cy - 4 * f))
        }
        GI.ARTIFACT -> {
            drawArc(Gold, 200f, 140f, false, Offset(cx - 30 * f, cy - 44 * f), Size(60 * f, 60 * f), style = Stroke(4 * f))
            drawCircle(Brush.radialGradient(listOf(Color(0xFFD9C2FF), Color(0xFF7A4FC4)), center = Offset(cx - 4 * f, cy + 14 * f), radius = 22 * f), 18 * f, Offset(cx, cy + 16 * f))
            drawCircle(Gold, 18 * f, Offset(cx, cy + 16 * f), style = Stroke(3.5f * f))
        }
        GI.MINE -> {
            rotate(40f, Offset(cx, cy)) { rr(cx - 5 * f, cy - 12 * f, 10 * f, 56 * f, 3 * f, vg(Color(0xFFB07A42), Color(0xFF5A3818), cy - 12 * f, cy + 44 * f)) }
            drawArc(SteelLight, 200f, 140f, false, Offset(cx - 40 * f, cy - 44 * f), Size(80 * f, 70 * f), style = Stroke(9 * f, cap = StrokeCap.Round))
        }
        GI.GUARD -> { sword(cx, cy + 4 * f, s * 0.9f, 60f, null); sword(cx, cy + 4 * f, s * 0.9f, -60f, null); drawIcon(GI.SKULL, cx, cy, s * 0.9f, null) }
        GI.INFO -> { drawCircle(vg(Color(0xFF3A4552), Color(0xFF1C222A), cy - 40 * f, cy + 40 * f), 40 * f, Offset(cx, cy)); drawCircle(Gold, 40 * f, Offset(cx, cy), style = Stroke(4 * f)); drawCircle(Gold, 6 * f, Offset(cx, cy - 18 * f)); rr(cx - 4 * f, cy - 6 * f, 8 * f, 28 * f, 3 * f, vg(Gold, Gold, cy, cy + 28 * f)) }
        GI.LANGUAGE -> {
            drawCircle(vg(Color(0xFF3A6FA8), Color(0xFF1E3F66), cy - 40 * f, cy + 40 * f), 40 * f, Offset(cx, cy)); drawCircle(Gold, 40 * f, Offset(cx, cy), style = Stroke(4 * f))
            drawOval(Gold, Offset(cx - 18 * f, cy - 40 * f), Size(36 * f, 80 * f), style = Stroke(2.5f * f)); line(Offset(cx - 40 * f, cy), Offset(cx + 40 * f, cy), Gold, 2.5f * f); line(Offset(cx - 34 * f, cy - 20 * f), Offset(cx + 34 * f, cy - 20 * f), Gold, 2f * f); line(Offset(cx - 34 * f, cy + 20 * f), Offset(cx + 34 * f, cy + 20 * f), Gold, 2f * f)
        }
        GI.LOCK -> { drawArc(Gold, 180f, 180f, false, Offset(cx - 22 * f, cy - 36 * f), Size(44 * f, 50 * f), style = Stroke(8 * f)); rr(cx - 32 * f, cy - 12 * f, 64 * f, 50 * f, 6 * f, vg(GoldLight, GoldDark, cy - 12 * f, cy + 38 * f)); drawCircle(Ink, 6 * f, Offset(cx, cy + 8 * f)); rr(cx - 3 * f, cy + 8 * f, 6 * f, 14 * f, 2 * f, vg(Ink, Ink, cy, cy + 14 * f)) }
        GI.CHECK -> drawPath(p(Offset(cx - 34 * f, cy), Offset(cx - 10 * f, cy + 24 * f), Offset(cx + 36 * f, cy - 26 * f)), Positive, style = Stroke(10 * f, cap = StrokeCap.Round))
        GI.PLUS -> { line(Offset(cx - 26 * f, cy), Offset(cx + 26 * f, cy), Gold, 8 * f); line(Offset(cx, cy - 26 * f), Offset(cx, cy + 26 * f), Gold, 8 * f) }
        GI.MINUS -> line(Offset(cx - 26 * f, cy), Offset(cx + 26 * f, cy), Gold, 8 * f)
        GI.REFRESH -> {
            drawArc(Gold, -60f, 280f, false, Offset(cx - 34 * f, cy - 34 * f), Size(68 * f, 68 * f), style = Stroke(8 * f, cap = StrokeCap.Round))
            drawPath(p(Offset(cx + 20 * f, cy - 44 * f), Offset(cx + 46 * f, cy - 20 * f), Offset(cx + 14 * f, cy - 14 * f)), Gold)
        }
        GI.TRASH -> { rr(cx - 30 * f, cy - 36 * f, 60 * f, 10 * f, 3 * f, vg(Gold, GoldDark, cy - 36 * f, cy - 26 * f)); rr(cx - 8 * f, cy - 44 * f, 16 * f, 10 * f, 2 * f, vg(Gold, Gold, cy - 44 * f, cy - 34 * f)); drawPath(p(Offset(cx - 24 * f, cy - 22 * f), Offset(cx + 24 * f, cy - 22 * f), Offset(cx + 18 * f, cy + 42 * f), Offset(cx - 18 * f, cy + 42 * f)), vg(GoldLight, GoldDark, cy - 22 * f, cy + 42 * f)); for (dx in listOf(-8f, 0f, 8f)) line(Offset(cx + dx * f, cy - 14 * f), Offset(cx + dx * f, cy + 30 * f), Color(0xFF4A3410), 3 * f) }
        GI.TARGET -> { drawCircle(Gold, 30 * f, Offset(cx, cy), style = Stroke(5 * f)); drawCircle(Blood, 12 * f, Offset(cx, cy)); for ((dx, dy) in listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f)) line(Offset(cx + dx * 28 * f, cy + dy * 28 * f), Offset(cx + dx * 44 * f, cy + dy * 44 * f), Gold, 5 * f) }
        GI.EYE -> { drawPath(Path().apply { moveTo(cx - 44 * f, cy); cubicTo(cx - 20 * f, cy - 36 * f, cx + 20 * f, cy - 36 * f, cx + 44 * f, cy); cubicTo(cx + 20 * f, cy + 36 * f, cx - 20 * f, cy + 36 * f, cx - 44 * f, cy); close() }, vg(Color(0xFFF3EBDD), Color(0xFFB9AE96), cy - 30 * f, cy + 30 * f)); drawCircle(vg(Tears, TearsDark, cy - 14 * f, cy + 14 * f), 14 * f, Offset(cx, cy)); drawCircle(Ink, 7 * f, Offset(cx, cy)); drawCircle(Color.White, 3 * f, Offset(cx - 4 * f, cy - 4 * f)) }
        GI.SLEEP -> { drawCircle(vg(Color(0xFFD9E4FF), Color(0xFF6F86C8), cy - 36 * f, cy + 36 * f), 34 * f, Offset(cx, cy)); drawCircle(BgDeep.copy(alpha = 0.9f), 30 * f, Offset(cx + 16 * f, cy - 10 * f)); star4(cx + 22 * f, cy + 10 * f, 10 * f, 3.5f * f, GoldLight) }
        GI.FIRE -> { drawPath(Path().apply { moveTo(cx, cy - 46 * f); cubicTo(cx + 10 * f, cy - 20 * f, cx + 40 * f, cy - 10 * f, cx + 32 * f, cy + 20 * f); cubicTo(cx + 26 * f, cy + 40 * f, cx - 26 * f, cy + 40 * f, cx - 32 * f, cy + 20 * f); cubicTo(cx - 40 * f, cy - 10 * f, cx - 10 * f, cy - 20 * f, cx, cy - 46 * f); close() }, vg(Color(0xFFFFE08A), Color(0xFFD9473B), cy - 46 * f, cy + 40 * f)); drawPath(Path().apply { moveTo(cx, cy - 10 * f); cubicTo(cx + 6 * f, cy + 4 * f, cx + 18 * f, cy + 8 * f, cx + 14 * f, cy + 26 * f); cubicTo(cx + 10 * f, cy + 36 * f, cx - 10 * f, cy + 36 * f, cx - 14 * f, cy + 26 * f); cubicTo(cx - 18 * f, cy + 8 * f, cx - 6 * f, cy + 4 * f, cx, cy - 10 * f); close() }, vg(Color.White, Color(0xFFFFD36A), cy - 10 * f, cy + 36 * f)) }
        GI.LEAF -> { drawPath(Path().apply { moveTo(cx - 36 * f, cy + 36 * f); cubicTo(cx - 40 * f, cy - 20 * f, cx + 10 * f, cy - 50 * f, cx + 40 * f, cy - 40 * f); cubicTo(cx + 40 * f, cy + 10 * f, cx, cy + 44 * f, cx - 36 * f, cy + 36 * f); close() }, vg(Color(0xFFA8E66A), Color(0xFF3F8F2F), cy - 50 * f, cy + 40 * f)); drawPath(Path().apply { moveTo(cx - 30 * f, cy + 32 * f); cubicTo(cx - 10 * f, cy + 4 * f, cx + 10 * f, cy - 16 * f, cx + 34 * f, cy - 36 * f) }, Color(0xFF2F6F2F), style = Stroke(3 * f)) }
        GI.SNOW -> { for (i in 0 until 6) { val a = i * Math.PI / 3; val ex = cx + (40 * Math.cos(a)).toFloat() * f; val ey = cy + (40 * Math.sin(a)).toFloat() * f; line(Offset(cx, cy), Offset(ex, ey), Color(0xFFEAF4FF), 5 * f); line(Offset(ex, ey), Offset(ex + (10 * Math.cos(a + 2.2)).toFloat() * f, ey + (10 * Math.sin(a + 2.2)).toFloat() * f), Color(0xFFEAF4FF), 4 * f); line(Offset(ex, ey), Offset(ex + (10 * Math.cos(a - 2.2)).toFloat() * f, ey + (10 * Math.sin(a - 2.2)).toFloat() * f), Color(0xFFEAF4FF), 4 * f) } }
    }
}

@Composable
fun GameIcon(icon: GI, size: Dp, modifier: Modifier = Modifier, tint: Color? = null, alpha: Float = 1f) {
    Canvas(modifier.size(size).alpha(alpha)) {
        drawIcon(icon, this.size.width / 2f, this.size.height / 2f, this.size.width, tint)
    }
}
