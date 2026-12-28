package com.eldoria.warlords.core

import kotlinx.serialization.json.Json
import kotlin.math.max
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
        // HoMM6-Standard: grosse, dicht bevoelkerte Karten
        val (w, h) = when (opts.mapSize) {
            "small" -> 31 to 23
            "large" -> 49 to 35
            else -> 39 to 29
        }

        val humans = 1 + (if (opts.secondPlayerFaction != null) 1 else 0)
        val maxAi = (4 - humans).coerceAtLeast(0)
        val aiCount = opts.aiOpponents.coerceIn(0, maxAi)
        val totalPlayers = humans + aiCount

        val startGold = when (opts.mapSize) {
            "small" -> 4500
            "large" -> 7000
            else -> 5500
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
        val areaFactor = (w.toDouble() * h) / (39.0 * 29.0)
        fun sc(n: Int) = max(1, Math.round(n * areaFactor).toInt())
        val guards = sc(12)
        val mines = max(1, Math.round(2 * areaFactor).toInt())
        val specials = sc(2)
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
                piles = sc(12),
                chests = sc(7),
                artifacts = sc(4),
                banks = sc(2),
                shrines = sc(2),
                wheels = sc(2),
                aocForts = sc(2),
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
