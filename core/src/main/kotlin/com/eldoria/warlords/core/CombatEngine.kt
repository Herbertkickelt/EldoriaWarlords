package com.eldoria.warlords.core

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Taktikschlacht auf einem Hexfeld (11 x 9).
 * Initiative-Reihenfolge, Vergeltungsschlag, Moral/Glück, Heldenzauber.
 * Alle Funktionen sind rein: GameState rein, GameState raus.
 */
object CombatEngine {

    const val FIELD_W = 11
    const val FIELD_H = 9
    const val HERO_TURN_ATTACKER = -1
    const val HERO_TURN_DEFENDER = -2

    // Belagerung: Mauersegmente (Wand-Target-Ids -10..-14)
    const val WALL_X = 6
    const val WALL_ID_BASE = -10
    const val WALL_HP = 150
    const val GATE_HP = 120
    const val WALL_DEFENSE = 25

    // K1-07 Schuss-System: Fernkampf bis hierher ohne Malus, darüber halber Schaden
    const val RANGED_FULL_RANGE = 6

    /** Segment-Index eines Hexes in der Mauerspalte (Tor = Index 2). */
    fun wallSegmentAt(y: Int): Int = when {
        y <= 1 -> 0
        y <= 3 -> 1
        y == 4 -> 2
        y <= 6 -> 3
        else -> 4
    }

    fun wallHexesOfSegment(seg: Int): List<Int> = when (seg) {
        0 -> listOf(0, 1); 1 -> listOf(2, 3); 2 -> listOf(4); 3 -> listOf(5, 6); else -> listOf(7, 8)
    }

    fun wallAlive(b: BattleState, seg: Int): Boolean =
        b.siege && (b.walls.getOrNull(seg) ?: 0) > 0

    fun isWallHexBlocked(b: BattleState, x: Int, y: Int, side: Int): Boolean {
        if (!b.siege || x != WALL_X) return false
        val seg = wallSegmentAt(y)
        if (!wallAlive(b, seg)) return false
        // Verteidiger dürfen durch das eigene Tor
        return !(side == 1 && seg == 2)
    }

    fun siegeWalls(): List<Int> = listOf(WALL_HP, WALL_HP, GATE_HP, WALL_HP, WALL_HP)

    private class Ctx(val state: GameState, val content: GameContent)

    // ------------------------------------------------------------
    //  Aufbau
    // ------------------------------------------------------------

    fun startBattle(
        state: GameState,
        content: GameContent,
        attackerHeroId: String?,
        defenderHeroId: String?,
        attackerArmy: Army,
        defenderArmy: Army,
        defenderPlayer: Int,
        townId: String?,
        source: String,
        siege: Boolean = false
    ): BattleState {
        val attackerPlayer = attackerHeroId?.let { state.hero(it)?.owner }
            ?: state.player(0).let { if (state.isAlive(0)) 0 else state.activePlayer }
        var stacks = placeStacks(attackerArmy, 0, content) + placeStacks(defenderArmy, 1, content)
        val ctx = Ctx(state, content)
        // Kriegsmaschinen des Angreifer-Helden (hinter der Armee): Skill "war_machines"
        // liefert Balliste/Zelt/Katapult+Munition je Stufe, HeroInstance.warMachines ergänzt (Artefakte).
        val wmList = attackerHeroId?.let { state.hero(it) }?.let { hero ->
            val lvl = hero.skills["war_machines"] ?: 0
            val fromSkill = buildList {
                if (lvl >= 1) add("BALLISTA")
                if (lvl >= 2) add("TENT")
                if (lvl >= 3) { add("CATAPULT"); add("AMMO") }
            }
            (hero.warMachines + fromSkill).distinct()
        } ?: emptyList()
        wmList.forEachIndexed { wi, wm ->
            val wmCreature = "war_" + wm.lowercase()
            val wc = content.creature(wmCreature) ?: return@forEachIndexed
            val wx = if (wi % 2 == 0) 0 else 1
            val wy = (FIELD_H - 2 - wi).coerceIn(0, FIELD_H - 1)
            stacks = stacks + BattleStack(
                id = 200 + wi, side = 0,
                creatureId = wmCreature, count = 1,
                x = wx, y = wy, hpLeft = wc.hp,
                shotsLeft = if (wm == "BALLISTA" || wm == "CATAPULT") 999 else 0
            )
        }
        val xpValue = { army: Army ->
            army.stacks.sumOf { st ->
                (content.creature(st.creatureId)?.let { it.tier * 20 } ?: 0) * st.count
            }
        }
        var b = BattleState(
            stacks = stacks,
            attackerHeroId = attackerHeroId,
            defenderHeroId = defenderHeroId,
            defenderTownId = townId,
            defenderPlayer = defenderPlayer,
            attackerPlayer = attackerPlayer,
            source = source,
            siege = siege,
            walls = if (siege) siegeWalls() else emptyList(),
            initialXp = listOf(xpValue(attackerArmy), xpValue(defenderArmy)),
            log = listOf(
                "⚔ ${state.player(attackerPlayer).name} greift ${if (defenderPlayer in state.players.indices) state.player(defenderPlayer).name else "Wächter"} an!" +
                    (if (siege) " 🏰 BELAGERUNG: Mauern halten!" else "") +
                    (if (wmList.isNotEmpty()) " ⚙ Kriegsmaschinen: ${wmList.joinToString()}" else "")
            )
        )
        b = beginRound(ctx, b)
        return b
    }

    private fun placeStacks(army: Army, side: Int, content: GameContent): List<BattleStack> {
        val alive = army.stacks.filter { it.count > 0 }.take(Army.MAX_STACKS)
        return alive.mapIndexed { i, s ->
            val hp = content.creature(s.creatureId)?.hp ?: 10
            val x = if (side == 0) if (i % 2 == 0) 0 else 1 else if (i % 2 == 0) FIELD_W - 1 else FIELD_W - 2
            val y = ((i + 0.5f) * FIELD_H / alive.size.coerceAtLeast(1)).toInt().coerceIn(0, FIELD_H - 1)
            val shots = content.creature(s.creatureId)?.shots ?: 0
            BattleStack(
                id = side * 100 + i,
                side = side,
                creatureId = s.creatureId,
                count = s.count,
                x = x, y = y,
                hpLeft = s.count * hp,
                shotsLeft = shots
            )
        }
    }

    // ------------------------------------------------------------
    //  Runden & Zugordnung
    // ------------------------------------------------------------

    private fun effectiveIni(b: BattleState, stack: BattleStack, content: GameContent): Int {
        val base = content.creature(stack.creatureId)?.initiative ?: 6
        return base + stack.buffs.filter { it.code == "INI" }.sumOf { it.value }
    }

    private fun buildQueue(b: BattleState, content: GameContent): List<Int> {
        // Kriegsmaschinen handeln nicht regulär – sie wirken nur in der Rundenphase
        val entries = b.stacks.filter { it.count > 0 && !it.creatureId.startsWith("war_") }.map { effectiveIni(b, it, content) to it.id }
        val list = entries.toMutableList<Pair<Int, Int>>()
        if (b.attackerHeroId != null) list.add(10 to HERO_TURN_ATTACKER)
        if (b.defenderHeroId != null) list.add(10 to HERO_TURN_DEFENDER)
        return list.sortedWith(
            compareByDescending<Pair<Int, Int>> { it.first }.thenBy { it.second }
        ).map { it.second }
    }

    private fun beginRound(ctx: Ctx, b: BattleState): BattleState {
        val poisoned = poisonTick(ctx, b)
        var battle = poisoned.copy(
            round = b.round,
            stacks = poisoned.stacks.filter { it.count > 0 }.map { st ->
                st.copy(
                    retaliated = false, waited = false, defending = false, moraleActed = false,
                    buffs = st.buffs.map { it.copy(rounds = it.rounds - 1) }.filter { it.rounds > 0 }
                )
            },
            castThisRound = listOf(false, false)
        )
        battle = warMachinePhase(ctx, battle)
        battle = battle.copy(queue = buildQueue(battle, ctx.content), actor = buildQueue(battle, ctx.content).firstOrNull())
        return advanceTurn(ctx, battle)
    }

    private fun warMachinePhase(ctx: Ctx, b: BattleState): BattleState {
        var out = b
        // Ballista: beschiesst staerksten feindlichen Stack
        b.stacks.filter { it.count > 0 && it.side >= 0 && it.creatureId == "war_ballista" }.forEach { wm ->
            val target = b.stacks.filter { it.count > 0 && it.side != wm.side }
                .maxByOrNull { it.count } ?: return@forEach
            val dmg = 10 + Random(ctx.state.seed * wm.id + b.round * 13).nextInt(15)
            val nv = applyDamage(target, dmg, ctx.content)
            out = out.copy(stacks = out.stacks.map { if (it.id == target.id) nv else it })
            out = log(out, "🏹 Ballista: $dmg Schaden auf " + stackName(target, ctx.content))
            if (nv.count <= 0) out = log(out, "💥 " + stackName(nv, ctx.content) + " vernichtet!")
        }
        // Erste-Hilfe-Zelt: heilt verwundetsten freundlichen Stack
        b.stacks.filter { it.count > 0 && it.side >= 0 && it.creatureId == "war_tent" }.forEach { wm ->
            val allies = b.stacks.filter { it.count > 0 && it.side == wm.side && it.id != wm.id }
            val weakest = allies.minByOrNull { it.hpLeft.toFloat() / (it.count * 10) } ?: return@forEach
            val c = ctx.content.creature(weakest.creatureId) ?: return@forEach
            val heal = 30 + Random(ctx.state.seed + b.round * 7).nextInt(30)
            val maxHp = weakest.count * c.hp
            val healedHp = min(maxHp, weakest.hpLeft + heal)
            if (healedHp > weakest.hpLeft) {
                val gained = healedHp - weakest.hpLeft
                out = out.copy(stacks = out.stacks.map { if (it.id == weakest.id) weakest.copy(hpLeft = healedHp) else it })
                out = log(out, "⛭ Zelt: +$gained TP auf " + stackName(weakest, ctx.content))
            }
        }
        // Katapult: Felsen-Schleuder – bei Belagerung gegen Mauern, sonst auf Feinde
        b.stacks.filter { it.count > 0 && it.side >= 0 && it.creatureId == "war_catapult" }.forEach { wm ->
            if (b.siege) {
                val seg = b.walls.indices.firstOrNull { b.walls[it] > 0 }
                if (seg != null) {
                    val segName = if (seg == 2) "Tor" else "Mauer ${seg + 1}"
                    val dmg = 120 + Random(ctx.state.seed * wm.id + b.round * 17).nextInt(80)
                    val newHp = (b.walls[seg] - dmg).coerceAtLeast(0)
                    out = out.copy(walls = out.walls.toMutableList().also { it[seg] = newHp })
                    out = log(
                        out,
                        if (newHp <= 0) "💥 Katapult: $segName ZERSTÖRT! ($dmg Schaden)"
                        else "🧱 Katapult: $segName $dmg Schaden ($newHp HP)"
                    )
                }
            } else {
                val target = b.stacks.filter { it.count > 0 && it.side != wm.side }.maxByOrNull { it.count } ?: return@forEach
                val dmg = 40 + Random(ctx.state.seed * wm.id + b.round * 17).nextInt(40)
                val nv = applyDamage(target, dmg, ctx.content)
                out = out.copy(stacks = out.stacks.map { if (it.id == target.id) nv else it })
                out = log(out, "🪨 Katapult: $dmg Schaden auf " + stackName(target, ctx.content))
                if (nv.count <= 0) out = log(out, "💥 " + stackName(nv, ctx.content) + " vernichtet!")
            }
        }
        // Munitionswagen: füllt die Schuss-Vorräte erschöpfter eigener Schützen auf
        b.stacks.filter { it.count > 0 && it.side >= 0 && it.creatureId == "war_ammo" }.forEach { wm ->
            val reloaded = b.stacks.filter {
                it.count > 0 && it.side == wm.side && it.id != wm.id &&
                    (ctx.content.creature(it.creatureId)?.shots ?: 0) > 0 && it.shotsLeft < 6
            }
            if (reloaded.isNotEmpty()) {
                out = out.copy(stacks = out.stacks.map { st ->
                    if (reloaded.any { it.id == st.id }) st.copy(shotsLeft = st.shotsLeft + 4) else st
                })
                out = log(out, "📦 Munitionswagen: +4 Schuss für ${reloaded.size} Schützen-Stack(s)")
            }
        }
        return out
    }

    /** Gift-Schaden (POISON-Buffs) zu Rundenbeginn – vor dem Dekrementieren der Buff-Dauer. */
    private fun poisonTick(ctx: Ctx, b: BattleState): BattleState {
        var out = b
        b.stacks.filter { it.count > 0 && it.buffs.any { it.code == "POISON" } }.forEach { st ->
            val dmg = st.buffs.filter { it.code == "POISON" }.sumOf { it.value }
            val nv = applyDamage(st, dmg, ctx.content)
            out = out.copy(stacks = out.stacks.map { if (it.id == st.id) nv else it })
            out = log(out, "☠ Gift: $dmg Schaden auf " + stackName(st, ctx.content))
            if (nv.count <= 0) out = log(out, "💀 " + stackName(nv, ctx.content) + " erliegt dem Gift!")
        }
        return out
    }

    private fun startNextRound(ctx: Ctx, b: BattleState): BattleState {
        val poisoned = poisonTick(ctx, b)
        var battle = poisoned.copy(
            round = b.round + 1,
            stacks = poisoned.stacks.filter { it.count > 0 }.map { st ->
                st.copy(
                    retaliated = false, waited = false, defending = false, moraleActed = false,
                    buffs = st.buffs.map { it.copy(rounds = it.rounds - 1) }.filter { it.rounds > 0 }
                )
            },
            castThisRound = listOf(false, false)
        )
        battle = bossSpecial(ctx, battle)
        battle = warMachinePhase(ctx, battle)
        battle = battle.copy(queue = buildQueue(battle, ctx.content), actor = buildQueue(battle, ctx.content).firstOrNull())
        battle = log(battle, "— Runde ${battle.round} —")
        return advanceTurn(ctx, battle)
    }

    /**
     * Boss-Battles (Tier 6): 1 Sonderaktion pro Runde –
     * Regeneration (immer), Schockwelle (jede 2. Runde), Kriegsruf (jede 3.).
     */
    private fun bossSpecial(ctx: Ctx, b: BattleState): BattleState {
        val boss = b.stacks.firstOrNull {
            it.count > 0 && (ctx.content.creature(it.creatureId)?.tier ?: 0) >= 6
        } ?: return b
        val c = ctx.content.creature(boss.creatureId)!!
        var out = b

        // Regeneration (immer): 6 % der Max-HP
        val maxHp = boss.count * c.hp
        if (boss.hpLeft < maxHp) {
            val regen = (maxHp * 6 / 100).coerceAtLeast(1)
            out = out.copy(stacks = out.stacks.map {
                if (it.id == boss.id) it.copy(hpLeft = min(maxHp, it.hpLeft + regen)) else it
            })
            out = log(out, "🔮 ${c.name} regeneriert $regen TP!")
        }
        // Schockwelle (jede 2. Runde): Flächenschaden an allen Gegnern
        if (b.round % 2 == 0) {
            val dmg = 6 * c.tier
            out.stacks.filter { it.count > 0 && it.side != boss.side }.forEach { victim ->
                val nv = applyDamage(victim, dmg, ctx.content)
                out = out.copy(stacks = out.stacks.map { if (it.id == victim.id) nv else it })
                out = if (nv.count <= 0)
                    log(out, "💥 Schockwelle vernichtet ${stackName(victim, ctx.content)}!")
                else
                    log(out, "💥 Schockwelle: $dmg Schaden an ${stackName(victim, ctx.content)} (${nv.count} verbleiben)")
            }
        }
        // Kriegsruf (jede 3. Runde): +2 Angriff für Verbündete
        if (b.round % 3 == 0) {
            val allies = out.stacks.filter { it.count > 0 && it.side == boss.side && it.id != boss.id }
            if (allies.isNotEmpty()) {
                out = out.copy(stacks = out.stacks.map { st ->
                    if (st.side == boss.side && st.id != boss.id && st.count > 0)
                        st.copy(buffs = st.buffs + Buff("ATK", 2, 3))
                    else st
                })
                out = log(out, "🐉 Kriegsruf: +2 Angriff für ${allies.size} Verbündete!")
            }
        }
        return out
    }

    /** Nächster Akteur; Moral-Ausfälle werden sofort übersprungen. */
    private fun advanceTurn(ctx: Ctx, battle: BattleState): BattleState {
        var b = battle
        while (b.actor != null && b.actor!! >= 0) {
            val stack = b.stacks.firstOrNull { it.id == b.actor }
            if (stack == null || stack.count <= 0) {
                b = nextInQueue(ctx, b)
                continue
            }
            val morale = stackMorale(ctx, b, stack)
            val rollSeed = ctx.state.seed * 131 + b.round * 17 + stack.id
            if (morale < 0 && Random(rollSeed).nextInt(100) < -morale * 5) {
                b = log(b, "😱 ${stackName(stack, ctx.content)} – gelähmt von schlechter Moral!")
                b = nextInQueue(ctx, b)
                continue
            }
            break
        }
        return b
    }

    /**
     * K3-06: effektive Moral eines Stacks (Held + Fraktion). Passiv
     * no_morale (Untote/Pilz-Scharen) neutralisiert Moral KOMPLETT –
     * weder Furcht-Lähmung noch Moral-Extrazüge.
     */
    private fun stackMorale(ctx: Ctx, battle: BattleState, stack: BattleStack): Int {
        val faction = ctx.content.faction(creatureFaction(stack, ctx.content))
        if (faction?.passives?.contains("no_morale") == true) return 0
        val heroId = if (stack.side == 0) battle.attackerHeroId else battle.defenderHeroId
        val hero = heroId?.let { ctx.state.hero(it) }
        return (hero?.let { HeroSystem.heroStats(it, ctx.content).morale } ?: 0) +
            (faction?.moraleBonus ?: 0)
    }

    private fun nextInQueue(ctx: Ctx, battle: BattleState): BattleState {
        val q = battle.queue.toMutableList()
        if (q.isNotEmpty()) q.removeAt(0)
        if (q.isEmpty()) return startNextRound(ctx, battle)
        return advanceTurn(ctx, battle.copy(queue = q, actor = q.first()))
    }

    // ------------------------------------------------------------
    //  Zielprüfung für die UI / KI
    // ------------------------------------------------------------

    fun stackName(stack: BattleStack, content: GameContent): String =
        content.creatureName(stack.creatureId)

    private fun creatureFaction(stack: BattleStack, content: GameContent): String =
        content.creature(stack.creatureId)?.factionId ?: "neutral"

    fun adjacent(a: BattleStack, b: BattleStack): Boolean =
        HexMath.distance(a.x, a.y, b.x, b.y) == 1

    fun stackAt(battle: BattleState, x: Int, y: Int): BattleStack? =
        battle.stacks.firstOrNull { it.count > 0 && it.x == x && it.y == y }

    fun enemyAdjacent(battle: BattleState, stack: BattleStack): Boolean =
        battle.stacks.any { it.count > 0 && it.side != stack.side && adjacent(it, stack) }

    /** Nahkampf-Ziele: in dieser Aktion erreichbar (inkl. Mauersegmente beim Angreifer). */
    fun meleeTargets(battle: BattleState, content: GameContent, stackId: Int): List<Int> {
        val stack = battle.stacks.firstOrNull { it.id == stackId && it.count > 0 } ?: return emptyList()
        val speed = content.creature(stack.creatureId)?.speed ?: 4
        val flying = content.creature(stack.creatureId)?.traits?.contains("flying") == true
        val targets = battle.stacks.filter { it.count > 0 && it.side != stack.side }
            .filter { reachableAdjacentHex(battle, stack, it, speed, flying) != null }
            .map { it.id }.toMutableList()
        // Angreifer können Mauern/Tor angreifen
        if (stack.side == 0 && battle.siege) {
            for (seg in 0..4) {
                if (wallAlive(battle, seg)) {
                    val reachable = wallHexesOfSegment(seg).any { hy ->
                        reachableAdjacentToHex(battle, stack, WALL_X, hy, speed, flying)
                    }
                    if (reachable) targets.add(WALL_ID_BASE - seg)
                }
            }
        }
        return targets
    }

    /** Fernkampf-Ziele (Schütze mit Munition, Mauern zuschießbar). */
    fun rangedTargets(battle: BattleState, content: GameContent, stackId: Int): List<Int> {
        val stack = battle.stacks.firstOrNull { it.id == stackId && it.count > 0 } ?: return emptyList()
        if (stack.shotsLeft <= 0) return emptyList()
        if (enemyAdjacent(battle, stack)) return emptyList()
        val targets = battle.stacks.filter { it.count > 0 && it.side != stack.side }.map { it.id }.toMutableList()
        if (stack.side == 0 && battle.siege) {
            for (seg in 0..4) {
                if (wallAlive(battle, seg)) targets.add(WALL_ID_BASE - seg)
            }
        }
        return targets
    }

    /**
     * K1-17 – Schadensvorschau für stackId → targetId: min/max Schaden und
     * Verluste wie ein realer Angriff (gleiche Mathematik via damageForRoll,
     * Würfel an den Extremen, ohne Glück/Moral). Vergeltung nur im Nahkampf
     * und wenn noch nicht verbraucht (Opfer überlebt vorausgesetzt).
     * Liefert null, wenn stack/target/Seiten/Zug unzulässig sind.
     */
    fun damagePreview(
        state: GameState,
        content: GameContent,
        stackId: Int,
        targetId: Int
    ): DamagePreview? {
        val battle = state.battle ?: return null
        if (battle.finished || battle.actor != stackId) return null
        val stack = battle.stacks.firstOrNull { it.id == stackId && it.count > 0 } ?: return null
        val target = battle.stacks.firstOrNull { it.id == targetId && it.count > 0 } ?: return null
        if (stack.side == target.side) return null
        val ctx = Ctx(state, content)
        val atkStats = heroStatsForSide(ctx, battle, stack.side)
        val defStats = heroStatsForSide(ctx, battle, target.side)

        val c = content.creature(stack.creatureId) ?: return null
        val ranged = c.shots > 0 && stack.shotsLeft > 0 && !enemyAdjacent(battle, stack)
        val dist = HexMath.distance(stack.x, stack.y, target.x, target.y)

        fun bounds(a: BattleStack, aStats: HeroSystem.HeroStats, v: BattleStack, vStats: HeroSystem.HeroStats, rangedFlag: Boolean): Pair<Int, Int> {
            val ac = content.creature(a.creatureId) ?: return 1 to 1
            val lo = damageForRoll(content, a, aStats, v, vStats, ac.damageMin.toDouble(), rangedFlag, lucky = false)
                .toInt().coerceAtLeast(1)
            val hi = damageForRoll(content, a, aStats, v, vStats, ac.damageMax.toDouble(), rangedFlag, lucky = false)
                .toInt().coerceAtLeast(1)
            return lo to hi
        }

        val (dmgMin, dmgMax) = bounds(stack, atkStats, target, defStats, ranged)
        fun killsAfter(dmg: Int): Int = target.count - applyDamage(target, dmg, content).count
        // Vergeltung laeuft in stackAttack mit dem Stack NACH dem Angriffsschaden:
        // Angriffswuerfel groesser -> weniger Vergelter -> schwacher Gegenschlag.
        // Fenster daher ueber alle Angriffsschadenswerte d in [dmgMin, dmgMax]
        // mit ueberlebendem Ziel (Faehigkeits-Sondertreffer bleiben draussen).
        val retPossible = !ranged && applyDamage(target, dmgMin, content).count > 0 &&
            !target.retaliated &&
            content.creature(target.creatureId)?.traits?.contains("no_retaliation") != true
        var retMin = 0
        var retMax = 0
        if (retPossible) {
            val tc = content.creature(target.creatureId)!!
            var lo = Int.MAX_VALUE
            var hi = 0
            for (d in dmgMin..dmgMax) {
                val after = applyDamage(target, d, content)
                if (after.count <= 0) continue
                val a = damageForRoll(content, after, defStats, stack, atkStats, tc.damageMin.toDouble(), ranged = false, lucky = false).toInt().coerceAtLeast(1)
                val b2 = damageForRoll(content, after, defStats, stack, atkStats, tc.damageMax.toDouble(), ranged = false, lucky = false).toInt().coerceAtLeast(1)
                lo = minOf(lo, a)
                hi = maxOf(hi, b2)
            }
            if (hi > 0) { retMin = lo; retMax = hi }
        }
        return DamagePreview(
            dmgMin = dmgMin, dmgMax = dmgMax,
            killsMin = killsAfter(dmgMin), killsMax = killsAfter(dmgMax),
            ranged = ranged,
            meleePenalty = !ranged && c.shots > 0 && !c.traits.contains("no_melee_penalty"),
            distancePenalty = ranged && dist > RANGED_FULL_RANGE,
            retMin = retMin, retMax = retMax, retPossible = retPossible
        )
    }

    /** Erreichbarkeit eines freien Nachbarfeldes von (hx, hy). */
    private fun reachableAdjacentToHex(
        battle: BattleState, stack: BattleStack, hx: Int, hy: Int, speed: Int, flying: Boolean
    ): Boolean {
        val occupied = battle.stacks.filter { it.count > 0 && it.id != stack.id }
            .map { it.x to it.y }.toSet()
        val adj = HexMath.neighbors(hx, hy)
            .filter { (x, y) -> x in 0 until FIELD_W && y in 0 until FIELD_H && (x to y) !in occupied }
        if (adj.isEmpty()) return false
        if (flying) return HexMath.distance(stack.x, stack.y, hx, hy) <= speed + 1
        // BFS ohne besetzte Hexes und lebende Mauern
        val dist = HashMap<Pair<Int, Int>, Int>()
        dist[stack.x to stack.y] = 0
        val queue = ArrayDeque<Pair<Int, Int>>()
        queue.add(stack.x to stack.y)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val d = dist[cur] ?: continue
            if (d >= speed) continue
            for ((nx, ny) in HexMath.neighbors(cur.first, cur.second)) {
                if (nx !in 0 until FIELD_W || ny !in 0 until FIELD_H) continue
                val p = nx to ny
                if (p in occupied) continue
                if (isWallHexBlocked(battle, nx, ny, stack.side)) continue
                if (d + 1 < (dist[p] ?: Int.MAX_VALUE)) {
                    dist[p] = d + 1
                    queue.add(p)
                }
            }
        }
        return adj.any { (dist[it] ?: Int.MAX_VALUE) <= speed }
    }

    private fun reachableAdjacentHex(
        battle: BattleState, stack: BattleStack, target: BattleStack, speed: Int, flying: Boolean
    ): Pair<Int, Int>? {
        val occupied = battle.stacks.filter { it.count > 0 && it.id != stack.id }
            .map { it.x to it.y }.toSet()
        val targetAdj = HexMath.neighbors(target.x, target.y)
            .filter { (x, y) -> x in 0 until FIELD_W && y in 0 until FIELD_H && (x to y) !in occupied }
        if (targetAdj.isEmpty()) return null
        if (flying) {
            return if (HexMath.distance(stack.x, stack.y, target.x, target.y) <= speed + 1)
                targetAdj.minByOrNull { HexMath.distance(stack.x, stack.y, it.first, it.second) }
            else null
        }
        val dist = HashMap<Pair<Int, Int>, Int>()
        dist[stack.x to stack.y] = 0
        val queue = ArrayDeque<Pair<Int, Int>>()
        queue.add(stack.x to stack.y)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val d = dist[cur] ?: continue
            if (d >= speed) continue
            for ((nx, ny) in HexMath.neighbors(cur.first, cur.second)) {
                if (nx !in 0 until FIELD_W || ny !in 0 until FIELD_H) continue
                val p = nx to ny
                if (p in occupied) continue
                if (isWallHexBlocked(battle, nx, ny, stack.side)) continue
                if (d + 1 < (dist[p] ?: Int.MAX_VALUE)) {
                    dist[p] = d + 1
                    queue.add(p)
                }
            }
        }
        return targetAdj.filter { (dist[it] ?: Int.MAX_VALUE) <= speed }
            .minByOrNull { HexMath.distance(stack.x, stack.y, it.first, it.second) }
    }

    // ------------------------------------------------------------
    //  Angriff
    // ------------------------------------------------------------

    /** Angriff auf ein Mauer-/Tor-Segment (Nahkampf mit Anlauf, Fernkampf). */
    private fun attackWall(state: GameState, content: GameContent, stackId: Int, targetId: Int): GameState {
        val battle = state.battle ?: return state
        if (battle.finished || battle.actor != stackId || !battle.siege) return state
        val segment = -targetId - 10
        if (segment < 0 || segment > 4) return state
        if (!wallAlive(battle, segment)) return state
        val stack = battle.stacks.firstOrNull { it.id == stackId && it.count > 0 } ?: return state
        if (stack.side != 0) return state
        val ctx = Ctx(state, content)
        val rng = Random(state.seed * 1_000_003 + state.rngCalls)

        val isShooter = (content.creature(stack.creatureId)?.shots ?: 0) > 0
        val ranged = isShooter && stack.shotsLeft > 0 && !enemyAdjacent(battle, stack)

        var stacks = battle.stacks.toList()
        if (ranged) {
            stacks = stacks.map { if (it.id == stackId) it.copy(shotsLeft = it.shotsLeft - 1) else it }
        } else {
            // Anlauf: freies Feld neben einem Hex des Segments suchen
            val speed = content.creature(stack.creatureId)?.speed ?: 4
            val flying = content.creature(stack.creatureId)?.traits?.contains("flying") == true
            val occupied = stacks.filter { it.count > 0 && it.id != stackId }.map { it.x to it.y }.toSet()
            val candidates = wallHexesOfSegment(segment).flatMap { hy ->
                HexMath.neighbors(WALL_X, hy).map { it.first to it.second }
            }.filter { (x, y) ->
                x in 0 until FIELD_W && y in 0 until FIELD_H && (x to y) !in occupied
            }
            if (candidates.isNotEmpty() && !flying) {
                val dist = HashMap<Pair<Int, Int>, Int>()
                dist[stack.x to stack.y] = 0
                val queue = ArrayDeque<Pair<Int, Int>>()
                queue.add(stack.x to stack.y)
                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    val d = dist[cur] ?: continue
                    if (d >= speed) continue
                    for ((nx, ny) in HexMath.neighbors(cur.first, cur.second)) {
                        if (nx !in 0 until FIELD_W || ny !in 0 until FIELD_H) continue
                        val p = nx to ny
                        if (p in occupied) continue
                        if (isWallHexBlocked(battle, nx, ny, stack.side)) continue
                        if (d + 1 < (dist[p] ?: Int.MAX_VALUE)) {
                            dist[p] = d + 1
                            queue.add(p)
                        }
                    }
                }
                val reachable = candidates.filter { (dist[it] ?: Int.MAX_VALUE) <= speed }
                val hex = reachable.minByOrNull { HexMath.distance(stack.x, stack.y, it.first, it.second) }
                    ?: candidates.minByOrNull { HexMath.distance(stack.x, stack.y, it.first, it.second) }
                if (hex == null) return state
                stacks = stacks.map { if (it.id == stackId) it.copy(x = hex.first, y = hex.second) else it }
            } else if (candidates.isNotEmpty() && flying) {
                val hex = candidates.minByOrNull { HexMath.distance(stack.x, stack.y, it.first, it.second) }!!
                stacks = stacks.map { if (it.id == stackId) it.copy(x = hex.first, y = hex.second) else it }
            }
        }

        // Schaden gegen Mauer: Mauer-Verteidigung 25, keine Moral/Glück
        val attacker = stacks.first { it.id == stackId }
        val c = content.creature(attacker.creatureId)
        val atkStats = heroStatsForSide(ctx, battle, stack.side)
        val roll1 = rng.nextInt(c?.damageMin ?: 1, (c?.damageMax ?: 2) + 1)
        val roll2 = rng.nextInt(c?.damageMin ?: 1, (c?.damageMax ?: 2) + 1)
        val atk = (c?.attack ?: 1) + atkStats.attack
        val diff = (atk - WALL_DEFENSE).coerceAtMost(30)
        val mult = if (diff >= 0) 1 + 0.05 * diff else 1.0 / (1 + 0.05 * (-diff))
        var dmg = ((roll1 + roll2) / 2.0) * attacker.count * (1 + atkStats.dmgPct / 100.0) * mult
        if (ranged) dmg *= 0.5   // Fernkampf gegen Stein halbiert
        val damage = dmg.toInt().coerceAtLeast(1)

        val oldHp = battle.walls[segment]
        val newHp = (oldHp - damage).coerceAtLeast(0)
        val newWalls = battle.walls.toMutableList().also { it[segment] = newHp }
        val segName = if (segment == 2) "Tor" else "Mauer ${segment + 1}"
        var b = battle.copy(stacks = stacks, walls = newWalls)
        b = log(
            b,
            if (newHp <= 0) "💥 $segName ZERSTÖRT! ($damage Schaden)"
            else "🧱 $segName: $damage Schaden (${newHp} HP)"
        )

        b = nextInQueue(ctx, b)
        b = checkEnd(b)
        return state.copy(battle = b, rngCalls = state.rngCalls + 1)
    }

    // ------------------------------------------------------------
    //  Flucht
    // ------------------------------------------------------------

    /** Angreifer-Held flieht: Schlacht endet, Held überlebt (Rumpfarmee). */
    fun attackerFlee(state: GameState, content: GameContent): GameState {
        val battle = state.battle ?: return state
        if (battle.finished) return state
        var b = battle.copy(finished = true, winner = 1, fled = true, actor = null)
        b = log(b, "🏃 Der Angreifer flieht!")
        return state.copy(battle = b)
    }

    /**
     * K1-14 – Lösegeld der aktuellen Angreifer-Armee: doppelter Gold-Anschaffungs-
     * wert der überlebenden Stacks, mindestens 500 Gold. 0 bei beendeter Schlacht.
     */
    fun capitulationCost(battle: BattleState, content: GameContent): Int {
        if (battle.finished) return 0
        val armyValue = battle.stacks
            .filter { it.side == 0 && it.count > 0 && !it.creatureId.startsWith("war_") }
            .sumOf { st ->
                (content.creature(st.creatureId)?.cost?.get(Resource.GOLD) ?: 0) * st.count
            }
        return (armyValue * 2).coerceAtLeast(500)
    }

    /**
     * K1-14 – Kapitulation: Der Angreifer zahlt das Lösegeld (Gold des Spieler-
     * kontos) und behält seine Armee KOMPLETT (im Gegensatz zur Flucht mit Rumpf-
     * armee); die Schlacht geht an den Verteidiger. Ohne ausreichend Gold
     * unverändert.
     */
    fun attackerCapitulate(state: GameState, content: GameContent): GameState {
        val battle = state.battle ?: return state
        if (battle.finished) return state
        val cost = capitulationCost(battle, content)
        val player = state.player(battle.attackerPlayer)
        val gold = player.resources[Resource.GOLD] ?: 0
        if (gold < cost) return state
        var s = state.copy(
            battle = battle.copy(
                finished = true, winner = 1, capitulated = true, actor = null
            ),
            players = state.players.map {
                if (it.id == player.id) it.copy(
                    resources = it.resources + (Resource.GOLD to (gold - cost))
                ) else it
            }
        )
        s = s.copy(battle = s.battle?.let { log(it, "🤝 Kapitulation! Lösegold: $cost Gold – die Armee zieht sich unversehrt zurück.") })
        return s
    }

    fun stackAttack(state: GameState, content: GameContent, stackId: Int, targetId: Int): GameState {
        // Mauersegmente als Ziel (Ids -10..-14)
        if (targetId <= WALL_ID_BASE) return attackWall(state, content, stackId, targetId)
        val battle = state.battle ?: return state
        if (battle.finished || battle.actor != stackId) return state
        val stack = battle.stacks.firstOrNull { it.id == stackId && it.count > 0 } ?: return state
        val target = battle.stacks.firstOrNull { it.id == targetId && it.count > 0 } ?: return state
        if (stack.side == target.side) return state
        val ctx = Ctx(state, content)
        val rng = Random(state.seed * 1_000_003 + state.rngCalls)

        val isShooter = (content.creature(stack.creatureId)?.shots ?: 0) > 0
        val ranged = isShooter && stack.shotsLeft > 0 && !enemyAdjacent(battle, stack)

        var stacks = battle.stampsMutable()
        if (ranged) {
            stacks = stacks.map { if (it.id == stackId) it.copy(shotsLeft = it.shotsLeft - 1) else it }
        } else {
            val speed = content.creature(stack.creatureId)?.speed ?: 4
            val flying = content.creature(stack.creatureId)?.traits?.contains("flying") == true
            val hex = reachableAdjacentHex(battle, stack, target, speed, flying) ?: return state
            stacks = stacks.map { if (it.id == stackId) it.copy(x = hex.first, y = hex.second) else it }
        }
        var b = battle.copy(stacks = stacks)
        val logLines = mutableListOf<String>()

        val attacker = b.stacks.first { it.id == stackId }
        var victim = b.stacks.first { it.id == targetId }
        val atkStats = heroStatsForSide(ctx, battle, stack.side)
        val defStats = heroStatsForSide(ctx, battle, target.side)

        val luck = atkStats.luck + (content.faction(creatureFaction(attacker, content))?.luckBonus ?: 0)
        val lucky = rng.nextInt(100) < luck * 5

        val dmg = computeDamage(content, attacker, atkStats, victim, defStats, rng, ranged, lucky)
        logLines += "🗡 ${stackName(attacker, content)}×${attacker.count} → ${stackName(victim, content)}: $dmg Schaden" +
            (if (lucky) " 🍀" else "") + (if (ranged) " 🏹" else "")

        victim = applyDamage(victim, dmg, content)
        b = b.copy(stacks = b.stampsMutable().map { if (it.id == targetId) victim else it })
        if (victim.count <= 0) logLines += "💀 ${stackName(victim, content)} vernichtet!"

        // Elementar-Schlaege: 25% Chance auf Bonustreffer (Blitz/Feuer)
        val strikeTrait = (content.creature(attacker.creatureId)?.traits ?: emptyList()).firstOrNull {
            it == "lightning_strike" || it == "fire_strike"
        }
        if (victim.count > 0 && strikeTrait != null && rng.nextInt(100) < 25) {
            val extra = (dmg * 0.4).toInt().coerceAtLeast(1)
            val eVictim = applyDamage(victim, extra, content)
            b = b.copy(stacks = b.stampsMutable().map { if (it.id == targetId) eVictim else it })
            logLines += (if (strikeTrait == "lightning_strike") "⚡ Blitzschlag: +" else "🔥 Feuerschlag: +") + extra + " Schaden!"
            if (eVictim.count <= 0) logLines += "💀 ${stackName(victim, content)} vernichtet!"
        }

        // Kreaturen-Fähigkeiten nach Angriff (K1-06)
        val atkAbilities = content.creature(attacker.creatureId)?.abilities ?: emptyList()
        if (atkAbilities.contains("stun_target") && victim.count > 0 && rng.nextInt(100) < 30) {
            victim = victim.copy(waited = true)
            b = b.copy(
                stacks = b.stacks.map { if (it.id == targetId) victim else it },
                queue = b.queue.filter { it != targetId }   // betäubt: Zug diese Runde entfällt
            )
            logLines += "🌟 " + stackName(victim, content) + " ist betäubt und verliert den Zug!"
        }
        if (atkAbilities.contains("poison_dot") && victim.count > 0 && rng.nextInt(100) < 40) {
            victim = victim.copy(buffs = victim.buffs + Buff("POISON", 3, 3))
            b = b.copy(stacks = b.stacks.map { if (it.id == targetId) victim else it })
            logLines += "☠ " + stackName(victim, content) + " ist vergiftet!"
        }
        if (atkAbilities.contains("breaks_shields") && victim.count > 0 &&
            victim.buffs.any { it.code == "DEF" && it.value > 0 }
        ) {
            victim = victim.copy(buffs = victim.buffs.filter { !(it.code == "DEF" && it.value > 0) })
            b = b.copy(stacks = b.stacks.map { if (it.id == targetId) victim else it })
            logLines += "🔨 Schildbrecher: Schutz-Buffs von " + stackName(victim, content) + " zerschmettert!"
        }
        if (atkAbilities.contains("heal_self") && attacker.count > 0) {
            val maxHp = attacker.count * (content.creature(attacker.creatureId)?.hp ?: 10)
            val healed = attacker.copy(hpLeft = min(maxHp, attacker.hpLeft + (maxHp / 10).coerceAtLeast(1)))
            if (healed.hpLeft > attacker.hpLeft) {
                b = b.copy(stacks = b.stacks.map { if (it.id == stackId) healed else it })
                logLines += "✚ " + stackName(attacker, content) + " heilt sich (+" + (healed.hpLeft - attacker.hpLeft) + " TP)"
            }
        }

        // Vergeltung (nur Nahkampf)
        if (!ranged && victim.count > 0 && !victim.retaliated &&
            content.creature(victim.creatureId)?.traits?.contains("no_retaliation") != true
        ) {
            val retDmg = computeDamage(content, victim, defStats, attacker, atkStats, rng, ranged = false, lucky = false)
            logLines += "↩ Vergeltung von ${stackName(victim, content)}: $retDmg Schaden"
            val newAttacker = applyDamage(attacker, retDmg, content)
            b = b.copy(
                stacks = b.stampsMutable().map {
                    when (it.id) {
                        targetId -> it.copy(retaliated = true)
                        stackId -> newAttacker
                        else -> it
                    }
                }
            )
            if (newAttacker.count <= 0) logLines += "💀 ${stackName(attacker, content)} vernichtet!"
        }

        b = logAll(b, logLines)

        // Moral-Extrazug? (K3-06: no_morale-Fraktionen nie)
        val attackerAfter = b.stacks.firstOrNull { it.id == stackId }
        val morale = stackMorale(ctx, b, attacker)
        if (attackerAfter != null && attackerAfter.count > 0 && !attackerAfter.moraleActed &&
            morale > 0 && rng.nextInt(100) < morale * 5
        ) {
            b = log(b, "🎺 Moral! ${stackName(attackerAfter, content)} handelt sofort noch einmal.")
            b = b.copy(stacks = b.stampsMutable().map { if (it.id == stackId) it.copy(moraleActed = true) else it })
            // Akteur bleibt dieser Stack
        } else {
            b = nextInQueue(ctx, b)
        }

        b = checkEnd(b)
        return state.copy(battle = b, rngCalls = state.rngCalls + 1)
    }

    private fun BattleState.stampsMutable(): List<BattleStack> = this.stacks.toList()

    private fun computeDamage(
        content: GameContent,
        attacker: BattleStack,
        atkStats: HeroSystem.HeroStats,
        victim: BattleStack,
        defStats: HeroSystem.HeroStats,
        rng: Random,
        ranged: Boolean,
        lucky: Boolean
    ): Int {
        val c = content.creature(attacker.creatureId) ?: return 1
        val roll1 = rng.nextInt(c.damageMin, c.damageMax + 1)
        val roll2 = rng.nextInt(c.damageMin, c.damageMax + 1)
        return damageForRoll(content, attacker, atkStats, victim, defStats, (roll1 + roll2) / 2.0, ranged, lucky)
            .toInt().coerceAtLeast(1)
    }

    /**
     * Deterministischer Schadenskern – computeDamage würfelt nur den Roll-Durch-
     * schnitt, die Vorschau (K1-17) setzt ihn auf damageMin/damageMax. Haelt beide
     * per Konstruktion identisch (gleiche Multiplikatoren, gleiche Reihenfolge).
     *
     * K1-07 Schuss-System (gilt auch für die Vergeltung, sie läuft hier):
     * - Nahkampf-Malus: Schützen (shots > 0) ohne Trait no_melee_penalty
     *   schlagen im Nahkampf nur zur Hälfte zu.
     * - Distanzmalus: Fernkampf über RANGED_FULL_RANGE Hexes halbiert.
     * Kriegsmaschinen feuern außerhalb (warMachinePhase, eigener Code),
     * Mauerangriffe laufen über attackWall – beide ohne Mali.
     */
    private fun damageForRoll(
        content: GameContent,
        attacker: BattleStack,
        atkStats: HeroSystem.HeroStats,
        victim: BattleStack,
        defStats: HeroSystem.HeroStats,
        roll: Double,
        ranged: Boolean,
        lucky: Boolean
    ): Double {
        val c = content.creature(attacker.creatureId) ?: return 1.0
        val vc = content.creature(victim.creatureId)   // Verteidigung des OPFERS zählt!
        val atk = c.attack + atkStats.attack + attacker.buffs.filter { it.code == "ATK" }.sumOf { it.value }
        var def = (vc?.defense ?: 0) + defStats.defense + victim.buffs.filter { it.code == "DEF" }.sumOf { it.value }
        if (victim.defending) def = (def * 1.3f).toInt()

        val diff = atk - def
        // Magie-Schlag ignoriert die Verteidigung (Arkane-Flavor)
        val mult = if (c.traits.contains("magic_strike")) 1.0
            else if (diff >= 0) 1 + 0.05 * min(diff, 30) else 1.0 / (1 + 0.05 * min(-diff, 30))

        var dmg = roll * attacker.count
        dmg *= (1 + atkStats.dmgPct / 100.0) * mult
        if (lucky) dmg *= 2.0
        if (defStats.dmgReduce > 0) dmg *= (1.0 - defStats.dmgReduce / 100.0)
        // K3-06 Fraktions-Passivboni: Schadensmeister (feste +15%)
        val faction = content.faction(c.factionId)
        if (ranged) {
            if (faction?.passives?.contains("ranged_master") == true) dmg *= 1.15
            if (HexMath.distance(attacker.x, attacker.y, victim.x, victim.y) > RANGED_FULL_RANGE) dmg *= 0.5
        } else {
            if (faction?.passives?.contains("melee_master") == true) dmg *= 1.15
            else if (c.shots > 0 && !c.traits.contains("no_melee_penalty")) {
                dmg *= 0.5
            }
        }
        return dmg
    }

    private fun applyDamage(victim: BattleStack, dmg: Int, content: GameContent): BattleStack {
        val hp = content.creature(victim.creatureId)?.hp ?: 10
        val hpLeft = victim.hpLeft - dmg
        val count = if (hpLeft <= 0) 0 else ceil(hpLeft.toDouble() / hp).toInt().coerceAtMost(victim.count)
        return victim.copy(hpLeft = hpLeft.coerceAtLeast(0), count = count)
    }

    // ------------------------------------------------------------
    //  Warten / Verteidigen
    // ------------------------------------------------------------

    fun stackWait(state: GameState, content: GameContent, stackId: Int): GameState {
        val battle = state.battle ?: return state
        if (battle.finished || battle.actor != stackId) return state
        val stack = battle.stacks.firstOrNull { it.id == stackId } ?: return state
        if (stack.waited) return state
        val ctx = Ctx(state, content)
        val q = battle.queue.toMutableList()
        q.remove(stackId)
        q.add(stackId)
        var b = battle.copy(
            queue = q,
            stacks = battle.stacks.map { if (it.id == stackId) it.copy(waited = true) else it },
            log = battle.log + "⏳ ${stackName(stack, content)} wartet."
        )
        b = nextInQueue(ctx, b)
        b = checkEnd(b)
        return state.copy(battle = b)
    }

    fun stackDefend(state: GameState, content: GameContent, stackId: Int): GameState {
        val battle = state.battle ?: return state
        if (battle.finished || battle.actor != stackId) return state
        val ctx = Ctx(state, content)
        var b = battle.copy(
            stacks = battle.stacks.map { if (it.id == stackId) it.copy(defending = true) else it },
            log = battle.log + "🛡 ${content.creatureName(battle.stacks.first { it.id == stackId }.creatureId)} verteidigt."
        )
        b = nextInQueue(ctx, b)
        b = checkEnd(b)
        return state.copy(battle = b)
    }

    // ------------------------------------------------------------
    //  Heldenzauber
    // ------------------------------------------------------------

    fun castableSpells(state: GameState, content: GameContent, side: Int): List<SpellDef> {
        val battle = state.battle ?: return emptyList()
        if (battle.finished) return emptyList()
        val heroId = if (side == 0) battle.attackerHeroId else battle.defenderHeroId
        val hero = heroId?.let { state.hero(it) } ?: return emptyList()
        if (battle.castThisRound.getOrNull(side) == true) return emptyList()
        return hero.spells.mapNotNull { content.spell(it) }.filter { hero.mana >= it.manaCost }
    }

    fun heroCast(state: GameState, content: GameContent, side: Int, spellId: String, targetStackId: Int): GameState {
        val battle = state.battle ?: return state
        if (battle.finished) return state
        val spell = content.spell(spellId) ?: return state
        val heroId = if (side == 0) battle.attackerHeroId else battle.defenderHeroId
        val hero = heroId?.let { state.hero(it) } ?: return state
        if (hero.mana < spell.manaCost) return state
        val target = battle.stacks.firstOrNull { it.id == targetStackId && it.count > 0 } ?: return state
        val ctx = Ctx(state, content)
        val stats = HeroSystem.heroStats(hero, content)
        val rng = Random(state.seed * 31 + state.rngCalls)

        val wrongSide = if (spell.target == "ALLY") target.side != side else target.side == side
        if (wrongSide) return state

        var heroes = state.heroes
        var b = battle
        var msg = ""

        when (spell.effect) {
            "DAMAGE" -> {
                // K3-06 spellward: Zauberwiderstand der Opfer-Fraktion (-25%),
                // bei AoE pro Opfer geprueft
                val baseDmg = spell.value + spell.perPower * stats.power
                fun dmgFor(victim: BattleStack): Int {
                    val ward = content.faction(
                        content.creature(victim.creatureId)?.factionId ?: "neutral"
                    )?.passives?.contains("spellward") == true
                    return if (ward) (baseDmg * 0.75).toInt().coerceAtLeast(1) else baseDmg
                }
                if (spell.aoe) {
                    b.stacks.filter { it.count > 0 && it.side != side }.forEach { victim ->
                        val nv = applyDamage(victim, dmgFor(victim), content)
                        b = b.copy(stacks = b.stacks.map { if (it.id == victim.id) nv else it })
                    }
                    msg = "✨ ${hero.name}: ${spell.name} (AoE) → $baseDmg Schaden auf ALLE feindlichen Stacks!"
                } else {
                    val dmg = dmgFor(target)
                    val newTarget = applyDamage(target, dmg, content)
                    b = b.copy(stacks = b.stacks.map { if (it.id == targetStackId) newTarget else it })
                    msg = "✨ ${hero.name}: ${spell.name} → ${dmg} Schaden auf ${stackName(target, content)}"
                    if (content.faction(content.creature(target.creatureId)?.factionId ?: "neutral")
                            ?.passives?.contains("spellward") == true) msg += " (🛡 resistiert)"
                    if (newTarget.count <= 0) msg += " – vernichtet!"
                }
            }
            "HEAL" -> {
                val c = content.creature(target.creatureId) ?: return state
                val healed = spell.value + spell.perPower * stats.power
                val newHp = (target.hpLeft + healed).coerceAtMost(target.count * c.hp)
                b = b.copy(stacks = b.stacks.map {
                    if (it.id == targetStackId) it.copy(hpLeft = newHp) else it
                })
                msg = "✨ ${hero.name} heilt ${stackName(target, content)} um $healed TP"
            }
            "BUFF", "DEBUFF" -> {
                val code = when (spell.statCode) { "ATK" -> "ATK"; "DEF" -> "DEF"; else -> "INI" }
                if (spell.mass) {
                    val targetSide = if (spell.target == "ALLY") side else (1 - side)
                    b.stacks.filter { it.count > 0 && it.side == targetSide }.forEach { st ->
                        b = b.copy(stacks = b.stacks.map {
                            if (it.id == st.id) it.copy(buffs = it.buffs + Buff(code, spell.value, spell.duration + 1)) else it
                        })
                    }
                } else {
                    b = b.copy(stacks = b.stacks.map {
                        if (it.id == targetStackId)
                            it.copy(buffs = it.buffs + Buff(code, spell.value, spell.duration + 1))
                        else it
                    })
                }
                msg = "✨ ${hero.name}: ${spell.name} auf ${stackName(target, content)} (${spell.value > 0}${""} $code, ${spell.duration} Rd.)"
            }
        }

        heroes = heroes.map { if (it.id == hero.id) it.copy(mana = it.mana - spell.manaCost) else it }
        b = log(b, msg)
        b = b.copy(castThisRound = b.castThisRound.mapIndexed { i, v -> if (i == side) true else v })

        val expectedActor = if (side == 0) HERO_TURN_ATTACKER else HERO_TURN_DEFENDER
        if (b.actor == expectedActor) b = nextInQueue(ctx, b)
        b = checkEnd(b)
        // Dynastie: Tränen-Punkt für erfolgreich gewirkten Zauber
        var newDyn = state.dynasty
        if (newDyn != null && newDyn.appliesToPlayer == hero.owner) {
            newDyn = DynastySystem.onSpellCast(newDyn)
        }
        return state.copy(heroes = heroes, battle = b, dynasty = newDyn, rngCalls = state.rngCalls + 1)
    }

    fun heroSkipCast(state: GameState, content: GameContent, side: Int): GameState {
        val battle = state.battle ?: return state
        val ctx = Ctx(state, content)
        val expectedActor = if (side == 0) HERO_TURN_ATTACKER else HERO_TURN_DEFENDER
        if (battle.actor != expectedActor) return state
        var b = nextInQueue(ctx, battle)
        b = checkEnd(b)
        return state.copy(battle = b)
    }

    // ------------------------------------------------------------
    //  Ende & Autorechner
    // ------------------------------------------------------------

    private fun checkEnd(b: BattleState): BattleState {
        if (b.finished) return b
        val alive0 = b.stacks.any { it.count > 0 && it.side == 0 && !it.creatureId.startsWith("war_") }
        val alive1 = b.stacks.any { it.count > 0 && it.side == 1 && !it.creatureId.startsWith("war_") }
        if (alive0 && alive1) return b
        val winner = if (alive0) 0 else 1
        var b2 = b.copy(finished = true, winner = winner, actor = null)
        b2 = log(b2, "🏁 ${if (winner == 0) "Angreifer" else "Verteidiger"} siegt!")
        return b2
    }

    /**
     * Autorechner (Attrition-Modell): vergleicht die effektive Kampfkraft
     * beider Seiten (Armee + Held + Boss-Bonus, ±8 % Varianz) und setzt
     * Verluste proportional zum Stärkeverhältnis. Fair, schnell, ohne
     * First-Strike-/Snowball-Bias.
     */
    fun autoResolve(state: GameState, content: GameContent): GameState {
        val battle = state.battle ?: return state
        if (battle.finished) return state
        val rng = Random(state.seed * 77 + state.rngCalls)

        fun sideStrength(side: Int): Double {
            val heroId = if (side == 0) battle.attackerHeroId else battle.defenderHeroId
            val hero = heroId?.let { state.hero(it) }
            val stats = if (hero != null) HeroSystem.heroStats(hero, content) else HeroSystem.HeroStats()
            // Kampfkraft = kalibrierter creatureScore x Anzahl + Held-Faktor x Fraktions-Faktor
            val firstStack = battle.stacks.firstOrNull { it.count > 0 && it.side == side }
            val factionId = firstStack?.let { content.creature(it.creatureId)?.factionId }
            val bFactor = factionId?.let { fid -> content.faction(fid)?.balanceFactor } ?: 1.0
            var str = battle.stacks.filter { it.count > 0 && it.side == side }.sumOf { st ->
                (content.creature(st.creatureId)?.let { com.eldoria.warlords.core.creatureScore(it) } ?: 0) * st.count
            } * (1 + (stats.attack + stats.defense) / 40.0) * bFactor
            str *= 1 + stats.dmgPct / 100.0
            str *= 1 - stats.dmgReduce / 100.0
            // Tier-6-Bosse: Skript-Fähigkeiten als Staerken-Bonus
            val boss = battle.stacks.firstOrNull {
                it.count > 0 && it.side == side && (content.creature(it.creatureId)?.tier ?: 0) >= 6
            }
            if (boss != null) str *= 3.0   // Tier-6: Skript-Faehigkeiten + 400 HP wiegen viel
            return (str * (0.92 + rng.nextDouble() * 0.16)).coerceAtLeast(1.0)
        }

        val s0 = sideStrength(0)
        val s1 = sideStrength(1)
        // Probabilistischer Sieger: gleiche Staerke -> 50/50, Uebermacht -> schraeg
        val pWin = Math.pow(s0, 3.0) / (Math.pow(s0, 3.0) + Math.pow(s1, 3.0))
        val winner = if (rng.nextDouble() < pWin) 0 else 1
        val sWin = max(s0, s1)
        val sLose = min(s0, s1)
        val lossFrac = Math.pow(sLose / sWin, 1.5).coerceIn(0.05, 0.9)

        val newStacks = battle.stacks.map { st ->
            when {
                st.count <= 0 -> st
                st.side == winner -> {
                    val keep = Math.max(1, Math.ceil(st.count * (1 - lossFrac)).toInt())
                    val hp = content.creature(st.creatureId)?.hp ?: 10
                    st.copy(count = keep, hpLeft = keep * hp)
                }
                else -> st.copy(count = 0, hpLeft = 0)
            }
        }
        val b2 = battle.copy(
            stacks = newStacks,
            finished = true,
            winner = winner,
            actor = null,
            log = (battle.log + listOf(
                "🤖 Autorechner: Kraft " + s0.toInt() + " vs " + s1.toInt() +
                    " – Sieger verliert " + (lossFrac * 100).toInt() + " %."
            )).takeLast(60)
        )
        return state.copy(battle = b2, rngCalls = state.rngCalls + 1)
    }

    /** Überlebende Armee einer Seite. */
    fun survivingArmy(battle: BattleState, side: Int): Army =
        Army(battle.stacks.filter { it.side == side && it.count > 0 && !it.creatureId.startsWith("war_") }.map { Stack(it.creatureId, it.count) })

    // ------------------------------------------------------------
    //  Hilfen
    // ------------------------------------------------------------

    private fun heroStatsForSide(ctx: Ctx, battle: BattleState, side: Int): HeroSystem.HeroStats {
        val heroId = if (side == 0) battle.attackerHeroId else battle.defenderHeroId
        val hero = heroId?.let { ctx.state.hero(it) }
        val dyn = ctx.state.dynasty?.takeIf { hero != null && it.appliesToPlayer == hero.owner }
        var stats = if (hero != null) HeroSystem.heroStats(hero, ctx.content, dyn) else HeroSystem.HeroStats()
        // Stadtverteidigung: Festung + strukturbedingter Fruehphasen-Bonus
        if (side == 1 && battle.defenderTownId != null) {
            val town = ctx.state.town(battle.defenderTownId!!)
            val fortDef = town?.buildings?.sumOf { id ->
                ctx.content.building(id)?.effects?.get("fort_def") ?: 0
            } ?: 0
            // Fruehphasen-Mauern: wachsender Bonus, damit Tag-1-Eroberungen verhindert werden
            val earlyDef = 10 + min(15, ctx.state.day * 2)
            stats = stats.copy(defense = stats.defense + fortDef + earlyDef)
        }
        return stats
    }

    private fun log(b: BattleState, msg: String): BattleState =
        b.copy(log = (b.log + msg).takeLast(60))

    private fun logAll(b: BattleState, msgs: List<String>): BattleState =
        b.copy(log = (b.log + msgs).takeLast(60))
}

/** Ergebnis von [CombatEngine.damagePreview]: Schadensfenster, Verluste, Vergeltung, Malus-Flags. */
data class DamagePreview(
    val dmgMin: Int,
    val dmgMax: Int,
    val killsMin: Int,
    val killsMax: Int,
    val ranged: Boolean,
    val meleePenalty: Boolean,
    val distancePenalty: Boolean,
    val retMin: Int,
    val retMax: Int,
    val retPossible: Boolean
)
