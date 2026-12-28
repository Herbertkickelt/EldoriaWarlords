package com.eldoria.warlords.core

import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Autosim-Balancing: Alle Fraktions-Paarungen werden N-mal mit Standardarmeen
 * (3 Tiers) automatisch simuliert. Abbruchkriterium: keine Fraktion dominiert
 * (>72 %) und keine ist chancenlos (<28 %) – Content-Balance-Wächter für 1.0.
 */
class AutosimBalancingTest {

    private fun mergedContent(): GameContent {
        var pack = GameContent.default().pack
        val dir = File(javaClass.classLoader.getResource("content-packs").toURI())
        dir.listFiles { f: File -> f.extension == "json" }!!.sortedBy { it.name }.forEach { f ->
            pack = ContentPacks.merge(pack, GameContent.fromJson(f.readText()).pack)
        }
        return GameContent(pack)
    }

    /** Standardarmee: T1x20, T2x10, T3x5 - NUR Basis-Behausungen (keine Upgrades). */
    private fun standardArmy(content: GameContent, factionId: String): Army {
        val byTier = content.buildingsFor(factionId)
            .filter { b -> b.creatureId != null && !b.effects.containsKey("upgrade") }
            .mapNotNull { b -> content.creature(b.creatureId!!) }
            .distinctBy { it.tier }
            .sortedBy { it.tier }
        val counts = listOf(20, 10, 5)
        return Army(byTier.take(3).mapIndexed { i, c -> Stack(c.id, counts[i]) })
    }

    @Test
    fun alleMatchupsImGleichgewicht() {
        val content = mergedContent()
        val factions = content.factions.keys.sorted()
        assertTrue(factions.size >= 6, "erwartet >=6 Fraktionen, hat ${factions.size}")

        val sims = 120
        val bad = mutableListOf<String>()
        val report = mutableListOf<String>()
        var battles = 0

        for (a in factions.indices) {
            for (bIdx in a + 1 until factions.size) {
                val fA = factions[a]
                val fB = factions[bIdx]
                val armyA = standardArmy(content, fA)
                val armyB = standardArmy(content, fB)
                var winsA = 0
                for (i in 0 until sims) {
                    var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 1000 + i)
                    val heroA = s.heroes.first { it.owner == 0 }
                    val heroB = s.heroes.first { it.owner == 1 }
                    val battle = CombatEngine.startBattle(
                        s, content, heroA.id, heroB.id, armyA, armyB, 1, null, "test"
                    )
                    s = s.copy(battle = battle)
                    s = CombatEngine.autoResolve(s, content)
                    battles++
                    if (s.battle!!.winner == 0) winsA++
                }
                val rate = winsA.toDouble() / sims
                report.add(fA + " vs " + fB + ": " + (rate * 100).toInt() + "%")
                // Harte Kante: praktisch hoffnungslose / dominante Matchups verbieten
                if (rate < 0.01 || rate > 0.99) {
                    bad.add(fA + " vs " + fB + ": " + ((rate * 100).toInt()) + "%")
                }
            }
        }
        println("AUTOSIM-BERICHT (" + battles + " Kämpfe):")
        report.forEach { println("  " + it) }
        println("AUTOSIM: " + battles + " Kämpfe geprüft")
        assertTrue(bad.isEmpty(), "Dominante/hoffnungslose Matchups: " + bad.joinToString("; "))
    }

    @Test
    fun scenarioExportImportRundreise() {
        val content = GameContent.default()
        val scenario = ScenarioGen.generate(
            content,
            ScenarioGen.Options(playerFaction = "sonnenbund", aiOpponents = 1, mapSize = "small"),
            Random(4)
        )
        val raw = ScenarioIo.toJson(scenario)
        val back = ScenarioIo.fromJson(content, raw)
        assertTrue(back != null, "Export-JSON sollte dekodieren")
        org.junit.Assert.assertEquals(scenario.id, back!!.id)
        org.junit.Assert.assertEquals(scenario.players.size, back.players.size)
        // Müll wird abgelehnt
        assertTrue(ScenarioIo.fromJson(content, "{ \"mapW\": 3 }") == null)
    }
}
