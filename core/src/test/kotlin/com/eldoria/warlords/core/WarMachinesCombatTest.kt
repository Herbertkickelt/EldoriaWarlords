package com.eldoria.warlords.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Kriegsmaschinen (K1-01), AoE- & Massenzauber (K1-02), Kreaturen-Fähigkeiten (K1-06).
 */
class WarMachinesCombatTest {

    private val content = GameContent.default()

    private fun setup(
        wm: List<String> = emptyList(),
        attackerArmy: Army = Army(listOf(Stack("sun_militia", 10))),
        defenderArmy: Army = Army(listOf(Stack("sun_militia", 20))),
        siege: Boolean = false
    ): Pair<GameState, BattleState> {
        val s0 = GameEngine.newGame(content, "first_sparks", forcedSeed = 123)
        val hero = s0.heroes.first { it.owner == 0 }
        val s = s0.copy(heroes = s0.heroes.map { if (it.id == hero.id) it.copy(warMachines = wm) else it })
        val b = CombatEngine.startBattle(
            s, content, hero.id, null, attackerArmy, defenderArmy, -1, null, "test", siege
        )
        return s.copy(battle = b) to b
    }

    // ------------------------------------------------------------
    //  K1-01 Kriegsmaschinen
    // ------------------------------------------------------------

    @Test
    fun `Kriegsmaschinen deployen hinter der Armee und stehen nicht in der Zug-Queue`() {
        val (_, b) = setup(wm = listOf("BALLISTA", "TENT", "CATAPULT", "AMMO"))
        val machines = b.stacks.filter { it.creatureId.startsWith("war_") }
        assertEquals(4, machines.size, "4 Maschinen sollten deployt werden")
        assertTrue(machines.all { it.side == 0 && it.count == 1 })
        assertTrue(machines.all { it.y >= CombatEngine.FIELD_H - 5 }, "Maschinen stehen hinten")
        assertTrue(b.log.any { it.contains("Kriegsmaschinen") }, "Deploy sollte geloggt werden")
        val machineIds = machines.map { it.id }.toSet()
        assertTrue(b.queue.none { it in machineIds }, "Maschinen handeln nicht regulär: queue=${b.queue}")
    }

    @Test
    fun `Balliste feuert ab Runde 1 auf den staerksten Feind`() {
        val (_, b) = setup(wm = listOf("BALLISTA"))
        val enemy = b.stacks.first { it.side == 1 }
        val fullHp = 20 * (content.creature("sun_militia")?.hp ?: 8)
        assertTrue(b.log.any { it.contains("Ballista") }, "Balliste sollte in Runde 1 feuern, log=${b.log.take(3)}")
        assertTrue(enemy.hpLeft < fullHp, "Feind sollte Schaden genommen haben: ${enemy.hpLeft}/$fullHp")
        assertTrue(enemy.count < 20, "Ballistenbeschuss sollte Verluste verursachen: ${enemy.count}/20")
    }

    @Test
    fun `Zelt heilt den verwundetesten Stapel in Runde 2`() {
        val (s0, b0) = setup(wm = listOf("TENT"))
        val own = b0.stacks.first { it.side == 0 && !it.creatureId.startsWith("war_") }
        val wounded = b0.copy(stacks = b0.stacks.map { if (it.id == own.id) it.copy(hpLeft = 20) else it })
        val s1 = s0.copy(battle = wounded.copy(queue = listOf(own.id), actor = own.id))
        val s = CombatEngine.stackWait(s1, content, own.id)
        val b = s.battle!!
        assertEquals(2, b.round, "Runde 2 sollte begonnen haben")
        assertTrue(b.log.any { it.contains("Zelt") }, "Zelt sollte heilen, log=${b.log.take(6)}")
        val healed = b.stacks.first { it.id == own.id }
        assertTrue(healed.hpLeft > 20, "Verwundeter Stack sollte TP zurückerhalten: ${healed.hpLeft}")
    }

    @Test
    fun `Katapult beschaedigt bei Belagerung die Mauern`() {
        val (_, b) = setup(wm = listOf("CATAPULT"), siege = true)
        assertTrue(b.log.any { it.contains("Katapult") }, "Katapult sollte feuern, log=${b.log.take(3)}")
        val full = CombatEngine.siegeWalls().sum()
        assertTrue(b.walls.sum() < full, "Mauern sollten beschädigt sein: ${b.walls} vs $full")
    }

    @Test
    fun `Munitionswagen laedt erschoepfte Schuetzen auf`() {
        val (s0, b0) = setup(wm = listOf("AMMO"), attackerArmy = Army(listOf(Stack("sun_archer", 10))))
        val archer = b0.stacks.first { it.creatureId == "sun_archer" }
        val drained = b0.copy(stacks = b0.stacks.map { if (it.id == archer.id) it.copy(shotsLeft = 0) else it })
        val s1 = s0.copy(battle = drained.copy(queue = listOf(archer.id), actor = archer.id))
        val s = CombatEngine.stackWait(s1, content, archer.id)
        val b = s.battle!!
        assertTrue(b.log.any { it.contains("Munitionswagen") }, "Munitionswagen sollte nachladen, log=${b.log.take(6)}")
        assertTrue(b.stacks.first { it.id == archer.id }.shotsLeft >= 4, "Schütze sollte Munition haben")
    }

    @Test
    fun `Nur Kriegsmaschinen auf der Angreiferseite verliert den Kampf sofort`() {
        val (s0, b0) = setup(wm = listOf("BALLISTA"), attackerArmy = Army(emptyList()))
        // Angreifer hat nur die Balliste – Kampf endet mit Verteidiger-Sieg
        val enemy = b0.stacks.first { it.side == 1 }
        val s1 = s0.copy(battle = b0.copy(queue = listOf(enemy.id), actor = enemy.id))
        val s = CombatEngine.stackWait(s1, content, enemy.id)
        val b = s.battle!!
        assertTrue(b.finished, "Kampf sollte enden, wenn nur Maschinen übrig sind")
        assertEquals(1, b.winner, "Verteidiger sollte siegen")
        assertTrue(CombatEngine.survivingArmy(b, 0).stacks.none { it.creatureId.startsWith("war_") },
            "Maschinen gehören nicht zur überlebenden Armee")
    }

    // ------------------------------------------------------------
    //  K1-02 AoE- & Massenzauber
    // ------------------------------------------------------------

    @Test
    fun `Feuerball AoE trifft alle feindlichen Stacks`() {
        val (s0, b0) = setup(defenderArmy = Army(listOf(Stack("sun_militia", 20), Stack("sun_militia", 20))))
        val hero = s0.heroes.first { it.owner == 0 }
        val s1 = s0.copy(heroes = s0.heroes.map {
            if (it.id == hero.id) it.copy(spells = listOf("fireball"), mana = 100) else it
        })
        val enemies = b0.stacks.filter { it.side == 1 }
        val s = CombatEngine.heroCast(s1, content, 0, "fireball", enemies[0].id)
        val b = s.battle!!
        val hpPer = content.creature("sun_militia")!!.hp
        val damaged = b.stacks.filter { it.side == 1 }.count { it.hpLeft < it.count * hpPer }
        assertTrue(damaged >= 2, "AoE sollte ALLE Feinde treffen: $damaged/2")
        assertTrue(b.log.any { it.contains("AoE") }, "AoE sollte geloggt werden")
    }

    @Test
    fun `Massenzauber bufft alle eigenen Stacks`() {
        val (s0, b0) = setup(attackerArmy = Army(listOf(Stack("sun_militia", 10), Stack("sun_militia", 10))))
        val hero = s0.heroes.first { it.owner == 0 }
        val s1 = s0.copy(heroes = s0.heroes.map {
            if (it.id == hero.id) it.copy(spells = listOf("mass_haste"), mana = 100) else it
        })
        val own = b0.stacks.first { it.side == 0 && !it.creatureId.startsWith("war_") }
        val s = CombatEngine.heroCast(s1, content, 0, "mass_haste", own.id)
        val b = s.battle!!
        val buffed = b.stacks.filter { it.side == 0 && !it.creatureId.startsWith("war_") }
            .count { st -> st.buffs.any { it.code == "INI" && it.value == 4 } }
        assertTrue(buffed >= 2, "Massenzauber sollte alle eigenen Stacks buffen: $buffed/2")
    }

    // ------------------------------------------------------------
    //  K1-06 Kreaturen-Faehigkeiten
    // ------------------------------------------------------------

    @Test
    fun `Gift-DOT schaedigt den Stack zu Rundenbeginn und laeuft ab`() {
        val (s0, b0) = setup()
        val enemy = b0.stacks.first { it.side == 1 }
        val own = b0.stacks.first { it.side == 0 && !it.creatureId.startsWith("war_") }
        val poisoned = b0.copy(stacks = b0.stacks.map {
            if (it.id == enemy.id) it.copy(buffs = listOf(Buff("POISON", 3, 3))) else it
        })
        val s1 = s0.copy(battle = poisoned.copy(queue = listOf(own.id), actor = own.id))
        val s = CombatEngine.stackWait(s1, content, own.id)
        val b = s.battle!!
        assertTrue(b.log.any { it.contains("Gift") }, "Gift-Schaden sollte im Log stehen")
        val victim = b.stacks.first { it.id == enemy.id }
        assertTrue(victim.hpLeft < enemy.hpLeft, "Vergifteter Stack sollte TP verlieren")
        assertTrue(victim.buffs.none { it.rounds > 2 }, "Buff-Dauer sollte dekrementiert werden")
    }

    @Test
    fun `Steinriese betaeubt Feinde - Zug entfaellt in dieser Runde`() {
        var stunned = false
        loop@ for (seed in 1..60) {
            val s0 = GameEngine.newGame(content, "first_sparks", forcedSeed = seed)
            val hero = s0.heroes.first { it.owner == 0 }
            val s = s0.copy(heroes = s0.heroes.map { if (it.id == hero.id) it.copy(warMachines = emptyList()) else it })
            // zwei feindliche Stacks: der zweite hält die Runde offen, damit der Stun
            // sich auswirken kann (kein Rundenwechsel-Reset direkt nach dem Angriff)
            val b0 = CombatEngine.startBattle(
                s, content, hero.id, null,
                Army(listOf(Stack("n_stonegiant", 3))),
                Army(listOf(Stack("sun_militia", 500), Stack("sun_militia", 500))),
                -1, null, "test"
            )
            val giant = b0.stacks.first { it.creatureId == "n_stonegiant" }
            val foes = b0.stacks.filter { it.side == 1 }.sortedBy { it.id }
            val (foe, other) = if (foes[0].y < foes[1].y) foes[0] to foes[1] else foes[1] to foes[0]
            val near = b0.copy(
                stacks = b0.stacks.map { if (it.id == giant.id) it.copy(x = (foe.x - 1).coerceAtLeast(0), y = foe.y) else it },
                queue = listOf(giant.id, other.id), actor = giant.id
            )
            val s2 = CombatEngine.stackAttack(s.copy(battle = near), content, giant.id, foe.id)
            val b = s2.battle!!
            if (b.log.any { it.contains("betäubt") }) {
                val victim = b.stacks.first { it.id == foe.id }
                assertTrue(victim.waited, "Betäubter Stack sollte waited=true haben")
                assertTrue(b.queue.none { it == foe.id }, "Betäubter Stack verliert den Zug in dieser Runde")
                assertTrue(b.queue.contains(other.id), "Der andere Feind bleibt dran")
                assertEquals(1, b.round, "Runde sollte noch laufen")
                stunned = true
                break@loop
            }
        }
        assertTrue(stunned, "Betäubung sollte bei 60 Seeds mindestens einmal auftreten (30 % Chance)")
    }

    @Test
    fun `Paladin heilt sich nach seinem Angriff`() {
        val (s0, b0) = setup(attackerArmy = Army(listOf(Stack("sun_paladin", 5))), defenderArmy = Army(listOf(Stack("sun_militia", 50))))
        val paladin = b0.stacks.first { it.creatureId == "sun_paladin" }
        val foe = b0.stacks.first { it.side == 1 }
        val hurt = b0.copy(
            stacks = b0.stacks.map {
                if (it.id == paladin.id) it.copy(hpLeft = 100, x = (foe.x - 1).coerceAtLeast(0), y = foe.y) else it
            },
            queue = listOf(paladin.id), actor = paladin.id
        )
        val s = CombatEngine.stackAttack(s0.copy(battle = hurt), content, paladin.id, foe.id)
        val b = s.battle!!
        assertTrue(b.log.any { it.contains("heilt sich") }, "Paladin sollte sich heilen, log=${b.log.take(5)}")
        val p = b.stacks.first { it.id == paladin.id }
        // 10 % von 5*85=425 → +42 Heilung, abzüglich Miliz-Vergeltung (50 Schützen)
        assertTrue(p.hpLeft > 60, "Paladin-HP sollte trotz Vergeltung netto steigen: ${p.hpLeft}")
    }

    @Test
    fun `Pitlord zerschmettert Schutz-Buffs des Opfers`() {
        // 60 statt 50 Miliz: Aschenpakt-Passiv melee_master (+15% Nahkampf seit
        // K3-06) wuerde 50 Miliz (400 HP) sonst one-shot, Schildbrecher braucht
        // ein ueberlebendes Opfer
        val (s0, b0) = setup(attackerArmy = Army(listOf(Stack("ash_pitlord", 3))), defenderArmy = Army(listOf(Stack("sun_militia", 60))))
        val pitlord = b0.stacks.first { it.creatureId == "ash_pitlord" }
        val foe = b0.stacks.first { it.side == 1 }
        val shielded = b0.copy(
            stacks = b0.stacks.map {
                when (it.id) {
                    pitlord.id -> it.copy(x = (foe.x - 1).coerceAtLeast(0), y = foe.y)
                    foe.id -> it.copy(buffs = listOf(Buff("DEF", 5, 5)))
                    else -> it
                }
            },
            queue = listOf(pitlord.id), actor = pitlord.id
        )
        val s = CombatEngine.stackAttack(s0.copy(battle = shielded), content, pitlord.id, foe.id)
        val b = s.battle!!
        assertTrue(b.log.any { it.contains("Schildbrecher") }, "Schildbrecher sollte triggern, log=${b.log.take(5)}")
        val victim = b.stacks.first { it.id == foe.id }
        assertTrue(victim.buffs.none { it.code == "DEF" && it.value > 0 }, "DEF-Buff sollte entfernt sein")
    }
}
