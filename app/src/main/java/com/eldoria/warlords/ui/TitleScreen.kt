package com.eldoria.warlords.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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

@Composable
fun TitleScreen(vm: GameViewModel) {
    var importMsg by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { importMsg = vm.importContentPack(it) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF2e2417), Color(0xFF1b140e), Color(0xFF0d0b08))
                )
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(20.dp))
        Text("⚔️", fontSize = 44.sp)
        Text(
            "ELDORIA",
            color = Color(0xFFe8b64c),
            fontSize = 38.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center
        )
        Text(
            "WARLORDS",
            color = Color(0xFFc9a34a),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 8.sp,
            textAlign = TextAlign.Center
        )
        Text(
            "Content: ${vm.content.pack.name.ifEmpty { vm.content.pack.packId }}" +
                if (vm.hasCustomPack()) " 📦 (importiert)" else "",
            color = Color(0xFFa89877), fontSize = 11.sp
        )

        LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {

            // ---------- Kampagnen ----------
            if (vm.content.pack.campaigns.isNotEmpty()) {
                item {
                    Text(
                        "📖 Kampagnen",
                        color = Color(0xFFc9a34a),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
                items(vm.content.pack.campaigns, key = { "camp_" + it.id }) { camp ->
                    val progress = vm.campaignProgress(camp.id)
                    val missionIdx = progress?.mission ?: 0
                    val mission = camp.missions.getOrNull(missionIdx)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF241c13))
                            .padding(12.dp)
                    ) {
                        Text(
                            camp.name,
                            color = Color(0xFFe8b64c),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (progress?.finished == true) {
                            Text(
                                "✅ Abgeschlossen – Replay ab Mission 1",
                                color = Color(0xFF8fb58f), fontSize = 11.sp
                            )
                        }
                        if (mission != null) {
                            Text(
                                "Mission ${missionIdx + 1}/${camp.missions.size}: " +
                                    (vm.content.scenarios[mission.scenarioId]?.name ?: mission.scenarioId),
                                color = Color(0xFFcbbfa5), fontSize = 12.sp,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            if (mission.intro.isNotBlank()) {
                                Text(
                                    mission.intro,
                                    color = Color(0xFFa89877), fontSize = 10.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            Button(
                                onClick = { vm.startCampaignMission(camp.id, missionIdx) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7a5c1f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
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
            }

            // ---------- Einzelszenarien ----------
            item {
                Text(
                    "🗺 Einzelszenarien",
                    color = Color(0xFFc9a34a),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
            items(vm.content.pack.scenarios, key = { it.id }) { scenario ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF241c13))
                        .padding(12.dp)
                ) {
                    Text(
                        scenario.name,
                        color = Color(0xFFe8b64c),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        scenario.description,
                        color = Color(0xFFcbbfa5),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    Text(
                        "🗺 ${scenario.mapW}×${scenario.mapH} · 👥 ${scenario.players.size} Spieler · " +
                            scenario.players.joinToString(" vs ") {
                                vm.content.faction(it.factionId)?.name ?: it.factionId
                            },
                        color = Color(0xFFa89877), fontSize = 11.sp
                    )
                    Button(
                        onClick = { vm.newGame(scenario.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7a5c1f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) { Text(" ▶ Partie starten ", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        importMsg?.let { msg ->
            Text(
                msg, color = if (msg.startsWith("Import fehlgeschlagen")) Color(0xFFc56a4a) else Color(0xFF8fb58f),
                fontSize = 11.sp, modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        if (vm.hasSave()) {
            Button(
                onClick = { vm.loadGame() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4a3b22)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) { Text("↺ Letzte Partie fortsetzen", fontSize = 13.sp) }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            TextButton(onClick = {
                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }) { Text("📥 Content-Pack importieren", fontSize = 11.sp, color = Color(0xFFcbbfa5)) }
            if (vm.hasCustomPack()) {
                TextButton(onClick = { vm.resetContentPack() }) {
                    Text("🗑 Standard-Content", fontSize = 11.sp, color = Color(0xFFc56a4a))
                }
            }
        }

        Text(
            "v0.2 · Engine: Kotlin · Content-Packs austauschbar (CONTENT_PROMPT.md)",
            color = Color(0xFF6b6355), fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }
}
