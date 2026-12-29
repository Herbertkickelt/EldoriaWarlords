package com.eldoria.warlords.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.GameState
import com.eldoria.warlords.core.HeroInstance
import com.eldoria.warlords.core.Resource

// ------------------------------------------------------------
//  Öffentliche Konstanten
// ------------------------------------------------------------

val RESOURCE_ORDER = listOf(
    Resource.GOLD, Resource.WOOD, Resource.ORE,
    Resource.CRYSTAL, Resource.GEMS, Resource.AETHER
)

// ------------------------------------------------------------
//  Ressourcenleiste: Metallleiste mit Goldicons
// ------------------------------------------------------------

@Composable
fun ResourceBar(state: GameState, modifier: Modifier = Modifier) {
    val p = state.player(state.activePlayer)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .metalBar()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RESOURCE_ORDER.forEach { res ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                GameIcon(resourceIcon(res), 14.dp)
                Text(
                    "${p.resources[res] ?: 0}",
                    color = TextMain,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

// ------------------------------------------------------------
//  Balken: gold-gefasster Wertebalken
// ------------------------------------------------------------

@Composable
fun StatBar(label: String, value: Int, max: Int, color: Color, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = TextDim,
            fontSize = 11.sp,
            modifier = Modifier.padding(end = 8.dp)
        )
        Bar(
            value = value,
            max = max,
            color = color,
            modifier = Modifier.weight(1f),
            height = 9.dp
        )
        Text(
            text = "$value/$max",
            color = TextDim,
            fontSize = 10.sp,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

// ------------------------------------------------------------
//  Log-Overlay: Schreibtafel im Panel-Stil
// ------------------------------------------------------------

@Composable
fun LogOverlay(state: GameState, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(BgPanelTop.copy(alpha = 0.92f), BgPanelBottom.copy(alpha = 0.92f))), RoundedCornerShape(8.dp))
            .ornate()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        val last = state.log.takeLast(6)
        last.forEachIndexed { i, line ->
            Text(
                text = line,
                color = if (i == last.lastIndex) TextMain else TextDim,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
    }
}

// ------------------------------------------------------------
//  Level-Up-Dialog
// ------------------------------------------------------------

@Composable
fun LevelUpDialog(vm: GameViewModel, hero: HeroInstance) {
    val statLabel = mapOf(
        "ATTACK" to "⚔ +1 Angriff",
        "DEFENSE" to "🛡 +1 Verteidigung",
        "POWER" to "✨ +1 Zauberkraft",
        "KNOWLEDGE" to "📘 +1 Wissen"
    )
    EldoriaDialog(
        onDismissRequest = {},
        title = "Level ${'$'}{hero.level}",
        icon = GI.XP,
        dismissEnabled = false,
        content = {
            // K3-19: Attribut-Wahl (3 Kandidaten, klassengewichtet)
            if (hero.levelUpStatChoices.isNotEmpty()) {
                Text(
                    "${'$'}{hero.name} steigt auf – wähle einen Attribut-Bonus:",
                    color = TextMain, fontSize = 13.sp, fontFamily = FontFamily.Serif
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    hero.levelUpStatChoices.forEach { stat ->
                        ChoiceChip(
                            text = statLabel[stat] ?: stat,
                            selected = false,
                            onClick = { vm.chooseLevelUpStat(hero.id, stat) },
                            modifier = Modifier.fillMaxWidth(),
                            icon = GI.STAR
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            if (hero.levelUpChoices.isNotEmpty()) {
                Text(
                    "… und eine Fähigkeit:",
                    color = TextMain, fontSize = 13.sp, fontFamily = FontFamily.Serif
                )
                Spacer(Modifier.height(10.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                hero.levelUpChoices.forEach { skillId ->
                    val skill = vm.content.skill(skillId)
                    Column {
                        ChoiceChip(
                            text = skill?.name ?: skillId,
                            selected = false,
                            onClick = { vm.chooseLevelUp(hero.id, skillId) },
                            modifier = Modifier.fillMaxWidth(),
                            icon = GI.STAR
                        )
                        if (!skill?.description.isNullOrBlank()) {
                            Text(
                                skill?.description ?: "",
                                color = TextDim, fontSize = 11.sp, lineHeight = 14.sp,
                                modifier = Modifier.padding(start = 10.dp, top = 3.dp, end = 6.dp)
                            )
                        }
                    }
                }
            }
        },
        buttons = {}
    )
}

// ------------------------------------------------------------
//  Sieg / Niederlage
// ------------------------------------------------------------

@Composable
fun WinnerDialog(vm: GameViewModel) {
    val s = vm.state ?: return
    val winner = s.winner ?: return
    val humanWon = s.players[winner].isHuman
    val outcome = vm.campaignOutcome

    EldoriaDialog(
        onDismissRequest = {},
        title = when {
            humanWon && outcome?.finished == true -> "Kampagne vollendet"
            humanWon -> "Sieg"
            else -> "Niederlage"
        },
        icon = if (humanWon) GI.CROWN else GI.SKULL,
        dismissEnabled = false,
        content = {
            Text(
                if (humanWon) "${'$'}{s.players[winner].name} triumphiert!" else "${'$'}{s.players[winner].name} triumphiert. Eldoria fällt …",
                color = TextMain, fontSize = 13.sp, lineHeight = 17.sp, fontFamily = FontFamily.Serif
            )
            if (humanWon && outcome != null && outcome.outro.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    outcome.outro,
                    color = GoldLight, fontSize = 12.sp, lineHeight = 16.sp
                )
            }
        },
        buttons = {
            if (humanWon && outcome != null && !outcome.finished) {
                OrnateButton("Mission ${'$'}{outcome.nextMission + 1} starten", onClick = { vm.nextCampaignMission() }, modifier = Modifier.weight(1f), icon = GI.PLAY)
                OrnateButton("Später", onClick = { vm.quitToTitle() }, accent = TextDim, modifier = Modifier.weight(0.6f))
            } else {
                OrnateButton("Zum Titelbild", onClick = { vm.quitToTitle() }, modifier = Modifier.fillMaxWidth(), icon = GI.BACK)
            }
        }
    )
}

// ------------------------------------------------------------
//  Ergebnis-Dialog nach Schlachten
// ------------------------------------------------------------

@Composable
fun BattleResultDialog(vm: GameViewModel) {
    val msg = vm.battleResultMsg ?: return
    EldoriaDialog(
        onDismissRequest = { vm.dismissBattleResult() },
        title = "Ergebnis",
        icon = GI.SWORDS,
        dismissEnabled = false,
        content = {
            Text(msg, color = TextMain, fontSize = 13.sp, lineHeight = 17.sp)
        },
        buttons = {
            OrnateButton("Weiter", onClick = { vm.dismissBattleResult() }, modifier = Modifier.fillMaxWidth())
        }
    )
}
