package com.eldoria.warlords.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TitleScreen(vm: GameViewModel) {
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
        Spacer(Modifier.height(24.dp))
        Text("⚔️", fontSize = 48.sp)
        Text(
            "ELDORIA",
            color = Color(0xFFe8b64c),
            fontSize = 40.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center
        )
        Text(
            "WARLORDS",
            color = Color(0xFFc9a34a),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 8.sp,
            textAlign = TextAlign.Center
        )
        Text(
            "Rundenstrategie nach dem Vorbild von\nHeroes of Might and Magic 5",
            color = Color(0xFFa89877),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
        )

        LazyColumn(Modifier.weight(1f)) {
            items(vm.content.pack.scenarios) { scenario ->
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
                            scenario.players.joinToString(" vs ") { vm.content.faction(it.factionId)?.name ?: it.factionId },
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

        if (vm.hasSave()) {
            Button(
                onClick = { vm.loadGame() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4a3b22)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) { Text("↺ Letzte Partie fortsetzen", fontSize = 13.sp) }
        }

        Text(
            "v0.1 · Engine: Kotlin · Content-Packs austauschbar (CONTENT_PROMPT.md)",
            color = Color(0xFF6b6355), fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }
}
