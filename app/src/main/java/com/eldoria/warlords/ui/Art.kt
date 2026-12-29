package com.eldoria.warlords.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text as MText
import androidx.compose.material3.Text
import com.eldoria.warlords.core.CreatureDef
import com.eldoria.warlords.core.GameContent
import com.eldoria.warlords.core.Resource
import com.eldoria.warlords.core.HexMath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ============================================================
//  Fraktions-Paletten
// ============================================================

data class Palette(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val dark: Color,
    val glow: Color = Color(0xFFFFE9A0)
)

fun factionPalette(factionId: String?): Palette = when {
    factionId == null -> Palette(Color(0xFF7A7164), Color(0xFFB8A98A), Color(0xFF7A9AD9), Color(0xFF342F26), Color(0xFFD8CFB4))
    factionId.startsWith("sun") -> Palette(Color(0xFFEDE7D8), Color(0xFF3F7FCF), Color(0xFFF0C75A), Color(0xFF9A9280), Color(0xFFFFE9A0))
    factionId.startsWith("ash") -> Palette(Color(0xFF4A1E1A), Color(0xFFD9453A), Color(0xFFFF8A2A), Color(0xFF230B09), Color(0xFFFF6A30))
    factionId.startsWith("mist") -> Palette(Color(0xFF4B4670), Color(0xFF8F7AD9), Color(0xFF4ED2DC), Color(0xFF24203A), Color(0xFF6FE6F0))
    factionId.startsWith("thorn") -> Palette(Color(0xFF4F7A3A), Color(0xFF9BD65A), Color(0xFFD8B35A), Color(0xFF2C4A22), Color(0xFFC8F080))
    factionId.startsWith("tide") || factionId.contains("wellen") || factionId.contains("wave") || factionId.contains("sea") ->
        Palette(Color(0xFF2F8F95), Color(0xFF5FD9D0), Color(0xFFF2E6C0), Color(0xFF1A4F5C), Color(0xFF9FF5EC))
    factionId.contains("forge") || factionId.contains("rune") || factionId.contains("sky") || factionId.contains("himmel") ->
        Palette(Color(0xFF7A5230), Color(0xFFD9893A), Color(0xFF8AD9E8), Color(0xFF3F2A17), Color(0xFFFFB060))
    factionId.contains("drachen") || factionId.contains("cult") || factionId.contains("ember") || factionId.contains("vulcan") ->
        Palette(Color(0xFF52201C), Color(0xFFE04A2A), Color(0xFFFFB03A), Color(0xFF2A0F0F), Color(0xFFFF7A30))
    factionId.contains("pilz") || factionId.contains("spore") || factionId.contains("myco") || factionId.contains("mushroom") ->
        Palette(Color(0xFF5E3A6E), Color(0xFFC07AE0), Color(0xFF9BE05A), Color(0xFF332040), Color(0xFFE0A0FF))
    factionId.contains("schatten") || factionId.contains("dungeon") || factionId.contains("nacht") ->
        Palette(Color(0xFF4A2A5E), Color(0xFFC47AE8), Color(0xFF9BE05A), Color(0xFF2A1638), Color(0xFFE0A0FF))
    factionId.contains("grau") || factionId.contains("furten") || factionId.contains("stronghold") || factionId.contains("orc") ->
        Palette(Color(0xFF6B4A2E), Color(0xFFD9893A), Color(0xFFE04A2A), Color(0xFF3A2A17), Color(0xFFFFB060))
    factionId.contains("arkan") || factionId.contains("turm") || factionId.contains("tower") ->
        Palette(Color(0xFF2A5A8E), Color(0xFF7AD9F4), Color(0xFFF4E8A0), Color(0xFF16324A), Color(0xFFA8E8FF))
    else -> Palette(Color(0xFF7A7164), Color(0xFFB8A98A), Color(0xFF7A9AD9), Color(0xFF342F26), Color(0xFFD8CFB4))
}

// ============================================================
//  3D-Projektion (Kachel-Prismen mit Gelände-Elevation)
// ============================================================

/** Kippung der Abenteuerkarte. */
const val MAP_TILT = 0.62f
const val PERSP_K = 0.0035f   // Fluchtpunkt-Staerke (0 = flach)
/** Kippung des Schlachtfelds. */
const val BATTLE_TILT = 0.86f

/** Höhen-Faktor je Gelände (× HEX_SIZE × 0.14 = Pixel). */
fun elevationFactor(terrainId: String): Float = when (terrainId) {
    "mountain" -> 3.6f
    "hills" -> 2.2f
    "forest" -> 1.2f
    "snow" -> 1.0f
    "sand" -> 0.6f
    "swamp" -> 0.2f
    "water" -> -1.2f
    else -> 0f
}

fun hexPath(cx: Float, cy: Float, size: Float): Path {
    val p = Path()
    val h = size * 0.8660254f
    p.moveTo(cx + h, cy - size / 2)
    p.lineTo(cx + h, cy + size / 2)
    p.lineTo(cx, cy + size)
    p.lineTo(cx - h, cy + size / 2)
    p.lineTo(cx - h, cy - size / 2)
    p.lineTo(cx, cy - size)
    p.close()
    return p
}

/** Horizontale Kachelbreite. */
fun hexWidth(size: Float) = size * 2f * 0.8660254f

// ============================================================
//  Eckgenaue Perspektiv-Prismen (v2.0 – geteilte Ecken projectiert
//  sich identisch → nahtloses Tiling bei jedem Zoom/Pan)
// ============================================================

/** Polygon-Pfad aus bereits projizierten Punkten. */
fun polyPath(pts: Array<Offset>): Path {
    val p = Path()
    p.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) p.lineTo(pts[i].x, pts[i].y)
    p.close()
    return p
}

private fun DrawScope.sideQuad(a: Offset, b: Offset, aBase: Offset, bBase: Offset, c: Color) {
    drawPath(path(a, b, bBase, aBase), vg(c, dk(c, 0.4f), a.y, bBase.y))
    drawLine(Color(0x40000000), aBase, bBase, strokeWidth = 1f)
}

/**
 * Hex-Prisma aus projizierten Ober-/Unterecken (Eckenreihenfolge pointy-top:
 * 0=oben, 1=OR, 2=UR, 3=unten, 4=UL, 5=OL). Vorderflächen: 4→3→2.
 */
fun DrawScope.hexPrismProj(topPts: Array<Offset>, basePts: Array<Offset>, top: Color, side: Color, edges: Boolean = true) {
    sideQuad(topPts[4], topPts[3], basePts[4], basePts[3], lt(side, 0.06f))
    sideQuad(topPts[3], topPts[2], basePts[3], basePts[2], dk(side, 0.32f))
    var minY = Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    var mx = 0f
    var my = 0f
    topPts.forEach { o ->
        if (o.y < minY) minY = o.y
        if (o.y > maxY) maxY = o.y
        mx += o.x; my += o.y
    }
    mx /= topPts.size
    my /= topPts.size
    val t = polyPath(topPts)
    drawPath(t, vg(lt(top, 0.16f), top, dk(top, 0.12f), minY, maxY))
    if (edges) {
        // Ambient Occlusion am Innenrand + Sonnen-Kante links oben (moderner Kachel-Look)
        val inset = Array(6) { i ->
            Offset(mx + (topPts[i].x - mx) * 0.92f, my + (topPts[i].y - my) * 0.92f)
        }
        drawPath(polyPath(inset), Color(0x28000000), style = Stroke(2.4f))
        ln(inset[5].x, inset[5].y, inset[0].x, inset[0].y, Color(0x3CFFF6D8), 1.7f)
        ln(inset[0].x, inset[0].y, inset[1].x, inset[1].y, Color(0x2EFFF6D8), 1.4f)
    }
    drawPath(t, Color(0x12000000), style = Stroke(1f))
}

/** Dunkles Prisma für unerforschtes Gebiet (blaugrauer Wolkennebel). */
fun DrawScope.fogPrismProj(topPts: Array<Offset>, basePts: Array<Offset>) {
    hexPrismProj(topPts, basePts, Color(0xFF1C232C), Color(0xFF0F1318), edges = false)
}

// ============================================================
//  Gelände-Farben – leuchtend wie das HoMM-6-Aventure-Gelände
// ============================================================

object TerrainColors {
    // Moderne Palette: saettigt, aber harmonisch, cineastischer Kontrast
    fun top(id: String): Color = when (id) {
        "sand" -> Color(0xFFDFC284); "forest" -> Color(0xFF2E6423); "hills" -> Color(0xFF8C9650)
        "mountain" -> Color(0xFF939AA3); "water" -> Color(0xFF1D6DA6); "swamp" -> Color(0xFF57693D)
        "snow" -> Color(0xFFEAF0F6); else -> Color(0xFF5A9A3E)
    }
    fun bottom(id: String): Color = when (id) {
        "sand" -> Color(0xFFCBAD6C); "forest" -> Color(0xFF1F4A17); "hills" -> Color(0xFF6E7840)
        "mountain" -> Color(0xFF707680); "water" -> Color(0xFF12558A); "swamp" -> Color(0xFF3E4C2C)
        "snow" -> Color(0xFFD0DCE7); else -> Color(0xFF478030)
    }
    fun side(id: String): Color = when (id) {
        "sand" -> Color(0xFFB39355); "forest" -> Color(0xFF173D12); "hills" -> Color(0xFF5A6432)
        "mountain" -> Color(0xFF5C626B); "water" -> Color(0xFF0E4A7A); "swamp" -> Color(0xFF333F24)
        "snow" -> Color(0xFFBAC9D7); else -> Color(0xFF3B6E27)
    }

    /** Per-Tile-Variation: subtiler Helligkeits-Jitter pro Seed (organisches Kartenbild). */
    fun topVariant(id: String, seed: Int): Color {
        val rnd = java.util.Random((seed * 7919L) + 13L)
        val f = (rnd.nextFloat() - 0.5f) * 0.09f
        val base = top(id)
        return if (f >= 0f) lerp(base, Color.White, f) else lerp(base, Color.Black, -f)
    }
}

private val OUTLINE = Color(0x55000000)
private fun dk(c: Color, f: Float) = darken(c, f)
private fun lt(c: Color, f: Float) = lighten(c, f)

// ============================================================
//  Grund-Zeichenwerkzeuge
// ============================================================

// ============================================================
//  3D-Projektion (Kachel-Prismen mit Gelände-Elevation)
// ============================================================

private fun path(a: Offset, b: Offset): Path { val p = Path(); p.moveTo(a.x, a.y); p.lineTo(b.x, b.y); p.close(); return p }
private fun path(a: Offset, b: Offset, c: Offset): Path { val p = Path(); p.moveTo(a.x, a.y); p.lineTo(b.x, b.y); p.lineTo(c.x, c.y); p.close(); return p }
private fun path(a: Offset, b: Offset, c: Offset, d: Offset): Path { val p = Path(); p.moveTo(a.x, a.y); p.lineTo(b.x, b.y); p.lineTo(c.x, c.y); p.lineTo(d.x, d.y); p.close(); return p }
private fun path(a: Offset, b: Offset, c: Offset, d: Offset, e: Offset): Path { val p = Path(); p.moveTo(a.x, a.y); p.lineTo(b.x, b.y); p.lineTo(c.x, c.y); p.lineTo(d.x, d.y); p.lineTo(e.x, e.y); p.close(); return p }
private fun path(a: Offset, b: Offset, c: Offset, d: Offset, e: Offset, f: Offset): Path { val p = Path(); p.moveTo(a.x, a.y); p.lineTo(b.x, b.y); p.lineTo(c.x, c.y); p.lineTo(d.x, d.y); p.lineTo(e.x, e.y); p.lineTo(f.x, f.y); p.close(); return p }
private fun path(a: Offset, b: Offset, c: Offset, d: Offset, e: Offset, f: Offset, g: Offset): Path { val p = Path(); p.moveTo(a.x, a.y); p.lineTo(b.x, b.y); p.lineTo(c.x, c.y); p.lineTo(d.x, d.y); p.lineTo(e.x, e.y); p.lineTo(f.x, f.y); p.lineTo(g.x, g.y); p.close(); return p }
private fun path(a: Offset, b: Offset, c: Offset, d: Offset, e: Offset, f: Offset, g: Offset, h: Offset): Path { val p = Path(); p.moveTo(a.x, a.y); p.lineTo(b.x, b.y); p.lineTo(c.x, c.y); p.lineTo(d.x, d.y); p.lineTo(e.x, e.y); p.lineTo(f.x, f.y); p.lineTo(g.x, g.y); p.lineTo(h.x, h.y); p.close(); return p }
internal fun DrawScope.fp(p: Path, b: Brush, outline: Boolean = false, ow: Float = 1f) { drawPath(p, b); if (outline) drawPath(p, OUTLINE, style = Stroke(ow)) }
internal fun DrawScope.fp(p: Path, c: Color, outline: Boolean = false, ow: Float = 1f) { drawPath(p, c); if (outline) drawPath(p, OUTLINE, style = Stroke(ow)) }
internal fun DrawScope.circ(cx: Float, cy: Float, r: Float, b: Brush) = drawCircle(b, r, Offset(cx, cy))
internal fun DrawScope.circ(cx: Float, cy: Float, r: Float, c: Color) = drawCircle(c, r, Offset(cx, cy))
internal fun DrawScope.oval(cx: Float, cy: Float, rx: Float, ry: Float, c: Color) = drawOval(c, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))
internal fun DrawScope.rrect(x: Float, y: Float, w: Float, h: Float, r: Float, b: Brush) = drawRoundRect(b, Offset(x, y), Size(w, h), androidx.compose.ui.geometry.CornerRadius(r))
internal fun DrawScope.ln(x1: Float, y1: Float, x2: Float, y2: Float, c: Color, w: Float) = drawLine(c, Offset(x1, y1), Offset(x2, y2), strokeWidth = w, cap = StrokeCap.Round)
internal fun DrawScope.vg(top: Color, bot: Color, y0: Float, y1: Float) = Brush.verticalGradient(listOf(top, bot), startY = y0, endY = y1)
private fun DrawScope.vg(a: Color, b: Color, c: Color, y0: Float, y1: Float) = Brush.verticalGradient(listOf(a, b, c), startY = y0, endY = y1)
internal fun DrawScope.rg(c: Color, cx: Float, cy: Float, r: Float) = Brush.radialGradient(listOf(c, Color.Transparent), center = Offset(cx, cy), radius = r)
internal fun DrawScope.lg(a: Color, b: Color, x0: Float, y0: Float, x1: Float, y1: Float) = Brush.linearGradient(listOf(a, b), start = Offset(x0, y0), end = Offset(x1, y1))
internal fun DrawScope.lg(a: Color, b: Color, c3: Color, x0: Float, y0: Float, x1: Float, y1: Float) = Brush.linearGradient(listOf(a, b, c3), start = Offset(x0, y0), end = Offset(x1, y1))

/** Weicher Lichtschein. */
fun DrawScope.glow(cx: Float, cy: Float, r: Float, c: Color, a: Float = 0.6f) { drawCircle(rg(c.copy(alpha = a), cx, cy, r), r, Offset(cx, cy)) }
/** Weicher elliptischer Bodenschatten. */
fun DrawScope.shadow(cx: Float, cy: Float, rx: Float, ry: Float = rx * 0.38f, a: Float = 0.35f) {
    scale(1f, ry / rx, Offset(cx, cy)) { drawCircle(rg(Color.Black.copy(alpha = a), cx, cy, rx), rx, Offset(cx, cy)) }
}

// ============================================================
//  Kachel-Prismen
// ============================================================

private fun DrawScope.sideFace(a: Offset, b: Offset, c: Color, t: Float) {
    val p = path(a, b, Offset(b.x, b.y + t), Offset(a.x, a.y + t))
    drawPath(p, vg(c, dk(c, 0.4f), a.y, a.y + t))
    drawLine(Color(0x40000000), Offset(a.x, a.y + t), Offset(b.x, b.y + t), strokeWidth = 1f)
}

fun DrawScope.hexPrism(cx: Float, cyTop: Float, size: Float, elev: Float, top: Color, side: Color) {
    val h = size * 0.8660254f
    val thickness = elev + size * 0.6f
    if (thickness > 1f) {
        val SE = Offset(cx + h, cyTop + size / 2)
        val S = Offset(cx, cyTop + size)
        val SW = Offset(cx - h, cyTop + size / 2)
        sideFace(SW, S, lt(side, 0.06f), thickness)
        sideFace(S, SE, dk(side, 0.32f), thickness)
    }
    drawPath(hexPath(cx, cyTop, size), vg(lt(top, 0.14f), top, dk(top, 0.12f), cyTop - size, cyTop + size))
    drawPath(hexPath(cx, cyTop + 0.7f, size), Color(0x12000000), style = Stroke(1f))
    drawPath(hexPath(cx, cyTop - 0.7f, size), Color(0x1FFFFFFF), style = Stroke(1f))
}

/** Dunkles Prisma für unerforschtes Gebiet (blaugrauer Wolkennebel). */
fun DrawScope.fogPrism(cx: Float, cyTop: Float, size: Float, elev: Float) {
    hexPrism(cx, cyTop, size, elev, Color(0xFF1C232C), Color(0xFF0F1318))
    glow(cx, cyTop - size * 0.2f, size * 0.9f, Color(0xFF3A4654), 0.18f)
}

/** Weicher Wolkenrand am Nebel-Ufer (auf bereits erkundeten Nachbarn sichtbar). */
fun DrawScope.fogEdge(cx: Float, cy: Float, size: Float, seed: Int) {
    val rnd = java.util.Random(seed.toLong() * 31L + 7L)
    repeat(4) {
        val dx = (rnd.nextFloat() - 0.5f) * size * 1.4f
        val dy = (rnd.nextFloat() - 0.5f) * size * 0.9f
        val r = size * (0.55f + rnd.nextFloat() * 0.35f)
        glow(cx + dx, cy + dy, r, Color(0xFF121820), 0.55f)
    }
}

/** Hangschatten unter erhöhten Kacheln (Ambient Occlusion). */
fun DrawScope.slopeShadow(cx: Float, cyTop: Float, size: Float, elev: Float) {
    if (elev <= 0.5f) return
    val a = (elev / (size * 0.5f)).coerceIn(0f, 1f) * 0.32f
    shadow(cx, cyTop + size * 0.95f, size * 0.95f, size * 0.3f, a)
}

/** Glitzernde Wasserlichter (animiert). */
fun DrawScope.waterShimmer(cx: Float, cy: Float, size: Float, phase: Float, seed: Int) {
    val rnd = java.util.Random(seed.toLong() * 13L + 3L)
    val t = (sin(phase * 2f * PI.toFloat() + seed * 1.7f) * 0.5f + 0.5f)
    repeat(2) { i ->
        val dx = (rnd.nextFloat() - 0.5f) * size * 1.1f
        val dy = (rnd.nextFloat() - 0.5f) * size * 0.5f
        val w = size * (0.25f + rnd.nextFloat() * 0.2f)
        val a = if (i == 0) t else 1f - t
        ln(cx + dx - w, cy + dy, cx + dx + w, cy + dy, Color(0xFFE8F8FF).copy(alpha = (0.45f * a).coerceIn(0f, 1f)), 1.6f)
        ln(cx + dx - w * 0.5f, cy + dy + 3f, cx + dx + w * 0.6f, cy + dy + 3f, Color(0xFFDCF8FF).copy(alpha = (0.3f * a).coerceIn(0f, 1f)), 1.2f)
    }
}

// ============================================================
//  Gelände-Details
// ============================================================

private fun DrawScope.conifer(cx: Float, baseY: Float, h: Float) {
    // Kontakt-Schatten + Stamm mit Wurzelansatz
    shadow(cx, baseY, h * 0.46f, h * 0.15f, 0.32f)
    ln(cx, baseY, cx, baseY - h * 0.32f, Color(0xFF54371E), h * 0.11f)
    fp(path(Offset(cx - h * 0.16f, baseY), Offset(cx + h * 0.16f, baseY), Offset(cx + h * 0.07f, baseY - h * 0.1f), Offset(cx - h * 0.07f, baseY - h * 0.1f)), Color(0xFF6A4A28))
    // vier Kronen-Ebenen, hinten dunkler, vorne belichtet
    for (i in 0 until 4) {
        val t = i / 3f
        val y0 = baseY - h * 0.08f - t * h * 0.55f
        val w = h * (0.56f - t * 0.26f)
        val top = y0 - h * 0.3f
        val lit = if (i >= 2) Color(0xFF7CC24E) else Color(0xFF5EA236)
        val mid = Color(0xFF3F8A2C)
        val dark = Color(0xFF1B4015)
        fp(path(Offset(cx - w, y0), Offset(cx, top), Offset(cx, y0)), vg(lit, mid, top, y0))
        fp(path(Offset(cx, top), Offset(cx + w, y0), Offset(cx, y0)), vg(mid, dark, top, y0))
    }
    // Lichtkante links oben
    ln(cx - h * 0.13f, baseY - h * 0.42f, cx - h * 0.03f, baseY - h * 0.86f, Color(0x55B6E88A), 1.5f)
    ln(cx + h * 0.03f, baseY - h * 0.55f, cx + h * 0.10f, baseY - h * 0.3f, Color(0x331B4015), 1.2f)
}

private fun DrawScope.broadleaf(cx: Float, baseY: Float, h: Float, rnd: java.util.Random) {
    shadow(cx, baseY, h * 0.5f, h * 0.16f, 0.32f)
    // Stamm + zwei Aeste
    ln(cx, baseY, cx + h * 0.04f, baseY - h * 0.48f, Color(0xFF6A4A2A), h * 0.12f)
    ln(cx + h * 0.02f, baseY - h * 0.3f, cx - h * 0.18f, baseY - h * 0.45f, Color(0xFF5A3E22), h * 0.06f)
    ln(cx + h * 0.02f, baseY - h * 0.34f, cx + h * 0.2f, baseY - h * 0.52f, Color(0xFF5A3E22), h * 0.06f)
    // Krone: 5 Bloecke in drei Tiefenebenen
    val cy = baseY - h * 0.68f
    val blobs = listOf(
        Triple(-h * 0.26f, -h * 0.02f, h * 0.3f), Triple(h * 0.24f, -h * 0.04f, h * 0.28f),
        Triple(0f, -h * 0.28f, h * 0.3f), Triple(-h * 0.1f, -h * 0.12f, h * 0.34f), Triple(h * 0.1f, -h * 0.1f, h * 0.3f)
    )
    blobs.forEachIndexed { i, (dx, dy, r) ->
        val dark = if (i % 2 == 0) Color(0xFF2F6F24) else Color(0xFF38802A)
        circ(cx + dx, cy + dy + r * 0.25f, r, dark)
    }
    blobs.forEachIndexed { i, (dx, dy, r) ->
        val lit = lt(Color(0xFF7CC24E), 0.15f + rnd.nextFloat() * 0.2f)
        circ(cx + dx - r * 0.12f, cy + dy - r * 0.14f, r * 0.85f, lit)
    }
    // Glanzpunkte
    circ(cx - h * 0.12f, cy - h * 0.24f, h * 0.06f, Color(0x66D8F0A0))
    circ(cx + h * 0.2f, cy - h * 0.1f, h * 0.045f, Color(0x55D8F0A0))
}

private fun DrawScope.hill(cx: Float, baseY: Float, s: Float) {
    val p = Path().apply {
        moveTo(cx - s * 0.62f, baseY)
        cubicTo(cx - s * 0.52f, baseY - s * 0.72f, cx - s * 0.05f, baseY - s * 0.78f, cx + s * 0.1f, baseY - s * 0.38f)
        cubicTo(cx + s * 0.3f, baseY - s * 0.58f, cx + s * 0.55f, baseY - s * 0.32f, cx + s * 0.62f, baseY)
        close()
    }
    drawPath(p, lg(Color(0xFFCDD68E), Color(0xFF66723C), cx - s * 0.5f, baseY - s * 0.65f, cx + s * 0.6f, baseY))
    drawPath(p, Color(0x24000000), style = Stroke(1f))
    // Schattenseite rechts + Konturlinien
    drawPath(Path().apply {
        moveTo(cx + s * 0.1f, baseY - s * 0.38f)
        cubicTo(cx + s * 0.3f, baseY - s * 0.58f, cx + s * 0.55f, baseY - s * 0.32f, cx + s * 0.62f, baseY)
        lineTo(cx + s * 0.1f, baseY)
        close()
    }, Color(0x2A000000))
    ln(cx - s * 0.12f, baseY - s * 0.36f, cx + s * 0.1f, baseY - s * 0.3f, Color(0x402A3A1A), 1.6f)
    ln(cx - s * 0.3f, baseY - s * 0.22f, cx - s * 0.05f, baseY - s * 0.18f, Color(0x2E2A3A1A), 1.3f)
    // Lichtkante oben
    ln(cx - s * 0.42f, baseY - s * 0.42f, cx - s * 0.1f, baseY - s * 0.72f, Color(0x50E8F0B0), 1.4f)
    // Steinchen
    circ(cx + s * 0.32f, baseY - s * 0.12f, s * 0.055f, Color(0xFF8E8A78))
    circ(cx + s * 0.3f, baseY - s * 0.14f, s * 0.03f, Color(0xFFAAA898))
}

private fun DrawScope.mountain(cx: Float, baseY: Float, s: Float) {
    // Basis-Schuttkegel
    fp(path(Offset(cx - s * 1.05f, baseY), Offset(cx + s * 1.05f, baseY), Offset(cx, baseY - s * 0.4f)), vg(Color(0xFF6E747E), Color(0xFF454B54), baseY - s * 0.4f, baseY))
    // Nebengipfel links (atmosphaerisch)
    fp(path(Offset(cx - s * 0.95f, baseY), Offset(cx - s * 0.45f, baseY - s * 0.82f), Offset(cx + s * 0.05f, baseY)), vg(Color(0xFFC6CCD4), Color(0xFF8C939B), baseY - s * 0.82f, baseY))
    val P = Offset(cx + s * 0.08f, baseY - s * 1.3f)
    val L = Offset(cx - s * 0.72f, baseY)
    val R = Offset(cx + s * 0.92f, baseY)
    val F = Offset(cx + s * 0.22f, baseY)
    // Hauptgipfel: Lichtseite / Schattenseite mit Felsschlieren
    fp(path(L, P, F), lg(Color(0xFFDDE1E5), Color(0xFF9A9FA6), L.x, P.y, F.x, baseY))
    fp(path(P, R, F), lg(Color(0xFF7E848B), Color(0xFF4E5258), P.x, P.y, R.x, baseY))
    ln(P.x + s * 0.05f, P.y + s * 0.5f, F.x + s * 0.02f, baseY - s * 0.1f, Color(0x4A54585E), 1.6f)
    ln(P.x - s * 0.16f, P.y + s * 0.42f, L.x + s * 0.3f, baseY - s * 0.15f, Color(0x3AFFFFFF), 1.3f)
    // Schneekappe mit Zackenrand + Saumlicht
    val cap = path(Offset(P.x - s * 0.2f, P.y + s * 0.42f), Offset(P.x - s * 0.1f, P.y + s * 0.3f), Offset(P.x - s * 0.02f, P.y + s * 0.4f), Offset(P.x + s * 0.08f, P.y + s * 0.26f), Offset(P.x + s * 0.16f, P.y + s * 0.38f), Offset(P.x + s * 0.27f, P.y + s * 0.5f), P)
    drawPath(cap, vg(Color.White, Color(0xFFD5E0EA), P.y, P.y + s * 0.5f))
    ln(P.x - s * 0.18f, P.y + s * 0.38f, P.x + s * 0.24f, P.y + s * 0.46f, Color(0x55B8D8F0), 1.2f)
    // Gipfellicht
    ln(P.x - s * 0.06f, P.y + s * 0.05f, P.x + s * 0.06f, P.y + s * 0.02f, Color(0x66FFFFFF), 1.4f)
}

internal fun DrawScope.tuft(cx: Float, cy: Float, s: Float, c: Color, light: Color) {
    ln(cx - s * 0.1f, cy, cx - s * 0.24f, cy - s * 0.3f, c, 1.7f)
    ln(cx, cy, cx - s * 0.01f, cy - s * 0.38f, c, 1.7f)
    ln(cx + s * 0.1f, cy, cx + s * 0.24f, cy - s * 0.28f, c, 1.7f)
    ln(cx + s * 0.03f, cy, cx + s * 0.07f, cy - s * 0.32f, light, 1.2f)
    ln(cx - s * 0.04f, cy, cx - s * 0.08f, cy - s * 0.22f, light, 1f)
}

private fun DrawScope.flower(cx: Float, cy: Float, s: Float, c: Color) {
    for (i in 0 until 5) {
        val a = i * PI.toFloat() * 2f / 5f
        circ(cx + cos(a) * s * 0.075f, cy + sin(a) * s * 0.075f, s * 0.062f, c)
    }
    circ(cx, cy, s * 0.05f, Color(0xFFFFE066))
    circ(cx, cy, s * 0.025f, Color(0xFFFFC848))
}

private fun DrawScope.rockDot(cx: Float, cy: Float, r: Float) {
    circ(cx, cy, r, Color(0xFF8E8A80))
    circ(cx - r * 0.25f, cy - r * 0.3f, r * 0.55f, Color(0xFFB4B2A8))
}

/** Terrain-Details ohne Hintergrund (fuer 3D-Deckflaechen) – v2 modern. */
fun DrawScope.terrainDetails(cx: Float, cy: Float, size: Float, terrainId: String, seed: Int) {
    val rnd = java.util.Random(seed.toLong() * 7919L)
    val s = size
    when (terrainId) {
        "grass" -> {
            // weiche Licht-Flecken
            oval(cx - s * 0.15f, cy - s * 0.05f, s * 0.5f, s * 0.22f, Color(0x147CC24E))
            tuft(cx - s * 0.3f + rnd.nextFloat() * 5f, cy + s * 0.25f, s, Color(0xFF3F8A2C), Color(0xFFB6E88A))
            tuft(cx + s * 0.26f, cy + s * 0.08f, s * 0.85f, Color(0xFF3F8A2C), Color(0xFFB6E88A))
            tuft(cx + s * 0.02f, cy - s * 0.18f, s * 0.6f, Color(0xFF4A9434), Color(0xFFA8E478))
            if (rnd.nextFloat() < 0.5f) flower(cx - s * 0.12f + rnd.nextFloat() * s * 0.3f, cy - s * 0.05f, s, if (rnd.nextBoolean()) Color.White else Color(0xFFFFC8DE))
            if (rnd.nextFloat() < 0.35f) flower(cx + s * 0.33f, cy + s * 0.02f, s * 0.8f, Color(0xFFFFE066))
            if (rnd.nextFloat() < 0.22f) rockDot(cx - s * 0.38f, cy + s * 0.1f, s * 0.05f)
        }
        "forest" -> {
            if (rnd.nextBoolean()) {
                conifer(cx - s * 0.3f, cy + s * 0.32f, s * 0.98f)
                if (rnd.nextBoolean()) broadleaf(cx + s * 0.26f, cy + s * 0.12f, s * 0.82f, rnd) else conifer(cx + s * 0.3f, cy + s * 0.08f, s * 0.72f)
            } else {
                broadleaf(cx - s * 0.3f, cy + s * 0.32f, s * 0.95f, rnd)
                conifer(cx + s * 0.28f, cy + s * 0.08f, s * 0.85f)
            }
            // Unterwuchs
            tuft(cx - s * 0.02f, cy + s * 0.36f, s * 0.7f, Color(0xFF2F6F24), Color(0xFF9ED67A))
            tuft(cx + s * 0.4f, cy + s * 0.3f, s * 0.55f, Color(0xFF2F6F24), Color(0xFF9ED67A))
        }
        "hills" -> {
            hill(cx - s * 0.15f, cy + s * 0.3f, s * 0.95f)
            hill(cx + s * 0.36f, cy + s * 0.38f, s * 0.62f)
            tuft(cx - s * 0.35f, cy + s * 0.42f, s * 0.5f, Color(0xFF4A6A28), Color(0xFF9ED67A))
        }
        "mountain" -> {
            mountain(cx, cy + s * 0.42f, s)
            rockDot(cx - s * 0.55f, cy + s * 0.35f, s * 0.06f)
            rockDot(cx + s * 0.6f, cy + s * 0.38f, s * 0.045f)
        }
        "water" -> {
            // drei Wellenaerke + Tiefenfleck
            for (i in 0 until 3) {
                val wy = cy - s * 0.18f + i * s * 0.2f
                val wx = cx - s * 0.32f + (i % 2) * s * 0.14f
                drawPath(Path().apply {
                    moveTo(wx, wy)
                    quadraticBezierTo(wx + s * 0.14f, wy - s * 0.07f, wx + s * 0.28f, wy)
                }, Color(0xB8DDF2FF), style = Stroke(1.8f, cap = StrokeCap.Round))
            }
            oval(cx + s * 0.1f, cy + s * 0.05f, s * 0.3f, s * 0.12f, Color(0x2812536A))
        }
        "swamp" -> {
            // Pfuetze mit Reflexion
            oval(cx - s * 0.15f, cy + s * 0.22f, s * 0.34f, s * 0.15f, Color(0xFF37424A))
            oval(cx - s * 0.15f, cy + s * 0.19f, s * 0.26f, s * 0.09f, Color(0xFF6A8A86))
            ln(cx - s * 0.26f, cy + s * 0.19f, cx - s * 0.05f, cy + s * 0.19f, Color(0x88D8E8E4), 1.1f)
            // Schilf mit Kolben
            for (dx in listOf(-0.42f, -0.32f, 0.32f, 0.44f)) {
                ln(cx + dx * s, cy + s * 0.38f, cx + dx * s + s * 0.03f, cy - s * 0.08f, Color(0xFF3A4A2A), 1.9f)
                circ(cx + dx * s + s * 0.03f, cy - s * 0.08f, s * 0.045f, Color(0xFF7A5A2A))
            }
            oval(cx + s * 0.18f, cy + s * 0.32f, s * 0.18f, s * 0.07f, Color(0xFF4A4A2E))
        }
        "sand" -> {
            // Duehnen-Rippen + Kiesel + trockener Grashalm
            for (i in 0 until 3) {
                val wy = cy - s * 0.1f + i * s * 0.18f
                drawPath(Path().apply {
                    moveTo(cx - s * 0.42f, wy)
                    quadraticBezierTo(cx, wy + s * 0.07f, cx + s * 0.4f, wy)
                }, Color(0x55C9A86E), style = Stroke(1.4f, cap = StrokeCap.Round))
            }
            rockDot(cx - s * 0.25f, cy + s * 0.2f, s * 0.045f)
            rockDot(cx + s * 0.3f, cy + s * 0.28f, s * 0.035f)
            ln(cx + s * 0.1f, cy + s * 0.34f, cx + s * 0.16f, cy + s * 0.16f, Color(0xFFB09858), 1.3f)
        }
        "snow" -> {
            // Schneewehe + funkeln
            oval(cx - s * 0.2f, cy + s * 0.26f, s * 0.36f, s * 0.13f, Color(0xFFCBD9E5))
            oval(cx - s * 0.2f, cy + s * 0.23f, s * 0.32f, s * 0.1f, Color.White)
            oval(cx + s * 0.3f, cy + s * 0.06f, s * 0.22f, s * 0.08f, Color(0xFFD3DDE7))
            oval(cx + s * 0.3f, cy + s * 0.03f, s * 0.18f, s * 0.06f, Color(0xFFF4F8FC))
            if (rnd.nextBoolean()) snowConifer(cx + s * 0.1f, cy + s * 0.32f, s * 0.8f)
            // Funkeln
            val sx = cx - s * 0.1f + rnd.nextFloat() * s * 0.5f
            ln(sx - s * 0.05f, cy - s * 0.15f, sx + s * 0.05f, cy - s * 0.15f, Color(0xAAFFFFFF), 1.1f)
            ln(sx, cy - s * 0.2f, sx, cy - s * 0.1f, Color(0xAAFFFFFF), 1.1f)
        }
    }
}

/** Schnee auf Nadelbaeumen. */
private fun DrawScope.snowConifer(cx: Float, baseY: Float, h: Float) {
    conifer(cx, baseY, h)
    for (i in 0 until 4) {
        val t = i / 3f
        val y0 = baseY - h * 0.12f - t * h * 0.55f - h * 0.28f
        fp(path(Offset(cx - h * 0.1f, y0 + h * 0.06f), Offset(cx + h * 0.1f, y0 + h * 0.06f), Offset(cx, y0)), Color(0xE6FFFFFF))
    }
}

// ============================================================
//  Straßen, Küsten
// ============================================================

/** Kopfsteinpflaster-Straße zwischen zwei Kachelzentren. */
fun DrawScope.road(x1: Float, y1: Float, x2: Float, y2: Float, w: Float) {
    ln(x1, y1 + 0.8f, x2, y2 + 0.8f, Color(0xFF7A5A32), w)
    ln(x1, y1, x2, y2, Color(0xFFC9A86E), w * 0.62f)
    ln(x1, y1 - w * 0.12f, x2, y2 - w * 0.12f, Color(0x66FFE9B8), w * 0.2f)
}

/** Schaumkante an einer Küste (Wasserseite). */
fun DrawScope.coastFoam(x1: Float, y1: Float, x2: Float, y2: Float, w: Float) {
    ln(x1, y1, x2, y2, Color(0xA8E6F7FF), w)
    ln(x1, y1, x2, y2, Color(0xCCFFFFFF), w * 0.45f)
}

/** Sand-Saum an einer Küste (Landseite). */
fun DrawScope.coastSand(x1: Float, y1: Float, x2: Float, y2: Float, w: Float) {
    ln(x1, y1, x2, y2, Color(0xFFE6D6A4), w)
}
enum class Body { HUMANOID, QUADRUPED, WISP, TREANT, DRAGON, GOLEM, CLOAKED }
enum class Head { NONE, HUMAN, SKULL, HELMET, HOOD, HORNS, HALO, ANTLERS }
enum class Weapon { NONE, SWORD, BOW, STAFF, CLUB, CLAWS, WHIP, SPEAR }

data class Figure(
    val head: Head = Head.HUMAN,
    val weapon: Weapon = Weapon.SWORD,
    val wings: Boolean = false,
    val shield: Boolean = false,
    val scale: Float = 1f,
    val body: Body = Body.HUMANOID
)

fun figureFor(creature: CreatureDef?): Figure {
    val id = creature?.id ?: ""
    val traits = creature?.traits ?: emptyList()
    val tier = creature?.tier ?: 1
    val big = if (tier >= 4) 1.18f else if (tier >= 3) 1.06f else 0.94f

    val explicit = mapOf(
        "sun_militia" to Figure(head = Head.HELMET, weapon = Weapon.SWORD, shield = true),
        "sun_archer" to Figure(head = Head.HOOD, weapon = Weapon.BOW),
        "sun_griffin_rider" to Figure(head = Head.HELMET, weapon = Weapon.SPEAR, wings = true),
        "sun_paladin" to Figure(head = Head.HALO, weapon = Weapon.SWORD, shield = true, scale = 1.12f),
        "sun_archangel" to Figure(head = Head.HALO, weapon = Weapon.SWORD, wings = true, scale = 1.2f),
        "ash_imp" to Figure(head = Head.HORNS, weapon = Weapon.CLAWS, scale = 0.82f),
        "ash_sulfurblade" to Figure(head = Head.HORNS, weapon = Weapon.SWORD),
        "ash_hound" to Figure(body = Body.QUADRUPED, head = Head.HORNS, weapon = Weapon.NONE),
        "ash_succubus" to Figure(head = Head.HORNS, weapon = Weapon.WHIP, wings = true),
        "ash_pitlord" to Figure(head = Head.HORNS, weapon = Weapon.CLUB, scale = 1.25f),
        "mistfall_wisp" to Figure(body = Body.WISP, head = Head.NONE, weapon = Weapon.NONE),
        "mistfall_bone_archer" to Figure(head = Head.SKULL, weapon = Weapon.BOW),
        "mistfall_gravewight" to Figure(head = Head.SKULL, weapon = Weapon.SWORD, shield = true),
        "mistfall_dread_knight" to Figure(head = Head.HELMET, weapon = Weapon.SWORD, shield = true, scale = 1.1f),
        "mistfall_mist_lord" to Figure(body = Body.CLOAKED, weapon = Weapon.STAFF),
        "thornwatch_scout" to Figure(head = Head.HOOD, weapon = Weapon.BOW),
        "thornwatch_thorn_archer" to Figure(head = Head.HOOD, weapon = Weapon.BOW, scale = 1.05f),
        "thornwatch_stag_rider" to Figure(head = Head.ANTLERS, weapon = Weapon.SPEAR),
        "thornwatch_forest_guardian" to Figure(body = Body.TREANT, weapon = Weapon.NONE),
        "thornwatch_wild_hunt_lord" to Figure(body = Body.CLOAKED, head = Head.ANTLERS, weapon = Weapon.STAFF, scale = 1.18f),
        "n_wolf" to Figure(body = Body.QUADRUPED, weapon = Weapon.NONE),
        "n_ogre" to Figure(weapon = Weapon.CLUB, scale = 1.3f),
        "n_stonegiant" to Figure(body = Body.GOLEM, weapon = Weapon.CLUB, scale = 1.35f),
        "n_bandit" to Figure(head = Head.HOOD, weapon = Weapon.SWORD),
        "n_harpy" to Figure(weapon = Weapon.CLAWS, wings = true),
        "n_gargoyle" to Figure(body = Body.GOLEM, head = Head.HORNS, weapon = Weapon.CLAWS, wings = true),
        "n_troll" to Figure(weapon = Weapon.CLUB, scale = 1.28f),
        "n_frost_wyrm" to Figure(body = Body.DRAGON, head = Head.HORNS, wings = true, scale = 1.3f),
        "n_elder_treant" to Figure(body = Body.TREANT, scale = 1.3f),
        "n_reef_crawler" to Figure(weapon = Weapon.CLAWS, scale = 1.05f),
        "n_storm_elemental" to Figure(body = Body.WISP, weapon = Weapon.NONE, scale = 1.3f),
        "n_rune_wraith" to Figure(body = Body.CLOAKED, weapon = Weapon.STAFF),
        "n_abyss_devourer" to Figure(body = Body.DRAGON, head = Head.HORNS, weapon = Weapon.NONE, scale = 1.25f),
        "n_rune_behemoth" to Figure(body = Body.GOLEM, weapon = Weapon.CLUB, scale = 1.3f),
        "n_maelstrom_titan" to Figure(body = Body.GOLEM, head = Head.HORNS, scale = 1.4f),
        "n_ignarok" to Figure(body = Body.DRAGON, head = Head.HORNS, wings = true, scale = 1.4f),
        "n_mycelia" to Figure(body = Body.TREANT, head = Head.NONE, weapon = Weapon.NONE, scale = 1.35f),
        "n_ancient_warden" to Figure(body = Body.GOLEM, head = Head.HALO, weapon = Weapon.SPEAR, scale = 1.4f),
        "schatten_knecht" to Figure(head = Head.HOOD, weapon = Weapon.CLAWS, scale = 0.95f),
        "schatten_spinnenbrut" to Figure(body = Body.QUADRUPED, head = Head.NONE, weapon = Weapon.CLAWS, scale = 1.0f),
        "schatten_nachtklinge" to Figure(head = Head.HOOD, weapon = Weapon.SWORD, scale = 1.08f),
        "schatten_minotaur" to Figure(body = Body.QUADRUPED, head = Head.HORNS, weapon = Weapon.CLUB, scale = 1.25f),
        "schatten_hydra" to Figure(body = Body.DRAGON, head = Head.HORNS, weapon = Weapon.NONE, scale = 1.35f),
        "grau_kobold" to Figure(head = Head.HORNS, weapon = Weapon.SPEAR, scale = 0.9f),
        "grau_orc" to Figure(head = Head.NONE, weapon = Weapon.SWORD, shield = true),
        "grau_warg" to Figure(body = Body.QUADRUPED, weapon = Weapon.NONE, scale = 1.15f),
        "grau_blutorke" to Figure(weapon = Weapon.CLUB, shield = true, scale = 1.22f),
        "grau_behemoth" to Figure(body = Body.GOLEM, weapon = Weapon.CLAWS, scale = 1.45f),
        "arkan_schueler" to Figure(head = Head.HOOD, weapon = Weapon.STAFF),
        "arkan_golem" to Figure(body = Body.GOLEM, weapon = Weapon.NONE, scale = 1.15f),
        "arkan_genie" to Figure(body = Body.WISP, head = Head.NONE, weapon = Weapon.NONE, wings = true, scale = 1.1f),
        "arkan_sturmelementar" to Figure(body = Body.WISP, weapon = Weapon.CLAWS, wings = true, scale = 1.25f),
        "arkan_titan" to Figure(body = Body.GOLEM, head = Head.HALO, weapon = Weapon.SWORD, scale = 1.4f)
    )[id]

    if (explicit != null) return explicit.copy(scale = explicit.scale * big)

    // Fallback: aus Merkmalen ableiten (auch für zukünftige Fraktionen)
    val body = when {
        id.contains("wyrm") || id.contains("dragon") -> Body.DRAGON
        id.contains("treant") || id.contains("tree") -> Body.TREANT
        id.contains("golem") || id.contains("giant") || id.contains("titan") -> Body.GOLEM
        id.contains("wolf") || id.contains("hound") || id.contains("beast") -> Body.QUADRUPED
        id.contains("wisp") || id.contains("ghost") || id.contains("spirit") -> Body.WISP
        id.contains("lord") && id.contains("mist") -> Body.CLOAKED
        else -> Body.HUMANOID
    }
    val weapon = when {
        traits.contains("shooter") || (creature?.shots ?: 0) > 0 -> Weapon.BOW
        id.contains("mage") || id.contains("weaver") -> Weapon.STAFF
        else -> Weapon.SWORD
    }
    val head = when {
        id.contains("skull") || id.contains("bone") || id.contains("skeleton") -> Head.SKULL
        traits.contains("undead") -> Head.SKULL
        id.contains("angel") -> Head.HALO
        id.contains("demon") || id.contains("imp") || id.contains("devil") -> Head.HORNS
        id.contains("scout") || id.contains("archer") || id.contains("ranger") -> Head.HOOD
        else -> Head.HELMET
    }
    return Figure(head = head, weapon = weapon, wings = traits.contains("flying"), scale = big, body = body)
}


// ============================================================
//  Kreaturen-Figuren – illustriert, mit Licht von links oben
// ============================================================

fun DrawScope.creatureFigure(cx: Float, cy: Float, size: Float, creatureId: String?, content: GameContent?, facing: Float = 1f) {
    val def = content?.creatures?.get(creatureId)
    val fig = figureFor(def)
    val pal = factionPalette(def?.factionId)
    val s = size * 0.5f * fig.scale
    val groundY = cy + size * 0.42f
    when (fig.body) {
        Body.WISP -> wisp(cx, cy - s * 0.1f, s * 1.1f, pal, fig)
        Body.QUADRUPED -> quadruped(cx, groundY, s, facing, fig, pal)
        Body.TREANT -> treant(cx, groundY, s, pal, fig)
        Body.DRAGON -> dragon(cx, groundY, s, facing, fig, pal)
        Body.GOLEM -> golem(cx, groundY, s, pal, fig)
        Body.CLOAKED -> cloaked(cx, groundY, s, facing, fig, pal)
        else -> humanoid(cx, groundY, s, facing, fig, pal)
    }
}

private fun DrawScope.limb(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, c: Color) = ln(x1, y1, x2, y2, c, w)

private fun DrawScope.cape(cx: Float, yTop: Float, yBot: Float, w: Float, f: Float, c: Color) {
    val p = Path().apply {
        moveTo(cx - w, yTop); lineTo(cx + w, yTop)
        quadraticBezierTo(cx + w * 1.1f - f * w * 0.4f, (yTop + yBot) / 2f, cx + w * 0.7f - f * w * 0.8f, yBot)
        lineTo(cx - w * 0.6f - f * w * 0.6f, yBot + w * 0.1f)
        quadraticBezierTo(cx - w * 1.1f - f * w * 0.3f, (yTop + yBot) / 2f, cx - w, yTop); close()
    }
    drawPath(p, lg(lt(c, 0.15f), dk(c, 0.45f), cx - w, yTop, cx + w, yBot))
}

private fun DrawScope.humanoid(cx: Float, groundY: Float, s: Float, f: Float, fig: Figure, pal: Palette) {
    shadow(cx, groundY, s * 0.5f, s * 0.16f, 0.35f)
    val hipY = groundY - s * 0.48f
    val shY = groundY - s * 1.02f
    val headY = shY - s * 0.2f
    if (fig.head != Head.SKULL) cape(cx, shY + s * 0.02f, hipY + s * 0.35f, s * 0.3f, f, pal.dark)
    if (fig.wings) wings(cx, shY + s * 0.1f, s, if (fig.head == Head.HALO) Color(0xFFF4F0E4) else if (fig.head == Head.HORNS) Color(0xFF5A2A24) else pal.secondary)
    // Beine
    limb(cx - s * 0.15f, hipY, cx - s * 0.2f - f * s * 0.05f, groundY, s * 0.2f, dk(pal.dark, 0.1f))
    limb(cx + s * 0.15f, hipY, cx + s * 0.2f + f * s * 0.08f, groundY, s * 0.2f, dk(pal.dark, 0.25f))
    circ(cx - s * 0.2f - f * s * 0.05f, groundY - s * 0.03f, s * 0.1f, dk(pal.dark, 0.35f))
    circ(cx + s * 0.2f + f * s * 0.08f, groundY - s * 0.03f, s * 0.1f, dk(pal.dark, 0.45f))
    // Torso (Rüstung)
    val torso = path(Offset(cx - s * 0.32f, shY), Offset(cx + s * 0.32f, shY), Offset(cx + s * 0.24f, hipY + s * 0.05f), Offset(cx - s * 0.24f, hipY + s * 0.05f))
    drawPath(torso, lg(lt(pal.primary, 0.25f), pal.primary, dk(pal.primary, 0.35f), cx - s * 0.3f, shY, cx + s * 0.3f, hipY))
    drawPath(torso, OUTLINE, style = Stroke(0.8f))
    // Rim-Licht (NW-Kante)
    ln(cx - s * 0.28f, shY + s * 0.06f, cx - s * 0.22f, hipY, Color(0x66FFF6D8), 1.6f)
    ln(cx - s * 0.25f, hipY - s * 0.02f, cx + s * 0.25f, hipY - s * 0.02f, pal.accent, s * 0.06f)   // Gürtel
    circ(cx - s * 0.02f, hipY - s * 0.02f, s * 0.045f, lt(pal.accent, 0.4f))   // Schnalle
    circ(cx, shY + s * 0.18f, s * 0.06f, pal.accent)   // Brustschmuck
    // Schulterstücke
    circ(cx - s * 0.33f, shY + s * 0.02f, s * 0.13f, Brush.radialGradient(listOf(lt(pal.secondary, 0.3f), dk(pal.secondary, 0.3f)), center = Offset(cx - s * 0.38f, shY - s * 0.05f), radius = s * 0.2f))
    circ(cx + s * 0.33f, shY + s * 0.02f, s * 0.13f, Brush.radialGradient(listOf(lt(pal.secondary, 0.15f), dk(pal.secondary, 0.45f)), center = Offset(cx + s * 0.28f, shY - s * 0.05f), radius = s * 0.2f))
    // Arme
    val handB = Offset(cx - f * s * 0.42f, shY + s * 0.4f)
    val handF = Offset(cx + f * s * 0.44f, shY + s * 0.42f)
    limb(cx - s * 0.3f, shY + s * 0.05f, handB.x, handB.y, s * 0.14f, dk(pal.primary, 0.3f))
    limb(cx + s * 0.3f, shY + s * 0.05f, handF.x, handF.y, s * 0.14f, dk(pal.primary, 0.15f))
    if (fig.shield) shieldAt(handB.x - f * s * 0.02f, handB.y + s * 0.05f, s * 0.3f, pal)
    weapon(handF.x, handF.y, s, f, fig.weapon, pal)
    head(cx, headY, s, fig.head, pal)
}

private fun DrawScope.shieldAt(cx: Float, cy: Float, r: Float, pal: Palette) {
    val p = path(Offset(cx - r, cy - r * 0.9f), Offset(cx + r, cy - r * 0.9f), Offset(cx + r * 0.9f, cy + r * 0.2f), Offset(cx, cy + r), Offset(cx - r * 0.9f, cy + r * 0.2f))
    drawPath(p, lg(lt(pal.secondary, 0.3f), dk(pal.secondary, 0.4f), cx - r, cy - r, cx + r, cy + r))
    drawPath(p, pal.accent, style = Stroke(1.4f))
    circ(cx, cy - r * 0.05f, r * 0.25f, pal.accent)
}

private fun DrawScope.quadruped(cx: Float, groundY: Float, s: Float, f: Float, fig: Figure, pal: Palette) {
    shadow(cx, groundY, s * 0.6f, s * 0.17f, 0.35f)
    val bodyTop = groundY - s * 0.7f
    val bodyBot = groundY - s * 0.3f
    // Schwanz
    val tail = Path().apply { moveTo(cx - f * s * 0.5f, bodyTop + s * 0.1f); quadraticBezierTo(cx - f * s * 0.9f, bodyTop - s * 0.1f, cx - f * s * 0.8f, bodyTop - s * 0.45f) }
    drawPath(tail, dk(pal.primary, 0.2f), style = Stroke(s * 0.1f, cap = StrokeCap.Round))
    // Beine
    for ((dx, c) in listOf(-0.38f to dk(pal.dark, 0.1f), -0.2f to dk(pal.dark, 0.35f), 0.22f to dk(pal.dark, 0.15f), 0.4f to dk(pal.dark, 0.4f))) {
        limb(cx + dx * s, bodyBot - s * 0.05f, cx + dx * s + f * s * 0.03f, groundY, s * 0.13f, c)
    }
    // Körper
    circ(cx, (bodyTop + bodyBot) / 2f, s * 0.5f, Brush.radialGradient(listOf(lt(pal.primary, 0.3f), pal.primary, dk(pal.primary, 0.45f)), center = Offset(cx - s * 0.2f, bodyTop), radius = s * 0.9f))
    // Fell-Striche
    for (i in 0..2) {
        ln(cx + (i - 1) * s * 0.18f, bodyTop + s * 0.02f, cx + (i - 1) * s * 0.18f + f * s * 0.08f, bodyTop - s * 0.12f, Color(0x33000000), 1.2f)
    }
    // Hals + Kopf
    val hx = cx + f * s * 0.55f
    val hy = bodyTop - s * 0.1f
    limb(cx + f * s * 0.25f, bodyTop + s * 0.15f, hx, hy, s * 0.26f, pal.primary)
    circ(hx, hy - s * 0.15f, s * 0.24f, Brush.radialGradient(listOf(lt(pal.primary, 0.3f), dk(pal.primary, 0.3f)), center = Offset(hx - s * 0.08f, hy - s * 0.25f), radius = s * 0.4f))
    // Schnauze
    oval(hx + f * s * 0.2f, hy - s * 0.08f, s * 0.16f, s * 0.1f, dk(pal.primary, 0.2f))
    circ(hx + f * s * 0.33f, hy - s * 0.1f, s * 0.04f, Ink)
    // Ohren / Hörner
    if (fig.head == Head.HORNS) {
        val hc = Color(0xFFE8DCC0)
        drawPath(Path().apply { moveTo(hx - s * 0.05f, hy - s * 0.35f); quadraticBezierTo(hx - s * 0.1f, hy - s * 0.7f, hx + s * 0.12f, hy - s * 0.75f) }, hc, style = Stroke(s * 0.07f, cap = StrokeCap.Round))
        drawPath(Path().apply { moveTo(hx + s * 0.12f, hy - s * 0.3f); quadraticBezierTo(hx + s * 0.25f, hy - s * 0.6f, hx + s * 0.42f, hy - s * 0.6f) }, hc, style = Stroke(s * 0.07f, cap = StrokeCap.Round))
    } else {
        fp(path(Offset(hx - s * 0.18f, hy - s * 0.3f), Offset(hx - s * 0.22f, hy - s * 0.55f), Offset(hx - s * 0.02f, hy - s * 0.36f)), dk(pal.primary, 0.2f))
    }
    // Augen (glühend bei Dämonen)
    val eyeC = if (fig.head == Head.HORNS) Color(0xFFFFE45A) else Color(0xFF1A1410)
    if (fig.head == Head.HORNS) glow(hx + f * s * 0.08f, hy - s * 0.2f, s * 0.12f, Color(0xFFFFB02A), 0.6f)
    circ(hx + f * s * 0.08f, hy - s * 0.2f, s * 0.045f, eyeC)
}

private fun DrawScope.wisp(cx: Float, cy: Float, s: Float, pal: Palette, fig: Figure) {
    glow(cx, cy, s * 1.2f, pal.accent, 0.35f)
    val core = Path().apply { moveTo(cx, cy - s * 0.9f); cubicTo(cx + s * 0.7f, cy - s * 0.5f, cx + s * 0.6f, cy + s * 0.5f, cx + s * 0.15f, cy + s * 0.9f); cubicTo(cx, cy + s * 0.6f, cx - s * 0.15f, cy + s * 0.6f, cx - s * 0.3f, cy + s * 0.95f); cubicTo(cx - s * 0.7f, cy + s * 0.4f, cx - s * 0.6f, cy - s * 0.5f, cx, cy - s * 0.9f); close() }
    drawPath(core, Brush.radialGradient(listOf(Color.White, lt(pal.accent, 0.4f), pal.accent.copy(alpha = 0.6f), Color.Transparent), center = Offset(cx, cy - s * 0.1f), radius = s * 1.1f))
    circ(cx, cy - s * 0.15f, s * 0.22f, Color.White)
    if (fig.scale > 1.2f) { circ(cx - s * 0.5f, cy + s * 0.4f, s * 0.08f, Color.White); circ(cx + s * 0.55f, cy + s * 0.1f, s * 0.06f, Color.White) }
}

private fun DrawScope.treant(cx: Float, groundY: Float, s: Float, pal: Palette, fig: Figure) {
    shadow(cx, groundY, s * 0.6f, s * 0.18f, 0.35f)
    val bark = if (fig.head == Head.NONE) Color(0xFF8A6A9A) else Color(0xFF6A4A2A)
    val leaf = if (fig.head == Head.NONE) Color(0xFFC07AE0) else Color(0xFF6FBF4A)
    val topY = groundY - s * 1.2f
    // Äste
    limb(cx - s * 0.1f, topY + s * 0.35f, cx - s * 0.6f, topY + s * 0.05f, s * 0.12f, bark)
    limb(cx + s * 0.1f, topY + s * 0.4f, cx + s * 0.65f, topY + s * 0.2f, s * 0.12f, bark)
    // Stamm
    val trunk = path(Offset(cx - s * 0.35f, groundY), Offset(cx - s * 0.25f, topY), Offset(cx + s * 0.25f, topY), Offset(cx + s * 0.35f, groundY), Offset(cx + s * 0.1f, groundY - s * 0.05f), Offset(cx - s * 0.1f, groundY - s * 0.05f))
    drawPath(trunk, lg(lt(bark, 0.2f), dk(bark, 0.4f), cx - s * 0.3f, topY, cx + s * 0.3f, groundY))
    drawPath(trunk, OUTLINE, style = Stroke(0.8f))
    ln(cx - s * 0.1f, groundY - s * 0.1f, cx - s * 0.12f, topY + s * 0.2f, Color(0x33553311), 1.2f)
    ln(cx + s * 0.12f, groundY - s * 0.15f, cx + s * 0.1f, topY + s * 0.25f, Color(0x33553311), 1.2f)
    // Krone
    for (t in listOf(Triple(-0.35f, -0.1f, 0.32f), Triple(0.35f, -0.05f, 0.3f), Triple(0f, -0.35f, 0.38f), Triple(0f, 0f, 0.34f))) {
        val (dx, dy, r) = t
        circ(cx + dx * s, topY + dy * s, r * s, Brush.radialGradient(listOf(lt(leaf, 0.35f), leaf, dk(leaf, 0.35f)), center = Offset(cx + dx * s - r * s * 0.4f, topY + dy * s - r * s * 0.4f), radius = r * s * 1.3f))
    }
    // Augen
    val ec = if (fig.head == Head.NONE) Color(0xFFFFF0FF) else Color(0xFFFFE45A)
    glow(cx - s * 0.1f, topY + s * 0.45f, s * 0.12f, ec, 0.5f); glow(cx + s * 0.12f, topY + s * 0.45f, s * 0.12f, ec, 0.5f)
    circ(cx - s * 0.1f, topY + s * 0.45f, s * 0.05f, ec); circ(cx + s * 0.12f, topY + s * 0.45f, s * 0.05f, ec)
}

private fun DrawScope.dragon(cx: Float, groundY: Float, s: Float, f: Float, fig: Figure, pal: Palette) {
    shadow(cx, groundY, s * 0.7f, s * 0.2f, 0.35f)
    val bodyY = groundY - s * 0.5f
    // Flügel
    if (fig.wings) {
        for (sgn in listOf(-1f, 1f)) {
            val w = Path().apply { moveTo(cx + sgn * s * 0.1f, bodyY - s * 0.3f); quadraticBezierTo(cx + sgn * s * 0.5f - f * s * 0.3f, bodyY - s * 1.3f, cx + sgn * s * 1.0f - f * s * 0.3f, bodyY - s * 1.15f); lineTo(cx + sgn * s * 0.75f - f * s * 0.2f, bodyY - s * 0.7f); lineTo(cx + sgn * s * 0.8f - f * s * 0.1f, bodyY - s * 0.4f); close() }
            drawPath(w, lg(dk(pal.dark, 0.1f), dk(pal.primary, 0.5f), cx, bodyY - s, cx + sgn * s, bodyY))
            drawPath(w, Color(0x66FFFFFF), style = Stroke(0.8f))
            ln(cx + sgn * s * 0.1f, bodyY - s * 0.3f, cx + sgn * s * 0.9f - f * s * 0.3f, bodyY - s * 1.1f, Color(0x55FFFFFF), 1f)
        }
    }
    // Schwanz
    drawPath(Path().apply { moveTo(cx - f * s * 0.4f, bodyY + s * 0.1f); quadraticBezierTo(cx - f * s * 1.0f, bodyY + s * 0.1f, cx - f * s * 1.15f, bodyY - s * 0.35f) }, dk(pal.primary, 0.15f), style = Stroke(s * 0.16f, cap = StrokeCap.Round))
    // Körper
    circ(cx, bodyY + s * 0.05f, s * 0.5f, Brush.radialGradient(listOf(lt(pal.primary, 0.3f), pal.primary, dk(pal.primary, 0.5f)), center = Offset(cx - s * 0.2f, bodyY - s * 0.2f), radius = s * 0.9f))
    // Beine
    for (dx in listOf(-0.25f, 0.2f)) limb(cx + dx * s, bodyY + s * 0.3f, cx + dx * s + f * s * 0.05f, groundY, s * 0.15f, dk(pal.primary, 0.4f))
    // Hals + Kopf
    val hx = cx + f * s * 0.6f; val hy = bodyY - s * 0.7f
    drawPath(Path().apply { moveTo(cx + f * s * 0.2f, bodyY); quadraticBezierTo(cx + f * s * 0.55f, bodyY - s * 0.2f, hx, hy) }, lg(pal.primary, lt(pal.primary, 0.1f), cx, bodyY, hx, hy), style = Stroke(s * 0.24f, cap = StrokeCap.Round))
    circ(hx, hy - s * 0.05f, s * 0.22f, Brush.radialGradient(listOf(lt(pal.primary, 0.3f), dk(pal.primary, 0.25f)), center = Offset(hx - s * 0.06f, hy - s * 0.15f), radius = s * 0.4f))
    oval(hx + f * s * 0.2f, hy + s * 0.02f, s * 0.17f, s * 0.09f, dk(pal.primary, 0.15f))
    // Hörner
    drawPath(Path().apply { moveTo(hx - f * s * 0.05f, hy - s * 0.2f); quadraticBezierTo(hx - f * s * 0.2f, hy - s * 0.45f, hx - f * s * 0.35f, hy - s * 0.4f) }, Color(0xFFE8DCC0), style = Stroke(s * 0.06f, cap = StrokeCap.Round))
    glow(hx + f * s * 0.1f, hy - s * 0.08f, s * 0.14f, pal.accent, 0.7f)
    circ(hx + f * s * 0.1f, hy - s * 0.08f, s * 0.045f, Color(0xFFFFF0A0))
}

private fun DrawScope.golem(cx: Float, groundY: Float, s: Float, pal: Palette, fig: Figure) {
    shadow(cx, groundY, s * 0.6f, s * 0.18f, 0.4f)
    val stone = if (fig.head == Head.HALO) Color(0xFFD9D4C4) else if (fig.head == Head.HORNS) Color(0xFF6A5A58) else Color(0xFF8E8A80)
    val topY = groundY - s * 1.3f
    // Beine
    rrect(cx - s * 0.42f, groundY - s * 0.5f, s * 0.34f, s * 0.5f, s * 0.06f, vg(lt(stone, 0.1f), dk(stone, 0.35f), groundY - s * 0.5f, groundY))
    rrect(cx + s * 0.08f, groundY - s * 0.5f, s * 0.34f, s * 0.5f, s * 0.06f, vg(lt(stone, 0.05f), dk(stone, 0.45f), groundY - s * 0.5f, groundY))
    // Torso
    rrect(cx - s * 0.5f, topY + s * 0.35f, s * 1.0f, s * 0.55f, s * 0.1f, lg(lt(stone, 0.25f), dk(stone, 0.35f), cx - s * 0.5f, topY, cx + s * 0.5f, topY + s * 0.9f))
    // Arme
    rrect(cx - s * 0.78f, topY + s * 0.38f, s * 0.28f, s * 0.7f, s * 0.06f, vg(lt(stone, 0.05f), dk(stone, 0.4f), topY, topY + s))
    rrect(cx + s * 0.5f, topY + s * 0.38f, s * 0.28f, s * 0.7f, s * 0.06f, vg(lt(stone, 0.2f), dk(stone, 0.3f), topY, topY + s))
    // Kopf
    rrect(cx - s * 0.24f, topY, s * 0.48f, s * 0.4f, s * 0.08f, vg(lt(stone, 0.2f), dk(stone, 0.3f), topY, topY + s * 0.4f))
    // Kern / Augen
    glow(cx, topY + s * 0.6f, s * 0.35f, pal.accent, 0.5f)
    circ(cx, topY + s * 0.6f, s * 0.1f, Color.White)
    circ(cx - s * 0.1f, topY + s * 0.2f, s * 0.05f, pal.accent); circ(cx + s * 0.1f, topY + s * 0.2f, s * 0.05f, pal.accent)
    // Risse
    ln(cx - s * 0.3f, topY + s * 0.5f, cx - s * 0.15f, topY + s * 0.7f, Color(0x66000000), 1.2f)
    ln(cx + s * 0.2f, topY + s * 0.45f, cx + s * 0.3f, topY + s * 0.75f, Color(0x66000000), 1.2f)
    if (fig.head == Head.HORNS) {
        fp(path(Offset(cx - s * 0.2f, topY + s * 0.05f), Offset(cx - s * 0.45f, topY - s * 0.3f), Offset(cx - s * 0.1f, topY + s * 0.05f)), Color(0xFFE8DCC0))
        fp(path(Offset(cx + s * 0.2f, topY + s * 0.05f), Offset(cx + s * 0.45f, topY - s * 0.3f), Offset(cx + s * 0.1f, topY + s * 0.05f)), Color(0xFFE8DCC0))
    }
    if (fig.head == Head.HALO) { drawCircle(pal.accent, s * 0.3f, Offset(cx, topY - s * 0.05f), style = Stroke(s * 0.05f)) }
    // Keule
    weapon(cx + s * 0.64f, topY + s * 0.9f, s, 1f, fig.weapon, pal)
}

private fun DrawScope.cloaked(cx: Float, groundY: Float, s: Float, f: Float, fig: Figure, pal: Palette) {
    shadow(cx, groundY, s * 0.5f, s * 0.16f, 0.35f)
    val topY = groundY - s * 1.25f
    val robe = Path().apply { moveTo(cx, topY); quadraticBezierTo(cx + s * 0.5f, topY + s * 0.4f, cx + s * 0.45f, groundY); lineTo(cx - s * 0.45f, groundY); quadraticBezierTo(cx - s * 0.5f, topY + s * 0.4f, cx, topY); close() }
    drawPath(robe, lg(lt(pal.dark, 0.15f), dk(pal.dark, 0.5f), cx - s * 0.4f, topY, cx + s * 0.4f, groundY))
    drawPath(robe, OUTLINE, style = Stroke(0.8f))
    // Kapuze
    circ(cx, topY + s * 0.15f, s * 0.26f, Brush.radialGradient(listOf(lt(pal.primary, 0.1f), pal.dark), center = Offset(cx - s * 0.1f, topY), radius = s * 0.4f))
    circ(cx, topY + s * 0.2f, s * 0.17f, Color(0xFF120E0A))
    glow(cx - s * 0.06f, topY + s * 0.2f, s * 0.1f, pal.accent, 0.6f); glow(cx + s * 0.06f, topY + s * 0.2f, s * 0.1f, pal.accent, 0.6f)
    circ(cx - s * 0.06f, topY + s * 0.2f, s * 0.035f, Color.White); circ(cx + s * 0.06f, topY + s * 0.2f, s * 0.035f, Color.White)
    ln(cx - s * 0.3f, topY + s * 0.5f, cx + s * 0.3f, topY + s * 0.5f, pal.accent, s * 0.05f)
    if (fig.head == Head.ANTLERS) {
        for (sgn in listOf(-1f, 1f)) drawPath(Path().apply { moveTo(cx + sgn * s * 0.1f, topY); quadraticBezierTo(cx + sgn * s * 0.3f, topY - s * 0.4f, cx + sgn * s * 0.55f, topY - s * 0.55f); moveTo(cx + sgn * s * 0.3f, topY - s * 0.3f); lineTo(cx + sgn * s * 0.45f, topY - s * 0.15f) }, Color(0xFFC9A34A), style = Stroke(s * 0.06f, cap = StrokeCap.Round))
    }
    weapon(cx + f * s * 0.4f, groundY - s * 0.5f, s, f, fig.weapon, pal)
}

private fun DrawScope.head(cx: Float, cy: Float, s: Float, head: Head, pal: Palette) {
    when (head) {
        Head.NONE -> {}
        Head.HUMAN -> {
            circ(cx, cy, s * 0.2f, Color(0xFFE0B48C)); circ(cx, cy - s * 0.12f, s * 0.2f, Color(0xFF4A2E16)).also { drawArc(Color(0xFFE0B48C), 0f, 180f, false, Offset(cx - s * 0.2f, cy - s * 0.02f), Size(s * 0.4f, s * 0.3f)) }
            circ(cx - s * 0.07f, cy + s * 0.02f, s * 0.025f, Ink); circ(cx + s * 0.07f, cy + s * 0.02f, s * 0.025f, Ink)
        }
        Head.SKULL -> {
            circ(cx, cy - s * 0.02f, s * 0.19f, Brush.radialGradient(listOf(Color(0xFFF6F2E6), Color(0xFFB9B2A0)), center = Offset(cx - s * 0.06f, cy - s * 0.1f), radius = s * 0.3f))
            rrect(cx - s * 0.1f, cy + s * 0.1f, s * 0.2f, s * 0.1f, s * 0.03f, vg(Color(0xFFE8E2D2), Color(0xFFA89F8C), cy, cy + s * 0.2f))
            circ(cx - s * 0.07f, cy - s * 0.03f, s * 0.06f, Color(0xFF1A1612)); circ(cx + s * 0.07f, cy - s * 0.03f, s * 0.06f, Color(0xFF1A1612))
            glow(cx - s * 0.07f, cy - s * 0.03f, s * 0.08f, pal.accent, 0.5f); glow(cx + s * 0.07f, cy - s * 0.03f, s * 0.08f, pal.accent, 0.5f)
            circ(cx - s * 0.07f, cy - s * 0.03f, s * 0.02f, Color.White); circ(cx + s * 0.07f, cy - s * 0.03f, s * 0.02f, Color.White)
            fp(path(Offset(cx, cy + s * 0.06f), Offset(cx - s * 0.025f, cy + s * 0.1f), Offset(cx + s * 0.025f, cy + s * 0.1f)), Color(0xFF1A1612))
        }
        Head.HELMET -> {
            val dome = Path().apply { moveTo(cx - s * 0.21f, cy + s * 0.12f); cubicTo(cx - s * 0.24f, cy - s * 0.3f, cx + s * 0.24f, cy - s * 0.3f, cx + s * 0.21f, cy + s * 0.12f); close() }
            drawPath(dome, lg(SteelLight, SteelDark, cx - s * 0.2f, cy - s * 0.2f, cx + s * 0.2f, cy + s * 0.1f))
            drawPath(dome, pal.accent, style = Stroke(1.2f))
            rrect(cx - s * 0.17f, cy - s * 0.02f, s * 0.34f, s * 0.05f, s * 0.02f, vg(Ink, Ink, cy, cy + s * 0.05f))
            ln(cx, cy - s * 0.02f, cx, cy + s * 0.14f, pal.accent, s * 0.03f)
            if (pal.accent == Color(0xFFF0C75A)) drawPath(Path().apply { moveTo(cx, cy - s * 0.26f); cubicTo(cx - s * 0.05f, cy - s * 0.5f, cx + s * 0.3f, cy - s * 0.45f, cx + s * 0.25f, cy - s * 0.22f); cubicTo(cx + s * 0.15f, cy - s * 0.32f, cx + s * 0.08f, cy - s * 0.32f, cx, cy - s * 0.26f) }, vg(pal.secondary, dk(pal.secondary, 0.4f), cy - s * 0.5f, cy - s * 0.22f))
        }
        Head.HOOD -> {
            val hood = Path().apply { moveTo(cx - s * 0.24f, cy + s * 0.16f); quadraticBezierTo(cx - s * 0.26f, cy - s * 0.3f, cx, cy - s * 0.36f); quadraticBezierTo(cx + s * 0.26f, cy - s * 0.3f, cx + s * 0.24f, cy + s * 0.16f); close() }
            drawPath(hood, lg(lt(pal.primary, 0.15f), dk(pal.primary, 0.4f), cx - s * 0.2f, cy - s * 0.3f, cx + s * 0.2f, cy + s * 0.2f))
            circ(cx, cy + s * 0.02f, s * 0.15f, Color(0xFF2A2018))
            circ(cx - s * 0.05f, cy + s * 0.0f, s * 0.025f, Color(0xFFFFE9A0)); circ(cx + s * 0.06f, cy + s * 0.0f, s * 0.025f, Color(0xFFFFE9A0))
        }
        Head.HORNS -> {
            circ(cx, cy, s * 0.2f, Brush.radialGradient(listOf(Color(0xFFE07A62), Color(0xFF8E2A1E)), center = Offset(cx - s * 0.06f, cy - s * 0.08f), radius = s * 0.3f))
            drawPath(Path().apply { moveTo(cx - s * 0.12f, cy - s * 0.12f); quadraticBezierTo(cx - s * 0.25f, cy - s * 0.4f, cx - s * 0.08f, cy - s * 0.48f) }, Color(0xFFE8DCC0), style = Stroke(s * 0.06f, cap = StrokeCap.Round))
            drawPath(Path().apply { moveTo(cx + s * 0.12f, cy - s * 0.12f); quadraticBezierTo(cx + s * 0.25f, cy - s * 0.4f, cx + s * 0.08f, cy - s * 0.48f) }, Color(0xFFE8DCC0), style = Stroke(s * 0.06f, cap = StrokeCap.Round))
            glow(cx - s * 0.07f, cy, s * 0.08f, Color(0xFFFFB02A), 0.6f); glow(cx + s * 0.07f, cy, s * 0.08f, Color(0xFFFFB02A), 0.6f)
            circ(cx - s * 0.07f, cy, s * 0.03f, Color(0xFFFFE45A)); circ(cx + s * 0.07f, cy, s * 0.03f, Color(0xFFFFE45A))
        }
        Head.HALO -> {
            circ(cx, cy, s * 0.2f, Color(0xFFF2DDB8))
            circ(cx, cy - s * 0.12f, s * 0.19f, Color(0xFFF6E7B8))
            circ(cx - s * 0.07f, cy + s * 0.02f, s * 0.025f, Color(0xFF3A6FD1)); circ(cx + s * 0.07f, cy + s * 0.02f, s * 0.025f, Color(0xFF3A6FD1))
            glow(cx, cy - s * 0.3f, s * 0.3f, Color(0xFFFFE9A0), 0.5f)
            drawCircle(Gold, s * 0.24f, Offset(cx, cy - s * 0.3f), style = Stroke(s * 0.04f))
        }
        Head.ANTLERS -> {
            circ(cx, cy, s * 0.2f, Color(0xFFD9B48C)); circ(cx, cy - s * 0.1f, s * 0.17f, Color(0xFF6B4A2A))
            circ(cx - s * 0.07f, cy + s * 0.02f, s * 0.025f, Ink); circ(cx + s * 0.07f, cy + s * 0.02f, s * 0.025f, Ink)
            for (sgn in listOf(-1f, 1f)) drawPath(Path().apply { moveTo(cx + sgn * s * 0.12f, cy - s * 0.15f); quadraticBezierTo(cx + sgn * s * 0.3f, cy - s * 0.45f, cx + sgn * s * 0.5f, cy - s * 0.6f); moveTo(cx + sgn * s * 0.25f, cy - s * 0.35f); lineTo(cx + sgn * s * 0.4f, cy - s * 0.2f) }, Color(0xFFC9A34A), style = Stroke(s * 0.05f, cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.wings(cx: Float, cy: Float, s: Float, color: Color) {
    for (sgn in listOf(-1f, 1f)) {
        val w = Path().apply { moveTo(cx + sgn * s * 0.1f, cy); quadraticBezierTo(cx + sgn * s * 0.6f, cy - s * 0.5f, cx + sgn * s * 1.0f, cy - s * 0.15f); lineTo(cx + sgn * s * 0.85f, cy + s * 0.1f); lineTo(cx + sgn * s * 0.65f, cy + s * 0.05f); lineTo(cx + sgn * s * 0.5f, cy + s * 0.3f); lineTo(cx + sgn * s * 0.3f, cy + s * 0.15f); close() }
        drawPath(w, lg(lt(color, 0.2f), dk(color, 0.3f), cx, cy - s * 0.4f, cx + sgn * s, cy + s * 0.2f))
        drawPath(w, Color(0x44FFFFFF), style = Stroke(0.8f))
        for (i in 1..3) ln(cx + sgn * s * 0.15f, cy + s * 0.02f, cx + sgn * s * (0.3f + i * 0.18f), cy - s * 0.05f + i * s * 0.08f, Color(0x33FFFFFF), 1f)
    }
}

private fun DrawScope.weapon(cx: Float, cy: Float, s: Float, f: Float, weapon: Weapon, pal: Palette) {
    when (weapon) {
        Weapon.SWORD -> {
            val p = path(Offset(cx - s * 0.04f, cy - s * 0.15f), Offset(cx + f * s * 0.04f, cy - s * 0.2f), Offset(cx + f * s * 0.1f, cy - s * 1.0f), Offset(cx + f * s * 0.02f, cy - s * 1.1f), Offset(cx - f * s * 0.04f, cy - s * 1.0f))
            drawPath(p, lg(SteelLight, SteelDark, cx - s * 0.05f, cy - s, cx + s * 0.05f, cy - s * 0.2f))
            ln(cx + f * s * 0.03f, cy - s * 0.25f, cx + f * s * 0.05f, cy - s * 0.95f, Color(0xAAFFFFFF), 1f)
            ln(cx - s * 0.14f, cy - s * 0.12f, cx + s * 0.14f, cy - s * 0.16f, Gold, s * 0.07f)
            ln(cx, cy - s * 0.12f, cx, cy + s * 0.12f, Color(0xFF6B4520), s * 0.07f); circ(cx, cy + s * 0.14f, s * 0.05f, Gold)
        }
        Weapon.BOW -> {
            drawArc(Color(0xFF8A5A2A), -110f, 220f, false, Offset(cx + f * s * 0.05f - s * 0.35f, cy - s * 0.7f), Size(s * 0.7f, s * 0.9f), style = Stroke(s * 0.07f))
            val a = (110.0 * PI / 180); val x0 = cx + f * s * 0.05f + (cos(a) * s * 0.35f).toFloat(); val y0 = cy - s * 0.25f - (sin(a) * s * 0.45f).toFloat(); val y1 = cy - s * 0.25f + (sin(a) * s * 0.45f).toFloat()
            ln(x0, y0, x0, y1, Color(0xFFE8E2D0), 1.2f)
            ln(x0 - s * 0.3f, cy - s * 0.25f, x0 + s * 0.2f, cy - s * 0.25f, Color(0xFFD8D2C0), 1.5f)
        }
        Weapon.STAFF -> {
            ln(cx - f * s * 0.05f, cy + s * 0.3f, cx + f * s * 0.08f, cy - s * 1.0f, Color(0xFF6B4A2A), s * 0.08f)
            val ox = cx + f * s * 0.08f; val oy = cy - s * 1.1f
            glow(ox, oy, s * 0.3f, pal.accent, 0.7f)
            circ(ox, oy, s * 0.1f, Brush.radialGradient(listOf(Color.White, pal.accent), center = Offset(ox - s * 0.03f, oy - s * 0.03f), radius = s * 0.12f))
        }
        Weapon.CLUB -> {
            ln(cx - f * s * 0.05f, cy + s * 0.2f, cx + f * s * 0.12f, cy - s * 0.7f, Color(0xFF5A3A1A), s * 0.1f)
            circ(cx + f * s * 0.14f, cy - s * 0.8f, s * 0.17f, Brush.radialGradient(listOf(Color(0xFF8A6A3A), Color(0xFF4A2E12)), center = Offset(cx, cy - s * 0.9f), radius = s * 0.25f))
        }
        Weapon.CLAWS -> {
            for (i in 0..2) drawPath(Path().apply { moveTo(cx + f * s * 0.05f, cy); quadraticBezierTo(cx + f * s * (0.3f + i * 0.06f), cy - s * 0.1f, cx + f * s * (0.35f + i * 0.07f), cy - s * 0.35f) }, Color(0xFFF4F0E4), style = Stroke(s * 0.04f, cap = StrokeCap.Round))
        }
        Weapon.WHIP -> {
            drawPath(Path().apply { moveTo(cx, cy); cubicTo(cx + f * s * 0.5f, cy - s * 0.1f, cx + f * s * 0.2f, cy - s * 0.6f, cx + f * s * 0.6f, cy - s * 0.8f) }, Color(0xFF5A2A24), style = Stroke(s * 0.05f, cap = StrokeCap.Round))
        }
        Weapon.SPEAR -> {
            ln(cx - f * s * 0.05f, cy + s * 0.35f, cx + f * s * 0.1f, cy - s * 1.1f, Color(0xFF8A5A2A), s * 0.07f)
            fp(path(Offset(cx + f * s * 0.06f, cy - s * 1.05f), Offset(cx + f * s * 0.13f, cy - s * 1.4f), Offset(cx + f * s * 0.17f, cy - s * 1.05f)), vg(SteelLight, SteelDark, cy - s * 1.4f, cy - s * 1.05f))
            ln(cx + f * s * 0.02f, cy - s * 1.05f, cx + f * s * 0.2f, cy - s * 1.05f, pal.secondary, s * 0.05f)
        }
        Weapon.NONE -> {}
    }
}

// ============================================================
//  Held zu Pferde mit Banner in Spielerfarbe
// ============================================================

fun DrawScope.heroFigure(cx: Float, cy: Float, size: Float, factionId: String?, ownerColor: Color, selected: Boolean, pulse: Float = 1f) {
    val pal = factionPalette(factionId)
    val s = size * 0.6f
    val groundY = cy + size * 0.42f
    if (selected) {
        glow(cx, groundY - s * 0.2f, s * 1.5f, Gold, 0.25f * pulse)
        drawOval(Gold.copy(alpha = 0.9f), Offset(cx - s * 0.95f, groundY - s * 0.32f), Size(s * 1.9f, s * 0.64f), style = Stroke(2.2f))
        drawOval(GoldLight.copy(alpha = 0.5f * pulse), Offset(cx - s * 1.1f, groundY - s * 0.38f), Size(s * 2.2f, s * 0.76f), style = Stroke(1.2f))
    }
    shadow(cx, groundY, s * 0.8f, s * 0.22f, 0.4f)
    // Ross
    val body = Path().apply { addOval(Rect(cx - s * 0.65f, groundY - s * 0.85f, cx + s * 0.45f, groundY - s * 0.3f)) }
    drawPath(body, lg(lt(Color(0xFF9A6432), 0.2f), dk(Color(0xFF6A4018), 0.2f), cx - s * 0.5f, groundY - s * 0.8f, cx + s * 0.4f, groundY - s * 0.3f))
    for ((dx, c) in listOf(-0.5f to Color(0xFF5A3818), -0.2f to Color(0xFF6A4018), 0.15f to Color(0xFF5A3818), 0.35f to Color(0xFF7A4A20))) limb(cx + dx * s, groundY - s * 0.4f, cx + dx * s + s * 0.04f, groundY, s * 0.13f, c)
    drawPath(Path().apply { moveTo(cx - s * 0.6f, groundY - s * 0.75f); quadraticBezierTo(cx - s * 0.95f, groundY - s * 0.7f, cx - s * 0.9f, groundY - s * 0.35f) }, Color(0xFF3A2412), style = Stroke(s * 0.12f, cap = StrokeCap.Round))
    limb(cx + s * 0.3f, groundY - s * 0.75f, cx + s * 0.62f, groundY - s * 1.05f, s * 0.24f, Color(0xFF8A5A2A))
    circ(cx + s * 0.68f, groundY - s * 1.1f, s * 0.19f, Brush.radialGradient(listOf(Color(0xFFB07A42), Color(0xFF6A4018)), center = Offset(cx + s * 0.6f, groundY - s * 1.2f), radius = s * 0.3f))
    oval(cx + s * 0.85f, groundY - s * 1.02f, s * 0.14f, s * 0.09f, Color(0xFF6A4018))
    fp(path(Offset(cx + s * 0.6f, groundY - s * 1.25f), Offset(cx + s * 0.7f, groundY - s * 1.45f), Offset(cx + s * 0.74f, groundY - s * 1.22f)), Color(0xFF3A2412))
    drawPath(Path().apply { moveTo(cx + s * 0.58f, groundY - s * 1.22f); quadraticBezierTo(cx + s * 0.3f, groundY - s * 1.1f, cx + s * 0.25f, groundY - s * 0.8f) }, Color(0xFF3A2412), style = Stroke(s * 0.1f, cap = StrokeCap.Round))
    circ(cx + s * 0.74f, groundY - s * 1.14f, s * 0.03f, Ink)
    // Reiter
    val ry = groundY - s * 0.95f
    cape(cx - s * 0.1f, ry - s * 0.4f, ry + s * 0.3f, s * 0.28f, -1f, pal.dark)
    val torso = path(Offset(cx - s * 0.15f, ry - s * 0.45f), Offset(cx + s * 0.17f, ry - s * 0.45f), Offset(cx + s * 0.2f, ry + s * 0.05f), Offset(cx - s * 0.12f, ry + s * 0.05f))
    drawPath(torso, lg(lt(pal.primary, 0.25f), dk(pal.primary, 0.3f), cx - s * 0.15f, ry - s * 0.45f, cx + s * 0.15f, ry))
    ln(cx - s * 0.1f, ry - s * 0.1f, cx + s * 0.18f, ry - s * 0.1f, pal.accent, s * 0.06f)
    circ(cx - s * 0.15f, ry - s * 0.45f, s * 0.12f, pal.secondary)
    limb(cx + s * 0.05f, ry - s * 0.4f, cx + s * 0.45f, ry - s * 0.15f, s * 0.12f, pal.primary)
    limb(cx - s * 0.05f, ry - s * 0.3f, cx - s * 0.3f, ry - s * 0.55f, s * 0.12f, dk(pal.primary, 0.15f))
    limb(cx - s * 0.1f, ry, cx + s * 0.05f, ry + s * 0.35f, s * 0.16f, pal.dark)
    // Helm
    val hd = Path().apply { moveTo(cx - s * 0.14f, ry - s * 0.58f); cubicTo(cx - s * 0.16f, ry - s * 0.9f, cx + s * 0.16f, ry - s * 0.9f, cx + s * 0.14f, ry - s * 0.58f); close() }
    drawPath(hd, lg(SteelLight, SteelDark, cx - s * 0.14f, ry - s * 0.9f, cx + s * 0.14f, ry - s * 0.58f))
    rrect(cx - s * 0.11f, ry - s * 0.68f, s * 0.22f, s * 0.04f, 1f, vg(Ink, Ink, ry - s * 0.68f, ry - s * 0.64f))
    drawPath(Path().apply { moveTo(cx, ry - s * 0.87f); cubicTo(cx - s * 0.05f, ry - s * 1.1f, cx + s * 0.3f, ry - s * 1.05f, cx + s * 0.25f, ry - s * 0.85f); cubicTo(cx + s * 0.15f, ry - s * 0.95f, cx + s * 0.08f, ry - s * 0.95f, cx, ry - s * 0.87f) }, vg(lt(ownerColor, 0.3f), dk(ownerColor, 0.3f), ry - s * 1.1f, ry - s * 0.85f))
    // Banner
    ln(cx - s * 0.3f, ry + s * 0.3f, cx - s * 0.3f, ry - s * 1.1f, Color(0xFF6B4A2A), s * 0.06f)
    val flag = Path().apply { moveTo(cx - s * 0.3f, ry - s * 1.1f); lineTo(cx - s * 0.95f, ry - s * 0.95f); lineTo(cx - s * 0.72f, ry - s * 0.75f); lineTo(cx - s * 0.95f, ry - s * 0.55f); lineTo(cx - s * 0.3f, ry - s * 0.7f); close() }
    drawPath(flag, lg(lt(ownerColor, 0.3f), dk(ownerColor, 0.3f), cx - s * 0.95f, ry - s * 1.1f, cx - s * 0.3f, ry - s * 0.55f))
    circ(cx - s * 0.3f, ry - s * 1.14f, s * 0.05f, Gold)
}

/** Kreatur in einem Katalog-Kästchen (Icon-Größe). */
@Composable
fun CreatureIcon(creatureId: String, content: GameContent, sizeDp: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(sizeDp)) {
        iconBackground()
        creatureFigure(size.width / 2f, size.height / 2f + size.height * 0.04f, size.width * 0.95f, creatureId, content)
    }
}

@Composable
fun CreaturePortrait(creatureId: String, content: GameContent, sizeDp: Dp, modifier: Modifier = Modifier, selected: Boolean = false, badge: String? = null, badgeColor: Color = BgDeep) {
    Box(modifier.size(sizeDp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(sizeDp)) {
            iconBackground()
            creatureFigure(size.width / 2f, size.height / 2f + size.height * 0.05f, size.width * 0.95f, creatureId, content)
        }
        if (badge != null) Text(
            badge,
            Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
                .background(badgeColor, RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
            color = TextMain, fontSize = 9.sp, fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif
        )
    }
}

// ============================================================
//  Objekte auf der Abenteuerkarte
// ============================================================

private fun DrawScope.towerShape(x: Float, yTop: Float, w: Float, h: Float, wall: Color, roof: Color, crenellated: Boolean = false) {
    rrect(x, yTop, w, h, w * 0.08f, lg(lt(wall, 0.2f), dk(wall, 0.35f), x, yTop, x + w, yTop + h))
    if (crenellated) { for (i in 0..3) rrect(x + i * w / 4f + w * 0.04f, yTop - w * 0.14f, w * 0.16f, w * 0.16f, 1f, vg(lt(wall, 0.1f), wall, yTop - w * 0.14f, yTop)) }
    else { fp(path(Offset(x - w * 0.08f, yTop), Offset(x + w / 2f, yTop - h * 0.25f), Offset(x + w * 1.08f, yTop)), lg(lt(roof, 0.25f), dk(roof, 0.3f), x, yTop - h * 0.25f, x + w, yTop)) }
}

private fun DrawScope.window(x: Float, y: Float, w: Float, h: Float, lit: Boolean = true) {
    val p = Path().apply { moveTo(x, y + h); lineTo(x, y + w / 2f); quadraticBezierTo(x + w / 2f, y - w / 2f, x + w, y + w / 2f); lineTo(x + w, y + h); close() }
    drawPath(p, if (lit) Color(0xFFFFD874) else Color(0xFF1A1A22))
    if (lit) glow(x + w / 2f, y + h / 2f, w * 2.2f, Color(0xFFFFC84A), 0.35f)
}

fun DrawScope.town(cx: Float, cy: Float, size: Float, factionId: String, ownerColor: Color) {
    val pal = factionPalette(factionId)
    val s = size
    val groundY = cy + s * 0.5f
    shadow(cx, groundY, s * 0.95f, s * 0.26f, 0.4f)
    // Bergfried (hinten)
    towerShape(cx - s * 0.12f, groundY - s * 1.45f, s * 0.26f, s * 1.2f, pal.primary, pal.secondary, crenellated = true)
    window(cx - s * 0.03f, groundY - s * 1.1f, s * 0.08f, s * 0.12f)
    // Wehrmauer
    rrect(cx - s * 0.62f, groundY - s * 0.75f, s * 1.24f, s * 0.55f, s * 0.04f, lg(lt(pal.primary, 0.15f), dk(pal.primary, 0.4f), cx - s * 0.6f, groundY - s * 0.75f, cx + s * 0.6f, groundY))
    for (r in 0 until 2) for (i in 0 until 5) ln(cx - s * 0.6f + (i + 1) * s * 0.2f + (if (r % 2 == 0) 0f else s * 0.1f), groundY - s * 0.75f + r * s * 0.2f, cx - s * 0.6f + (i + 1) * s * 0.2f + (if (r % 2 == 0) 0f else s * 0.1f), groundY - s * 0.75f + (r + 1) * s * 0.2f, Color(0x262A2E36), 1f)
    ln(cx - s * 0.62f, groundY - s * 0.55f, cx + s * 0.62f, groundY - s * 0.55f, Color(0x262A2E36), 1f)
    for (i in 0..7) rrect(cx - s * 0.6f + i * s * 0.16f, groundY - s * 0.84f, s * 0.08f, s * 0.1f, 1f, vg(lt(pal.primary, 0.1f), pal.primary, groundY - s * 0.84f, groundY - s * 0.74f))
    // Seitliche Türme
    towerShape(cx - s * 0.78f, groundY - s * 1.15f, s * 0.2f, s * 0.95f, pal.primary, pal.secondary)
    towerShape(cx + s * 0.58f, groundY - s * 1.15f, s * 0.2f, s * 0.95f, pal.primary, pal.secondary)
    window(cx - s * 0.72f, groundY - s * 0.95f, s * 0.07f, s * 0.1f); window(cx + s * 0.64f, groundY - s * 0.95f, s * 0.07f, s * 0.1f)
    // Wimpel an den Seitentürmen in Spielerfarbe
    for (tx in listOf(-0.72f, 0.64f)) {
        ln(cx + tx * s, groundY - s * 1.16f, cx + tx * s, groundY - s * 1.42f, Color(0xFF6B4A2A), s * 0.03f)
        fp(path(Offset(cx + tx * s, groundY - s * 1.42f), Offset(cx + tx * s + s * 0.18f, groundY - s * 1.35f), Offset(cx + tx * s, groundY - s * 1.28f)), lt(ownerColor, 0.25f))
    }
    // Tor
    val gate = Path().apply { moveTo(cx - s * 0.16f, groundY - s * 0.2f); lineTo(cx - s * 0.16f, groundY - s * 0.5f); quadraticBezierTo(cx, groundY - s * 0.75f, cx + s * 0.16f, groundY - s * 0.5f); lineTo(cx + s * 0.16f, groundY - s * 0.2f); close() }
    drawPath(gate, vg(Color(0xFF4A2E12), Color(0xFF2A1808), groundY - s * 0.75f, groundY - s * 0.2f))
    // Torflugel + Fallgitter-Streben
    ln(cx, groundY - s * 0.72f, cx, groundY - s * 0.2f, Color(0xFF1A0F04), 1.5f)
    ln(cx - s * 0.16f, groundY - s * 0.45f, cx + s * 0.16f, groundY - s * 0.45f, Color(0xFF1A0F04), 1.5f)
    ln(cx - s * 0.16f, groundY - s * 0.35f, cx + s * 0.16f, groundY - s * 0.35f, Color(0xFF1A0F04), 1.5f)
    ln(cx - s * 0.08f, groundY - s * 0.68f, cx - s * 0.08f, groundY - s * 0.2f, Color(0xFF8A7A5A), 1.1f)
    ln(cx + s * 0.08f, groundY - s * 0.68f, cx + s * 0.08f, groundY - s * 0.2f, Color(0xFF8A7A5A), 1.1f)
    // gepflasterter Torweg
    fp(path(Offset(cx - s * 0.18f, groundY), Offset(cx + s * 0.18f, groundY), Offset(cx + s * 0.28f, groundY + s * 0.14f), Offset(cx - s * 0.28f, groundY + s * 0.14f)), vg(Color(0xFF9A9084), Color(0xFF6A6258), groundY, groundY + s * 0.14f))
    for (i in 0 until 4) ln(cx - s * 0.24f + i * s * 0.12f, groundY + s * 0.03f, cx - s * 0.28f + i * s * 0.12f, groundY + s * 0.13f, Color(0x332A2A26), 1f)
    // Palas (Vordergrund)
    rrect(cx - s * 0.35f, groundY - s * 1.0f, s * 0.55f, s * 0.6f, s * 0.03f, lg(lt(pal.secondary, 0.25f), dk(pal.secondary, 0.3f), cx - s * 0.3f, groundY - s * 1.0f, cx + s * 0.2f, groundY - s * 0.4f))
    fp(path(Offset(cx - s * 0.4f, groundY - s * 1.0f), Offset(cx - s * 0.08f, groundY - s * 1.3f), Offset(cx + s * 0.24f, groundY - s * 1.0f)), lg(lt(pal.dark, 0.2f), dk(pal.dark, 0.3f), cx - s * 0.3f, groundY - s * 1.3f, cx + s * 0.2f, groundY - s * 1.0f))
    window(cx - s * 0.25f, groundY - s * 0.85f, s * 0.1f, s * 0.15f); window(cx + s * 0.0f, groundY - s * 0.85f, s * 0.1f, s * 0.15f)
    // Banner
    ln(cx - s * 0.12f, groundY - s * 1.45f, cx - s * 0.12f, groundY - s * 1.85f, Color(0xFF6B4A2A), s * 0.04f)
    fp(path(Offset(cx - s * 0.12f, groundY - s * 1.85f), Offset(cx + s * 0.3f, groundY - s * 1.72f), Offset(cx - s * 0.12f, groundY - s * 1.58f)), lg(lt(ownerColor, 0.35f), dk(ownerColor, 0.3f), cx - s * 0.1f, groundY - s * 1.8f, cx + s * 0.3f, groundY - s * 1.6f))
    circ(cx - s * 0.12f, groundY - s * 1.88f, s * 0.04f, Gold)
}

/** Dorf (中立, ohne Mauern). */
fun DrawScope.village(cx: Float, cy: Float, size: Float, ownerColor: Color?) {
    val s = size
    val groundY = cy + s * 0.5f
    shadow(cx, groundY, s * 0.7f, s * 0.2f, 0.3f)
    val wall = Color(0xFFE6DCC0); val roof = Color(0xFFB3553A)
    for (t in listOf(Triple(-0.42f, 0f, 0.42f), Triple(0.1f, -0.1f, 0.46f))) {
        val (dx, dy, w) = t
        val bx = cx + dx * s; val by = groundY + dy * s; val bw = w * s; val bh = w * s * 0.7f
        rrect(bx, by - bh, bw, bh, 2f, vg(lt(wall, 0.1f), dk(wall, 0.15f), by - bh, by))
        fp(path(Offset(bx - bw * 0.1f, by - bh), Offset(bx + bw / 2f, by - bh - bw * 0.45f), Offset(bx + bw * 1.1f, by - bh)), lg(lt(roof, 0.2f), dk(roof, 0.3f), bx, by - bh - bw * 0.45f, bx + bw, by - bh))
        rrect(bx + bw * 0.42f, by - bh * 0.5f, bw * 0.2f, bh * 0.5f, 1.5f, vg(Color(0xFF5A3A1A), Color(0xFF3A2412), by - bh * 0.5f, by))
        window(bx + bw * 0.12f, by - bh * 0.6f, bw * 0.16f, bh * 0.2f)
    }
    if (ownerColor != null) { ln(cx - s * 0.42f + s * 0.21f, groundY - s * 0.3f - s * 0.19f, cx - s * 0.42f + s * 0.21f, groundY - s * 0.3f - s * 0.6f, Color(0xFF6B4A2A), 2f); circ(cx - s * 0.21f, groundY - s * 0.9f, s * 0.08f, ownerColor) }
}

/** Mine mit Rohstoff-Akzent (Farbe = Spieler). */
fun DrawScope.mine(cx: Float, cy: Float, size: Float, ownerColor: Color?, resource: Resource? = null) {
    val s = size
    val groundY = cy + s * 0.5f
    shadow(cx, groundY, s * 0.85f, s * 0.24f, 0.35f)
    // Fels in zwei Facetten (Licht links, Schatten rechts)
    val rock = Path().apply { moveTo(cx - s * 0.72f, groundY); lineTo(cx - s * 0.5f, groundY - s * 0.62f); lineTo(cx - s * 0.1f, groundY - s * 0.85f); lineTo(cx + s * 0.32f, groundY - s * 0.72f); lineTo(cx + s * 0.66f, groundY - s * 0.36f); lineTo(cx + s * 0.72f, groundY); close() }
    drawPath(rock, lg(Color(0xFFA8A096), Color(0xFF5A5046), cx - s * 0.6f, groundY - s * 0.85f, cx + s * 0.6f, groundY))
    drawPath(Path().apply { moveTo(cx - s * 0.1f, groundY - s * 0.85f); lineTo(cx + s * 0.32f, groundY - s * 0.72f); lineTo(cx + s * 0.66f, groundY - s * 0.36f); lineTo(cx + s * 0.3f, groundY - s * 0.3f); close() }, Color(0x332A2E36))
    drawPath(rock, OUTLINE, style = Stroke(1f))
    ln(cx - s * 0.38f, groundY - s * 0.46f, cx - s * 0.16f, groundY - s * 0.2f, Color(0x4A000000), 1.3f)
    ln(cx + s * 0.16f, groundY - s * 0.56f, cx + s * 0.36f, groundY - s * 0.3f, Color(0x4A000000), 1.3f)
    ln(cx - s * 0.52f, groundY - s * 0.5f, cx - s * 0.44f, groundY - s * 0.58f, Color(0x3EFFFFFF), 1.2f)
    // Stolleneingang mit Doppel-Timbering
    val entrance = Path().apply { moveTo(cx - s * 0.22f, groundY); lineTo(cx - s * 0.22f, groundY - s * 0.3f); quadraticBezierTo(cx, groundY - s * 0.56f, cx + s * 0.22f, groundY - s * 0.3f); lineTo(cx + s * 0.22f, groundY); close() }
    drawPath(entrance, vg(Color(0xFF120C06), Color(0xFF000000), groundY - s * 0.56f, groundY))
    ln(cx - s * 0.27f, groundY - s * 0.33f, cx - s * 0.27f, groundY, Color(0xFF6B4A2A), s * 0.07f)
    ln(cx + s * 0.27f, groundY - s * 0.33f, cx + s * 0.27f, groundY, Color(0xFF6B4A2A), s * 0.07f)
    ln(cx - s * 0.29f, groundY - s * 0.33f, cx + s * 0.29f, groundY - s * 0.33f, Color(0xFF7A5530), s * 0.07f)
    ln(cx - s * 0.29f, groundY - s * 0.42f, cx + s * 0.29f, groundY - s * 0.42f, Color(0xFF5E3F20), s * 0.05f)
    // Rohstoff-Schimmer am Eingang
    val resColor = when (resource) {
        Resource.GOLD -> Gold; Resource.WOOD -> Color(0xFFB08A54); Resource.ORE -> Color(0xFFB8C0C8)
        Resource.CRYSTAL -> ManaBlue; Resource.GEMS -> Color(0xFFC85AD9); Resource.AETHER -> Color(0xFFB07AE8)
        else -> Color(0xFF9A8F80)
    }
    glow(cx, groundY - s * 0.2f, s * 0.3f, resColor, 0.45f)
    circ(cx, groundY - s * 0.2f, s * 0.05f, lt(resColor, 0.5f))
    // Lore mit Erz auf Schienen
    ln(cx - s * 0.12f, groundY - s * 0.02f, cx - s * 0.55f, groundY + s * 0.1f, Color(0xFF3A2E22), 2f)
    ln(cx + s * 0.12f, groundY - s * 0.02f, cx - s * 0.35f, groundY + s * 0.1f, Color(0xFF3A2E22), 2f)
    for (i in 1..3) ln(cx - s * 0.5f + i * s * 0.12f, groundY + s * 0.09f, cx - s * 0.48f + i * s * 0.12f, groundY + s * 0.01f, Color(0xFF6A5A46), 1.6f)
    rrect(cx - s * 0.14f, groundY - s * 0.14f, s * 0.24f, s * 0.12f, 1.5f, vg(Color(0xFF5A4A38), Color(0xFF2E241A), groundY - s * 0.14f, groundY - s * 0.02f))
    circ(cx - s * 0.08f, groundY - s * 0.01f, s * 0.035f, Color(0xFF3A2E22))
    circ(cx + s * 0.04f, groundY - s * 0.01f, s * 0.035f, Color(0xFF3A2E22))
    // Fahne mit Player-Farbe
    if (ownerColor != null) {
        ln(cx - s * 0.52f, groundY - s * 0.62f, cx - s * 0.52f, groundY - s * 1.24f, Color(0xFF6B4A2A), s * 0.05f)
        fp(path(Offset(cx - s * 0.52f, groundY - s * 1.24f), Offset(cx - s * 0.14f, groundY - s * 1.13f), Offset(cx - s * 0.52f, groundY - s * 1.02f)), lg(lt(ownerColor, 0.3f), dk(ownerColor, 0.3f), cx - s * 0.52f, groundY - s * 1.24f, cx - s * 0.14f, groundY - s * 1.02f))
        circ(cx - s * 0.52f, groundY - s * 1.26f, s * 0.045f, Gold)
    }
}

/** Ressourcenhaufen (v2: facettiert, metallisch, mit Funkeln). */
fun DrawScope.resourcePile(cx: Float, cy: Float, size: Float, resource: Resource?) {
    val s = size
    val groundY = cy + s * 0.5f
    shadow(cx, groundY, s * 0.62f, s * 0.19f, 0.3f)
    when (resource) {
        Resource.GOLD -> {
            for ((dx, dy) in listOf(-0.22f to 0.02f, 0.2f to 0.06f, 0f to -0.16f, -0.24f to -0.2f, 0.22f to -0.18f)) {
                val x = cx + dx * s
                val y = groundY + dy * s
                // Muenze: Ellipse mit Kante + Praegeglanz
                oval(x, y, s * 0.21f, s * 0.08f, GoldDark)
                oval(x, y - s * 0.02f, s * 0.2f, s * 0.075f, Gold)
                oval(x - s * 0.03f, y - s * 0.03f, s * 0.12f, s * 0.04f, GoldLight)
                circ(x + s * 0.05f, y - s * 0.05f, s * 0.02f, Color(0xAAFFFFFF))
            }
            glow(cx, groundY - s * 0.22f, s * 0.6f, Gold, 0.3f)
            ln(cx - s * 0.1f, groundY - s * 0.32f, cx + s * 0.02f, groundY - s * 0.24f, Color(0x88FFF2B0), 1.3f)
        }
        Resource.WOOD -> {
            // Stappel 3+2 mit Jahresring-Enden
            for (i in 0..2) {
                val y = groundY - s * 0.1f - i * s * 0.15f
                rrect(cx - s * 0.42f, y - s * 0.13f, s * 0.84f, s * 0.15f, s * 0.075f, lg(Color(0xFFB0854C), Color(0xFF6B4520), cx - s * 0.42f, y, cx + s * 0.42f, y))
                ln(cx - s * 0.38f, y - s * 0.05f, cx + s * 0.38f, y - s * 0.05f, Color(0x334A2E12), 1f)
            }
            for (dx in listOf(-0.18f, 0.14f)) {
                val x = cx + dx * s
                val y = groundY - s * 0.45f
                rrect(x - s * 0.2f, y - s * 0.12f, s * 0.42f, s * 0.14f, s * 0.07f, lg(Color(0xFFA87A44), Color(0xFF5E3E1C), x - s * 0.2f, y, x + s * 0.22f, y))
            }
            // Stirnseiten
            for ((dx, y) in listOf(-0.32f to -0.1f, 0.1f to -0.1f, -0.06f to -0.25f)) {
                val x = cx + dx * s + s * 0.3f
                circ(x, groundY + y * s, s * 0.075f, Color(0xFFD9B48C))
                circ(x, groundY + y * s, s * 0.04f, Color(0xFFB08A54))
                circ(x, groundY + y * s, s * 0.018f, Color(0xFF8A6A3A))
            }
        }
        Resource.ORE -> {
            // facettierte Brocken mit Funkeln
            for (t in listOf(Triple(-0.2f, -0.14f, 0.28f), Triple(0.24f, -0.1f, 0.24f), Triple(0.02f, -0.36f, 0.21f))) {
                val (dx, dy, r) = t
                val x = cx + dx * s
                val y = groundY + dy * s
                val rr = r * s
                fp(path(Offset(x - rr, y), Offset(x - rr * 0.6f, y - rr * 0.8f), Offset(x + rr * 0.3f, y - rr), Offset(x + rr, y - rr * 0.3f), Offset(x + rr * 0.8f, y + rr * 0.3f), Offset(x, y + rr * 0.35f)), lg(Color(0xFFC6CDD4), Color(0xFF5E666E), x - rr, y - rr, x + rr, y + rr))
                fp(path(Offset(x - rr * 0.6f, y - rr * 0.8f), Offset(x + rr * 0.3f, y - rr), Offset(x, y - rr * 0.3f), Offset(x - rr * 0.4f, y - rr * 0.25f)), Color(0xFFAEB6BE))
                ln(x + rr * 0.2f, y - rr * 0.55f, x + rr * 0.45f, y - rr * 0.2f, Color(0xEEF2F6FF), 1.4f)
            }
        }
        Resource.GEMS -> {
            for ((dx, c) in listOf(-0.3f to Blood, 0f to Tears, 0.3f to Color(0xFFC85AD9))) {
                val x = cx + dx * s
                val y = groundY - s * 0.2f
                glow(x, y, s * 0.32f, c, 0.45f)
                // facettierter Edelstein: Krone + Sparkle
                fp(path(Offset(x - s * 0.15f, y), Offset(x - s * 0.07f, y - s * 0.2f), Offset(x + s * 0.07f, y - s * 0.2f), Offset(x + s * 0.15f, y), Offset(x, y + s * 0.17f)), lg(lt(c, 0.5f), dk(c, 0.3f), x - s * 0.15f, y - s * 0.2f, x + s * 0.15f, y + s * 0.17f))
                fp(path(Offset(x - s * 0.07f, y - s * 0.2f), Offset(x + s * 0.07f, y - s * 0.2f), Offset(x, y)), lt(c, 0.3f))
                ln(x - s * 0.02f, y - s * 0.24f, x + s * 0.05f, y - s * 0.16f, Color(0xCCFFFFFF), 1.1f)
            }
        }
        Resource.CRYSTAL -> {
            for ((dx, h) in listOf(-0.28f to 0.38f, 0f to 0.58f, 0.28f to 0.32f)) {
                val x = cx + dx * s
                val y = groundY
                glow(x, y - h * s * 0.5f, s * 0.32f, ManaBlue, 0.45f)
                fp(path(Offset(x - s * 0.13f, y), Offset(x - s * 0.05f, y - h * s), Offset(x + s * 0.05f, y - h * s * 0.88f), Offset(x + s * 0.13f, y)), lg(lt(ManaBlue, 0.55f), dk(ManaBlue, 0.25f), x - s * 0.13f, y - h * s, x + s * 0.13f, y))
                ln(x - s * 0.05f, y - h * s * 0.85f, x - s * 0.02f, y - s * 0.05f, Color(0xCCFFFFFF), 1.3f)
            }
        }
        Resource.AETHER -> {
            for (tt in listOf(Triple(-0.2f, -0.12f, 0.2f), Triple(0.2f, -0.1f, 0.18f), Triple(0f, -0.3f, 0.17f))) {
                val (dx, dy, r) = tt
                val x = cx + dx * s
                val y = groundY + dy * s
                glow(x, y, r * s * 1.8f, Color(0xFFB08AE0), 0.5f)
                circ(x, y, r * s, Brush.radialGradient(listOf(Color(0xFFF4ECFF), Color(0xFFB07AE8), Color(0xFF5E2E9A)), center = Offset(x - r * s * 0.4f, y - r * s * 0.4f), radius = r * s * 1.2f))
                drawCircle(Color(0xFFD8B8F0), r * s * 1.35f, Offset(x, y), style = Stroke(1f))
            }
            glow(cx, groundY - s * 0.2f, s * 0.55f, Color(0xFFB07AE8), 0.3f)
        }
        else -> {}
    }
}

/** Schatztruhe. */
fun DrawScope.chest(cx: Float, cy: Float, size: Float) {
    val s = size
    val groundY = cy + s * 0.5f
    shadow(cx, groundY, s * 0.5f, s * 0.16f, 0.35f)
    val wood = lg(Color(0xFF9A6432), Color(0xFF5A3818), cx - s * 0.4f, groundY - s * 0.5f, cx + s * 0.4f, groundY)
    rrect(cx - s * 0.42f, groundY - s * 0.38f, s * 0.84f, s * 0.38f, 3f, wood)
    val lid = Path().apply { moveTo(cx - s * 0.42f, groundY - s * 0.38f); quadraticBezierTo(cx, groundY - s * 0.85f, cx + s * 0.42f, groundY - s * 0.38f); close() }
    drawPath(lid, lg(lt(Color(0xFF9A6432), 0.15f), dk(Color(0xFF9A6432), 0.3f), cx - s * 0.4f, groundY - s * 0.8f, cx + s * 0.4f, groundY - s * 0.38f))
    for (dx in listOf(-0.3f, 0f, 0.3f)) { ln(cx + dx * s, groundY - s * 0.38f, cx + dx * s, groundY, Gold, s * 0.05f); ln(cx + dx * s - s * 0.02f, groundY - s * 0.36f, cx + dx * s - s * 0.02f, groundY - s * 0.02f, Color(0x55FFFFFF), 1f) }
    for (dx in listOf(-0.3f, 0.3f)) drawPath(Path().apply { moveTo(cx + dx * s, groundY - s * 0.38f); quadraticBezierTo(cx + dx * s * 0.5f, groundY - s * 0.7f, cx, groundY - s * 0.74f) }, Gold, style = Stroke(s * 0.05f))
    // Schloss mit Schluesselloch
    rrect(cx - s * 0.09f, groundY - s * 0.46f, s * 0.18f, s * 0.17f, 2f, vg(GoldLight, GoldDark, groundY - s * 0.46f, groundY - s * 0.29f))
    drawRect(Color(0xFF2A1808), Offset(cx - s * 0.015f, groundY - s * 0.4f), Size(s * 0.03f, s * 0.06f))
    circ(cx, groundY - s * 0.38f, s * 0.02f, Color(0xFF2A1808))
    // Lichte Kante auf dem Deckel
    drawPath(Path().apply { moveTo(cx - s * 0.4f, groundY - s * 0.38f); quadraticBezierTo(cx, groundY - s * 0.83f, cx + s * 0.4f, groundY - s * 0.38f) }, Color(0x44FFF6D8), style = Stroke(1.3f))
    glow(cx, groundY - s * 0.3f, s * 0.55f, Gold, 0.25f)
}

/** Artefakt: schwebender Gegenstand mit Lichtaura. */
fun DrawScope.artifact(cx: Float, cy: Float, size: Float, seed: Int, phase: Float = 0f) {
    val s = size
    val groundY = cy + s * 0.5f
    val bob = sin(phase * 2.3f + seed) * s * 0.04f
    val y = groundY - s * 0.55f + bob
    shadow(cx, groundY, s * 0.35f, s * 0.12f, 0.25f)
    glow(cx, y, s * 0.9f, Color(0xFFFFE9A0), 0.3f)
    glow(cx, y, s * 0.5f, Color.White, 0.25f)
    val kind = ((seed % 4) + 4) % 4
    when (kind) {
        0 -> { // Schwert
            drawLine(Brush.linearGradient(listOf(SteelDark, SteelLight, SteelDark), start = Offset(cx, y - s * 0.4f), end = Offset(cx, y + s * 0.35f)), Offset(cx, y + s * 0.35f), Offset(cx, y - s * 0.4f), strokeWidth = s * 0.09f, cap = StrokeCap.Round)
            ln(cx, y + s * 0.1f, cx, y - s * 0.38f, Color(0xAAFFFFFF), 1.2f)
            ln(cx - s * 0.18f, y + s * 0.15f, cx + s * 0.18f, y + s * 0.15f, Gold, s * 0.07f)
            circ(cx, y + s * 0.4f, s * 0.06f, Gold)
        }
        1 -> { // Amulett
            drawArc(Gold, 200f, 140f, false, Offset(cx - s * 0.22f, y - s * 0.3f), Size(s * 0.44f, s * 0.44f), style = Stroke(s * 0.05f))
            circ(cx, y + s * 0.1f, s * 0.12f, Gold)
            circ(cx, y + s * 0.1f, s * 0.08f, if (seed % 2 == 0) Tears else Blood)
            glow(cx, y + s * 0.1f, s * 0.2f, if (seed % 2 == 0) Tears else Blood, 0.5f)
        }
        2 -> { // Ring
            drawCircle(Gold, s * 0.18f, Offset(cx, y + s * 0.05f), style = Stroke(s * 0.07f))
            circ(cx, y - s * 0.15f, s * 0.08f, Color(0xFFC85AD9)); glow(cx, y - s * 0.15f, s * 0.2f, Color(0xFFC85AD9), 0.5f)
        }
        else -> { // Buch
            rrect(cx - s * 0.28f, y - s * 0.3f, s * 0.56f, s * 0.6f, 3f, lg(Color(0xFF7A2A24), Color(0xFF3A0F0C), cx - s * 0.28f, y - s * 0.3f, cx + s * 0.28f, y + s * 0.3f))
            rrect(cx - s * 0.22f, y - s * 0.24f, s * 0.44f, s * 0.48f, 2f, vg(Color(0xFFF2E6C0), Color(0xFFD9C9A0), y - s * 0.24f, y + s * 0.24f))
            ln(cx, y - s * 0.24f, cx, y + s * 0.24f, Color(0xFF8A7A5A), 1.2f)
            drawIcon(GI.STAR, cx, y, s * 0.25f, GoldDark)
        }
    }
}

/** Wache / neutraler Wächter. */
fun DrawScope.guardFigure(cx: Float, cy: Float, size: Float, creatureId: String?, content: GameContent?) {
    creatureFigure(cx, cy - size * 0.05f, size * 0.95f, creatureId, content)
    // Wächter-Schildbrett
    val y = cy + size * 0.5f
    rrect(cx - size * 0.18f, y - size * 0.06f, size * 0.36f, size * 0.14f, 2f, vg(Blood, BloodDark, y - size * 0.06f, y + size * 0.08f))
    drawIcon(GI.SWORDS, cx, y + size * 0.01f, size * 0.09f, TextMain)
}

/** Bank, Schrein, Windmühle, Bergwerk (neutral). */
fun DrawScope.bankBuilding(cx: Float, cy: Float, size: Float) {
    val s = size; val groundY = cy + s * 0.5f
    shadow(cx, groundY, s * 0.75f, s * 0.2f, 0.35f)
    rrect(cx - s * 0.6f, groundY - s * 0.7f, s * 1.2f, s * 0.7f, 2f, lg(Color(0xFFE8E0CC), Color(0xFFB9AE94), cx - s * 0.6f, groundY - s * 0.7f, cx + s * 0.6f, groundY))
    for (i in 0..4) rrect(cx - s * 0.5f + i * s * 0.25f, groundY - s * 0.6f, s * 0.08f, s * 0.5f, 1f, vg(Color(0xFFF6F0E0), Color(0xFFC9BFA5), groundY - s * 0.6f, groundY - s * 0.1f))
    fp(path(Offset(cx - s * 0.7f, groundY - s * 0.7f), Offset(cx, groundY - s * 1.05f), Offset(cx + s * 0.7f, groundY - s * 0.7f)), vg(Color(0xFFD9D0B8), Color(0xFFA89E84), groundY - s * 1.05f, groundY - s * 0.7f))
    drawIcon(GI.GOLD, cx, groundY - s * 0.85f, s * 0.16f, GoldDark)
    rrect(cx - s * 0.6f, groundY - s * 0.1f, s * 1.2f, s * 0.1f, 1f, vg(Color(0xFFB9AE94), Color(0xFF8A8068), groundY - s * 0.1f, groundY))
}

fun DrawScope.shrine(cx: Float, cy: Float, size: Float, accent: Color) {
    val s = size; val groundY = cy + s * 0.5f
    shadow(cx, groundY, s * 0.5f, s * 0.16f, 0.3f)
    rrect(cx - s * 0.4f, groundY - s * 0.12f, s * 0.8f, s * 0.12f, 2f, vg(Color(0xFFD9D4C8), Color(0xFF9A9488), groundY - s * 0.12f, groundY))
    rrect(cx - s * 0.14f, groundY - s * 0.75f, s * 0.28f, s * 0.65f, 2f, lg(Color(0xFFE8E4DA), Color(0xFFA8A296), cx - s * 0.14f, groundY - s * 0.75f, cx + s * 0.14f, groundY))
    fp(path(Offset(cx - s * 0.2f, groundY - s * 0.75f), Offset(cx, groundY - s * 1.0f), Offset(cx + s * 0.2f, groundY - s * 0.75f)), vg(Color(0xFFF2EFE8), Color(0xFFB9B2A4), groundY - s * 1.0f, groundY - s * 0.75f))
    glow(cx, groundY - s * 1.05f, s * 0.35f, accent, 0.6f)
    circ(cx, groundY - s * 1.05f, s * 0.08f, Brush.radialGradient(listOf(Color.White, accent), center = Offset(cx - s * 0.03f, groundY - s * 1.08f), radius = s * 0.1f))
}

fun DrawScope.windmill(cx: Float, cy: Float, size: Float, phase: Float) {
    val s = size; val groundY = cy + s * 0.5f
    shadow(cx, groundY, s * 0.5f, s * 0.16f, 0.3f)
    val body = path(Offset(cx - s * 0.3f, groundY), Offset(cx - s * 0.2f, groundY - s * 0.8f), Offset(cx + s * 0.2f, groundY - s * 0.8f), Offset(cx + s * 0.3f, groundY))
    drawPath(body, lg(Color(0xFFEDE6D4), Color(0xFFB9AE94), cx - s * 0.3f, groundY - s * 0.8f, cx + s * 0.3f, groundY))
    fp(path(Offset(cx - s * 0.26f, groundY - s * 0.8f), Offset(cx, groundY - s * 1.1f), Offset(cx + s * 0.26f, groundY - s * 0.8f)), vg(Color(0xFFB3553A), Color(0xFF7A2E20), groundY - s * 1.1f, groundY - s * 0.8f))
    val hy = groundY - s * 0.75f
    rotate(phase * 360f, Offset(cx, hy)) {
        for (i in 0 until 4) {
            rotate(i * 90f, Offset(cx, hy)) {
                // Sparren + Tuch
                ln(cx, hy, cx, hy - s * 0.62f, Color(0xFF8A7A5A), 1.6f)
                fp(path(Offset(cx - s * 0.03f, hy - s * 0.58f), Offset(cx + s * 0.02f, hy - s * 0.62f), Offset(cx + s * 0.16f, hy - s * 0.2f), Offset(cx - s * 0.03f, hy - s * 0.18f)), vg(Color(0xFFF6F0E0), Color(0xFFBDB09A), hy - s * 0.62f, hy - s * 0.18f))
            }
        }
    }
    circ(cx, hy, s * 0.065f, Color(0xFF5A4A32))
    circ(cx - s * 0.015f, hy - s * 0.015f, s * 0.03f, Color(0xFF8A7A5A))
    // Fensterglanz
    window(cx - s * 0.06f, groundY - s * 0.6f, s * 0.1f, s * 0.12f)
}

/** Tränensee / Blutsee. */
fun DrawScope.tear(cx: Float, cy: Float, size: Float, tears: Boolean) {
    val s = size; val groundY = cy + s * 0.5f
    val c = if (tears) Tears else Blood
    oval(cx, groundY - s * 0.05f, s * 0.45f, s * 0.18f, if (tears) Color(0xFF2C6E7A) else Color(0xFF5A1A16))
    oval(cx, groundY - s * 0.08f, s * 0.38f, s * 0.14f, c.copy(alpha = 0.8f))
    glow(cx, groundY - s * 0.1f, s * 0.5f, c, 0.4f)
    val drop = Path().apply { moveTo(cx, groundY - s * 0.95f); cubicTo(cx + s * 0.25f, groundY - s * 0.55f, cx + s * 0.18f, groundY - s * 0.3f, cx, groundY - s * 0.3f); cubicTo(cx - s * 0.18f, groundY - s * 0.3f, cx - s * 0.25f, groundY - s * 0.55f, cx, groundY - s * 0.95f); close() }
    drawPath(drop, Brush.radialGradient(listOf(Color.White, lt(c, 0.4f), c), center = Offset(cx - s * 0.05f, groundY - s * 0.7f), radius = s * 0.45f))
    drawPath(drop, Color(0x33FFFFFF), style = Stroke(1.2f))
    circ(cx - s * 0.06f, groundY - s * 0.72f, s * 0.045f, Color.White)
    circ(cx + s * 0.05f, groundY - s * 0.5f, s * 0.028f, Color(0xB8FFFFFF))
    // Funkelstrahlen
    ln(cx - s * 0.2f, groundY - s * 0.85f, cx + s * 0.2f, groundY - s * 0.85f, Color(0x55FFFFFF), 1f)
    ln(cx, groundY - s * 1.05f, cx, groundY - s * 0.65f, Color(0x55FFFFFF), 1f)
}

/** Belagerungsmauer. */
fun DrawScope.siegeWall(cx: Float, cy: Float, size: Float) {
    val s = size; val groundY = cy + s * 0.5f
    shadow(cx, groundY, s * 0.7f, s * 0.18f, 0.35f)
    rrect(cx - s * 0.6f, groundY - s * 0.55f, s * 1.2f, s * 0.55f, 2f, lg(Color(0xFFA8A096), Color(0xFF6A625A), cx - s * 0.6f, groundY - s * 0.55f, cx + s * 0.6f, groundY))
    for (i in 0..5) rrect(cx - s * 0.6f + i * s * 0.22f, groundY - s * 0.65f, s * 0.1f, s * 0.12f, 1f, vg(Color(0xFFB9B2A8), Color(0xFF8A827A), groundY - s * 0.65f, groundY - s * 0.55f))
    for (r in 0 until 3) for (i in 0 until 3) ln(cx - s * 0.6f + (i + 1) * s * 0.3f + (if (r % 2 == 0) 0f else s * 0.15f), groundY - s * 0.55f + r * s * 0.18f, cx - s * 0.6f + (i + 1) * s * 0.3f + (if (r % 2 == 0) 0f else s * 0.15f), groundY - s * 0.55f + (r + 1) * s * 0.18f, Color(0x33666666), 1f)
    for (r in 0 until 3) ln(cx - s * 0.6f, groundY - s * 0.55f + (r + 1) * s * 0.18f, cx + s * 0.6f, groundY - s * 0.55f + (r + 1) * s * 0.18f, Color(0x33666666), 1f)
}

// ============================================================
//  Schlachtfeld
// ============================================================

private fun DrawScope.hexTop(cx: Float, cy: Float, size: Float, brush: Brush) = drawPath(hexPath(cx, cy, size), brush)

/** Wiesen-Hex mit feinem Licht-Saum. */
fun DrawScope.battleHex(cx: Float, cy: Float, size: Float, shade: Float, outline: Float) {
    val base = if (shade < 0f) dk(Color(0xFF7FBF52), -shade) else lt(Color(0xFF7FBF52), shade)
    hexTop(cx, cy, size, vg(lt(base, 0.12f), dk(base, 0.12f), cy - size, cy + size))
    // Grasstreifen
    ln(cx - size * 0.4f, cy + size * 0.1f, cx - size * 0.2f, cy + size * 0.05f, Color(0x223F8A2C), 1.5f)
    ln(cx + size * 0.1f, cy - size * 0.2f, cx + size * 0.35f, cy - size * 0.25f, Color(0x22B6E88A), 1.5f)
    if (outline > 0f) drawPath(hexPath(cx, cy, size - 1f), Color(0x99FFFFFF).copy(alpha = 0.6f * outline), style = Stroke(1.4f))
    drawPath(hexPath(cx, cy, size), Color(0x1AFFFFFF), style = Stroke(1f))
}

/** Markierung: erreichbar / Zone der Kontrolle. */
fun DrawScope.reachHex(cx: Float, cy: Float, size: Float, color: Color, alpha: Float) {
    drawPath(hexPath(cx, cy, size - 1.5f), color.copy(alpha = 0.22f * alpha))
    drawPath(hexPath(cx, cy, size - 2f), color.copy(alpha = 0.8f * alpha), style = Stroke(1.6f))
}

/** Ziel-Hex (Fadenkreuz). */
fun DrawScope.targetHex(cx: Float, cy: Float, size: Float, pulse: Float, color: Color = Blood) {
    drawPath(hexPath(cx, cy, size - 2f), color.copy(alpha = 0.3f + 0.2f * pulse))
    drawPath(hexPath(cx, cy, size - 2f), Color.White.copy(alpha = 0.9f), style = Stroke(2f))
    drawPath(hexPath(cx, cy, size - 5f), color, style = Stroke(1.5f))
    glow(cx, cy, size * 0.8f, color, 0.3f * pulse)
}

/** Aktive Einheit: goldener Bodenring. */
fun DrawScope.activeHex(cx: Float, cy: Float, size: Float, pulse: Float) {
    drawPath(hexPath(cx, cy, size - 2f), Gold.copy(alpha = 0.18f + 0.15f * pulse))
    drawPath(hexPath(cx, cy, size - 2.5f), Gold, style = Stroke(2.4f))
    drawPath(hexPath(cx, cy, size - 6f), GoldLight.copy(alpha = 0.5f + 0.3f * pulse), style = Stroke(1f))
}

/** Basis unter einer Einheit (Spielerfarbe). */
fun DrawScope.unitBase(cx: Float, cy: Float, size: Float, color: Color) {
    shadow(cx, cy + size * 0.42f, size * 0.4f, size * 0.13f, 0.35f)
    drawOval(color.copy(alpha = 0.25f), Offset(cx - size * 0.36f, cy + size * 0.33f), Size(size * 0.72f, size * 0.24f))
    drawOval(color, Offset(cx - size * 0.36f, cy + size * 0.33f), Size(size * 0.72f, size * 0.24f), style = Stroke(1.5f))
}

/** Pfeil zwischen Einheiten. */
fun DrawScope.attackArrow(x1: Float, y1: Float, x2: Float, y2: Float, t: Float) {
    val dx = x2 - x1; val dy = y2 - y1
    val len = kotlin.math.sqrt(dx * dx + dy * dy)
    val nx = -dy / len; val ny = dx / len
    val mx = (x1 + x2) / 2f - nx * len * 0.15f; val my = (y1 + y2) / 2f - ny * len * 0.15f
    val p = Path().apply { moveTo(x1, y1); quadraticBezierTo(mx, my, x2, y2) }
    drawPath(p, Blood.copy(alpha = 0.35f), style = Stroke(8f))
    drawPath(p, Blood, style = Stroke(3f))
    drawPath(p, Color.White.copy(alpha = 0.6f * t), style = Stroke(1.2f))
    val ang = Math.toDegrees(kotlin.math.atan2(y2 - my, x2 - mx).toFloat().toDouble()).toFloat()
    rotate(ang, Offset(x2, y2)) { fp(path(Offset(x2 - 14f, y2 - 8f), Offset(x2 + 2f, y2), Offset(x2 - 14f, y2 + 8f)), Blood) }
}

/** Zuschlags-Popup. */
fun DrawScope.floatingText(textMeasurer: TextMeasurer, text: String, x: Float, y: Float, color: Color, alpha: Float, sizeSp: Float = 16f) {
    val layout = textMeasurer.measure(text, TextStyle(color = color, fontSize = sizeSp.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif))
    drawText(layout, topLeft = Offset(x - layout.size.width / 2f, y - layout.size.height), color = Color.Black.copy(alpha = 0.6f * alpha), drawStyle = Stroke(3f))
    drawText(layout, topLeft = Offset(x - layout.size.width / 2f, y - layout.size.height), color = Color(color.red, color.green, color.blue, alpha))
}

// ============================================================
//  Hintergründe
// ============================================================

private fun DrawScope.ridge(w: Float, h: Float, yc: Float, c: Color, amp: Float, seed: Int) {
    val r2 = java.util.Random(seed.toLong()); val p = Path(); p.moveTo(0f, h)
    var x = 0f; p.lineTo(0f, h * yc)
    while (x < w) { val step = w * (0.05f + r2.nextFloat() * 0.08f); p.lineTo(x + step / 2f, h * (yc - amp * (0.5f + r2.nextFloat()))); p.lineTo(x + step, h * (yc - amp * 0.2f * r2.nextFloat())); x += step }
    p.lineTo(w, h); p.close(); drawPath(p, vg(c, dk(c, 0.4f), h * (yc - amp), h))
}

/** Menü-Hintergrund: Dämmerungspanorama. */
fun DrawScope.menuBackdrop(width: Float, height: Float, time: Float, ember: Boolean = true) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF0E1A2E), Color(0xFF2A3E63), Color(0xFF6B5A7A), Color(0xFFD08A5A)), startY = 0f, endY = height * 0.7f))
    // Sterne
    val rnd = java.util.Random(42L)
    repeat(70) { val x = rnd.nextFloat() * width; val y = rnd.nextFloat() * height * 0.45f; val a = 0.3f + 0.7f * (0.5f + 0.5f * sin(time * 1.5f + it)).toFloat(); circ(x, y, if (it % 7 == 0) 1.6f else 0.9f, Color(1f, 1f, 1f, a * (1f - y / (height * 0.5f)))) }
    // Sonne am Horizont
    val sunX = width * 0.68f; val sunY = height * 0.6f
    glow(sunX, sunY, height * 0.35f, Color(0xFFFFB060), 0.55f)
    glow(sunX, sunY, height * 0.18f, Color(0xFFFFE0A0), 0.7f)
    // Ferngebirge
    ridge(width, height, 0.58f, Color(0xFF3E4A6E), 0.07f, 3)
    ridge(width, height, 0.63f, Color(0xFF2E3752), 0.09f, 7)
    ridge(width, height, 0.69f, Color(0xFF1F263A), 0.08f, 11)
    // Burg-Silhouette
    val bx = width * 0.78f; val by = height * 0.72f; val bs = height * 0.11f
    val sil = Color(0xFF141824)
    rrect(bx - bs * 1.6f, by - bs * 0.9f, bs * 3.2f, bs * 0.9f, 2f, vg(sil, sil, by, by))
    for (tx in listOf(-1.6f, -0.4f, 0.8f)) { rrect(bx + tx * bs, by - bs * 1.6f, bs * 0.7f, bs * 1.6f, 2f, vg(sil, sil, by, by)); for (i in 0..2) rrect(bx + tx * bs + i * bs * 0.25f, by - bs * 1.75f, bs * 0.12f, bs * 0.16f, 1f, vg(sil, sil, by, by)) }
    fp(path(Offset(bx + bs * 0.55f, by - bs * 1.6f), Offset(bx + bs * 1.15f, by - bs * 2.3f), Offset(bx + bs * 1.75f, by - bs * 1.6f)), vg(sil, sil, by, by))
    for (tx in listOf(-1.25f, -0.05f)) { ln(bx + tx * bs, by - bs * 1.75f, bx + tx * bs, by - bs * 2.3f, sil, 2f); fp(path(Offset(bx + tx * bs, by - bs * 2.3f), Offset(bx + tx * bs + bs * 0.5f, by - bs * 2.15f), Offset(bx + tx * bs, by - bs * 2.0f)), Blood) }
    // Drache
    val dx = width * (0.18f + 0.04f * sin(time * 0.3f)); val dy = height * (0.22f + 0.02f * cos(time * 0.5f)); val ds = height * 0.035f
    val flap = sin(time * 3f)
    for (sgn in listOf(-1f, 1f)) {
        val w = Path().apply { moveTo(dx, dy); quadraticBezierTo(dx + sgn * ds * 1.5f, dy - ds * (1.5f + flap * 0.8f), dx + sgn * ds * 3.2f, dy - ds * (0.6f + flap * 1.2f)); quadraticBezierTo(dx + sgn * ds * 2.0f, dy - ds * 0.1f, dx + sgn * ds * 0.6f, dy + ds * 0.3f); close() }
        drawPath(w, if (sgn < 0) Color(0xFF1C2030) else Color(0xFF262B3E))
    }
    oval(dx, dy, ds * 1.1f, ds * 0.35f, Color(0xFF1C2030)); oval(dx + ds * 1.1f, dy - ds * 0.15f, ds * 0.4f, ds * 0.22f, Color(0xFF1C2030))
    drawPath(Path().apply { moveTo(dx - ds * 1.0f, dy); quadraticBezierTo(dx - ds * 2.0f, dy + ds * 0.3f, dx - ds * 2.6f, dy - ds * 0.4f) }, Color(0xFF1C2030), style = Stroke(ds * 0.25f, cap = StrokeCap.Round))
    circ(dx + ds * 1.25f, dy - ds * 0.2f, ds * 0.06f, Color(0xFFFFB02A))
    // Boden
    drawRect(Brush.verticalGradient(listOf(Color(0xFF1F1A22), Color(0xFF0A0D12)), startY = height * 0.72f, endY = height))
    // Glutpartikel
    if (ember) {
        val r3 = java.util.Random(7L)
        repeat(28) { val px = (r3.nextFloat() * width + sin(time * 0.7f + it) * 20f); val py = height * (0.35f + 0.65f * ((r3.nextFloat() + time * 0.03f * (0.5f + r3.nextFloat())) % 1f)); val a = (0.4f + 0.6f * sin(time * 2f + it * 1.3f)).coerceIn(0f, 1f); glow(px, py, 4f + (it % 3) * 2f, Color(0xFFFF9A3A), 0.6f * a); circ(px, py, 1.5f, Color(1f, 0.8f, 0.5f, a)) }
    }
    // Vignette
    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0xB0000000)), center = Offset(width / 2f, height / 2f), radius = maxOf(width, height) * 0.75f))
}

/** Held-Portrait: Brustbild in Fraktionsfarben. */
fun DrawScope.heroPortrait(width: Float, height: Float, factionId: String?, heroClass: String?, seed: Int) {
    val pal = factionPalette(factionId)
    drawRect(Brush.verticalGradient(listOf(dk(pal.dark, 0.2f), BgDeep), startY = 0f, endY = height))
    glow(width * 0.5f, height * 0.35f, width * 0.5f, pal.secondary.copy(alpha = 0.35f), 0.6f)
    val cx = width / 2f; val s = width * 0.9f
    val faceY = height * 0.42f
    // Schultern
    val sh = Path().apply { moveTo(cx - s * 0.6f, height); quadraticBezierTo(cx - s * 0.55f, height * 0.7f, cx - s * 0.15f, height * 0.62f); lineTo(cx + s * 0.15f, height * 0.62f); quadraticBezierTo(cx + s * 0.55f, height * 0.7f, cx + s * 0.6f, height); close() }
    drawPath(sh, lg(lt(pal.primary, 0.2f), dk(pal.primary, 0.4f), cx - s * 0.5f, height * 0.6f, cx + s * 0.5f, height))
    ln(cx - s * 0.3f, height * 0.72f, cx + s * 0.3f, height * 0.72f, pal.accent, s * 0.04f)
    circ(cx - s * 0.4f, height * 0.72f, s * 0.12f, Brush.radialGradient(listOf(lt(pal.secondary, 0.3f), dk(pal.secondary, 0.3f)), center = Offset(cx - s * 0.45f, height * 0.68f), radius = s * 0.2f))
    circ(cx + s * 0.4f, height * 0.72f, s * 0.12f, Brush.radialGradient(listOf(lt(pal.secondary, 0.15f), dk(pal.secondary, 0.45f)), center = Offset(cx + s * 0.35f, height * 0.68f), radius = s * 0.2f))
    // Hals + Kopf
    rrect(cx - s * 0.08f, faceY + s * 0.2f, s * 0.16f, s * 0.2f, s * 0.05f, vg(Color(0xFFC99A70), Color(0xFFA87850), faceY + s * 0.2f, faceY + s * 0.4f))
    val isMage = heroClass?.contains("mage") == true || heroClass?.contains("magus") == true || heroClass?.contains("zauber") == true
    val skull = heroClass?.contains("necro") == true || heroClass?.contains("todes") == true
    val headT = if (skull) Head.SKULL else if (isMage) Head.HOOD else Head.HELMET
    // Gesicht
    if (!skull) {
        circ(cx, faceY, s * 0.19f, Brush.radialGradient(listOf(Color(0xFFF0C9A0), Color(0xFFC99A70)), center = Offset(cx - s * 0.06f, faceY - s * 0.08f), radius = s * 0.3f))
        if (!isMage) circ(cx, faceY - s * 0.1f, s * 0.17f, Color(if (seed % 3 == 0) 0xFF3A2412 else if (seed % 3 == 1) 0xFF8A5A2A else 0xFFE8DCC0))
        circ(cx - s * 0.07f, faceY + s * 0.02f, s * 0.025f, Color(0xFF2A1A10)); circ(cx + s * 0.07f, faceY + s * 0.02f, s * 0.025f, Color(0xFF2A1A10))
        ln(cx - s * 0.05f, faceY + s * 0.1f, cx + s * 0.05f, faceY + s * 0.1f, Color(0xFF8A5A4A), s * 0.025f)
    }
    head(cx, faceY, s * 1.9f, headT, pal)
}

@Composable
fun HeroPortrait(factionId: String?, heroClass: String?, seed: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) { heroPortrait(size.width, size.height, factionId, heroClass, seed) }
}

/** Icon-Hintergrund für Katalogzellen. */
fun DrawScope.iconBackground() {
    drawRect(Brush.radialGradient(listOf(BgPanelLight, BgDeep), center = Offset(size.width * 0.5f, size.height * 0.4f), radius = size.width * 0.8f))
    drawRect(Brush.verticalGradient(listOf(Color(0x14FFFFFF), Color.Transparent), startY = 0f, endY = size.height * 0.5f))
}

/** Menü-Panorama als Composable (animiert). */
@Composable
fun MenuBackdrop(modifier: Modifier = Modifier) {
    val time = androidx.compose.animation.core.rememberInfiniteTransition(label = "mb").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(12000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ), label = "mbt"
    )
    androidx.compose.foundation.Canvas(modifier) {
        menuBackdrop(size.width, size.height, time.value * 20f)
    }
}
