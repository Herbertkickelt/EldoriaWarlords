package com.eldoria.warlords.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.VertexMode
import androidx.compose.ui.graphics.Vertices
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.eldoria.warlords.core.GameState
import com.eldoria.warlords.core.HexMath
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

// ============================================================
//  Nahtloses Terrain-Mesh (Grafik-Overhaul, Stufe 1)
//  Statt einer mhPrism-Kachel je Hex wird die Terrain-Flaeche
//  als EIN indexiertes Dreiecks-Mesh aufgebaut und mit einem
//  einzigen drawVertices-Aufruf gezeichnet:
//  - Ecken liegen auf dem dualen Gitter (W2 x V2, Slot gueltig
//    iff u+v ungerade): px = u*w/2, py = v*rt/2.
//  - Ecken-Hoehe/-Farbe = gewichtetes Mittel der angrenzenden
//    Hexes (Elevation + TERRAIN topLight); bei Hoehensprung
//    >= CLIFF_STEP_PX lerpt die Ecke Richtung terrainSide.
//  - NW-Beleuchtung wie mhPrism (L je Hex, Ecken mitteln),
//    Fog ist in den Eckfarben gebacken -> Frontier weich.
//  - Wasser (Stufe 2): Tiefenfaerbung per BFS (Seicht -> Tief) statt
//    TERRAIN-topLight/topShade; Wellenhub + Gischt-Puls animieren die
//    Wasser-Zentren in-place in den Chunk-Arrays (siehe animateWater).
//  - Randwaende an S-/E-Rand wie die Front-Facetten von
//    mhPrism (Quad von Eckhoehe bis +sideDepth).
// ============================================================

/** Hoehensprung (px), ab dem eine Ecke Richtung Felsflanke gelerpt wird. */
private const val CLIFF_STEP_PX = 9f

/** Anteil der Flankenfarbe an der Fels-Ecke (0..1). */
private const val CLIFF_TINT = 0.6f

/** Randwand: Oberteil = Flaeche um diesen Faktor abgedunkelt. */
private const val WALL_DARKEN = 0.78f

/** Wasser-Seichtzone (Kueste): lerp-Start der Tiefenfaerbung. */
private val WATER_SEICHT = 0xFF2A6A8A.toInt()

/** Wasser-Tiefsee: lerp-Ziel der Tiefenfaerbung. */
private val WATER_TIEF = 0xFF0C2333.toInt()

/** Warmes Gischt (My-hom-Palette) als Animationsziel der Wasser-Farben. */
private val FOAM_WARM = 0xFFD8E8E4.toInt()

/** Wellenhub der Wasser-Zentren in px (Stufe 2). */
private const val WATER_WOBBLE_PX = 1.2f

/** Wasser-Ecken (radiale Tiefe) um diesen Faktor dunkler als die Flaeche. */
private const val WATER_SHADE_FACTOR = 0.75f

/** Compose-Vertices indizieren intern per ShortArray -> Obergrenze je Chunk. */
private const val MESH_CHUNK_VERTS = 32000

/** Hex-Ecken in mhVertices-Reihenfolge (NE, SE, S, SW, NW, N) als Offsets im dualen Gitter. */
private val CORNER_DU = intArrayOf(1, 1, 0, -1, -1, 0)
private val CORNER_DV = intArrayOf(-1, 1, 2, 1, -1, -2)

/**
 * Terrain-Mesh einer Karte. meshes enthaelt normalerweise genau EIN Vertices-Objekt;
 * Mega-Karten (Zufallskarten bis 256x512 Hexes) sprengen das Short-Index-Limit und
 * werden deshalb in mehrere Chunks zerlegt, die nacheinander gezeichnet werden.
 * Die water*-Arrays referenzieren globale Vertex-Ids; waterOcc* bildet sie auf
 * Chunk-Vorkommen ab (Basis der Stufe-2-Animation, siehe animateWater).
 */
class MapMesh(
    val mapW: Int,
    val mapH: Int,
    val meshes: List<Vertices>,
    /** AABB je Chunk, Stride 4 (minX, maxX, minY, maxY) in Weltkoordinaten - Sicht-Culling. */
    val chunkAabb: FloatArray,
    /** Globale Vertex-Ids der Wasser-Zentren. */
    val waterVerts: IntArray,
    /** Basis-Y je Wasser-Vertex (Wellenbobbing). */
    val waterBaseY: FloatArray,
    /** Wellenphase px*0.9 + py*0.7 je Wasser-Vertex. */
    val waterPhase: FloatArray,
    /** Anteil erkundeter Land-Nachbarn (0..1) je Wasser-Vertex; 0 unter Fog. */
    val waterShore: FloatArray,
    /** ARGB-Basisfarbe je Wasser-Vertex. */
    val waterBaseColor: IntArray,
    /** Hex erkundet je Wasser-Vertex: unerkundetes Wasser wird nicht animiert. */
    val waterExplored: BooleanArray,
    /** Vorkommen-Spanne je Wasser-Vertex: [waterOcc[i], waterOcc[i+1]). */
    val waterOcc: IntArray,
    /** Chunk-Index je Wasser-Vorkommen. */
    val waterOccChunk: IntArray,
    /** Lokaler Vertex-Index im Chunk je Wasser-Vorkommen. */
    val waterOccLocal: IntArray,
    val worldW: Float,
    val worldH: Float
) {
    /** True, sobald animateWater Chunk-Arrays mutiert hat (Restore-Signal bei animations=false). */
    var waterDirty: Boolean = false
}

/** Baut das Mesh inklusive Fog-Stand des Spielers activePlayer. */
fun buildMapMesh(state: GameState, activePlayer: Int): MapMesh {
    val mapW = state.mapW
    val mapH = state.mapH
    val w = HEX_SIZE * MyHom.SQRT3            // Hex-Breite
    val rt = HEX_SIZE * MyHom.TILT            // Y-Radius inkl. Tilt
    val w2 = 2 * mapW + 2                     // duale Gitterbreite
    val v2 = 3 * mapH + 2                     // duale Gitterhoehe
    val explored = state.explored.getOrNull(activePlayer)
    val n = mapW * mapH
    // Tiefenfeld fuer die Wasser-Faerbung (Stufe 2): 0 = Kueste, 1 = tief
    val waterDepth = waterDepthField(state)

    // ---- Hex-Basisdaten: Elevation, Fog, Farben ----
    val elev = FloatArray(n)
    val water = BooleanArray(n)
    val hexExplored = BooleanArray(n)           // Fog-Relief: nur erkundete Hexes zahlen Elevation
    val hexTop = IntArray(n)                  // ARGB topLight, fertig (Jitter + NW-Licht + Fog)
    val hexShade = IntArray(n)                // ARGB topShade (nur Wasser-Ecken: radiale Tiefe)
    val hexSide = IntArray(n)                 // ARGB Flankenfarbe, fertig (Jitter + Fog)
    for (y in 0 until mapH) {
        for (x in 0 until mapW) {
            val i = state.idx(x, y)
            val t = state.terrainAt(x, y)
            water[i] = t == "water"
            elev[i] = if (water[i]) -3f else elevationFactor(t) * 7.5f
            val j = ((MyHom.variantOf(i) - 0.5f) * 14f).toInt()
            val isExplored = explored?.contains(i) == true
            hexExplored[i] = isExplored
            val fog = if (isExplored) 0f else 1f
            // NW-Beleuchtung: gegenueber dem Nord-Nachbarn erhabene Hexes heller
            val hN = if (y > 0) elev[state.idx(x, y - 1)] else elev[i]
            val l = (1f + 0.02f * (elev[i] - hN)).coerceIn(0.75f, 1.25f)
            if (water[i]) {
                // Stufe 2: Tiefenfaerbung (Seicht -> Tief) statt TERRAIN-Farben;
                // Ecken laufen unten dunkler (radiale Tiefe) in die Mittelung
                val base = Color(lerpArgb(WATER_SEICHT, WATER_TIEF, waterDepth[i]))
                hexTop[i] = lerp(scaleColor(MyHom.jitter(base, j), l), MyHom.FOG_TOP1, fog).toArgb()
                val shade = MyHom.jitter(scaleColor(base, WATER_SHADE_FACTOR), j)
                hexShade[i] = lerp(scaleColor(shade, l), MyHom.FOG_TOP1, fog).toArgb()
            } else {
                hexTop[i] = lerp(scaleColor(MyHom.jitter(MyHom.terrainTop(t), j), l), MyHom.FOG_TOP1, fog).toArgb()
                // hexShade wird nur fuer Wasser-Ecken gelesen -> Land-Berechnung entfernt
            }
            hexSide[i] = lerp(MyHom.jitter(MyHom.terrainSide(t), j), MyHom.FOG_SIDE, fog).toArgb()
        }
    }

    // ---- Zentren/Ecken auf dem dualen Gitter akkumulieren ----
    val slots = w2 * v2
    val sE = FloatArray(slots)
    val sR = FloatArray(slots); val sG = FloatArray(slots); val sB = FloatArray(slots)
    val sSR = FloatArray(slots); val sSG = FloatArray(slots); val sSB = FloatArray(slots)
    val sMin = FloatArray(slots); val sMax = FloatArray(slots)
    val sCnt = IntArray(slots)
    fun add(flat: Int, e: Float, top: Int, side: Int) {
        sE[flat] += e
        sR[flat] += redOf(top); sG[flat] += greenOf(top); sB[flat] += blueOf(top)
        sSR[flat] += redOf(side); sSG[flat] += greenOf(side); sSB[flat] += blueOf(side)
        if (sCnt[flat] == 0) { sMin[flat] = e; sMax[flat] = e }
        else {
            if (e < sMin[flat]) sMin[flat] = e
            if (e > sMax[flat]) sMax[flat] = e
        }
        sCnt[flat]++
    }
    for (y in 0 until mapH) {
        for (x in 0 until mapW) {
            val i = state.idx(x, y)
            val c = 2 * x + 1 + (y and 1)      // Zentrum-Slot: 2x+1 (gerades y) bzw. 2x+2
            val baseV = 3 * y + 2
            // Fog-Relief-Leak-Fix: unerkundete Hexes zahlen elev=0 in die
            // Slot-Akkumulation ein -> Relief unter Fog bleibt planar (wie der
            // alte planare Fog) und Frontier-Ecken erkundeter Kacheln werden
            // nicht mehr von unerkundeten Bergen angehoben. Die Farben bleiben
            // unveraendert fog-gebacken (hexTop/hexShade/hexSide). Die reale
            // Elevation steht weiterhin in elev[] (NW-Licht, Randwaende).
            val e = if (hexExplored[i]) elev[i] else 0f
            add(baseV * w2 + c, e, hexTop[i], hexSide[i])
            val top = if (water[i]) hexShade[i] else hexTop[i]
            for (k in 0 until 6) {
                add((baseV + CORNER_DV[k]) * w2 + c + CORNER_DU[k], e, top, hexSide[i])
            }
        }
    }

    // ---- Vertices: jeder gueltige Slot (u+v ungerade) wird ein Vertex ----
    val slotVert = IntArray(slots) { -1 }
    val positions = ArrayList<Offset>(slots / 2 + 64)
    val colors = ArrayList<Color>(slots / 2 + 64)
    for (v in 0 until v2) {
        for (u in 0 until w2) {
            if ((u + v) % 2 == 0) continue
            val flat = v * w2 + u
            slotVert[flat] = positions.size
            val px = u * (w * 0.5f)
            var py = v * (rt * 0.5f)
            val cnt = sCnt[flat]
            val col: Color
            if (cnt > 0) {
                py -= sE[flat] / cnt          // Eckhoehe = gemittelte Elevation
                val r = sR[flat] / cnt; val g = sG[flat] / cnt; val b = sB[flat] / cnt
                col = if (sMax[flat] - sMin[flat] >= CLIFF_STEP_PX) {
                    // Felsflanke: Ecke Richtung Flankenfarbe lerpen
                    val sr = sSR[flat] / cnt; val sg = sSG[flat] / cnt; val sb = sSB[flat] / cnt
                    lerp(Color(r, g, b), Color(sr, sg, sb), CLIFF_TINT)
                } else Color(r, g, b)
            } else {
                col = MyHom.FOG_TOP2           // Slot ausserhalb der Karte (dualer Gitterrand)
            }
            positions.add(Offset(px, py))
            colors.add(col)
        }
    }

    // ---- Dreiecks-Soup: 6 Top-Dreiecke je Hex (Zentrum, Ecke_i, Ecke_i+1) ----
    val tris = ArrayList<Int>(n * 18 + 256)
    val corner = IntArray(6)
    for (y in 0 until mapH) {
        for (x in 0 until mapW) {
            val c = 2 * x + 1 + (y and 1)
            val baseV = 3 * y + 2
            val center = slotVert[baseV * w2 + c]
            for (k in 0 until 6) corner[k] = slotVert[(baseV + CORNER_DV[k]) * w2 + c + CORNER_DU[k]]
            for (k in 0 until 6) {
                tris.add(center)
                tris.add(corner[k])
                tris.add(corner[(k + 1) % 6])
            }
        }
    }

    // ---- Randwaende: Front-Kanten (NE-SE, SE-S, S-SW) am S-/E-Rand ----
    for (y in 0 until mapH) {
        for (x in 0 until mapW) {
            val i = state.idx(x, y)
            if (water[i]) continue
            val c = 2 * x + 1 + (y and 1)
            val baseV = 3 * y + 2
            for (k in 0 until 6) corner[k] = slotVert[(baseV + CORNER_DV[k]) * w2 + c + CORNER_DU[k]]
            val depth = max(7f, elev[i] + 8f) // sideDepth wie mhPrism
            // Front-Nachbarn: Ost (x+1,y), Suedost/Suedwest (zeilenabhaengig, y+1)
            val seDx = if (y % 2 == 0) 0 else 1
            val swDx = if (y % 2 == 0) -1 else 0
            val exposed = booleanArrayOf(
                !state.inBounds(x + 1, y),
                !state.inBounds(x + seDx, y + 1),
                !state.inBounds(x + swDx, y + 1)
            )
            for (e in 0 until 3) {
                if (!exposed[e]) continue
                val a = positions[corner[e]]
                val b = positions[corner[e + 1]]
                // Quad: Flaeche abgedunkelt oben, terrainSide (+Fog) unten
                val v0 = positions.size; positions.add(Offset(a.x, a.y)); colors.add(scaleColor(colors[corner[e]], WALL_DARKEN))
                val v1 = positions.size; positions.add(Offset(b.x, b.y)); colors.add(scaleColor(colors[corner[e + 1]], WALL_DARKEN))
                val v2b = positions.size; positions.add(Offset(b.x, b.y + depth)); colors.add(Color(hexSide[i]))
                val v3 = positions.size; positions.add(Offset(a.x, a.y + depth)); colors.add(Color(hexSide[i]))
                tris.add(v0); tris.add(v1); tris.add(v2b)
                tris.add(v0); tris.add(v2b); tris.add(v3)
            }
        }
    }

    // ---- Wasser-Daten (Basis der Stufe-2-Animation) ----
    var waterCount = 0
    for (i in 0 until n) if (water[i]) waterCount++
    val waterVerts = IntArray(waterCount)
    val waterBaseY = FloatArray(waterCount)
    val waterPhase = FloatArray(waterCount)
    val waterShore = FloatArray(waterCount)
    val waterBaseColor = IntArray(waterCount)
    val waterExplored = BooleanArray(waterCount)
    var wi = 0
    for (y in 0 until mapH) {
        for (x in 0 until mapW) {
            if (!water[state.idx(x, y)]) continue
            val i = state.idx(x, y)
            val centerId = slotVert[(3 * y + 2) * w2 + 2 * x + 1 + (y and 1)]
            val p = positions[centerId]
            waterVerts[wi] = centerId
            waterBaseY[wi] = p.y
            waterPhase[wi] = p.x * 0.9f + p.y * 0.7f
            val nb = HexMath.neighborsIn(state, x, y)
            // Gischt ohne Fog-Leak: unerkundetes Wasser bleibt ruhig (shore 0),
            // Land-Nachbarn zaehlen nur, wenn sie selbst erkundet sind
            waterShore[wi] = when {
                explored?.contains(i) != true -> 0f
                nb.isEmpty() -> 0f
                else -> nb.count { (nx, ny) ->
                    state.terrainAt(nx, ny) != "water" &&
                        explored.contains(state.idx(nx, ny))
                } / nb.size.toFloat()
            }
            waterBaseColor[wi] = colors[centerId].toArgb()
            waterExplored[wi] = hexExplored[i]
            wi++
        }
    }

    // ---- Chunks (Short-Index-Limit) und fertige Vertices-Objekte ----
    val chunkBases = mutableListOf<Int>()
    val meshes = buildChunks(positions, colors, tris, chunkBases)

    // ---- Chunk-AABBs (minX, maxX, minY, maxY, Weltkoordinaten) ----
    // Chunks sind Zeilenbaender: einmalig je Mesh berechnet, dient als billiges
    // Culling-Kriterium im Draw-Pfad (drawWorld ueberspringt unsichtbare Chunks).
    val chunkAabb = FloatArray(meshes.size * 4)
    for (c in meshes.indices) {
        val pos = meshes[c].positions
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var p = 0
        while (p < pos.size) {
            val px = pos[p]
            val py = pos[p + 1]
            if (px < minX) minX = px
            if (px > maxX) maxX = px
            if (py < minY) minY = py
            if (py > maxY) maxY = py
            p += 2
        }
        chunkAabb[4 * c] = minX
        chunkAabb[4 * c + 1] = maxX
        chunkAabb[4 * c + 2] = minY
        chunkAabb[4 * c + 3] = maxY
    }

    // ---- Chunk-Vorkommen der Wasser-Zentren (Stufe 2, CSR-artig) ----
    // Chunks koennen am Rand ueberlappen (dieselbe Vertex-Id existiert dann in
    // mehreren Chunks) -> jedes Vorkommen erfassen, animateWater mutiert alle.
    val waterOcc = IntArray(waterCount + 1)
    for (k in waterVerts.indices) {
        val id = waterVerts[k]
        var cnt = 0
        for (c in meshes.indices) {
            val b = chunkBases[c]
            if (id >= b && (id - b) * 2 < meshes[c].positions.size) cnt++
        }
        waterOcc[k + 1] = cnt
    }
    for (k in 0 until waterCount) waterOcc[k + 1] += waterOcc[k]
    val waterOccChunk = IntArray(waterOcc[waterCount])
    val waterOccLocal = IntArray(waterOcc[waterCount])
    for (k in waterVerts.indices) {
        val id = waterVerts[k]
        var o = waterOcc[k]
        for (c in meshes.indices) {
            val b = chunkBases[c]
            if (id >= b && (id - b) * 2 < meshes[c].positions.size) {
                waterOccChunk[o] = c
                waterOccLocal[o] = id - b
                o++
            }
        }
    }

    val worldW = (mapW + 0.5f) * HEX_SIZE * MyHom.SQRT3
    val worldH = (mapH * HEX_SIZE * 1.5f + HEX_SIZE) * MyHom.TILT
    return MapMesh(
        mapW, mapH, meshes, chunkAabb, waterVerts, waterBaseY, waterPhase, waterShore,
        waterBaseColor, waterExplored, waterOcc, waterOccChunk, waterOccLocal, worldW, worldH
    )
}

/**
 * Zerlegt die Dreiecks-Soup in Chunks von max. MESH_CHUNK_VERTS Vertices:
 * Der Vertex-Bereich jedes Chunks beginnt beim tiefsten Index seines ersten
 * Dreiecks (Dreiecke referenzieren nur lokale Slots -> Bereiche wachsen
 * monoton, Chunks ueberlappen hoechstens am Rand).
 */
private fun buildChunks(
    positions: List<Offset>,
    colors: List<Color>,
    tris: List<Int>,
    bases: MutableList<Int>
): List<Vertices> {
    val meshes = mutableListOf<Vertices>()
    val triCount = tris.size / 3
    var t = 0
    while (t < triCount) {
        var base = minOf(tris[3 * t], tris[3 * t + 1], tris[3 * t + 2])
        var chunkMax = 0
        var end = t
        while (end < triCount) {
            val lo = minOf(tris[3 * end], tris[3 * end + 1], tris[3 * end + 2])
            val hi = maxOf(tris[3 * end], tris[3 * end + 1], tris[3 * end + 2])
            if (lo < base || hi - base >= MESH_CHUNK_VERTS) break
            if (hi - base > chunkMax) chunkMax = hi - base
            end++
        }
        if (end == t) end = t + 1             // Sicherheitsnetz (Span >> Limit kann nicht auftreten)
        val size = chunkMax + 1
        // textureCoordinates sind Pflicht, aber ohne Shader ungenutzt -> Positionen
        val pos = positions.subList(base, base + size)
        val col = colors.subList(base, base + size)
        val idx = ArrayList<Int>(3 * (end - t))
        for (k in t until end) {
            idx.add(tris[3 * k] - base)
            idx.add(tris[3 * k + 1] - base)
            idx.add(tris[3 * k + 2] - base)
        }
        meshes.add(Vertices(VertexMode.Triangles, pos, pos, col, idx))
        bases.add(base)
        t = end
    }
    return meshes
}

/**
 * Stufe 2 - Tiefenfaerbung: BFS ueber die Wasser-Hexes, Startmenge sind alle
 * Wasser-Hexes mit Land-Nachbarn (0 Schritte = Kueste). d = min(Schritte,3)/3;
 * Wasser ohne Land-Anschluss (reine Ozeankarte) bleibt tief (1).
 */
fun waterDepthField(state: GameState): FloatArray {
    val n = state.mapW * state.mapH
    val field = FloatArray(n) { 1f }
    val dist = IntArray(n) { -1 }
    val queue = IntArray(n)
    var qh = 0
    var qt = 0
    for (y in 0 until state.mapH) {
        for (x in 0 until state.mapW) {
            if (state.terrainAt(x, y) != "water") continue
            val i = state.idx(x, y)
            val coast = HexMath.neighborsIn(state, x, y).any { (nx, ny) ->
                state.terrainAt(nx, ny) != "water"
            }
            if (coast) {
                dist[i] = 0
                field[i] = 0f
                queue[qt++] = i
            }
        }
    }
    while (qh < qt) {
        val i = queue[qh++]
        val d = dist[i] + 1
        val x = i % state.mapW
        val y = i / state.mapW
        for ((nx, ny) in HexMath.neighborsIn(state, x, y)) {
            val j = state.idx(nx, ny)
            if (dist[j] >= 0 || state.terrainAt(nx, ny) != "water") continue
            dist[j] = d
            field[j] = minOf(d, 3) / 3f
            if (d < 3) queue[qt++] = j      // tiefer als 3 Schritte bleibt Feld 1
        }
    }
    return field
}

/**
 * Stufe 2 - belebtes Wasser: Wellenhub + Gischt-Puls auf den Wasser-Zentren,
 * direkt in den internen positions/colors-Arrays der Chunks (Variante "Wasser
 * bleibt im grossen Mesh"): Compose-Vertices kopiert die Listen zwar beim Bau,
 * liest die Arrays aber erst in drawVertices -> in-place-Aenderungen sind ohne
 * Allokation im selben Frame sichtbar, Kuesten-Ecken bleiben mit Land geteilt.
 * Basiswerte (waterBaseY/waterBaseColor) bleiben unveraendert -> idempotent.
 * Wasser ausserhalb des sichtbaren Welt-Bands [viewMinY, viewMaxY] (Puffer
 * 3*HEX_SIZE) wird ebenso uebersprungen wie unerkundetes Wasser (Fog).
 */
fun animateWater(mesh: MapMesh, time: Float, viewMinY: Float, viewMaxY: Float) {
    val meshes = mesh.meshes
    val occ = mesh.waterOcc
    if (mesh.waterVerts.isEmpty()) return
    mesh.waterDirty = true
    val band = 3f * HEX_SIZE
    for (i in mesh.waterVerts.indices) {
        // Fog-Leak: unerkundetes Wasser bleibt ruhig (Farbe ist eh FOG)
        if (!mesh.waterExplored[i]) continue
        // View-Band-Filter: nur sichtbare (plus Puffer) Zeilen wobbeln.
        // Wasser-Verts koennen in mehreren Chunks vorkommen (waterOcc),
        // deshalb entscheidet der Filter pro Vertex ueber alle Vorkommen.
        val baseY = mesh.waterBaseY[i]
        if (baseY < viewMinY - band || baseY > viewMaxY + band) continue
        val phase = mesh.waterPhase[i]
        val y = mesh.waterBaseY[i] + sin(time * 1.8f + phase) * WATER_WOBBLE_PX
        val f = mesh.waterShore[i] * (0.35f + 0.45f * sin(time * 2.2f + phase * 1.7f))
        val col = lerpArgb(mesh.waterBaseColor[i], FOAM_WARM, f)
        for (k in occ[i] until occ[i + 1]) {
            val chunk = meshes[mesh.waterOccChunk[k]]
            val li = mesh.waterOccLocal[k]
            chunk.positions[2 * li + 1] = y
            chunk.colors[li] = col
        }
    }
}

/**
 * Freeze-Fix: setzt alle Wasser-Zentren einmalig auf ihre Basiswerte
 * (y = waterBaseY, Farbe = waterBaseColor) zurueck. MapScreen ruft dies,
 * wenn Animationen ausgeschaltet sind und animateWater das Mesh zuvor
 * mutiert hat (mesh.waterDirty), damit kein letzter Animationsstand
 * eingefroren. Idempotent, danach ist waterDirty wieder false.
 */
fun restoreWaterBase(mesh: MapMesh) {
    val meshes = mesh.meshes
    val occ = mesh.waterOcc
    for (i in mesh.waterVerts.indices) {
        val y = mesh.waterBaseY[i]
        val col = mesh.waterBaseColor[i]
        for (k in occ[i] until occ[i + 1]) {
            val chunk = meshes[mesh.waterOccChunk[k]]
            val li = mesh.waterOccLocal[k]
            chunk.positions[2 * li + 1] = y
            chunk.colors[li] = col
        }
    }
    mesh.waterDirty = false
}

/** ARGB-Lerp ueber die RGB-Kanaele; Alpha bleibt von [from], Kanaele geklemmt. */
private fun lerpArgb(from: Int, to: Int, t: Float): Int {
    fun ch(fc: Float, tc: Float): Int =
        ((fc + (tc - fc) * t).coerceIn(0f, 1f) * 255f).roundToInt()
    return ((from ushr 24) shl 24) or
        (ch(redOf(from), redOf(to)) shl 16) or
        (ch(greenOf(from), greenOf(to)) shl 8) or
        ch(blueOf(from), blueOf(to))
}

/** Skaliert die RGB-Anteile einer Farbe (NW-Beleuchtung, Wand-Abdunkelung). */
private fun scaleColor(c: Color, f: Float): Color = Color(
    red = (c.red * f).coerceIn(0f, 1f),
    green = (c.green * f).coerceIn(0f, 1f),
    blue = (c.blue * f).coerceIn(0f, 1f),
    alpha = c.alpha
)

private fun redOf(argb: Int): Float = ((argb shr 16) and 0xFF) / 255f
private fun greenOf(argb: Int): Float = ((argb shr 8) and 0xFF) / 255f
private fun blueOf(argb: Int): Float = (argb and 0xFF) / 255f
