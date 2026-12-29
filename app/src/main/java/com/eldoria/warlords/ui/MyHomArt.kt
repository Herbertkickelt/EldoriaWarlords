package com.eldoria.warlords.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin


/** CSS-rgba-aehnlicher Helfer: rgba(6, 10, 12, 0.34f) – wie im My-hom-Original. */
fun rgba(r: Int, g: Int, b: Int, a: Float): Color =
    Color(red = r / 255f, green = g / 255f, blue = b / 255f, alpha = a)

// ============================================================
//  My-hom-Grafikport (1:1 aus worldRenderer.ts, Web-Fassung)
//  Oelgemaelde-Optik: dunkle Palette, Chiaroscuro, Grain.
//  Alle Koordinaten in Welt-Pixeln (HEX_SIZE = 46 Basis).
// ============================================================

object MyHom {
    const val TILT = 0.72f
    const val SQRT3 = 1.7320508f

    // Basis-Palette (topLight, topShade, cliffSide) – dunkles Fantasy-Oelgemaelde
    val TERRAIN: Map<String, Triple<Long, Long, Long>> = mapOf(
        "grass" to Triple(0xFF465F35, 0xFF3B522C, 0xFF2A3D1F),
        "forest" to Triple(0xFF2F4729, 0xFF253920, 0xFF1B2B18),
        "hills" to Triple(0xFF686144, 0xFF554F37, 0xFF3F3A29),
        "mountain" to Triple(0xFF666B72, 0xFF4C5159, 0xFF31363D),
        "water" to Triple(0xFF1B4861, 0xFF13354A, 0xFF0C2333),
        "swamp" to Triple(0xFF3D4A36, 0xFF303B2A, 0xFF21291D),
        "sand" to Triple(0xFF7A6144, 0xFF634D34, 0xFF473623),
        "snow" to Triple(0xFF9EAEB8, 0xFF8394A1, 0xFF5A6A78),
        "ruins" to Triple(0xFF55585C, 0xFF44464A, 0xFF2E3033)
    )

    fun terrainTop(id: String): Color = Color(TERRAIN[id]?.first ?: 0xFF465F35)
    fun terrainTopShade(id: String): Color = Color(TERRAIN[id]?.second ?: 0xFF3B522C)
    fun terrainSide(id: String): Color = Color(TERRAIN[id]?.third ?: 0xFF2A3D1F)

    fun resourceColor(res: String?): Color = when (res) {
        "WOOD" -> Color(0xFFB9834C)
        "ORE" -> Color(0xFFA4B5C9)
        "CRYSTAL" -> Color(0xFFC483FF)
        "GEMS" -> Color(0xFF49E0B5)
        "AETHER" -> Color(0xFF64D8FF)
        else -> Color(0xFFF0C45C)   // GOLD + Fallback
    }

    /** Nebel-Prisma-Farben (unerkundet). */
    val FOG_TOP1 = Color(0xFF141A24)
    val FOG_TOP2 = Color(0xFF0E131B)
    val FOG_SIDE = Color(0xFF0A0E14)

    // Grain-Overlay (160x160 Noise, einmalig gebaut)
    @Volatile
    private var grain: ImageBitmap? = null
    @Volatile
    private var grainPaint: android.graphics.Paint? = null

    fun grainOverlay(scope: DrawScope) {
        if (grain == null) {
            val bmp = ImageBitmap(160, 160)
            val c = androidx.compose.ui.graphics.Canvas(bmp)
            val rnd = java.util.Random(1234567L)
            val paint = androidx.compose.ui.graphics.Paint().apply { strokeWidth = 0f }
            repeat(650) {
                val x = rnd.nextFloat() * 160f
                val y = rnd.nextFloat() * 160f
                val len = 4f + rnd.nextFloat() * 14f
                val ang = (rnd.nextFloat() - 0.5f) * 0.7f - 0.35f
                paint.color = if (rnd.nextBoolean()) {
                    Color(1f, 0.94f, 0.82f, 0.015f + rnd.nextFloat() * 0.025f)
                } else {
                    Color(0.02f, 0.03f, 0.055f, 0.02f + rnd.nextFloat() * 0.03f)
                }
                paint.strokeWidth = 1f + rnd.nextFloat() * 2f
                c.drawLine(Offset(x, y), Offset(x + cos(ang) * len, y + sin(ang) * len), paint)
            }
            grain = bmp
            grainPaint = android.graphics.Paint().apply {
                shader = android.graphics.BitmapShader(
                    bmp.asAndroidBitmap(),
                    android.graphics.Shader.TileMode.REPEAT,
                    android.graphics.Shader.TileMode.REPEAT
                )
            }
        }
        val p = grainPaint ?: return
        scope.drawIntoCanvas { c ->
            c.nativeCanvas.drawRect(
                0f, 0f, scope.size.width, scope.size.height, p
            )
        }
    }

    fun jitter(c: Color, delta: Int): Color {
        val f = delta / 255f
        return if (f >= 0f) androidx.compose.ui.graphics.lerp(c, Color.White, f)
        else androidx.compose.ui.graphics.lerp(c, Color.Black, -f)
    }

    /** Kachel-Variante (0..1) aus Index – deterministisch, wie tile.variant im Original. */
    fun variantOf(idx: Int): Float {
        val v = ((idx * 2654435761L) ushr 24) and 0xFFL
        return (v / 255.0).toFloat()
    }
}

// ---------- Hex-Geometrie mit Tilt ----------

fun mhCenter(x: Int, y: Int, r: Float = HEX_SIZE, tilt: Float = MyHom.TILT): Offset {
    val w = r * MyHom.SQRT3
    val offset = if (y and 1 == 1) w * 0.5f else 0f
    return Offset(x * w + offset + w * 0.5f, (y * r * 1.5f + r) * tilt)
}

fun mhVertices(cx: Float, cy: Float, r: Float = HEX_SIZE, tilt: Float = MyHom.TILT): Array<Offset> =
    Array(6) { i ->
        val a = Math.toRadians((60.0 * i - 30.0))
        Offset(cx + cos(a).toFloat() * r, cy + sin(a).toFloat() * r * tilt)
    }

fun mhPoly(pts: Array<Offset>): Path {
    val p = Path()
    p.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) p.lineTo(pts[i].x, pts[i].y)
    p.close()
    return p
}

// ---------- Hex-Prisma (3 Wand-Facetten + NW-Licht, AO-Bevel) ----------

fun DrawScope.mhPrism(
    cx: Float, cy: Float, elevPx: Float,
    topLight: Color, topShade: Color, side: Color, isWater: Boolean
) {
    val topY = cy - elevPx
    val top = mhVertices(cx, topY, HEX_SIZE + 0.7f)
    val sideDepth = if (isWater) 2f else maxOf(7f, elevPx + 8f)
    val bot = Array(6) { i -> Offset(top[i].x, top[i].y + sideDepth) }

    if (!isWater) {
        val walls = arrayOf(
            Triple(0, 1, MyHom.jitter(side, -8)),
            Triple(1, 2, side),
            Triple(2, 3, MyHom.jitter(side, 12))
        )
        for ((i, j, col) in walls) {
            val p = Path()
            p.moveTo(top[i].x, top[i].y)
            p.lineTo(top[j].x, top[j].y)
            p.lineTo(bot[j].x, bot[j].y)
            p.lineTo(bot[i].x, bot[i].y)
            p.close()
            drawPath(p, col)
        }
    }

    // Deckflaeche: warmes NW-Licht -> kuehler SE-Schatten
    drawPath(
        mhPoly(top),
        Brush.linearGradient(
            listOf(topLight, topShade),
            start = Offset(cx - HEX_SIZE, topY - HEX_SIZE * MyHom.TILT),
            end = Offset(cx + HEX_SIZE, topY + HEX_SIZE * MyHom.TILT)
        )
    )
    // AO-Bevel
    drawPath(
        mhPoly(top),
        if (isWater) rgba(130, 210, 240, 0.08f) else rgba(10, 14, 18, 0.22f),
        style = Stroke(1.2f)
    )
    // NW-Rimlight (Ecken 3-4-5)
    if (!isWater) {
        val p = Path()
        p.moveTo(top[3].x, top[3].y)
        p.lineTo(top[4].x, top[4].y)
        p.lineTo(top[5].x, top[5].y)
        drawPath(p, rgba(255, 238, 198, 0.14f), style = Stroke(1.4f))
    }
}

// ---------- Baeume ----------

fun DrawScope.mhTree(x: Float, y: Float, scale: Float, pine: Boolean, snow: Boolean) {
    val s = scale
    // Bodenschatten
    drawOval(
        rgba(6, 10, 12, 0.34f),
        Offset(x + 3 * s - 10 * s, y + 2 * s - 4.5f * s),
        Size(20 * s, 9 * s)
    )
    // Stamm
    drawRect(Color(0xFF3B2919), Offset(x - 1.8f * s, y - 8 * s), Size(3.6f * s, 9 * s))

    if (pine) {
        val cDark = if (snow) Color(0xFF2A4149) else Color(0xFF1B3120)
        val cMid = if (snow) Color(0xFF496873) else Color(0xFF2C4D2E)
        val cLit = if (snow) Color(0xFFC4D8E2) else Color(0xFF4A7340)
        for (layer in 0 until 3) {
            val ly = y - 7 * s - layer * 7.5f * s
            val lw = (11 - layer * 2.5f) * s
            val topY = ly - 10 * s
            // linke belichtete Facette
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(x, topY); lineTo(x, ly); lineTo(x - lw, ly); close()
                },
                cLit.copy(alpha = if (snow) 0.65f else 0.45f)
            )
            // volle Ebene
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(x, topY); lineTo(lw + x, ly); lineTo(x - lw, ly); close()
                },
                if (layer == 1) cMid else cDark
            )
        }
    } else {
        // Eiche: drei Kanopy-Blobs
        drawCircle(Color(0xFF20361C), 8.5f * s, Offset(x + 3 * s, y - 13 * s))
        drawCircle(Color(0xFF335429), 9f * s, Offset(x - 2 * s, y - 16 * s))
        drawCircle(Color(0xFF587F3D), 5.5f * s, Offset(x - 4.5f * s, y - 19 * s))
    }
}

// ---------- Berge ----------

fun DrawScope.mhMountain(x: Float, y: Float, variant: Float) {
    // breiter Bodenschatten
    drawOval(rgba(6, 10, 14, 0.36f), Offset(x - 29f, y - 5f), Size(68f, 26f))
    val peaks = if (variant > 0.5f) {
        listOf(Triple(-16f, 4f, 36f to 22f), Triple(14f, 6f, 30f to 18f), Triple(-1f, 9f, 48f to 26f))
    } else {
        listOf(Triple(15f, 3f, 34f to 20f), Triple(-14f, 7f, 31f to 19f), Triple(1f, 10f, 46f to 25f))
    }
    for ((ox, oy, hw) in peaks) {
        val (h, w) = hw
        val apex = Offset(x + ox, y + oy - h)
        // linke besonnte Flanke
        drawPath(
            androidx.compose.ui.graphics.Path().apply {
                moveTo(apex.x, apex.y)
                lineTo(x + ox - w, y + oy)
                lineTo(x + ox + 2, y + oy + 2)
                close()
            },
            Color(0xFF7B848E)
        )
        // rechte Schattenflanke
        drawPath(
            androidx.compose.ui.graphics.Path().apply {
                moveTo(apex.x, apex.y)
                lineTo(x + ox + w, y + oy)
                lineTo(x + ox + 2, y + oy + 2)
                close()
            },
            Color(0xFF4C525A)
        )
        // Schneekappe
        if (h > 40f) {
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(apex.x, apex.y)
                    lineTo(apex.x + w * 0.42f, apex.y + h * 0.36f)
                    lineTo(apex.x - w * 0.42f, apex.y + h * 0.36f)
                    close()
                },
                Brush.verticalGradient(listOf(Color(0xFFE8EEF2), Color(0xFFB9C6D0)), startY = apex.y, endY = apex.y + h * 0.36f)
            )
        }
    }
}

// ---------- Terrain-Details ----------

fun DrawScope.mhTerrainDetail(
    cx: Float, topY: Float, terrainId: String, v: Float, time: Float
) {
    when (terrainId) {
        "water" -> {
            val wave = sin(time * 1.8f + cx * 0.9f + topY * 0.7f)
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - 14f + wave * 3, topY - 4f)
                    quadraticBezierTo(cx + wave * 2, topY - 7f, cx + 12f + wave * 3, topY - 4f)
                    moveTo(cx - 9f - wave * 2, topY + 9f)
                    quadraticBezierTo(cx + 2f - wave * 2, topY + 6f, cx + 15f - wave * 2, topY + 9f)
                },
                rgba(175, 230, 250, 0.14f + wave * 0.06f),
                style = Stroke(1.25f)
            )
        }
        "grass" -> {
            val ox = (v - 0.5f) * 20f
            val oy = ((v * 7f) % 1f - 0.5f) * 14f
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx + ox - 3f, topY + oy); lineTo(cx + ox - 5f, topY + oy - 4f)
                    moveTo(cx + ox, topY + oy); lineTo(cx + ox + 1f, topY + oy - 5f)
                    moveTo(cx + ox + 3f, topY + oy); lineTo(cx + ox + 6f, topY + oy - 3f)
                },
                rgba(130, 168, 86, 0.38f),
                style = Stroke(1.1f)
            )
            if (v > 0.6f) {
                val fc = if (v > 0.8f) rgba(245, 224, 130, 0.65f) else rgba(235, 240, 245, 0.55f)
                drawCircle(fc, 1.5f, Offset(cx - ox * 0.7f, topY - oy * 0.5f))
                drawCircle(fc, 1.2f, Offset(cx - ox * 0.7f + 5, topY - oy * 0.5f + 3))
            }
        }
        "hills" -> {
            drawOval(rgba(220, 200, 150, 0.14f), Offset(cx - 24f, topY - 11f), Size(36f, 18f))
            drawOval(rgba(20, 18, 12, 0.18f), Offset(cx - 8f, topY - 1f), Size(32f, 14f))
        }
        "swamp" -> {
            drawOval(
                rgba(26, 48, 42, 0.55f),
                Offset(cx + (v - 0.5f) * 14f - 14f, topY - 3f),
                Size(28f, 12f)
            )
            val sway = sin(time * 1.4f + cx) * 1.5f
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - 10f, topY + 5f); lineTo(cx - 11f + sway, topY - 5f)
                    moveTo(cx - 6f, topY + 7f); lineTo(cx - 5f + sway, topY - 3f)
                },
                rgba(130, 145, 85, 0.75f),
                style = Stroke(1.2f)
            )
        }
        "sand" -> {
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - 18f, topY - 4f); quadraticBezierTo(cx, topY - 10f, cx + 18f, topY - 2f)
                    moveTo(cx - 14f, topY + 9f); quadraticBezierTo(cx + 2f, topY + 4f, cx + 16f, topY + 11f)
                },
                rgba(215, 175, 120, 0.22f),
                style = Stroke(1.5f)
            )
        }
        "snow" -> {
            val spark = 0.3f + kotlin.math.abs(sin(time * 1.3f + cx * 2f + topY)) * 0.5f
            drawCircle(
                rgba(255, 255, 255, spark),
                1.6f,
                Offset(cx + (v - 0.5f) * 26f, topY + ((v * 5f) % 1f - 0.5f) * 14f)
            )
        }
    }
}

// ---------- Strassen ----------

fun DrawScope.mhRoadSegment(x1: Float, y1: Float, x2: Float, y2: Float) {
    val cap = androidx.compose.ui.graphics.StrokeCap.Round
    drawLine(rgba(38, 29, 20, 0.78f), Offset(x1, y1), Offset(x2, y2), strokeWidth = 14f, cap = cap)
    drawLine(Color(0xFF9A8464), Offset(x1, y1), Offset(x2, y2), strokeWidth = 9.5f, cap = cap)
    drawLine(
        rgba(235, 216, 178, 0.45f), Offset(x1, y1), Offset(x2, y2), strokeWidth = 5f, cap = cap,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
    )
}

// ---------- Wehendes Banner ----------

fun DrawScope.mhBanner(x: Float, y: Float, color: Color, time: Float) {
    val wave = sin(time * 4f + x * 0.05f) * 2.2f
    drawLine(Color(0xFF2B2116), Offset(x, y), Offset(x, y - 22f), strokeWidth = 2f)
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(x, y - 22f)
        quadraticBezierTo(x + 8f, y - 20f + wave, x + 15f, y - 17f - wave * 0.5f)
        lineTo(x + 11f, y - 13f)
        lineTo(x + 15f, y - 9f + wave * 0.4f)
        quadraticBezierTo(x + 8f, y - 12f, x, y - 11f)
        close()
    }
    drawPath(p, color)
    drawPath(p, rgba(248, 224, 152, 0.7f), style = Stroke(0.8f))
}

// ---------- Held-Medaillon (Token) ----------

fun DrawScope.mhHeroToken(
    px: Float, py: Float, isSelected: Boolean, ownerColor: Color,
    level: Int, time: Float,
    textMeasurer: androidx.compose.ui.text.TextMeasurer? = null,
    levelSp: TextUnit = 10.sp,
    portrait: ImageBitmap? = null,
    content: DrawScope.() -> Unit
) {
    val bob = sin(time * 2.6f) * 1.8f
    if (isSelected) {
        val rPulse = 24f + sin(time * 4.5f) * 3f
        drawOval(
            rgba(245, 209, 118, 0.9f),
            Offset(px - rPulse, py + 4f - rPulse * MyHom.TILT),
            Size(rPulse * 2f, rPulse * 2f * MyHom.TILT),
            style = Stroke(2.4f)
        )
    }
    // Bodenschatten
    drawOval(rgba(4, 7, 10, 0.5f), Offset(px - 18f, py - 4f), Size(36f, 16f))
    // Banner hinter dem Helden
    mhBanner(px - 15f, py - 8f + bob, ownerColor, time)
    // Medaillon-Ring
    val r = 19f
    val my = py - 18f + bob
    drawCircle(if (isSelected) Color(0xFFE8C26B) else ownerColor, r + 2f, Offset(px, my))
    // Inhalt: Portrait-Bitmap (My-hom) oder prozeduraler Held, auf Kreis geclippt
    clipCircle(px, my, r) {
        if (portrait != null) {
            drawImage(
                portrait,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(portrait.width, portrait.height),
                dstOffset = IntOffset((px - r).toInt(), (my - r).toInt()),
                dstSize = IntSize((r * 2f).toInt(), (r * 2f).toInt())
            )
        } else {
            content()
        }
    }
    // Level-Badge
    drawCircle(Color(0xFF0D131C), 8.5f, Offset(px + 14f, my + 12f))
    drawCircle(Color(0xFFE5BD66), 8.5f, Offset(px + 14f, my + 12f), style = Stroke(1.2f))
    if (textMeasurer != null) {
        val layout = textMeasurer.measure(
            level.toString(),
            TextStyle(color = Color(0xFFFAE7B6), fontWeight = FontWeight.Bold, fontSize = levelSp, fontFamily = FontFamily.SansSerif)
        )
        drawText(layout, topLeft = Offset(px + 14f - layout.size.width / 2f, my + 12f - layout.size.height / 2f))
    }
}

private fun DrawScope.clipCircle(cx: Float, cy: Float, r: Float, block: DrawScope.() -> Unit) {
    drawContext.canvas.save()
    val path = android.graphics.Path().apply { addCircle(cx, cy, r, android.graphics.Path.Direction.CW) }
    drawContext.canvas.nativeCanvas.clipPath(path)
    try {
        block()
    } finally {
        drawContext.canvas.restore()
    }
}

// ---------- Nebelbank (Explorationsfrontier) ----------

fun DrawScope.mhFogBank(cx: Float, cy: Float, time: Float, x: Int, y: Int) {
    val drift = sin(time * 0.4f + x * 0.8f + y * 0.5f) * 6f
    drawCircle(
        Brush.radialGradient(
            listOf(rgba(18, 25, 36, 0.88f), rgba(18, 25, 36, 0f)),
            center = Offset(cx + drift, cy),
            radius = HEX_SIZE * 1.45f
        ),
        HEX_SIZE * 1.45f,
        Offset(cx + drift, cy)
    )
}


// ---------- Fraktions-Stile (Stadt-Silhouette + Akzent) ----------

/** (dunkler Stil?, Akzentfarbe) je Fraktion – Silhouetten exakt My-hom. */
fun mhTownStyle(factionId: String?): Pair<Boolean, Color> = when (factionId) {
    "sonnenbund" -> false to Color(0xFFF0C75A)       // Gold-Kuppeln
    "wellenreich" -> false to Color(0xFF2C93A1)      // Tuerkis (My-hom exakt)
    "himmelsschmiede" -> false to Color(0xFF9AC8E8)  // Stahlblau
    "arkanturn" -> false to Color(0xFF9A6BE0)        // Arkan-Violett
    "pilzwald" -> false to Color(0xFF7CBF4A)         // Pilzgruen
    "thornwatch" -> false to Color(0xFF4A8A3A)       // Dornguen
    "aschenpakt" -> true to Color(0xFFFF6E24)        // Glut (My-hom exakt)
    "mistfall" -> true to Color(0xFF58DBE8)          // Nebel-Tuerkis
    "schattenkrone" -> true to Color(0xFF9A50E8)     // Schatten-Violett
    "graufurten" -> true to Color(0xFFB08A54)        // Fellbraun
    "drachenkult" -> true to Color(0xFFD4493C)       // Drachenrot
    else -> true to Color(0xFFFF6E24)
}

/** Bruecke: Steinbogen mit Bruestung und Kopfsteinen (My-hom drawBridge). */
fun DrawScope.mhBridge(cx: Float, cy: Float) {
    // Wasserschatten unter dem Bogen
    drawRect(rgba(6, 18, 28, 0.55f), Offset(cx - 30f, cy + 6f), Size(60f, 14f))
    // Steinbogen-Fahrbahn
    drawRoundRect(Color(0xFF6C6860), Offset(cx - 34f, cy - 10f), Size(68f, 20f), CornerRadius(4f))
    drawRoundRect(Color(0xFF2D2B27), Offset(cx - 34f, cy - 10f), Size(68f, 20f), CornerRadius(4f), style = Stroke(1.6f))
    // Bruestungsmauern
    drawRect(Color(0xFFB4A992), Offset(cx - 34f, cy - 13f), Size(68f, 4.5f))
    drawRect(Color(0xFFB4A992), Offset(cx - 34f, cy + 8.5f), Size(68f, 4.5f))
    // Kopfstein-Innenflaeche
    drawRect(Color(0xFF9D8A6D), Offset(cx - 30f, cy - 8f), Size(60f, 16f))
    var px = -22f
    while (px <= 22f) {
        drawLine(rgba(55, 45, 32, 0.45f), Offset(cx + px, cy - 8f), Offset(cx + px, cy + 8f), 1f)
        px += 11f
    }
}

/** Glut-Riss im Sand (am Bergfuss, My-hom-Ember-Fissur, animiert). */
fun DrawScope.mhEmberFissure(cx: Float, topY: Float, v: Float, time: Float) {
    val a = 0.28f + sin(time * 2f + v * 10f) * 0.1f
    drawPath(
        androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - 8f, topY + 4f); lineTo(cx, topY + 1f); lineTo(cx + 9f, topY + 5f)
        },
        rgba(255, 110, 42, a),
        style = Stroke(1.1f)
    )
    glow(cx + 1f, topY + 3f, 7f, rgba(255, 110, 42, 0.25f), 0.5f)
}

/**
 * Glut-Partikel ueber Ember-Rissen (Stufe 3): 4 deterministische Funken,
 * die im Lebenszyklus t2 (0..1) aus dem Riss aufsteigen und dabei verloeschen.
 * Kein Zufall zur Laufzeit – Seed ist die Kachel-Variante, jede Partikelbahn
 * bleibt stabil. Immer aufrufen (time=0 => ruhende Glut, wie mhEmberFissure).
 */
fun DrawScope.mhEmbers(cx: Float, topY: Float, seedV: Float, time: Float) {
    for (i in 0 until 4) {
        // deterministischer Hash je Partikel: Fraktionsanteil von seedV*13.7 + i*2.31
        val h = (seedV * 13.7f + i * 2.31f) % 1f
        // Lebenszyklus 0..1: aufsteigende Glut, per 20s-Loop wiederholend
        val t2 = (time * 0.35f + h) % 1f
        val x = cx + sin(i * 2.4f + seedV) * 7f
        val y = topY + 4f - t2 * 34f
        val alpha = (1f - t2) * (0.5f + 0.3f * sin(time * 3f + i))
        drawCircle(rgba(255, 150, 60, alpha), 1.4f + h * 1.4f, Offset(x, y))
        // weicher Schein je Funke: glow (Art.kt) ueberschreibt den Alpha der
        // Farbe mit seinem a-Parameter – Fade 0.18*(1-t2) daher ueber a reichen
        glow(x, y, 6f, rgba(255, 110, 42, 1f), 0.18f * (1f - t2))
    }
}

// ============================================================
//  Stufe 3: Atmosphaere – treibende Wolkenschatten (Welt-Space)
//  und Lichtstrahlen (Screen-Space). Gedeckt, Chiaroscuro, kein Neon:
//  Schatten dunkeln das Terrain ab, Strahlen hauchen warmes Licht.
// ============================================================

/**
 * Eine Schattenwolke: Startposition (Weltpx), Drift als Wrap-Zahl pro 20s-
 * Loop (dx/dy = k: k=1 durchlaeuft die Spanne einmal je Loop), Radius in
 * Weltpx und ein vorberechneter RadialBrush (kein Brush-Bau pro Frame).
 */
data class CloudShadow(
    val startX: Float,
    val startY: Float,
    val dx: Float,
    val dy: Float,
    val r: Float,
    val brush: Brush
)

/**
 * 3 rotierende Wolkenschatten: weiche dunkle Blobs (8,12,18 @ 0.13), die
 * diagonal ueber die Karte ziehen (gross/schnell kombiniert, damit kein
 * Parallel-Look entsteht). dx/dy sind GANZE Wrap-Zahlen pro Loop: Die
 * Drift legt in 20s exakt k*(span) zurueck, dadurch springt beim Reset von
 * mapTime (0..20) nichts – die effektive Pixelgeschwindigkeit wird erst in
 * mhCloudShadows aus den echten Weltmassen abgeleitet (span/20 * k).
 */
private val CLOUDS: List<CloudShadow> = listOf(
    CloudShadow(
        startX = 300f, startY = 250f, dx = 1f, dy = 1f, r = 340f,
        brush = Brush.radialGradient(
            listOf(rgba(8, 12, 18, 0.13f), rgba(8, 12, 18, 0f)),
            center = Offset.Zero, radius = 340f
        )
    ),
    CloudShadow(
        startX = 1100f, startY = 480f, dx = 1f, dy = 1f, r = 280f,
        brush = Brush.radialGradient(
            listOf(rgba(8, 12, 18, 0.13f), rgba(8, 12, 18, 0f)),
            center = Offset.Zero, radius = 280f
        )
    ),
    CloudShadow(
        startX = 600f, startY = 650f, dx = 2f, dy = 1f, r = 220f,
        brush = Brush.radialGradient(
            listOf(rgba(8, 12, 18, 0.13f), rgba(8, 12, 18, 0f)),
            center = Offset.Zero, radius = 220f
        )
    )
)

/**
 * Treibende Wolkenschatten (Weltkoordinaten – innerhalb des Kamera-
 * withTransform aufrufen, zwischen Dekoration und Strassen, damit sie unter
 * Roads/Sprites/Fogbanks liegen). Position = Start + Drift, positiv gewrappt
 * auf [0, span[ und um -r verschoben: Wolken schweben am Rand raus und
 * gegenueber wieder rein, statt zu springen. Mit dx/dy = k gilt
 * x = startX + k*(worldW+2r)/20 * time => bei time=20 exakt wieder Start.
 */
fun DrawScope.mhCloudShadows(
    worldW: Float,
    worldH: Float,
    time: Float,
    clouds: List<CloudShadow> = CLOUDS
) {
    for (c in clouds) {
        val spanX = worldW + 2f * c.r
        val spanY = worldH + 2f * c.r
        val dxPx = c.dx * spanX / 20f
        val dyPx = c.dy * spanY / 20f
        // positiver Modulo (robust auch gegen negative Drift)
        val x = ((c.startX + dxPx * time) % spanX + spanX) % spanX - c.r
        val y = ((c.startY + dyPx * time) % spanY + spanY) % spanY - c.r
        // Brush ist vorberechnet: hier nur noch transformieren + Kreis fuellen
        withTransform({ translate(x, y) }) {
            drawCircle(c.brush, radius = c.r, center = Offset.Zero)
        }
    }
}

/** Schalter fuer die Lichtstrahlen (Stufe-3-Tuning): false = ganz aus. */
private const val RAYS_ENABLED = true

/**
 * Brush-Cache fuer mhLightRays (0-Allok-Ziel): Gradient-Geometrie (start/
 * end) und die Band-Positionen haengen nur von der Canvas-Groesse ab, NICHT
 * von time -> die beiden linearGradient-Buersten werden pro (w,h) einmal
 * gebaut und wiederverwendet; ein Groessenwechsel baut neu. Nur der Atem-
 * Alpha pulsiert weiter pro Frame ueber drawRect(alpha=...). Die Brush-Farben
 * tragen volles Alpha, die Modulation macht der alpha-Parameter (gleiche
 * Optik wie vorher: Gradient warm -> transparent, Alpha-Puls 0.05+-0.02).
 */
private var raysCacheKey: Pair<Float, Float>? = null
private var raysCachedBrushes: Pair<Brush, Brush>? = null

private fun lightRayBrushes(canvasW: Float, canvasH: Float): Pair<Brush, Brush> {
    val key = canvasW to canvasH
    if (raysCacheKey != key || raysCachedBrushes == null) {
        raysCacheKey = key
        raysCachedBrushes = Brush.linearGradient(
            listOf(rgba(255, 236, 180, 1f), Color.Transparent),
            start = Offset(-canvasW * 0.05f, 0f),
            end = Offset(canvasW * 0.25f, 0f)
        ) to Brush.linearGradient(
            listOf(rgba(255, 236, 180, 1f), Color.Transparent),
            start = Offset(canvasW * 0.42f, 0f),
            end = Offset(canvasW * 0.54f, 0f)
        )
    }
    return raysCachedBrushes!!
}

/**
 * Lichtstrahlen (Screen-Space, NACH dem Kamera-withTransform und VOR Grain/
 * Vignette aufrufen): zwei diagonal rotierte Gradient-Baender von links
 * oben, deren Alpha langsam atmet. Bewusst hauchzart (max ~0.07) – Chiaro-
 * scuro statt Neon. Nur bei aktivierten Animationen sinnvoll, sonst weglassen.
 */
fun DrawScope.mhLightRays(canvasW: Float, canvasH: Float, time: Float) {
    if (!RAYS_ENABLED) return
    // Atem-Alpha 0.03..0.07 (Nebenstrahl 0.6x) - moduliert pro Frame nur noch
    // die drawRect-Aufrufe, die Buersten selbst kommen aus dem Groessen-Cache
    val a = 0.05f + 0.02f * sin(time * 0.5f)
    val (mainBrush, sideBrush) = lightRayBrushes(canvasW, canvasH)
    withTransform({ rotate(-32f, pivot = Offset(canvasW * 0.35f, canvasH * 0.2f)) }) {
        // Hauptstrahl: breites Band, quer zum Strahl weich auslaufend
        drawRect(
            mainBrush,
            alpha = a,
            topLeft = Offset(-canvasW * 0.05f, -canvasH * 0.35f),
            size = Size(canvasW * 0.3f, canvasH * 1.5f)
        )
        // Nebenstrahl: schmales, noch leiseres Band weiter rechts
        drawRect(
            sideBrush,
            alpha = a * 0.6f,
            topLeft = Offset(canvasW * 0.42f, -canvasH * 0.5f),
            size = Size(canvasW * 0.12f, canvasH * 1.7f)
        )
    }
}

// ---------- Hintergrund + Vignette ----------

fun DrawScope.mhBackdrop(w: Float, h: Float) {
    drawRect(
        Brush.radialGradient(
            listOf(Color(0xFF132231), Color(0xFF0B131D), Color(0xFF06090E)),
            center = Offset(w * 0.5f, h * 0.45f),
            radius = maxOf(w, h) * 0.85f
        ),
        size = size
    )
}

fun DrawScope.mhVignette(w: Float, h: Float) {
    drawRect(
        Brush.radialGradient(
            listOf(Color(0x00000000), Color(0x8503050A)),
            center = Offset(w / 2f, h / 2f),
            radius = maxOf(w, h) * 0.72f
        ),
        size = size
    )
}

// ============================================================
//  Strukturen (1:1-Port der My-hom drawStructure)
// ============================================================

/** Kompaktes Text-Schild (Name Plate) wie im Original. */
fun DrawScope.mhPlate(
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    text: String, cx: Float, cy: Float, borderColor: Color, fontSize: TextUnit
) {
    val style = androidx.compose.ui.text.TextStyle(
        color = Color(0xFFF2E8CF),
        fontSize = fontSize,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        fontFamily = androidx.compose.ui.text.font.FontFamily.Serif
    )
    val layout = textMeasurer.measure(text, style)
    val tw = layout.size.width + 16f
    drawRoundRect(
        rgba(10, 14, 21, 0.88f),
        Offset(cx - tw / 2f, cy), Size(tw, 18f), CornerRadius(4f)
    )
    drawRoundRect(
        borderColor.copy(alpha = 0.75f),
        Offset(cx - tw / 2f, cy), Size(tw, 18f), CornerRadius(4f),
        style = Stroke(1.2f)
    )
    drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, cy + 4f))
}

/** Stadt: zwei Silhouetten exakt aus My-hom, Akzentfarbe je Eldoria-Fraktion. */
fun DrawScope.mhTown(
    cx: Float, cy: Float, factionId: String?, ownerColor: Color, time: Float,
    textMeasurer: androidx.compose.ui.text.TextMeasurer, name: String,
    plateColor: Color, plateFontSize: TextUnit
) {
    val (darkStyle, accent) = mhTownStyle(factionId)
    drawOval(rgba(5, 8, 12, 0.42f), Offset(cx - 30f, cy - 7f), Size(64f, 28f))
    if (!darkStyle) {
        // Perlennest: elfenbeinerne Kuestenzitadelle mit tuerkisen Kuppeln
        drawRect(Color(0xFFC8C3B3), Offset(cx - 28f, cy - 14f), Size(56f, 20f))
        drawRect(Color(0xFF334852), Offset(cx - 28f, cy - 14f), Size(56f, 20f), style = Stroke(1.4f))
        drawRect(Color(0xFFDAD4C4), Offset(cx - 30f, cy - 28f), Size(14f, 34f))
        drawRect(Color(0xFFDAD4C4), Offset(cx + 16f, cy - 28f), Size(14f, 34f))
        drawArc(accent, 180f, 180f, true, Offset(cx - 23f - 8.5f, cy - 28f - 8.5f), Size(17f, 17f))
        drawArc(accent, 180f, 180f, true, Offset(cx + 23f - 8.5f, cy - 28f - 8.5f), Size(17f, 17f))
        drawRect(Color(0xFFE5DFCF), Offset(cx - 13f, cy - 38f), Size(26f, 42f))
        drawArc(androidx.compose.ui.graphics.lerp(accent, Color.White, 0.18f), 180f, 180f, true, Offset(cx - 13.5f, cy - 38f - 13.5f), Size(27f, 27f))
        drawPath(
            androidx.compose.ui.graphics.Path().apply {
                moveTo(cx, cy - 64f); lineTo(cx + 3.5f, cy - 50f); lineTo(cx - 3.5f, cy - 50f); close()
            },
            Color(0xFFF0D68A)
        )
        drawArc(Color(0xFF142D38), 180f, 180f, true, Offset(cx - 8f, cy - 2f), Size(16f, 16f))
        glow(cx, cy - 2f, 14f, Color(0xFFFFE08C), 0.55f)
    } else {
        // Pfuhlherz: gezackte Obsidianfestung mit Glutkern
        drawRect(Color(0xFF2B2427), Offset(cx - 28f, cy - 14f), Size(56f, 20f))
        drawRect(Color(0xFF120D0E), Offset(cx - 28f, cy - 14f), Size(56f, 20f), style = Stroke(1.5f))
        for (dx in listOf(-30f, 16f)) {
            drawPath(
                androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx + dx, cy + 6f); lineTo(cx + dx, cy - 28f)
                    lineTo(cx + dx + 7f, cy - 44f); lineTo(cx + dx + 14f, cy - 28f)
                    lineTo(cx + dx + 14f, cy + 6f); close()
                },
                Color(0xFF382C30)
            )
        }
        drawPath(
            androidx.compose.ui.graphics.Path().apply {
                moveTo(cx - 14f, cy + 6f); lineTo(cx - 13f, cy - 36f); lineTo(cx, cy - 64f)
                lineTo(cx + 13f, cy - 36f); lineTo(cx + 14f, cy + 6f); close()
            },
            Color(0xFF241C1F)
        )
        val flicker = 0.72f + sin(time * 6f) * 0.2f
        drawArc(accent.copy(alpha = flicker), 180f, 180f, true, Offset(cx - 8f, cy - 2f), Size(16f, 16f))
        for ((gx, gy, gr) in listOf(Triple(-23f, -44f, 3.2f), Triple(23f, -44f, 3.2f), Triple(0f, -64f, 4f))) {
            drawCircle(accent.copy(alpha = flicker), gr, Offset(cx + gx, cy + gy))
        }
    }
    mhBanner(cx + 22f, cy - 30f, ownerColor, time)
    mhPlate(textMeasurer, name, cx, cy + 12f, plateColor, plateFontSize)
}

/** Festung. */
fun DrawScope.mhFort(cx: Float, cy: Float, ownerColor: Color, time: Float) {
    drawOval(rgba(5, 8, 12, 0.42f), Offset(cx - 22f, cy - 2f), Size(48f, 22f))
    drawRect(Color(0xFF73767A), Offset(cx - 19f, cy - 15f), Size(38f, 22f))
    drawRect(Color(0xFF282A2D), Offset(cx - 19f, cy - 15f), Size(38f, 22f), style = Stroke(1.3f))
    drawRect(Color(0xFF9AA0A6), Offset(cx - 22f, cy - 23f), Size(10f, 30f))
    drawRect(Color(0xFF9AA0A6), Offset(cx + 12f, cy - 23f), Size(10f, 30f))
    drawArc(Color(0xFF22262B), 180f, 180f, true, Offset(cx - 6.5f, cy + 0.5f), Size(13f, 13f))
    mhBanner(cx + 15f, cy - 22f, ownerColor, time)
}

/** Mine mit Rohstoff-Glimmer, Schienen, Banner. */
fun DrawScope.mhMine(cx: Float, cy: Float, resColor: Color, ownerColor: Color?, time: Float) {
    drawOval(rgba(5, 8, 12, 0.42f), Offset(cx - 20f, cy - 2f), Size(44f, 20f))
    drawPath(
        androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - 22f, cy + 6f); lineTo(cx - 14f, cy - 18f)
            lineTo(cx + 14f, cy - 16f); lineTo(cx + 22f, cy + 6f); close()
        },
        Color(0xFF5A5F66)
    )
    drawRect(Color(0xFF15181C), Offset(cx - 9f, cy - 8f), Size(18f, 14f))
    drawRect(Color(0xFF8B5E34), Offset(cx - 9f, cy - 8f), Size(18f, 14f), style = Stroke(2.6f))
    drawLine(Color(0xFF8B939C), Offset(cx - 4f, cy + 6f), Offset(cx - 8f, cy + 15f), 1.3f)
    drawLine(Color(0xFF8B939C), Offset(cx + 4f, cy + 6f), Offset(cx + 8f, cy + 15f), 1.3f)
    // Rohstoff-Nuggets mit Glow
    glow(cx, cy - 1f, 10f, resColor, 0.6f)
    drawCircle(resColor, 4.5f, Offset(cx, cy - 1f))
    glow(cx + 14f, cy + 1f, 7f, resColor, 0.5f)
    drawCircle(resColor, 3.2f, Offset(cx + 14f, cy + 1f))
    if (ownerColor != null) mhBanner(cx - 14f, cy - 14f, ownerColor, time)
}

/** Windmuehle mit rotierenden Segeln. */
fun DrawScope.mhWindmill(cx: Float, cy: Float, time: Float) {
    drawOval(rgba(5, 8, 12, 0.42f), Offset(cx - 12f, cy + 4f), Size(28f, 12f))
    drawPath(
        androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - 11f, cy + 8f); lineTo(cx - 6f, cy - 20f)
            lineTo(cx + 6f, cy - 20f); lineTo(cx + 11f, cy + 8f); close()
        },
        Color(0xFFA89F8D)
    )
    drawPath(
        androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - 8f, cy - 20f); lineTo(cx, cy - 29f); lineTo(cx + 8f, cy - 20f); close()
        },
        Color(0xFF5C4128)
    )
    rotate((time * 0.9f * 57.2958f) % 360f, Offset(cx, cy - 16f)) {
        repeat(4) {
            rotate(90f, Offset(cx, cy - 16f)) {
                drawLine(Color(0xFF47301A), Offset(cx, cy - 16f), Offset(cx, cy - 36f), 2f)
                drawRect(rgba(242, 232, 206, 0.88f), Offset(cx + 1f, cy - 34f), Size(5f, 13f))
            }
        }
    }
}

/** Schrein mit pulsierendem Glut-Orb. */
fun DrawScope.mhShrine(cx: Float, cy: Float, accent: Color, time: Float) {
    drawOval(rgba(5, 8, 12, 0.42f), Offset(cx - 14f, cy + 6f), Size(32f, 12f))
    drawRect(Color(0xFFB4B8BF), Offset(cx - 16f, cy + 2f), Size(32f, 6f))
    drawRect(Color(0xFFB4B8BF), Offset(cx - 12f, cy - 16f), Size(4f, 18f))
    drawRect(Color(0xFFB4B8BF), Offset(cx + 8f, cy - 16f), Size(4f, 18f))
    drawPath(
        androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - 16f, cy - 16f); lineTo(cx, cy - 24f); lineTo(cx + 16f, cy - 16f); close()
        },
        Color(0xFFCDD1D6)
    )
    val pulse = 5f + sin(time * 3f) * 1.4f
    glow(cx, cy - 8f, 14f, accent, 0.7f)
    drawCircle(accent, pulse, Offset(cx, cy - 8f))
}

/** Schatztruhe. */
fun DrawScope.mhChest(cx: Float, cy: Float) {
    drawOval(rgba(5, 8, 12, 0.42f), Offset(cx - 12f, cy + 6f), Size(28f, 10f))
    drawRoundRect(Color(0xFF6E4520), Offset(cx - 12f, cy - 8f), Size(24f, 14f), CornerRadius(3f))
    drawRoundRect(Color(0xFFD9B15F), Offset(cx - 12f, cy - 8f), Size(24f, 14f), CornerRadius(3f), style = Stroke(1.6f))
    drawRect(Color(0xFFF5D276), Offset(cx - 3f, cy - 3f), Size(6f, 5f))
}

/** Ressourcenhaufen: leuchtende Diamanthaeufchen. */
fun DrawScope.mhPile(cx: Float, cy: Float, col: Color) {
    drawOval(rgba(5, 8, 12, 0.42f), Offset(cx - 10f, cy + 6f), Size(24f, 10f))
    glow(cx, cy, 12f, col, 0.45f)
    for ((ox, oy, s) in listOf(Triple(-7f, 2f, 7f), Triple(6f, 3f, 6f), Triple(0f, -5f, 9f))) {
        drawPath(
            androidx.compose.ui.graphics.Path().apply {
                moveTo(cx + ox, cy + oy - s)
                lineTo(cx + ox + s * 0.65f, cy + oy)
                lineTo(cx + ox, cy + oy + s * 0.6f)
                lineTo(cx + ox - s * 0.65f, cy + oy)
                close()
            },
            col
        )
    }
}

/** Artefakt: schwebender Ring-Orb. */
fun DrawScope.mhArtifact(cx: Float, cy: Float, time: Float, seed: Int) {
    val bob = sin(time * 2.8f + seed) * 3.5f
    drawOval(rgba(4, 7, 10, 0.4f), Offset(cx - 8f, cy + 8f), Size(20f, 8f))
    val y = cy - 10f + bob
    glow(cx, y, 14f, Color(0xFF74E8F7), 0.5f)
    drawCircle(Color(0xFFF4D37E), 10f, Offset(cx, y), style = Stroke(2f))
    drawPath(
        androidx.compose.ui.graphics.Path().apply {
            moveTo(cx, y - 8f); lineTo(cx + 5f, y); lineTo(cx, y + 8f); lineTo(cx - 5f, y); close()
        },
        Color(0xFF9CF5FF)
    )
}

/** Kreaturenbank. */
fun DrawScope.mhBank(cx: Float, cy: Float) {
    drawOval(rgba(5, 8, 12, 0.42f), Offset(cx - 20f, cy + 4f), Size(44f, 16f))
    drawRect(Color(0xFF8B7B5D), Offset(cx - 18f, cy - 14f), Size(36f, 20f))
    drawRect(Color(0xFFE5BE66), Offset(cx - 18f, cy - 14f), Size(36f, 20f), style = Stroke(1.4f))
    drawArc(Color(0xFFCFA34A), 180f, 180f, true, Offset(cx - 12f, cy - 26f), Size(24f, 24f))
    drawRect(Color(0xFF1B1710), Offset(cx - 5f, cy - 4f), Size(10f, 10f))
}

/** Traene der Ascha: Lichtstrahl + schwebender Tropfen. */
fun DrawScope.mhTear(cx: Float, cy: Float, time: Float) {
    drawPath(
        androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - 10f, cy - 78f); lineTo(cx + 10f, cy - 78f)
            lineTo(cx + 18f, cy + 8f); lineTo(cx - 18f, cy + 8f); close()
        },
        Brush.verticalGradient(
            listOf(rgba(255, 240, 165, 0f), rgba(255, 224, 120, 0.28f), rgba(255, 240, 165, 0.72f)),
            startY = cy - 78f, endY = cy + 8f
        )
    )
    val bob = sin(time * 2.5f) * 4f
    glow(cx, cy - 18f + bob, 20f, Color(0xFFFFD04D), 0.6f)
    drawPath(
        androidx.compose.ui.graphics.Path().apply {
            moveTo(cx, cy - 30f + bob)
            quadraticBezierTo(cx + 11f, cy - 12f + bob, cx, cy - 4f + bob)
            quadraticBezierTo(cx - 11f, cy - 12f + bob, cx, cy - 30f + bob)
            close()
        },
        Color(0xFFFFF0A8)
    )
}

/** Waechter-Medaillon mit Kreuzschwertern + Zahl. */
fun DrawScope.mhGuardToken(
    cx: Float, cy: Float,
    textMeasurer: androidx.compose.ui.text.TextMeasurer, count: Int, fontSize: TextUnit
) {
    drawCircle(Color(0xFF2D1111), 12f, Offset(cx, cy - 10f))
    drawCircle(Color(0xFFE06346), 12f, Offset(cx, cy - 10f), style = Stroke(2f))
    drawLine(Color(0xFFFFD08A), Offset(cx - 5f, cy - 5f), Offset(cx + 5f, cy - 15f), 1.6f)
    drawLine(Color(0xFFFFD08A), Offset(cx + 5f, cy - 5f), Offset(cx - 5f, cy - 15f), 1.6f)
    val layout = textMeasurer.measure(
        count.toString(),
        androidx.compose.ui.text.TextStyle(
            color = Color(0xFFFFDFC4), fontSize = fontSize,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
        )
    )
    drawRoundRect(Color(0xFF120A0A), Offset(cx - 13f, cy + 1f), Size(26f, 13f), CornerRadius(3f))
    drawRoundRect(Color(0xFFD45B43), Offset(cx - 13f, cy + 1f), Size(26f, 13f), CornerRadius(3f), style = Stroke(1f))
    drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, cy + 2f))
}
