package com.eldoria.warlords.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Spiel-Einstellungen: Sprache, Grafik-Qualität, Animationen. */
@Serializable
data class GameSettings(
    val language: String = "de",       // "de" | "en"
    val fancyTerrain: Boolean = true,  // Natur-Details + Kuesten (Performance bei grossen Karten)
    val animations: Boolean = true,    // Puls-/Anim-Effekte
    val showReachable: Boolean = true,  // erreichbare Felder hervorheben
    val tutorialDone: Boolean = false, // Tutorial-Overlay bereits gezeigt
    val sound: Boolean = true,         // Sound-Effekte
    val music: Boolean = true,         // Ambient-Musik
    val battleSpeed: Int = 1           // 1x / 2x / 4x Animations-Tempo
)

object SettingsSystem {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun toJson(s: GameSettings): String = json.encodeToString(GameSettings.serializer(), s)

    fun fromJson(raw: String?): GameSettings =
        raw?.let { runCatching { json.decodeFromString(GameSettings.serializer(), it) }.getOrNull() }
            ?: GameSettings()
}

/**
 * Minimalistische Zweisprachigkeit (de/en) fuer Menue-Texte.
 * Spielinhalte kommen aus den Content-Packs (dort ohnehin Sprach-Texte).
 */
object L {
    private val de = mapOf(
        "title" to "ELDORIA",
        "subtitle" to "WARLORDS",
        "tagline" to "Rundenstrategie nach dem Vorbild von\nHeroes of Might and Magic 5",
        "singleplayer" to "⚔️  EINZELSPIELER",
        "singleplayer_sub" to "Kampagnen · Szenarien · Zufallskarte",
        "multiplayer" to "👥  MEHRSPIELER",
        "multiplayer_sub" to "Hotseat · Online (bald)",
        "dynasty" to "⚜️  DYNASTIE",
        "dynasty_sub" to "Titel · Talente · Tränen/Blut · Chronik",
        "options" to "⚙️  OPTIONEN",
        "options_sub" to "Sprache · Grafik · Content · Spielstand",
        "resume" to "↺  Letzte Partie fortsetzen",
        "campaigns" to "📖 Kampagnen",
        "scenarios" to "🗺 Szenarien",
        "own_game" to "🎲 Eigenes Spiel",
        "own_game_sub" to "Fraktion, Gegner und Kartengröße frei wählen – jedes Mal ein neues Eldoria.",
        "start" to " ▶ Los ",
        "language" to "🌐 Sprache",
        "graphics" to "🎨 Grafik",
        "fancy" to "Natur-Details (Küsten, Bäume)",
        "animations" to "Animationen (Puls-Effekte)",
        "reachable" to "Wege-Hervorhebung",
        "sound" to "🔊 Sound-Effekte",
        "music" to "🎵 Ambient-Musik",
        "battle_speed" to "⚔️ Kampftempo",
        "battle_speed_sub" to "Animations-Tempo im Kampf",
        "on" to "An",
        "off" to "Aus",
        "back" to "‹ Zurück",
        "content" to "📦 Content",
        "savegame" to "💾 Spielstand",
        "info" to "ℹ️ Info",
        "german" to "Deutsch",
        "english" to "English",
        "hotseat" to "👥 Hotseat (2 Spieler, 1 Gerät)",
        "online_planned" to "🌐 Online-Multiplayer – in Entwicklung",
        "turn" to "Tag",
        "end_day" to "⏭ Tag beenden",
        "hero" to "🛡️ Held",
        "log" to "📜 Log"
    )

    private val en = mapOf(
        "title" to "ELDORIA",
        "subtitle" to "WARLORDS",
        "tagline" to "Turn-based strategy inspired by\nHeroes of Might and Magic 5",
        "singleplayer" to "⚔️  SINGLE PLAYER",
        "singleplayer_sub" to "Campaigns · Scenarios · Random map",
        "multiplayer" to "👥  MULTIPLAYER",
        "multiplayer_sub" to "Hotseat · Online (soon)",
        "dynasty" to "⚜️  DYNASTY",
        "dynasty_sub" to "Titles · Talents · Tears/Blood · Chronicle",
        "options" to "⚙️  OPTIONS",
        "options_sub" to "Language · Graphics · Content · Savegame",
        "resume" to "↺  Resume last game",
        "campaigns" to "📖 Campaigns",
        "scenarios" to "🗺 Scenarios",
        "own_game" to "🎲 Custom Game",
        "own_game_sub" to "Pick faction, opponents and map size – a new Eldoria every time.",
        "start" to " ▶ Start ",
        "language" to "🌐 Language",
        "graphics" to "🎨 Graphics",
        "fancy" to "Nature details (coasts, trees)",
        "animations" to "Animations (pulse effects)",
        "reachable" to "Path highlighting",
        "sound" to "🔊 Sound effects",
        "music" to "🎵 Ambient music",
        "battle_speed" to "⚔️ Battle speed",
        "battle_speed_sub" to "Animation tempo in battle",
        "on" to "On",
        "off" to "Off",
        "back" to "‹ Back",
        "content" to "📦 Content",
        "savegame" to "💾 Savegame",
        "info" to "ℹ️ Info",
        "german" to "Deutsch",
        "english" to "English",
        "hotseat" to "👥 Hotseat (2 players, 1 device)",
        "online_planned" to "🌐 Online multiplayer – in development",
        "turn" to "Day",
        "end_day" to "⏭ End day",
        "hero" to "🛡️ Hero",
        "log" to "📜 Log"
    )

    fun t(language: String, key: String): String =
        (if (language == "en") en else de)[key] ?: key
}
