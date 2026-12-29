package com.eldoria.warlords.core

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * K1-07 Schuss-System (Nahkampf-/Distanzmalus) und K1-17 Schadensvorschau:
 * Flag-Logik, Halbierung, Trait no_melee_penalty, Vergeltungs-Anzeige und
 * Paritaet zwischen Vorschau-Fenstern und echten Angriffswuerfeln.
 */
class RangedPenaltyPreviewTest {

    private val content = GameContent.default()

    /** Wie WarMachinesCombatTest: erste Partie, Held 0 greift ohne Verteidiger-Held an. */
    private fun setup(
        attackerArmy: Army = Army(listOf(Stack("sun_archer", 5))),
        defenderArmy: Army = Army(listOf(Stack("sun_militia", 20)))
    ): Pair<GameState, BattleState> {
        val s0 = GameEngine.newGame(content, "first_sparks", forcedSeed = 123)
        val hero = s0.heroes.first { it.owner == 0 }
        val b = CombatEngine.startBattle(s0, content, hero.id, null, attackerArmy, defenderArmy, -1, null, "test")
        return s0.copy(battle = b) to b
    }

    /** Schadensvorschau verlangt battle.actor == stackId -> hier erzwingen. */
    private fun withActor(s: GameState, b: BattleState, actorId: Int): GameState =
        s.copy(battle = b.copy(actor = actorId, queue = listOf(actorId) + b.queue.filter { it != actorId }))

    private fun at(b: BattleState, id: Int, x: Int, y: Int): BattleState =
        b.copy(stacks = b.stacks.map { if (it.id == id) it.copy(x = x, y = y) else it })

    private fun previewOf(s: GameState, attackerId: Int = 0, targetId: Int = 100) =
        assertNotNull(CombatEngine.damagePreview(s, content, attackerId, targetId), "Preview sollte existieren")

    // ------------------------------------------------------------
    // K1-07 Nahkampf-Malus
    // ------------------------------------------------------------

    @Test
    fun `Nahkampf-Malus halbiert Schuetzen-Schaden und wird angezeigt`() {
        val (s0, b) = setup()
        // Bogenschuetze (Id 0, side 0) direkt neben Miliz (Id 100, side 1): Fernkampf blockiert
        val melee = withActor(s0, at(b, 0, 1, 1).let { at(it, 100, 2, 1) }, 0)
        val pm = previewOf(melee)
        assertTrue(!pm.ranged, "Feind angrenzend -> Nahkampf")
        assertTrue(pm.meleePenalty, "Schuetze im Nahkampf -> Malus-Flag")
        // Vergleichsschuss aus kurzer Distanz (kein Feind angrenzend, <= 6 Hexes)
        val rangedNear = withActor(s0, at(b, 0, 1, 1).let { at(it, 100, 1, 4) }, 0)
        val pr = previewOf(rangedNear)
        assertTrue(pr.ranged && !pr.distancePenalty, "Distanz <= 6 -> Fernkampf ohne Distanzmalus")
        assertTrue(
            pm.dmgMax * 2 <= pr.dmgMax + 1 && pm.dmgMin * 2 <= pr.dmgMin + 1,
            "Nahkampf-Schaden halbiert: melee=${pm.dmgMin}-${pm.dmgMax} vs ranged=${pr.dmgMin}-${pr.dmgMax}"
        )
        assertTrue(pm.dmgMax < pr.dmgMax, "Malus muss spuerbar senken")
    }

    @Test
    fun `Trait no_melee_penalty hebt den Nahkampf-Malus auf`() {
        val patched = GameContent(
            content.pack.copy(creatures = content.pack.creatures.map {
                if (it.id == "sun_archer") it.copy(traits = it.traits + "no_melee_penalty") else it
            })
        )
        val s0 = GameEngine.newGame(patched, "first_sparks", forcedSeed = 123)
        val hero = s0.heroes.first { it.owner == 0 }
        val b = CombatEngine.startBattle(
            s0, patched, hero.id, null,
            Army(listOf(Stack("sun_archer", 5))), Army(listOf(Stack("sun_militia", 20))), -1, null, "test"
        )
        val melee = withActor(s0, at(b, 0, 1, 1).let { at(it, 100, 2, 1) }, 0)
        val pm = assertNotNull(CombatEngine.damagePreview(melee, patched, 0, 100))
        assertTrue(!pm.meleePenalty, "Trait no_melee_penalty unterdrueckt den Malus")

        // Referenz: gleicher Schuetze MIT Malus (Default-Content) im identischen Setup.
        // Rundung: floor(raw) - 2*floor(raw/2) liegt bei 0 oder +1.
        val (sd, bd) = setup()
        val pd = previewOf(withActor(sd, at(bd, 0, 1, 1).let { at(it, 100, 2, 1) }, 0))
        assertTrue(pd.meleePenalty)
        assertTrue(pm.dmgMin - pd.dmgMin * 2 in 0..1, "min: ${pm.dmgMin} vs 2*${pd.dmgMin}")
        assertTrue(pm.dmgMax - pd.dmgMax * 2 in 0..1, "max: ${pm.dmgMax} vs 2*${pd.dmgMax}")
    }

    // ------------------------------------------------------------
    // K1-07 Distanzmalus
    // ------------------------------------------------------------

    @Test
    fun `Distanzmalus greift ueber 6 Hexes und halbiert den Fernkampf`() {
        val (s0, b) = setup()
        val near = withActor(s0, at(b, 0, 0, 0).let { at(it, 100, 0, 2) }, 0)      // Distanz 2
        val far = withActor(s0, at(b, 0, 0, 0).let { at(it, 100, 0, 8) }, 0)       // Distanz 8
        val pn = previewOf(near)
        val pf = previewOf(far)
        assertTrue(pn.ranged && !pn.distancePenalty, "Distanz 2: kein Distanzmalus")
        assertTrue(pf.ranged && pf.distancePenalty, "Distanz 8: Distanzmalus-Flag")
        assertTrue(
            pf.dmgMax * 2 <= pn.dmgMax + 1 && pf.dmgMin * 2 <= pn.dmgMin + 1,
            "Fernkampf ueber 6 Hexes halbiert: far=${pf.dmgMin}-${pf.dmgMax} vs near=${pn.dmgMin}-${pn.dmgMax}"
        )
        assertTrue(pf.dmgMax < pn.dmgMax, "Distanzmalus muss spuerbar senken")
    }

    // ------------------------------------------------------------
    // K1-17 Vorschau: Vergeltung & Verluste
    // ------------------------------------------------------------

    @Test
    fun `Vorschau zeigt Vergeltung im Nahkampf und nach dem Angriff verbraucht`() {
        val (s0, b) = setup()
        val melee = withActor(s0, at(b, 0, 1, 1).let { at(it, 100, 2, 1) }, 0)
        val before = previewOf(melee)
        assertTrue(before.retPossible, "Nahkampf, Vergeltung noch unbenutzt")
        assertTrue(before.retMin in 1..before.retMax, "Vergeltungsfenster: ${before.retMin}-${before.retMax}")

        val out = CombatEngine.stackAttack(melee, content, 0, 100)
        val after = assertNotNull(out.battle)
        assertTrue(after.stacks.first { it.id == 100 }.retaliated, "echter Angriff verbraucht Vergeltung")
        // Preview nur mit passendem Akteur: Vergeltung jetzt verbraucht
        val s2 = withActor(out, after, 0)
        val pa = previewOf(s2)
        assertTrue(!pa.retPossible && pa.retMin == 0 && pa.retMax == 0, "verbrauchte Vergeltung -> 0/0")

        // Fernkampf loest keine Vergeltung aus
        val (sr, br) = setup()
        val ranged = withActor(sr, at(br, 0, 0, 0).let { at(it, 100, 0, 2) }, 0)
        val prr = previewOf(ranged)
        assertTrue(prr.ranged && !prr.retPossible, "Fernkampf -> keine Vergeltung in der Vorschau")
    }

    @Test
    fun `Vorschau validiert Ziel und Zug und zeigt das Verluste-Fenster`() {
        // zwei eigene Stacks (Ids 0+1): Freund-als-Ziel muss null liefern
        val (s0, b) = setup(attackerArmy = Army(listOf(Stack("sun_archer", 5), Stack("sun_militia", 10))))
        val ranged = withActor(s0, at(b, 0, 0, 0).let { at(it, 100, 0, 2) }, 0)
        val p = previewOf(ranged)
        assertTrue(p.dmgMin in 1..p.dmgMax, "1 <= min <= max")
        assertTrue(p.killsMin in 0..p.killsMax, "0 <= killsMin <= killsMax")
        assertTrue(p.killsMax <= 20, "Verluste hoechstens Stack-Groesse")
        assertTrue(p.killsMax > 0, "20 Miliz gegen 5 Bogenschuetzen -> mindestens 1 Verlust bei Max-Roll")

        // ungueltig: eigener Stack als Ziel
        assertNull(CombatEngine.damagePreview(ranged, content, 0, 1), "Freundliches Feuer hat keine Vorschau")
        // ungueltig: falscher Akteur
        val otherActor = withActor(s0, b, 1)
        assertNull(CombatEngine.damagePreview(otherActor, content, 0, 100), "Nur der aktuelle Akteur bekommt eine Vorschau")
    }

    // ------------------------------------------------------------
    // K1-17 Paritaet: echte Wuerfel bleiben im Vorschau-Fenster
    // ------------------------------------------------------------

    @Test
    fun `echte Nahkampf-Wuerfel und Vergeltung bleiben im Vorschau-Fenster`() {
        val (s0, b) = setup()
        val fresh = withActor(s0, at(b, 0, 1, 1).let { at(it, 100, 2, 1) }, 0)
        val p = previewOf(fresh)

        val damages = mutableListOf<Int>()
        val rets = mutableListOf<Int>()
        repeat(30) { i ->
            val s = s0.copy(rngCalls = i, battle = fresh.battle)
            val out = CombatEngine.stackAttack(s, content, 0, 100).battle!!
            out.log.forEach { line ->
                val dmg = Regex("(\\d+) Schaden").find(line)?.groupValues?.get(1)?.toInt()
                when {
                    dmg == null -> {}
                    line.startsWith("🗡") -> damages += dmg
                    line.startsWith("↩") -> rets += dmg
                }
            }
        }
        assertTrue(damages.size >= 25, "Angriffs-Zeile sollte geloggt werden: ${damages.size}")
        assertTrue(damages.all { it in p.dmgMin..p.dmgMax }, "Angriff ausserhalb ${p.dmgMin}-${p.dmgMax}: $damages")
        assertTrue(rets.isNotEmpty(), "Vergeltung sollte stattfinden")
        assertTrue(rets.all { it in p.retMin..p.retMax }, "Vergeltung ausserhalb ${p.retMin}-${p.retMax}: $rets")
    }

    @Test
    fun `echte Fernkampf-Wuerfel bleiben im Vorschau-Fenster`() {
        val (s0, b) = setup()
        val fresh = withActor(s0, at(b, 0, 0, 0).let { at(it, 100, 0, 2) }, 0)
        val p = previewOf(fresh)

        val damages = mutableListOf<Int>()
        var lastResult: GameState? = null
        repeat(30) { i ->
            val s = s0.copy(rngCalls = i, battle = fresh.battle)
            val out = CombatEngine.stackAttack(s, content, 0, 100)
            lastResult = out
            out.battle!!.log.filter { it.startsWith("🗡") }.forEach { line ->
                Regex("(\\d+) Schaden").find(line)?.let { damages += it.groupValues[1].toInt() }
            }
        }
        assertTrue(damages.isNotEmpty())
        assertTrue(damages.all { it in p.dmgMin..p.dmgMax }, "Fernkampf ausserhalb ${p.dmgMin}-${p.dmgMax}: $damages")
        // Schuss verbraucht Munition (letzter Lauf von oben)
        val lastBattle = lastResult?.battle!!
        val attacker = lastBattle.stacks.first { it.id == 0 }
        assertTrue(attacker.shotsLeft < 12, "Schuss sollte Munition verbrauchen: ${attacker.shotsLeft}")
    }
}
