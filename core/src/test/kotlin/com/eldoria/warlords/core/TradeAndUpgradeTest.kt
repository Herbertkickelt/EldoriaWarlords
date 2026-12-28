package com.eldoria.warlords.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TradeAndUpgradeTest {

    private val content = GameContent.default()

    /** Zwei Helden in derselben Stadt. */
    private fun twoHeroState(): GameState {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 2)
        val town = s.towns.first { it.owner == 0 }
        // Zweiten Helden in die Stadt versetzen
        s = s.copy(
            heroes = s.heroes.mapIndexed { i, h ->
                if (i == 1) h.copy(owner = 0, factionId = "sonnenbund", inTownId = town.id) else h
            }
        )
        // Armee des ersten Helden
        s = s.copy(heroes = s.heroes.map { if (it.id == s.heroes[0].id) it.copy(army = Army(listOf(Stack("sun_militia", 20)))) else it })
        return s
    }

    @Test
    fun `Kreaturen-Teiltransfer zwischen Helden`() {
        var s = twoHeroState()
        val h0 = s.heroes[0].id
        val h1 = s.heroes[1].id
        s = GameEngine.transferCreatureHeroToHero(s, content, "town0", h0, h1, 0, 5)
        assertEquals(15, s.hero(h0)!!.army.stacks.first().count)
        assertEquals(5, s.hero(h1)!!.army.stacks.first { it.creatureId == "sun_militia" }.count)
    }

    @Test
    fun `Handel zwischen verschiedenen Staedten wird abgelehnt`() {
        var s = twoHeroState()
        val h0 = s.heroes[0].id
        val h1 = s.heroes[1].id
        s = s.copy(heroes = s.heroes.map { if (it.id == h1) it.copy(inTownId = "town1") else it })
        val after = GameEngine.transferCreatureHeroToHero(s, content, "town0", h0, h1, 0, 5)
        assertEquals(20, after.hero(h0)!!.army.stacks.first().count)
    }

    @Test
    fun `Artefakt-Transfer`() {
        var s = twoHeroState()
        val h0 = s.heroes[0].id
        val h1 = s.heroes[1].id
        s = s.copy(heroes = s.heroes.map { if (it.id == h0) it.copy(artifacts = listOf("a_sword_of_dawn")) else it })
        val after = GameEngine.transferArtifact(s, content, "town0", h0, h1, "a_sword_of_dawn")
        assertTrue(after.hero(h0)!!.artifacts.isEmpty())
        assertTrue(after.hero(h1)!!.artifacts.contains("a_sword_of_dawn"))
    }

    @Test
    fun `Upgrade-Gebaeude erlaubt Stack-Aufwertung mit Differenzkosten`() {
        var s = twoHeroState()
        val town = s.towns.first { it.owner == 0 }
        val hero = s.heroes.first { it.id == s.heroes[0].id }
        val goldBefore = s.player(0).resources[Resource.GOLD] ?: 0
        s = s.copy(
            activePlayer = 0,
            towns = s.towns.map {
                if (it.id == town.id) it.copy(buildings = it.buildings + listOf("sun_dw1", "sun_up1")) else it
            },
            heroes = s.heroes.map { if (it.id == hero.id) it.copy(army = Army(listOf(Stack("sun_militia", 10)))) else it }
        )
        val s2 = GameEngine.upgradeStack(s, content, town.id, hero.id, 0)
        val upgraded = s2.hero(hero.id)!!.army.stacks.first()
        assertEquals("sun_legionnaire", upgraded.creatureId)
        assertEquals(10, upgraded.count)
        // Differenz: Legionär 45 - Miliz 30 = 15 x10
        assertEquals(goldBefore - 150, s2.player(0).resources[Resource.GOLD])
        val dbg = s2.towns.first { it.id == town.id }
        assertEquals(true, dbg.buildings.contains("sun_up1"), "buildings: " + dbg.buildings)
        assertEquals(0, s2.activePlayer, "activePlayer")
        assertEquals("town0", dbg.id)
        val dbgHero = s2.hero(hero.id)!!
        assertTrue(dbgHero.inTownId == town.id, "hero inTown: " + dbgHero.inTownId)
        assertEquals("sun_legionnaire", content.creature("sun_militia")!!.upgradesTo, "upgradesTo fehlt in content")
        val info = GameEngine.stackUpgradeInfo(s2, content, town.id, hero.id, 0)
        assertTrue(info == null, "Nach dem Upgrade darf keine zweite Aufwertung angeboten werden (Legionaer hat keine weitere Stufe)")
    }

    @Test
    fun `Ohne Upgrade-Gebaeude keine Aufwertung`() {
        var s = twoHeroState()
        val town = s.towns.first { it.owner == 0 }
        val hero = s.heroes.first { it.id == s.heroes[0].id }
        s = s.copy(
            activePlayer = 0,
            towns = s.towns.map { if (it.id == town.id) it.copy(buildings = it.buildings + "sun_dw1") else it },
            heroes = s.heroes.map { if (it.id == hero.id) it.copy(army = Army(listOf(Stack("sun_militia", 10)))) else it }
        )
        assertNull(GameEngine.stackUpgradeInfo(s, content, town.id, hero.id, 0))
        val s2 = GameEngine.upgradeStack(s, content, town.id, hero.id, 0)
        assertEquals("sun_militia", s2.hero(hero.id)!!.army.stacks.first().creatureId)
    }
}
