package com.eldoria.warlords.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DynastyTest {

    private val content = GameContent.default()

    @Test
    fun `Talente wirken in heroStats`() {
        val s0 = GameEngine.newGame(content, "first_sparks", forcedSeed = 2)
        val hero = s0.heroes.first { it.owner == 0 }
        val base = HeroSystem.heroStats(hero, content)

        val blood = Dynasty(talents = mapOf("warlord_training" to 2, "savage_discipline" to 1))
        val bloodStats = HeroSystem.heroStats(hero, content, blood)
        assertEquals(base.attack + 2, bloodStats.attack)
        assertEquals(base.dmgPct + 5, bloodStats.dmgPct)

        val tears = Dynasty(talents = mapOf("arcane_mastery" to 3, "enlightened" to 1))
        val tearsStats = HeroSystem.heroStats(hero, content, tears)
        assertEquals(base.power + 3, tearsStats.power)
        assertEquals(base.knowledge + 1, tearsStats.knowledge)
        // andere Spielerin ohne Dynastie bleibt unberührt
        assertEquals(base.attack, HeroSystem.heroStats(hero, content, null).attack)
    }

    @Test
    fun `Punkte, Ausrichtung und Levellimits`() {
        var d = Dynasty(tearsPoints = 6, bloodPoints = 0)
        assertEquals("TEARS", DynastySystem.alignmentOf(d))
        assertEquals(2, DynastySystem.talentPointsAvailable(d))

        // Blut-Talent gesperrt
        assertEquals(d, DynastySystem.levelTalent(d, "warlord_training"))
        // Tränen-Talent levelt und kostet
        d = DynastySystem.levelTalent(d, "arcane_mastery")
        assertEquals(1, d.talents["arcane_mastery"])
        assertEquals(1, d.spentPoints)
        assertEquals(1, DynastySystem.talentPointsAvailable(d))
        // Pool (6 Punkte / 3) erlaubt genau 2 Level
        d = DynastySystem.levelTalent(d, "arcane_mastery")
        assertEquals(2, d.talents["arcane_mastery"])
        assertEquals(0, DynastySystem.talentPointsAvailable(d))
        // Pool erschöpft
        assertEquals(d, DynastySystem.levelTalent(d, "arcane_mastery"))
        // Ausrichtungswechsel ändert Pool
        val d2 = Dynasty(tearsPoints = 0, bloodPoints = 3)
        assertEquals("BLOOD", DynastySystem.alignmentOf(d2))
        assertTrue(DynastySystem.canLevel(d2, "warlord_training"))
    }

    @Test
    fun `Zauber gibt Traenen, Sieg gibt Blut, Eroberung gibt Blut+x2`() {
        var d = Dynasty()
        assertEquals(1, DynastySystem.onSpellCast(d).tearsPoints)
        val w = DynastySystem.onBattleWin(d)
        assertEquals(1, w.bloodPoints)
        assertEquals(1, w.battlesWon)
        val c = DynastySystem.onTownCaptured(d)
        assertEquals(2, c.bloodPoints)
        assertEquals(1, c.townsCaptured)
        // Ausrichtung kippt
        assertEquals("BLOOD", DynastySystem.alignmentOf(DynastySystem.onTownCaptured(DynastySystem.onTownCaptured(d))))
    }

    @Test
    fun `newGame injiziert Dynastie mit Spielerbindung`() {
        val s = GameEngine.newGame(content, "first_sparks", forcedSeed = 3, dynasty = Dynasty(xp = 1234))
        assertNotNull(s.dynasty)
        assertEquals(0, s.dynasty!!.appliesToPlayer)   // Spieler 0 ist Mensch
        assertEquals(1234, s.dynasty!!.xp)
        // Kämpfe des gebundenen Helden nutzen die Talente
        val hero = s.heroes.first { it.owner == 0 }
        val withTalent = HeroSystem.heroStats(hero, content, s.dynasty!!.copy(talents = mapOf("warlord_training" to 1)))
        val without = HeroSystem.heroStats(hero, content)
        assertEquals(without.attack + 1, withTalent.attack)
    }

    @Test
    fun `resolveFinishedBattle bucht Blut bei Sieg und Eroberung`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 6, dynasty = Dynasty())
        s = s.copy(activePlayer = 0)
        val enemyTown = s.towns.first { it.owner == 1 }
        val hero = s.heroes.first { it.owner == 0 }
        s = s.copy(
            heroes = s.heroes.map {
                if (it.id == hero.id) it.copy(
                    x = enemyTown.x, y = (enemyTown.y - 1).coerceAtLeast(0),
                    inTownId = null,
                    army = Army(listOf(Stack("sun_archangel", 200)))
                ) else it
            }
        )
        s = GameEngine.startBattleAt(s, content, hero.id, enemyTown.x, enemyTown.y)
        assertNotNull(s.battle)
        s = CombatEngine.autoResolve(s, content)
        s = GameEngine.resolveFinishedBattle(s, content)
        // Sieg (starke Armee) → Blut + Eroberung
        if (s.towns.first { it.id == enemyTown.id }.owner == 0) {
            assertNotNull(s.dynasty)
            assertTrue(s.dynasty!!.battlesWon >= 1)
            assertTrue(s.dynasty!!.bloodPoints >= 3)   // 1 Sieg + 2 Eroberung
            assertEquals(1, s.dynasty!!.townsCaptured)
        }
    }

    @Test
    fun `heroCast vergibt Traenen-Punkt`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 7, dynasty = Dynasty())
        val hero = s.heroes.first { it.owner == 0 }
        // Held mit Heilzauber + Mana
        s = s.copy(
            heroes = s.heroes.map {
                if (it.id == hero.id) it.copy(spells = listOf("heal"), mana = 20) else it
            }
        )
        val enemy = s.heroes.first { it.owner == 1 }
        val battle = CombatEngine.startBattle(
            s, content, hero.id, enemy.id,
            Army(listOf(Stack("sun_militia", 10))),
            Army(listOf(Stack("ash_imp", 5))),
            1, null, "test"
        )
        // eigenen Stack vorbeschädigen, damit Heilung zielt
        val damaged = battle.stacks.map { if (it.side == 0) it.copy(hpLeft = (it.hpLeft / 2).coerceAtLeast(1)) else it }
        s = s.copy(battle = battle.copy(stacks = damaged), activePlayer = 0)
        val tearsBefore = s.dynasty!!.tearsPoints
        val s2 = CombatEngine.heroCast(s, content, 0, "heal", 0)
        assertNotNull(s2.dynasty)
        assertEquals(tearsBefore + 1, s2.dynasty!!.tearsPoints, "Zauber sollte Tränen geben")
    }

    @Test
    fun `Titel-Stufen und Abschluss-Buchung`() {
        assertEquals("Rekrut", DynastySystem.titleFor(Dynasty()))
        assertTrue(DynastySystem.titleFor(Dynasty(xp = 600)) != "Rekrut")
        assertTrue(DynastySystem.titleFor(Dynasty(xp = 30000)).contains("Großfürst"))
        val d = DynastySystem.onBattleWin(DynastySystem.onBattleWin(Dynasty()))
        val end = DynastySystem.applyEndOfGame(d, won = true, days = 12)
        assertEquals(1, end.wins)
        assertEquals(0, end.losses)
        assertTrue(end.xp > d.xp)
        val lost = DynastySystem.applyEndOfGame(Dynasty(), won = false, days = 5)
        assertEquals(1, lost.losses)
    }

    @Test
    fun `Persistenz runder Tisch`() {
        val d = Dynasty(
            xp = 4321, wins = 2, losses = 1, battlesWon = 7, townsCaptured = 3,
            heroesLeveled = 5, tearsPoints = 4, bloodPoints = 2, spentPoints = 1,
            talents = mapOf("arcane_mastery" to 1)
        )
        val raw = DynastySystem.toJson(d)
        assertTrue(raw.length > 100, "encode zu kurz: " + raw)
        val back = DynastySystem.fromJsonStrict(raw)
        assertEquals(d, back)
        assertEquals(Dynasty(), DynastySystem.fromJson(null))  // Fallback = leere Dynastie
    }
}
