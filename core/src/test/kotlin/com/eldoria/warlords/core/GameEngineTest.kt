package com.eldoria.warlords.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GameEngineTest {

    private val content = GameContent.default()

    @Test
    fun `newGame erzeugt gueltige Welt`() {
        val s = GameEngine.newGame(content, "first_sparks", forcedSeed = 42)
        assertEquals(21, s.mapW)
        assertEquals(15, s.mapH)
        assertEquals(2, s.players.size)
        assertEquals(2, s.towns.size)
        assertTrue(s.heroes.isNotEmpty())
        assertTrue(s.objects.any { it.type == "MINE" })
        assertTrue(s.objects.any { it.type == "GUARD" })
        assertTrue(s.explored[0].isNotEmpty())
        // Start Held ist in der Stadt
        val hero = s.heroes.first { it.owner == 0 }
        assertNotNull(hero.inTownId)
        assertEquals(0, s.activePlayer)
    }

    @Test
    fun `Bewegung sammelt Ressourcen ein`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 42)
        val hero = s.heroes.first { it.owner == 0 }
        // Held aus der Stadt holen
        val town = s.towns.first { it.owner == 0 }
        val target = HexMath.neighborsIn(s, town.x, town.y)
            .first { (x, y) -> HexMath.tileCost(s, content, x, y) > 0 && s.objectAt(x, y) == null }
        s = GameEngine.moveHero(s, content, hero.id, target.first, target.second)
        val moved = s.hero(hero.id)!!
        assertEquals(target.first, moved.x)
        assertTrue(moved.movementLeft < 1500)
        assertTrue(moved.movementLeft > 1000)
    }

    @Test
    fun `Schlacht gegen Wächter funktioniert mit Autorechner`() {
        // Wir erzwingen eine Situation: Held neben Wächter
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 7)
        // Finde ein Wächter-Objekt und setze den Helden direkt daneben (Konstruktion)
        val guardObj = s.objects.first { it.type == "GUARD" }
        val heroIdx = s.heroes.indexOfFirst { it.owner == 0 }
        val hero = s.heroes[heroIdx]
        val modified = s.copy(
            heroes = s.heroes.mapIndexed { i, h ->
                if (i == heroIdx) h.copy(
                    x = (guardObj.x - 1).coerceAtLeast(0), y = guardObj.y,
                    inTownId = null,
                    movementLeft = 1500,
                    army = Army(listOf(
                        Stack("sun_paladin", 30),
                        Stack("sun_archer", 100)
                    ))
                ) else h
            }
        )
        s = modified
        val strongHero = s.heroes.first { it.owner == 0 }
        s = GameEngine.startBattleAt(s, content, strongHero.id, guardObj.x, guardObj.y)
        assertNotNull(s.battle) { "Schlacht sollte beginnen" }
        // Autorechner
        s = CombatEngine.autoResolve(s, content)
        assertTrue(s.battle!!.finished)
        val winner = s.battle!!.winner
        s = GameEngine.resolveFinishedBattle(s, content)
        assertEquals(null, s.battle)
        if (winner == 0) {
            assertTrue(s.objects.first { it.id == guardObj.id }.taken)
        } else {
            assertEquals(false, s.heroes.first { it.id == strongHero.id }.alive)
        }
    }

    @Test
    fun `Taktische Schlacht endet und vergibt XP`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 99)
        val guardObj = s.objects.first { it.type == "GUARD" }
        val heroIdx = s.heroes.indexOfFirst { it.owner == 0 }
        s = s.copy(
            heroes = s.heroes.mapIndexed { i, h ->
                if (i == heroIdx) h.copy(
                    x = guardObj.x, y = guardObj.y,
                    army = Army(listOf(Stack("sun_militia", 500)))
                ) else h
            },
            objects = s.objects.map { if (it.id == guardObj.id) it.copy(taken = true) else it }
        )
        val hero = s.heroes.first { it.owner == 0 }
        val enemy = s.heroes.first { it.owner == 1 }
        val battle0 = CombatEngine.startBattle(
            s, content, hero.id, enemy.id,
            hero.army, enemy.army, 1, null, "hero:${enemy.id}"
        )
        s = s.copy(battle = battle0)
        // automatisch auflösen
        s = CombatEngine.autoResolve(s, content)
        var battle = s.battle!!
        assertTrue(battle.finished)
        s = GameEngine.resolveFinishedBattle(s, content)
        val survivor = if (battle.winner == 0) s.heroes.first { it.id == hero.id } else s.heroes.first { it.id == enemy.id }
        assertTrue(survivor.xp > 0, "Sieger sollte XP erhalten")
    }

    @Test
    fun `KI-Tage laufen durch und Wirtschaft funktioniert`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 123)
        val goldBefore = s.player(1).resources[Resource.GOLD] ?: 0
        // 5 KI-Tage spielen
        repeat(5) {
            s = AiPlayer.aiDay(s, content, 1)
            s = GameEngine.checkEliminations(s.copy(day = s.day + 1))
        }
        assertTrue(s.day > 1)
        // KI sollte gebaut haben
        val town = s.towns.first { it.owner == 1 }
        assertTrue(town.buildings.size >= 2, "KI sollte mindestens Core+Behausung haben")
    }

    @Test
    fun `Save und Load sind identisch`() {
        val s = GameEngine.newGame(content, "first_sparks", forcedSeed = 5)
        val raw = GameEngine.save(s)
        val loaded = GameEngine.load(raw)
        assertEquals(s.mapW, loaded.mapW)
        assertEquals(s.heroes.size, loaded.heroes.size)
        assertEquals(s.objects.size, loaded.objects.size)
        assertEquals(s.towns.first().buildings, loaded.towns.first().buildings)
    }

    @Test
    fun `Content-Prompt-IDs sind alle im Basis-Pack vorhanden`() {
        // Die IDs, die CONTENT_PROMPT.md den Content-KIs vorgibt:
        val factions = listOf("sonnenbund", "aschenpakt")
        val creatures = listOf(
            "sun_militia", "sun_archer", "sun_griffin_rider", "sun_paladin", "sun_archangel",
            "ash_imp", "ash_sulfurblade", "ash_hound", "ash_succubus", "ash_pitlord",
            "n_wolf", "n_ogre", "n_stonegiant"
        )
        val heroes = listOf("alaric_dawnblade", "seraphina_lightveil", "malgar_souldrinker", "lilith_emberveil")
        val skills = listOf("logistics", "estates", "offense", "defense_art", "wisdom", "learning", "leadership", "luck")
        val spells = listOf("fireball", "ice_shield", "lightning", "blessing", "weakness", "slow", "heal", "arcane_surge")
        val artifacts = listOf(
            "a_sword_of_dawn", "a_shield_of_order", "a_helm_of_light", "a_boots_of_haste", "a_ring_of_minds",
            "a_cloak_of_embers", "a_amulet_of_stone", "a_gauntlets_of_war", "a_orb_of_aether", "a_crown_of_domination"
        )
        val buildings = listOf(
            "gen_market", "gen_tavern", "gen_mage_guild", "gen_fort",
            "sun_core", "sun_dw1", "sun_dw2", "sun_dw3", "sun_dw4", "sun_dw5",
            "ash_core", "ash_dw1", "ash_dw2", "ash_dw3", "ash_dw4", "ash_dw5"
        )
        val scenarios = listOf("first_sparks")
        factions.forEach { assertNotNull(content.faction(it), "Faktion fehlt: $it") }
        creatures.forEach { assertNotNull(content.creature(it), "Kreatur fehlt: $it") }
        heroes.forEach { assertNotNull(content.heroDef(it), "Held fehlt: $it") }
        skills.forEach { assertNotNull(content.skill(it), "Skill fehlt: $it") }
        spells.forEach { assertNotNull(content.spell(it), "Zauber fehlt: $it") }
        artifacts.forEach { assertNotNull(content.artifact(it), "Artefakt fehlt: $it") }
        buildings.forEach { assertNotNull(content.building(it), "Gebäude fehlt: $it") }
        scenarios.forEach { assertNotNull(content.scenarios[it], "Szenario fehlt: $it") }
    }
}
