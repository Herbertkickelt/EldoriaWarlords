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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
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

    Column(Modifier.fillMaxSize().background(BgDeep)) {

        // Kopf
        Row(
            Modifier
                .fillMaxWidth()
                .metalBar()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeroPortrait(hero.factionId, heroDef?.classId, heroDef?.portraitSeed ?: 0, Modifier.size(44.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    hero.name,
                    color = GoldLight, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif, letterSpacing = 0.5.sp
                )
                Text(
                    (heroDef?.title ?: "") + if (heroDef != null) " · " + (vm.content.heroClasses[heroDef.classId]?.name ?: "") else "",
                    color = TextDim, fontSize = 11.5.sp
                )
            }
            OrnateIconButton(GI.CLOSE, onClick = { vm.overlay = GameViewModel.Overlay.None }, size = 30.dp, iconSize = 15.dp)
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {

            // ---------- Attribute ----------
            item {
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Level ${hero.level}",
                            color = GoldLight, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif
                        )
                        Text(
                            heroDef?.let { vm.content.heroClasses[it.classId]?.name } ?: "Held",
                            color = TextDim, fontSize = 12.sp
                        )
                    }
                    Row(
                        Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatBadge(GI.ATTACK, "${stats.attack}", label = "ANG", accent = Color(0xFFD98A4C), tint = Color(0xFFD98A4C))
                        StatBadge(GI.DEFENSE, "${stats.defense}", label = "VER", accent = Color(0xFF6A9AD9), tint = Color(0xFF6A9AD9))
                        StatBadge(GI.POWER, "${stats.power}", label = "MAC", accent = Color(0xFFB46AD9), tint = Color(0xFFB46AD9))
                        StatBadge(GI.KNOWLEDGE, "${stats.knowledge}", label = "WIS", accent = Color(0xFF6AD9B4), tint = Color(0xFF6AD9B4))
                        StatBadge(GI.MORALE, "${stats.morale}", label = "MOR", accent = Gold, tint = Gold)
                        StatBadge(GI.LUCK, "${stats.luck}", label = "GLÜ", accent = Positive, tint = Positive)
                    }
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (xpNext > 0) {
                            StatBar("XP", (HeroSystem.xpForLevel(hero.level + 1) - xpNext).toInt(), 100, Gold)
                        }
                        StatBar("MP", hero.movementLeft, stats.movement, MoveGreen)
                        StatBar("Mana", hero.mana, stats.knowledge * 10, ManaBlue)
                    }
                    if (heroDef != null && heroDef.biography.isNotBlank()) {
                        Text(
                            heroDef.biography,
                            color = TextDim, fontSize = 11.sp, lineHeight = 15.sp,
                            fontFamily = FontFamily.Serif,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }

            // ---------- Armee ----------
            item { SectionHeader("Armee (${hero.army.stacks.size}/6)", GI.SWORDS) }
            items(hero.army.stacks, key = { it.creatureId }) { stack ->
                val c = vm.content.creature(stack.creatureId)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(EldoriaShapes.medium)
                        .background(BgPanelTop)
                        .ornate(corner = 8.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    CreaturePortrait(stack.creatureId, vm.content, 38.dp)
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(
                            "${c?.name ?: stack.creatureId} ×${stack.count}",
                            color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif
                        )
                        if (c != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatBadge(GI.ATTACK, "${c.attack}", accent = Color(0xFFD98A4C), tint = Color(0xFFD98A4C))
                                StatBadge(GI.DEFENSE, "${c.defense}", accent = Color(0xFF6A9AD9), tint = Color(0xFF6A9AD9))
                                StatBadge(GI.DICE, "${c.damageMin}-${c.damageMax}", accent = GoldDark)
                                StatBadge(GI.HP, "${c.hp}", accent = Blood, tint = Color(0xFFE06A5A))
                                StatBadge(GI.WAIT, "${c.initiative}", accent = TextDim, tint = TextDim)
                            }
                        }
                    }
                    val totalDmg = ((c?.damageMin ?: 1) + (c?.damageMax ?: 1)) / 2 * stack.count
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("~$totalDmg", color = TextDim, fontSize = 11.sp)
                        GameIcon(GI.DICE, 11.dp, tint = TextDim)
                    }
                }
            }

            // ---------- Fähigkeiten ----------
            item { SectionHeader("Fähigkeiten", GI.TALENT) }
            items(hero.skills.entries.toList(), key = { it.key }) { (skillId, level) ->
                val skill = vm.content.skill(skillId)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(EldoriaShapes.medium)
                        .background(BgPanelTop)
                        .ornate(corner = 8.dp, ornaments = false)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    GameIcon(GI.TALENT, 15.dp, tint = Gold)
                    Text(
                        "${skill?.name ?: skillId}",
                        color = TextMain, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(start = 6.dp)
                    )
                    Text("Stufe $level/${skill?.maxLevel ?: 3}", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // ---------- Artefakte ----------
            item { SectionHeader("Artefakte", GI.ARTIFACT) }
            if (hero.artifacts.isEmpty()) {
                item {
                    Text("— keine —", color = TextDim, fontSize = 11.sp, modifier = Modifier.padding(8.dp))
                }
            }
            items(hero.artifacts, key = { it }) { artId ->
                val art = vm.content.artifact(artId)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(EldoriaShapes.medium)
                        .background(BgPanelTop)
                        .ornate(corner = 8.dp, ornaments = false)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    GameIcon(GI.ARTIFACT, 16.dp, tint = GoldLight)
                    Column(Modifier.weight(1f).padding(start = 6.dp)) {
                        Text(art?.name ?: artId, color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(art?.description ?: "", color = TextDim, fontSize = 10.sp, lineHeight = 13.sp)
                    }
                }
            }

            // ---------- Artefakt-Sets ----------
            val activeSets = vm.content.artifactSets.values.filter { set ->
                hero.artifacts.any { set.pieces.contains(it) }
            }
            if (activeSets.isNotEmpty()) {
                item { SectionHeader("Artefakt-Sets", GI.CHEST) }
                items(activeSets, key = { "set_" + it.id }) { set ->
                    val owned = hero.artifacts.filter { set.pieces.contains(it) }.distinct().size
                    val activeBonuses = set.bonuses.entries
                        .filter { (threshold, _) -> owned >= (threshold.toIntOrNull() ?: 99) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(EldoriaShapes.medium)
                            .background(BgPanelTop)
                            .ornate(corner = 8.dp, ornaments = false)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${set.name} ($owned/${set.pieces.size})",
                                color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif
                            )
                            activeBonuses.forEach { (threshold, effects) ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    GameIcon(GI.CHECK, 11.dp, tint = Positive)
                                    Text(
                                        "ab $threshold Teilen: " + effects.entries.joinToString(" ") { (code, v) ->
                                            (if (v > 0) "+" else "") + v + " " + code
                                        },
                                        color = Positive, fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ---------- Zauber ----------
            item { SectionHeader("Zauber", GI.SPELL) }
            if (hero.spells.isEmpty()) {
                item {
                    Text(
                        "— keine (Magiergilde in Städten lehrt Zauber) —",
                        color = TextDim, fontSize = 11.sp, modifier = Modifier.padding(8.dp)
                    )
                }
            }
            items(hero.spells, key = { it }) { spellId ->
                val spell = vm.content.spell(spellId)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(EldoriaShapes.medium)
                        .background(BgPanelTop)
                        .ornate(corner = 8.dp, ornaments = false)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    GameIcon(GI.SPELL, 15.dp, tint = ManaBlue)
                    Text(
                        "${spell?.name ?: spellId}",
                        color = Color(0xFF9AD9E8), fontSize = 12.sp, modifier = Modifier.weight(1f).padding(start = 6.dp)
                    )
                    Text("${spell?.manaCost ?: 0} MP", color = ManaBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
            .clip(EldoriaShapes.medium)
            .background(BgPanelTop)
            .ornate(corner = 10.dp)
            .padding(12.dp)
    ) { content() }
}

@Composable
private fun SectionHeader(title: String, icon: GI? = null) {
    Row(
        Modifier.padding(top = 14.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) GameIcon(icon, 14.dp, tint = Gold)
        Text(
            title.uppercase(),
            color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Serif, letterSpacing = 1.5.sp
        )
        GoldDivider(Modifier.weight(1f))
    }
}
