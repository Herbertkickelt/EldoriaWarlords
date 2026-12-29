package com.eldoria.warlords.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * K3-19 Level-Up v2: Attribut-Wahl (3 Kandidaten, klassengewichtet) plus
 * Skill-Wahl; ein Level-Up schliesst erst, wenn beide Entscheidungen
 * getroffen sind. Alte Saves ohne Attribut-Kandidaten schliessen mit der
 * Skill-Wahl (Abwaertskompatibilitaet).
 */
class LevelUpV2Test {

    private val content = GameContent.default()

    private fun newHero(): HeroInstance {
        val s = GameEngine.newGame(content, "first_sparks", forcedSeed = 123)
        return s.heroes.first { it.owner == 0 }
    }

    @Test
    fun `Level-Up bietet drei Attribut-Kandidaten und keine Auto-Wuerfelung`() {
        val hero = newHero()
        val need = HeroSystem.xpForLevel(hero.level + 1) - hero.xp
        val leveled = HeroSystem.grantXp(hero, need, content, Random(7))
        assertEquals(hero.level + 1, leveled.level)
        assertEquals(1, leveled.pendingLevelUps)
        assertEquals(3, leveled.levelUpStatChoices.size, "3 Kandidaten: ${leveled.levelUpStatChoices}")
        assertTrue(
            leveled.levelUpStatChoices.all { it in setOf("ATTACK", "DEFENSE", "POWER", "KNOWLEDGE") },
            "nur gueltige Attribute"
        )
        assertTrue(leveled.levelUpStatChoices.distinct().size == leveled.levelUpStatChoices.size, "distinct")
        // Basiswerte UNVERAENDERT bis zur Spielerentscheidung (kein Auto-Roll)
        assertEquals(hero.baseAtk, leveled.baseAtk)
        assertEquals(hero.baseDef, leveled.baseDef)
        assertEquals(hero.basePow, leveled.basePow)
        assertEquals(hero.baseKnow, leveled.baseKnow)
        // Skill-Wahl bleibt wie zuvor: 2 Kandidaten
        assertEquals(2, leveled.levelUpChoices.size)
    }

    @Test
    fun `Klasse mit StatWeight 0 schliesst das Attribut aus`() {
        // Klasse des Testhelden dynamisch ermitteln und POWER explizit auf 0
        // setzen (fehlender Key wuerede sonst Default 1 bedeuten)
        val s0 = GameEngine.newGame(content, "first_sparks", forcedSeed = 123)
        val hero = s0.heroes.first { it.owner == 0 }
        val classId = assertNotNull(content.heroDef(hero.defId)?.classId)
        val pack = content.pack.copy(heroClasses = content.pack.heroClasses.map {
            if (it.id == classId) it.copy(
                statWeights = mapOf("ATTACK" to 3, "DEFENSE" to 2, "POWER" to 0, "KNOWLEDGE" to 1)
            )
            else it
        })
        val patched = GameContent(pack)
        val need = HeroSystem.xpForLevel(hero.level + 1) - hero.xp
        val leveled = HeroSystem.grantXp(hero, need, patched, Random(7))
        assertTrue("POWER" !in leveled.levelUpStatChoices, "Weight 0 -> kein POWER: ${leveled.levelUpStatChoices}")
    }

    @Test
    fun `Attribut-Wahl erhoeht den Basiswert und leert die Kandidaten`() {
        var hero = newHero()
        val need = HeroSystem.xpForLevel(hero.level + 1) - hero.xp
        hero = HeroSystem.grantXp(hero, need, content, Random(7))
        val stat = hero.levelUpStatChoices.first()
        val before = when (stat) {
            "ATTACK" -> hero.baseAtk
            "DEFENSE" -> hero.baseDef
            "POWER" -> hero.basePow
            else -> hero.baseKnow
        }
        val after = HeroSystem.chooseLevelUpStat(hero, stat)
        val newValue = when (stat) {
            "ATTACK" -> after.baseAtk
            "DEFENSE" -> after.baseDef
            "POWER" -> after.basePow
            else -> after.baseKnow
        }
        assertEquals(before + 1, newValue, "+1 auf $stat")
        assertTrue(after.levelUpStatChoices.isEmpty(), "Kandidaten geleert")
        // Level noch offen (Skill-Wahl fehlt)
        assertEquals(1, after.pendingLevelUps, "Level schliesst erst mit Skill-Wahl")

        // ungueltige Wahl bleibt ohne Wirkung
        val invalidChoice = listOf("ATTACK", "DEFENSE", "POWER", "KNOWLEDGE")
            .first { it !in hero.levelUpStatChoices }
        val invalid = HeroSystem.chooseLevelUpStat(hero, invalidChoice)
        assertEquals(hero.baseAtk, invalid.baseAtk)
        assertEquals(hero.baseKnow, invalid.baseKnow)
    }

    @Test
    fun `Level schliesst erst wenn Attribut UND Skill gewaehlt sind`() {
        var hero = newHero()
        val need = HeroSystem.xpForLevel(hero.level + 1) - hero.xp
        hero = HeroSystem.grantXp(hero, need, content, Random(7))

        // Skill zuerst: Level bleibt offen, weil Attribut fehlt
        val skill = hero.levelUpChoices.first()
        var h = HeroSystem.chooseLevelUp(hero, skill, content, Random(7))
        assertEquals(1, h.pendingLevelUps, "Attribut-Wahl fehlt noch -> Level offen")

        // Attribut danach: Level schliesst
        val stat = h.levelUpStatChoices.first()
        h = HeroSystem.chooseLevelUpStat(h, stat)
        assertEquals(0, h.pendingLevelUps, "beide gewaehlt -> Level abgeschlossen")
        assertTrue(h.levelUpChoices.isEmpty() && h.levelUpStatChoices.isEmpty())
    }

    @Test
    fun `Alte Saves ohne Attribut-Kandidaten schliessen mit der Skill-Wahl`() {
        var hero = newHero()
        val need = HeroSystem.xpForLevel(hero.level + 1) - hero.xp
        hero = HeroSystem.grantXp(hero, need, content, Random(7))
        // Simulation alter Held-Daten: Attribut-Kandidaten leer
        val legacy = hero.copy(levelUpStatChoices = emptyList())
        val skill = legacy.levelUpChoices.first()
        val h = HeroSystem.chooseLevelUp(legacy, skill, content, Random(7))
        assertEquals(0, h.pendingLevelUps, "Legacy: Skill-Wahl schliesst das Level")
    }

    @Test
    fun `Zwei Level-Ups oeffnen beide Wahlen je Stufe nacheinander`() {
        var hero = newHero()
        // genug XP fuer zwei Level auf einmal
        val need2 = HeroSystem.xpForLevel(hero.level + 2) - hero.xp
        hero = HeroSystem.grantXp(hero, need2, content, Random(7))
        assertEquals(2, hero.pendingLevelUps)
        assertEquals(3, hero.levelUpStatChoices.size)
        assertEquals(2, hero.levelUpChoices.size)

        // Stufe 1 komplett
        var h = HeroSystem.chooseLevelUpStat(hero, hero.levelUpStatChoices.first())
        h = HeroSystem.chooseLevelUp(h, h.levelUpChoices.first(), content, Random(7))
        assertEquals(1, h.pendingLevelUps)
        // Stufe 2 hat FRISCHE Wahlen
        assertEquals(3, h.levelUpStatChoices.size, "naechste Stufe: neue Attribut-Kandidaten")
        assertEquals(2, h.levelUpChoices.size, "naechste Stufe: neue Skill-Kandidaten")

        h = HeroSystem.chooseLevelUpStat(h, h.levelUpStatChoices.first())
        h = HeroSystem.chooseLevelUp(h, h.levelUpChoices.first(), content, Random(7))
        assertEquals(0, h.pendingLevelUps)
        assertTrue(h.levelUpStatChoices.isEmpty() && h.levelUpChoices.isEmpty())
    }
}
