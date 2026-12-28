package com.eldoria.warlords.core

/**
 * Heldenentwicklung: effektive Werte (Basis + Skills + Artefakte),
 * XP-Kurve, Level-Ups mit Skill-Wahl.
 */
object HeroSystem {

    data class HeroStats(
        val attack: Int = 0,
        val defense: Int = 0,
        val power: Int = 0,
        val knowledge: Int = 0,
        val morale: Int = 0,
        val luck: Int = 0,
        val dmgPct: Int = 0,
        val dmgReduce: Int = 0,
        val movement: Int = 0,
        val goldDay: Int = 0
    )

    private fun applyEffect(s: HeroStats, code: String, v: Int): HeroStats = when (code) {
        "ATTACK" -> s.copy(attack = s.attack + v)
        "DEFENSE" -> s.copy(defense = s.defense + v)
        "POWER" -> s.copy(power = s.power + v)
        "KNOWLEDGE" -> s.copy(knowledge = s.knowledge + v)
        "MORALE" -> s.copy(morale = s.morale + v)
        "LUCK" -> s.copy(luck = s.luck + v)
        "CREATURE_DMG_PCT" -> s.copy(dmgPct = s.dmgPct + v)
        "DMG_REDUCE_PCT" -> s.copy(dmgReduce = s.dmgReduce + v)
        "MOVEMENT" -> s.copy(movement = s.movement + v)
        "GOLD_DAY" -> s.copy(goldDay = s.goldDay + v)
        else -> s
    }

    fun heroStats(hero: HeroInstance, content: GameContent, dynasty: Dynasty? = null): HeroStats {
        var s = HeroStats(
            attack = hero.baseAtk,
            defense = hero.baseDef,
            power = hero.basePow,
            knowledge = hero.baseKnow,
            movement = 1500
        )
        // Sekundärskills
        hero.skills.forEach { (skillId, level) ->
            val def = content.skill(skillId) ?: return@forEach
            def.effectsPerLevel.forEach { (code, perLevel) ->
                s = applyEffect(s, code, perLevel * level)
            }
        }
        // Artefakte
        hero.artifacts.forEach { artId ->
            val art = content.artifact(artId) ?: return@forEach
            art.effects.forEach { (code, v) -> s = applyEffect(s, code, v) }
        }
        // Artefakt-Sets (Bonus ab Teilezahl)
        content.artifactSets.values.forEach { set ->
            val owned = hero.artifacts.filter { set.pieces.contains(it) }.distinct().size
            set.bonuses.forEach { (threshold, effects) ->
                val need = threshold.toIntOrNull() ?: return@forEach
                if (owned >= need) {
                    effects.forEach { (code, v) -> s = applyEffect(s, code, v) }
                }
            }
        }
        // Dynastie-Talente (nur für die zugeordnete Spielerin)
        if (dynasty != null) {
            dynasty.talents.forEach { (talentId, lvl) ->
                when (talentId) {
                    "arcane_mastery" -> s = s.copy(power = s.power + lvl)
                    "enlightened" -> s = s.copy(knowledge = s.knowledge + lvl)
                    "warlord_training" -> s = s.copy(attack = s.attack + lvl)
                    "savage_discipline" -> s = s.copy(dmgPct = s.dmgPct + 5 * lvl)
                }
            }
        }
        return s
    }

    fun manaMax(hero: HeroInstance, content: GameContent): Int =
        heroStats(hero, content).knowledge * 10

    fun movementMax(hero: HeroInstance, content: GameContent): Int =
        heroStats(hero, content).movement

    // ------------------------------------------------------------
    //  XP & Level
    // ------------------------------------------------------------

    /** Kumulierte XP, um Level n zu erreichen. */
    fun xpForLevel(level: Int): Long {
        val lvl = level.coerceAtLeast(1)
        if (lvl == 1) return 0
        return 1000L * (lvl - 1) * lvl / 2
    }

    fun xpToNext(hero: HeroInstance): Long = xpForLevel(hero.level + 1) - hero.xp

    /** XP gewähren; Rückgabe: Held mit ggf. erhöhtem Level und offenen Level-Ups. */
    fun grantXp(hero: HeroInstance, amount: Long, content: GameContent, rng: kotlin.random.Random): HeroInstance {
        var h = hero.copy(xp = hero.xp + amount)
        var pending = h.pendingLevelUps
        var levelGuard = 0
        while (h.xp >= xpForLevel(h.level + 1) && levelGuard++ < 500) {
            h = h.copy(level = h.level + 1)
            pending++
            // Primärattribut nach Klassengewichtung
            val cls = content.heroClasses[h.defId.let { content.heroDef(it)?.classId }] ?:
                content.heroDef(h.defId)?.let { content.heroClasses[it.classId] }
            h = h.copy(baseAtk = h.baseAtk + rollStat(cls, "ATTACK", rng))
            h = h.copy(baseDef = h.baseDef + rollStat(cls, "DEFENSE", rng))
            h = h.copy(basePow = h.basePow + rollStat(cls, "POWER", rng))
            h = h.copy(baseKnow = h.baseKnow + rollStat(cls, "KNOWLEDGE", rng))
        }
        h = h.copy(pendingLevelUps = pending)
        if (h.pendingLevelUps > 0 && h.levelUpChoices.isEmpty()) {
            h = h.copy(levelUpChoices = offerSkills(h, content, rng))
        }
        return h
    }

    private fun rollStat(cls: HeroClassDef?, code: String, rng: kotlin.random.Random): Int {
        val weight = (cls?.statWeights?.get(code) ?: 1).coerceAtLeast(0)
        return if (weight <= 0) 0 else if (rng.nextInt(10) < weight) 1 else 0
    }

    /** Zwei Skill-Vorschläge für den Level-Up. */
    private fun offerSkills(hero: HeroInstance, content: GameContent, rng: kotlin.random.Random): List<String> {
        val classId = content.heroDef(hero.defId)?.classId
        val pool = content.heroClasses[classId]?.skillPool
            ?: content.skills.keys.toList()
        val candidates = pool.filter { id ->
            val def = content.skill(id)
            def != null && (hero.skills[id] ?: 0) < def.maxLevel
        }.distinct()
        return candidates.shuffled(rng).take(2)
    }

    /** Level-Up-Entscheidung anwenden (Wahl eines angebotenen Skills). */
    fun chooseLevelUp(hero: HeroInstance, skillId: String, content: GameContent, rng: kotlin.random.Random): HeroInstance {
        if (hero.pendingLevelUps <= 0) return hero
        if (skillId !in hero.levelUpChoices) return hero
        val def = content.skill(skillId) ?: return hero
        if ((hero.skills[skillId] ?: 0) >= def.maxLevel) return hero

        var h = hero.copy(
            skills = hero.skills + (skillId to ((hero.skills[skillId] ?: 0) + 1)),
            pendingLevelUps = hero.pendingLevelUps - 1
        )
        h = if (h.pendingLevelUps > 0) h.copy(levelUpChoices = offerSkills(h, content, rng))
        else h.copy(levelUpChoices = emptyList())
        return h
    }

    fun heroPower(hero: HeroInstance?, content: GameContent): Int {
        if (hero == null) return 0
        val stats = heroStats(hero, content)
        val armyPower = hero.army.totalPower(content)
        return (armyPower * (1.0 + (stats.attack + stats.defense) / 40.0)).toInt()
    }
}
