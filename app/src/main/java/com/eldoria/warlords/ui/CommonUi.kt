package com.eldoria.warlords.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.GameState
import com.eldoria.warlords.core.Resource

// ------------------------------------------------------------
//  Farben & Emojis
// ------------------------------------------------------------

val PLAYER_COLORS = mapOf(
    "BLUE" to Color(0xFF4a90d9),
    "RED" to Color(0xFFd94a4a),
    "GREEN" to Color(0xFF4ad964),
    "YELLOW" to Color(0xFFd9c84a)
)

fun playerColor(state: GameState, player: Int): Color =
    PLAYER_COLORS[state.player(player).color] ?: Color.White

fun resourceEmoji(res: Resource): String = when (res) {
    Resource.GOLD -> "🪙"; Resource.WOOD -> "🪵"; Resource.ORE -> "🪨"
    Resource.CRYSTAL -> "🔮"; Resource.GEMS -> "💎"; Resource.AETHER -> "✨"
}

fun creatureEmoji(creatureId: String): String = when (creatureId) {
    "sun_militia" -> "🛡️"; "sun_archer" -> "🏹"; "sun_griffin_rider" -> "🦅"
    "sun_paladin" -> "⚔️"; "sun_archangel" -> "👼"
    "ash_imp" -> "👿"; "ash_sulfurblade" -> "🔥"; "ash_hound" -> "🐺"
    "ash_succubus" -> "😈"; "ash_pitlord" -> "👹"
    "n_wolf" -> "🐺"; "n_ogre" -> "🪓"; "n_stonegiant" -> "🗿"
    else -> "⚔️"
}

fun objectEmoji(type: String): String = when (type) {
    "MINE" -> "⛏️"; "PILE" -> "💰"; "CHEST" -> "🧰"; "ARTIFACT" -> "💎"; "GUARD" -> "☠️"
    else -> "❓"
}

val TERRAIN_COLORS = mapOf(
    "grass" to Color(0xFF4a7c3f),
    "sand" to Color(0xFFc2b280),
    "forest" to Color(0xFF2d5a27),
    "hills" to Color(0xFF6b6350),
    "mountain" to Color(0xFF555555),
    "water" to Color(0xFF2a5d8f),
    "swamp" to Color(0xFF3d5240),
    "snow" to Color(0xFFcfd8dc)
)

val RESOURCE_ORDER = listOf(
    Resource.GOLD, Resource.WOOD, Resource.ORE,
    Resource.CRYSTAL, Resource.GEMS, Resource.AETHER
)

// ------------------------------------------------------------
//  Ressourcenleiste
// ------------------------------------------------------------

@Composable
fun ResourceBar(state: GameState, modifier: Modifier = Modifier) {
    val p = state.player(state.activePlayer)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xE61b140e))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        RESOURCE_ORDER.forEach { res ->
            Row(
                modifier = modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x33241c13))
                    .border(1.dp, Color(0x2Ee8b64c), RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(resourceEmoji(res), fontSize = 12.sp)
                Text(
                    " ${p.resources[res] ?: 0}",
                    color = Color(0xFFe8dcc0),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

// ------------------------------------------------------------
//  Balken
// ------------------------------------------------------------

@Composable
fun StatBar(label: String, value: Int, max: Int, color: Color, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = Color(0xFFcbbfa5),
            fontSize = 12.sp,
            modifier = Modifier.padding(end = 6.dp)
        )
        LinearProgressIndicator(
            progress = { if (max > 0) value.toFloat() / max else 0f },
            color = color,
            trackColor = Color(0xFF3a2f22),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$value/$max",
            color = Color(0xFFcbbfa5),
            fontSize = 11.sp,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}

// ------------------------------------------------------------
//  Log-Overlay
// ------------------------------------------------------------

@Composable
fun LogOverlay(state: GameState, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Color(0xCC1b140e), RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        state.log.takeLast(6).forEach { line ->
            Text(
                text = line,
                color = Color(0xFFd8cba8),
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }
    }
}

// ------------------------------------------------------------
//  Level-Up-Dialog
// ------------------------------------------------------------

@Composable
fun LevelUpDialog(
    vm: GameViewModel,
    hero: com.eldoria.warlords.core.HeroInstance
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("⬆ Level ${hero.level}!") },
        text = {
            Column {
                Text(
                    "${hero.name} steigt auf. Wähle eine Fähigkeit:",
                    color = Color(0xFFe8dcc0)
                )
                hero.levelUpChoices.forEach { skillId ->
                    val skill = vm.content.skill(skillId)
                    TextButton(onClick = { vm.chooseLevelUp(hero.id, skillId) }) {
                        Column {
                            Text(
                                skill?.name ?: skillId,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFe8b64c)
                            )
                            Text(skill?.description ?: "", fontSize = 12.sp, color = Color(0xFFcbbfa5))
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {}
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

    AlertDialog(
        onDismissRequest = {},
        title = {
            Text(
                when {
                    humanWon && outcome?.finished == true -> "🏆 Kampagne vollendet!"
                    humanWon -> "🏆 Sieg!"
                    else -> "💀 Niederlage"
                }
            )
        },
        text = {
            Column {
                Text(
                    if (humanWon) "${s.players[winner].name} triumphiert!" else "${s.players[winner].name} triumphiert. Eldoria fällt …",
                    color = Color(0xFFe8dcc0)
                )
                if (humanWon && outcome != null && outcome.outro.isNotBlank()) {
                    Text(
                        outcome.outro,
                        color = Color(0xFFc9a34a),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            if (humanWon && outcome != null && !outcome.finished) {
                TextButton(onClick = { vm.nextCampaignMission() }) {
                    Text("▶ Mission ${outcome.nextMission + 1} starten")
                }
            } else {
                TextButton(onClick = { vm.quitToTitle() }) { Text("Zum Titelbild") }
            }
        },
        dismissButton = {
            if (humanWon && outcome != null && !outcome.finished) {
                TextButton(onClick = { vm.quitToTitle() }) { Text("Später") }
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
    AlertDialog(
        onDismissRequest = { vm.dismissBattleResult() },
        title = { Text("⚔ Ergebnis") },
        text = { Text(msg, color = Color(0xFFe8dcc0)) },
        confirmButton = {
            TextButton(onClick = { vm.dismissBattleResult() }) { Text("Weiter") }
        }
    )
}

@Composable
fun EldoriaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            background = Color(0xFF1b140e),
            surface = Color(0xFF241c13),
            primary = Color(0xFFe8b64c),
            onPrimary = Color(0xFF241c13),
            secondary = Color(0xFF8f6b2e),
            onSecondary = Color(0xFFe8dcc0),
            onBackground = Color(0xFFe8dcc0),
            onSurface = Color(0xFFe8dcc0)
        ),
        content = content
    )
}
