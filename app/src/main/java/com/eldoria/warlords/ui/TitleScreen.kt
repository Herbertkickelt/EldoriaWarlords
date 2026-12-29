package com.eldoria.warlords.ui

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.CampaignSystem
import com.eldoria.warlords.core.ScenarioGen

// ============================================================
//  Navigation im Hauptmenü
// ============================================================

private sealed interface TitleNav {
    data object Root : TitleNav
    data object Single : TitleNav
    data object Multi : TitleNav
    data object Options : TitleNav
    data object Dynasty : TitleNav
    data class RandomSetup(val hotseat: Boolean) : TitleNav
}

@Composable
fun TitleScreen(vm: GameViewModel) {
    var nav by remember { mutableStateOf<TitleNav>(TitleNav.Root) }

    Column(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(BgDeep, BgDeep)
                )
            )
    ) {
        when (val n = nav) {
            is TitleNav.Root -> RootMenu(vm, onSingle = { nav = TitleNav.Single },
                onMulti = { nav = TitleNav.Multi }, onOptions = { nav = TitleNav.Options },
                onDynasty = { nav = TitleNav.Dynasty })
            is TitleNav.Single -> SinglePlayerScreen(vm, onBack = { nav = TitleNav.Root },
                onRandom = { nav = TitleNav.RandomSetup(false) })
            is TitleNav.Multi -> MultiplayerScreen(vm, onBack = { nav = TitleNav.Root },
                onRandom = { nav = TitleNav.RandomSetup(true) })
            is TitleNav.Options -> OptionsScreen(vm, onBack = { nav = TitleNav.Root })
            is TitleNav.Dynasty -> DynastyScreen(vm, onBack = { nav = TitleNav.Root })
            is TitleNav.RandomSetup -> RandomSetupScreen(vm, hotseat = n.hotseat, onBack = { nav = TitleNav.Root })
        }
    }
}

// ============================================================
//  Hauptmenü
// ============================================================

@Composable
private fun RootMenu(vm: GameViewModel, onSingle: () -> Unit, onMulti: () -> Unit, onOptions: () -> Unit, onDynasty: () -> Unit) {
    val L = { key: String -> com.eldoria.warlords.core.L.t(vm.settings.language, key) }
    MenuBackdrop()
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        GameIcon(GI.SWORDS, 46.dp, tint = Gold)
        Text(
            "ELDORIA",
            fontSize = 42.sp, fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Serif, letterSpacing = 3.sp,
            style = androidx.compose.ui.text.TextStyle(
                brush = Brush.verticalGradient(listOf(GoldLight, Gold, GoldDark))
            )
        )
        Text(
            "WARLORDS", color = TextDim, fontSize = 19.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 9.sp,
            fontFamily = FontFamily.Serif
        )
        Text(
            L("tagline"),
            color = TextDim, fontSize = 11.sp, textAlign = TextAlign.Center,
            fontFamily = FontFamily.Serif,
            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
        )
        Text(
            "" + vm.content.factions.size + (if (vm.settings.language == "en") " factions · " else " Fraktionen · ") +
                vm.content.scenarios.size + (if (vm.settings.language == "en") " scenarios · " else " Szenarien · ") +
                vm.content.pack.campaigns.size + (if (vm.settings.language == "en") " campaigns" else " Kampagnen"),
            color = TextMuted, fontSize = 10.sp
        )

        Spacer(Modifier.weight(1f))

        MenuButton(L("singleplayer"), L("singleplayer_sub"), onSingle, icon = GI.CAMPAIGN, big = true)
        MenuButton(L("dynasty"), L("dynasty_sub"), onDynasty, icon = GI.CROWN, big = true)
        MenuButton(L("multiplayer"), L("multiplayer_sub"), onMulti, icon = GI.FLAG, big = true)
        MenuButton(L("options"), L("options_sub"), onOptions, icon = GI.OPTIONS, big = true)

        if (vm.hasSave()) {
            Spacer(Modifier.height(10.dp))
            var showSlotDialog by remember { mutableStateOf(false) }
            OrnateButton(
                "Letzte Partie fortsetzen",
                onClick = { showSlotDialog = true },
                modifier = Modifier.fillMaxWidth(),
                icon = GI.REFRESH,
                accent = Positive
            )
            if (showSlotDialog) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showSlotDialog = false },
                    title = { androidx.compose.material3.Text("Spielstand wählen", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            vm.saveSlots().filter { it.exists }.forEach { slot ->
                                Card(
                                    Modifier.fillMaxWidth().clickable {
                                        vm.loadFromSlot(slot.name.takeLast(1).toInt())
                                        showSlotDialog = false
                                    }.padding(8.dp),
                                    colors = androidx.compose.material3.CardDefaults.cardColors(
                                        containerColor = Color(0xFF2A323D)
                                    )
                                ) {
                                    Column(Modifier.padding(8.dp)) {
                                        Text(
                                            slot.name + "  ·  Tag " + slot.day,
                                            color = Color(0xFFe8b64c), fontSize = 14.sp, fontWeight = FontWeight.Bold
                                        )
                                        if (slot.scenario.isNotBlank()) {
                                            Text(
                                                vm.content.scenarios[slot.scenario]?.name ?: slot.scenario,
                                                color = Color(0xFFa89877), fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                            if (vm.saveSlots().none { it.exists }) {
                                Text("Keine Spielstände vorhanden.", color = Color(0xFFa89877), fontSize = 12.sp)
                            }
                        }
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = { showSlotDialog = false }) {
                            Text("Abbrechen")
                        }
                    }
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            "v0.5 · Kotlin-Engine · Content: ${vm.content.pack.name.ifEmpty { vm.content.pack.packId }}" +
                if (vm.hasCustomPack()) " +" else "",
            color = TextMuted, fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 10.dp)
        )
    }
}

@Composable
private fun MenuButton(title: String, subtitle: String, onClick: () -> Unit, icon: GI? = null, big: Boolean = false) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(EldoriaShapes.large)
            .background(
                Brush.horizontalGradient(
                    listOf(if (pressed) BgPanelLight else BgPanelTop, if (pressed) BgPanelLight else BgPanelBottom)
                )
            )
            .ornate(corner = 12.dp)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = if (big) 12.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) GameIcon(icon, if (big) 26.dp else 20.dp)
        Column {
            Text(
                title, color = GoldLight, fontSize = if (big) 17.sp else 14.sp,
                fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, letterSpacing = 0.5.sp
            )
            Text(subtitle, color = TextDim, fontSize = 11.sp)
        }
    }
}

// ============================================================
//  Einzelspieler
// ============================================================

@Composable
private fun SinglePlayerScreen(vm: GameViewModel, onBack: () -> Unit, onRandom: () -> Unit) {
    SubScreen(title = "Einzelspieler", onBack = onBack) {
        item { SectionLabel("📖 Kampagnen") }
        items(vm.content.pack.campaigns, key = { "c" + it.id }) { camp ->
            CampaignCard(vm, camp.id, compact = false)
        }
        item { SectionLabel("Szenarien") }
        items(
            vm.content.pack.scenarios.filter { it.players.count { p -> p.isHuman } <= 1 },
            key = { it.id }
        ) { scenario ->
            ScenarioCard(vm, scenario) { vm.newGame(scenario.id) }
        }
        item { SectionLabel("Eigenes Spiel") }
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(EldoriaShapes.medium)
                    .background(BgPanelTop)
                    .ornate(corner = 8.dp, accent = Gold)
                    .clickable(onClick = onRandom)
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GameIcon(GI.DICE, 18.dp, tint = GoldLight)
                    Text("Zufallskarte", color = GoldLight, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                }
                Text(
                    "Fraktion, Gegner und Kartengröße frei wählen – jedes Mal ein neues Eldoria.",
                    color = TextMain, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    "Variationen: ${vm.content.factions.size} Fraktionen × 3 Kartengrößen × bis zu 3 KI-Gegner",
                    color = TextDim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

// ============================================================
//  Mehrspieler (Hotseat)
// ============================================================

@Composable
private fun MultiplayerScreen(vm: GameViewModel, onBack: () -> Unit, onRandom: () -> Unit) {
    val hotseatScenarios = vm.content.pack.scenarios.filter { it.players.count { p -> p.isHuman } >= 2 }
    SubScreen(title = "Mehrspieler · Hotseat", onBack = onBack) {
        item {
            Text(
                "Zwei Spieler am selben Gerät: Das Spiel wechselt beim Zugwechsel automatisch den Blick auf die eigene Karte, Ressourcen und Helden.",
                color = TextDim, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        // ---------- MP-Optionen ----------
        item {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    .clip(EldoriaShapes.medium)
                    .background(BgPanelTop)
                    .ornate(corner = 8.dp)
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GameIcon(GI.FLAG, 16.dp, tint = Gold)
                    Text("Hotseat", color = GoldLight, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                }
                Text(
                    "Zwei Spieler am selben Gerät: Beim Zugwechsel übernimmt das Spiel automatisch die Sicht des anderen (Karte, Ressourcen, Helden).",
                    color = TextMain, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    .clip(EldoriaShapes.medium)
                    .background(BgPanelTop)
                    .ornate(corner = 8.dp, ornaments = false, accent = Bronze)
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GameIcon(GI.LOCK, 16.dp, tint = TextDim)
                    Text("Online-Multiplayer", color = TextDim, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                }
                Text(
                    "In Entwicklung: P2P über WLAN/Hotspot (UDP), Dynastie-Rangliste. Hotseat ist heute voll spielbar.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        // ---------- LAN-Prototyp ----------
        item { SectionLabel("🌐 Online (LAN) — Prototyp") }
        item {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF241c13))
                    .border(1.dp, Color(0xFF6b5426), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Beide Geräte im selben WLAN. Spieler 1 erstellt die Partie (blaue Fraktion), Spieler 2 tritt bei (rote Fraktion).",
                    color = Color(0xFFa89877), fontSize = 11.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.startLanHost() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7a5c1f)),
                        modifier = Modifier.weight(1f)
                    ) { Text("🎮 Host", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { vm.startLanDiscovery() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4a3b22)),
                        modifier = Modifier.weight(1f)
                    ) { Text("🔍 Suchen", fontSize = 13.sp) }
                }
                if (vm.netStatus.isNotBlank()) {
                    Text(vm.netStatus, color = Color(0xFF8fb58f), fontSize = 11.sp)
                }
                vm.discoveredGames.forEach { game ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF2A323D))
                            .border(1.dp, Color(0xFF8fb58f), RoundedCornerShape(10.dp))
                            .clickable { vm.joinLanGame(game) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(game.name, color = Color(0xFFe8b64c), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(game.address.hostAddress ?: "?", color = Color(0xFFa89877), fontSize = 10.sp)
                        }
                        Text("▶ Beitreten", color = Color(0xFF8fb58f), fontSize = 12.sp)
                    }
                }
                Text(
                    "Prototyp: Helden-Bewegung & Tageswechsel werden synchronisiert. Kämpfe laufen auf dem Host-Gerät.",
                    color = Color(0xFF6b6355), fontSize = 10.sp
                )
            }
        }

        item { SectionLabel("Hotseat-Szenarien") }
        if (hotseatScenarios.isEmpty()) {
            item { Text("— keine vorhanden —", color = TextDim, fontSize = 11.sp) }
        }
        items(hotseatScenarios, key = { it.id }) { scenario ->
            ScenarioCard(vm, scenario) { vm.newGame(scenario.id) }
        }
        item { SectionLabel("Eigenes Spiel") }
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(EldoriaShapes.medium)
                    .background(BgPanelTop)
                    .ornate(corner = 8.dp, accent = Gold)
                    .clickable(onClick = onRandom)
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GameIcon(GI.DICE, 18.dp, tint = GoldLight)
                    Text("Zufallskarte · Hotseat", color = GoldLight, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                }
                Text(
                    "Beide Spieler wählen ihre Fraktion – dazu bis zu 2 KI-Gegner.",
                    color = TextMain, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

// ============================================================
//  Zufallskarten-Setup
// ============================================================

@Composable
private fun RandomSetupScreen(vm: GameViewModel, hotseat: Boolean, onBack: () -> Unit) {
    val factions = vm.content.factions.entries.toList()
    var p1 by remember { mutableStateOf(factions.firstOrNull()?.key ?: "sonnenbund") }
    var p2 by remember { mutableStateOf(factions.getOrNull(1)?.key ?: "aschenpakt") }
    var aiCount by remember { mutableStateOf(1) }
    var mapSize by remember { mutableStateOf("medium") }
    var difficulty by remember { mutableStateOf(0) }
    var exportMsg by remember { mutableStateOf<String?>(null) }
    val opts = ScenarioGen.Options(
        playerFaction = p1,
        secondPlayerFaction = if (hotseat) p2 else null,
        aiOpponents = aiCount,
        mapSize = mapSize,
        difficulty = difficulty
    )
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                vm.getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
                    it.write(vm.buildExportJson(opts).toByteArray())
                }
                exportMsg = "Karte exportiert"
            }.getOrElse { exportMsg = "Export fehlgeschlagen: " + it.message }
        }
    }

    val maxAi = if (hotseat) 2 else 3

    SubScreen(title = if (hotseat) "Zufallskarte · Hotseat" else "Zufallskarte", onBack = onBack) {
        item { SectionLabel(if (hotseat) "Fraktion Spieler 1" else "Deine Fraktion") }
        item { FactionChooser(factions, selected = p1) { p1 = it } }
        if (hotseat) {
            item { SectionLabel("Fraktion Spieler 2") }
            item { FactionChooser(factions, selected = p2) { p2 = it } }
        }
        item { SectionLabel("KI-Gegner") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (if (hotseat) 0..maxAi else 1..maxAi).forEach { n ->
                    ChoiceChip(
                        text = if (n == 0) "Ohne" else "$n",
                        selected = aiCount == n,
                        onClick = { aiCount = n }
                    )
                }
            }
        }
        item { SectionLabel("Kartengröße") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("small" to "Klein\n17×13", "medium" to "Mittel\n21×15", "large" to "Groß\n25×17").forEach { (id, label) ->
                    ChoiceChip(text = label, selected = mapSize == id, onClick = { mapSize = id }, tall = true)
                }
            }
        }
        item { SectionLabel("Schwierigkeit") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Normal", 1 to "Hart (+35 % Wächter)").forEach { (id, label) ->
                    ChoiceChip(text = label, selected = difficulty == id, onClick = { difficulty = id })
                }
            }
        }
        item {
            Spacer(Modifier.height(10.dp))
            OrnateButton(
                "Partie starten",
                onClick = {
                    vm.startRandomGame(
                        ScenarioGen.Options(
                            playerFaction = p1,
                            secondPlayerFaction = if (hotseat) p2 else null,
                            aiOpponents = aiCount,
                            mapSize = mapSize,
                            difficulty = difficulty
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                icon = GI.PLAY
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp).clickable { exportLauncher.launch("eldoria-map.json") }) {
                GameIcon(GI.EXPORT, 13.dp, tint = TextDim)
                Text("Karte als JSON exportieren (teilen/bearbeiten)", fontSize = 11.sp, color = TextDim)
            }
            exportMsg?.let { Text(it, color = Positive, fontSize = 11.sp) }
        }
    }
}

@Composable
private fun FactionChooser(
    factions: List<Map.Entry<String, com.eldoria.warlords.core.FactionDef>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val palette = com.eldoria.warlords.ui.factionPalette(selected)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        items(factions, key = { it.key }) { entry ->
            val pal = factionPalette(entry.key)
            val isSel = entry.key == selected
            Column(
                Modifier
                    .clip(EldoriaShapes.medium)
                    .background(if (isSel) BgPanelLight else BgPanelTop)
                    .ornate(corner = 8.dp, accent = if (isSel) GoldLight else Bronze)
                    .clickable { onSelect(entry.key) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PlayerEmblem(pal.primary, 26.dp, icon = GI.SHIELD)
                Text(
                    entry.value.name, fontSize = 12.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSel) GoldLight else TextMain,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit, tall: Boolean = false) {
    Column(
        Modifier
            .clip(EldoriaShapes.medium)
            .background(if (selected) BgPanelLight else BgPanelTop)
            .ornate(corner = 8.dp, accent = if (selected) GoldLight else Bronze)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = if (tall) 8.dp else 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text, fontSize = 12.sp, textAlign = TextAlign.Center,
            color = if (selected) GoldLight else TextMain,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

// ============================================================
//  Optionen
// ============================================================

@Composable
private fun OptionsScreen(vm: GameViewModel, onBack: () -> Unit) {
    var importMsg by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { importMsg = vm.importContentPack(it) }
    }
    val scenarioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { importMsg = vm.importScenario(it) ?: "Szenario geladen – Partie läuft!" }
    }

    val L = { key: String -> com.eldoria.warlords.core.L.t(vm.settings.language, key) }
    SubScreen(title = L("options"), onBack = onBack) {
        // ---------- Sprache ----------
        item { SectionLabel(L("language")) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(
                    text = L("german"),
                    selected = vm.settings.language == "de",
                    onClick = { vm.updateSettings { it.copy(language = "de") } }
                )
                ChoiceChip(
                    text = L("english"),
                    selected = vm.settings.language == "en",
                    onClick = { vm.updateSettings { it.copy(language = "en") } }
                )
            }
        }

        // ---------- Grafik ----------
        item { SectionLabel(L("graphics")) }
        item {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    .clip(EldoriaShapes.medium)
                    .background(BgPanelTop)
                    .ornate(corner = 8.dp, ornaments = false)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToggleRow(L("fancy"), vm.settings.fancyTerrain, L("on"), L("off")) {
                    vm.updateSettings { it.copy(fancyTerrain = it.fancyTerrain.not()) }
                }
                ToggleRow(L("animations"), vm.settings.animations, L("on"), L("off")) {
                    vm.updateSettings { it.copy(animations = it.animations.not()) }
                }
                ToggleRow(L("reachable"), vm.settings.showReachable, L("on"), L("off")) {
                    vm.updateSettings { it.copy(showReachable = it.showReachable.not()) }
                }
                ToggleRow(L("sound"), vm.settings.sound, L("on"), L("off")) {
                    vm.updateSettings { it.copy(sound = it.sound.not()) }
                }
                ToggleRow(L("music"), vm.settings.music, L("on"), L("off")) {
                    vm.updateSettings { it.copy(music = it.music.not()) }
                }
                Text(
                    if (vm.settings.language == "en")
                        "Tip: Disable nature details on large maps (41×29) for slow devices."
                    else
                        "Tipp: Natur-Details auf großen Karten (41×29) für langsame Geräte abschalten.",
                    color = TextMuted, fontSize = 10.sp
                )
            }
        }

        // ---------- Content ----------
        item { SectionLabel(L("content")) }
        item {
            OptionCard(
                title = if (vm.hasCustomPack()) "Content: ${vm.content.pack.name} (importiert)" else "Content: Standard + Erweiterungen",
                subtitle = "Content-Packs erweitern das Spiel um Fraktionen, Helden, Missionen und Kampagnen – ohne Update (CONTENT_PROMPT.md).",
                action = "📥 Content-Pack importieren",
                onAction = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
            )
        }
        if (vm.hasCustomPack()) {
            item {
                OptionCard(
                    title = "Standard-Content wiederherstellen",
                    subtitle = "Entfernt den importierten Pack (Basis + gebündelte Erweiterungen bleiben).",
                    action = "🗑 Import entfernen",
                    danger = true,
                    onAction = { vm.resetContentPack() }
                )
            }
        }

        item { SectionLabel("💾 Spielstand") }
        item {
            OptionCard(
                title = "Partie-Spielstand",
                subtitle = if (vm.hasSave()) "Automatisch gespeichert – Fortsetzen über das Hauptmenü." else "Kein Spielstand vorhanden.",
                action = "Spielstand löschen",
                danger = true,
                onAction = { confirmDelete = true }
            )
        }
        item {
            OptionCard(
                title = "Kampagnen-Fortschritt",
                subtitle = "Setzt alle Kampagnen auf Mission 1 zurück (Held-Übernahme wird gelöscht).",
                action = "Fortschritt zurücksetzen",
                danger = true,
                onAction = { vm.resetCampaignProgress() }
            )
        }

        item { SectionLabel("ℹ️ Info") }
        item {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    .clip(EldoriaShapes.medium)
                    .background(BgPanelTop)
                    .ornate(corner = 8.dp, ornaments = false)
                    .padding(12.dp)
            ) {
                Text("Eldoria Warlords v0.5", color = GoldLight, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                Text(
                    "Engine: reines Kotlin (hexbasiert, rundenweise, deterministisch) · UI: Jetpack Compose · " +
                        "Grafik: Vektor-2.5D · Content: ${vm.content.factions.size} Fraktionen, " +
                        "${vm.content.pack.creatures.size} Kreaturen, ${vm.content.pack.heroes.size} Helden, " +
                        "${vm.content.scenarios.size} Szenarien, ${vm.content.pack.campaigns.size} Kampagnen",
                    color = TextDim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    "GitHub: Herbertkickelt/EldoriaWarlords – CI baut bei jedem Push die APK.",
                    color = TextMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }

    if (confirmDelete) {
        EldoriaDialog(
            onDismissRequest = { confirmDelete = false },
            title = "Spielstand löschen?",
            icon = GI.TRASH,
            titleColor = Blood,
            content = {
                Text("Die laufende Partie wird unwiderruflich entfernt.", color = TextMain, fontSize = 13.sp)
            },
            buttons = {
                OrnateButton("Abbrechen", onClick = { confirmDelete = false }, accent = TextDim, modifier = Modifier.weight(1f))
                OrnateButton("Löschen", onClick = { vm.deleteSave(); confirmDelete = false }, accent = Blood, modifier = Modifier.weight(1f))
            }
        )
    }
}

@Composable
private fun OptionCard(
    title: String, subtitle: String, action: String,
    onAction: () -> Unit, danger: Boolean = false
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .clip(EldoriaShapes.medium)
            .background(BgPanelTop)
            .ornate(corner = 8.dp)
            .padding(12.dp)
    ) {
        Text(title, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        Text(subtitle, color = TextDim, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(vertical = 4.dp))
        OrnateButton(
            action, onClick = onAction,
            icon = if (danger) GI.TRASH else GI.PLUS,
            accent = if (danger) Blood else Gold
        )
    }
}

// ============================================================
//  Karten & Bausteine
// ============================================================

@Composable
private fun CampaignCard(vm: GameViewModel, campaignId: String, compact: Boolean) {
    val camp = vm.content.campaigns[campaignId] ?: return
    val progress = vm.campaignProgress(campaignId)
    val missionIdx = progress?.mission ?: 0
    val mission = camp.missions.getOrNull(missionIdx)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 5.dp)
            .clip(EldoriaShapes.medium)
            .background(BgPanelTop)
            .ornate(corner = 8.dp)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GameIcon(GI.BOOK, 16.dp, tint = Gold)
            Text(camp.name, color = GoldLight, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
            if (progress?.finished == true) {
                GameIcon(GI.CHECK, 14.dp, tint = Positive)
            }
        }
        if (mission != null) {
            Text(
                "Mission ${missionIdx + 1}/${camp.missions.size}: " +
                    (vm.content.scenarios[mission.scenarioId]?.name ?: mission.scenarioId),
                color = TextMain, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)
            )
            if (!compact && mission.intro.isNotBlank()) {
                Text(mission.intro, color = TextDim, fontSize = 10.sp, lineHeight = 13.sp,
                    maxLines = 3, modifier = Modifier.padding(top = 4.dp))
            }
            OrnateButton(
                "Mission ${missionIdx + 1} starten",
                onClick = { vm.startCampaignMission(camp.id, missionIdx) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                icon = GI.PLAY
            )
        } else {
            Text("Alle Missionen gespielt.", color = TextDim, fontSize = 11.sp)
        }
        if ((progress?.mission ?: 0) > 0) {
            Text(
                "↺ Von vorn beginnen",
                fontSize = 11.sp, color = TextDim,
                modifier = Modifier.padding(top = 6.dp).clickable { vm.startCampaignMission(camp.id, 0) }
            )
        }
    }
}

@Composable
private fun ScenarioCard(
    vm: GameViewModel,
    scenario: com.eldoria.warlords.core.ScenarioDef,
    onStart: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 5.dp)
            .clip(EldoriaShapes.medium)
            .background(BgPanelTop)
            .ornate(corner = 8.dp)
            .padding(12.dp)
    ) {
        Text(scenario.name, color = GoldLight, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        Text(scenario.description, color = TextMain, fontSize = 11.sp, lineHeight = 14.sp,
            maxLines = 3, modifier = Modifier.padding(vertical = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val humans = scenario.players.count { it.isHuman }
            GameIcon(GI.MAP, 12.dp, tint = TextDim)
            Text("${scenario.mapW}×${scenario.mapH}", color = TextDim, fontSize = 11.sp)
            GameIcon(GI.FLAG, 12.dp, tint = TextDim)
            Text("${scenario.players.size} Spieler", color = TextDim, fontSize = 11.sp)
            if (humans >= 2) Text("· Hotseat", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        OrnateButton(
            "Partie starten", onClick = onStart,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp), icon = GI.PLAY
        )
    }
}

@Composable
internal fun SectionLabel(title: String) {
    Row(
        Modifier.padding(top = 14.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            title.uppercase(), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif, letterSpacing = 1.5.sp
        )
        GoldDivider(Modifier.weight(1f))
    }
}

@Composable
private fun SubScreen(title: String, onBack: () -> Unit, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(BgDeep)) {
        Row(
            Modifier.fillMaxWidth().metalBar().padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrnateIconButton(GI.BACK, onClick = onBack)
            Text(
                title, color = GoldLight, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif, letterSpacing = 0.5.sp
            )
        }
        LazyColumn(Modifier.fillMaxSize(), content = content, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp))
    }
}


@Composable
private fun ToggleRow(label: String, checked: Boolean, onText: String, offText: String, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextMain, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .clip(EldoriaShapes.small)
                .background(if (checked) Positive.copy(alpha = 0.22f) else BgPanelTop)
                .border(1.dp, if (checked) Positive else Bronze, EldoriaShapes.small)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(
                if (checked) onText else offText,
                color = if (checked) Color(0xFFD8F0D8) else TextDim,
                fontSize = 11.sp, fontWeight = FontWeight.Bold
            )
        }
    }
}
