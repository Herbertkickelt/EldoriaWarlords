package com.eldoria.warlords.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * K3-06 Fraktions-Passivboni (no_morale, melee_master, ranged_master,
 * spellward) und K1-14 Kapitulation mit Loesegeld.
 */
class FactionPassiveAndSurrenderTest {

    private val content = GameContent.default()

    private fun setup(
        attackerArmy: Army = Army(listOf(Stack("sun_militia", 10))),
        defenderArmy: Army = Army(listOf(Stack("sun_militia", 20)))
    ): Pair<GameState, BattleState> {
        val s0 = GameEngine.newGame(content, "first_sparks", forcedSeed = 123)
        val hero = s0.heroes.first { it.owner == 0 }
        val b = CombatEngine.startBattle(s0, content, hero.id, null, attackerArmy, defenderArmy, -1, null, "test")
        return s0.copy(battle = b) to b
    }

    /** Content-Kopie mit gepatchter Fraktion (sonnenbund = Miliz/Bogenschuetzen). */
    private fun contentWith(passive: String? = null, moraleBonus: Int? = null): GameContent {
        val pack = content.pack.copy(factions = content.pack.factions.map {
            if (it.id == "sonnenbund") it.copy(
                passives = if (passive != null) listOf(passive) else emptyList(),
                moraleBonus = moraleBonus ?: it.moraleBonus
            ) else it
        })
        return GameContent(pack)
    }

    private fun withActor(s: GameState, b: BattleState, actorId: Int): GameState =
        s.copy(battle = b.copy(actor = actorId, queue = listOf(actorId) + b.queue.filter { it != actorId }))

    private fun at(b: BattleState, id: Int, x: Int, y: Int): BattleState =
        b.copy(stacks = b.stacks.map { if (it.id == id) it.copy(x = x, y = y) else it })

    // ------------------------------------------------------------
    // K3-06 melee_master / ranged_master
    // ------------------------------------------------------------

    @Test
    fun `melee_master erhoet den Nahkampfschaden um 15 Prozent`() {
        val (s0, b) = setup()
        val melee = withActor(s0, at(b, 0, 1, 1).let { at(it, 100, 2, 1) }, 0)
        val base = assertNotNull(CombatEngine.damagePreview(melee, content, 0, 100))
        val boosted = assertNotNull(CombatEngine.damagePreview(melee, contentWith("melee_master"), 0, 100))
        assertTrue(!base.meleePenalty && !boosted.meleePenalty, "Miliz ist kein Schuetze")
        assertTrue(
            abs(boosted.dmgMax - (base.dmgMax * 1.15f).toInt()) <= 1,
            "max: ${boosted.dmgMax} vs 1.15*${base.dmgMax}"
        )
        assertTrue(
            abs(boosted.dmgMin - (base.dmgMin * 1.15f).toInt()) <= 1,
            "min: ${boosted.dmgMin} vs 1.15*${base.dmgMin}"
        )
    }

    @Test
    fun `ranged_master erhoet den Fernkampfschaden um 15 Prozent`() {
        val (s0, b) = setup(
            attackerArmy = Army(listOf(Stack("sun_archer", 5))),
            defenderArmy = Army(listOf(Stack("sun_militia", 20)))
        )
        val ranged = withActor(s0, at(b, 0, 0, 0).let { at(it, 100, 0, 2) }, 0)
        val base = assertNotNull(CombatEngine.damagePreview(ranged, content, 0, 100))
        val boosted = assertNotNull(CombatEngine.damagePreview(ranged, contentWith("ranged_master"), 0, 100))
        assertTrue(base.ranged && boosted.ranged)
        assertTrue(
            abs(boosted.dmgMax - (base.dmgMax * 1.15f).toInt()) <= 1,
            "max: ${boosted.dmgMax} vs 1.15*${base.dmgMax}"
        )
    }

    // ------------------------------------------------------------
    // K3-06 no_morale (deterministischer Moral-Extrazug-Test)
    // ------------------------------------------------------------

    @Test
    fun `no_morale neutralisiert Moral-Extrazuege komplett`() {
        // +99 Fraktions-Moral: Extrazug trifft DETERMINISTISCH (rng < 99*5 immer wahr)
        fun actorAfter(c: GameContent): Int? {
            val s0 = GameEngine.newGame(c, "first_sparks", forcedSeed = 123)
            val hero = s0.heroes.first { it.owner == 0 }
            val b = CombatEngine.startBattle(
                s0, c, hero.id, null,
                Army(listOf(Stack("sun_militia", 10))), Army(listOf(Stack("sun_militia", 20))),
                -1, null, "test"
            )
            val s = withActor(s0, at(b, 0, 1, 1).let { at(it, 100, 2, 1) }, 0)
            return CombatEngine.stackAttack(s, c, 0, 100).battle?.actor
        }
        assertEquals(
            0, actorAfter(contentWith(moraleBonus = 99)),
            "Moral +99: Extrazug haelt den Angreifer als Akteur"
        )
        val after = actorAfter(contentWith(passive = "no_morale", moraleBonus = 99))
        assertTrue(after != 0, "no_morale: kein Extrazug trotz +99 Moral, Akteur=$after")
    }

    // ------------------------------------------------------------
    // K3-06 spellward
    // ------------------------------------------------------------

    @Test
    fun `spellward reduziert erlittenen Zauberschaden um 25 Prozent`() {
        fun fireballDamage(c: GameContent): Int {
            val (s0, b) = setup()
            val hero = s0.heroes.first { it.owner == 0 }
            val s = s0.copy(
                heroes = s0.heroes.map { if (it.id == hero.id) it.copy(spells = listOf("fireball"), mana = 30) else it }
            )
            val out = CombatEngine.heroCast(s, c, 0, "fireball", 100)
            val target = out.battle?.stacks?.first { it.id == 100 } ?: return -1
            return 20 * 8 - target.hpLeft    // Start-HP der 20 Miliz = 160
        }
        val base = fireballDamage(content)
        val warded = fireballDamage(contentWith("spellward"))
        assertTrue(base > 0, "Feuerball sollte Schaden verursachen: $base")
        assertTrue(
            abs(warded - (base * 0.75f).toInt()) <= 1,
            "spellward: $warded vs 0.75*$base"
        )
    }

    // ------------------------------------------------------------
    // K1-14 Kapitulation
    // ------------------------------------------------------------

    @Test
    fun `Kapitulation kostet Gold, verschont die Armee und beendet die Schlacht`() {
        val (s0, b) = setup(attackerArmy = Army(listOf(Stack("sun_militia", 10))))
        val heroId = s0.heroes.first { it.owner == 0 }.id
        val cost = CombatEngine.capitulationCost(b, content)
        assertTrue(cost >= 500, "Mindestloesegeld 500 Gold: $cost")

        // ohne Gold: keine Kapitulation (State unverändert)
        val poor = s0.copy(players = s0.players.map { it.copy(resources = emptyMap()) })
        val denied = CombatEngine.attackerCapitulate(poor, content)
        assertTrue(denied.battle?.finished != true, "ohne Gold keine Kapitulation")

        // mit Gold: Loesegeld abgezogen, Schlacht verloren + Kapitulation vermerkt
        val rich = s0.copy(players = s0.players.map { it.copy(resources = mapOf(Resource.GOLD to cost + 100)) })
        val out = CombatEngine.attackerCapitulate(rich, content)
        val ob = assertNotNull(out.battle)
        assertTrue(ob.finished && ob.winner == 1 && ob.capitulated, "kapituliert: winner=${ob.winner}")
        assertEquals(
            100, out.player(ob.attackerPlayer).resources[Resource.GOLD] ?: 0,
            "Loesegold korrekt abgezogen (Rest 100 von ${cost + 100})"
        )

        // Aufloesung: Armee KOMPLETT (kein Rumpf-Schnitt wie bei Flucht), Held in eigene Stadt
        val resolved = GameEngine.resolveFinishedBattle(out, content)
        assertNull(resolved.battle)
        val hero = assertNotNull(resolved.hero(heroId))
        assertEquals(10, hero.army.stacks.sumOf { it.count }, "Armee komplett verschont")
        assertNotNull(hero.inTownId, "Held rueckt in die eigene Stadt")
    }

    @Test
    fun `Kapitulationskosten sind der doppelte Gold-Anschaffungswert`() {
        val (s, b) = setup(attackerArmy = Army(listOf(Stack("sun_militia", 10), Stack("sun_archer", 5))))
        val militiaGold = content.creature("sun_militia")?.cost?.get(Resource.GOLD) ?: 0
        val archerGold = content.creature("sun_archer")?.cost?.get(Resource.GOLD) ?: 0
        val expected = (militiaGold * 10 + archerGold * 5) * 2
        assertEquals(
            maxOf(expected, 500), CombatEngine.capitulationCost(b, content),
            "10 Miliz + 5 Bogenschuetzen: 2x Anschaffungswert (min 500)"
        )
    }
}
