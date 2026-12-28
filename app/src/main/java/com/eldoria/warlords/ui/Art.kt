package com.eldoria.warlords.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.eldoria.warlords.core.CreatureDef
import com.eldoria.warlords.core.GameContent
import com.eldoria.warlords.core.Resource
import kotlin.math.abs
import kotlin.math.sin

// ============================================================
//  Daten & Logik (kein DrawScope)
// ============================================================

data class Palette(val primary: Color, val secondary: Color, val accent: Color, val dark: Color)

fun factionPalette(factionId: String?): Palette = when {
    factionId == null -> Palette(Color(0xFF6b6355), Color(0xFFa89877), Color(0xFF403a30), Color(0xFF2e2a22))
    factionId.startsWith("sun") -> Palette(Color(0xFFe6e2d5), Color(0xFFe8b64c), Color(0xFF4a90d9), Color(0xFFb0a888))
    factionId.startsWith("ash") -> Palette(Color(0xFF50241e), Color(0xFFd94a4a), Color(0xFFffb03a), Color(0xFF2a0f0c))
    factionId.startsWith("mist") -> Palette(Color(0xFF3a3550), Color(0xFF9a7ad9), Color(0xFFcfcfd9), Color(0xFF232030))
    factionId.startsWith("thorn") -> Palette(Color(0xFF4a6b3a), Color(0xFF8fd964), Color(0xFFc9a34a), Color(0xFF2e4223))
    factionId.startsWith("tide") || factionId.contains("wellen") || factionId.contains("wave") || factionId.contains("sea") ->
        Palette(Color(0xFF2a6a9a), Color(0xFF6ad9e8), Color(0xFFf4e8c0), Color(0xFF173a54))
    factionId.contains("forge") || factionId.contains("rune") || factionId.contains("sky") ->
        Palette(Color(0xFF6b4a2a), Color(0xFFd98a3a), Color(0xFF8ad9e8), Color(0xFF3a2818))
    factionId.contains("drachen") || factionId.contains("cult") || factionId.contains("ember") || factionId.contains("vulcan") ->
        Palette(Color(0xFF4a1f1f), Color(0xFFd94a2a), Color(0xFFffb03a), Color(0xFF2a0f0f))
    factionId.contains("pilz") || factionId.contains("spore") || factionId.contains("myco") || factionId.contains("mushroom") ->
        Palette(Color(0xFF5a3a6a), Color(0xFFb47ad9), Color(0xFF8fd964), Color(0xFF322040))
    else -> Palette(Color(0xFF6b6355), Color(0xFFa89877), Color(0xFF7a9ad9), Color(0xFF2e2a22))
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
        "n_ancient_warden" to Figure(body = Body.GOLEM, head = Head.HALO, weapon = Weapon.SPEAR, scale = 1.4f)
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

private val OUTLINE = Color(0x88120c08)

// ============================================================
//  3D-Projektion (Kachel-Prismen mit Gelände-Elevation)
// ============================================================

/** Kippung der Abenteuerkarte (1 = Draufsicht, kleiner = schräger Blick). */
const val MAP_TILT = 0.62f
/** Leichte Kippung des Schlachtfelds. */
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

private fun darker(c: Color, f: Float): Color = Color(
    red = (c.red * f).coerceIn(0f, 1f),
    green = (c.green * f).coerceIn(0f, 1f),
    blue = (c.blue * f).coerceIn(0f, 1f),
    alpha = c.alpha
)

/**
 * Hex-Prisma: Deckfläche bei cyTop, Seitenflächen bis zur Grundlinie (cy + size).
 * ergibt den 3D-Brettlook (alle Unterkanten bündig).
 */
fun DrawScope.hexPrism(
    cx: Float, cyTop: Float, size: Float, elev: Float,
    topColor: Color, sideColor: Color
) {
    val h = size * 0.8660254f
    val thickness = elev + size * 0.55f
    if (thickness > 1f) {
        val SE = Offset(cx + h, cyTop + size / 2)
        val S = Offset(cx, cyTop + size)
        val SW = Offset(cx - h, cyTop + size / 2)
        fun face(a: Offset, b: Offset, color: Color) {
            val p = Path().apply {
                moveTo(a.x, a.y); lineTo(b.x, b.y)
                lineTo(b.x, b.y + thickness); lineTo(a.x, a.y + thickness); close()
            }
            drawPath(p, color)
            drawLine(darker(color, 0.7f), Offset(a.x, a.y + thickness), Offset(b.x, b.y + thickness), strokeWidth = 1.2f)
        }
        face(SE, S, darker(sideColor, 0.72f))
        face(S, SW, darker(sideColor, 0.55f))
    }
    // Deckfläche
    fillPathBrush(hexPath(cx, cyTop, size), Brush.verticalGradient(
        listOf(darker(topColor, 1.08f), topColor), startY = cyTop - size, endY = cyTop + size
    ))
    // Bevel
    drawPath(hexPath(cx, cyTop + 0.8f, size), Color(0x2E000000), style = Stroke(width = 1.4f))
    drawPath(hexPath(cx, cyTop - 0.8f, size), Color(0x24FFFFFF), style = Stroke(width = 1.4f))
}

/** Dunkles Prisma für unerforschtes Gebiet. */
fun DrawScope.fogPrism(cx: Float, cyTop: Float, size: Float, elev: Float) {
    hexPrism(cx, cyTop, size, elev, Color(0xFF15110c), Color(0xFF0d0b08))
}

// ============================================================
//  Grund-Zeichenwerkzeuge
// ============================================================

private fun DrawScope.shadow(cx: Float, cy: Float, radius: Float) {
    drawOval(
        color = Color(0x44000000),
        topLeft = Offset(cx - radius, cy - radius * 0.38f),
        size = Size(radius * 2, radius * 0.76f)
    )
}

private fun DrawScope.fillPath(path: Path, color: Color) {
    drawPath(path, color)
    drawPath(path, OUTLINE, style = Stroke(width = 1.2f))
}

private fun DrawScope.fillPathBrush(path: Path, brush: Brush) {
    drawPath(path, brush)
    drawPath(path, OUTLINE, style = Stroke(width = 1.2f))
}

private fun DrawScope.circleAt(cx: Float, cy: Float, r: Float, color: Color) {
    drawCircle(color, r, Offset(cx, cy))
    drawCircle(OUTLINE, r, Offset(cx, cy), style = Stroke(width = 1f))
}

private fun DrawScope.rect(x: Float, y: Float, w: Float, h: Float, color: Color) {
    fillPath(Path().apply { addRect(Rect(x, y, x + w, y + h)) }, color)
}

private fun DrawScope.gradRect(x: Float, y: Float, w: Float, h: Float, top: Color, bottom: Color) {
    fillPathBrush(
        Path().apply { addRect(Rect(x, y, x + w, y + h)) },
        Brush.verticalGradient(listOf(top, bottom), startY = y, endY = y + h)
    )
}

private fun DrawScope.line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color, width: Float = 2f) {
    drawLine(color, Offset(x1, y1), Offset(x2, y2), strokeWidth = width)
}

// ============================================================
//  Terrain
// ============================================================

fun DrawScope.terrainHex(cx: Float, cy: Float, size: Float, terrainId: String, road: Boolean, seed: Int) {
    val path = hexPath(cx, cy, size)
    val top: Color; val bottom: Color
    when (terrainId) {
        "forest" -> { top = Color(0xFF3a6b2e); bottom = Color(0xFF2d5423) }
        "hills" -> { top = Color(0xFF7a8a5a); bottom = Color(0xFF5c6a42) }
        "mountain" -> { top = Color(0xFF8a8a8a); bottom = Color(0xFF5a5a5a) }
        "water" -> { top = Color(0xFF3a7ab8); bottom = Color(0xFF274f7e) }
        "swamp" -> { top = Color(0xFF4a5a48); bottom = Color(0xFF364434) }
        "sand" -> { top = Color(0xFFd2bd8a); bottom = Color(0xFFb8a06a) }
        "snow" -> { top = Color(0xFFe8eef2); bottom = Color(0xFFc2ccd4) }
        else -> { top = Color(0xFF5a8a48); bottom = Color(0xFF456b36) } // grass
    }
    fillPathBrush(path, Brush.verticalGradient(listOf(top, bottom), startY = cy - size, endY = cy + size))

    val rnd = java.util.Random(seed.toLong() * 7919L)
    when (terrainId) {
        "grass" -> {
            repeat(2) {
                val dx = (rnd.nextFloat() - 0.5f) * size * 1.1f
                val dy = (rnd.nextFloat() - 0.5f) * size * 0.9f
                line(cx + dx, cy + dy, cx + dx, cy + dy - size * 0.14f, Color(0x552d5423), width = 2f)
                line(cx + dx + 3, cy + dy, cx + dx + 3, cy + dy - size * 0.1f, Color(0x552d5423), width = 2f)
            }
            // Blumen
            if (rnd.nextInt(3) == 0) {
                drawCircle(Color(0xFFe05a6a), 2.2f, Offset(cx + (rnd.nextFloat() - 0.5f) * size * 0.7f, cy + (rnd.nextFloat() - 0.5f) * size * 0.6f))
                drawCircle(Color(0xFFf4d06a), 2f, Offset(cx + (rnd.nextFloat() - 0.5f) * size * 0.7f, cy + (rnd.nextFloat() - 0.5f) * size * 0.6f))
            }
        }
        "forest" -> {
            tree(cx - size * 0.34f, cy + size * 0.3f, size * 0.4f)
            tree(cx + size * 0.3f, cy + size * 0.05f, size * 0.44f)
            tree(cx - size * 0.05f, cy - size * 0.3f, size * 0.36f)
        }
        "hills" -> {
            hill(cx - size * 0.15f, cy + size * 0.15f, size * 0.85f)
            // Felsen
            drawCircle(Color(0xFF7a7a72), size * 0.09f, Offset(cx + size * 0.3f, cy + size * 0.3f))
            drawCircle(Color(0xFF8a8a82), size * 0.06f, Offset(cx + size * 0.4f, cy + size * 0.22f))
        }
        "mountain" -> mountain(cx, cy, size)
        "water" -> {
            line(cx - size * 0.4f, cy - size * 0.15f, cx + size * 0.2f, cy - size * 0.15f, Color(0x66c2e0f2), 2.5f)
            line(cx - size * 0.2f, cy + size * 0.25f, cx + size * 0.4f, cy + size * 0.25f, Color(0x66c2e0f2), 2.5f)
        }
        "swamp" -> {
            line(cx - size * 0.2f, cy + size * 0.2f, cx - size * 0.2f, cy - size * 0.1f, Color(0xFF364434), 2f)
            line(cx + size * 0.25f, cy + size * 0.25f, cx + size * 0.25f, cy - size * 0.05f, Color(0xFF364434), 2f)
        }
        "sand" -> repeat(3) {
            drawCircle(Color(0x55a89058), 2f, Offset(cx + (rnd.nextFloat() - 0.5f) * size, cy + (rnd.nextFloat() - 0.5f) * size * 0.8f))
        }
        "snow" -> {
            drawCircle(Color(0xFF9aa8b2), size * 0.08f, Offset(cx + size * 0.28f, cy + size * 0.25f))
            repeat(3) {
                drawCircle(Color(0xFFFFFFFF), 1.8f, Offset(cx + (rnd.nextFloat() - 0.5f) * size, cy + (rnd.nextFloat() - 0.5f) * size * 0.8f))
            }
        }
    }

    if (road) {
        val rp = hexPath(cx, cy, size * 0.42f)
        fillPathBrush(rp, Brush.verticalGradient(
            listOf(Color(0xFFb08a5a), Color(0xFF966e42)), startY = cy - size * 0.5f, endY = cy + size * 0.5f
        ))
    }
}

private fun DrawScope.tree(cx: Float, cy: Float, s: Float) {
    line(cx, cy, cx, cy - s * 0.5f, Color(0xFF5a4228), s * 0.22f)
    val canopy = Path().apply {
        moveTo(cx, cy - s * 1.5f)
        lineTo(cx + s * 0.62f, cy - s * 0.45f)
        lineTo(cx - s * 0.62f, cy - s * 0.45f)
        close()
    }
    fillPathBrush(canopy, Brush.verticalGradient(
        listOf(Color(0xFF5aa04a), Color(0xFF2d5423)), startY = cy - s * 1.5f, endY = cy - s * 0.4f
    ))
}

private fun DrawScope.hill(cx: Float, cy: Float, size: Float) {
    val p = Path().apply {
        moveTo(cx - size * 0.55f, cy + size * 0.3f)
        quadraticBezierTo(cx, cy - size * 0.55f, cx + size * 0.55f, cy + size * 0.3f)
        close()
    }
    fillPathBrush(p, Brush.verticalGradient(
        listOf(Color(0xFF8a9a68), Color(0xFF5c6a42)), startY = cy - size * 0.5f, endY = cy + size * 0.3f
    ))
}

private fun DrawScope.mountain(cx: Float, cy: Float, size: Float) {
    val p = Path().apply {
        moveTo(cx - size * 0.7f, cy + size * 0.45f)
        lineTo(cx, cy - size * 0.75f)
        lineTo(cx + size * 0.7f, cy + size * 0.45f)
        close()
    }
    fillPathBrush(p, Brush.verticalGradient(
        listOf(Color(0xFFa8a8a8), Color(0xFF5a5a5a)), startY = cy - size * 0.75f, endY = cy + size * 0.45f
    ))
    val cap = Path().apply {
        moveTo(cx, cy - size * 0.75f)
        lineTo(cx + size * 0.2f, cy - size * 0.25f)
        lineTo(cx - size * 0.2f, cy - size * 0.25f)
        close()
    }
    fillPath(cap, Color(0xFFf0f4f6))
}

/** Terrain-Details ohne Hintergrund (für 3D-Deckflächen). */
fun DrawScope.terrainDetails(cx: Float, cy: Float, size: Float, terrainId: String, seed: Int) {
    val rnd = java.util.Random(seed.toLong() * 7919L)
    when (terrainId) {
        "grass" -> repeat(2) {
            val dx = (rnd.nextFloat() - 0.5f) * size * 1.1f
            val dy = (rnd.nextFloat() - 0.5f) * size * 0.9f
            line(cx + dx, cy + dy, cx + dx, cy + dy - size * 0.14f, Color(0x552d5423), width = 2f)
            line(cx + dx + 3, cy + dy, cx + dx + 3, cy + dy - size * 0.1f, Color(0x552d5423), width = 2f)
        }
        "forest" -> {
            tree(cx - size * 0.3f, cy + size * 0.25f, size * 0.42f)
            tree(cx + size * 0.25f, cy - size * 0.1f, size * 0.38f)
        }
        "hills" -> hill(cx, cy + size * 0.1f, size)
        "mountain" -> mountain(cx, cy, size)
        "water" -> {
            line(cx - size * 0.4f, cy - size * 0.15f, cx + size * 0.2f, cy - size * 0.15f, Color(0x66c2e0f2), 2.5f)
            line(cx - size * 0.2f, cy + size * 0.25f, cx + size * 0.4f, cy + size * 0.25f, Color(0x66c2e0f2), 2.5f)
        }
        "swamp" -> {
            line(cx - size * 0.2f, cy + size * 0.2f, cx - size * 0.2f, cy - size * 0.1f, Color(0xFF364434), 2f)
            line(cx + size * 0.25f, cy + size * 0.25f, cx + size * 0.25f, cy - size * 0.05f, Color(0xFF364434), 2f)
        }
        "sand" -> repeat(3) {
            drawCircle(Color(0x55a89058), 2f, Offset(cx + (rnd.nextFloat() - 0.5f) * size, cy + (rnd.nextFloat() - 0.5f) * size * 0.8f))
        }
        "snow" -> repeat(2) {
            drawCircle(Color(0xAAffffff), 2f, Offset(cx + (rnd.nextFloat() - 0.5f) * size, cy + (rnd.nextFloat() - 0.5f) * size * 0.8f))
        }
    }
}

// ============================================================
//  Kreaturen-Figuren
// ============================================================

fun DrawScope.creatureFigure(
    cx: Float, cy: Float, size: Float,
    creatureId: String, content: GameContent, facing: Int = 1
) {
    val creature = content.creature(creatureId)
    val fig = figureFor(creature)
    val pal = factionPalette(creature?.factionId)
    val f = if (facing >= 0) 1f else -1f
    val s = size * fig.scale * 0.55f
    val groundY = cy + size * 0.35f

    shadow(cx, groundY, s * 0.9f)

    when (fig.body) {
        Body.HUMANOID -> humanoid(cx, groundY, s, f, fig, pal)
        Body.QUADRUPED -> quadruped(cx, groundY, s, f, fig, pal)
        Body.WISP -> wisp(cx, cy - size * 0.1f, s, pal)
        Body.TREANT -> treant(cx, groundY, s, pal)
        Body.DRAGON -> dragon(cx, groundY, s, f, pal)
        Body.GOLEM -> golem(cx, groundY, s, pal)
        Body.CLOAKED -> cloaked(cx, groundY, s, f, fig, pal)
    }
}

private fun DrawScope.humanoid(cx: Float, groundY: Float, s: Float, f: Float, fig: Figure, pal: Palette) {
    val bodyTop = groundY - s * 1.15f
    if (fig.wings) wings(cx, groundY - s * 0.75f, s, pal.accent)
    line(cx - s * 0.16f, groundY, cx - s * 0.16f, groundY - s * 0.42f, pal.dark, s * 0.2f)
    line(cx + s * 0.16f, groundY, cx + s * 0.16f, groundY - s * 0.42f, pal.dark, s * 0.2f)
    val torso = Path().apply { addOval(Rect(cx - s * 0.32f, bodyTop, cx + s * 0.32f, groundY - s * 0.38f)) }
    fillPathBrush(torso, Brush.verticalGradient(listOf(pal.primary, pal.dark), startY = bodyTop, endY = groundY - s * 0.38f))
    if (fig.shield) {
        val sh = Path().apply { addOval(Rect(cx - f * s * 0.62f, bodyTop + s * 0.05f, cx - f * s * 0.28f, bodyTop + s * 0.62f)) }
        fillPath(sh, pal.secondary)
    }
    weapon(cx + f * s * 0.42f, bodyTop + s * 0.1f, s, f, fig.weapon, pal)
    head(cx, bodyTop - s * 0.16f, s, fig.head, pal)
}

private fun DrawScope.quadruped(cx: Float, groundY: Float, s: Float, f: Float, fig: Figure, pal: Palette) {
    val bodyY = groundY - s * 0.55f
    for (dx in listOf(-0.45f, -0.2f, 0.2f, 0.45f)) {
        line(cx + dx * s, groundY, cx + dx * s, bodyY + s * 0.15f, pal.dark, s * 0.16f)
    }
    val body = Path().apply { addOval(Rect(cx - s * 0.7f, bodyY - s * 0.32f, cx + s * 0.7f, bodyY + s * 0.28f)) }
    fillPathBrush(body, Brush.verticalGradient(listOf(pal.primary, pal.dark), startY = bodyY - s * 0.3f, endY = bodyY + s * 0.3f))
    circleAt(cx + f * s * 0.78f, bodyY - s * 0.3f, s * 0.22f, pal.secondary)
    if (fig.head == Head.HORNS) {
        line(cx + f * s * 0.78f, bodyY - s * 0.5f, cx + f * s * 0.88f, bodyY - s * 0.7f, pal.accent, 2.5f)
    }
    val tail = Path().apply {
        moveTo(cx - f * s * 0.68f, bodyY - s * 0.1f)
        quadraticBezierTo(cx - f * s * 1.1f, bodyY - s * 0.5f, cx - f * s * 0.9f, bodyY - s * 0.8f)
    }
    drawPath(tail, pal.dark, style = Stroke(width = s * 0.14f))
}

private fun DrawScope.wisp(cx: Float, cy: Float, s: Float, pal: Palette) {
    val p = Path().apply {
        moveTo(cx - s * 0.5f, cy)
        quadraticBezierTo(cx - s * 0.6f, cy - s * 0.7f, cx, cy - s * 0.85f)
        quadraticBezierTo(cx + s * 0.6f, cy - s * 0.7f, cx + s * 0.5f, cy)
        quadraticBezierTo(cx + s * 0.3f, cy + s * 0.2f, cx, cy + s * 0.5f)
        quadraticBezierTo(cx - s * 0.3f, cy + s * 0.2f, cx - s * 0.5f, cy)
        close()
    }
    fillPathBrush(p, Brush.verticalGradient(
        listOf(pal.secondary, pal.dark.copy(alpha = 0.6f), pal.dark), startY = cy - s * 0.85f, endY = cy + s * 0.5f
    ))
    circleAt(cx, cy - s * 0.35f, s * 0.14f, Color(0xEEffffff))
}

private fun DrawScope.treant(cx: Float, groundY: Float, s: Float, pal: Palette) {
    val trunk = Path().apply {
        moveTo(cx - s * 0.28f, groundY)
        lineTo(cx - s * 0.18f, groundY - s)
        lineTo(cx + s * 0.18f, groundY - s)
        lineTo(cx + s * 0.28f, groundY)
        close()
    }
    fillPathBrush(trunk, Brush.verticalGradient(listOf(pal.dark, Color(0xFF6b4a2a)), startY = groundY - s, endY = groundY))
    line(cx, groundY - s * 0.8f, cx - s * 0.6f, groundY - s * 1.2f, Color(0xFF6b4a2a), s * 0.12f)
    line(cx, groundY - s * 0.7f, cx + s * 0.6f, groundY - s * 1.1f, Color(0xFF6b4a2a), s * 0.12f)
    val crown = Path().apply { addOval(Rect(cx - s * 0.85f, groundY - s * 1.75f, cx + s * 0.85f, groundY - s * 0.9f)) }
    fillPathBrush(crown, Brush.verticalGradient(listOf(Color(0xFF5aa04a), pal.primary), startY = groundY - s * 1.7f, endY = groundY - s * 0.9f))
    drawCircle(Color(0xFFe8b64c), s * 0.07f, Offset(cx - s * 0.1f, groundY - s * 0.55f))
    drawCircle(Color(0xFFe8b64c), s * 0.07f, Offset(cx + s * 0.1f, groundY - s * 0.55f))
}

private fun DrawScope.dragon(cx: Float, groundY: Float, s: Float, f: Float, pal: Palette) {
    val bodyY = groundY - s * 0.6f
    wings(cx, bodyY - s * 0.1f, s * 1.2f, pal.secondary)
    val body = Path().apply {
        moveTo(cx - f * s, bodyY + s * 0.1f)
        quadraticBezierTo(cx - f * s * 0.3f, bodyY - s * 0.45f, cx + f * s * 0.75f, bodyY - s * 0.15f)
        quadraticBezierTo(cx + f * s * 0.4f, bodyY + s * 0.35f, cx - f * s, bodyY + s * 0.1f)
        close()
    }
    fillPathBrush(body, Brush.verticalGradient(listOf(pal.primary, pal.dark), startY = bodyY - s * 0.4f, endY = bodyY + s * 0.35f))
    val headP = Path().apply {
        moveTo(cx + f * s * 0.75f, bodyY - s * 0.15f)
        lineTo(cx + f * s * 1.15f, bodyY - s * 0.35f)
        lineTo(cx + f * s * 0.8f, bodyY - s * 0.45f)
        close()
    }
    fillPath(headP, pal.secondary)
    val tail = Path().apply {
        moveTo(cx - f * s * 0.9f, bodyY + s * 0.1f)
        quadraticBezierTo(cx - f * s * 1.5f, bodyY - s * 0.3f, cx - f * s * 1.6f, bodyY - s * 0.8f)
    }
    drawPath(tail, pal.dark, style = Stroke(width = s * 0.18f))
}

private fun DrawScope.golem(cx: Float, groundY: Float, s: Float, pal: Palette) {
    gradRect(cx - s * 0.42f, groundY - s * 0.45f, s * 0.34f, s * 0.45f, pal.primary, pal.dark)
    gradRect(cx + s * 0.08f, groundY - s * 0.45f, s * 0.34f, s * 0.45f, pal.primary, pal.dark)
    gradRect(cx - s * 0.5f, groundY - s * 1.15f, s, s * 0.75f, pal.primary, pal.dark)
    gradRect(cx - s * 0.78f, groundY - s * 1.1f, s * 0.26f, s * 0.8f, pal.primary, pal.dark)
    gradRect(cx + s * 0.52f, groundY - s * 1.1f, s * 0.26f, s * 0.8f, pal.primary, pal.dark)
    gradRect(cx - s * 0.26f, groundY - s * 1.5f, s * 0.52f, s * 0.4f, pal.primary, pal.dark)
    drawCircle(pal.secondary, s * 0.08f, Offset(cx - s * 0.1f, groundY - s * 1.32f))
    drawCircle(pal.secondary, s * 0.08f, Offset(cx + s * 0.1f, groundY - s * 1.32f))
}

private fun DrawScope.cloaked(cx: Float, groundY: Float, s: Float, f: Float, fig: Figure, pal: Palette) {
    val p = Path().apply {
        moveTo(cx - s * 0.55f, groundY)
        quadraticBezierTo(cx - s * 0.5f, groundY - s * 1.1f, cx, groundY - s * 1.3f)
        quadraticBezierTo(cx + s * 0.5f, groundY - s * 1.1f, cx + s * 0.55f, groundY)
        close()
    }
    fillPathBrush(p, Brush.verticalGradient(listOf(pal.primary, pal.dark), startY = groundY - s * 1.3f, endY = groundY))
    head(cx, groundY - s * 1.32f, s, fig.head, pal)
    if (fig.weapon == Weapon.STAFF) {
        line(cx + f * s * 0.5f, groundY, cx + f * s * 0.5f, groundY - s * 1.5f, Color(0xFF5a4228), s * 0.1f)
        circleAt(cx + f * s * 0.5f, groundY - s * 1.55f, s * 0.16f, pal.secondary)
    }
}

private fun DrawScope.head(cx: Float, cy: Float, s: Float, head: Head, pal: Palette) {
    when (head) {
        Head.NONE -> {}
        Head.HUMAN -> circleAt(cx, cy, s * 0.24f, Color(0xFFd9b894))
        Head.SKULL -> {
            circleAt(cx, cy, s * 0.24f, Color(0xFFe8e4d8))
            drawCircle(Color(0xFF22180c), s * 0.06f, Offset(cx - s * 0.08f, cy - s * 0.02f))
            drawCircle(Color(0xFF22180c), s * 0.06f, Offset(cx + s * 0.08f, cy - s * 0.02f))
        }
        Head.HELMET -> {
            circleAt(cx, cy, s * 0.24f, pal.secondary)
            line(cx - s * 0.2f, cy + s * 0.04f, cx + s * 0.2f, cy + s * 0.04f, pal.dark, s * 0.1f)
        }
        Head.HOOD -> {
            val hood = Path().apply {
                moveTo(cx - s * 0.28f, cy + s * 0.18f)
                quadraticBezierTo(cx - s * 0.3f, cy - s * 0.3f, cx, cy - s * 0.3f)
                quadraticBezierTo(cx + s * 0.3f, cy - s * 0.3f, cx + s * 0.28f, cy + s * 0.18f)
                close()
            }
            fillPath(hood, pal.primary)
            drawCircle(Color(0xFF22180c), s * 0.06f, Offset(cx - s * 0.07f, cy))
            drawCircle(Color(0xFF22180c), s * 0.06f, Offset(cx + s * 0.07f, cy))
        }
        Head.HORNS -> {
            circleAt(cx, cy, s * 0.22f, pal.secondary)
            line(cx - s * 0.18f, cy - s * 0.1f, cx - s * 0.34f, cy - s * 0.32f, Color(0xFFe8dcc0), 2.5f)
            line(cx + s * 0.18f, cy - s * 0.1f, cx + s * 0.34f, cy - s * 0.32f, Color(0xFFe8dcc0), 2.5f)
        }
        Head.HALO -> {
            circleAt(cx, cy, s * 0.24f, Color(0xFFf4e4c0))
            drawCircle(Color(0xFFe8b64c), s * 0.3f, Offset(cx, cy - s * 0.42f), style = Stroke(width = 2.5f))
        }
        Head.ANTLERS -> {
            circleAt(cx, cy, s * 0.24f, Color(0xFFd9b894))
            line(cx - s * 0.18f, cy - s * 0.12f, cx - s * 0.34f, cy - s * 0.44f, Color(0xFFc9a34a), 2.5f)
            line(cx + s * 0.18f, cy - s * 0.12f, cx + s * 0.34f, cy - s * 0.44f, Color(0xFFc9a34a), 2.5f)
            line(cx - s * 0.3f, cy - s * 0.32f, cx - s * 0.42f, cy - s * 0.5f, Color(0xFFc9a34a), 2f)
            line(cx + s * 0.3f, cy - s * 0.32f, cx + s * 0.42f, cy - s * 0.5f, Color(0xFFc9a34a), 2f)
        }
    }
}

private fun DrawScope.wings(cx: Float, cy: Float, s: Float, color: Color) {
    val left = Path().apply {
        moveTo(cx - s * 0.2f, cy)
        quadraticBezierTo(cx - s, cy - s * 0.9f, cx - s * 0.75f, cy + s * 0.1f)
        close()
    }
    val right = Path().apply {
        moveTo(cx + s * 0.2f, cy)
        quadraticBezierTo(cx + s, cy - s * 0.9f, cx + s * 0.75f, cy + s * 0.1f)
        close()
    }
    fillPath(left, color.copy(alpha = 0.85f))
    fillPath(right, color.copy(alpha = 0.85f))
}

private fun DrawScope.weapon(cx: Float, cy: Float, s: Float, f: Float, weapon: Weapon, pal: Palette) {
    when (weapon) {
        Weapon.NONE -> {}
        Weapon.SWORD -> {
            line(cx, cy + s * 0.3f, cx + f * s * 0.1f, cy - s * 0.7f, Color(0xFFd9dce0), s * 0.14f)
            line(cx - f * s * 0.12f, cy + s * 0.2f, cx + f * s * 0.22f, cy + s * 0.28f, pal.accent, s * 0.1f)
        }
        Weapon.SPEAR -> {
            line(cx - f * s * 0.2f, cy + s * 0.45f, cx + f * s * 0.25f, cy - s * 0.9f, Color(0xFF8a6a42), s * 0.1f)
            val tip = Path().apply {
                moveTo(cx + f * s * 0.25f, cy - s * 0.9f)
                lineTo(cx + f * s * 0.16f, cy - s * 1.05f)
                lineTo(cx + f * s * 0.34f, cy - s)
                close()
            }
            fillPath(tip, Color(0xFFd9dce0))
        }
        Weapon.BOW -> {
            val bow = Path().apply {
                arcTo(
                    rect = Rect(cx - f * s * 0.15f, cy - s * 0.75f, cx + f * s * 0.45f, cy + s * 0.35f),
                    startAngleDegrees = if (f > 0) -80f else 100f,
                    sweepAngleDegrees = 160f,
                    forceMoveTo = false
                )
            }
            drawPath(bow, Color(0xFF8a6a42), style = Stroke(width = s * 0.12f))
            line(cx + f * s * 0.05f, cy - s * 0.68f, cx + f * s * 0.05f, cy + s * 0.28f, Color(0xFFe8dcc0), 1.5f)
        }
        Weapon.STAFF -> {
            line(cx, cy + s * 0.4f, cx + f * s * 0.08f, cy - s * 0.85f, Color(0xFF5a4228), s * 0.1f)
            circleAt(cx + f * s * 0.08f, cy - s * 0.9f, s * 0.15f, pal.secondary)
        }
        Weapon.CLUB -> {
            line(cx, cy + s * 0.3f, cx + f * s * 0.15f, cy - s * 0.55f, Color(0xFF6b4a2a), s * 0.22f)
            circleAt(cx + f * s * 0.17f, cy - s * 0.6f, s * 0.18f, Color(0xFF8a6a42))
        }
        Weapon.CLAWS -> {
            for (i in -1..1) {
                line(cx + f * s * 0.35f, cy + s * 0.15f, cx + f * s * (0.55f + i * 0.08f), cy - s * 0.15f, Color(0xFFe8dcc0), 2f)
            }
        }
        Weapon.WHIP -> {
            val whip = Path().apply {
                moveTo(cx, cy + s * 0.2f)
                quadraticBezierTo(cx + f * s * 0.8f, cy, cx + f * s * 0.5f, cy - s * 0.6f)
            }
            drawPath(whip, pal.secondary, style = Stroke(width = s * 0.08f))
        }
    }
}

// ============================================================
//  Held zu Pferde
// ============================================================

fun DrawScope.heroFigure(cx: Float, cy: Float, size: Float, factionId: String?, ownerColor: Color, selected: Boolean) {
    val pal = factionPalette(factionId)
    val s = size * 0.62f
    val groundY = cy + size * 0.38f
    shadow(cx, groundY, s)

    if (selected) {
        drawCircle(Color(0xFFe8b64c), size * 0.58f, Offset(cx, cy + size * 0.1f), style = Stroke(width = 3f))
    }

    val horseBody = Path().apply { addOval(Rect(cx - s * 0.6f, groundY - s * 0.72f, cx + s * 0.45f, groundY - s * 0.28f)) }
    fillPathBrush(horseBody, Brush.verticalGradient(
        listOf(Color(0xFF8a5a2a), Color(0xFF5a3818)), startY = groundY - s * 0.7f, endY = groundY - s * 0.28f
    ))
    for (dx in listOf(-0.45f, -0.15f, 0.15f, 0.4f)) {
        line(cx + dx * s, groundY, cx + dx * s, groundY - s * 0.32f, Color(0xFF5a3818), s * 0.14f)
    }
    circleAt(cx + s * 0.62f, groundY - s * 0.8f, s * 0.2f, Color(0xFF8a5a2a))
    line(cx + s * 0.62f, groundY - s * 0.7f, cx + s * 0.75f, groundY - s * 0.45f, Color(0xFF8a5a2a), s * 0.12f)

    val riderY = groundY - s * 0.75f
    gradRect(cx - s * 0.16f, riderY - s * 0.45f, s * 0.32f, s * 0.45f, pal.primary, pal.dark)
    circleAt(cx, riderY - s * 0.58f, s * 0.17f, pal.secondary)
    line(cx - s * 0.3f, riderY - s * 0.4f, cx - s * 0.3f, riderY + s * 0.25f, Color(0xFF5a4228), s * 0.08f)
    val banner = Path().apply {
        moveTo(cx - s * 0.3f, riderY - s * 0.4f)
        lineTo(cx - s * 0.72f, riderY - s * 0.3f)
        lineTo(cx - s * 0.3f, riderY - s * 0.1f)
        close()
    }
    fillPath(banner, ownerColor)
}

// ============================================================
//  Städte je Fraktion
// ============================================================

fun DrawScope.town(cx: Float, cy: Float, size: Float, factionId: String, ownerColor: Color) {
    val pal = factionPalette(factionId)
    val groundY = cy + size * 0.5f
    shadow(cx, groundY, size * 0.9f)

    val base = Path().apply {
        moveTo(cx - size * 0.8f, groundY)
        lineTo(cx - size * 0.6f, groundY - size * 0.25f)
        lineTo(cx + size * 0.6f, groundY - size * 0.25f)
        lineTo(cx + size * 0.8f, groundY)
        close()
    }
    fillPath(base, pal.dark)

    when {
        factionId.startsWith("sun") -> sunTown(cx, groundY, size, pal)
        factionId.startsWith("ash") -> ashTown(cx, groundY, size, pal)
        factionId.startsWith("mist") -> mistTown(cx, groundY, size, pal)
        factionId.startsWith("thorn") -> thornTown(cx, groundY, size, pal)
        factionId.contains("drachen") || factionId.contains("cult") || factionId.contains("ember") || factionId.contains("vulcan") -> dragonCultTown(cx, groundY, size, pal)
        factionId.contains("pilz") || factionId.contains("spore") || factionId.contains("myco") || factionId.contains("mushroom") -> mushroomTown(cx, groundY, size, pal)
        else -> genericTown(cx, groundY, size, pal)
    }

    line(cx + size * 0.55f, groundY - size * 0.8f, cx + size * 0.55f, groundY - size * 1.7f, Color(0xFF5a4228), size * 0.07f)
    val flag = Path().apply {
        moveTo(cx + size * 0.55f, groundY - size * 1.7f)
        lineTo(cx + size * 0.95f, groundY - size * 1.55f)
        lineTo(cx + size * 0.55f, groundY - size * 1.4f)
        close()
    }
    fillPath(flag, ownerColor)
}

private fun DrawScope.gate(cx: Float, groundY: Float, r: Float, h: Float, color: Color) {
    val p = Path().apply {
        arcTo(rect = Rect(cx - r, groundY - h, cx + r, groundY + 0.0001f), startAngleDegrees = 180f, sweepAngleDegrees = 180f, forceMoveTo = false)
    }
    drawPath(p, color, style = Fill)
}

private fun DrawScope.sunTown(cx: Float, groundY: Float, size: Float, pal: Palette) {
    gradRect(cx - size * 0.45f, groundY - size * 0.7f, size * 0.9f, size * 0.5f, pal.primary, pal.dark)
    tower(cx - size * 0.55f, groundY - size * 0.55f, size * 0.3f, pal, Color(0xFFe8b64c))
    tower(cx + size * 0.25f, groundY - size * 0.55f, size * 0.3f, pal, Color(0xFFe8b64c))
    tower(cx - size * 0.13f, groundY - size * 0.95f, size * 0.36f, pal, Color(0xFFf4d06a))
    gate(cx, groundY, size * 0.12f, size * 0.35f, Color(0xFF5a3818))
    drawCircle(Color(0xFFe8b64c), size * 0.14f, Offset(cx, groundY - size * 1.25f))
}

private fun DrawScope.ashTown(cx: Float, groundY: Float, size: Float, pal: Palette) {
    gradRect(cx - size * 0.5f, groundY - size * 0.65f, size, size * 0.45f, Color(0xFF3a1815), Color(0xFF1f0b09))
    spire(cx - size * 0.6f, groundY - size * 0.5f, size * 0.32f)
    spire(cx + size * 0.28f, groundY - size * 0.5f, size * 0.32f)
    spire(cx - size * 0.16f, groundY - size * 0.95f, size * 0.4f)
    for (i in 0..2) {
        drawCircle(Color(0xFFd94a4a), size * 0.05f, Offset(cx - size * 0.25f + i * size * 0.25f, groundY - size * 0.45f))
    }
    gate(cx, groundY, size * 0.13f, size * 0.32f, Color(0xFFd94a4a))
}

private fun DrawScope.mistTown(cx: Float, groundY: Float, size: Float, pal: Palette) {
    gradRect(cx - size * 0.45f, groundY - size * 0.6f, size * 0.9f, size * 0.4f, Color(0xFF4a4560), Color(0xFF2a2838))
    tower(cx - size * 0.55f, groundY - size * 0.5f, size * 0.28f, pal, Color(0xFF9a7ad9))
    tower(cx + size * 0.25f, groundY - size * 0.5f, size * 0.28f, pal, Color(0xFF9a7ad9))
    val crooked = Path().apply {
        moveTo(cx - size * 0.14f, groundY - size * 0.5f)
        quadraticBezierTo(cx - size * 0.05f, groundY - size * 1.1f, cx + size * 0.1f, groundY - size * 1.15f)
        lineTo(cx + size * 0.16f, groundY - size * 0.5f)
        close()
    }
    fillPathBrush(crooked, Brush.verticalGradient(
        listOf(Color(0xFF4a4560), Color(0xFF2a2838)), startY = groundY - size * 1.15f, endY = groundY - size * 0.5f
    ))
    drawCircle(Color(0x559a7ad9), size * 0.3f, Offset(cx - size * 0.3f, groundY - size * 0.75f))
    drawCircle(Color(0x559a7ad9), size * 0.25f, Offset(cx + size * 0.35f, groundY - size * 0.65f))
    gate(cx, groundY, size * 0.12f, size * 0.3f, Color(0xFF9a7ad9))
}

private fun DrawScope.thornTown(cx: Float, groundY: Float, size: Float, pal: Palette) {
    val trunk = Path().apply {
        moveTo(cx - size * 0.3f, groundY)
        lineTo(cx - size * 0.15f, groundY - size * 0.8f)
        lineTo(cx + size * 0.15f, groundY - size * 0.8f)
        lineTo(cx + size * 0.3f, groundY)
        close()
    }
    fillPathBrush(trunk, Brush.verticalGradient(listOf(Color(0xFF6b4a2a), Color(0xFF4a3018)), startY = groundY - size * 0.8f, endY = groundY))
    val crown = Path().apply { addOval(Rect(cx - size * 0.7f, groundY - size * 1.5f, cx + size * 0.7f, groundY - size * 0.7f)) }
    fillPathBrush(crown, Brush.verticalGradient(listOf(Color(0xFF5aa04a), Color(0xFF2e4223)), startY = groundY - size * 1.5f, endY = groundY - size * 0.7f))
    for (dx in listOf(-0.6f, 0.5f)) {
        val t = Path().apply {
            moveTo(cx + dx * size, groundY - size * 0.4f)
            lineTo(cx + dx * size - size * 0.12f, groundY - size * 0.75f)
            lineTo(cx + dx * size + size * 0.12f, groundY - size * 0.75f)
            close()
        }
        fillPath(t, Color(0xFF4a6b3a))
    }
    gate(cx, groundY, size * 0.1f, size * 0.28f, Color(0xFF8fd964))
}

private fun DrawScope.genericTown(cx: Float, groundY: Float, size: Float, pal: Palette) {
    gradRect(cx - size * 0.45f, groundY - size * 0.6f, size * 0.9f, size * 0.42f, pal.primary, pal.dark)
    tower(cx - size * 0.55f, groundY - size * 0.5f, size * 0.28f, pal, pal.secondary)
    tower(cx + size * 0.25f, groundY - size * 0.5f, size * 0.28f, pal, pal.secondary)
    tower(cx - size * 0.13f, groundY - size * 0.85f, size * 0.32f, pal, pal.secondary)
    gate(cx, groundY, size * 0.12f, size * 0.3f, pal.dark)
}

/** Drachenkult: Vulkanfeste mit Zackenspitzen und Glut. */
private fun DrawScope.dragonCultTown(cx: Float, groundY: Float, size: Float, pal: Palette) {
    gradRect(cx - size * 0.48f, groundY - size * 0.62f, size * 0.96f, size * 0.42f, Color(0xFF4a1a12), Color(0xFF26100a))
    // Zackentürme mit Glutfenster
    for ((dx, w) in listOf(-0.58f to 0.3f, 0.28f to 0.3f, -0.14f to 0.38f)) {
        val p = Path().apply {
            moveTo(cx + dx * size, groundY - size * 0.5f)
            lineTo(cx + dx * size - w * size * 0.5f, groundY - size * 0.5f)
            lineTo(cx + dx * size, groundY - size * 1.35f)
            lineTo(cx + dx * size + w * size * 0.5f, groundY - size * 0.5f)
            close()
        }
        fillPathBrush(p, Brush.verticalGradient(listOf(Color(0xFF6a2418), Color(0xFF26100a)), startY = groundY - size * 1.35f, endY = groundY - size * 0.5f))
        drawCircle(Color(0xFFd94a2a), size * 0.05f, Offset(cx + dx * size, groundY - size * 0.7f))
    }
    // Glutgruben-Tor + Feuerschein
    gate(cx, groundY, size * 0.13f, size * 0.34f, Color(0xFFd94a2a))
    drawCircle(Color(0x44ffb03a), size * 0.3f, Offset(cx, groundY - size * 0.3f))
    // Drachen-Silhouette über dem Hauptturm
    val drake = Path().apply {
        moveTo(cx - size * 0.3f, groundY - size * 1.45f)
        quadraticBezierTo(cx, groundY - size * 1.7f, cx + size * 0.3f, groundY - size * 1.45f)
        lineTo(cx + size * 0.2f, groundY - size * 1.5f)
        lineTo(cx, groundY - size * 1.55f)
        lineTo(cx - size * 0.2f, groundY - size * 1.5f)
        close()
    }
    fillPath(drake, Color(0xFFd94a2a))
}

/** Pilzwald: lebende Riesenpilz-Burg. */
private fun DrawScope.mushroomTown(cx: Float, groundY: Float, size: Float, pal: Palette) {
    fun mushroom(dx: Float, w: Float, h: Float, capColor: Color) {
        // Stiel
        gradRect(cx + dx * size - w * size * 0.16f, groundY - h * size, w * size * 0.32f, h * size, Color(0xFFd9c8b0), Color(0xFFb0a08a))
        // Kappe (Halbkugel) mit Punkten
        val cap = Path().apply {
            arcTo(rect = Rect(cx + dx * size - w * size * 0.5f, groundY - h * size - w * size * 0.5f, cx + dx * size + w * size * 0.5f, groundY - h * size + 0.0001f), startAngleDegrees = 180f, sweepAngleDegrees = 180f, forceMoveTo = false)
        }
        fillPathBrush(cap, Brush.verticalGradient(listOf(capColor, capColor.copy(alpha = 0.6f)), startY = groundY - h * size - w * size * 0.5f, endY = groundY - h * size))
        drawCircle(Color(0xFFf4e8c0), w * size * 0.07f, Offset(cx + dx * size - w * size * 0.25f, groundY - h * size - w * size * 0.25f))
        drawCircle(Color(0xFFf4e8c0), w * size * 0.05f, Offset(cx + dx * size + w * size * 0.15f, groundY - h * size - w * size * 0.2f))
    }
    mushroom(-0.45f, 0.55f, 0.75f, pal.primary)
    mushroom(0.42f, 0.5f, 0.68f, pal.primary)
    mushroom(-0.02f, 0.8f, 1.1f, pal.secondary)
    gate(cx, groundY, size * 0.11f, size * 0.3f, pal.accent)
    // Sporen-Wölkchen
    drawCircle(Color(0x44b47ad9), size * 0.18f, Offset(cx - size * 0.55f, groundY - size * 0.9f))
    drawCircle(Color(0x44b47ad9), size * 0.14f, Offset(cx + size * 0.5f, groundY - size * 0.75f))
}

private fun DrawScope.tower(x: Float, y: Float, w: Float, pal: Palette, roofColor: Color) {
    gradRect(x, y - w * 1.2f, w, w * 1.2f, pal.primary, pal.dark)
    val roof = Path().apply {
        moveTo(x - w * 0.15f, y - w * 1.2f)
        lineTo(x + w * 0.5f, y - w * 1.2f)
        lineTo(x + w * 0.175f, y - w * 1.75f)
        close()
    }
    fillPath(roof, roofColor)
}

private fun DrawScope.spire(x: Float, y: Float, w: Float) {
    val p = Path().apply {
        moveTo(x, y - w * 2.2f)
        lineTo(x + w * 0.6f, y)
        lineTo(x - w * 0.6f, y)
        close()
    }
    fillPathBrush(p, Brush.verticalGradient(listOf(Color(0xFF5a2a20), Color(0xFF1f0b09)), startY = y - w * 2.2f, endY = y))
    drawCircle(Color(0xFFd94a4a), w * 0.1f, Offset(x, y - w * 2.1f))
}

// ============================================================
//  Minen je Ressource
// ============================================================

fun DrawScope.mine(cx: Float, cy: Float, size: Float, resource: Resource?, ownerColor: Color?) {
    val groundY = cy + size * 0.35f
    shadow(cx, groundY, size * 0.55f)
    when (resource) {
        Resource.GOLD -> {
            val mound = Path().apply {
                moveTo(cx - size * 0.55f, groundY)
                quadraticBezierTo(cx, groundY - size * 0.9f, cx + size * 0.55f, groundY)
                close()
            }
            fillPathBrush(mound, Brush.verticalGradient(listOf(Color(0xFF8a6a42), Color(0xFF5a4228)), startY = groundY - size * 0.9f, endY = groundY))
            drawCircle(Color(0xFFe8b64c), size * 0.12f, Offset(cx - size * 0.2f, groundY - size * 0.3f))
            drawCircle(Color(0xFFe8b64c), size * 0.09f, Offset(cx + size * 0.18f, groundY - size * 0.2f))
            drawCircle(Color(0xFFe8b64c), size * 0.08f, Offset(cx + size * 0.05f, groundY - size * 0.45f))
        }
        Resource.WOOD -> {
            for (i in 0..2) {
                circleAt(cx - size * 0.1f + i * size * 0.22f, groundY - size * 0.15f - (if (i == 1) size * 0.18f else 0f), size * 0.13f, Color(0xFF8a5a2a))
            }
            line(cx + size * 0.3f, groundY - size * 0.6f, cx + size * 0.5f, groundY - size * 0.35f, Color(0xFFc2ccd4), size * 0.08f)
        }
        Resource.ORE -> {
            val rock = Path().apply {
                moveTo(cx - size * 0.5f, groundY)
                lineTo(cx - size * 0.35f, groundY - size * 0.55f)
                lineTo(cx, groundY - size * 0.7f)
                lineTo(cx + size * 0.4f, groundY - size * 0.35f)
                lineTo(cx + size * 0.5f, groundY)
                close()
            }
            fillPathBrush(rock, Brush.verticalGradient(listOf(Color(0xFF8a8a8a), Color(0xFF555555)), startY = groundY - size * 0.7f, endY = groundY))
            line(cx + size * 0.2f, groundY - size * 0.8f, cx + size * 0.42f, groundY - size * 0.55f, Color(0xFF8a6a42), size * 0.07f)
            line(cx + size * 0.14f, groundY - size * 0.72f, cx + size * 0.5f, groundY - size * 0.85f, Color(0xFFc2ccd4), size * 0.09f)
        }
        Resource.CRYSTAL -> crystalCluster(cx, groundY, size, Color(0xFF9a7ad9))
        Resource.GEMS -> {
            crystalCluster(cx, groundY, size, Color(0xFF4ad9c0))
            drawCircle(Color(0xFFd94a6a), size * 0.07f, Offset(cx + size * 0.3f, groundY - size * 0.2f))
        }
        Resource.AETHER -> {
            gradRect(cx - size * 0.12f, groundY - size * 0.6f, size * 0.24f, size * 0.6f, Color(0xFFa8a8b8), Color(0xFF6a6a7a))
            drawCircle(Color(0x446ad9e8), size * 0.3f, Offset(cx, groundY - size * 0.75f))
            circleAt(cx, groundY - size * 0.75f, size * 0.17f, Color(0xFF6ad9e8))
        }
        null -> {}
    }
    if (ownerColor != null) {
        drawCircle(ownerColor, size * 0.12f, Offset(cx + size * 0.45f, cy - size * 0.45f))
        drawCircle(Color(0xFF1b140e), size * 0.06f, Offset(cx + size * 0.45f, cy - size * 0.45f))
    }
}

private fun DrawScope.crystalCluster(cx: Float, groundY: Float, size: Float, color: Color) {
    fun spike(dx: Float, h: Float, w: Float) {
        val p = Path().apply {
            moveTo(cx + dx, groundY)
            lineTo(cx + dx - w, groundY)
            lineTo(cx + dx - w * 0.2f, groundY - h)
            close()
        }
        fillPathBrush(p, Brush.verticalGradient(listOf(color, color.copy(alpha = 0.5f)), startY = groundY - h, endY = groundY))
    }
    spike(-size * 0.25f, size * 0.55f, size * 0.12f)
    spike(size * 0.05f, size * 0.8f, size * 0.15f)
    spike(size * 0.3f, size * 0.45f, size * 0.1f)
}

// ============================================================
//  Rohstoffhaufen, Truhe, Artefakt, Wächter
// ============================================================

fun DrawScope.pile(cx: Float, cy: Float, size: Float, resource: Resource) {
    val groundY = cy + size * 0.35f
    shadow(cx, groundY, size * 0.45f)
    when (resource) {
        Resource.GOLD -> {
            for (i in 0..4) {
                val angle = i * 1.3f
                drawCircle(Color(0xFFe8b64c), size * 0.11f, Offset(
                    cx + sin(angle) * size * 0.18f,
                    groundY - size * 0.12f - abs(sin(angle)) * size * 0.1f
                ))
            }
            drawCircle(Color(0xFFf4d06a), size * 0.1f, Offset(cx, groundY - size * 0.28f))
        }
        Resource.WOOD -> {
            for (i in 0..2) circleAt(cx - size * 0.15f + i * size * 0.18f, groundY - size * 0.12f, size * 0.11f, Color(0xFF8a5a2a))
            circleAt(cx, groundY - size * 0.3f, size * 0.11f, Color(0xFF6a4218))
        }
        Resource.ORE -> {
            drawCircle(Color(0xFF7a7a7a), size * 0.16f, Offset(cx, groundY - size * 0.12f))
            drawCircle(Color(0xFF9a9a9a), size * 0.12f, Offset(cx + size * 0.2f, groundY - size * 0.08f))
            drawCircle(Color(0xFF6a6a6a), size * 0.1f, Offset(cx - size * 0.2f, groundY - size * 0.05f))
        }
        Resource.CRYSTAL -> crystalCluster(cx, groundY, size * 0.8f, Color(0xFF9a7ad9))
        Resource.GEMS -> {
            drawCircle(Color(0xFF4ad9c0), size * 0.12f, Offset(cx - size * 0.1f, groundY - size * 0.15f))
            drawCircle(Color(0xFFd94a6a), size * 0.12f, Offset(cx + size * 0.12f, groundY - size * 0.1f))
            drawCircle(Color(0xFFe8b64c), size * 0.1f, Offset(cx, groundY - size * 0.32f))
        }
        Resource.AETHER -> {
            drawCircle(Color(0x446ad9e8), size * 0.3f, Offset(cx, groundY - size * 0.2f))
            circleAt(cx, groundY - size * 0.2f, size * 0.16f, Color(0xFF6ad9e8))
        }
    }
}

fun DrawScope.chest(cx: Float, cy: Float, size: Float) {
    val groundY = cy + size * 0.35f
    shadow(cx, groundY, size * 0.5f)
    gradRect(cx - size * 0.4f, groundY - size * 0.35f, size * 0.8f, size * 0.35f, Color(0xFF8a5a2a), Color(0xFF5a3818))
    val lid = Path().apply {
        arcTo(rect = Rect(cx - size * 0.4f, groundY - size * 0.95f, cx + size * 0.4f, groundY - size * 0.25f), startAngleDegrees = 180f, sweepAngleDegrees = 180f, forceMoveTo = false)
    }
    fillPathBrush(lid, Brush.verticalGradient(listOf(Color(0xFFa86a32), Color(0xFF7a4a20)), startY = groundY - size * 0.95f, endY = groundY - size * 0.25f))
    line(cx, groundY - size * 0.95f, cx, groundY, Color(0xFFe8b64c), size * 0.08f)
    drawCircle(Color(0xFFe8b64c), size * 0.09f, Offset(cx, groundY - size * 0.4f))
}

fun DrawScope.artifactIcon(cx: Float, cy: Float, size: Float, slot: String?, rarity: String?) {
    val glow = when (rarity) {
        "RELIC" -> Color(0xFFe8b64c); "MAJOR" -> Color(0xFF9a7ad9)
        "MEDIUM" -> Color(0xFF4ad9c0); else -> Color(0xFFa89877)
    }
    val groundY = cy + size * 0.3f
    shadow(cx, groundY, size * 0.4f)
    drawCircle(glow.copy(alpha = 0.35f), size * 0.45f, Offset(cx, cy - size * 0.05f))
    when (slot) {
        "WEAPON" -> {
            line(cx, cy + size * 0.25f, cx, cy - size * 0.4f, Color(0xFFd9dce0), size * 0.12f)
            line(cx - size * 0.18f, cy + size * 0.05f, cx + size * 0.18f, cy + size * 0.12f, glow, size * 0.08f)
        }
        "ARMOR" -> {
            val shield = Path().apply {
                moveTo(cx - size * 0.25f, cy - size * 0.35f)
                lineTo(cx + size * 0.25f, cy - size * 0.35f)
                lineTo(cx + size * 0.2f, cy + size * 0.2f)
                lineTo(cx, cy + size * 0.4f)
                lineTo(cx - size * 0.2f, cy + size * 0.2f)
                close()
            }
            fillPathBrush(shield, Brush.verticalGradient(listOf(Color(0xFFb0b8c2), Color(0xFF6a7280)), startY = cy - size * 0.35f, endY = cy + size * 0.4f))
            drawCircle(glow, size * 0.08f, Offset(cx, cy - size * 0.05f))
        }
        "HEAD" -> {
            val helm = Path().apply {
                arcTo(rect = Rect(cx - size * 0.22f, cy - size * 0.35f, cx + size * 0.22f, cy + size * 0.2f), startAngleDegrees = 180f, sweepAngleDegrees = 180f, forceMoveTo = false)
            }
            fillPath(helm, Color(0xFFb0b8c2))
            line(cx - size * 0.22f, cy + size * 0.15f, cx + size * 0.22f, cy + size * 0.15f, Color(0xFFb0b8c2), size * 0.1f)
            drawCircle(glow, size * 0.07f, Offset(cx - size * 0.1f, cy))
            drawCircle(glow, size * 0.07f, Offset(cx + size * 0.1f, cy))
        }
        "RING" -> {
            drawCircle(Color(0xFFe8b64c), size * 0.2f, Offset(cx, cy), style = Stroke(width = size * 0.09f))
            drawCircle(glow, size * 0.09f, Offset(cx, cy - size * 0.22f))
        }
        "NECK" -> {
            line(cx - size * 0.15f, cy - size * 0.3f, cx, cy - size * 0.05f, Color(0xFFc9a34a), size * 0.06f)
            line(cx + size * 0.15f, cy - size * 0.3f, cx, cy - size * 0.05f, Color(0xFFc9a34a), size * 0.06f)
            drawCircle(glow, size * 0.11f, Offset(cx, cy + size * 0.08f))
        }
        "BOOTS" -> {
            gradRect(cx - size * 0.2f, cy - size * 0.1f, size * 0.4f, size * 0.25f, glow, Color(0xFF5a3818))
            gradRect(cx - size * 0.2f, cy - size * 0.35f, size * 0.28f, size * 0.3f, Color(0xFF8a5a2a), Color(0xFF5a3818))
        }
        else -> {
            circleAt(cx, cy, size * 0.2f, glow)
            drawCircle(Color(0x44ffffff), size * 0.08f, Offset(cx - size * 0.06f, cy - size * 0.06f))
        }
    }
}

/** Wächter-Posten: Kreatur + Warnbanner. */
fun DrawScope.guard(cx: Float, cy: Float, size: Float, creatureId: String?, content: GameContent) {
    creatureFigure(cx, cy, size, creatureId ?: "n_ogre", content)
    line(cx + size * 0.45f, cy - size * 0.1f, cx + size * 0.45f, cy - size * 0.75f, Color(0xFF3a2818), size * 0.06f)
    val warn = Path().apply {
        moveTo(cx + size * 0.45f, cy - size * 0.75f)
        lineTo(cx + size * 0.8f, cy - size * 0.6f)
        lineTo(cx + size * 0.45f, cy - size * 0.45f)
        close()
    }
    fillPath(warn, Color(0xFFc85a3c))
}

// ============================================================
//  Bank, Lernstein, Windmühle, Belagerungsmauer
// ============================================================

/** Kreaturenbank: Steingewölbe mit Goldhaufen. */
fun DrawScope.bank(cx: Float, cy: Float, size: Float) {
    val groundY = cy + size * 0.4f
    shadow(cx, groundY, size * 0.55f)
    // Gewölbe
    val vault = Path().apply {
        moveTo(cx - size * 0.5f, groundY)
        quadraticBezierTo(cx - size * 0.55f, groundY - size * 0.9f, cx, groundY - size * 1.0f)
        quadraticBezierTo(cx + size * 0.55f, groundY - size * 0.9f, cx + size * 0.5f, groundY)
        close()
    }
    fillPathBrush(vault, Brush.verticalGradient(listOf(Color(0xFF7a7a82), Color(0xFF44444c)), startY = groundY - size, endY = groundY))
    // Gold im Eingang
    drawCircle(Color(0xFFe8b64c), size * 0.1f, Offset(cx - size * 0.12f, groundY - size * 0.2f))
    drawCircle(Color(0xFFf4d06a), size * 0.13f, Offset(cx + size * 0.05f, groundY - size * 0.22f))
    drawCircle(Color(0xFFe8b64c), size * 0.09f, Offset(cx + size * 0.22f, groundY - size * 0.18f))
    // Gitterstäbe
    for (i in -1..1) {
        line(cx + i * size * 0.18f, groundY, cx + i * size * 0.18f, groundY - size * 0.55f, Color(0xFF2a2a30), size * 0.05f)
    }
}

/** Lernstein: Runen-Obelisk mit Glut. */
fun DrawScope.shrine(cx: Float, cy: Float, size: Float) {
    val groundY = cy + size * 0.4f
    shadow(cx, groundY, size * 0.4f)
    // Obelisk
    val obelisk = Path().apply {
        moveTo(cx - size * 0.18f, groundY)
        lineTo(cx - size * 0.12f, groundY - size * 1.0f)
        lineTo(cx, groundY - size * 1.2f)
        lineTo(cx + size * 0.12f, groundY - size * 1.0f)
        lineTo(cx + size * 0.18f, groundY)
        close()
    }
    fillPathBrush(obelisk, Brush.verticalGradient(listOf(Color(0xFF5a6a7a), Color(0xFF2e3a48)), startY = groundY - size * 1.2f, endY = groundY))
    // Leuchtrune
    drawCircle(Color(0x446ad9e8), size * 0.22f, Offset(cx, groundY - size * 0.75f))
    line(cx - size * 0.07f, groundY - size * 0.68f, cx + size * 0.07f, groundY - size * 0.68f, Color(0xFF6ad9e8), 3f)
    line(cx, groundY - size * 0.82f, cx, groundY - size * 0.62f, Color(0xFF6ad9e8), 3f)
}

/** Windmühle: Turm mit Flügeln. */
fun DrawScope.windmill(cx: Float, cy: Float, size: Float) {
    val groundY = cy + size * 0.4f
    shadow(cx, groundY, size * 0.5f)
    // Turm
    gradRect(cx - size * 0.16f, groundY - size * 0.8f, size * 0.32f, size * 0.8f, Color(0xFFc9b8a0), Color(0xFF8a7a62))
    // Kegel-Dach
    val roof = Path().apply {
        moveTo(cx - size * 0.22f, groundY - size * 0.8f)
        lineTo(cx, groundY - size * 1.05f)
        lineTo(cx + size * 0.22f, groundY - size * 0.8f)
        close()
    }
    fillPath(roof, Color(0xFF6b4a2a))
    // Flügel (X)
    val hub = Offset(cx, groundY - size * 0.72f)
    for (dx in listOf(-1f, 1f)) {
        line(hub.x, hub.y, hub.x + dx * size * 0.55f, hub.y - size * 0.5f, Color(0xFFd9c8a0), size * 0.1f)
        line(hub.x, hub.y, hub.x + dx * size * 0.55f, hub.y + size * 0.5f, Color(0xFFd9c8a0), size * 0.1f)
    }
    circleAt(hub.x, hub.y, size * 0.07f, Color(0xFF5a3818))
}

/** Mauer-/Tor-Segment im Schlachtfeld zeichnen (x-Spalte 6). */
fun DrawScope.siegeWallHex(cx: Float, cy: Float, hex: Float, isGate: Boolean, hp: Int, hpMax: Int) {
    val w = hex * 1.35f
    val h = hex * 1.5f
    val top = cy - h / 2
    if (hp <= 0) {
        // Trümmer
        drawCircle(Color(0xFF6a6a6a), w * 0.18f, Offset(cx - w * 0.2f, cy + h * 0.25f))
        drawCircle(Color(0xFF555555), w * 0.14f, Offset(cx + w * 0.15f, cy + h * 0.3f))
        drawCircle(Color(0xFF7a7a7a), w * 0.1f, Offset(cx, cy + h * 0.1f))
        return
    }
    if (isGate) {
        // Holztor mit Metallbändern
        fillPathBrush(
            Path().apply { addRect(Rect(cx - w / 2, top + h * 0.15f, cx + w / 2, cy + h / 2)) },
            Brush.verticalGradient(listOf(Color(0xFF8a5a2a), Color(0xFF5a3818)), startY = top + h * 0.15f, endY = cy + h / 2)
        )
        line(cx, top + h * 0.2f, cx, cy + h / 2, Color(0xFFc2ccd4), 3f)
        line(cx - w / 2, cy, cx + w / 2, cy, Color(0xFFc2ccd4), 3f)
        // Torbogen oben
        drawPath(
            Path().apply {
                arcTo(rect = Rect(cx - w / 2, top, cx + w / 2, top + h * 0.4f), startAngleDegrees = 180f, sweepAngleDegrees = 180f, forceMoveTo = false)
            },
            Color(0xFF7a7a82), style = Fill
        )
    } else {
        // Steinmauer mit Fugen
        fillPathBrush(
            Path().apply { addRect(Rect(cx - w / 2, top + h * 0.1f, cx + w / 2, cy + h / 2)) },
            Brush.verticalGradient(listOf(Color(0xFF9a9aa2), Color(0xFF5a5a62)), startY = top + h * 0.1f, endY = cy + h / 2)
        )
        line(cx - w / 2, cy - h * 0.15f, cx + w / 2, cy - h * 0.15f, Color(0xFF44444c), 1.5f)
        line(cx - w / 2, cy + h * 0.1f, cx + w / 2, cy + h * 0.1f, Color(0xFF44444c), 1.5f)
        line(cx - w * 0.15f, cy - h * 0.15f, cx - w * 0.05f, cy + h * 0.1f, Color(0xFF44444c), 1.5f)
        line(cx + w * 0.05f, cy - h * 0.15f, cx + w * 0.15f, cy + h * 0.1f, Color(0xFF44444c), 1.5f)
        // Zinnen oben
        for (i in -1..1) {
            rect(cx + i * w * 0.3f - w * 0.08f, top, w * 0.16f, h * 0.12f, Color(0xFF8a8a92))
        }
    }
    // HP-Anzeige
    if (hp < hpMax) {
        drawRect(Color(0xFF553322), topLeft = Offset(cx - w / 2, cy + h / 2 + 2f), size = Size(w, 4f))
        drawRect(Color(0xFFc8b23c), topLeft = Offset(cx - w / 2, cy + h / 2 + 2f), size = Size(w * hp / hpMax, 4f))
    }
}

/** Schlachtfeld-Hex mit Bevel. */
fun DrawScope.battleHex(cx: Float, cy: Float, size: Float) {
    val path = hexPath(cx, cy, size)
    fillPathBrush(path, Brush.verticalGradient(listOf(Color(0xFF3d4a2e), Color(0xFF2a3320)), startY = cy - size, endY = cy + size))
    drawPath(hexPath(cx, cy + 0.9f, size), Color(0x32000000), style = Stroke(width = 1.6f))
    drawPath(hexPath(cx, cy - 0.9f, size), Color(0x26FFFFFF), style = Stroke(width = 1.6f))
}

/** Podest unter einer Kampffigur (Seitenfarbe, aktiv = Goldring). */
fun DrawScope.podest(cx: Float, cy: Float, r: Float, sideColor: Color, active: Boolean, pulse: Float = 1f) {
    drawOval(Color(0x55000000), topLeft = Offset(cx - r * 1.05f, cy - r * 0.4f), size = Size(r * 2.1f, r * 0.8f))
    drawOval(
        brush = Brush.verticalGradient(
            listOf(sideColor.copy(alpha = 0.9f), sideColor.copy(alpha = 0.35f)),
            startY = cy - r * 0.35f, endY = cy + r * 0.35f
        ),
        topLeft = Offset(cx - r, cy - r * 0.35f),
        size = Size(r * 2, r * 0.7f)
    )
    if (active) {
        drawOval(
            Color(0xFFe8b64c),
            topLeft = Offset(cx - r * pulse, cy - r * 0.35f * pulse),
            size = Size(r * 2 * pulse, r * 0.7f * pulse),
            style = Stroke(width = 3f)
        )
    }
}

/** Hex-Markierung für Ziele. */
fun DrawScope.targetHex(cx: Float, cy: Float, size: Float, color: Color) {
    drawPath(hexPath(cx, cy, size * 0.92f), color.copy(alpha = 0.3f))
    drawPath(hexPath(cx, cy, size * 0.92f), color, style = Stroke(width = 2.5f))
}

/** AoC-Festung: Steinturm mit Zinnen + Besitzer-Fahne. */
fun DrawScope.fortress(cx: Float, cy: Float, size: Float, ownerColor: Color?) {
    val groundY = cy + size * 0.4f
    shadow(cx, groundY, size * 0.6f)
    // Turmkörper
    gradRect(cx - size * 0.28f, groundY - size * 0.95f, size * 0.56f, size * 0.95f, Color(0xFF9a9aa2), Color(0xFF5a5a62))
    // Zinnen
    for (i in -1..1) {
        rect(cx + i * size * 0.2f - size * 0.08f, groundY - size * 1.08f, size * 0.16f, size * 0.13f, Color(0xFF8a8a92))
    }
    // Fenster + Tor
    drawCircle(Color(0xFF22180c), size * 0.06f, Offset(cx, groundY - size * 0.6f))
    rect(cx - size * 0.1f, groundY - size * 0.3f, size * 0.2f, size * 0.3f, Color(0xFF3a2818))
    // Besitzer-Fahne
    line(cx + size * 0.28f, groundY - size * 1.0f, cx + size * 0.28f, groundY - size * 1.55f, Color(0xFF5a4228), size * 0.06f)
    val flag = Path().apply {
        moveTo(cx + size * 0.28f, groundY - size * 1.55f)
        lineTo(cx + size * 0.62f, groundY - size * 1.42f)
        lineTo(cx + size * 0.28f, groundY - size * 1.29f)
        close()
    }
    fillPath(flag, ownerColor ?: Color(0xFFb0a89a))
}

/** Träne der Ascha: leuchtender Kristallmonolith mit Strahlen. */
fun DrawScope.tearOfAsha(cx: Float, cy: Float, size: Float) {
    val groundY = cy + size * 0.4f
    shadow(cx, groundY, size * 0.5f)
    // Strahlenaura
    drawCircle(Color(0x336ad9e8), size * 0.75f, Offset(cx, groundY - size * 0.8f))
    for (i in 0..5) {
        val ang = i * kotlin.math.PI.toFloat() / 3f
        line(
            cx + sin(ang) * size * 0.45f, groundY - size * 0.8f - kotlin.math.cos(ang) * size * 0.45f,
            cx + sin(ang) * size * 0.7f, groundY - size * 0.8f - kotlin.math.cos(ang) * size * 0.7f,
            Color(0x886ad9e8), 2f
        )
    }
    // Monolith (Tropfenform)
    val p = Path().apply {
        moveTo(cx, groundY - size * 1.7f)
        quadraticBezierTo(cx + size * 0.32f, groundY - size * 1.0f, cx + size * 0.16f, groundY)
        lineTo(cx - size * 0.16f, groundY)
        quadraticBezierTo(cx - size * 0.32f, groundY - size, cx, groundY - size * 1.7f)
        close()
    }
    fillPathBrush(p, Brush.verticalGradient(listOf(Color(0xFFa8ecf4), Color(0xFF2a6a9a)), startY = groundY - size * 1.7f, endY = groundY))
    // Funke im Kern
    drawCircle(Color(0xEEffffff), size * 0.09f, Offset(cx, groundY - size * 0.9f))
}

@Composable
fun CreatureIcon(creatureId: String, content: GameContent, sizeDp: Dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val s = sizeDp.toPx()
        creatureFigure(s / 2f, s / 2f + s * 0.1f, s, creatureId, content)
    }
}

// ============================================================
//  Hauptmenü-Backdrop: Nachthimmel, Mond, Berge, Nadelwald
// ============================================================

@Composable
fun MenuBackdrop() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // Nachthimmel
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0xFF0d1420), Color(0xFF16233a), Color(0xFF1d2b3a)),
                startY = 0f, endY = h
            )
        )
        // Sterne (deterministisch)
        val rnd = java.util.Random(7)
        repeat(60) {
            val sx = rnd.nextFloat() * w
            val sy = rnd.nextFloat() * h * 0.55f
            val r = rnd.nextFloat() * 1.6f + 0.5f
            drawCircle(Color(0xFFdce8f4).copy(alpha = 0.15f + rnd.nextFloat() * 0.6f), r, Offset(sx, sy))
        }
        // Mond
        val moon = Offset(w * 0.82f, h * 0.12f)
        drawCircle(Color(0x22f4e8c0), w * 0.09f, moon)
        drawCircle(Color(0xFFf4e8c0), w * 0.05f, moon)
        drawCircle(Color(0xFF16233a), w * 0.012f, Offset(moon.x + w * 0.02f, moon.y - w * 0.015f))
        // Berge: 3 Silhouetten-Ebenen
        fun ridge(baseY: Float, height: Float, color: Color, seed: Int) {
            val r = java.util.Random(seed.toLong())
            val p = Path().apply {
                moveTo(-20f, h)
                var x = -20f
                var y = baseY
                while (x < w + 40f) {
                    lineTo(x, y)
                    x += w * (0.06f + r.nextFloat() * 0.1f)
                    y = baseY - r.nextFloat() * height
                }
                lineTo(w + 20f, h)
                close()
            }
            drawPath(p, color)
        }
        ridge(h * 0.58f, h * 0.16f, Color(0xFF243447), 11)
        ridge(h * 0.66f, h * 0.14f, Color(0xFF1c2a3a), 22)
        ridge(h * 0.74f, h * 0.11f, Color(0xFF14202e), 33)
        // Nadelwald-Silhouette vorne
        fun pines(baseY: Float, treeH: Float, color: Color, seed: Int) {
            val r = java.util.Random(seed.toLong())
            var x = -10f
            while (x < w + 20f) {
                val th = treeH * (0.7f + r.nextFloat() * 0.6f)
                val tw = th * 0.42f
                val p = Path().apply {
                    moveTo(x, baseY)
                    lineTo(x + tw / 2, baseY - th)
                    lineTo(x + tw, baseY)
                    close()
                }
                drawPath(p, color)
                x += tw * 0.8f
            }
        }
        pines(h * 0.94f, h * 0.14f, Color(0xFF0e1810), 44)
        pines(h * 1.0f, h * 0.1f, Color(0xFF091009), 55)
        // Boden
        drawRect(Color(0xFF091009), topLeft = Offset(0f, h * 0.97f), size = Size(w, h * 0.03f))
    }
}
