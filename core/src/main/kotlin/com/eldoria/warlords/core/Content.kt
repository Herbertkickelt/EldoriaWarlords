package com.eldoria.warlords.core

import kotlinx.serialization.json.Json

/**
 * Der Content-Pack: ALLES an Spielinhalten (Fraktionen, Kreaturen, Helden, Zauber,
 * Gebäude, Szenarien, Kampagnen) kommt als JSON – austauschbar ohne Recompile.
 * Erzeugt z.B. eine zweite KI anhand von CONTENT_PROMPT.md.
 */
@kotlinx.serialization.Serializable
data class ContentPack(
    val packId: String,
    val name: String = "",
    val version: Int = 1,
    val factions: List<FactionDef> = emptyList(),
    val creatures: List<CreatureDef> = emptyList(),
    val heroClasses: List<HeroClassDef> = emptyList(),
    val heroes: List<HeroDef> = emptyList(),
    val skills: List<SkillDef> = emptyList(),
    val spells: List<SpellDef> = emptyList(),
    val artifacts: List<ArtifactDef> = emptyList(),
    val buildings: List<BuildingDef> = emptyList(),
    val terrains: List<TerrainDef> = emptyList(),
    val scenarios: List<ScenarioDef> = emptyList(),
    val campaigns: List<CampaignDef> = emptyList(),
    val texts: Map<String, String> = emptyMap()
)

class GameContent(val pack: ContentPack) {

    val factions: Map<String, FactionDef> = pack.factions.associateBy { it.id }
    val creatures: Map<String, CreatureDef> = pack.creatures.associateBy { it.id }
    val heroClasses: Map<String, HeroClassDef> = pack.heroClasses.associateBy { it.id }
    val heroDefs: Map<String, HeroDef> = pack.heroes.associateBy { it.id }
    val skills: Map<String, SkillDef> = pack.skills.associateBy { it.id }
    val spells: Map<String, SpellDef> = pack.spells.associateBy { it.id }
    val artifacts: Map<String, ArtifactDef> = pack.artifacts.associateBy { it.id }
    val buildings: Map<String, BuildingDef> = pack.buildings.associateBy { it.id }
    val terrains: Map<String, TerrainDef> = pack.terrains.associateBy { it.id }
    val scenarios: Map<String, ScenarioDef> = pack.scenarios.associateBy { it.id }
    val campaigns: Map<String, CampaignDef> = pack.campaigns.associateBy { it.id }

    fun faction(id: String): FactionDef? = factions[id]
    fun creature(id: String): CreatureDef? = creatures[id]
    fun heroDef(id: String): HeroDef? = heroDefs[id]
    fun skill(id: String): SkillDef? = skills[id]
    fun spell(id: String): SpellDef? = spells[id]
    fun artifact(id: String): ArtifactDef? = artifacts[id]
    fun building(id: String): BuildingDef? = buildings[id]
    fun terrain(id: String): TerrainDef? = terrains[id]

    fun creatureName(id: String): String = creatures[id]?.name ?: id

    /** Helden-Definitionen einer Fraktion (für Tavernen-Rekrutierung) */
    fun hireableHeroes(factionId: String): List<HeroDef> =
        pack.heroes.filter { it.factionId == factionId }

    fun buildingsFor(factionId: String): List<BuildingDef> =
        pack.buildings.filter { it.factionId == null || it.factionId == factionId }

    fun dwellingsFor(factionId: String): List<BuildingDef> =
        buildingsFor(factionId).filter { it.creatureId != null }

    fun neutralCreatures(): List<CreatureDef> =
        pack.creatures.filter { it.factionId == "neutral" }

    fun text(key: String): String = pack.texts[key] ?: ""

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        fun fromJson(raw: String): GameContent = GameContent(json.decodeFromString<ContentPack>(raw))

        /** Standard-Pack (eingebettet) */
        fun default(): GameContent = fromJson(DEFAULT_CONTENT_JSON)
    }
}
