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
                    listOf(Color(0xFF2e2417), Color(0xFF1b140e), Color(0xFF0d0b08))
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
        Spacer(Modifier.height(28.dp))
        Text("⚔️", fontSize = 52.sp)
        Text(
            "ELDORIA",
            fontSize = 44.sp, fontWeight = FontWeight.Black,
            style = androidx.compose.ui.text.TextStyle(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFF6D97B), Color(0xFFB0761f), Color(0xFF8a5a12))
                )
            )
        )
        Text(
            "WARLORDS", color = Color(0xFFc9a34a), fontSize = 22.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 8.sp
        )
        Text(
            L("tagline"),
            color = Color(0xFFa89877), fontSize = 11.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
        )
        Text(
            "" + vm.content.factions.size + (if (vm.settings.language == "en") " factions · " else " Fraktionen · ") +
                vm.content.scenarios.size + (if (vm.settings.language == "en") " scenarios · " else " Szenarien · ") +
                vm.content.pack.campaigns.size + (if (vm.settings.language == "en") " campaigns" else " Kampagnen"),
            color = Color(0xFF8a7a5f), fontSize = 10.sp
        )

        Spacer(Modifier.weight(1f))

        MenuButton(L("singleplayer"), L("singleplayer_sub"), onSingle, big = true)
        MenuButton(L("dynasty"), L("dynasty_sub"), onDynasty, big = true)
        MenuButton(L("multiplayer"), L("multiplayer_sub"), onMulti, big = true)
        MenuButton(L("options"), L("options_sub"), onOptions, big = true)

        if (vm.hasSave()) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { vm.loadGame() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF8fb58f))
            ) { Text("↺  Letzte Partie fortsetzen", fontSize = 14.sp) }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            "v0.5 · Kotlin-Engine · Content: ${vm.content.pack.name.ifEmpty { vm.content.pack.packId }}" +
                if (vm.hasCustomPack()) " 📦" else "",
            color = Color(0xFF6b6355), fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 10.dp)
        )
    }
}

@Composable
private fun MenuButton(title: String, subtitle: String, onClick: () -> Unit, big: Boolean = false) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(listOf(Color(0xFF3a2f1e), Color(0xFF2a2013)))
            )
            .border(1.dp, Color(0xFF6b5426), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = if (big) 14.dp else 10.dp)
    ) {
        Text(title, color = Color(0xFFe8b64c), fontSize = if (big) 18.sp else 15.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Color(0xFFa89877), fontSize = 11.sp)
    }
}

// ============================================================
//  Einzelspieler
// ============================================================

@Composable
private fun SinglePlayerScreen(vm: GameViewModel, onBack: () -> Unit, onRandom: () -> Unit) {
    SubScreen(title = "⚔️ Einzelspieler", onBack = onBack) {
        item { SectionLabel("📖 Kampagnen") }
        items(vm.content.pack.campaigns, key = { "c" + it.id }) { camp ->
            CampaignCard(vm, camp.id, compact = false)
        }
        item { SectionLabel("🗺 Szenarien") }
        items(
            vm.content.pack.scenarios.filter { it.players.count { p -> p.isHuman } <= 1 },
            key = { it.id }
        ) { scenario ->
            ScenarioCard(vm, scenario) { vm.newGame(scenario.id) }
        }
        item { SectionLabel("🎲 Eigenes Spiel") }
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF241c13))
                    .border(1.dp, Color(0xFF6b5426), RoundedCornerShape(12.dp))
                    .clickable(onClick = onRandom)
                    .padding(14.dp)
            ) {
                Text("🎲 Zufallskarte", color = Color(0xFFe8b64c), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Fraktion, Gegner und Kartengröße frei wählen – jedes Mal ein neues Eldoria.",
                    color = Color(0xFFcbbfa5), fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    "Variationen: ${vm.content.factions.size} Fraktionen × 3 Kartengrößen × bis zu 3 KI-Gegner",
                    color = Color(0xFFa89877), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)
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
    SubScreen(title = "👥 Mehrspieler (Hotseat)", onBack = onBack) {
        item {
            Text(
                "Zwei Spieler am selben Gerät: Das Spiel wechselt beim Zugwechsel automatisch den Blick auf die eigene Karte, Ressourcen und Helden.",
                color = Color(0xFFa89877), fontSize = 11.sp, modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        // ---------- MP-Optionen ----------
        item {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF241c13))
                    .padding(12.dp)
            ) {
                Text("👥 Hotseat", color = Color(0xFFe8b64c), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Zwei Spieler am selben Gerät: Beim Zugwechsel übernimmt das Spiel automatisch die Sicht des anderen (Karte, Ressourcen, Helden).",
                    color = Color(0xFFcbbfa5), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1a1610))
                    .border(1.dp, Color(0xFF3a2f22), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text("🌐 Online-Multiplayer", color = Color(0xFFa89877), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    "In Entwicklung: P2P über WLAN/Hotspot (UDP), Dynastie-Rangliste. Hotseat ist heute voll spielbar.",
                    color = Color(0xFF8a7a5f), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        item { SectionLabel("🗺 Hotseat-Szenarien") }
        if (hotseatScenarios.isEmpty()) {
            item { Text("— keine vorhanden —", color = Color(0xFFa89877), fontSize = 11.sp) }
        }
        items(hotseatScenarios, key = { it.id }) { scenario ->
            ScenarioCard(vm, scenario) { vm.newGame(scenario.id) }
        }
        item { SectionLabel("🎲 Eigenes Spiel") }
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF241c13))
                    .border(1.dp, Color(0xFF6b5426), RoundedCornerShape(12.dp))
                    .clickable(onClick = onRandom)
                    .padding(14.dp)
            ) {
                Text("🎲 Zufallskarte (Hotseat)", color = Color(0xFFe8b64c), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Beide Spieler wählen ihre Fraktion – dazu bis zu 2 KI-Gegner.",
                    color = Color(0xFFcbbfa5), fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)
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
                exportMsg = "✓ Karte exportiert"
            }.getOrElse { exportMsg = "Export fehlgeschlagen: " + it.message }
        }
    }

    val maxAi = if (hotseat) 2 else 3

    SubScreen(title = if (hotseat) "🎲 Zufallskarte – Hotseat" else "🎲 Zufallskarte", onBack = onBack) {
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
            Button(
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
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7a5c1f)),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Text(" ▶ Partie starten ", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { exportLauncher.launch("eldoria-map.json") }) {
                Text("📤 Karte als JSON exportieren (teilen/bearbeiten)", fontSize = 11.sp, color = Color(0xFFcbbfa5))
            }
            exportMsg?.let { Text(it, color = Color(0xFF8fb58f), fontSize = 11.sp) }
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
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSel) Color(0xFF4a3b22) else Color(0xFF241c13))
                    .border(
                        2.dp,
                        if (isSel) Color(0xFFe8b64c) else Color(0xFF3a2f22),
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelect(entry.key) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(pal.primary)
                        .border(1.dp, pal.secondary, CircleShape)
                        .fillMaxWidth(0.4f)
                )
                Text(
                    entry.value.name, fontSize = 12.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSel) Color(0xFFe8b64c) else Color(0xFFcbbfa5),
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
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF4a3b22) else Color(0xFF241c13))
            .border(1.dp, if (selected) Color(0xFFe8b64c) else Color(0xFF3a2f22), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = if (tall) 8.dp else 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text, fontSize = 12.sp, textAlign = TextAlign.Center,
            color = if (selected) Color(0xFFe8b64c) else Color(0xFFcbbfa5),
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
        uri?.let { importMsg = vm.importScenario(it) ?: "✓ Szenario geladen – Partie läuft!" }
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
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF241c13)).padding(12.dp),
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
                    color = Color(0xFF8a7a5f), fontSize = 10.sp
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
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF241c13)).padding(12.dp)
            ) {
                Text("Eldoria Warlords v0.5", color = Color(0xFFe8b64c), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Engine: reines Kotlin (hexbasiert, rundenweise, deterministisch) · UI: Jetpack Compose · " +
                        "Grafik: Vektor-2.5D · Content: ${vm.content.factions.size} Fraktionen, " +
                        "${vm.content.pack.creatures.size} Kreaturen, ${vm.content.pack.heroes.size} Helden, " +
                        "${vm.content.scenarios.size} Szenarien, ${vm.content.pack.campaigns.size} Kampagnen",
                    color = Color(0xFFa89877), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    "GitHub: Herbertkickelt/EldoriaWarlords – CI baut bei jedem Push die APK.",
                    color = Color(0xFF8a7a5f), fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Spielstand löschen?") },
            text = { Text("Die laufende Partie wird unwiderruflich entfernt.", color = Color(0xFFe8dcc0)) },
            confirmButton = {
                TextButton(onClick = { vm.deleteSave(); confirmDelete = false }) {
                    Text("Löschen", color = Color(0xFFc56a4a))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Abbrechen") }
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
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF241c13)).padding(12.dp)
    ) {
        Text(title, color = Color(0xFFe8dcc0), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Color(0xFFa89877), fontSize = 11.sp, modifier = Modifier.padding(vertical = 4.dp))
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (danger) Color(0xFF6b2a1f) else Color(0xFF4a3b22)
            )
        ) { Text(action, fontSize = 12.sp) }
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
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF241c13)).padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(camp.name, color = Color(0xFFe8b64c), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (progress?.finished == true) {
                Text("  ✅", fontSize = 12.sp)
            }
        }
        if (mission != null) {
            Text(
                "Mission ${missionIdx + 1}/${camp.missions.size}: " +
                    (vm.content.scenarios[mission.scenarioId]?.name ?: mission.scenarioId),
                color = Color(0xFFcbbfa5), fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)
            )
            if (!compact && mission.intro.isNotBlank()) {
                Text(mission.intro, color = Color(0xFFa89877), fontSize = 10.sp,
                    maxLines = 3, modifier = Modifier.padding(top = 4.dp))
            }
            Button(
                onClick = { vm.startCampaignMission(camp.id, missionIdx) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7a5c1f)),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) { Text(" ▶ Mission ${missionIdx + 1} starten ", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        } else {
            Text("Alle Missionen gespielt.", color = Color(0xFFa89877), fontSize = 11.sp)
        }
        if ((progress?.mission ?: 0) > 0) {
            TextButton(onClick = { vm.startCampaignMission(camp.id, 0) }) {
                Text("↺ Von vorn beginnen", fontSize = 11.sp, color = Color(0xFFcbbfa5))
            }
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
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF241c13)).padding(12.dp)
    ) {
        Text(scenario.name, color = Color(0xFFe8b64c), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(scenario.description, color = Color(0xFFcbbfa5), fontSize = 11.sp,
            maxLines = 3, modifier = Modifier.padding(vertical = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val humans = scenario.players.count { it.isHuman }
            Text(
                "🗺 ${scenario.mapW}×${scenario.mapH} · 👥 ${scenario.players.size} Spieler" +
                    if (humans >= 2) " · 👥👥 Hotseat" else "",
                color = Color(0xFFa89877), fontSize = 11.sp
            )
        }
        Button(
            onClick = onStart,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7a5c1f)),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text(" ▶ Partie starten ", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
internal fun SectionLabel(title: String) {
    Text(
        title, color = Color(0xFFc9a34a), fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun SubScreen(title: String, onBack: () -> Unit, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("‹ Zurück", fontSize = 13.sp, color = Color(0xFFcbbfa5)) }
            Text(title, color = Color(0xFFe8b64c), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn(Modifier.fillMaxSize(), content = content)
    }
}


@Composable
private fun ToggleRow(label: String, checked: Boolean, onText: String, offText: String, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFFe8dcc0), fontSize = 13.sp, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (checked) Color(0xFF4a6b3a) else Color(0xFF3a2f22))
                .border(1.dp, if (checked) Color(0xFF8fb58f) else Color(0xFF6b6355), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(
                if (checked) onText else offText,
                color = if (checked) Color(0xFFd8f0d8) else Color(0xFFa89877),
                fontSize = 11.sp, fontWeight = FontWeight.Bold
            )
        }
    }
}
