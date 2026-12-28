package com.eldoria.warlords.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.DynastySystem

@Composable
fun DynastyScreen(vm: GameViewModel, onBack: () -> Unit) {
    val d = vm.dynasty
    val alignment = DynastySystem.alignmentOf(d)
    val alignmentLabel = when (alignment) {
        "TEARS" -> "✨ Tränen (Magie)"
        "BLOOD" -> "⚔️ Blut (Krieg)"
        else -> "⚖️ Unentschlossen"
    }
    val alignmentColor = when (alignment) {
        "TEARS" -> Color(0xFF7ad9e8)
        "BLOOD" -> Color(0xFFd94a4a)
        else -> Color(0xFFa89877)
    }
    val points = DynastySystem.talentPointsAvailable(d)
    val nextTitleXp = when {
        d.xp >= 25000 -> -1L
        d.xp >= 10000 -> 25000L
        d.xp >= 4000 -> 10000L
        d.xp >= 1500 -> 4000L
        d.xp >= 500 -> 1500L
        else -> 500L
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF1b140e)).padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("‹ Zurück", fontSize = 13.sp, color = Color(0xFFcbbfa5)) }
            Text("⚜️ Dynastie", color = Color(0xFFe8b64c), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        LazyColumn(Modifier.fillMaxSize()) {

            // ---------- Titel & XP ----------
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF3a2f1e), Color(0xFF241c13))))
                        .border(1.dp, Color(0xFF6b5426), RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Text(d.name, color = Color(0xFFe8dcc0), fontSize = 13.sp)
                    Text(
                        "👑 ${DynastySystem.titleFor(d)}",
                        color = Color(0xFFe8b64c), fontSize = 20.sp, fontWeight = FontWeight.Bold
                    )
                    if (nextTitleXp > 0) {
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (d.xp.toFloat() / nextTitleXp).coerceIn(0f, 1f) },
                            color = Color(0xFFe8b64c),
                            trackColor = Color(0xFF3a2f22),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "$d.xp / $nextTitleXp XP bis zum nächsten Titel",
                            color = Color(0xFFa89877), fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else {
                        Text("Höchster Titel erreicht!", color = Color(0xFF8fb58f), fontSize = 11.sp)
                    }
                }
            }

            // ---------- Statistik ----------
            item { SectionLabel("📊 Chronik") }
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF241c13)).padding(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stat("Siege", d.wins, Color(0xFF8fb58f))
                        Stat("Niederlagen", d.losses, Color(0xFFc56a4a))
                        Stat("Schlachten", d.battlesWon, Color(0xFFe8b64c))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stat("Städte erobert", d.townsCaptured, Color(0xFFc9a34a))
                        Stat("Helden-Level", d.heroesLeveled, Color(0xFF9ad9e8))
                        Stat("Gesamt-XP", d.xp.toInt(), Color(0xFFe8dcc0))
                    }
                }
            }

            // ---------- Ausrichtung ----------
            item { SectionLabel("⚖️ Ausrichtung") }
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF241c13)).padding(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("✨ Tränen: ${d.tearsPoints}", color = Color(0xFF7ad9e8), fontSize = 13.sp)
                        Text("⚔️ Blut: ${d.bloodPoints}", color = Color(0xFFd94a4a), fontSize = 13.sp)
                    }
                    Text(
                        "Aktuell: $alignmentLabel — Zauber im Kampf sammeln Tränen, "
                            + "Schlachtsiege und Stadteroberungen sammeln Blut.",
                        color = Color(0xFFa89877), fontSize = 11.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    if (points > 0) {
                        Text(
                            "🎓 $points Talentpunkt(e) verfügbar!",
                            color = Color(0xFF8fb58f), fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }

            // ---------- Talente ----------
            item { SectionLabel("🎓 Talente (nur der aktiven Ausrichtung)") }
            items(DynastySystem.TALENTS, key = { it.id }) { t ->
                val lvl = d.talents[t.id] ?: 0
                val unlocked = t.alignment == alignment && alignment != "NONE"
                val can = DynastySystem.canLevel(d, t.id)
                val active = lvl > 0
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) Color(0xFF2e2417) else Color(0xFF241c13))
                        .border(
                            1.dp,
                            when {
                                can -> Color(0xFF8fb58f)
                                active -> Color(0xFF6b5426)
                                else -> Color(0xFF3a2f22)
                            },
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                (when (t.alignment) {
                                    "TEARS" -> "✨ "
                                    else -> "⚔️ "
                                }) + t.name,
                                color = if (active) Color(0xFFe8b64c) else Color(0xFFcbbfa5),
                                fontSize = 13.sp, fontWeight = FontWeight.Bold
                            )
                            Text(
                                "  " + "●".repeat(lvl) + "○".repeat(3 - lvl),
                                color = Color(0xFFe8b64c), fontSize = 11.sp
                            )
                        }
                        Text(t.description, color = Color(0xFFa89877), fontSize = 11.sp)
                        if (!unlocked) {
                            Text(
                                "🔒 Benötigt Ausrichtung: " +
                                    if (t.alignment == "TEARS") "Tränen" else "Blut",
                                color = Color(0xFF6b6355), fontSize = 10.sp
                            )
                        }
                    }
                    Button(
                        onClick = { vm.levelDynastyTalent(t.id) },
                        enabled = can,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4a6b3a))
                    ) { Text("+", fontSize = 16.sp) }
                }
            }

            item {
                TextButton(onClick = { vm.resetDynasty() }) {
                    Text("🗑 Dynastie zurücksetzen", fontSize = 11.sp, color = Color(0xFFc56a4a))
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun Stat(label: String, value: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), color = color, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color(0xFFa89877), fontSize = 10.sp)
    }
}
