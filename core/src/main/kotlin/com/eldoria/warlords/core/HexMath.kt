package com.eldoria.warlords.core

// ============================================================
//  Hex-Mathematik (odd-r offset, flache Oberkante)
// ============================================================

object HexMath {

    // Nachbar-Verschiebungen für ungerade (y odd) und gerade (y even) Reihen
    private val dirsEven = listOf(
        1 to 0, 0 to -1, -1 to -1,
        -1 to 0, -1 to 1, 0 to 1
    )
    private val dirsOdd = listOf(
        1 to 0, 1 to -1, 0 to -1,
        -1 to 0, 0 to 1, 1 to 1
    )

    fun neighbors(x: Int, y: Int): List<Pair<Int, Int>> =
        (if (y % 2 == 0) dirsEven else dirsOdd).map { (dx, dy) -> (x + dx) to (y + dy) }

    fun neighborsIn(state: GameState, x: Int, y: Int): List<Pair<Int, Int>> =
        neighbors(x, y).filter { (nx, ny) -> state.inBounds(nx, ny) }

    // Würfel-Koordinaten für Distanz
    private fun toCube(x: Int, y: Int): Triple<Int, Int, Int> {
        val q = x - (y - (y and 1)) / 2
        val r = y
        return Triple(q, -q - r, r)
    }

    fun distance(x1: Int, y1: Int, x2: Int, y2: Int): Int {
        val (q1, r1, s1) = toCube(x1, y1)
        val (q2, r2, s2) = toCube(x2, y2)
        return maxOf(kotlin.math.abs(q1 - q2), kotlin.math.abs(r1 - r2), kotlin.math.abs(s1 - s2))
    }

    fun hexCenterPixel(x: Int, y: Int, size: Float): Pair<Float, Float> {
        val w = size * 2f * 0.8660254f          // horizontale Hex-Breite (flat-top)
        val h = size * 1.5f
        val px = x * w + (if (y % 2 == 0) 0f else w / 2f)
        val py = y * h
        return px to py
    }

    /** Pixel -> Hex (nearest center search) */
    fun pixelToHex(px: Float, py: Float, size: Float): Hex {
        val w = size * 2f * 0.8660254f
        val h = size * 1.5f
        val yEst = (py / h).round()
        val candidates = buildList {
            add(yEst - 1); add(yEst); add(yEst + 1)
        }
        var best = Hex(0, 0)
        var bestD = Float.MAX_VALUE
        for (cy in candidates) {
            val xEst = ((px - (if (cy % 2 == 0) 0f else w / 2f)) / w).round()
            for (cx in intArrayOf(xEst - 1, xEst, xEst + 1)) {
                val (cxp, cyp) = hexCenterPixel(cx, cy, size)
                val d = (px - cxp) * (px - cxp) + (py - cyp) * (py - cyp)
                if (d < bestD) {
                    bestD = d
                    best = Hex(cx, cy)
                }
            }
        }
        return best
    }

    private fun Float.round(): Int = kotlin.math.round(this).toInt()

    // ------------------------------------------------------------
    //  Bewegungskosten pro Hex
    // ------------------------------------------------------------

    fun tileCost(state: GameState, content: GameContent, x: Int, y: Int): Int {
        val terrainId = state.terrainAt(x, y)
        val terrain = content.terrain(terrainId) ?: return 100
        if (!terrain.passable) {
            // Bruecke: Strasse ueber Wasser ist begehbar (Bruecken-Multiplikator)
            if (terrainId == "water" && state.roadAt(x, y)) return 65
            return -1
        }
        val roadMult = if (state.roadAt(x, y)) 0.75f else 1f
        return (100f * terrain.costMult * roadMult).toInt().coerceAtLeast(50)
    }

    fun passable(state: GameState, content: GameContent, x: Int, y: Int): Boolean =
        state.inBounds(x, y) && tileCost(state, content, x, y) > 0

    // ------------------------------------------------------------
    //  A*: Weg über die Abenteuerkarte
    //  blocked = Hexes, die nicht betreten werden können (für Weglogik)
    // ------------------------------------------------------------

    fun path(
        state: GameState,
        content: GameContent,
        from: Hex,
        to: Hex,
        blocked: (Int, Int) -> Boolean
    ): List<Hex>? {
        if (from == to) return emptyList()
        if (!passable(state, content, to.x, to.y)) return null

        val open = mutableListOf(from)
        val cameFrom = HashMap<Int, Hex>()
        val gScore = HashMap<Int, Int>()
        val fScore = HashMap<Int, Int>()
        gScore[state.idx(from.x, from.y)] = 0
        fScore[state.idx(from.x, from.y)] = distance(from.x, from.y, to.x, to.y)

        while (open.isNotEmpty()) {
            val current = open.minByOrNull { fScore[state.idx(it.x, it.y)] ?: Int.MAX_VALUE }!!
            if (current == to) return reconstruct(state, cameFrom, current)
            open.remove(current)
            for ((nx, ny) in neighborsIn(state, current.x, current.y)) {
                val c = tileCost(state, content, nx, ny)
                if (c < 0) continue
                if (blocked(nx, ny) && !(nx == to.x && ny == to.y)) continue
                val tentative = (gScore[state.idx(current.x, current.y)] ?: Int.MAX_VALUE) + c
                val ni = state.idx(nx, ny)
                if (tentative < (gScore[ni] ?: Int.MAX_VALUE)) {
                    cameFrom[ni] = current
                    gScore[ni] = tentative
                    fScore[ni] = tentative + distance(nx, ny, to.x, to.y)
                    if (open.none { it.x == nx && it.y == ny }) open.add(Hex(nx, ny))
                }
            }
        }
        return null
    }

    private fun reconstruct(state: GameState, cameFrom: Map<Int, Hex>, current: Hex): List<Hex> {
        val result = mutableListOf(current)
        var cur = current
        while (true) {
            val key = state.idx(cur.x, cur.y)
            val prev = cameFrom[key] ?: break
            result.add(0, prev)
            cur = prev
        }
        return result.drop(1) // Start-Hex entfernen
    }

    // ------------------------------------------------------------
    //  Erreichbarkeit innerhalb Bewegungspunkte
    // ------------------------------------------------------------

    fun reachable(
        state: GameState,
        content: GameContent,
        from: Hex,
        movement: Int,
        blocked: (Int, Int) -> Boolean
    ): Map<Int, Int> {
        val result = HashMap<Int, Int>()
        val dist = HashMap<Int, Int>()
        val start = state.idx(from.x, from.y)
        dist[start] = 0
        val queue = ArrayDeque<Hex>()
        queue.add(from)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val curCost = dist[state.idx(cur.x, cur.y)] ?: continue
            for ((nx, ny) in neighborsIn(state, cur.x, cur.y)) {
                val c = tileCost(state, content, nx, ny)
                if (c < 0) continue
                if (blocked(nx, ny)) continue
                val ni = state.idx(nx, ny)
                val nc = curCost + c
                if (nc <= movement && nc < (dist[ni] ?: Int.MAX_VALUE)) {
                    dist[ni] = nc
                    result[ni] = nc
                    queue.add(Hex(nx, ny))
                }
            }
        }
        return result
    }

    // ============================================================
    //  Flach-Tilt-Weltlayout (My-hom-Renderer) + Kamera-Picking
    // ============================================================

    /** Welt-Pixel-Zentrum einer Kachel im Flach-Tilt-Layout (r = Hex-Radius, pointy-top). */
    fun hexCenterTilt(x: Int, y: Int, r: Float, tilt: Float): Pair<Float, Float> {
        val w = r * 1.7320508f
        val offset = if (y and 1 == 1) w * 0.5f else 0f
        return (x * w + offset + w * 0.5f) to (y * r * 1.5f + r) * tilt
    }

    /** Screen-Position -> Weltposition (Kamera: Weltzentrum + Zoom, Ansicht zentriert). */
    fun screenToWorld(
        sx: Float, sy: Float, camX: Float, camY: Float, zoom: Float,
        viewW: Float, viewH: Float
    ): Pair<Float, Float> =
        ((sx - viewW / 2f) / zoom + camX) to ((sy - viewH / 2f) / zoom + camY)

    /** Weltposition -> naechste Kachel (IMMER Snap, keine Threshold – Fingerfreundlich).
     *  elevAt: sichtbare Hoehe der Kachel in Welt-px (Renderer hebt Berge/Huegel
     *  an, Wasser sinkt ab). Der Tap wird gegen die GEZEICHNETEN Zentren
     *  (cy - elev) gemessen: Ohne diesen Bezug rutscht ein Tap auf einen Berg
     *  (bis zu 27 px) in die logisch naechere Reihe DARUEBER. */
    fun pickHexAtWorld(
        wx: Float, wy: Float, mapW: Int, mapH: Int, r: Float, tilt: Float,
        elevAt: (x: Int, y: Int) -> Float = { _, _ -> 0f }
    ): Hex? {
        val approxY = Math.round((wy / tilt - r) / (r * 1.5f))
        var best: Hex? = null
        var bestD = Float.MAX_VALUE
        val y0 = (maxOf(0, approxY - 2)).coerceAtMost(mapH - 1)
        val y1 = (minOf(mapH - 1, approxY + 2)).coerceAtLeast(0)
        for (ty in y0..y1) {
            for (tx in 0 until mapW) {
                val (cx, cy) = hexCenterTilt(tx, ty, r, tilt)
                val dx = wx - cx
                val dy = (wy - cy + elevAt(tx, ty)) / tilt
                val d = dx * dx + dy * dy
                if (d < bestD) {
                    bestD = d
                    best = Hex(tx, ty)
                }
            }
        }
        return best
    }
}
