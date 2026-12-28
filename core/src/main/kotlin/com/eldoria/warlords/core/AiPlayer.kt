package com.eldoria.warlords.core

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Computer-Spieler: pro Tag Städte ausbauen, Truppen kaufen, Garnisonen zusammenlegen,
 * mit Helden die Umgebung nach Wert absuchen und bei Übermacht angreifen.
 * Deterministisch pro (Seed, Tag, Spieler).
 */
object AiPlayer {

    fun aiDay(state: GameState, content: GameContent, playerId: Int): GameState {
        var s = state
        val rng = Random(s.seed * 7 + s.day * 131 + playerId * 17 + s.rngCalls)

        // 1) Städte
        s.townsOf(playerId).forEach { town ->
            s = aiBuild(s, content, town, rng)
            s = aiHireCreatures(s, content, town)
            s = aiMergeGarrison(s, content, town)
            s = aiHireHero(s, content, town, rng)
        }

        // 2) Helden agieren lassen (mehrfach, bis nichts mehr sinnvoll)
        repeat(4) {
            s.heroesOf(playerId).forEach { hero ->
                if (s.winner == null && s.battle == null) {
                    s = aiHeroAct(s, content, hero.id, rng)
                }
            }
        }
        return s
    }

    // ------------------------------------------------------------
    //  Städte
    // ------------------------------------------------------------

    private fun aiBuild(state: GameState, content: GameContent, town: Town, rng: Random): GameState {
        var s = state
        val faction = town.factionId
        val priority = buildList {
            add("gen_market")
            content.dwellingsFor(faction).sortedBy { it.id }.forEach { add(it.id) }
            content.buildingsFor(faction).filter { it.effects.containsKey("upgrade") }
                .forEach { add(it.id) }
            add("gen_tavern")
            add("gen_fort")
            add("gen_mage_guild")
            add("gen_mage_guild_2")
            add("gen_mage_guild_3")
        }
        val wasActive = s.activePlayer
        // Bauen erfordert aktiven Spieler = Stadtbesitzer
        s = s.copy(activePlayer = town.owner)
        for (bId in priority.shuffled(rng).ifEmpty { priority }) {
            if (GameEngine.canBuild(s, content, town.id, bId)) {
                s = GameEngine.build(s, content, town.id, bId)
                break
            }
        }
        s = s.copy(activePlayer = wasActive)
        return s
    }

    private fun aiHireCreatures(state: GameState, content: GameContent, town: Town): GameState {
        var s = state
        val wasActive = s.activePlayer
        s = s.copy(activePlayer = town.owner)
        val dwellings = town.buildings.mapNotNull { bId ->
            content.building(bId)?.creatureId
        }
        // teuerste zuerst: Goldreserve 1500 UND Tages-Budget 1200 Gold
        var budget = 1200
        dwellings.sortedByDescending { cid ->
            content.creature(cid)?.let { c ->
                (c.attack + c.defense + (c.damageMin + c.damageMax) / 2 + c.hp / 6)
            } ?: 0
        }.forEach { cid ->
            val creature = content.creature(cid) ?: return@forEach
            val unitCost = creature.cost[Resource.GOLD] ?: 0
            var available = s.town(town.id)?.available?.get(cid) ?: 0
            while (available > 0 && budget >= unitCost) {
                val gold = s.player(town.owner).resources[Resource.GOLD] ?: 0
                if (gold < 1500 + unitCost) break
                val before = s.player(town.owner).resources[Resource.GOLD] ?: 0
                s = GameEngine.hireCreatures(s, content, town.id, cid, 1)
                val after = s.player(town.owner).resources[Resource.GOLD] ?: 0
                if (before == after) break // Kauf fehlgeschlagen
                budget -= unitCost
                available = s.town(town.id)?.available?.get(cid) ?: 0
            }
        }
        s = s.copy(activePlayer = wasActive)
        return s
    }

    private fun aiMergeGarrison(state: GameState, content: GameContent, town: Town): GameState {
        var s = state
        val stationed = s.heroes.firstOrNull { it.alive && it.inTownId == town.id && it.owner == town.owner }
        if (stationed == null) return s
        var garrison = s.town(town.id)?.garrison ?: return s
        var idx = 0
        while (idx < garrison.stacks.size) {
            val stack = garrison.stacks.getOrNull(idx) ?: break
            if (stack.count <= 0) { idx++; continue }
            val heroArmySize = s.hero(stationed.id)?.army?.stacks?.size ?: 0
            val sameExists = s.hero(stationed.id)?.army?.stacks?.any { it.creatureId == stack.creatureId } == true
            if (heroArmySize < Army.MAX_STACKS || sameExists) {
                s = GameEngine.transferStack(s, content, null, town.id, idx, stationed.id, null)
                garrison = s.town(town.id)?.garrison ?: return s
            } else {
                idx++
            }
        }
        return s
    }

    private fun aiHireHero(state: GameState, content: GameContent, town: Town, rng: Random): GameState {
        var s = state
        val playerId = town.owner
        val heroCount = s.heroesOf(playerId).size
        if (heroCount >= GameEngine.heroLimitFor(s, playerId, content)) return s
        if ((s.player(playerId).resources[Resource.GOLD] ?: 0) < 6000) return s
        val candidates = GameEngine.hireableHeroDefs(s, town.id, content)
        if (candidates.isEmpty()) return s
        val wasActive = s.activePlayer
        s = s.copy(activePlayer = playerId)
        s = GameEngine.hireHero(s, content, town.id, candidates.random(rng).id)
        s = s.copy(activePlayer = wasActive)
        return s
    }

    // ------------------------------------------------------------
    //  Helden
    // ------------------------------------------------------------

    private data class Target(val x: Int, val y: Int, val value: Int)

    private fun aiHeroAct(state: GameState, content: GameContent, heroId: String, rng: Random): GameState {
        var s = state
        val hero = s.hero(heroId) ?: return s
        if (hero.movementLeft <= 0) return s
        if (hero.army.stacks.none { it.count > 0 }) return s

        val targets = evaluateTargets(s, content, hero)
        val best = targets.maxByOrNull { it.value }

        if (best != null && best.value > 0) {
            s = GameEngine.moveHero(s, content, heroId, best.x, best.y)
        } else {
            // sonst: Richtung auf das nächste fernziel
            val far = nearestFarTarget(s, content, hero)
            if (far != null) {
                s = GameEngine.moveHero(s, content, heroId, far.x, far.y)
            }
        }

        // entstandene Schlachten sofort automatisch lösen
        var safety = 0
        while (s.battle != null && safety++ < 8) {
            s = if (s.battle!!.finished) {
                GameEngine.resolveFinishedBattle(s, content)
            } else {
                CombatEngine.autoResolve(s, content)
            }
        }
        return s
    }

    private fun evaluateTargets(state: GameState, content: GameContent, hero: HeroInstance): List<Target> {
        val s = state
        val reach = GameEngine.reachableTiles(s, content, hero.id)
        val myPower = HeroSystem.heroPower(hero, content)
        val result = mutableListOf<Target>()

        reach.forEach { (idx, cost) ->
            val x = idx % s.mapW
            val y = idx / s.mapW
            var v = 0
            val obj = s.objectAt(x, y)
            if (obj != null) when (obj.type) {
                "MINE" -> if (obj.owner != hero.owner) v = 300
                "PILE" -> v = 140 + obj.amount / 10
                "CHEST" -> v = 160
                "ARTIFACT" -> v = 220
                "FORT", "TEAR" -> {
                    // Nur angreifen, wenn die eigene Macht die Wacht deutlich uebersteigt
                    val guardPower = obj.guards.sumOf { g ->
                        (content.creature(g.creatureId)?.let { creatureScore(it) } ?: 0) * g.count
                    }
                    val needed = if (obj.type == "TEAR") 2.5 else 1.8
                    if (obj.owner != hero.owner && myPower > guardPower * needed) {
                        v = if (obj.type == "TEAR") 2500 else 450
                    }
                }
                "GUARD" -> v = 0
                "BANK" -> {
                    val guardPower = obj.guards.sumOf { g ->
                        (content.creature(g.creatureId)?.let { creatureScore(it) } ?: 0) * g.count
                    }
                    if (myPower > guardPower * 1.5) v = 320
                }
            }
            if (v > 0) result.add(Target(x, y, v - cost / 25))
        }

        // Fruehspiel-Frieden: Helden ab Tag 5, Staedte erst ab Tag 8 angreifen
        val peace = s.day < 8
        val heroPeace = s.day < 5
        // feindliche Helden angreifen, wenn klar staerker
        s.heroes.filter { it.alive && it.owner != hero.owner && it.inTownId == null && !heroPeace }.forEach { enemy ->
            val p = GameEngine.pathTo(s, content, hero.id, enemy.x, enemy.y) ?: return@forEach
            val cost = GameEngine.pathCost(s, content, hero.id, p)
            if (cost <= hero.movementLeft) {
                val enemyPower = HeroSystem.heroPower(enemy, content)
                if (myPower > enemyPower * 14 / 10) {
                    result.add(Target(enemy.x, enemy.y, 900))
                }
            }
        }

        // feindliche Städte erobern, wenn stärker als Verteidigung
        s.towns.filter { it.owner != hero.owner && !peace }.forEach { town ->
            val p = GameEngine.pathTo(s, content, hero.id, town.x, town.y) ?: return@forEach
            val cost = GameEngine.pathCost(s, content, hero.id, p)
            if (cost <= hero.movementLeft) {
                val stationed = s.heroes.firstOrNull { it.alive && it.inTownId == town.id && it.owner == town.owner }
                // Mauern in der Bewertung: wachsender Bonus wie im Kampf
                val wallBonus = 30 + 10 * min(s.day, 8)
                val defPower = town.garrison.totalPower(content) +
                    (stationed?.let { HeroSystem.heroPower(it, content) } ?: 0) + wallBonus
                if (myPower > max(1, defPower) * 12 / 10) {
                    result.add(Target(town.x, town.y, 1200))
                }
            }
        }
        return result
    }

    private fun nearestFarTarget(state: GameState, content: GameContent, hero: HeroInstance): Hex? {
        val s = state
        val candidates = mutableListOf<Pair<Hex, Int>>()
        s.objects.filter { !it.taken && it.type == "MINE" && it.owner != hero.owner }.forEach {
            candidates.add(Hex(it.x, it.y) to 300)
        }
        s.towns.filter { it.owner != hero.owner && s.day >= 8 }.forEach {
            candidates.add(Hex(it.x, it.y) to 500)
        }
        val myPow = HeroSystem.heroPower(hero, content)
        s.objects.filter { !it.taken && (it.type == "PILE" || it.type == "CHEST" || it.type == "ARTIFACT") }
            .forEach { candidates.add(Hex(it.x, it.y) to 150) }
        s.objects.filter { !it.taken && (it.type == "FORT" || it.type == "TEAR") }.forEach { obj ->
            val guardPower = obj.guards.sumOf { g ->
                (content.creature(g.creatureId)?.let { creatureScore(it) } ?: 0) * g.count
            }
            val needed = if (obj.type == "TEAR") 2.5 else 1.8
            if (myPow > guardPower * needed) {
                candidates.add(Hex(obj.x, obj.y) to (if (obj.type == "TEAR") 900 else 300))
            }
        }
        return candidates
            .filter { GameEngine.isExplored(s, hero.owner, it.first.x, it.first.y) }
            .maxByOrNull { (hex, value) ->
                value - HexMath.distance(hero.x, hero.y, hex.x, hex.y) * 8
            }?.first
    }
}
