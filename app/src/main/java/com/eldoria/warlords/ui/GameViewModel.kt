package com.eldoria.warlords.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.eldoria.warlords.core.CampaignSystem
import com.eldoria.warlords.core.Dynasty
import com.eldoria.warlords.core.DynastySystem
import com.eldoria.warlords.ui.Music
import com.eldoria.warlords.core.GameSettings
import com.eldoria.warlords.core.SettingsSystem
import com.eldoria.warlords.net.LanNet
import com.eldoria.warlords.net.NetGameInfo
import com.eldoria.warlords.core.CombatEngine
import com.eldoria.warlords.core.ContentPacks
import com.eldoria.warlords.core.GameContent
import com.eldoria.warlords.core.GameEngine
import com.eldoria.warlords.core.GameState
import com.eldoria.warlords.core.HeroSystem
import com.eldoria.warlords.core.Resource
import com.eldoria.warlords.core.ScenarioIo
import com.eldoria.warlords.core.ScenarioGen
import java.io.File
import kotlin.random.Random

/**
 * Brücke zwischen Engine (reines Kotlin) und Compose-UI.
 * Hält den GameState, den Content-Pack (importierbar), Kampagnen-Fortschritt
 * und das aktuelle Overlay.
 */
class GameViewModel(app: Application) : AndroidViewModel(app) {

    var content by mutableStateOf(loadContent())
        private set

    var state by mutableStateOf<GameState?>(null)
        private set

    var selectedHeroId by mutableStateOf<String?>(null)

    var overlay by mutableStateOf<Overlay>(Overlay.None)

    /** Nachricht nach beendeter Schlacht (vor der Auswertung). */
    var battleResultMsg by mutableStateOf<String?>(null)

    /** Info nach gewonnenem Szenario, wenn eine Kampagne läuft. */
    var campaignOutcome by mutableStateOf<CampaignSystem.CampaignOutcome?>(null)

    /** Persistente Dynastie (Meta-Progression). */
    var dynasty by mutableStateOf(DynastySystem.fromJson(null))
        private set

    /** Verhindert doppelte Abschluss-Buchung pro Partie. */
    var dynGameClosed by mutableStateOf(false)
        private set

    /** Spiel-Einstellungen (Sprache/Grafik), persistent. */
    var settings by mutableStateOf(SettingsSystem.fromJson(null))
        private set

    // ---------- LAN-Multiplayer ----------
    enum class NetRole { NONE, HOST, CLIENT }
    var netRole by mutableStateOf(NetRole.NONE)
        private set
    var netStatus by mutableStateOf("")
        private set
    var discoveredGames by mutableStateOf<List<NetGameInfo>>(emptyList())
        private set
    private val lan = LanNet()
    private var lastClientAddr: java.net.InetAddress? = null

    init {
        lan.onCommand = { _, cmd -> applyClientCommand(cmd) }
        lan.onJoin = { addr ->
            lastClientAddr = addr
            netStatus = "Client verbunden: " + (addr.hostAddress ?: "?")
            broadcastState()
        }
        lan.onState = { json ->
            runCatching { GameEngine.load(json) }.onSuccess { loaded ->
                state = loaded
                netStatus = "Zustand synchronisiert"
            }
        }
        lan.onDiscovered = { games -> discoveredGames = games }
    }

    fun startLanHost() {
        val lanScenarioId = content.scenarios.keys.firstOrNull()
        if (lanScenarioId == null) {
            netStatus = "Kein Szenario im Content-Pack - LAN-Host nicht möglich."
            return
        }
        if (state == null) newGame(lanScenarioId)
        dynGameClosed = false
        netRole = NetRole.HOST
        netStatus = "Partie erstellt - warte auf Mitspieler im LAN..."
        lan.startHost(
            "Eldoria: " + (state!!.towns.firstOrNull()?.name ?: "LAN"),
            onCommand = { _, cmd -> applyClientCommand(cmd) },
            onJoin = { addr ->
                lastClientAddr = addr
                netStatus = "Client verbunden: " + (addr.hostAddress ?: "?")
                broadcastState()
            }
        )
    }

    fun startLanDiscovery() {
        netStatus = "Suche nach LAN-Spielen..."
        lan.startDiscovery { games -> discoveredGames = games }
    }

    fun joinLanGame(info: NetGameInfo) {
        netRole = NetRole.CLIENT
        netStatus = "Trete bei: " + info.name
        lan.sendJoin(info.address, info.port)
    }

    private fun broadcastState() {
        if (netRole == NetRole.HOST && state != null) {
            lan.sendState(GameEngine.save(state!!))
        }
    }

    private fun applyClientCommand(cmd: String) {
        if (netRole != NetRole.HOST) return
        val st = state ?: return
        if (st.activePlayer != 1) return
        when {
            cmd == "ENDDAY" -> {
                state = GameEngine.endTurn(st, content)
                broadcastState()
            }
            cmd.startsWith("MOVE|") -> {
                val parts = cmd.split("|")
                if (parts.size == 4) {
                    val heroId = parts[1]
                    val x = parts[2].toIntOrNull() ?: return
                    val y = parts[3].toIntOrNull() ?: return
                    state = GameEngine.moveHero(st, content, heroId, x, y)
                    broadcastState()
                }
            }
        }
    }

    private fun sendClientCommand(cmd: String) {
        if (netRole == NetRole.CLIENT) lan.sendCommand(cmd)
    }

    private val settingsFile: File
        get() = File(getApplication<Application>().filesDir, "settings.json")

    init {
        settings = SettingsSystem.fromJson(runCatching { settingsFile.readText() }.getOrNull())
        Sfx.enabled = settings.sound
        Music.enabled = settings.music
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        settings = transform(settings)
        Sfx.enabled = settings.sound
        Music.enabled = settings.music
        if (!settings.music) Music.stop()
        runCatching { settingsFile.writeText(SettingsSystem.toJson(settings)) }
    }

    sealed interface Overlay {
        data object None : Overlay
        data class Town(val townId: String) : Overlay
        data class Hero(val heroId: String) : Overlay
        data object Log : Overlay
    }

    private val saveFile: File
        get() = File(getApplication<Application>().filesDir, "eldoria_save.json")

    data class SaveSlot(val name: String, val file: File, val exists: Boolean, val day: Int, val scenario: String)

    fun saveSlots(): List<SaveSlot> {
        val dir = getApplication<Application>().filesDir
        return (1..3).map { slot ->
            val f = File(dir, "save_slot" + slot + ".json")
            var day = 0; var scen = ""
            if (f.exists()) runCatching {
                val raw = f.readText()
                // Ohne Regex: indexOf-basiert (keine Escape-Probleme)
                val dayKey = "\"day\":"
                val dayStart = raw.indexOf(dayKey)
                if (dayStart >= 0) {
                    val numStart = dayStart + dayKey.length
                    val numEnd = raw.indexOf(',', numStart).let { if (it < 0) raw.indexOf('}', numStart) else it }
                    if (numEnd > numStart) day = raw.substring(numStart, numEnd).trim().filter { it.isDigit() || it == '-' }.toIntOrNull() ?: 0
                }
                val scenKey = "\"scenarioId\":\""
                val scenStart = raw.indexOf(scenKey)
                if (scenStart >= 0) {
                    val scenEnd = raw.indexOf('"', scenStart + scenKey.length)
                    if (scenEnd > scenStart) scen = raw.substring(scenStart + scenKey.length, scenEnd)
                }
            }
            SaveSlot("Slot " + slot, f, f.exists(), day, scen)
        }
    }

    fun saveToSlot(slot: Int) {
        state?.let { st ->
            runCatching {
                File(getApplication<Application>().filesDir, "save_slot" + slot + ".json")
                    .writeText(GameEngine.save(st))
            }
        }
    }

    fun loadFromSlot(slot: Int): Boolean {
        val f = File(getApplication<Application>().filesDir, "save_slot" + slot + ".json")
        if (!f.exists()) return false
        return runCatching { GameEngine.load(f.readText()) }.map { loaded ->
            state = loaded
            selectedHeroId = loaded.heroes.firstOrNull { it.owner == loaded.activePlayer && it.alive }?.id
            overlay = Overlay.None
            true
        }.getOrDefault(false)
    }

    private val contentFile: File
        get() = File(getApplication<Application>().filesDir, "content-pack.json")

    private fun campaignFile(id: String): File =
        File(getApplication<Application>().filesDir, "campaign_$id.json")

    private val dynastyFile: File
        get() = File(getApplication<Application>().filesDir, "dynasty.json")

    // ------------------------------------------------------------
    //  Content-Pack
    // ------------------------------------------------------------

    override fun onCleared() {
        lan.stopAll()
        Sfx.release()
        super.onCleared()
    }

    private fun loadContent(): GameContent {
        val ctx = getApplication<Application>()
        var pack = GameContent.default().pack

        // 1) gebündelte Erweiterungen aus den APK-Assets (content-packs/*.json)
        runCatching {
            val names = ctx.assets.list("content-packs") ?: emptyArray()
            names.filter { it.endsWith(".json") }.sorted().forEach { name ->
                ctx.assets.open("content-packs/$name").bufferedReader().use { reader ->
                    pack = ContentPacks.merge(pack, GameContent.fromJson(reader.readText()).pack)
                }
            }
        }

        // 2) importierter Pack (höchste Priorität)
        val file = File(ctx.filesDir, "content-pack.json")
        if (file.exists()) {
            runCatching {
                pack = ContentPacks.merge(pack, GameContent.fromJson(file.readText()).pack)
            }
        }
        return GameContent(pack)
    }

    /** Importiert einen Content-Pack (JSON) per SAF-Uri und startet neu. */
    fun importContentPack(uri: Uri): String? {
        return runCatching {
            val ctx = getApplication<Application>()
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                contentFile.outputStream().use { output -> input.copyTo(output) }
            }
            val raw = contentFile.readText()
            val pack = GameContent.fromJson(raw) // Validierung
            content = GameContent(ContentPacks.merge(GameContent.default().pack, pack.pack))
            state = null
            overlay = Overlay.None
            battleResultMsg = null
            campaignOutcome = null
            pack.pack.name.ifEmpty { pack.pack.packId }
        }.getOrElse {
            contentFile.delete()
            "Import fehlgeschlagen: ${it.message}"
        }
    }

    fun resetContentPack() {
        contentFile.delete()
        content = loadContent()   // zurück auf Basis-Pack + gebündelte Assets
        state = null
        overlay = Overlay.None
    }

    fun hasCustomPack(): Boolean = contentFile.exists()

    // ------------------------------------------------------------
    //  Partie starten / laden
    // ------------------------------------------------------------

    fun newGame(scenarioId: String) {
        dynGameClosed = false
        val s = GameEngine.newGame(content, scenarioId, dynasty = dynastyForGame())
        state = s
        selectedHeroId = s.heroes.firstOrNull { it.owner == s.activePlayer }?.id
        overlay = Overlay.None
        battleResultMsg = null
        campaignOutcome = null
        persist()
    }

    /** Freie Partie auf einer Zufallskarte starten. */
    fun startRandomGame(opts: ScenarioGen.Options) {
        dynGameClosed = false
        val rng = Random(System.currentTimeMillis())
        val scenario = ScenarioGen.generate(content, opts, rng)
        val s = GameEngine.newGameFromScenario(content, scenario, dynasty = dynastyForGame())
        state = s
        selectedHeroId = s.heroes.firstOrNull { it.owner == s.activePlayer }?.id
        overlay = Overlay.None
        battleResultMsg = null
        campaignOutcome = null
        persist()
    }

    // ------------------------------------------------------------
    //  Kampagnen
    // ------------------------------------------------------------

    fun campaignProgress(campaignId: String): CampaignSystem.CampaignProgress? {
        val f = campaignFile(campaignId)
        if (!f.exists()) return null
        return runCatching { CampaignSystem.progressFromJson(f.readText()) }.getOrNull()
    }

    fun startCampaignMission(campaignId: String, missionIndex: Int? = null): Boolean {
        val progress = campaignProgress(campaignId)
        val idx = missionIndex ?: progress?.mission ?: 0
        val carry = progress?.heroes ?: emptyList()
        dynGameClosed = false
        val s = CampaignSystem.startMission(content, campaignId, idx, carry, dynasty = dynastyForGame()) ?: return false
        state = s
        selectedHeroId = s.heroes.firstOrNull { it.owner == s.activePlayer }?.id
        overlay = Overlay.None
        battleResultMsg = null
        campaignOutcome = null
        persist()
        return true
    }

    private fun saveCampaignProgress(p: CampaignSystem.CampaignProgress) {
        runCatching { campaignFile(p.campaignId).writeText(CampaignSystem.progressToJson(p)) }
    }

    /** Nach Sieg: Kampagnen-Fortschritt extrahieren und speichern. */
    fun handleCampaignOutcome() {
        val s = state ?: return
        if (s.winner == null || campaignOutcome != null) return
        val progress = CampaignSystem.extractProgress(s, content) ?: return
        saveCampaignProgress(progress)
        campaignOutcome = CampaignSystem.CampaignOutcome(
            campaignId = progress.campaignId,
            nextMission = progress.mission,
            finished = progress.finished,
            outro = CampaignSystem.outroText(content, progress.campaignId, s.campaignMission)
        )
    }

    fun nextCampaignMission() {
        val outcome = campaignOutcome ?: return
        campaignOutcome = null
        closeDynastyGame()
        dynGameClosed = false
        startCampaignMission(outcome.campaignId, outcome.nextMission)
    }

    fun hasSave(): Boolean = saveFile.exists()

    fun deleteSave() {
        saveFile.delete()
    }

    fun resetCampaignProgress() {
        val ctx = getApplication<Application>()
        ctx.filesDir.listFiles { f -> f.name.startsWith("campaign_") }?.forEach { it.delete() }
    }

    fun quitToTitle() {
        closeDynastyGame()
        state = null
        overlay = Overlay.None
        battleResultMsg = null
        campaignOutcome = null
    }

    /** Partie-Abschluss in die Dynastie buchen (einmalig). */
    fun closeDynastyGame() {
        val s = state ?: return
        if (dynGameClosed) return
        val winner = s.winner ?: return
        val won = s.players[winner].isHuman
        dynasty = DynastySystem.applyEndOfGame(s.dynasty ?: dynasty.copy(appliesToPlayer = 0), won, s.day)
        runCatching { dynastyFile.writeText(DynastySystem.toJson(dynasty)) }
        dynGameClosed = true
    }

    private fun dynastyForGame(): Dynasty = dynasty.copy(appliesToPlayer = 0)

    fun levelDynastyTalent(talentId: String) {
        dynasty = DynastySystem.levelTalent(dynasty, talentId)
        runCatching { dynastyFile.writeText(DynastySystem.toJson(dynasty)) }
    }

    // ------------------------------------------------------------
    //  Szenario-Export / -Import (Map-Austausch)
    // ------------------------------------------------------------

    /** Erzeugt das JSON eines Zufalls-Szenarios nach den Optionen (fuer Export). */
    fun buildExportJson(opts: ScenarioGen.Options): String {
        val rng = Random(System.currentTimeMillis())
        val scenario = ScenarioGen.generate(content, opts, rng)
        return ScenarioIo.toJson(scenario)
    }

    /**
     * Importiert ein Szenario-JSON und startet sofort eine Partie damit.
     * Rueckgabe: null = Erfolg, sonst Fehlermeldung.
     */
    fun importScenario(uri: Uri): String? {
        return runCatching {
            val raw = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                it.bufferedReader().readText()
            } ?: return "Datei konnte nicht gelesen werden."
            val scenario = ScenarioIo.fromJson(content, raw)
                ?: return "Ungueltiges Szenario (Fraktionen/Helden fehlen oder Format falsch)."
            dynGameClosed = false
            val st = GameEngine.newGameFromScenario(content, scenario, dynasty = dynastyForGame())
            state = st
            selectedHeroId = st.heroes.firstOrNull { it.owner == st.activePlayer }?.id
            overlay = Overlay.None
            battleResultMsg = null
            campaignOutcome = null
            null
        }.getOrElse { "Import fehlgeschlagen: " + it.message }
    }

    fun resetDynasty() {
        dynasty = Dynasty()
        runCatching { dynastyFile.writeText(DynastySystem.toJson(dynasty)) }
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
        if (netRole == NetRole.HOST && lastClientAddr != null) broadcastState()
        // Dynastie-Snapshot aus der Partie zurück ins Profil spiegeln
        state?.dynasty?.let { snap ->
            if (snap != dynasty) {
                dynasty = snap
                runCatching { dynastyFile.writeText(DynastySystem.toJson(dynasty)) }
            }
        }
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
        Sfx.click()
        state = moved
        if (netRole == NetRole.CLIENT) sendClientCommand("MOVE|" + heroId + "|" + x + "|" + y)
        afterBattleAction()
        persist()
    }

    fun endDay() {
        val s = state ?: return
        if (s.battle != null || s.winner != null) return
        if (netRole == NetRole.CLIENT && s.activePlayer != 1) return
        if (netRole == NetRole.CLIENT && s.activePlayer != 1) return
        var next = GameEngine.endTurn(s, content)
        next.heroes.firstOrNull { it.owner == next.activePlayer && it.alive && it.army.isNotEmpty }?.let {
            selectedHeroId = it.id
        }
        state = next
        if (netRole == NetRole.CLIENT) {
            sendClientCommand("ENDDAY")
        } else if (next.winner != null) {
            handleCampaignOutcome()
            closeDynastyGame()
        }
        persist()
    }

    // ------------------------------------------------------------
    //  Stadt & Helden
    // ------------------------------------------------------------

    fun build(townId: String, buildingId: String) {
        val s = state ?: return
        Sfx.build()
        state = GameEngine.build(s, content, townId, buildingId)
        persist()
    }

    fun hireCreatures(townId: String, creatureId: String, count: Int) {
        val s = state ?: return
        Sfx.coin()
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

    fun sellResources(townId: String, res: Resource, count: Int) {
        val s = state ?: return
        state = GameEngine.sellResources(s, content, townId, res, count)
        persist()
    }

    fun buyResources(townId: String, res: Resource, count: Int) {
        val s = state ?: return
        state = GameEngine.buyResources(s, content, townId, res, count)
        persist()
    }

    fun sendCaravan(fromTownId: String, toTownId: String, stackIndex: Int) {
        val s = state ?: return
        state = GameEngine.sendCaravan(s, content, fromTownId, toTownId, stackIndex)
        persist()
    }

    /** Handel: Gewaehlte Helden in der Stadt (UI-State). */
    var tradeFromId by mutableStateOf<String?>(null)
    var tradeToId by mutableStateOf<String?>(null)

    fun heroesInTown(townId: String): List<com.eldoria.warlords.core.HeroInstance> {
        val st = state ?: return emptyList()
        return GameEngine.heroesInTown(st, townId)
    }

    fun transferCreatureHeroToHero(townId: String, fromId: String, toId: String, stackIndex: Int, count: Int) {
        val st = state ?: return
        state = GameEngine.transferCreatureHeroToHero(st, content, townId, fromId, toId, stackIndex, count)
        persist()
    }

    fun transferArtifact(townId: String, fromId: String, toId: String, artifactId: String) {
        val st = state ?: return
        state = GameEngine.transferArtifact(st, content, townId, fromId, toId, artifactId)
        persist()
    }

    /** ALLE Aufwertungsoptionen eines Stacks (verzweigte Upgrades). */
    fun stackUpgradeOptions(townId: String, heroId: String?, stackIndex: Int): List<Pair<com.eldoria.warlords.core.CreatureDef, Map<Resource, Int>>> =
        GameEngine.stackUpgradeOptions(state ?: return emptyList(), content, townId, heroId, stackIndex)

    fun upgradeStackChoice(townId: String, heroId: String?, stackIndex: Int, upId: String) {
        val st = state ?: return
        state = GameEngine.upgradeStack(st, content, townId, heroId, stackIndex, upId)
        persist()
    }

    fun upgradeStack(townId: String, heroId: String?, stackIndex: Int) {
        val st = state ?: return
        state = GameEngine.upgradeStack(st, content, townId, heroId, stackIndex)
        persist()
    }

    fun chooseLevelUp(heroId: String, skillId: String) {
        val s = state ?: return
        state = GameEngine.chooseLevelUp(s, content, heroId, skillId)
        persist()
    }

    /** K3-19: Attribut-Bonus des Level-Ups waehlen. */
    fun chooseLevelUpStat(heroId: String, statCode: String) {
        val s = state ?: return
        state = GameEngine.chooseLevelUpStat(s, heroId, statCode)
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
            val summary = if (b.winner == 0) "Sieg! " else "Niederlage. "
            if (b.winner == 0) Sfx.win() else Sfx.loss()
            battleResultMsg = summary + (b.log.lastOrNull() ?: "")
        }
    }

    fun battleAttack(stackId: Int, targetId: Int) {
        val s = state ?: return
        Sfx.battle()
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

    fun battleFlee() {
        val s = state ?: return
        state = CombatEngine.attackerFlee(s, content)
        afterBattleAction()
        persist()
    }

    /** K1-14: Loesegeld der aktuellen Angreifer-Armee (0 = nicht verfuegbar). */
    fun battleCapitulationCost(): Int =
        state?.battle?.let { CombatEngine.capitulationCost(it, content) } ?: 0

    fun battleCapitulate() {
        val s = state ?: return
        state = CombatEngine.attackerCapitulate(s, content)
        afterBattleAction()
        persist()
    }

    fun battleAutoResolve() {
        val s = state ?: return
        Sfx.battle()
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
            if (state?.winner != null) {
                handleCampaignOutcome()
                closeDynastyGame()
            }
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
            it.alive && it.owner == s.activePlayer && it.pendingLevelUps > 0 &&
                (it.levelUpChoices.isNotEmpty() || it.levelUpStatChoices.isNotEmpty())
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
