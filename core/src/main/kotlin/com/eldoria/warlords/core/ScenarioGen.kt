package com.eldoria.warlords.core

import kotlinx.serialization.json.Json
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Zufallskarten-Generator: baut Szenarien für freie Partien (Einzelspieler
 * oder Hotseat) mit wählbaren Fraktionen, KI-Gegnern, Kartengröße und
 * Schwierigkeit.
 */
object ScenarioGen {

    data class Options(
        val playerFaction: String,
        val secondPlayerFaction: String? = null,   // gesetzt = Hotseat
        val aiOpponents: Int = 1,
        val mapSize: String = "medium",            // small | medium | large
        val difficulty: Int = 0                    // 0 = normal, 1 = hart
    )

    private val COLORS = listOf("BLUE", "RED", "GREEN", "YELLOW")

    fun generate(content: GameContent, opts: Options, rng: Random): ScenarioDef {
        // Mega-Karten (HoMM6-Endgame-Umfang)
        val (w, h) = when (opts.mapSize) {
            "small" -> 128 to 128
            "large" -> 256 to 512
            else -> 128 to 256
        }

        val humans = 1 + (if (opts.secondPlayerFaction != null) 1 else 0)
        val maxAi = (4 - humans).coerceAtLeast(0)
        val aiCount = opts.aiOpponents.coerceIn(0, maxAi)
        val totalPlayers = humans + aiCount

        val startGold = when (opts.mapSize) {
            "small" -> 6000
            "large" -> 12000
            else -> 9000
        }

        val players = mutableListOf<ScenarioPlayer>()
        players.add(
            ScenarioPlayer(
                color = "BLUE", name = "Spieler 1", factionId = opts.playerFaction, isHuman = true,
                heroDefId = content.hireableHeroes(opts.playerFaction).randomOrNull(rng)?.id,
                townName = townNameFor(content, opts.playerFaction, rng),
                startResources = defaultResources(startGold)
            )
        )
        if (opts.secondPlayerFaction != null) {
            players.add(
                ScenarioPlayer(
                    color = "RED", name = "Spieler 2", factionId = opts.secondPlayerFaction!!, isHuman = true,
                    heroDefId = content.hireableHeroes(opts.secondPlayerFaction!!).randomOrNull(rng)?.id,
                    townName = townNameFor(content, opts.secondPlayerFaction!!, rng),
                    startResources = defaultResources(startGold)
                )
            )
        }

        val aiFactions = content.factions.keys.toList()
        repeat(aiCount) { i ->
            val f = aiFactions.randomOrNull(rng) ?: opts.playerFaction
            players.add(
                ScenarioPlayer(
                    color = COLORS[humans + i],
                    name = content.faction(f)?.name ?: "KI ${i + 1}",
                    factionId = f,
                    isHuman = false,
                    heroDefId = content.hireableHeroes(f).randomOrNull(rng)?.id,
                    townName = townNameFor(content, f, rng),
                    startResources = defaultResources(startGold)
                )
            )
        }

        val hard = if (opts.difficulty >= 1) 1.35f else 1.0f
        // sqrt-Scaling: Objektdichte sinkt pro Kachel, Gesamtzahl waechst mit Flaeche
        val areaFactor = kotlin.math.sqrt((w.toDouble() * h) / (39.0 * 29.0))
        fun sc(n: Int, cap: Int = Int.MAX_VALUE) = min(cap, max(1, Math.round(n * areaFactor).toInt()))
        val guards = sc(14, 260)
        val mines = max(4, Math.round(2.5 * areaFactor).toInt())
        val specials = sc(2, 16)
        val rare = max(1, (mines / 2))

        return ScenarioDef(
            id = "random_${rng.nextInt(100000)}",
            name = "Zufallskarte",
            description = "Freie Partie: ${players.joinToString(" vs ") { content.faction(it.factionId)?.name ?: it.factionId }}",
            mapW = w, mapH = h, seed = 0,
            players = players,
            proc = ProceduralConfig(
                goldMines = mines + 1, sawmills = mines, orePits = mines,
                crystalMines = rare, gemMines = rare, aetherMines = rare,
                guards = guards,
                piles = sc(16, 420),
                chests = sc(8, 170),
                artifacts = sc(5, 64),
                banks = sc(2, 26),
                shrines = sc(2, 34),
                wheels = sc(2, 34),
                aocForts = sc(2, 16),
                ashas = 1,
                guardPowerBase = (120 * hard).toInt(),
                guardPowerScale = (90 * hard).toInt()
            )
        )
    }

    private fun defaultResources(gold: Int) =
        mapOf(Resource.GOLD to gold, Resource.WOOD to 20, Resource.ORE to 20)

    private val TOWN_NAMES = mapOf(
        "sonnenbund" to listOf("Lichtwacht", "Sonnenhort", "Dawnfall", "Morgenglanz"),
        "aschenpakt" to listOf("Glutfeste", "Aschenwall", "Risswacht", "Brandhof"),
        "mistfall" to listOf("Düstermoor", "Nebelgrund", "Grabhall", "Schattensee"),
        "thornwatch" to listOf("Dornwall", "Hainwacht", "Wurzelfeste", "Blattbruch"),
        "wellenreich" to listOf("Perlennest", "Flutwacht", "Gezeitenhof", "Muschelfels"),
        "himmelsschmiede" to listOf("Ambossfest", "Runenturm", "Funkenburg", "Dampfhall")
    )

    private fun townNameFor(content: GameContent, factionId: String, rng: Random): String {
        val list = TOWN_NAMES[factionId]
            ?: listOf("Freistadt", "Neu ${content.faction(factionId)?.name ?: "Eldoria"}", "Randfest", "Wacht ${rng.nextInt(100)}")
        return list.randomOrNull(rng) ?: "Freistadt"
    }
}

/** Szenario-Serialisierung für Export/Import (Map-Austausch). */
object ScenarioIo {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = true }

    fun toJson(s: ScenarioDef): String = json.encodeToString(ScenarioDef.serializer(), s)

    /** Validiert und dekodiert; null bei ungültigem Szenario. */
    fun fromJson(content: GameContent, raw: String): ScenarioDef? {
        val s = runCatching { json.decodeFromString(ScenarioDef.serializer(), raw) }.getOrNull()
            ?: return null
        if (s.players.size < 1 || s.mapW < 10 || s.mapH < 10) return null
        // Fraktionen/Helden müssen existieren
        s.players.forEach { p ->
            if (content.faction(p.factionId) == null) return null
            p.heroDefId?.let { h -> if (content.heroDef(h) == null) return null }
        }
        return s
    }
}
