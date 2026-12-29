package com.eldoria.warlords.core

import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Regression: Nach den ersten Zuegen darf KEINE Partie/Kampagne verloren sein. */
class Day1RegressionTest {

    private fun mergedContent(): GameContent {
        var pack = GameContent.default().pack
        val dir = File(javaClass.classLoader.getResource("content-packs").toURI())
        dir.listFiles { f: File -> f.extension == "json" }!!.sortedBy { it.name }.forEach { f ->
            pack = ContentPacks.merge(pack, GameContent.fromJson(f.readText()).pack)
        }
        return GameContent(pack)
    }

    private fun checkSetup(s: GameState, tag: String) {
        val humanIdx = s.players.indexOfFirst { it.isHuman }
        assertTrue(humanIdx >= 0, tag + ": kein menschlicher Spieler")
        assertTrue(s.townsOf(humanIdx).isNotEmpty(), tag + ": Mensch ohne Stadt")
        assertTrue(s.heroesOf(humanIdx).isNotEmpty(), tag + ": Mensch ohne Held")
    }

    private fun playDays(s0: GameState, content: GameContent, days: Int): GameState {
        var s = s0
        repeat(days) { s = GameEngine.endTurn(s, content) }
        return s
    }

    private fun assertNotLost(s: GameState, tag: String) {
        assertNull(s.winner, tag + ": Verlust! Log: " + s.log.takeLast(6).joinToString(" | "))
    }

    @Test
    fun basisSzenarienSechsZuegeKeinVerlust() {
        val content = GameContent.default()
        for (id in listOf("first_sparks", "ashen_march", "throne_duel")) {
            val s0 = GameEngine.newGame(content, id, forcedSeed = 77)
            checkSetup(s0, id)
            assertNotLost(playDays(s0, content, 6), id)
        }
    }

    @Test
    fun alleKampagnenSechsZuegeKeinVerlust() {
        val merged = mergedContent()
        merged.campaigns.values.forEach { camp ->
            camp.missions.forEachIndexed { idx, _ ->
                val s0 = CampaignSystem.startMission(merged, camp.id, idx, emptyList(), forcedSeed = 55)
                checkSetup(s0!!, camp.id + " M" + idx)
                assertNotLost(playDays(s0, merged, 6), camp.id + " Mission " + idx)
            }
        }
    }

    @Test
    fun zufallskartenSechsZuegeKeinVerlust() {
        val content = GameContent.default()
        for (size in listOf("small", "medium", "large")) {
            val scenario = ScenarioGen.generate(
                content,
                ScenarioGen.Options(playerFaction = "sonnenbund", aiOpponents = 2, mapSize = size),
                Random(9)
            )
            val s0 = GameEngine.newGameFromScenario(content, scenario, forcedSeed = 9)
            checkSetup(s0, size)
            assertNotLost(playDays(s0, content, 6), size)
        }
    }
}

class RoadDebugTest {
    @Test
    fun strassenDebug() {
        val content = GameContent.default()
        val s = GameEngine.newGame(content, "first_sparks", forcedSeed = 77)
        println("DBG_ROADS=" + s.roads.count { it } + " von " + s.roads.size)
        s.towns.forEach { t ->
            println("DBG_TOWN " + t.name + " bei " + t.x + "," + t.y + " road=" + s.roadAt(t.x, t.y) +
                " terrain=" + s.terrainAt(t.x, t.y))
        }
        val carveCount = s.objects.count { it.type in setOf("MINE", "BANK", "FORT", "TEAR") }
        println("DBG_OBJ=" + carveCount + " Schluesselobjekte")
    }
}
