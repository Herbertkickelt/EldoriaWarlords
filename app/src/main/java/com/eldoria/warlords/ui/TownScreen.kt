package com.eldoria.warlords.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.GameEngine
import com.eldoria.warlords.core.Resource

@Composable
fun TownScreen(vm: GameViewModel, townId: String) {
    val state = vm.state ?: return
    val town = state.town(townId) ?: return
    val player = state.player(town.owner)
    val stationed = vm.stationedHeroIn(town.id)
    var caravanTarget by remember { mutableStateOf<Pair<Int, String>?>(null) }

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
                    "🏰 ${town.name}",
                    color = Color(0xFFe8b64c),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    (vm.content.faction(town.factionId)?.name ?: town.factionId) +
                        " · " + (if (town.builtToday) "heute gebaut" else "Bau möglich"),
                    color = Color(0xFFcbbfa5), fontSize = 12.sp
                )
            }
            Text("🪙 ${player.resources[Resource.GOLD] ?: 0}", color = Color(0xFFe8dcc0), fontSize = 14.sp)
            Button(
                onClick = { vm.overlay = GameViewModel.Overlay.None },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4a3b22)),
                modifier = Modifier.padding(start = 8.dp)
            ) { Text("✕") }
        }

        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {

            // ---------- Bauen ----------
            item {
                SectionTitle("🏗️ Bauen ${if (town.builtToday) "(heute fertig)" else ""}")
            }
            val buildables = vm.content.buildingsFor(town.factionId)
                .filter { it.id !in town.buildings }
            items(buildables, key = { it.id }) { b ->
                val canBuild = GameEngine.canBuild(state, vm.content, town.id, b.id)
                val missing = b.requires.filter { it !in town.buildings }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF241c13))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(b.name, color = Color(0xFFe8dcc0), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (missing.isEmpty()) b.description
                            else "Benötigt: ${missing.joinToString { vm.content.building(it)?.name ?: it }}",
                            color = if (missing.isEmpty()) Color(0xFFa89877) else Color(0xFFc56a4a),
                            fontSize = 11.sp
                        )
                        Text(
                            costString(b.cost),
                            color = Color(0xFFcbbfa5), fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = { vm.build(town.id, b.id) },
                        enabled = canBuild,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6b5426))
                    ) { Text("Bauen", fontSize = 11.sp) }
                }
            }

            // ---------- Rekrutieren ----------
            item { SectionTitle("⚔️ Rekrutieren") }
            val dwellings = town.buildings.mapNotNull { bId ->
                vm.content.building(bId)?.creatureId?.let { cid -> vm.content.creature(cid) }
            }.sortedBy { it.tier }
            items(dwellings, key = { "dw_" + it.id }) { c ->
                val available = town.available[c.id] ?: 0
                val cost1 = costString(c.cost)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF241c13))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CreatureIcon(c.id, vm.content, 34.dp)
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(
                            "${c.name} (T${c.tier})",
                            color = Color(0xFFe8dcc0), fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                        Text(
                            "⚔${c.attack} 🛡${c.defense} 🗡${c.damageMin}-${c.damageMax} ❤${c.hp}" +
                                "  ${if (c.shots > 0) "🏹${c.shots} " else ""}",
                            color = Color(0xFFa89877), fontSize = 11.sp
                        )
                        val upgraded = GameEngine.recruitUpgradeFor(state, vm.content, town.id, c.id)
                        Text(
                            "vorhanden: $available · kostet $cost1" +
                                (upgraded?.let { " · ⬆ als ${it.name}" } ?: ""),
                            color = if (upgraded != null) Color(0xFF8fd964) else Color(0xFFcbbfa5),
                            fontSize = 11.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        RecruitButton("＋1", available > 0) { vm.hireCreatures(town.id, c.id, 1) }
                        RecruitButton("＋5", available >= 5) { vm.hireCreatures(town.id, c.id, 5) }
                        RecruitButton("Alle", available > 0) { vm.hireCreatures(town.id, c.id, available) }
                    }
                }
            }

            // ---------- Held anwerben ----------
            item { SectionTitle("🍺 Held anwerben (2500 🪙)") }
            val hireable = GameEngine.hireableHeroDefs(state, town.id, vm.content)
            if (hireable.isEmpty()) {
                item {
                    Text(
                        "Niemand verfügbar (alle rekrutiert oder Limit erreicht: " +
                            "${GameEngine.heroLimitFor(state, town.owner, vm.content)}).",
                        color = Color(0xFFa89877), fontSize = 11.sp, modifier = Modifier.padding(8.dp)
                    )
                }
            }
            items(hireable, key = { "hire_" + it.id }) { h ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF241c13))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${h.name} – ${h.title}",
                            color = Color(0xFFe8dcc0), fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                        Text(
                            "⚔${h.attack} 🛡${h.defense} ✨${h.power} 📘${h.knowledge} · " +
                                "Armee: ${h.startArmy.joinToString { "${it.count}× ${vm.content.creatureName(it.creatureId)}" }}",
                            color = Color(0xFFa89877), fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = { vm.hireHero(town.id, h.id) },
                        enabled = (player.resources[Resource.GOLD] ?: 0) >= GameEngine.HIRE_HERO_COST,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6b5426))
                    ) { Text("Anwerben", fontSize = 11.sp) }
                }
            }

            // ---------- Marktplatz ----------
            if (town.buildings.contains("gen_market")) {
                item { SectionTitle("⚖️ Marktplatz (Gold ⇄ Rohstoffe)") }
                items(
                    listOf(Resource.WOOD, Resource.ORE, Resource.CRYSTAL, Resource.GEMS, Resource.AETHER),
                    key = { "res_" + it.name }
                ) { res ->
                    val have = player.resources[res] ?: 0
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF241c13))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${resourceEmoji(res)} ${have}", fontSize = 16.sp, color = Color(0xFFe8dcc0))
                        Text(
                            "  ${GameEngine.resName(res)}",
                            color = Color(0xFFcbbfa5), fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            RecruitButton("Verkauf 1 (+${GameEngine.sellValue(res)})", have > 0) {
                                vm.sellResources(town.id, res, 1)
                            }
                            RecruitButton("Kauf 1 (−${GameEngine.buyPrice(res)})", true) {
                                vm.buyResources(town.id, res, 1)
                            }
                        }
                    }
                }
            }

            // ---------- Garnison / Armee des Helden ----------
            item { SectionTitle("🏇 Armee & Garnison") }
            // Karawanen-Status
            val activeCaravans = state.caravans.filter { it.fromTownId == town.id || it.toTownId == town.id }
            if (activeCaravans.isNotEmpty()) {
                items(activeCaravans, key = { "cv_" + it.id }) { cv ->
                    Text(
                        "🚚 Karawane " + (state.towns.firstOrNull { it.id == cv.fromTownId }?.name ?: "?") +
                            " → " + (state.towns.firstOrNull { it.id == cv.toTownId }?.name ?: "?") + ": " +
                            "${cv.daysLeft} Tag(e) · ${cv.stacks.sumOf { it.count }} Einheiten",
                        color = Color(0xFFc9a34a), fontSize = 11.sp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
            item {
                Text(
                    if (stationed != null) "Held vor Ort: ${stationed.name} – tippe Stacks zum Verschieben"
                    else "Kein Held in der Stadt – Truppen gehen in die Garnison",
                    color = Color(0xFFa89877), fontSize = 11.sp
                )
            }
            if (stationed != null) {
                itemsIndexed(stationed.army.stacks) { index, stack ->
                    ArmyRow(
                        vm = vm, creatureId = stack.creatureId, count = stack.count,
                        label = "→ Garnison",
                        onClick = { vm.transferStack(stationed.id, null, index, null, town.id) }
                    )
                }
            }
            itemsIndexed(town.garrison.stacks) { index, stack ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        ArmyRow(
                            vm = vm, creatureId = stack.creatureId, count = stack.count,
                            label = if (stationed != null) "→ Held" else "",
                            enabled = stationed != null,
                            onClick = { vm.transferStack(null, town.id, index, stationed?.id, null) }
                        )
                    }
                    RecruitButton("🚚", stationed == null) { caravanTarget = index to town.id }
                }
            }
            item {
                caravanTarget?.let { (idx, fromId) ->
                    val otherTowns = vm.ownTowns().filter { it.id != fromId }
                    AlertDialog(
                    onDismissRequest = { caravanTarget = null },
                    title = { Text("🚚 Karawane senden") },
                    text = {
                        Column {
                            if (otherTowns.isEmpty()) Text("Keine anderen eigenen Städte.", color = Color(0xFFcbbfa5))
                            otherTowns.forEach { t ->
                                TextButton(onClick = {
                                    vm.sendCaravan(fromId, t.id, idx)
                                    caravanTarget = null
                                }) { Text(t.name, color = Color(0xFFe8b64c)) }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { caravanTarget = null }) { Text("Abbrechen") }
                    }
                )
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun ArmyRow(
    vm: GameViewModel,
    creatureId: String,
    count: Int,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val c = vm.content.creature(creatureId)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF2e2417))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CreatureIcon(creatureId, vm.content, 30.dp)
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text("${c?.name ?: creatureId} ×$count", color = Color(0xFFe8dcc0), fontSize = 13.sp)
            if (c != null) {
                Text(
                    "⚔${c.attack} 🛡${c.defense} 🗡${c.damageMin}-${c.damageMax} ❤${c.hp}",
                    color = Color(0xFFa89877), fontSize = 11.sp
                )
            }
        }
        if (label.isNotEmpty()) {
            Text(label, color = if (enabled) Color(0xFFe8b64c) else Color(0xFF6b6355), fontSize = 11.sp)
        }
    }
}

@Composable
private fun RecruitButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6b5426)),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        modifier = Modifier.height(32.dp)
    ) { Text(label, fontSize = 10.sp) }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        color = Color(0xFFe8b64c),
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
    )
}

fun costString(cost: Map<Resource, Int>): String =
    cost.entries.joinToString(" ") { "${resourceEmoji(it.key)}${it.value}" }.ifEmpty { "kostenlos" }
