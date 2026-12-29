package com.eldoria.warlords.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/**
 * PNG-Sprite-Pipeline („High-Res-Grafikpfad").
 *
 * Grafiken aus  app/src/main/assets/sprites/<kategorie>/<name>.png  ersetzen die
 * prozeduralen Vektor-Figuren. Fehlt eine Datei, greift automatisch der
 * prozedurale Fallback aus Art.kt – die App läuft also ohne Assets weiter.
 *
 * Erzeugung der Assets per Bild-KI: siehe GRAPHICS_PROMPT.md
 * (Stil, Prompt-Vorlagen, Specs, Ablageorte – gleicher Workflow wie die
 * Content-Packs über CONTENT_PROMPT.md).
 *
 * Kategorien:
 *   sprites/creatures/<creatureId>.png   – Kampffiguren & Wächter (z. B. sun_paladin.png)
 *   sprites/map/<name>.png               – Karten-Sprites (town_<factionId>, hero_<factionId>,
 *                                          mine, chest, artifact, bank, shrine, wheel, fort, tear, pile)
 */
object SpriteAssets {

    private val cache = HashMap<String, ImageBitmap?>()
    private var appContext: Context? = null

    /** Einmal beim App-Start initialisieren (ApplicationContext wird gecacht). */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** Kreaturen-Sprite (Kampf, Wächter, Armeen-Vorschau). Null = prozedural zeichnen. */
    fun creature(id: String?): ImageBitmap? = id?.let { load("creatures/$it") }

    /** Karten-Sprite (Städte, Helden, Objekte). Null = prozedural zeichnen. */
    fun mapSprite(name: String): ImageBitmap? = load("map/$name")

    private fun load(path: String): ImageBitmap? {
        if (cache.containsKey(path)) return cache[path]
        val bmp = runCatching {
            appContext?.assets?.open("sprites/$path.png")?.use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
        cache[path] = bmp
        return bmp
    }

    /** Alle gecachten Sprites freigeben (z. B. bei Content-Reload). */
    fun clear() = cache.clear()
}

/**
 * Zeichnet ein Sprite-Bitmap bodenverankert (Füße-Prinzip: Unterkante = groundY),
 * inklusive weichem Bodenschatten. Liefert false, wenn kein Asset existiert –
 * dann sollte der Aufrufer den prozeduralen Fallback zeichnen.
 *
 * @param h    Bildhöhe in px (Breite folgt aus dem Seitenverhältnis des Assets)
 * @param facing 1 = nach rechts, -1 = nach links (Spiegelung)
 */
fun DrawScope.drawSprite(
    bmp: ImageBitmap,
    cx: Float,
    groundY: Float,
    h: Float,
    facing: Float = 1f,
    alpha: Float = 1f
) {
    val w = h * (bmp.width.toFloat() / bmp.height.toFloat())
    shadow(cx, groundY, w * 0.38f, w * 0.13f, 0.38f)
    val left = (cx - w / 2f).roundToInt()
    val top = (groundY - h).roundToInt()
    if (facing < 0f) {
        scale(-1f, 1f, pivot = Offset(cx, groundY)) {
            drawImage(
                bmp,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bmp.width, bmp.height),
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                alpha = alpha
            )
        }
    } else {
        drawImage(
            bmp,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bmp.width, bmp.height),
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(w.roundToInt(), h.roundToInt()),
            alpha = alpha
        )
    }
}

/** Bitmap-Passende Zielgröße (Seitenverhältnis beachten, Maximalhöhe einhalten). */
fun spriteSize(bmp: ImageBitmap, h: Float): Size {
    val w = h * (bmp.width.toFloat() / bmp.height.toFloat())
    return Size(w, h)
}
