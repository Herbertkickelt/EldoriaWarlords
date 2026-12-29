package com.eldoria.warlords.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.R
import com.eldoria.warlords.core.CreatureDef
import com.eldoria.warlords.core.GameEngine
import com.eldoria.warlords.core.Resource

@Composable
fun TownScreen(vm: GameViewModel, townId: String) {
    val state = vm.state ?: return
    val town = state.town(townId) ?: return
    val player = state.player(town.owner)
    val stationed = vm.stationedHeroIn(town.id)
    val townHeroes = vm.heroesInTown(town.id)
    val selFrom = vm.tradeFromId?.takeIf { id -> townHeroes.any { it.id == id } }
        ?: townHeroes.firstOrNull()?.id ?: ""
    val selTo = vm.tradeToId?.takeIf { id -> townHeroes.any { it.id == id && id != selFrom } }
        ?: townHeroes.firstOrNull { it.id != selFrom }?.id ?: ""
    var caravanTarget by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var upChoices by remember { mutableStateOf<Triple<String, String, Int>?>(null) }
    var choiceList by remember { mutableStateOf<List<Pair<com.eldoria.warlords.core.CreatureDef, Map<com.eldoria.warlords.core.Resource, Int>>>>(emptyList()) }

    // My-hom-Stadthintergrund: dunkle Fraktion -> Obsidian-BG, helle -> Perlen-BG
    val townBg = if (mhTownStyle(town.factionId).first) R.drawable.bg_town_dark else R.drawable.bg_town_light
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(townBg),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
        androidx.compose.foundation.layout.Box(
            Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color(0x88101926), Color(0xE6101926))
                    )
                )
        )
        Column(Modifier.fillMaxSize()) {

        // Kopf: Metallbar mit Stadtname, Faktion, Gold
        Row(
            Modifier
                .fillMaxWidth()
                .metalBar()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GameIcon(GI.TOWN, 24.dp, tint = Gold)
            Column(Modifier.weight(1f)) {
                Text(
                    town.name,
                    color = GoldLight, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif, letterSpacing = 0.5.sp
                )
                Text(
                    (vm.content.faction(town.factionId)?.name ?: town.factionId) +
                        " · " + (if (town.builtToday) "heute gebaut" else "Bau möglich"),
                    color = TextDim, fontSize = 11.5.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                GameIcon(GI.GOLD, 15.dp)
                Text("${player.resources[Resource.GOLD] ?: 0}", color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            OrnateIconButton(GI.CLOSE, onClick = { vm.overlay = GameViewModel.Overlay.None }, size = 30.dp, iconSize = 15.dp)
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {

            // ---------- Bauen ----------
            item { SectionTitle("Bauen" + if (town.builtToday) " · heute fertig" else "", GI.BUILD) }
            val buildables = vm.content.buildingsFor(town.factionId)
                .filter { it.id !in town.buildings }
            items(buildables, key = { it.id }) { b ->
                val canBuild = GameEngine.canBuild(state, vm.content, town.id, b.id)
                val missing = b.requires.filter { it !in town.buildings }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(EldoriaShapes.medium)
                        .background(BgPanelTop)
                        .ornate(corner = 8.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(b.name, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                        Text(
                            if (missing.isEmpty()) b.description
                            else "Benötigt: ${missing.joinToString { vm.content.building(it)?.name ?: it }}",
                            color = if (missing.isEmpty()) TextDim else Negative,
                            fontSize = 11.sp, lineHeight = 14.sp
                        )
                        Text(
                            costString(b.cost),
                            color = TextDim, fontSize = 11.sp
                        )
                    }
                    OrnateButton(
                        "Bauen", onClick = { vm.build(town.id, b.id) },
                        enabled = canBuild, icon = GI.BUILD,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }

            // ---------- Rekrutieren ----------
            item { SectionTitle("Rekrutieren", GI.RECRUIT) }
            val dwellings = town.buildings.mapNotNull { bId ->
                vm.content.building(bId)?.creatureId?.let { cid -> vm.content.creature(cid) }
            }.sortedBy { it.tier }
            items(dwellings, key = { "dw_" + it.id }) { c ->
                val available = town.available[c.id] ?: 0
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(EldoriaShapes.medium)
                        .background(BgPanelTop)
                        .ornate(corner = 8.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CreaturePortrait(c.id, vm.content, 40.dp)
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(
                            "${c.name} · Stufe ${c.tier}",
                            color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif
                        )
                        CreatureStatRow(c)
                        val upgraded = GameEngine.recruitUpgradeFor(state, vm.content, town.id, c.id)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("vorhanden: $available", color = TextDim, fontSize = 11.sp)
                            Text(costString(c.cost), color = TextDim, fontSize = 11.sp)
                            if (upgraded != null) {
                                GameIcon(GI.ARROW_RIGHT, 10.dp, tint = Positive)
                                Text("als ${upgraded.name}", color = Positive, fontSize = 11.sp)
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.End) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            MiniButton("+1", available > 0) { vm.hireCreatures(town.id, c.id, 1) }
                            MiniButton("+5", available >= 5) { vm.hireCreatures(town.id, c.id, 5) }
                        }
                        MiniButton("Alle ($available)", available > 0) { vm.hireCreatures(town.id, c.id, available) }
                    }
                }
            }

            // ---------- Held anwerben ----------
            item { SectionTitle("Held anwerben · ${GameEngine.HIRE_HERO_COST} Gold", GI.HERO) }
            val hireable = GameEngine.hireableHeroDefs(state, town.id, vm.content)
            if (hireable.isEmpty()) {
                item {
                    Text(
                        "Niemand verfügbar (alle rekrutiert oder Limit erreicht: " +
                            "${GameEngine.heroLimitFor(state, town.owner, vm.content)}).",
                        color = TextDim, fontSize = 11.sp, modifier = Modifier.padding(8.dp)
                    )
                }
            }
            items(hireable, key = { "hire_" + it.id }) { h ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(EldoriaShapes.medium)
                        .background(BgPanelTop)
                        .ornate(corner = 8.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroPortrait(h.factionId, h.classId, h.portraitSeed, Modifier.size(40.dp))
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(
                            "${h.name} – ${h.title}",
                            color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatBadge(GI.ATTACK, "${h.attack}"); StatBadge(GI.DEFENSE, "${h.defense}")
                            StatBadge(GI.POWER, "${h.power}"); StatBadge(GI.KNOWLEDGE, "${h.knowledge}")
                        }
                        Text(
                            "Armee: ${h.startArmy.joinToString { "${it.count}× ${vm.content.creatureName(it.creatureId)}" }}",
                            color = TextDim, fontSize = 11.sp
                        )
                    }
                    OrnateButton(
                        "Anwerben", onClick = { vm.hireHero(town.id, h.id) },
                        enabled = (player.resources[Resource.GOLD] ?: 0) >= GameEngine.HIRE_HERO_COST,
                        icon = GI.HERO
                    )
                }
            }

            // ---------- Marktplatz ----------
            if (town.buildings.contains("gen_market")) {
                item { SectionTitle("Marktplatz · Gold ⇄ Rohstoffe", GI.MARKET) }
                items(
                    listOf(Resource.WOOD, Resource.ORE, Resource.CRYSTAL, Resource.GEMS, Resource.AETHER),
                    key = { "res_" + it.name }
                ) { res ->
                    val have = player.resources[res] ?: 0
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(EldoriaShapes.medium)
                            .background(BgPanelTop)
                            .ornate(corner = 8.dp)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            GameIcon(resourceIcon(res), 17.dp)
                            Text("$have", fontSize = 15.sp, color = TextMain, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            "  ${GameEngine.resName(res)}",
                            color = TextDim, fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            MiniButton("Verkauf 1 (+${GameEngine.sellValue(res)})", have > 0) {
                                vm.sellResources(town.id, res, 1)
                            }
                            MiniButton("Kauf 1 (−${GameEngine.buyPrice(res)})", true) {
                                vm.buyResources(town.id, res, 1)
                            }
                        }
                    }
                }
            }

            // ---------- Garnison / Armee des Helden ----------
            item { SectionTitle("Armee & Garnison", GI.SHIELD) }
            // Karawanen-Status
            val activeCaravans = state.caravans.filter { it.fromTownId == town.id || it.toTownId == town.id }
            if (activeCaravans.isNotEmpty()) {
                items(activeCaravans, key = { "cv_" + it.id }) { cv ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                        GameIcon(GI.CARAVAN, 13.dp, tint = Gold)
                        Text(
                            "Karawane " + (state.towns.firstOrNull { it.id == cv.fromTownId }?.name ?: "?") +
                                " → " + (state.towns.firstOrNull { it.id == cv.toTownId }?.name ?: "?") + ": " +
                                "${cv.daysLeft} Tag(e) · ${cv.stacks.sumOf { it.count }} Einheiten",
                            color = Gold, fontSize = 11.sp
                        )
                    }
                }
            }
            item {
                Text(
                    if (stationed != null) "Held vor Ort: ${stationed.name} – tippe Stacks zum Verschieben"
                    else "Kein Held in der Stadt – Truppen gehen in die Garnison",
                    color = TextDim, fontSize = 11.sp
                )
            }
            if (stationed != null) {
                itemsIndexed(stationed.army.stacks) { index, stack ->
                    val options = vm.stackUpgradeOptions(town.id, stationed.id, index)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            ArmyRow(
                                vm = vm, creatureId = stack.creatureId, count = stack.count,
                                label = "→ Garnison",
                                onClick = { vm.transferStack(stationed.id, null, index, null, town.id) }
                            )
                        }
                        if (options.isNotEmpty()) {
                            MiniButton("UP " + costString(options.first().second), true) {
                                upChoices = Triple(town.id, stationed.id, index)
                                choiceList = options
                            }
                        }
                    }
                }
            }
            itemsIndexed(town.garrison.stacks) { index, stack ->
                val options = vm.stackUpgradeOptions(town.id, null, index)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        ArmyRow(
                            vm = vm, creatureId = stack.creatureId, count = stack.count,
                            label = if (stationed != null) "→ Held" else "",
                            enabled = stationed != null,
                            onClick = { vm.transferStack(null, town.id, index, stationed?.id, null) }
                        )
                    }
                    if (options.isNotEmpty()) {
                        MiniButton("UP " + costString(options.first().second), true) {
                            upChoices = Triple(town.id, "", index)
                            choiceList = options
                        }
                    }
                    MiniButton("Karawane", stationed == null, icon = GI.CARAVAN) { caravanTarget = index to town.id }
                }
            }
            item {
                caravanTarget?.let { (idx, fromId) ->
                    val otherTowns = vm.ownTowns().filter { it.id != fromId }
                    EldoriaDialog(
                        onDismissRequest = { caravanTarget = null },
                        title = "Karawane senden",
                        icon = GI.CARAVAN,
                        content = {
                            if (otherTowns.isEmpty()) Text("Keine anderen eigenen Städte.", color = TextDim, fontSize = 12.sp)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                otherTowns.forEach { t ->
                                    ChoiceChip(
                                        text = t.name, selected = false,
                                        onClick = {
                                            vm.sendCaravan(fromId, t.id, idx)
                                            caravanTarget = null
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        icon = GI.TOWN
                                    )
                                }
                            }
                        },
                        buttons = {
                            OrnateButton("Abbrechen", onClick = { caravanTarget = null }, accent = TextDim, modifier = Modifier.fillMaxWidth())
                        }
                    )
                }
            }
            // ---------- Helden-Handel ----------
            if (townHeroes.size >= 2) {
                item { SectionTitle("🤝 Helden-Handel") }
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF2A323D))
                            .border(1.dp, Gold, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Von:", color = Color(0xFFa89877), fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            townHeroes.forEach { h ->
                                ChoiceChip(
                                    text = h.name.split(" ")[0],
                                    selected = selFrom == h.id,
                                    onClick = {
                                        vm.tradeFromId = h.id
                                        if (vm.tradeToId == h.id) vm.tradeToId = null
                                    }
                                )
                            }
                        }
                        Text("Nach:", color = Color(0xFFa89877), fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            townHeroes.filter { it.id != selFrom }.forEach { h ->
                                ChoiceChip(
                                    text = h.name.split(" ")[0],
                                    selected = selTo == h.id,
                                    onClick = { vm.tradeToId = h.id }
                                )
                            }
                        }
                        val fromHero = townHeroes.firstOrNull { it.id == selFrom }
                        val toHero = townHeroes.firstOrNull { it.id == selTo && it.id != selFrom }
                        if (fromHero == null || toHero == null) {
                            Text("Ziel-Held wahlen.", color = Color(0xFFa89877), fontSize = 11.sp)
                        }
                        if (fromHero != null && toHero != null) {
                            fromHero.army.stacks.forEachIndexed { idx, st ->
                                val c = vm.content.creature(st.creatureId)
                                if (c != null) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF1F2630))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CreatureStatRow(c)
                                        Spacer(Modifier.weight(1f))
                                        Text("x" + st.count, color = Color(0xFFe8dcc0), fontSize = 12.sp, modifier = Modifier.padding(end = 6.dp))
                                        MiniButton("1", true) { vm.transferCreatureHeroToHero(town.id, fromHero.id, toHero.id, idx, 1) }
                                        MiniButton("1/2", st.count >= 2) { vm.transferCreatureHeroToHero(town.id, fromHero.id, toHero.id, idx, st.count / 2) }
                                        MiniButton("Alle", true) { vm.transferCreatureHeroToHero(town.id, fromHero.id, toHero.id, idx, st.count) }
                                    }
                                }
                            }
                            if (fromHero.artifacts.isNotEmpty()) {
                                Text("Artefakte:", color = Color(0xFFa89877), fontSize = 11.sp)
                                fromHero.artifacts.forEach { artId ->
                                    val art = vm.content.artifact(artId)
                                    Row(
                                        Modifier.fillMaxWidth().padding(vertical = 1.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Gem " + (art?.name ?: artId),
                                            color = Color(0xFFe8dcc0), fontSize = 12.sp, modifier = Modifier.weight(1f)
                                        )
                                        MiniButton("-> " + toHero.name.split(" ")[0], true) {
                                            vm.transferArtifact(town.id, fromHero.id, toHero.id, artId)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            upChoices?.let { (tId, hId, idx) ->
                item {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { upChoices = null },
                        title = { Text("⬆ Aufwertung wählen", fontWeight = FontWeight.Bold) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                choiceList.forEach { (upCreature, diff) ->
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF1F2630))
                                            .clickable {
                                                vm.upgradeStackChoice(tId, hId.ifEmpty { null }, idx, upCreature.id)
                                                upChoices = null
                                            }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(upCreature.name, color = Color(0xFFe8b64c), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                            Text(
                                                "⚔" + upCreature.attack + " 🛡" + upCreature.defense +
                                                    " 🗡" + upCreature.damageMin + "-" + upCreature.damageMax +
                                                    " ❤" + upCreature.hp + (upCreature.description.takeIf { it.isNotBlank() }?.let { " · " + it } ?: ""),
                                                color = Color(0xFFa89877), fontSize = 11.sp
                                            )
                                        }
                                        Text(costString(diff), color = Color(0xFFe8dcc0), fontSize = 12.sp)
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = { upChoices = null }) {
                                Text("Abbrechen")
                            }
                        }
                    )
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
        }
    }
}

/** Kreatur-Wertezeile mit Vektor-Icons statt Emojis. */
@Composable
private fun CreatureStatRow(c: CreatureDef) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        StatBadge(GI.ATTACK, "${c.attack}")
        StatBadge(GI.DEFENSE, "${c.defense}")
        StatBadge(GI.DICE, "${c.damageMin}-${c.damageMax}")
        StatBadge(GI.HP, "${c.hp}")
        if (c.shots > 0) StatBadge(GI.TARGET, "${c.shots}")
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
            .padding(vertical = 3.dp)
            .clip(EldoriaShapes.medium)
            .background(BgPanelTop)
            .ornate(corner = 8.dp, accent = if (enabled) Gold else Bronze)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CreaturePortrait(creatureId, vm.content, 34.dp)
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text("${c?.name ?: creatureId} ×$count", color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            if (c != null) CreatureStatRow(c)
        }
        if (label.isNotEmpty()) {
            Text(label, color = if (enabled) GoldLight else TextMuted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun MiniButton(label: String, enabled: Boolean, icon: GI? = null, onClick: () -> Unit) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        Modifier
            .clip(EldoriaShapes.small)
            .background(if (enabled) BgPanelLight else BgPanelTop)
            .ornate(corner = 6.dp, accent = if (enabled) Gold else Bronze)
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (icon != null) GameIcon(icon, 12.dp, tint = if (enabled) GoldLight else TextMuted)
        Text(
            label, fontSize = 10.5.sp,
            color = if (enabled) TextMain else TextMuted,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SectionTitle(title: String, icon: GI? = null) {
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

fun costString(cost: Map<Resource, Int>): String =
    cost.entries.joinToString("  ") { "${GameEngine.resName(it.key)} ${it.value}" }.ifEmpty { "kostenlos" }