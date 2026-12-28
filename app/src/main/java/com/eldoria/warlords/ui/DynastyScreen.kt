package com.eldoria.warlords.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.DynastySystem

@Composable
fun DynastyScreen(vm: GameViewModel, onBack: () -> Unit) {
    val d = vm.dynasty
    val alignment = DynastySystem.alignmentOf(d)
    val alignmentLabel = when (alignment) {
        "TEARS" -> "Tränen (Magie)"
        "BLOOD" -> "Blut (Krieg)"
        else -> "Unentschlossen"
    }
    val alignmentColor = when (alignment) {
        "TEARS" -> Tears
        "BLOOD" -> Blood
        else -> TextDim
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

    Column(Modifier.fillMaxSize().background(BgDeep)) {
        Row(
            Modifier.fillMaxWidth().metalBar().padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrnateIconButton(GI.BACK, onClick = onBack)
            Text(
                "Dynastie", color = GoldLight, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif, letterSpacing = 0.5.sp
            )
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {

            // ---------- Titel & XP ----------
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        .clip(EldoriaShapes.medium)
                        .background(BgPanelTop)
                        .ornate(corner = 10.dp)
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GameIcon(GI.CROWN, 22.dp, tint = Gold)
                        Text(
                            DynastySystem.titleFor(d),
                            color = GoldLight, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif, letterSpacing = 0.5.sp
                        )
                    }
                    Text(d.name, color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                    if (nextTitleXp > 0) {
                        Spacer(Modifier.height(8.dp))
                        Bar(
                            value = d.xp.toInt().coerceAtMost(nextTitleXp.toInt()),
                            max = nextTitleXp.toInt(),
                            color = Gold,
                            modifier = Modifier.fillMaxWidth(),
                            height = 8.dp
                        )
                        Text(
                            "${d.xp} / $nextTitleXp XP bis zum nächsten Titel",
                            color = TextDim, fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else {
                        Text("Höchster Titel erreicht!", color = Positive, fontSize = 11.sp)
                    }
                }
            }

            // ---------- Statistik ----------
            item { SectionLabel("Chronik") }
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .clip(EldoriaShapes.medium)
                        .background(BgPanelTop)
                        .ornate(corner = 8.dp, ornaments = false)
                        .padding(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stat("Siege", d.wins, Positive)
                        Stat("Niederlagen", d.losses, Negative)
                        Stat("Schlachten", d.battlesWon, Gold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stat("Städte erobert", d.townsCaptured, GoldLight)
                        Stat("Helden-Level", d.heroesLeveled, Color(0xFF9AD9E8))
                        Stat("Gesamt-XP", d.xp.toInt(), TextMain)
                    }
                }
            }

            // ---------- Ausrichtung ----------
            item { SectionLabel("Ausrichtung") }
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .clip(EldoriaShapes.medium)
                        .background(BgPanelTop)
                        .ornate(corner = 8.dp, ornaments = false)
                        .padding(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            GameIcon(GI.TEARS, 15.dp, tint = Tears)
                            Text("Tränen: ${d.tearsPoints}", color = Tears, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            GameIcon(GI.BLOOD, 15.dp, tint = Blood)
                            Text("Blut: ${d.bloodPoints}", color = Blood, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        "Aktuell: $alignmentLabel — Zauber im Kampf sammeln Tränen, "
                            + "Schlachtsiege und Stadteroberungen sammeln Blut.",
                        color = TextDim, fontSize = 11.sp, lineHeight = 14.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    if (points > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
                            GameIcon(GI.TALENT, 14.dp, tint = Positive)
                            Text(
                                "$points Talentpunkt(e) verfügbar!",
                                color = Positive, fontSize = 12.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // ---------- Talente ----------
            item { SectionLabel("Talente · nur der aktiven Ausrichtung") }
            items(DynastySystem.TALENTS, key = { it.id }) { t ->
                val lvl = d.talents[t.id] ?: 0
                val unlocked = t.alignment == alignment && alignment != "NONE"
                val can = DynastySystem.canLevel(d, t.id)
                val active = lvl > 0
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        .clip(EldoriaShapes.medium)
                        .background(if (active) BgPanelLight else BgPanelTop)
                        .ornate(
                            corner = 8.dp, ornaments = false,
                            accent = when {
                                can -> Positive
                                active -> Gold
                                else -> Bronze
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GameIcon(
                        if (t.alignment == "TEARS") GI.TEARS else GI.BLOOD,
                        18.dp, tint = if (t.alignment == "TEARS") Tears else Blood
                    )
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                t.name,
                                color = if (active) GoldLight else TextMain,
                                fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif
                            )
                            Text(
                                "  " + "●".repeat(lvl) + "○".repeat(3 - lvl),
                                color = Gold, fontSize = 11.sp
                            )
                        }
                        Text(t.description, color = TextDim, fontSize = 11.sp, lineHeight = 14.sp)
                        if (!unlocked) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                GameIcon(GI.LOCK, 11.dp, tint = TextMuted)
                                Text(
                                    "Benötigt Ausrichtung: " +
                                        if (t.alignment == "TEARS") "Tränen" else "Blut",
                                    color = TextMuted, fontSize = 10.sp
                                )
                            }
                        }
                    }
                    OrnateIconButton(GI.PLUS, onClick = { vm.levelDynastyTalent(t.id) }, enabled = can, size = 30.dp, iconSize = 15.dp, tint = Positive)
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 8.dp).clickable { vm.resetDynasty() }) {
                    GameIcon(GI.TRASH, 13.dp, tint = Negative)
                    Text("Dynastie zurücksetzen", fontSize = 11.sp, color = Negative)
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
        Text(label, color = TextDim, fontSize = 10.sp)
    }
}
