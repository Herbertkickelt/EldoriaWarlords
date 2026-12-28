package com.eldoria.warlords.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.GameEngine
import com.eldoria.warlords.core.HeroSystem

@Composable
fun HeroScreen(vm: GameViewModel, heroId: String) {
    val state = vm.state ?: return
    val hero = state.hero(heroId) ?: return
    val stats = vm.heroStats(hero)
    val heroDef = vm.content.heroDef(hero.defId)
    val xpNext = HeroSystem.xpToNext(hero)

    Column(Modifier.fillMaxSize().background(Color(0xFF1b140e))) {

        // Kopf
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0xE6241c13))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "🛡️ ${hero.name}",
                    color = Color(0xFFe8b64c),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    heroDef?.title ?: "",
                    color = Color(0xFFcbbfa5), fontSize = 12.sp
                )
            }
            Button(
                onClick = { vm.overlay = GameViewModel.Overlay.None },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4a3b22))
            ) { Text("✕") }
        }

        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {

            // ---------- Attribute ----------
            item {
                Panel {
                    Text(
                        "Level ${hero.level} · ${heroDef?.let { vm.content.heroClasses[it.classId]?.name } ?: "Held"}",
                        color = Color(0xFFe8dcc0), fontSize = 14.sp, fontWeight = FontWeight.Bold
                    )
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("⚔ ${stats.attack}", color = Color(0xFFe89a4c), fontSize = 13.sp)
                        Text("🛡 ${stats.defense}", color = Color(0xFF6a9ad9), fontSize = 13.sp)
                        Text("✨ ${stats.power}", color = Color(0xFFb46ad9), fontSize = 13.sp)
                        Text("📘 ${stats.knowledge}", color = Color(0xFF6ad9b4), fontSize = 13.sp)
                        Text("🎺 ${stats.morale}", color = Color(0xFFd9c84a), fontSize = 13.sp)
                        Text("🍀 ${stats.luck}", color = Color(0xFF8fd964), fontSize = 13.sp)
                    }
                    if (xpNext > 0) {
                        StatBar("XP", (HeroSystem.xpForLevel(hero.level + 1) - xpNext).toInt(), 100, Color(0xFF9ac96a))
                    }
                    StatBar("MP", hero.movementLeft, stats.movement, Color(0xFF8fb58f))
                    StatBar("Mana", hero.mana, stats.knowledge * 10, Color(0xFF7aa9d9))
                    if (heroDef != null && heroDef.biography.isNotBlank()) {
                        Text(
                            heroDef.biography,
                            color = Color(0xFFa89877), fontSize = 11.sp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }

            // ---------- Armee ----------
            item { SectionHeader("⚔️ Armee (${hero.army.stacks.size}/6)") }
            items(hero.army.stacks, key = { it.creatureId }) { stack ->
                val c = vm.content.creature(stack.creatureId)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF241c13))
                        .padding(8.dp)
                ) {
                    CreatureIcon(stack.creatureId, vm.content, 34.dp)
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(
                            "${c?.name ?: stack.creatureId} ×${stack.count}",
                            color = Color(0xFFe8dcc0), fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                        if (c != null) {
                            Text(
                                "⚔${c.attack} 🛡${c.defense} 🗡${c.damageMin}-${c.damageMax} ❤${c.hp} " +
                                    "INI${c.initiative} ${if (c.shots > 0) "🏹${c.shots}" else ""}",
                                color = Color(0xFFa89877), fontSize = 11.sp
                            )
                        }
                    }
                    val totalDmg = ((c?.damageMin ?: 1) + (c?.damageMax ?: 1)) / 2 * stack.count
                    Text("~$totalDmg 🗡", color = Color(0xFFcbbfa5), fontSize = 11.sp)
                }
            }

            // ---------- Fähigkeiten ----------
            item { SectionHeader("🎓 Fähigkeiten") }
            items(hero.skills.entries.toList(), key = { it.key }) { (skillId, level) ->
                val skill = vm.content.skill(skillId)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF241c13))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        "${skill?.name ?: skillId}",
                        color = Color(0xFFe8dcc0), fontSize = 12.sp, modifier = Modifier.weight(1f)
                    )
                    Text("Stufe $level/${skill?.maxLevel ?: 3}", color = Color(0xFFe8b64c), fontSize = 12.sp)
                }
            }

            // ---------- Artefakte ----------
            item { SectionHeader("💎 Artefakte") }
            if (hero.artifacts.isEmpty()) {
                item {
                    Text("— keine —", color = Color(0xFFa89877), fontSize = 11.sp, modifier = Modifier.padding(8.dp))
                }
            }
            items(hero.artifacts, key = { it }) { artId ->
                val art = vm.content.artifact(artId)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF241c13))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        art?.name ?: artId,
                        color = Color(0xFFe8dcc0), fontSize = 12.sp, modifier = Modifier.weight(1f)
                    )
                    Text(art?.description ?: "", color = Color(0xFFa89877), fontSize = 10.sp)
                }
            }

            // ---------- Artefakt-Sets ----------
            val activeSets = vm.content.artifactSets.values.filter { set ->
                hero.artifacts.any { set.pieces.contains(it) }
            }
            if (activeSets.isNotEmpty()) {
                item { SectionHeader("⚜️ Artefakt-Sets") }
                items(activeSets, key = { "set_" + it.id }) { set ->
                    val owned = hero.artifacts.filter { set.pieces.contains(it) }.distinct().size
                    val activeBonuses = set.bonuses.entries
                        .filter { (threshold, _) -> owned >= (threshold.toIntOrNull() ?: 99) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF241c13))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${set.name} ($owned/${set.pieces.size})",
                                color = Color(0xFFe8b64c), fontSize = 12.sp, fontWeight = FontWeight.Bold
                            )
                            activeBonuses.forEach { (threshold, effects) ->
                                Text(
                                    "✓ ab $threshold Teilen: " + effects.entries.joinToString(" ") { (code, v) ->
                                        (if (v > 0) "+" else "") + v + " " + code
                                    },
                                    color = Color(0xFF8fd964), fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            // ---------- Zauber ----------
            item { SectionHeader("✨ Zauber") }
            if (hero.spells.isEmpty()) {
                item {
                    Text(
                        "— keine (Magiergilde in Städten lehrt Zauber) —",
                        color = Color(0xFFa89877), fontSize = 11.sp, modifier = Modifier.padding(8.dp)
                    )
                }
            }
            items(hero.spells, key = { it }) { spellId ->
                val spell = vm.content.spell(spellId)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF241c13))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        "${spell?.name ?: spellId}",
                        color = Color(0xFF9ad9e8), fontSize = 12.sp, modifier = Modifier.weight(1f)
                    )
                    Text("${spell?.manaCost ?: 0} MP", color = Color(0xFF7aa9d9), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF241c13))
            .padding(10.dp)
    ) { content() }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        color = Color(0xFFe8b64c),
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
    )
}
