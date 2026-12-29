package com.eldoria.warlords.core

import kotlinx.serialization.json.Json
import kotlin.math.max
import kotlin.random.Random

/**
 * Die zentrale Spiel-Engine: Erzeugt Partien aus Szenarien, wickelt Heldenbewegung
 * mit Interaktionen ab, steuert den Tag-/Wochen-Rhythmus, Wirtschaft, Bauen,
 * Rekrutieren und wertet Schlachten aus. Rein funktional: GameState rein, raus.
 */
object GameEngine {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    const val HIRE_HERO_COST = 2500
    const val FOG_RADIUS = 6
    const val BASE_GOLD_INCOME = 500

    // ============================================================
    //  Neues Spiel
    // ============================================================

    fun newGame(content: GameContent, scenarioId: String, forcedSeed: Int? = null, campaignId: String? = null, campaignMission: Int = -1, dynasty: Dynasty? = null): GameState {
        val scenario = content.scenarios[scenarioId]
            ?: content.scenarios.values.firstOrNull()
            ?: error("Kein Szenario im Content-Pack")
        return newGameFromScenario(content, scenario, forcedSeed, campaignId, campaignMission, dynasty)
    }

    fun newGameFromScenario(
        content: GameContent,
        scenario: ScenarioDef,
        forcedSeed: Int? = null,
        campaignId: String? = null,
        campaignMission: Int = -1,
        dynasty: Dynasty? = null
    ): GameState {
        val seed = forcedSeed ?: (scenario.seed.takeIf { it != 0 } ?: Random.nextInt(1, 1_000_000))
        val rng = Random(seed)

        val w = scenario.mapW
        val h = scenario.mapH

        // --- Terrain ---
        val terrain = generateTerrain(w, h, rng)

        // --- Startstädte ---
        val townPositions = townPositions(w, h, scenario.players.size)
        val towns = mutableListOf<Town>()
        val players = mutableListOf<Player>()
        val heroes = mutableListOf<HeroInstance>()
        var heroCounter = 0

        scenario.players.forEachIndexed { i, sp ->
            players.add(
                Player(
                    id = i,
                    name = sp.name.ifEmpty { if (sp.isHuman) "Spieler" else "KI ${i + 1}" },
                    color = sp.color,
                    factionId = sp.factionId,
                    isHuman = sp.isHuman,
                    resources = sp.startResources.ifEmpty {
                        mapOf(Resource.GOLD to 2000, Resource.WOOD to 10, Resource.ORE to 10)
                    }
                )
            )
            val pos = townPositions[i]
            // Startumgebung freiräumen
            clearArea(terrain, w, h, pos.first, pos.second, 2)
            val factionDwellings = content.dwellingsFor(sp.factionId)
            val startBuildings = mutableListOf<String>()
            content.buildingsFor(sp.factionId).firstOrNull { it.id.endsWith("_core") }?.let {
                startBuildings.add(it.id)
            }
            factionDwellings.sortedBy { it.id }.firstOrNull()?.let { startBuildings.add(it.id) }

            val town = Town(
                id = "town$i",
                name = sp.townName.ifEmpty { "Stadt ${i + 1}" },
                factionId = sp.factionId,
                owner = i,
                x = pos.first,
                y = pos.second,
                buildings = startBuildings,
                available = startBuildings.mapNotNull { bId ->
                    content.building(bId)?.creatureId?.let { cid ->
                        cid to (content.creature(cid)?.growth ?: 0)
                    }
                }.toMap()
            )
            // Start-Garnison: kleine T1-Wache verteidigt die Stadt in der Fruehphase
            val starterGarrison = Army(
                factionDwellings.sortedBy { it.id }.firstOrNull()?.creatureId
                    ?.takeIf { content.creature(it) != null }
                    ?.let { cid -> listOf(Stack(cid, 6)) }
                    ?: emptyList()
            )
            towns.add(town.copy(garrison = starterGarrison))

            // Start Held
            val heroDefId = sp.heroDefId
                ?: content.hireableHeroes(sp.factionId).firstOrNull()?.id
            if (heroDefId != null) {
                val def = content.heroDef(heroDefId)
                if (def != null) {
                    heroes.add(
                        heroInstance("h" + heroCounter, def, i, pos.first, pos.second, town.id, content)
                    )
                    heroCounter++
                }
            }
        }

        // Natur-Korridore: alle Städte verbinden (Berge/Wasser koennen trennen)
        ensureConnected(terrain, w, h, towns, rng)

        // --- Erreichbarkeit: Berge & Wasser blockieren, Objekte nur auf erreichbaren Kacheln ---
        val reachableSet = reachableTiles(terrain, w, h, towns.map { it.x to it.y })

        // --- Straßen (Pfade werden nach der Objekt-Platzierung gecarvt) ---
        val roads = BooleanArray(w * h)

        // --- Objekte (gespiegelt für Fairness) ---
        var objCounter = 0
        val objects = mutableListOf<MapObject>()
        val proc = scenario.proc

        fun placeMirrored(type: String, resource: String?, amount: Int, artifactId: String?, guards: List<Stack>, rng: Random) {
            var tries = 0
            while (tries < 80) {
                tries++
                val x = rng.nextInt(1, w / 2)
                val y = rng.nextInt(1, h - 1)
                if (y * w + x !in reachableSet || y * w + (w - 1 - x) !in reachableSet) continue
                val mx = w - 1 - x
                if (!isFreeSpot(state0 = null, terrain, w, h, towns, objects, x, y)) continue
                if (!isFreeSpot(null, terrain, w, h, towns, objects, mx, y)) continue
                objects.add(
                    MapObject(
                        id = "obj${objCounter++}", type = type, x = x, y = y,
                        resource = resource, amount = amount, artifactId = artifactId, guards = guards
                    )
                )
                objects.add(
                    MapObject(
                        id = "obj${objCounter++}", type = type, x = mx, y = y,
                        resource = resource, amount = amount, artifactId = null, guards = guards.map { it.copy() }
                    )
                )
                return
            }
        }

        repeat(proc.goldMines) { placeMirrored("MINE", "GOLD", 1000, null, emptyList(), rng) }
        repeat(proc.sawmills) { placeMirrored("MINE", "WOOD", 2, null, emptyList(), rng) }
        repeat(proc.orePits) { placeMirrored("MINE", "ORE", 2, null, emptyList(), rng) }
        repeat(proc.crystalMines) { placeMirrored("MINE", "CRYSTAL", 1, null, emptyList(), rng) }
        repeat(proc.gemMines) { placeMirrored("MINE", "GEMS", 1, null, emptyList(), rng) }
        repeat(proc.aetherMines) { placeMirrored("MINE", "AETHER", 1, null, emptyList(), rng) }

        repeat(proc.piles) {
            val res = listOf("GOLD", "WOOD", "ORE", "CRYSTAL", "GEMS").random(rng)
            val amount = if (res == "GOLD") 600 + rng.nextInt(5) * 100 else 3 + rng.nextInt(4)
            placeMirrored("PILE", res, amount, null, emptyList(), rng)
        }
        repeat(proc.chests) {
            placeMirrored("CHEST", "GOLD", 500 + rng.nextInt(6) * 100, null, emptyList(), rng)
        }
        repeat(proc.artifacts) {
            val art = content.artifacts.values.randomOrNull(rng) ?: return@repeat
            placeMirrored("ARTIFACT", null, 0, art.id, emptyList(), rng)
        }
        val neutralPool = content.neutralCreatures().ifEmpty { content.creatures.values.filter { it.factionId != "neutral" } }
        repeat(proc.guards) {
            // Stärke wächst mit Distanz zu den Startstädten
            val dist = rng.nextInt(2, (w / 2))
            val budget = proc.guardPowerBase + dist * proc.guardPowerScale
            val creature = neutralPool.filter { it.factionId == "neutral" }.randomOrNull(rng) ?: neutralPool.random(rng)
            val count = max(1, budget / max(1, creatureScore(creature)))
            val guards = listOf(Stack(creature.id, count))
            placeMirrored("GUARD", null, 0, null, guards, rng)
        }

        // Kreaturenbanken: starke Wächter, hoher Lohn
        repeat(proc.banks) {
            val budget = 350 + rng.nextInt(4) * 150
            val creature = neutralPool.filter { it.factionId == "neutral" }.randomOrNull(rng) ?: neutralPool.random(rng)
            val count = max(1, budget / max(1, creatureScore(creature)))
            val guards = listOf(Stack(creature.id, count))
            val gold = 1200 + rng.nextInt(6) * 200
            val art = if (rng.nextInt(100) < 45) content.artifacts.values.randomOrNull(rng)?.id else null
            placeMirrored("BANK", "GOLD", gold, art, guards, rng)
        }
        // Lernsteine: einmalige EP
        repeat(proc.shrines) {
            placeMirrored("SHRINE", null, 400 + rng.nextInt(4) * 150, null, emptyList(), rng)
        }
        // Windmühlen: einmalige Rohstoffe
        repeat(proc.wheels) {
            val res = listOf("WOOD", "ORE", "CRYSTAL", "GEMS", "AETHER").random(rng)
            placeMirrored("WHEEL", res, 2 + rng.nextInt(3), null, emptyList(), rng)
        }

        // Area-of-Control-Festungen: erobern Minen im Radius
        repeat(proc.aocForts) {
            val budget = 220 + rng.nextInt(4) * 90
            val creature = neutralPool.filter { it.factionId == "neutral" }.randomOrNull(rng) ?: neutralPool.random(rng)
            val count = max(1, budget / max(1, creatureScore(creature)))
            placeMirrored("FORT", null, 0, null, listOf(Stack(creature.id, count)), rng)
        }

        // Träne der Ascha: einzigartig, weit weg, Boss-Wache – Eroberung = sofortiger Sieg
        if (proc.ashas > 0) {
            val boss = neutralPool.maxByOrNull { it.tier }
                ?: content.creatures.values.filter { it.factionId == "neutral" }.maxByOrNull { it.tier }
            if (boss != null) {
                val count = max(2, 500 / max(1, creatureScore(boss)))
                var tries = 0
                while (tries < 200) {
                    tries++
                    val x = rng.nextInt(1, w - 1)
                    val y = rng.nextInt(1, h - 1)
                    if (!isFreeSpot(null, terrain, w, h, towns, objects, x, y)) continue
                    if (y * w + x !in reachableSet) continue
                    if (towns.any { HexMath.distance(it.x, it.y, x, y) < 7 }) continue
                    objects.add(
                        MapObject(
                            id = "obj${objCounter++}", type = "TEAR", x = x, y = y,
                            resource = "GOLD", amount = 5000,
                            guards = listOf(Stack(boss.id, count))
                        )
                    )
                    break
                }
            }
        }

        // --- Straßen carven: alle Städte + Schlüsselobjekte an town0 anbinden ---
        if (towns.isNotEmpty()) {
            val hub = towns[0]
            for (i in 1 until towns.size) {
                carveRoad(terrain, roads, w, h, hub.x to hub.y, towns[i].x to towns[i].y)
            }
            objects.filter { it.type in setOf("MINE", "BANK", "FORT", "TEAR") }.forEach { obj ->
                carveRoad(terrain, roads, w, h, hub.x to hub.y, obj.x to obj.y)
            }
        }

        var state = GameState(
            packId = content.pack.packId,
            scenarioId = scenario.id,
            seed = seed,
            day = 1,
            activePlayer = firstHumanOrZero(players),
            players = players,
            mapW = w,
            mapH = h,
            terrain = terrain.toList(),
            roads = roads.toList(),
            objects = objects,
            towns = towns,
            heroes = heroes,
            explored = players.map { emptySet<Int>() },
            log = listOf("📜 ${scenario.name}: Tag 1 – ${scenario.description}"),
            heroCounter = heroCounter,
            objCounter = objCounter,
            campaignId = campaignId,
            campaignMission = campaignMission,
            dynasty = dynasty?.copy(appliesToPlayer = firstHumanOrZero(players))
        )

        // Nebel aufdecken
        state.towns.forEach { state = revealFog(state, it.owner, it.x, it.y) }
        state.heroes.forEach { state = revealFog(state, it.owner, it.x, it.y) }
        return state
    }

    private fun firstHumanOrZero(players: List<Player>): Int =
        players.indexOfFirst { it.isHuman }.takeIf { it >= 0 } ?: 0

    private fun heroInstance(
        id: String, def: HeroDef, owner: Int, x: Int, y: Int, inTownId: String?, content: GameContent
    ): HeroInstance {
        val h = HeroInstance(
            id = id, defId = def.id, name = def.name, factionId = def.factionId, owner = owner,
            baseAtk = def.attack, baseDef = def.defense, basePow = def.power, baseKnow = def.knowledge,
            skills = def.startSkills.associateWith { 1 },
            spells = def.startSpells,
            army = Army(def.startArmy),
            x = x, y = y, inTownId = inTownId
        )
        val stats = HeroSystem.heroStats(h, content)
        return h.copy(
            movementLeft = stats.movement,
            mana = stats.knowledge * 10
        )
    }

    private fun generateTerrain(w: Int, h: Int, rng: Random): Array<String> {
        val t = Array(w * h) { "grass" }

        // Bergketten: unpassierbare Rufer von Rand zu Rand, mit Lücken
        repeat(2) {
            var x = rng.nextInt(w / 4, 3 * w / 4)
            var y = if (rng.nextBoolean()) 0 else h - 1
            val dirY = if (y == 0) 1 else -1
            while (y in 0 until h) {
                t[y * w + x] = "mountain"
                if (rng.nextInt(3) == 0) {
                    val xx = (x + (if (rng.nextBoolean()) 1 else -1)).coerceIn(0, w - 1)
                    t[y * w + xx] = "mountain"
                }
                if (rng.nextInt(5) != 0) y += dirY   // Lücken lassen
                x = (x + rng.nextInt(3) - 1).coerceIn(0, w - 1)
            }
        }

        // Seen: unpassierbare Wasser-Blobs
        repeat(3) {
            val cx = rng.nextInt(3, w - 3)
            val cy = rng.nextInt(3, h - 3)
            val r = 2 + rng.nextInt(3)
            for (yy in (cy - r)..(cy + r)) for (xx in (cx - r)..(cx + r)) {
                if (xx in 0 until w && yy in 0 until h && HexMath.distance(xx, yy, cx, cy) <= r) {
                    if (t[yy * w + xx] == "grass") t[yy * w + xx] = "water"
                }
            }
        }

        // Wald-Cluster (passierbar, teuer)
        repeat(6) {
            val cx = rng.nextInt(2, w - 2)
            val cy = rng.nextInt(2, h - 2)
            val r = 2 + rng.nextInt(4)
            for (yy in (cy - r)..(cy + r)) for (xx in (cx - r)..(cx + r)) {
                if (xx in 0 until w && yy in 0 until h && HexMath.distance(xx, yy, cx, cy) <= r) {
                    if (t[yy * w + xx] == "grass") t[yy * w + xx] = "forest"
                }
            }
        }

        // Klimazonen: eine Schneeecke + eine Wüstenecke
        listOf(0 to 0, w - 1 to 0, 0 to h - 1, w - 1 to h - 1).shuffled(rng).take(2)
            .forEachIndexed { i, (cx, cy) ->
                val type = if (i == 0) "snow" else "sand"
                val max = (w + h) / 3
                for (yy in 0 until h) for (xx in 0 until w) {
                    if (t[yy * w + xx] != "grass") continue
                    val d = HexMath.distance(xx, yy, cx, cy)
                    if (d < max && rng.nextInt(max) < (max - d)) t[yy * w + xx] = type
                }
            }
        return t
    }

    /** Erreichbare Kacheln (BFS über passierbares Gelände) von den Stadt-Positionen. */
    private fun reachableTiles(
        terrain: Array<String>, w: Int, h: Int, towns: List<Pair<Int, Int>>
    ): Set<Int> {
        // Wasser ist mit hohen Kosten passierbar -> Strassen queren Fluesse als Bruecken
        val passable = { x: Int, y: Int ->
            x in 0 until w && y in 0 until h && terrain[y * w + x] != "mountain"
        }
        val seen = mutableSetOf<Int>()
        val queue = ArrayDeque<Pair<Int, Int>>()
        towns.forEach { (x, y) ->
            if (passable(x, y)) { queue.add(x to y); seen.add(y * w + x) }
        }
        while (queue.isNotEmpty()) {
            val (x, y) = queue.removeFirst()
            HexMath.neighbors(x, y).forEach { (nx, ny) ->
                val idx = ny * w + nx
                if (idx !in seen && passable(nx, ny)) {
                    seen.add(idx)
                    queue.add(nx to ny)
                }
            }
        }
        return seen
    }

    /** Carvt eine Straße von 'from' nach 'to' über passierbares Gelände (A*-Dijkstra). */
    private fun carveRoad(
        terrain: Array<String>, roads: BooleanArray, w: Int, h: Int,
        from: Pair<Int, Int>, to: Pair<Int, Int>
    ) {
        val passable = { x: Int, y: Int ->
            x in 0 until w && y in 0 until h && terrain[y * w + x] != "mountain" && terrain[y * w + x] != "water"
        }
        if (!passable(from.first, from.second) || !passable(to.first, to.second)) return
        val startIdx = from.second * w + from.first
        val goalIdx = to.second * w + to.first
        val n = w * h
        val dist = IntArray(n) { Int.MAX_VALUE }
        val came = IntArray(n) { -1 }
        dist[startIdx] = 0
        // A* mit PriorityQueue: hexDistanz zum Ziel als Heuristik (cost >= 1)
        val pq = java.util.PriorityQueue<IntArray>(n.coerceAtMost(1 shl 14)) { a, b -> a[1] - b[1] }
        pq.add(intArrayOf(startIdx, 0))
        while (pq.isNotEmpty()) {
            val top = pq.poll()
            val cur = top[0]; val d = top[1]
            if (d > dist[cur]) continue          // veralteter Eintrag
            if (cur == goalIdx) break
            val cx = cur % w; val cy = cur / w
            HexMath.neighbors(cx, cy).forEach { (nx, ny) ->
                if (!passable(nx, ny)) return@forEach
                val ni = ny * w + nx
                val nd = d + when (terrain[ni]) {
                    "grass" -> 1; "forest", "hills" -> 2; "water" -> 6; else -> 3
                }
                if (nd < dist[ni]) {
                    dist[ni] = nd
                    came[ni] = cur
                    pq.add(intArrayOf(ni, nd))
                }
            }
        }
        if (dist[goalIdx] == Int.MAX_VALUE) return
        var cur = goalIdx
        var guard = 0
        while (cur != -1 && guard++ < n) {
            roads[cur] = true
            cur = came[cur]
        }
    }

    private fun townPositions(w: Int, h: Int, players: Int): List<Pair<Int, Int>> = when {
        players <= 2 -> listOf(2 to h / 2, w - 3 to h / 2)
        players == 3 -> listOf(2 to h / 4, w - 3 to h / 4, w / 2 to h - 3)
        else -> listOf(2 to 2, w - 3 to 2, 2 to h - 3, w - 3 to h - 3)
    }

    private fun clearArea(terrain: Array<String>, w: Int, h: Int, cx: Int, cy: Int, radius: Int) {
        for (y in (cy - radius)..(cy + radius)) for (x in (cx - radius)..(cx + radius)) {
            if (x in 0 until w && y in 0 until h && HexMath.distance(x, y, cx, cy) <= radius) {
                terrain[y * w + x] = "grass"
            }
        }
    }

    /** Passierbare Regionen labeln (Berg/Wasser trennen). */
    private class Regions(val id: IntArray) {
        fun regionOf(idx: Int): Int = id.getOrElse(idx) { -1 }
    }

    private fun passableRegions(terrain: Array<String>, w: Int, h: Int): Regions {
        val id = IntArray(w * h) { -1 }
        var next = 0
        for (start in 0 until w * h) {
            if (id[start] != -1) continue
            val t = terrain[start]
            if (t == "mountain" || t == "water") continue
            // Flood-Fill
            val queue = ArrayDeque<Int>()
            queue.add(start); id[start] = next
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                val cx = cur % w; val cy = cur / w
                HexMath.neighbors(cx, cy).forEach { (nx, ny) ->
                    if (nx !in 0 until w || ny !in 0 until h) return@forEach
                    val ni = ny * w + nx
                    if (id[ni] != -1) return@forEach
                    val nt = terrain[ni]
                    if (nt == "mountain" || nt == "water") return@forEach
                    id[ni] = next
                    queue.add(ni)
                }
            }
            next++
        }
        return Regions(id)
    }

    /**
     * Verbindet ALLE passierbaren Regionen mit der Haupt-Region (Stadt des
     * ersten Spielers): gecarvte Gras-Korridore durch Berge/Seen – damit ist
     * die gesamte Karte bespielbar und Objekte überall platzierbar.
     */
    private fun ensureConnected(terrain: Array<String>, w: Int, h: Int, towns: List<Town>, rng: Random) {
        val hubIdx = if (towns.isNotEmpty()) towns[0].y * w + towns[0].x else return
        var guard = 0
        while (guard++ < 12) {
            val regions = passableRegions(terrain, w, h)
            val main = regions.regionOf(hubIdx)
            if (main == -1) return
            val others = HashMap<Int, Int>()   // regionId -> erste Kachel
            for (i in terrain.indices) {
                val r = regions.regionOf(i)
                if (r != -1 && r != main) others.putIfAbsent(r, i)
            }
            if (others.isEmpty()) return
            others.values.take(8).forEach { idx ->
                var bestMain = hubIdx
                var bestD = Int.MAX_VALUE
                for (i in terrain.indices) {
                    if (regions.regionOf(i) == main) {
                        val d = HexMath.distance(i % w, i / w, idx % w, idx / w)
                        if (d < bestD) { bestD = d; bestMain = i }
                    }
                }
                carveCorridor(terrain, w, h, bestMain % w to bestMain / w, idx % w to idx / w, rng)
            }
        }
    }

    /** Gerader Gras-Korridor (2 breit) zwischen zwei Punkten – räumt Berge/Seen weg. */
    private fun carveCorridor(terrain: Array<String>, w: Int, h: Int, a: Pair<Int, Int>, b: Pair<Int, Int>, rng: Random) {
        var x = a.first; var y = a.second
        fun clear(xx: Int, yy: Int) {
            if (xx in 0 until w && yy in 0 until h) {
                val t = terrain[yy * w + xx]
                if (t == "mountain" || t == "water") terrain[yy * w + xx] = "grass"
            }
        }
        clear(x, y)
        var safety = 0
        while ((x != b.first || y != b.second) && safety++ < w + h) {
            if (x != b.first && (y == b.second || rng.nextBoolean())) x += if (b.first > x) 1 else -1
            else y += if (b.second > y) 1 else -1
            clear(x, y)
            clear((x + 1).coerceAtMost(w - 1), y)
        }
    }

    private fun isFreeSpot(
        @Suppress("UNUSED_PARAMETER") state0: Any?, terrain: Array<String>, w: Int, h: Int,
        towns: List<Town>, objects: List<MapObject>, x: Int, y: Int
    ): Boolean {
        if (x !in 0 until w || y !in 0 until h) return false
        val t = terrain[y * w + x]
        if (t == "mountain" || t == "water") return false
        if (towns.any { HexMath.distance(it.x, it.y, x, y) < 4 }) return false
        if (objects.any { it.x == x && it.y == y && !it.taken }) return false
        return true
    }

    // ============================================================
    //  Nebel
    // ============================================================

    fun revealFog(state: GameState, playerId: Int, cx: Int, cy: Int): GameState {
        val newTiles = mutableSetOf<Int>()
        for (y in (cy - FOG_RADIUS)..(cy + FOG_RADIUS)) {
            for (x in (cx - FOG_RADIUS)..(cx + FOG_RADIUS)) {
                if (state.inBounds(x, y) && HexMath.distance(x, y, cx, cy) <= FOG_RADIUS) {
                    newTiles.add(state.idx(x, y))
                }
            }
        }
        val explored = state.explored.mapIndexed { i, set ->
            if (i == playerId) set + newTiles else set
        }
        return state.copy(explored = explored)
    }

    fun isExplored(state: GameState, playerId: Int, x: Int, y: Int): Boolean =
        state.explored.getOrNull(playerId)?.contains(state.idx(x, y)) == true

    // ============================================================
    //  Bewegung
    // ============================================================

    /** Für die Hervorhebung: erreichbare Felder mit Kosten. */
    fun reachableTiles(state: GameState, content: GameContent, heroId: String): Map<Int, Int> {
        val hero = state.hero(heroId) ?: return emptyMap()
        return HexMath.reachable(
            state, content, Hex(hero.x, hero.y), hero.movementLeft
        ) { x, y -> tileBlockedFor(state, x, y) }
    }

    fun pathTo(state: GameState, content: GameContent, heroId: String, tx: Int, ty: Int): List<Hex>? {
        val hero = state.hero(heroId) ?: return null
        if (hero.inTownId != null && hero.x == tx && hero.y == ty) return null
        return HexMath.path(
            state, content, Hex(hero.x, hero.y), Hex(tx, ty)
        ) { x, y -> tileBlockedFor(state, x, y) }
    }

    fun pathCost(state: GameState, content: GameContent, heroId: String, path: List<Hex>): Int {
        val hero = state.hero(heroId) ?: return 0
        var cost = 0
        var budget = hero.movementLeft
        for (hex in path) {
            val c = HexMath.tileCost(state, content, hex.x, hex.y)
            if (c < 0 || budget < c) break
            cost += c
            budget -= c
        }
        return cost
    }

    /** Radius (in Hexen), in dem eine Area-of-Control-Festung Minen beansprucht. */
    const val AOC_RADIUS = 3

    /** Tiles, die den Weg blockieren (Helden, Wächter, Banken, Festen, Gral, feindliche Städte). */
    private fun tileBlockedFor(state: GameState, x: Int, y: Int): Boolean {
        if (state.heroAt(x, y) != null) return true
        val obj = state.objectAt(x, y)
        if (obj != null && obj.type in setOf("GUARD", "BANK", "FORT", "TEAR")) return true
        val town = state.townAt(x, y)
        if (town != null && town.owner != state.activePlayer) return true
        return false
    }

    /**
     * Helden bewegen (HoMM-Stil: so weit wie Bewegungspunkte reichen).
     * Löst Kämpfe, Aufsammeln, Minen-Eroberung und Stadteintritt aus.
     */
    fun moveHero(state: GameState, content: GameContent, heroId: String, tx: Int, ty: Int): GameState {
        var s = state
        val hero = s.hero(heroId) ?: return s
        if (hero.owner != s.activePlayer) return s
        if (s.battle != null) return s
        if (hero.movementLeft <= 0) return s
        if (!s.inBounds(tx, ty)) return s

        val path = pathTo(s, content, heroId, tx, ty) ?: return s

        // Held verlässt seine Stadt
        var cur = if (hero.inTownId != null) hero.copy(inTownId = null) else hero
        s = s.copy(heroes = s.heroes.map { if (it.id == heroId) cur else it })

        for (hex in path) {
            val nextX = hex.x
            val nextY = hex.y

            // Wächter / Bank / Festung / Gral / feindlicher Held / feindliche Stadt → Kampf vom aktuellen Feld
            val guard = s.objectAt(nextX, nextY)?.takeIf { it.type in setOf("GUARD", "BANK", "FORT", "TEAR") }
            val enemyHero = s.heroAt(nextX, nextY)?.takeIf { it.owner != s.activePlayer }
            val enemyTown = s.townAt(nextX, nextY)?.takeIf { it.owner != s.activePlayer }
            if (guard != null || enemyHero != null || enemyTown != null) {
                if (cur.army.stacks.none { it.count > 0 }) return s // ohne Armee kein Angriff
                s = startBattleAt(s, content, heroId, nextX, nextY)
                return s
            }

            // Eigene Stadt → einreten
            val ownTown = s.townAt(nextX, nextY)?.takeIf { it.owner == s.activePlayer }
            if (ownTown != null) {
                s = s.copy(
                    heroes = s.heroes.map { if (it.id == heroId) it.copy(x = nextX, y = nextY, inTownId = ownTown.id) else it }
                )
                s = revealFog(s, s.activePlayer, nextX, nextY)
                return s
            }

            val cost = HexMath.tileCost(s, content, nextX, nextY)
            if (cost < 0 || cur.movementLeft < cost) break

            cur = cur.copy(x = nextX, y = nextY, movementLeft = cur.movementLeft - cost)
            s = s.copy(heroes = s.heroes.map { if (it.id == heroId) cur else it })
            s = revealFog(s, s.activePlayer, nextX, nextY)

            // Interaktionen
            s = interact(s, content, heroId, nextX, nextY)
            if (s.battle != null) return s
        }
        return s
    }

    /** Objekte auf dem aktuellen Feld abarbeiten. */
    private fun interact(state: GameState, content: GameContent, heroId: String, x: Int, y: Int): GameState {
        var s = state
        val obj = s.objectAt(x, y) ?: return s
        val hero = s.hero(heroId) ?: return s
        when (obj.type) {
            "PILE" -> {
                val res = Resource.valueOf(obj.resource ?: "GOLD")
                s = s.copy(
                    players = s.players.map {
                        if (it.id == hero.owner) it.copy(resources = it.resources.gain(mapOf(res to obj.amount))) else it
                    },
                    objects = s.objects.map { if (it.id == obj.id) it.copy(taken = true) else it }
                )
                s = appendLog(s, "💰 ${hero.name} findet ${obj.amount} ${resName(res)}.")
            }
            "CHEST" -> {
                val xp = obj.amount / 2 + 200
                s = s.copy(
                    players = s.players.map {
                        if (it.id == hero.owner)
                            it.copy(resources = it.resources.gain(mapOf(Resource.GOLD to obj.amount))) else it
                    },
                    objects = s.objects.map { if (it.id == obj.id) it.copy(taken = true) else it }
                )
                s = s.copy(heroes = s.heroes.map {
                    if (it.id == heroId)
                        HeroSystem.grantXp(it, xp.toLong(), content, Random(s.seed + s.rngCalls)) else it
                })
                s = appendLog(s, "🧰 Truhe: ${obj.amount} Gold und $xp EP für ${hero.name}.")
            }
            "ARTIFACT" -> {
                val artId = obj.artifactId ?: return s
                s = s.copy(
                    heroes = s.heroes.map { if (it.id == heroId) it.copy(artifacts = it.artifacts + artId) else it },
                    objects = s.objects.map { if (it.id == obj.id) it.copy(taken = true) else it }
                )
                s = appendLog(s, "💎 ${hero.name} findet: ${content.artifact(artId)?.name ?: artId}!")
            }
            "MINE" -> {
                if (obj.owner != hero.owner) {
                    s = s.copy(objects = s.objects.map { if (it.id == obj.id) it.copy(owner = hero.owner) else it })
                    val res = Resource.valueOf(obj.resource ?: "GOLD")
                    s = appendLog(s, "⛏ ${hero.name} erobert: ${mineName(res)}.")
                }
            }
            "SHRINE" -> {
                // Lernstein: einmalige Erfahrung
                s = s.copy(
                    objects = s.objects.map { if (it.id == obj.id) it.copy(taken = true) else it },
                    heroes = s.heroes.map {
                        if (it.id == heroId)
                            HeroSystem.grantXp(it, obj.amount.toLong(), content, Random(s.seed + s.rngCalls)) else it
                    }
                )
                s = appendLog(s, "📜 Lernstein: ${hero.name} gewinnt ${obj.amount} EP.")
            }
            "WHEEL" -> {
                // Windmühle: einmalige Rohstoffe
                val res = Resource.valueOf(obj.resource ?: "WOOD")
                s = s.copy(
                    players = s.players.map {
                        if (it.id == hero.owner) it.copy(resources = it.resources.gain(mapOf(res to obj.amount))) else it
                    },
                    objects = s.objects.map { if (it.id == obj.id) it.copy(taken = true) else it }
                )
                s = appendLog(s, "🌬 Windmühle: ${obj.amount} ${resName(res)} geschenkt.")
            }
        }
        return s
    }

    fun resName(res: Resource): String = when (res) {
        Resource.GOLD -> "Gold"; Resource.WOOD -> "Holz"; Resource.ORE -> "Erz"
        Resource.CRYSTAL -> "Kristall"; Resource.GEMS -> "Edelsteine"; Resource.AETHER -> "Äther"
    }

    private fun mineName(res: Resource): String = when (res) {
        Resource.GOLD -> "Goldmine"
        Resource.WOOD -> "Sägewerk"
        Resource.ORE -> "Erzgrube"
        Resource.CRYSTAL -> "Kristallmine"
        Resource.GEMS -> "Edelsteinmine"
        Resource.AETHER -> "Ätherquelle"
    }

    /** Kampf gegen das Ziel auf (x, y) starten. */
    fun startBattleAt(state: GameState, content: GameContent, attackerHeroId: String, tx: Int, ty: Int): GameState {
        val attacker = state.hero(attackerHeroId) ?: return state

        val guard = state.objectAt(tx, ty)?.takeIf { it.type in setOf("GUARD", "BANK", "FORT", "TEAR") }
        val enemyHero = state.heroAt(tx, ty)?.takeIf { it.owner != state.activePlayer }
        val enemyTown = state.townAt(tx, ty)?.takeIf { it.owner != state.activePlayer }

        val battle = when {
            guard != null && guard.type == "BANK" -> CombatEngine.startBattle(
                state, content, attackerHeroId, null, attacker.army,
                Army(guard.guards), -1, null, "bank:${guard.id}"
            )
            guard != null && guard.type == "FORT" -> CombatEngine.startBattle(
                state, content, attackerHeroId, null, attacker.army,
                Army(guard.guards), -1, null, "fort:${guard.id}"
            )
            guard != null && guard.type == "TEAR" -> CombatEngine.startBattle(
                state, content, attackerHeroId, null, attacker.army,
                Army(guard.guards), -1, null, "tear:${guard.id}"
            )
            guard != null -> CombatEngine.startBattle(
                state, content, attackerHeroId, null, attacker.army,
                Army(guard.guards), -1, null, "guard:${guard.id}"
            )
            enemyHero != null -> CombatEngine.startBattle(
                state, content, attackerHeroId, enemyHero.id, attacker.army,
                enemyHero.army, enemyHero.owner, null, "hero:${enemyHero.id}"
            )
            enemyTown != null -> {
                val stationed = state.heroes.firstOrNull {
                    it.alive && it.inTownId == enemyTown.id && it.owner == enemyTown.owner
                }
                val defArmy = if (stationed != null) enemyTown.garrison.addAll(stationed.army) else enemyTown.garrison
                // Belagerung, wenn eine Festung steht
                val siege = enemyTown.buildings.contains("gen_fort")
                CombatEngine.startBattle(
                    state, content, attackerHeroId, stationed?.id, attacker.army,
                    defArmy, enemyTown.owner, enemyTown.id, "town:${enemyTown.id}", siege = siege
                )
            }
            else -> return state
        }
        return state.copy(battle = battle)
    }

    // ============================================================
    //  Tag / Woche
    // ============================================================

    fun endTurn(state: GameState, content: GameContent): GameState {
        var s = state
        if (s.battle != null || s.winner != null) return s

        var next = s.activePlayer + 1
        if (next >= s.players.size) {
            next = 0
            s = newDay(s, content)
        }
        s = s.copy(activePlayer = next)
        s = checkEliminations(s)

        // KI-Tage abarbeiten, bis ein Mensch wieder am Zug ist
        var guard = 0
        while (s.winner == null && guard++ < 500) {
            val p = s.players[s.activePlayer]
            if (p.isHuman && s.activePlayer !in s.eliminated) break
            if (s.activePlayer !in s.eliminated && !p.isHuman) {
                s = AiPlayer.aiDay(s, content, s.activePlayer)
            }
            var n2 = s.activePlayer + 1
            if (n2 >= s.players.size) {
                n2 = 0
                s = newDay(s, content)
            }
            s = s.copy(activePlayer = n2)
            s = checkEliminations(s)
        }
        return s
    }

    private fun newDay(state: GameState, content: GameContent): GameState {
        var s = state.copy(day = state.day + 1)

        // Einkommen
        s.players.forEach { p ->
            if (s.isAlive(p.id)) {
                var income = mapOf(Resource.GOLD to BASE_GOLD_INCOME)
                s.townsOf(p.id).forEach { town ->
                    town.buildings.forEach { bId ->
                        val effects = content.building(bId)?.effects ?: return@forEach
                        effects.forEach { (code, v) ->
                            val res = when (code) {
                                "income_gold" -> Resource.GOLD
                                "income_wood" -> Resource.WOOD
                                "income_ore" -> Resource.ORE
                                "income_crystal" -> Resource.CRYSTAL
                                "income_gems" -> Resource.GEMS
                                "income_aether" -> Resource.AETHER
                                else -> null
                            }
                            if (res != null) income = income.gain(mapOf(res to v))
                        }
                    }
                }
                s.objects.filter { it.type == "MINE" && it.owner == p.id && !it.taken }.forEach { mine ->
                    val res = Resource.valueOf(mine.resource ?: "GOLD")
                    income = income.gain(mapOf(res to mine.amount))
                }
                s.heroesOf(p.id).forEach { hero ->
                    val stats = HeroSystem.heroStats(hero, content)
                    if (stats.goldDay > 0) income = income.gain(mapOf(Resource.GOLD to stats.goldDay))
                }
                s = s.copy(
                    players = s.players.map {
                        if (it.id == p.id) it.copy(resources = it.resources.gain(income)) else it
                    }
                )
            }
        }

        // Helden: Bewegung & Mana auffrischen, Magiergilde lehrt Zauber
        s = s.copy(heroes = s.heroes.map { hero ->
            if (!hero.alive) hero
            else {
                val stats = HeroSystem.heroStats(hero, content)
                var h = hero.copy(movementLeft = stats.movement, mana = stats.knowledge * 10)
                val town = h.inTownId?.let { s.town(it) }
                if (town != null && town.owner == h.owner) {
                    val guildLevel = town.buildings.maxOfOrNull { bId ->
                        content.building(bId)?.effects?.get("spells") ?: 0
                    } ?: 0
                    if (guildLevel > 0) {
                        val known = content.spells.values.filter { it.level <= guildLevel }
                            .map { it.id }.filter { it !in h.spells }
                        if (known.isNotEmpty()) h = h.copy(spells = h.spells + known.take(2))
                    }
                }
                h
            }
        })

        // Städte: Bau-Flag zurücksetzen
        s = s.copy(towns = s.towns.map { it.copy(builtToday = false) })

        // Karawanen weiterbewegen
        s = advanceCaravans(s)

        // Wochenwachstum
        if (s.day > 1 && (s.day - 1) % 7 == 0) {
            s = weeklyGrowth(s, content)
            s = appendLog(s, "📅 Woche ${(s.day - 1) / 7 + 1}: ${content.text("week_of_growth")}")
        }

        s = appendLog(s, "— Tag ${s.day} —")
        return s
    }

    private fun weeklyGrowth(state: GameState, content: GameContent): GameState {
        val towns = state.towns.map { town ->
            var available = town.available
            val growthPct = town.buildings.sumOf { bId ->
                content.building(bId)?.effects?.get("growth_pct") ?: 0
            }
            town.buildings.forEach { bId ->
                val b = content.building(bId) ?: return@forEach
                val cid = b.creatureId ?: return@forEach
                val creature = content.creature(cid) ?: return@forEach
                val base = (creature.growth * (100 + growthPct) / 100).coerceAtLeast(1)
                available = available + (cid to ((available[cid] ?: 0) + base))
            }
            town.copy(available = available)
        }
        return state.copy(towns = towns)
    }

    fun checkEliminations(state: GameState): GameState {
        var s = state
        val aliveNow = (0 until s.players.size).filter { s.townsOf(it).isNotEmpty() || s.heroesOf(it).isNotEmpty() }
        val newEliminated = s.eliminated + (0 until s.players.size).filter { it !in aliveNow && it !in s.eliminated }
        if (newEliminated.size > s.eliminated.size) {
            s = s.copy(eliminated = newEliminated)
            s = appendLog(s, "☠ ${contentTextFall()}")
        }
        val alive = (0 until s.players.size).filter { it !in s.eliminated }
        if (alive.size <= 1 && s.winner == null) {
            s = s.copy(winner = alive.firstOrNull() ?: 0)
        }
        // Alle Menschen tot → Partie für den Menschen verloren
        val humans = (0 until s.players.size).filter { s.players[it].isHuman }
        if (humans.isNotEmpty() && humans.all { it in s.eliminated } && s.winner == null) {
            s = s.copy(winner = alive.firstOrNull() ?: 0)
        }
        return s
    }

    private fun contentTextFall(): String = "Ein Herrscher wurde ausgelöscht!"

    // ============================================================
    //  Stadt: Bauen & Rekrutieren
    // ============================================================

    fun canBuild(state: GameState, content: GameContent, townId: String, buildingId: String): Boolean {
        val town = state.town(townId) ?: return false
        if (town.owner != state.activePlayer) return false
        if (town.builtToday) return false
        if (buildingId in town.buildings) return false
        val def = content.building(buildingId) ?: return false
        if (def.factionId != null && def.factionId != town.factionId) return false
        if (def.requires.any { it !in town.buildings }) return false
        return state.player(town.owner).resources.affords(def.cost)
    }

    fun build(state: GameState, content: GameContent, townId: String, buildingId: String): GameState {
        if (!canBuild(state, content, townId, buildingId)) return state
        val town = state.town(townId)!!
        val def = content.building(buildingId)!!
        var s = state.copy(
            players = state.players.map {
                if (it.id == town.owner) it.copy(resources = it.resources.pay(def.cost)) else it
            },
            towns = state.towns.map {
                if (it.id == townId) it.copy(
                    buildings = it.buildings + buildingId,
                    builtToday = true,
                    available = def.creatureId?.let { cid ->
                        it.available + (cid to ((it.available[cid] ?: 0) + (content.creature(cid)?.growth ?: 0)))
                    } ?: it.available
                ) else it
            }
        )
        s = appendLog(s, "🏗 ${town.name}: ${def.name} errichtet.")
        return s
    }

    /**
     * Alternate Upgrade (TotE): Wenn die Stadt ein Upgrade-Gebäude (Effekt
     * "upgrade", creatureId = verbesserte Kreatur) für diese Linie besitzt,
     * kommt die Einheit modernisiert heraus.
     */
    fun recruitUpgradeFor(state: GameState, content: GameContent, townId: String, creatureId: String): CreatureDef? {
        val town = state.town(townId) ?: return null
        town.buildings.forEach { bId ->
            val b = content.building(bId) ?: return@forEach
            if (!b.effects.containsKey("upgrade")) return@forEach
            val upId = b.creatureId ?: return@forEach
            val up = content.creature(upId) ?: return@forEach
            val base = content.creatures.values.firstOrNull { it.upgradesTo == up.id } ?: return@forEach
            if (base.id == creatureId) return up
        }
        return null
    }

    fun hireCreatures(state: GameState, content: GameContent, townId: String, creatureId: String, count: Int): GameState {
        var s = state
        val town = s.town(townId) ?: return s
        if (town.owner != s.activePlayer || count <= 0) return s
        val dwelling = town.buildings.firstOrNull { bId ->
            content.building(bId)?.creatureId == creatureId
        } ?: return s
        val creature = content.creature(creatureId) ?: return s
        val upgraded = recruitUpgradeFor(s, content, townId, creatureId) ?: creature
        val available = town.available[creatureId] ?: 0
        val n = count.coerceAtMost(available)
        if (n <= 0) return s

        var totalCost = emptyMap<Resource, Int>()
        repeat(n) { totalCost = totalCost.gain(upgraded.cost) }
        if (!s.player(town.owner).resources.affords(totalCost)) return s

        s = s.copy(players = s.players.map {
            if (it.id == town.owner) it.copy(resources = it.resources.pay(totalCost)) else it
        })
        s = s.copy(towns = s.towns.map {
            if (it.id == townId) it.copy(available = it.available + (creatureId to (available - n))) else it
        })

        val stack = Stack(upgraded.id, n)
        val stationed = s.heroes.firstOrNull { it.alive && it.inTownId == townId && it.owner == town.owner }
        s = if (stationed != null) {
            s.copy(heroes = s.heroes.map { if (it.id == stationed.id) it.copy(army = it.army.add(stack)) else it })
        } else {
            s.copy(towns = s.towns.map { if (it.id == townId) it.copy(garrison = it.garrison.add(stack)) else it })
        }
        val upgradeNote = if (upgraded.id != creatureId) " (⬆ modernisiert)" else ""
        s = appendLog(s, "⚔ ${upgraded.name} ×$n rekrutiert$upgradeNote (${town.name}).")
        return s
    }

    /** Karawane mit einem Garnisons-Stack zu einer anderen eigenen Stadt senden. */
    fun sendCaravan(state: GameState, content: GameContent, fromTownId: String, toTownId: String, stackIndex: Int): GameState {
        var s = state
        val from = s.town(fromTownId) ?: return s
        val to = s.town(toTownId) ?: return s
        if (from.owner != s.activePlayer || to.owner != s.activePlayer || from.id == to.id) return s
        val stack = from.garrison.stacks.getOrNull(stackIndex) ?: return s
        if (stack.count <= 0) return s
        val dist = HexMath.distance(from.x, from.y, to.x, to.y)
        val days = max(1, (dist + 3) / 4)
        s = s.copy(
            towns = s.towns.map {
                if (it.id == fromTownId) it.copy(garrison = it.garrison.replaceAt(stackIndex, Stack(stack.creatureId, 0))) else it
            },
            caravans = s.caravans + Caravan(
                id = "cv${s.caravanCounter}", owner = s.activePlayer,
                fromTownId = fromTownId, toTownId = toTownId,
                stacks = listOf(stack), daysLeft = days
            ),
            caravanCounter = s.caravanCounter + 1
        )
        s = appendLog(s, "🚚 Karawane von ${from.name} nach ${to.name} gestartet ($days Tage).")
        return s
    }

    /** Karawanen einen Tag weiterbewegen; angegekommene Truppen in die Garnison füllen. */
    private fun advanceCaravans(state: GameState): GameState {
        if (state.caravans.isEmpty()) return state
        var s = state
        val arrived = mutableListOf<Caravan>()
        val traveling = mutableListOf<Caravan>()
        s.caravans.forEach { c ->
            if (c.daysLeft <= 1) arrived.add(c) else traveling.add(c.copy(daysLeft = c.daysLeft - 1))
        }
        s = s.copy(caravans = traveling)
        arrived.forEach { c ->
            val targetName = s.town(c.toTownId)?.name ?: c.toTownId
            s = s.copy(
                towns = s.towns.map {
                    if (it.id == c.toTownId) it.copy(garrison = it.garrison.addAll(Army(c.stacks))) else it
                }
            )
            s = appendLog(s, "🚚 Karawane angekommen in $targetName (${c.stacks.sumOf { it.count }} Einheiten).")
        }
        return s
    }

    fun heroLimitFor(state: GameState, playerId: Int, content: GameContent): Int {
        val taverns = state.townsOf(playerId).count { t ->
            t.buildings.any { bId -> content.building(bId)?.effects?.containsKey("hero_limit") == true }
        }
        return (2 + 2 * taverns).coerceAtMost(5)
    }

    fun hireableHeroDefs(state: GameState, townId: String, content: GameContent): List<HeroDef> {
        val town = state.town(townId) ?: return emptyList()
        val already = state.heroes.map { it.defId }.toSet()
        return content.hireableHeroes(town.factionId).filter { it.id !in already }
    }

    fun hireHero(state: GameState, content: GameContent, townId: String, heroDefId: String): GameState {
        var s = state
        val town = s.town(townId) ?: return s
        if (town.owner != s.activePlayer) return s
        val def = content.heroDef(heroDefId) ?: return s
        val playerId = town.owner
        if (s.heroesOf(playerId).size >= heroLimitFor(s, playerId, content)) return s
        if (!s.player(playerId).resources.affords(mapOf(Resource.GOLD to HIRE_HERO_COST))) return s
        if (s.heroes.any { it.defId == heroDefId && it.owner == playerId && it.alive }) return s

        s = s.copy(players = s.players.map {
            if (it.id == playerId) it.copy(resources = it.resources.pay(mapOf(Resource.GOLD to HIRE_HERO_COST))) else it
        })
        val instance = heroInstance(
            "h${s.heroCounter}", def, playerId, town.x, town.y, town.id, content
        )
        s = s.copy(
            heroes = s.heroes + instance,
            heroCounter = s.heroCounter + 1
        )
        s = appendLog(s, "🤝 ${def.name} tritt in Eure Dienste (${town.name}).")
        return s
    }

    /** Alle Helden in einer Stadt (lebendig, Besitzer = Stadtbesitzer). */
    fun heroesInTown(state: GameState, townId: String): List<HeroInstance> {
        val town = state.town(townId) ?: return emptyList()
        return state.heroes.filter { it.alive && it.owner == town.owner && it.inTownId == townId }
    }

    /**
     * Kreaturen-Stack zwischen zwei Helden in derselben Stadt übertragen.
     * count = Anzahl Einheiten (1..stack.count).
     */
    fun transferCreatureHeroToHero(
        state: GameState, content: GameContent,
        townId: String, fromHeroId: String, toHeroId: String,
        stackIndex: Int, count: Int
    ): GameState {
        val town = state.town(townId) ?: return state
        val from = state.hero(fromHeroId) ?: return state
        val to = state.hero(toHeroId) ?: return state
        if (from.id == to.id) return state
        if (from.owner != town.owner || to.owner != town.owner) return state
        if (!from.alive || !to.alive) return state
        if (from.inTownId != townId || to.inTownId != townId) return state
        val stack = from.army.stacks.getOrNull(stackIndex) ?: return state
        if (stack.count <= 0) return state
        val n = count.coerceIn(1, stack.count)
        if (to.army.stacks.size >= Army.MAX_STACKS && to.army.stacks.none { it.creatureId == stack.creatureId }) return state

        val rest = stack.count - n
        return state.copy(
            heroes = state.heroes.map { h ->
                when (h.id) {
                    fromHeroId -> h.copy(army = h.army.replaceAt(stackIndex, Stack(stack.creatureId, rest)))
                    toHeroId -> h.copy(army = h.army.add(stack.copy(count = n)))
                    else -> h
                }
            }
        )
    }

    /** Artefakt zwischen zwei Helden in derselben Stadt übertragen. */
    fun transferArtifact(
        state: GameState, content: GameContent,
        townId: String, fromHeroId: String, toHeroId: String, artifactId: String
    ): GameState {
        val town = state.town(townId) ?: return state
        val from = state.hero(fromHeroId) ?: return state
        val to = state.hero(toHeroId) ?: return state
        if (from.id == to.id) return state
        if (from.owner != town.owner || to.owner != town.owner) return state
        if (!from.alive || !to.alive) return state
        if (from.inTownId != townId || to.inTownId != townId) return state
        if (artifactId !in from.artifacts) return state
        if (to.artifacts.size >= 8) return state
        return state.copy(
            heroes = state.heroes.map { h ->
                when (h.id) {
                    fromHeroId -> h.copy(artifacts = h.artifacts - artifactId)
                    toHeroId -> h.copy(artifacts = h.artifacts + artifactId)
                    else -> h
                }
            }
        )
    }

    /**
     * Stack aufwerten (TotE-Stil): Basis-Kreatur wird gegen Differenzkosten
     * zur Upgraded-Kreatur, wenn die Stadt das Upgrade-Gebäude besitzt.
     * heroId == null → Garnison-Stack.
     */
    fun upgradeStack(
        state: GameState, content: GameContent,
        townId: String, heroId: String?, stackIndex: Int
    ): GameState {
        var s = state
        val town = s.town(townId) ?: return s
        if (town.owner != s.activePlayer) return s
        val stack = if (heroId != null) {
            val hero = s.hero(heroId) ?: return s
            if (hero.inTownId != townId || hero.owner != town.owner) return s
            hero.army.stacks.getOrNull(stackIndex)
        } else {
            town.garrison.stacks.getOrNull(stackIndex)
        } ?: return s
        if (stack.count <= 0) return s

        val base = content.creature(stack.creatureId) ?: return s
        val upId = base.upgradesTo ?: return s
        val up = content.creature(upId) ?: return s
        if (town.buildings.none { bId ->
                val b = content.building(bId)
                b != null && b.effects.containsKey("upgrade") && b.creatureId == upId
            }
        ) return s

        // Differenzkosten je Einheit (nie negativ)
        var diff = emptyMap<Resource, Int>()
        up.cost.forEach { (res, v) ->
            val d = v - (base.cost[res] ?: 0)
            if (d > 0) diff = diff.gain(mapOf(res to d * stack.count))
        }
        if (!s.player(town.owner).resources.affords(diff)) return s

        s = s.copy(
            players = s.players.map {
                if (it.id == town.owner) it.copy(resources = it.resources.pay(diff)) else it
            }
        )
        val newStack = Stack(upId, stack.count)
        s = if (heroId != null) {
            s.copy(heroes = s.heroes.map {
                if (it.id == heroId) it.copy(army = it.army.replaceAt(stackIndex, newStack)) else it
            })
        } else {
            s.copy(towns = s.towns.map {
                if (it.id == townId) it.copy(garrison = it.garrison.replaceAt(stackIndex, newStack)) else it
            })
        }
        return appendLog(s, "⬆ ${base.name} ×${stack.count} zu ${up.name} aufgewertet (${town.name}).")
    }

    /**
     * ALLE Aufwertungsoptionen für einen Stack (verzweigte Upgrades, TotE-Stil):
     * Basis-Kreatur kann über upgradesTo ODER upgradesToAlt aufwerten, wenn
     * das passende Upgrade-Gebäude (effects "upgrade", creatureId = Ziel) existiert.
     * Rueckgabe: Ziel-Kreatur + Differenzkosten je Einheit.
     */
    fun stackUpgradeOptions(
        state: GameState, content: GameContent,
        townId: String, heroId: String?, stackIndex: Int
    ): List<Pair<CreatureDef, Map<Resource, Int>>> {
        val town = state.town(townId) ?: return emptyList()
        if (town.owner != state.activePlayer) return emptyList()
        val stack = if (heroId != null) {
            val hero = state.hero(heroId) ?: return emptyList()
            if (hero.inTownId != townId || hero.owner != town.owner) return emptyList()
            hero.army.stacks.getOrNull(stackIndex)
        } else {
            town.garrison.stacks.getOrNull(stackIndex)
        } ?: return emptyList()
        if (stack.count <= 0) return emptyList()
        val base = content.creature(stack.creatureId) ?: return emptyList()
        val candidates = listOfNotNull(base.upgradesTo, base.upgradesToAlt).distinct()
        return candidates.mapNotNull { upId ->
            val up = content.creature(upId) ?: return@mapNotNull null
            val hasBuilding = town.buildings.any { bId ->
                val b = content.building(bId)
                b != null && b.effects.containsKey("upgrade") && b.creatureId == upId
            }
            if (!hasBuilding) return@mapNotNull null
            var diff = emptyMap<Resource, Int>()
            up.cost.forEach { (res, v) ->
                val d = v - (base.cost[res] ?: 0)
                if (d > 0) diff = diff.gain(mapOf(res to d))
            }
            up to diff
        }
    }

    /** Alte Ein-Option-Abfrage (Kompatibilitaet): erste Option oder null. */
    fun stackUpgradeInfo(
        state: GameState, content: GameContent,
        townId: String, heroId: String?, stackIndex: Int
    ): Pair<CreatureDef, Map<Resource, Int>>? =
        stackUpgradeOptions(state, content, townId, heroId, stackIndex).firstOrNull()

    /**
     * Stack auf die gewaehlte Ziel-Kreatur (upId) aufwerten – Differenzkosten
     * je Einheit, Upgrade-Gebaeude muss vorhanden sein.
     * heroId == null → Garnison-Stack.
     */
    fun upgradeStack(
        state: GameState, content: GameContent,
        townId: String, heroId: String?, stackIndex: Int, upId: String
    ): GameState {
        var s = state
        val town = s.town(townId) ?: return s
        if (town.owner != s.activePlayer) return s
        val stack = if (heroId != null) {
            val hero = s.hero(heroId) ?: return s
            if (hero.inTownId != townId || hero.owner != town.owner) return s
            hero.army.stacks.getOrNull(stackIndex)
        } else {
            town.garrison.stacks.getOrNull(stackIndex)
        } ?: return s
        if (stack.count <= 0) return s

        val base = content.creature(stack.creatureId) ?: return s
        val up = content.creature(upId) ?: return s
        val valid = base.upgradesTo == upId || base.upgradesToAlt == upId
        if (!valid) return s
        if (town.buildings.none { bId ->
                val b = content.building(bId)
                b != null && b.effects.containsKey("upgrade") && b.creatureId == upId
            }
        ) return s

        var diff = emptyMap<Resource, Int>()
        up.cost.forEach { (res, v) ->
            val d = v - (base.cost[res] ?: 0)
            if (d > 0) diff = diff.gain(mapOf(res to d * stack.count))
        }
        if (!s.player(town.owner).resources.affords(diff)) return s

        s = s.copy(
            players = s.players.map {
                if (it.id == town.owner) it.copy(resources = it.resources.pay(diff)) else it
            }
        )
        val newStack = Stack(upId, stack.count)
        s = if (heroId != null) {
            s.copy(heroes = s.heroes.map {
                if (it.id == heroId) it.copy(army = it.army.replaceAt(stackIndex, newStack)) else it
            })
        } else {
            s.copy(towns = s.towns.map {
                if (it.id == townId) it.copy(garrison = it.garrison.replaceAt(stackIndex, newStack)) else it
            })
        }
        return appendLog(s, "⬆ ${base.name} ×${stack.count} zu ${up.name} aufgewertet (${town.name}).")
    }

    /** Stack zwischen Held und Stadt-Garnison verschieben. */
    fun transferStack(
        state: GameState, content: GameContent,
        fromHero: String?, fromTown: String?, stackIndex: Int,
        toHero: String?, toTown: String?
    ): GameState {
        var s = state
        val heroSrc = fromHero?.let { s.hero(it) }
        val townSrc = fromTown?.let { s.town(it) }
        val stack = when {
            heroSrc != null -> heroSrc.army.stacks.getOrNull(stackIndex)
            townSrc != null -> townSrc.garrison.stacks.getOrNull(stackIndex)
            else -> null
        } ?: return s
        if (stack.count <= 0) return s

        val heroDst = toHero?.let { s.hero(it) }
        val townDst = toTown?.let { s.town(it) }

        if (heroDst != null) {
            if (heroDst.army.stacks.size >= Army.MAX_STACKS &&
                heroDst.army.stacks.none { it.creatureId == stack.creatureId }
            ) return s
            s = s.copy(
                heroes = s.heroes.map {
                    when (it.id) {
                        heroSrc?.id -> it.copy(army = it.army.replaceAt(stackIndex, Stack(stack.creatureId, 0)))
                        heroDst.id -> it.copy(army = it.army.add(stack))
                        else -> it
                    }
                },
                towns = if (townSrc != null) s.towns.map {
                    if (it.id == townSrc.id) it.copy(garrison = it.garrison.replaceAt(stackIndex, Stack(stack.creatureId, 0))) else it
                } else s.towns
            )
        } else if (townDst != null) {
            if (townDst.garrison.stacks.size >= Army.MAX_STACKS &&
                townDst.garrison.stacks.none { it.creatureId == stack.creatureId }
            ) return s
            s = s.copy(
                towns = s.towns.map {
                    when (it.id) {
                        townSrc?.id -> it.copy(garrison = it.garrison.replaceAt(stackIndex, Stack(stack.creatureId, 0)))
                        townDst.id -> it.copy(garrison = it.garrison.add(stack))
                        else -> it
                    }
                },
                heroes = if (heroSrc != null) s.heroes.map {
                    if (it.id == heroSrc.id) it.copy(army = it.army.replaceAt(stackIndex, Stack(stack.creatureId, 0))) else it
                } else s.heroes
            )
        }
        return s
    }

    // ============================================================
    //  Marktplatz (Handel)
    // ============================================================

    /** Verkaufswert pro Einheit (in Gold). */
    fun sellValue(res: Resource): Int = when (res) {
        Resource.GOLD -> 1
        Resource.WOOD, Resource.ORE -> 125
        Resource.CRYSTAL, Resource.GEMS, Resource.AETHER -> 250
    }

    /** Kaufpreis pro Einheit (in Gold). */
    fun buyPrice(res: Resource): Int = when (res) {
        Resource.GOLD -> 1
        Resource.WOOD, Resource.ORE -> 250
        Resource.CRYSTAL, Resource.GEMS, Resource.AETHER -> 500
    }

    private fun hasMarket(state: GameState, content: GameContent, townId: String): Boolean {
        val town = state.town(townId) ?: return false
        return town.owner == state.activePlayer &&
            town.buildings.any { it == "gen_market" }
    }

    /** Ressourcen verkaufen → Gold erhalten. */
    fun sellResources(state: GameState, content: GameContent, townId: String, res: Resource, count: Int): GameState {
        var s = state
        if (res == Resource.GOLD || count <= 0) return s
        if (!hasMarket(s, content, townId)) return s
        val playerId = s.activePlayer
        val have = s.player(playerId).resources[res] ?: 0
        val n = count.coerceAtMost(have)
        if (n <= 0) return s
        val gold = sellValue(res) * n
        s = s.copy(players = s.players.map {
            if (it.id == playerId) {
                it.copy(resources = it.resources.gain(mapOf(res to -n, Resource.GOLD to gold)))
            } else it
        })
        s = appendLog(s, "⚖️ Markt: $n ${resName(res)} verkauft für $gold Gold.")
        return s
    }

    /** Ressourcen mit Gold kaufen. */
    fun buyResources(state: GameState, content: GameContent, townId: String, res: Resource, count: Int): GameState {
        var s = state
        if (res == Resource.GOLD || count <= 0) return s
        if (!hasMarket(s, content, townId)) return s
        val playerId = s.activePlayer
        val cost = buyPrice(res) * count
        if ((s.player(playerId).resources[Resource.GOLD] ?: 0) < cost) return s
        s = s.copy(players = s.players.map {
            if (it.id == playerId) {
                it.copy(resources = it.resources.gain(mapOf(res to count, Resource.GOLD to -cost)))
            } else it
        })
        s = appendLog(s, "⚖️ Markt: $count ${resName(res)} gekauft für $cost Gold.")
        return s
    }

    // ============================================================
    //  Level-Up
    // ============================================================

    fun chooseLevelUp(state: GameState, content: GameContent, heroId: String, skillId: String): GameState {
        val hero = state.hero(heroId) ?: return state
        if (hero.pendingLevelUps <= 0) return state
        val updated = HeroSystem.chooseLevelUp(hero, skillId, content, Random(state.seed + state.rngCalls + hero.level))
        var s2 = state.copy(heroes = state.heroes.map { if (it.id == heroId) updated else it })
        if (s2.dynasty != null && s2.dynasty!!.appliesToPlayer == hero.owner) {
            s2 = s2.copy(dynasty = DynastySystem.onHeroLevel(s2.dynasty!!))
        }
        return appendLog(
            s2,
            "⬆ ${hero.name} erlernt ${content.skill(skillId)?.name ?: skillId}."
        )
    }

    /** K3-19: Attribut-Wahl des Level-Ups anwenden. */
    fun chooseLevelUpStat(state: GameState, heroId: String, statCode: String): GameState {
        val hero = state.hero(heroId) ?: return state
        if (hero.pendingLevelUps <= 0) return state
        val updated = HeroSystem.chooseLevelUpStat(hero, statCode)
        var s2 = state.copy(heroes = state.heroes.map { if (it.id == heroId) updated else it })
        // Level-Up kann auch hier abschliessen (Skill schon gewaehlt)
        if (s2.dynasty != null && s2.dynasty!!.appliesToPlayer == hero.owner &&
            updated.pendingLevelUps < hero.pendingLevelUps) {
            s2 = s2.copy(dynasty = DynastySystem.onHeroLevel(s2.dynasty!!))
        }
        val label = when (statCode) {
            "ATTACK" -> "Angriff"; "DEFENSE" -> "Verteidigung"
            "POWER" -> "Zauberkraft"; else -> "Wissen"
        }
        return appendLog(s2, "⬆ ${hero.name}: +1 $label.")
    }

    // ============================================================
    //  Schlachtauswertung
    // ============================================================

    fun resolveFinishedBattle(state: GameState, content: GameContent): GameState {
        val b = state.battle ?: return state
        if (!b.finished) return state
        var s = state
        val winnerSide = b.winner ?: 0
        val loserSide = 1 - winnerSide
        val xp = b.initialXp.getOrNull(loserSide) ?: 0

        val atkHeroId = b.attackerHeroId
        val defHeroId = b.defenderHeroId
        val atkSurvivors = CombatEngine.survivingArmy(b, 0)
        val defSurvivors = CombatEngine.survivingArmy(b, 1)

        var heroes = s.heroes
        var towns = s.towns
        var objects = s.objects
        var msg = ""

        // K1-14 Kapitulation: Armee überlebt KOMPLETT (Lösegeld wurde beim
        // Kapitulieren abgezogen), Rückzug in die nächste eigene Stadt
        if (b.capitulated && atkHeroId != null) {
            val sparedArmy = Army(atkSurvivors.stacks)
            val ownTowns = s.townsOf(s.player(b.attackerPlayer).id)
            val heroNow = s.hero(atkHeroId)
            val retreatTown = ownTowns.minByOrNull {
                heroNow?.let { h -> HexMath.distance(h.x, h.y, it.x, it.y) } ?: 999
            }
            heroes = heroes.map {
                when {
                    it.id == atkHeroId && retreatTown != null -> it.copy(
                        army = sparedArmy,
                        x = retreatTown.x, y = retreatTown.y, inTownId = retreatTown.id
                    )
                    it.id == atkHeroId -> it.copy(army = sparedArmy)
                    else -> it
                }
            }
            s = s.copy(heroes = heroes, battle = null)
            s = appendLog(s, "🤝 ${s.hero(atkHeroId)?.name ?: "Der Held"} kauft sich frei" +
                (retreatTown?.let { " und zieht sich unversehrt nach ${it.name} zurück." } ?: "."))
            return s
        }

        // Flucht: Angreifer überlebt mit Rumpfarmee, Rückzug in eigene Stadt
        if (b.fled && atkHeroId != null) {
            val fledArmy = Army(atkSurvivors.stacks.map { it.copy(count = (it.count + 3) / 4) })
            val ownTowns = s.townsOf(s.player(b.attackerPlayer).id)
            val heroNow = s.hero(atkHeroId)
            val retreatTown = ownTowns.minByOrNull {
                heroNow?.let { h -> HexMath.distance(h.x, h.y, it.x, it.y) } ?: 999
            }
            heroes = heroes.map {
                when {
                    it.id == atkHeroId && retreatTown != null -> it.copy(
                        army = fledArmy,
                        x = retreatTown.x, y = retreatTown.y, inTownId = retreatTown.id
                    )
                    it.id == atkHeroId -> it.copy(army = fledArmy)
                    else -> it
                }
            }
            s = s.copy(heroes = heroes, battle = null)
            s = appendLog(s, "🏃 ${s.hero(atkHeroId)?.name ?: "Der Held"} entkommt mit Rumpfarmee" +
                (retreatTown?.let { " nach ${it.name}." } ?: "."))
            return s
        }

        when (b.source.substringBefore(':')) {
            "bank" -> {
                val objId = b.source.substringAfter(':')
                val bank = objects.firstOrNull { it.id == objId }
                if (winnerSide == 0 && bank != null) {
                    objects = objects.map { if (it.id == objId) it.copy(taken = true) else it }
                    s = s.copy(
                        players = s.players.map {
                            if (it.id == b.attackerPlayer)
                                it.copy(resources = it.resources.gain(mapOf(Resource.GOLD to bank.amount)))
                            else it
                        }
                    )
                    if (bank.artifactId != null && atkHeroId != null) {
                        heroes = heroes.map {
                            if (it.id == atkHeroId) it.copy(artifacts = it.artifacts + bank.artifactId!!) else it
                        }
                    }
                    msg = "🏦 Bank geplündert: ${bank.amount} Gold" +
                        (bank.artifactId?.let { " und ${content.artifact(it)?.name ?: it}!" } ?: "!")
                } else {
                    msg = "💔 Der Überfall auf die Bank scheiterte."
                }
                if (atkHeroId != null) {
                    heroes = heroes.map { if (it.id == atkHeroId) it.copy(army = atkSurvivors) else it }
                }
            }
            "fort" -> {
                val objId = b.source.substringAfter(':')
                val fort = objects.firstOrNull { it.id == objId }
                if (winnerSide == 0 && fort != null) {
                    objects = objects.map { if (it.id == objId) it.copy(owner = b.attackerPlayer) else it }
                    // AoC: Minen im Radius wechseln den Besitzer
                    var flipped = 0
                    objects = objects.map { m ->
                        if (m.type == "MINE" && m.owner != b.attackerPlayer &&
                            HexMath.distance(fort.x, fort.y, m.x, m.y) <= AOC_RADIUS
                        ) {
                            flipped++
                            m.copy(owner = b.attackerPlayer)
                        } else m
                    }
                    msg = "🏰 Festung erobert" + if (flipped > 0) " – $flipped Minen wechseln im Umkreis!" else "!"
                } else {
                    msg = "💔 Die Festung hält stand."
                }
                if (atkHeroId != null) {
                    heroes = heroes.map { if (it.id == atkHeroId) it.copy(army = atkSurvivors) else it }
                }
            }
            "tear" -> {
                val objId = b.source.substringAfter(':')
                val tear = objects.firstOrNull { it.id == objId }
                if (winnerSide == 0 && tear != null) {
                    objects = objects.map { if (it.id == objId) it.copy(taken = true) else it }
                    if (b.attackerPlayer in s.players.indices) {
                        s = s.copy(
                            winner = b.attackerPlayer,
                            players = s.players.map {
                                if (it.id == b.attackerPlayer)
                                    it.copy(resources = it.resources.gain(mapOf(Resource.GOLD to tear.amount)))
                                else it
                            }
                        )
                    }
                    msg = "🏆 TRÄNE DER ASCHA EROBERT – ${s.players[b.attackerPlayer].name} gewinnt die Partie!"
                } else {
                    msg = "💔 Der Gral bleibt verteidigt."
                }
                if (atkHeroId != null) {
                    heroes = heroes.map { if (it.id == atkHeroId) it.copy(army = atkSurvivors) else it }
                }
            }
            "guard" -> {
                val objId = b.source.substringAfter(':')
                if (winnerSide == 0) {
                    objects = objects.map { if (it.id == objId) it.copy(taken = true) else it }
                    msg = "🏅 Wächter besiegt!"
                } else {
                    msg = "💔 Der Angriff auf die Wächter scheiterte."
                }
                if (atkHeroId != null) {
                    heroes = heroes.map { if (it.id == atkHeroId) it.copy(army = atkSurvivors) else it }
                }
            }
            "hero" -> {
                val defId = b.source.substringAfter(':')
                if (winnerSide == 0) {
                    heroes = heroes.map {
                        when (it.id) {
                            atkHeroId -> it.copy(army = atkSurvivors)
                            defId -> it.copy(alive = false)
                            else -> it
                        }
                    }
                    msg = "🏅 ${s.hero(atkHeroId ?: "")?.name ?: "Der Held"} besiegt ${s.hero(defId)?.name ?: "den Gegner"}!"
                } else {
                    heroes = heroes.map {
                        when (it.id) {
                            atkHeroId -> it.copy(alive = false)
                            defId -> it.copy(army = defSurvivors)
                            else -> it
                        }
                    }
                    msg = "💔 ${s.hero(atkHeroId ?: "")?.name ?: "Der Held"} unterliegt ${s.hero(defId)?.name ?: "dem Gegner"}."
                }
            }
            "town" -> {
                val townId = b.source.substringAfter(':')
                if (winnerSide == 0) {
                    towns = towns.map {
                        if (it.id == townId) it.copy(owner = b.attackerPlayer, garrison = Army(), available = emptyMap()) else it
                    }
                    heroes = heroes.map {
                        when {
                            it.id == atkHeroId -> it.copy(army = atkSurvivors)
                            it.inTownId == townId && it.owner == b.defenderPlayer -> it.copy(alive = false)
                            else -> it
                        }
                    }
                    msg = "🏰 ${s.town(townId)?.name ?: "Die Stadt"} wurde erobert!"
                } else {
                    towns = towns.map { if (it.id == townId) it.copy(garrison = defSurvivors) else it }
                    heroes = heroes.map {
                        if (it.id == atkHeroId) it.copy(alive = false, army = Army()) else it
                    }
                    msg = "💔 Der Angriff auf ${s.town(townId)?.name ?: "die Stadt"} wurde abgeschlagen!"
                }
            }
        }

        // XP an den Sieger
        if (xp > 0) {
            val winnerHeroId = if (winnerSide == 0) atkHeroId else defHeroId
            if (winnerHeroId != null) {
                heroes = heroes.map {
                    if (it.id == winnerHeroId)
                        HeroSystem.grantXp(it, xp.toLong(), content, Random(s.seed + s.rngCalls + 7)) else it
                }
            }
        }

        // Dynastie: Blut/Eroberungen der menschlichen Spielerin
        var dyn = s.dynasty
        if (dyn != null && dyn.appliesToPlayer == b.attackerPlayer && winnerSide == 0) {
            dyn = DynastySystem.onBattleWin(dyn)
            if (b.source.startsWith("town:")) dyn = DynastySystem.onTownCaptured(dyn)
            s = s.copy(dynasty = dyn)
        }

        // Helden ohne Armer sterben
        heroes = heroes.map {
            if (it.alive && it.army.stacks.none { st -> st.count > 0 }) it.copy(alive = false) else it
        }

        s = s.copy(heroes = heroes, towns = towns, objects = objects, battle = null)
        s = appendLog(s, msg)
        s = checkEliminations(s)
        return s
    }

    // ============================================================
    //  Speichern / Laden
    // ============================================================

    fun save(state: GameState): String = json.encodeToString(GameState.serializer(), state)

    fun load(raw: String): GameState = json.decodeFromString(GameState.serializer(), raw)

    fun appendLog(state: GameState, msg: String): GameState =
        state.copy(log = (state.log + msg).takeLast(120))
}
