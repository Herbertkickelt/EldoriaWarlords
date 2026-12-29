package com.eldoria.warlords.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Roundtrip-Test der kompletten Tap-Kette:
 * Kachel -> Weltzentrum -> Screen (Kamera-Transform) -> Welt (Inverse) -> Pick.
 * Exakt die Mathematik aus MapScreen/MyHomArt (Flach-Tilt, Weltzentren-Kamera).
 */
class HexMathPickTest {

    private val r = 46f
    private val tilt = 0.72f
    private val mapW = 40
    private val mapH = 30
    private val viewW = 1080f
    private val viewH = 2030f

    @Test
    fun `Kachel-Position ist deterministisch und im Kartenrahmen`() {
        for (y in 0 until mapH) {
            for (x in 0 until mapW) {
                val (px, py) = HexMath.hexCenterTilt(x, y, r, tilt)
                assertTrue("x=$x y=$y px=$px", px > 0f && px < (mapW + 1f) * r * 1.7320508f)
                assertTrue("x=$x y=$y py=$py", py > 0f && py < (mapH * r * 1.5f + 2f * r) * tilt)
            }
        }
    }

    @Test
    fun `Roundtrip Kachel Screen Welt Pick liefert dieselbe Kachel`() {
        val cameras = listOf(0f to 0f, 1613.5f to 761.8f, -500f to 300f, 3200f to 1500f)
        val zooms = listOf(0.15f, 0.32f, 1f, 2.5f)
        val tiles = listOf(
            Hex(0, 0), Hex(39, 29), Hex(19, 15), Hex(5, 21), Hex(33, 4),
            Hex(0, 29), Hex(39, 0), Hex(7, 1), Hex(8, 2)
        )
        for (hex in tiles) {
            val (wx, wy) = HexMath.hexCenterTilt(hex.x, hex.y, r, tilt)
            for (cam in cameras) {
                for (zoom in zooms) {
                    // Zeichnen: Screen = (Welt - Kamera) * Zoom + Mitte
                    val sx = (wx - cam.first) * zoom + viewW / 2f
                    val sy = (wy - cam.second) * zoom + viewH / 2f
                    // Inverse (pickHex)
                    val (bwx, bwy) = HexMath.screenToWorld(sx, sy, cam.first, cam.second, zoom, viewW, viewH)
                    assertEquals("wx cam=$cam zoom=$zoom", wx, bwx, 0.01f)
                    assertEquals("wy cam=$cam zoom=$zoom", wy, bwy, 0.01f)
                    val picked = HexMath.pickHexAtWorld(bwx, bwy, mapW, mapH, r, tilt)
                    assertEquals("hex=${hex.x},${hex.y} cam=$cam zoom=$zoom", hex, picked)
                }
            }
        }
    }

    @Test
    fun `Tap leicht versetzt waehlt weiterhin dieselbe Kachel`() {
        val hex = Hex(19, 15)
        val (wx, wy) = HexMath.hexCenterTilt(hex.x, hex.y, r, tilt)
        // 20 Welt-Pixel Versatz in 8 Richtungen – Snap auf naechste Kachel
        for ((dx, dy) in listOf(20f to 0f, -20f to 0f, 0f to 14f, 0f to -14f, 14f to 9f, -14f to -9f)) {
            val picked = HexMath.pickHexAtWorld(wx + dx, wy + dy, mapW, mapH, r, tilt)
            assertEquals("dx=$dx dy=$dy", hex, picked)
        }
    }

    @Test
    fun `Taps auf angehobene Objekte waehlen die sichtbare Kachel`() {
        // Staedte/Burgen ragen bis zu 91 px ueber das logische Zentrum (27 px
        // Berg-Elevation + 64 px Burgturm), der Reihenabstand liegt bei ~50 px:
        // Ein Tap auf die sichtbare Figur (hier 45 px hoch, gerade Reihe)
        // rutscht ohne Hoehenbezug in die Reihe darueber.
        val (wx, wy) = HexMath.hexCenterTilt(19, 16, r, tilt)
        // Alt-Verhalten reproduzieren: logisch naechere Kachel liegt darueber
        assertEquals(
            "Ohne elevAt waehlt der Pick die Reihe darueber (der gemeldete Bug)",
            Hex(19, 15),
            HexMath.pickHexAtWorld(wx, wy - 45f, mapW, mapH, r, tilt)
        )
        // Mit Hoehenbezug: die sichtbare Kachel wird gewaehlt
        assertEquals(Hex(19, 16), HexMath.pickHexAtWorld(wx, wy - 45f, mapW, mapH, r, tilt) { _, _ -> 45f })
        // Berge (27 px): Reihen-Flip wird verhindert, exakter Treffer
        assertEquals(Hex(19, 16), HexMath.pickHexAtWorld(wx, wy - 27f, mapW, mapH, r, tilt) { _, _ -> 27f })
        assertEquals(Hex(19, 16), HexMath.pickHexAtWorld(wx, wy - 16.5f, mapW, mapH, r, tilt) { _, _ -> 16.5f })
    }

    @Test
    fun `Taps weit ausserhalb der Karte snappen auf Randkachel`() {
        // Snap-Verhalten: IMMER die naechste Kachel zurueckgeben (fingerfreundlich)
        assertEquals(Hex(0, 0), HexMath.pickHexAtWorld(-500f, -500f, mapW, mapH, r, tilt))
        assertEquals(Hex(mapW - 1, mapH - 1), HexMath.pickHexAtWorld(99999f, 99999f, mapW, mapH, r, tilt))
        assertNotNull(HexMath.pickHexAtWorld(5000f, 3000f, mapW, mapH, r, tilt))
    }

    @Test
    fun `Odd-Row-Offset bleibt konsistent (Nachbarn liegen nebeneinander`() {
        val (ax, ay) = HexMath.hexCenterTilt(5, 1, r, tilt)
        val (bx, by) = HexMath.hexCenterTilt(6, 1, r, tilt)
        // gleiche Reihe: horizontaler Abstand = Hexbreite
        assertEquals(r * 1.7320508f, bx - ax, 0.01f)
        assertEquals(ay, by, 0.01f)
        // ungerade Reihe ist um halbe Breite verschoben
        val (cx, _) = HexMath.hexCenterTilt(5, 0, r, tilt)
        assertEquals(r * 1.7320508f * 0.5f, ax - cx, 0.01f)
    }
}
