package com.eldoria.warlords.core

import kotlinx.serialization.Serializable

// ============================================================
//  Ressourcen
// ============================================================

@Serializable
enum class Resource { GOLD, WOOD, ORE, CRYSTAL, GEMS, AETHER }

fun Map<Resource, Int>.affords(cost: Map<Resource, Int>): Boolean =
    cost.all { (r, c) -> (this[r] ?: 0) >= c }

fun Map<Resource, Int>.pay(cost: Map<Resource, Int>): Map<Resource, Int> {
    val m = toMutableMap()
    cost.forEach { (r, c) -> m[r] = (m[r] ?: 0) - c }
    return m
}

fun Map<Resource, Int>.gain(amount: Map<Resource, Int>): Map<Resource, Int> {
    val m = toMutableMap()
    amount.forEach { (r, c) -> m[r] = (m[r] ?: 0) + c }
    return m
}

// ============================================================
//  Hex-Feld (odd-r offset: x = Spalte, y = Reihe)
// ============================================================

@Serializable
data class Hex(val x: Int, val y: Int)

// ============================================================
//  Kreaturen, Stacks, Armeen
// ============================================================

@Serializable
data class CreatureDef(
    val id: String,
    val name: String,
    val factionId: String,
    val tier: Int,
    val cost: Map<Resource, Int> = emptyMap(),
    val attack: Int = 1,
    val defense: Int = 1,
    val damageMin: Int = 1,
    val damageMax: Int = 1,
    val hp: Int = 5,
    val speed: Int = 4,
    val initiative: Int = 6,
    val shots: Int = 0,
    val growth: Int = 0,
    val upgradesTo: String? = null,
    val upgradesToAlt: String? = null,   // verzweigte Aufwertung (TotE-Stil)
    val traits: List<String> = emptyList(),
    val abilities: List<String> = emptyList(),  // heal_self, stun_target, poison_dot, breaks_shield
    val description: String = ""
)

@Serializable
data class Stack(val creatureId: String, val count: Int)

@Serializable
data class Army(val stacks: List<Stack> = emptyList()) {
    val isNotEmpty: Boolean get() = stacks.any { it.count > 0 }

    fun cleaned(): Army = Army(stacks.filter { it.count > 0 })

    fun countOf(creatureId: String): Int = stacks.filter { it.creatureId == creatureId }.sumOf { it.count }

    fun add(stack: Stack): Army {
        val existing = stacks.indexOfFirst { it.creatureId == stack.creatureId }
        return if (existing >= 0) {
            Army(stacks.mapIndexed { i, s -> if (i == existing) Stack(s.creatureId, s.count + stack.count) else s })
        } else if (stacks.size < MAX_STACKS) {
            Army(stacks + stack)
        } else {
            // kein Platz: auf kleinste bestehende Gruppe schütten
            val smallest = stacks.withIndex().minByOrNull { it.value.count }!!.index
            Army(stacks.mapIndexed { i, s -> if (i == smallest) Stack(s.creatureId, s.count + stack.count) else s })
        }
    }

    fun addAll(other: Army): Army = other.stacks.fold(this) { acc, st -> acc.add(st) }

    fun remove(stack: Stack): Army {
        val existing = stacks.indexOfFirst { it.creatureId == stack.creatureId }
        if (existing < 0) return this
        return Army(stacks.mapIndexed { i, s ->
            if (i == existing) Stack(s.creatureId, (s.count - stack.count).coerceAtLeast(0)) else s
        }).cleaned()
    }

    fun replaceAt(index: Int, stack: Stack): Army =
        Army(stacks.mapIndexed { i, s -> if (i == index) stack else s }).cleaned()

    fun totalPower(content: GameContent): Int = stacks.sumOf {
        (content.creature(it.creatureId)?.let { c -> creatureScore(c) } ?: 0) * it.count
    }

    companion object {
        const val MAX_STACKS = 6
    }
}

fun creatureScore(c: CreatureDef): Int =
    ((c.damageMin + c.damageMax) / 2 + c.attack + c.defense + c.hp / 6 + c.initiative / 2 + c.speed / 2)
        .coerceAtLeast(2)

// ============================================================
//  Skills, Zauber, Artefakte
// ============================================================

@Serializable
data class SkillDef(
    val id: String,
    val name: String,
    val maxLevel: Int = 3,
    val effectsPerLevel: Map<String, Int> = emptyMap(),
    val description: String = ""
)

@Serializable
data class SpellDef(
    val id: String,
    val name: String,
    val school: String = "",
    val level: Int = 1,
    val manaCost: Int = 5,
    val effect: String = "DAMAGE",   // DAMAGE | BUFF | DEBUFF | HEAL
    val value: Int = 0,
    val perPower: Int = 0,
    val statCode: String = "",       // ATK | DEF | INI (für BUFF/DEBUFF)
    val duration: Int = 0,
    val target: String = "ENEMY",
    val aoe: Boolean = false,          // Flächenschaden
    val mass: Boolean = false,         // Massenzauber
    val description: String = ""
)

@Serializable
data class ArtifactDef(
    val id: String,
    val name: String,
    val slot: String = "MISC",
    val rarity: String = "MINOR",
    val effects: Map<String, Int> = emptyMap(),
    val description: String = ""
)

// ============================================================
//  Fraktionen, Helden
// ============================================================

@Serializable
data class FactionDef(
    val id: String,
    val name: String,
    val description: String = "",
    val moraleBonus: Int = 0,
    val luckBonus: Int = 0,
    val balanceFactor: Double = 1.0,   // Attrition-Balance-Schraube (Autosim)
    // K3-06 Fraktions-Passivboni (feste Regeln, Werte in CombatEngine):
    // no_morale (Moral komplett neutralisiert), melee_master (+15% Nahkampf-
    // schaden), ranged_master (+15% Fernkampfschaden), spellward (-25% er-
    // littener Zauberschaden)
    val passives: List<String> = emptyList()
)

@Serializable
data class HeroClassDef(
    val id: String,
    val name: String,
    val factionId: String,
    val statWeights: Map<String, Int> = emptyMap(),
    val skillPool: List<String> = emptyList()
)

@Serializable
data class HeroDef(
    val id: String,
    val name: String,
    val title: String = "",
    val classId: String = "",
    val factionId: String,
    val attack: Int = 1,
    val defense: Int = 1,
    val power: Int = 1,
    val knowledge: Int = 1,
    val startArmy: List<Stack> = emptyList(),
    val startSkills: List<String> = emptyList(),
    val startSpells: List<String> = emptyList(),
    val biography: String = "",
    val portraitSeed: Int = 0
)

@Serializable
data class HeroInstance(
    val id: String,
    val defId: String,
    val name: String,
    val factionId: String,
    val owner: Int,
    val level: Int = 1,
    val xp: Long = 0,
    val baseAtk: Int,
    val baseDef: Int,
    val basePow: Int,
    val baseKnow: Int,
    val skills: Map<String, Int> = emptyMap(),
    val spells: List<String> = emptyList(),
    val artifacts: List<String> = emptyList(),
    val army: Army = Army(),
    val x: Int,
    val y: Int,
    val inTownId: String? = null,
    val movementLeft: Int = 0,
    val mana: Int = 0,
    val pendingLevelUps: Int = 0,
    val levelUpChoices: List<String> = emptyList(),
    // K3-19: offene Attribut-Wahl des aktuellen Level-Ups (3 Kandidaten,
    // klassengewichtet; leer = alte Saves / schon gewaehlt)
    val levelUpStatChoices: List<String> = emptyList(),
    val warMachines: List<String> = emptyList(),  // BALLISTA, CATAPULT, TENT, AMMO
    val alive: Boolean = true
)

// ============================================================
//  Gebäude, Städte
// ============================================================

@Serializable
data class BuildingDef(
    val id: String,
    val name: String,
    val factionId: String? = null,
    val cost: Map<Resource, Int> = emptyMap(),
    val requires: List<String> = emptyList(),
    val effects: Map<String, Int> = emptyMap(),
    val creatureId: String? = null,
    val description: String = ""
)

@Serializable
data class Town(
    val id: String,
    val name: String,
    val factionId: String,
    val owner: Int,
    val x: Int,
    val y: Int,
    val buildings: List<String> = emptyList(),
    val builtToday: Boolean = false,
    val available: Map<String, Int> = emptyMap(),   // creatureId -> kaufbare Anzahl
    val garrison: Army = Army()
)

// ============================================================
//  Karte & Objekte
// ============================================================

@Serializable
data class TerrainDef(
    val id: String,
    val name: String = "",
    val costMult: Float = 1f,
    val passable: Boolean = true
)

@Serializable
data class MapObject(
    val id: String,
    val type: String,           // MINE | PILE | CHEST | ARTIFACT | GUARD
    val x: Int,
    val y: Int,
    val owner: Int? = null,     // Minen-Besitzer
    val resource: String? = null,
    val amount: Int = 0,
    val artifactId: String? = null,
    val guards: List<Stack> = emptyList(),
    val taken: Boolean = false
)

// ============================================================
//  Szenarien & Kampagnen
// ============================================================

@Serializable
data class ScenarioPlayer(
    val color: String = "BLUE",
    val name: String = "",
    val factionId: String,
    val heroDefId: String? = null,
    val isHuman: Boolean = false,
    val townName: String = "",
    val startResources: Map<Resource, Int> = emptyMap()
)

@Serializable
data class ProceduralConfig(
    val goldMines: Int = 2,
    val sawmills: Int = 2,
    val orePits: Int = 2,
    val crystalMines: Int = 1,
    val gemMines: Int = 1,
    val aetherMines: Int = 1,
    val piles: Int = 8,
    val chests: Int = 5,
    val artifacts: Int = 3,
    val guards: Int = 9,
    val guardPowerBase: Int = 120,
    val guardPowerScale: Int = 90,
    val banks: Int = 2,
    val shrines: Int = 2,
    val wheels: Int = 2,
    val aocForts: Int = 2,
    val ashas: Int = 1
)

@Serializable
data class ScenarioDef(
    val id: String,
    val name: String,
    val description: String = "",
    val mapW: Int = 21,
    val mapH: Int = 15,
    val seed: Int = 0,
    val players: List<ScenarioPlayer> = emptyList(),
    val proc: ProceduralConfig = ProceduralConfig(),
    val dayLimit: Int? = null
)

@Serializable
data class CampaignMission(
    val scenarioId: String,
    val intro: String = "",
    val outro: String = "",
    val carryOver: Boolean = false
)

@Serializable
data class CampaignDef(
    val id: String,
    val name: String = "",
    val missions: List<CampaignMission> = emptyList()
)

// ============================================================
//  Spieler
// ============================================================

@Serializable
data class Player(
    val id: Int,
    val name: String,
    val color: String,
    val factionId: String,
    val isHuman: Boolean,
    val resources: Map<Resource, Int> = emptyMap()
)

// ============================================================
//  Schlacht
// ============================================================

@Serializable
data class Buff(val code: String, val value: Int, val rounds: Int)

@Serializable
data class BattleStack(
    val id: Int,
    val side: Int,                 // 0 = Angreifer, 1 = Verteidiger
    val creatureId: String,
    val count: Int,
    val x: Int,
    val y: Int,
    val hpLeft: Int,               // gesamte HP des Stacks
    val shotsLeft: Int = 0,
    val retaliated: Boolean = false,
    val defending: Boolean = false,
    val waited: Boolean = false,
    val moraleActed: Boolean = false,   // Moral-Extrazug diese Runde schon gehabt
    val buffs: List<Buff> = emptyList()
)

@Serializable
data class BattleState(
    val stacks: List<BattleStack>,
    val round: Int = 1,
    val queue: List<Int> = emptyList(),       // Stack-IDs; -1 = Zug Angreifer-Held, -2 = Zug Verteidiger-Held
    val actor: Int? = null,
    val attackerHeroId: String? = null,
    val defenderHeroId: String? = null,
    val defenderTownId: String? = null,
    val defenderPlayer: Int = 0,
    val attackerPlayer: Int = 0,
    val castThisRound: List<Boolean> = listOf(false, false),
    val log: List<String> = emptyList(),
    val finished: Boolean = false,
    val winner: Int? = null,
    val source: String = "",      // "guard:<objId>" | "hero:<heroId>" | "town:<townId>" | "bank:<objId>"
    val started: Boolean = false,
    val initialXp: List<Int> = listOf(0, 0),   // XP-Wert je Seite bei Beginn (für Sieger-XP)
    // Belagerung: Mauer-/Tor-Segmente (Index 0-4, Tor = Index 2), HP je Segment
    val siege: Boolean = false,
    val walls: List<Int> = emptyList(),
    // Angreifer ist geflohen (Held überlebt mit Rumpfarmee)
    val fled: Boolean = false,
    // K1-14: Angreifer hat kapituliert (Lösegeld gezahlt, Armee überlebt komplett)
    val capitulated: Boolean = false
)

// ============================================================
//  Karawanen (Truppentransport zwischen eigenen Städten)
// ============================================================

@Serializable
data class Caravan(
    val id: String,
    val owner: Int,
    val fromTownId: String,
    val toTownId: String,
    val stacks: List<Stack> = emptyList(),
    val daysLeft: Int = 1
)

// ============================================================
//  Globaler Zustand
// ============================================================

@Serializable
data class GameState(
    val packId: String,
    val scenarioId: String,
    val seed: Int,
    val rngCalls: Int = 0,
    val day: Int = 1,
    val activePlayer: Int = 0,
    val players: List<Player>,
    val mapW: Int,
    val mapH: Int,
    val terrain: List<String>,
    val roads: List<Boolean>,
    val objects: List<MapObject> = emptyList(),
    val towns: List<Town> = emptyList(),
    val heroes: List<HeroInstance> = emptyList(),
    val explored: List<Set<Int>> = emptyList(),
    val log: List<String> = emptyList(),
    val battle: BattleState? = null,
    val winner: Int? = null,
    val eliminated: List<Int> = emptyList(),
    val heroCounter: Int = 0,
    val objCounter: Int = 0,
    val caravans: List<Caravan> = emptyList(),
    val caravanCounter: Int = 0,
    // Kampagne (optional): laufende Kampagne + Missionsindex
    val campaignId: String? = null,
    val campaignMission: Int = -1,
    // Dynastie-Snapshot der menschlichen Spielerin
    val dynasty: Dynasty? = null
) {
    fun idx(x: Int, y: Int): Int = y * mapW + x
    fun inBounds(x: Int, y: Int): Boolean = x in 0 until mapW && y in 0 until mapH
    fun terrainAt(x: Int, y: Int): String = terrain[idx(x, y)]
    fun roadAt(x: Int, y: Int): Boolean = roads[idx(x, y)]
    fun player(id: Int): Player = players[id]
    fun hero(id: String): HeroInstance? = heroes.firstOrNull { it.id == id }
    fun town(id: String): Town? = towns.firstOrNull { it.id == id }
    fun townAt(x: Int, y: Int): Town? = towns.firstOrNull { it.x == x && it.y == y }
    fun objectAt(x: Int, y: Int): MapObject? = objects.firstOrNull { it.x == x && it.y == y && !it.taken }
    fun heroesOf(playerId: Int): List<HeroInstance> = heroes.filter { it.owner == playerId && it.alive }
    fun townsOf(playerId: Int): List<Town> = towns.filter { it.owner == playerId }
    fun isAlive(playerId: Int): Boolean = playerId !in eliminated
    fun heroAt(x: Int, y: Int): HeroInstance? =
        heroes.firstOrNull { it.alive && it.inTownId == null && it.x == x && it.y == y }
}
