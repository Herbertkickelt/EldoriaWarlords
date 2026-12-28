package com.eldoria.warlords.core

import kotlinx.serialization.json.Json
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
        val (w, h) = when (opts.mapSize) {
            "small" -> 25 to 19
            "large" -> 41 to 29
            else -> 31 to 23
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
        val (guards, mines, specials) = when (opts.mapSize) {
            "small" -> Triple(8, 1, 1)
            "large" -> Triple(15, 3, 3)
            else -> Triple(11, 2, 2)
        }
        val rare = (mines / 2).coerceAtLeast(1)

        return ScenarioDef(
            id = "random_${rng.nextInt(100000)}",
            name = "Zufallskarte",
            description = "Freie Partie: ${players.joinToString(" vs ") { content.faction(it.factionId)?.name ?: it.factionId }}",
            mapW = w, mapH = h, seed = 0,
            players = players,
            proc = ProceduralConfig(
                goldMines = mines + 1, sawmills = mines, orePits = mines,
                crystalMines = rare, gemMines = rare, aetherMines = rare,
                piles = guards - 2,
                chests = (guards / 2).coerceAtLeast(4),
                artifacts = (guards / 3).coerceAtLeast(2),
                guards = guards,
                banks = specials,
                shrines = specials,
                wheels = specials,
                aocForts = specials,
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
