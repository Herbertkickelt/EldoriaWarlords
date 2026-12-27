package com.eldoria.warlords.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.eldoria.warlords.core.Army
import com.eldoria.warlords.core.CombatEngine
import com.eldoria.warlords.core.GameContent
import com.eldoria.warlords.core.GameEngine
import com.eldoria.warlords.core.GameState
import com.eldoria.warlords.core.HeroSystem
import java.io.File

/**
 * Brücke zwischen Engine (reines Kotlin) und Compose-UI.
 * Hält den GameState, den ausgewählten Helden und das aktuelle Overlay.
 */
class GameViewModel(app: Application) : AndroidViewModel(app) {

    val content: GameContent = GameContent.default()

    var state by mutableStateOf<GameState?>(null)
        private set

    var selectedHeroId by mutableStateOf<String?>(null)

    var overlay by mutableStateOf<Overlay>(Overlay.None)

    /** Nachricht nach beendeter Schlacht (vor der Auswertung). */
    var battleResultMsg by mutableStateOf<String?>(null)

    sealed interface Overlay {
        data object None : Overlay
        data class Town(val townId: String) : Overlay
        data class Hero(val heroId: String) : Overlay
        data object Log : Overlay
    }

    private val saveFile: File
        get() = File(getApplication<Application>().filesDir, "eldoria_save.json")

    fun hasSave(): Boolean = saveFile.exists()

    // ------------------------------------------------------------
    //  Partie starten / laden
    // ------------------------------------------------------------

    fun newGame(scenarioId: String) {
        val s = GameEngine.newGame(content, scenarioId)
        state = s
        selectedHeroId = s.heroes.firstOrNull { it.owner == s.activePlayer }?.id
        overlay = Overlay.None
        battleResultMsg = null
        persist()
    }

    fun quitToTitle() {
        state = null
        overlay = Overlay.None
        battleResultMsg = null
    }

    fun loadGame() {
        if (!saveFile.exists()) return
        runCatching { GameEngine.load(saveFile.readText()) }.onSuccess { s ->
            state = s
            selectedHeroId = s.heroes.firstOrNull { it.owner == s.activePlayer && it.alive }?.id
            overlay = Overlay.None
        }
    }

    private fun persist() {
        state?.let { runCatching { saveFile.writeText(GameEngine.save(it)) } }
    }

    // ------------------------------------------------------------
    //  Abenteuerkarte
    // ------------------------------------------------------------

    fun selectHero(id: String?) {
        selectedHeroId = id
    }

    /** Tap auf ein Hex: Helden bewegen / Interaktion / Kampf starten. */
    fun tapTile(x: Int, y: Int) {
        val s = state ?: return
        if (s.battle != null || s.winner != null) return
        val heroId = selectedHeroId ?: return
        val hero = s.hero(heroId) ?: return
        if (hero.owner != s.activePlayer || !hero.alive) return

        val moved = GameEngine.moveHero(s, content, heroId, x, y)
        state = moved
        afterBattleAction()
        persist()
    }

    fun endDay() {
        val s = state ?: return
        if (s.battle != null || s.winner != null) return
        var next = GameEngine.endTurn(s, content)
        // Auswahl auffrischen
        next.heroes.firstOrNull { it.owner == next.activePlayer && it.alive && it.army.isNotEmpty }?.let {
            selectedHeroId = it.id
        }
        state = next
        persist()
    }

    // ------------------------------------------------------------
    //  Stadt & Helden
    // ------------------------------------------------------------

    fun build(townId: String, buildingId: String) {
        val s = state ?: return
        state = GameEngine.build(s, content, townId, buildingId)
        persist()
    }

    fun hireCreatures(townId: String, creatureId: String, count: Int) {
        val s = state ?: return
        state = GameEngine.hireCreatures(s, content, townId, creatureId, count)
        persist()
    }

    fun hireHero(townId: String, heroDefId: String) {
        val s = state ?: return
        state = GameEngine.hireHero(s, content, townId, heroDefId)
        persist()
    }

    fun transferStack(
        fromHero: String?, fromTown: String?, stackIndex: Int, toHero: String?, toTown: String?
    ) {
        val s = state ?: return
        state = GameEngine.transferStack(s, content, fromHero, fromTown, stackIndex, toHero, toTown)
        persist()
    }

    fun chooseLevelUp(heroId: String, skillId: String) {
        val s = state ?: return
        state = GameEngine.chooseLevelUp(s, content, heroId, skillId)
        persist()
    }

    // ------------------------------------------------------------
    //  Schlacht
    // ------------------------------------------------------------

    /** Nach jeder Kampfaktion: endende Schlacht einfangen. */
    private fun afterBattleAction() {
        val s = state ?: return
        val b = s.battle ?: return
        if (b.finished && battleResultMsg == null) {
            val summary = if (b.winner == 0) "🏆 Sieg! " else "💀 Niederlage. "
            battleResultMsg = summary + (b.log.lastOrNull() ?: "")
        }
    }

    fun battleAttack(stackId: Int, targetId: Int) {
        val s = state ?: return
        state = CombatEngine.stackAttack(s, content, stackId, targetId)
        afterBattleAction()
        persist()
    }

    fun battleWait(stackId: Int) {
        val s = state ?: return
        state = CombatEngine.stackWait(s, content, stackId)
        afterBattleAction()
        persist()
    }

    fun battleDefend(stackId: Int) {
        val s = state ?: return
        state = CombatEngine.stackDefend(s, content, stackId)
        afterBattleAction()
        persist()
    }

    fun battleCast(side: Int, spellId: String, targetStackId: Int) {
        val s = state ?: return
        state = CombatEngine.heroCast(s, content, side, spellId, targetStackId)
        afterBattleAction()
        persist()
    }

    fun battleSkipCast(side: Int) {
        val s = state ?: return
        state = CombatEngine.heroSkipCast(s, content, side)
        afterBattleAction()
        persist()
    }

    fun battleAutoResolve() {
        val s = state ?: return
        state = CombatEngine.autoResolve(s, content)
        afterBattleAction()
        persist()
    }

    /** Auswertung der beendeten Schlacht starten (nach dem Ergebnis-Dialog). */
    fun dismissBattleResult() {
        val s = state ?: return
        if (s.battle?.finished == true) {
            state = GameEngine.resolveFinishedBattle(s, content)
            battleResultMsg = null
            persist()
        } else {
            battleResultMsg = null
        }
    }

    // ------------------------------------------------------------
    //  Abfragen für die UI
    // ------------------------------------------------------------

    /** Held mit offenem Level-Up (Spieler am Zug). */
    fun levelUpPendingHero(): com.eldoria.warlords.core.HeroInstance? {
        val s = state ?: return null
        return s.heroes.firstOrNull {
            it.alive && it.owner == s.activePlayer && it.pendingLevelUps > 0 && it.levelUpChoices.isNotEmpty()
        }
    }

    fun ownTowns(): List<com.eldoria.warlords.core.Town> {
        val s = state ?: return emptyList()
        return s.townsOf(s.activePlayer)
    }

    fun ownHeroes(): List<com.eldoria.warlords.core.HeroInstance> {
        val s = state ?: return emptyList()
        return s.heroesOf(s.activePlayer).filter { it.alive }
    }

    fun stationedHeroIn(townId: String): com.eldoria.warlords.core.HeroInstance? {
        val s = state ?: return null
        return s.heroes.firstOrNull { it.alive && it.inTownId == townId && it.owner == s.activePlayer }
    }

    fun heroStats(hero: com.eldoria.warlords.core.HeroInstance) = HeroSystem.heroStats(hero, content)
}
