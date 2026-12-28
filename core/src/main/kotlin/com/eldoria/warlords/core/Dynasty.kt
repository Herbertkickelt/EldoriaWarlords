package com.eldoria.warlords.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Dynastie (Meta-Progression à la HoMM6): persistentes Profil über Partien
 * hinweg – Titel, Statistiken, Tränen/Blut-Ausrichtung und Talente.
 */
@Serializable
data class Dynasty(
    val name: String = "Haus Eldoria",
    val xp: Long = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val battlesWon: Int = 0,
    val townsCaptured: Int = 0,
    val heroesLeveled: Int = 0,
    val tearsPoints: Int = 0,      // durch Heldenzauber
    val bloodPoints: Int = 0,      // durch Schlachten/Eroberungen
    val spentPoints: Int = 0,      // bereits investierte Talentpunkte
    val talents: Map<String, Int> = emptyMap(),   // talentId -> Stufe (max 3)
    val appliesToPlayer: Int = 0   // Snapshot: welcher Spieler in der Partie
)

@Serializable
data class TalentDef(
    val id: String,
    val name: String,
    val alignment: String,   // TEARS | BLOOD
    val description: String
)

object DynastySystem {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    val TALENTS = listOf(
        TalentDef("arcane_mastery", "Arkanmeisterschaft", "TEARS", "+1 Zauberkraft pro Stufe."),
        TalentDef("enlightened", "Erleuchtung", "TEARS", "+1 Wissen pro Stufe."),
        TalentDef("warlord_training", "Kriegsfürsten-Drill", "BLOOD", "+1 Angriff pro Stufe."),
        TalentDef("savage_discipline", "Wilde Disziplin", "BLOOD", "+5 % Kreaturen-Schaden pro Stufe.")
    )

    fun talent(id: String): TalentDef? = TALENTS.firstOrNull { it.id == id }

    // ------------------------------------------------------------
    //  Ausrichtung & Punkte
    // ------------------------------------------------------------

    fun alignmentOf(d: Dynasty): String = when {
        d.tearsPoints > d.bloodPoints -> "TEARS"
        d.bloodPoints > d.tearsPoints -> "BLOOD"
        else -> "NONE"
    }

    /** Talentpunkte im aktuellen Pool (3 Ausrichtungspunkte = 1 Talentpunkt). */
    fun talentPointsAvailable(d: Dynasty): Int {
        val pool = (if (alignmentOf(d) == "TEARS") d.tearsPoints else d.bloodPoints) / 3
        return (pool - d.spentPoints).coerceAtLeast(0)
    }

    fun canLevel(d: Dynasty, talentId: String): Boolean {
        val t = talent(talentId) ?: return false
        if (t.alignment != alignmentOf(d)) return false
        if (d.spentPoints >= (if (t.alignment == "TEARS") d.tearsPoints else d.bloodPoints) / 3) return false
        if ((d.talents[talentId] ?: 0) >= 3) return false
        return talentPointsAvailable(d) > 0
    }

    fun levelTalent(d: Dynasty, talentId: String): Dynasty {
        if (!canLevel(d, talentId)) return d
        return d.copy(
            talents = d.talents + (talentId to ((d.talents[talentId] ?: 0) + 1)),
            spentPoints = d.spentPoints + 1
        )
    }

    // ------------------------------------------------------------
    //  Ereignisse während einer Partie
    // ------------------------------------------------------------

    fun onSpellCast(d: Dynasty): Dynasty = d.copy(tearsPoints = d.tearsPoints + 1)
    fun onBattleWin(d: Dynasty): Dynasty = d.copy(bloodPoints = d.bloodPoints + 1, battlesWon = d.battlesWon + 1)
    fun onTownCaptured(d: Dynasty): Dynasty = d.copy(bloodPoints = d.bloodPoints + 2, townsCaptured = d.townsCaptured + 1)
    fun onHeroLevel(d: Dynasty): Dynasty = d.copy(heroesLeveled = d.heroesLeveled + 1)

    /** Abschluss einer Partie: XP + Sieg/Niederlage verbuchen. */
    fun applyEndOfGame(d: Dynasty, won: Boolean, days: Int): Dynasty {
        val gained = 50L * days + d.battlesWon * 25L + d.townsCaptured * 60L
        return d.copy(
            xp = d.xp + gained,
            wins = d.wins + if (won) 1 else 0,
            losses = d.losses + if (won) 0 else 1
        )
    }

    // ------------------------------------------------------------
    //  Titel
    // ------------------------------------------------------------

    fun titleFor(d: Dynasty): String = when {
        d.xp >= 25000 -> "Großfürst von Eldoria"
        d.xp >= 10000 -> "Fürst der Banner"
        d.xp >= 4000 -> "Baron der Vorlande"
        d.xp >= 1500 -> "Ritter des Splitterfalls"
        d.xp >= 500 -> "Knecht der Waffen"
        else -> "Rekrut"
    }

    // ------------------------------------------------------------
    //  Persistenz-Helfer
    // ------------------------------------------------------------

    fun toJson(d: Dynasty): String = json.encodeToString(Dynasty.serializer(), d)
    fun fromJsonStrict(raw: String): Dynasty = json.decodeFromString(Dynasty.serializer(), raw)
    fun fromJson(raw: String?): Dynasty =
        raw?.let { runCatching { json.decodeFromString(Dynasty.serializer(), it) }.getOrNull() } ?: Dynasty()
}
