package com.eldoria.warlords.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.random.Random

/**
 * Kampagnen-System: Missionsfolge mit Übernahme von Helden (Level, XP, Skills,
 * Artefakte, Armee) zwischen den Missionen.
 */
object CampaignSystem {

    /** Ein Held, der in die nächste Mission mitgenommen wird. */
    @Serializable
    data class CarryOverHero(
        val defId: String,
        val level: Int,
        val xp: Long,
        val baseAtk: Int,
        val baseDef: Int,
        val basePow: Int,
        val baseKnow: Int,
        val skills: Map<String, Int>,
        val artifacts: List<String>,
        val army: List<Stack>
    )

    /** Fortschritt einer Kampagne (von der App persistiert). */
    @Serializable
    data class CampaignProgress(
        val campaignId: String,
        val mission: Int,                       // Index der NÄCHSTEN Mission
        val heroes: List<CarryOverHero> = emptyList(),
        val finished: Boolean = false
    )

    /** Ergebnis nach gewonnenem Szenario (für die UI). */
    data class CampaignOutcome(
        val campaignId: String,
        val nextMission: Int,
        val finished: Boolean,
        val outro: String
    )

    /** Fortschritt als JSON (App-seitiges Persistieren ohne Serialisierungs-Abhängigkeit). */
    private val progressJson = Json { ignoreUnknownKeys = true; isLenient = true }

    fun progressToJson(p: CampaignProgress): String = progressJson.encodeToString(p)

    fun progressFromJson(raw: String): CampaignProgress = progressJson.decodeFromString(raw)

    /** Mission einer Kampagne starten und Übernahme-Helden anwenden. */
    fun startMission(
        content: GameContent,
        campaignId: String,
        missionIndex: Int,
        carry: List<CarryOverHero>,
        forcedSeed: Int? = null,
        dynasty: Dynasty? = null
    ): GameState? {
        val camp = content.campaigns[campaignId] ?: return null
        val mission = camp.missions.getOrNull(missionIndex) ?: return null
        if (!content.scenarios.containsKey(mission.scenarioId)) return null

        var s = GameEngine.newGame(
            content, mission.scenarioId,
            forcedSeed = forcedSeed,
            campaignId = campaignId,
            campaignMission = missionIndex,
            dynasty = dynasty
        )

        if (carry.isNotEmpty()) {
            s = s.copy(heroes = s.heroes.map { hero ->
                val c = carry.firstOrNull { it.defId == hero.defId } ?: return@map hero
                var h = hero.copy(
                    level = c.level,
                    xp = c.xp,
                    baseAtk = c.baseAtk,
                    baseDef = c.baseDef,
                    basePow = c.basePow,
                    baseKnow = c.baseKnow,
                    skills = c.skills,
                    artifacts = c.artifacts,
                    army = Army(c.army)
                )
                // abgeleitete Werte auffrischen
                val stats = HeroSystem.heroStats(h, content)
                h = h.copy(
                    movementLeft = stats.movement,
                    mana = stats.knowledge * 10
                )
                h
            })
            // Held überträgt Startarmee evtl. in Stadt-Garnison? Nein – Armee bleibt beim Helden.
        }
        return s
    }

    /**
     * Nach Spielende: Fortschritt extrahieren (nur bei menschlichem Sieg).
     * Gibt null zurück, wenn keine Kampagne lief oder verloren wurde.
     */
    fun extractProgress(state: GameState, content: GameContent): CampaignProgress? {
        val campaignId = state.campaignId ?: return null
        val camp = content.campaigns[campaignId] ?: return null
        val winner = state.winner ?: return null
        if (!state.players[winner].isHuman) return null

        val nextMission = state.campaignMission + 1
        val finished = nextMission >= camp.missions.size

        val carryOverAllowed = camp.missions.getOrNull(nextMission)?.carryOver != false
        val carry = if (carryOverAllowed) {
            state.heroes
                .filter { it.owner == winner && it.alive }
                .map {
                    CarryOverHero(
                        defId = it.defId,
                        level = it.level,
                        xp = it.xp,
                        baseAtk = it.baseAtk,
                        baseDef = it.baseDef,
                        basePow = it.basePow,
                        baseKnow = it.baseKnow,
                        skills = it.skills,
                        artifacts = it.artifacts,
                        army = it.army.stacks
                    )
                }
        } else emptyList()

        return CampaignProgress(campaignId, nextMission, carry, finished)
    }

    /** Ausgabe-/Missionsinfos für die UI. */
    fun missionInfo(content: GameContent, campaignId: String, missionIndex: Int): CampaignMission? =
        content.campaigns[campaignId]?.missions?.getOrNull(missionIndex)

    fun introText(content: GameContent, state: GameState): String {
        val camp = state.campaignId?.let { content.campaigns[it] } ?: return ""
        return camp.missions.getOrNull(state.campaignMission)?.intro ?: ""
    }

    fun outroText(content: GameContent, campaignId: String, missionIndex: Int): String {
        val camp = content.campaigns[campaignId] ?: return ""
        return camp.missions.getOrNull(missionIndex)?.outro ?: ""
    }
}
