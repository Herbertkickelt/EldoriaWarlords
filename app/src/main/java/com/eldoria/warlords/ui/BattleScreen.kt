package com.eldoria.warlords.ui

import com.eldoria.warlords.R
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.BattleStack
import com.eldoria.warlords.core.CombatEngine
import com.eldoria.warlords.core.Resource
import com.eldoria.warlords.core.creatureScore
import kotlin.math.min

@Composable
fun BattleScreen(vm: GameViewModel) {
    val state = vm.state ?: return
    val battle = state.battle ?: return
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    var hexSize by remember { mutableStateOf(30f) }
    var fieldOrigin by remember { mutableStateOf(Offset.Zero) }

    // Zauberziel-Auswahl: (side, spellId) → nächster Tap auf Stack wirkt
    var pendingSpell by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var showSpellDialog by remember { mutableStateOf(false) }

    // K1-17: Langdruck-Ziel der Schadensvorschau (neuer Battle-State -> Reset)
    var previewTarget by remember(battle) { mutableStateOf<BattleStack?>(null) }

    val mySide = 0 // Der Mensch ist immer der Angreifer (er initiiert)

    // Puls-Animation für die aktive Einheit
    val pulse = if (vm.settings.animations) {
        rememberInfiniteTransition(label = "activePulse").animateFloat(
            initialValue = 0.88f, targetValue = 1.06f,
            animationSpec = infiniteRepeatable(animation = tween(650), repeatMode = RepeatMode.Reverse),
            label = "pulse"
        )
    } else {
        remember { mutableStateOf(1f) }
    }

    val actorStack = battle.actor?.takeIf { it >= 0 }?.let { id -> battle.stacks.firstOrNull { it.id == id } }
    val heroTurn = battle.actor == CombatEngine.HERO_TURN_ATTACKER

    // Zielberechnung außerhalb des Canvas (Redraws durch Puls-Animation!)
    val targetIds = remember(battle) {
        if (actorStack != null && !battle.finished) {
            CombatEngine.meleeTargets(battle, vm.content, actorStack.id) to
                CombatEngine.rangedTargets(battle, vm.content, actorStack.id)
        } else emptyList<Int>() to emptyList<Int>()
    }

    // My-hom-Kampfhintergrund: Belagerung -> Belagerungs-BG, sonst Kuesten-BG
    val battleBg = if (battle.siege) R.drawable.bg_combat_siege else R.drawable.bg_combat_coast
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(battleBg),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop
        )
        androidx.compose.foundation.layout.Box(
            Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color(0x66101926), Color(0xCC101926))
                    )
                )
        )
        Column(Modifier.fillMaxSize()) {

        // ---------- Kopf: Runde + Kampfkraft + Zugreihenfolge ----------
        val powers = remember(battle) {
            battle.stacks.filter { it.count > 0 }
                .groupBy { it.side }
                .mapValues { (_, stacks) ->
                    stacks.sumOf { st ->
                        (vm.content.creature(st.creatureId)?.let { creatureScore(it) } ?: 0) * st.count
                    }
                }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .metalBar()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                GameIcon(GI.SWORDS, 15.dp, tint = Gold)
                Text(
                    "R${battle.round}",
                    color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    fontFamily = FontFamily.Serif
                )
                Text(
                    "${powers[0] ?: 0} ⟷ ${powers[1] ?: 0}",
                    color = TextDim, fontSize = 11.sp
                )
            }
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                items(battle.queue.take(10)) { actorId ->
                    val isCurrent = actorId == battle.actor
                    val stack = battle.stacks.firstOrNull { it.id == actorId }
                    val side = when {
                        actorId == CombatEngine.HERO_TURN_ATTACKER -> 0
                        actorId == CombatEngine.HERO_TURN_DEFENDER -> 1
                        stack != null -> stack.side
                        else -> 0
                    }
                    val ring = when {
                        isCurrent -> Gold
                        side == 0 -> PlayerBlue
                        else -> Blood
                    }
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(BgPanelTop)
                            .border(
                                width = if (isCurrent) 2.dp else 1.dp,
                                color = ring,
                                shape = CircleShape
                            )
                            .padding(1.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            actorId == CombatEngine.HERO_TURN_ATTACKER ->
                                PlayerEmblem(playerColor(state, state.activePlayer), 26.dp, icon = GI.HERO)
                            actorId == CombatEngine.HERO_TURN_DEFENDER ->
                                PlayerEmblem(BloodDark, 26.dp, icon = GI.SKULL)
                            stack != null -> CreaturePortrait(
                                stack.creatureId, vm.content, 27.dp,
                                badge = "${stack.count}", badgeColor = BgDeep
                            )
                            else -> GameIcon(GI.DICE, 16.dp, tint = TextDim)
                        }
                    }
                }
            }
        }

        // ---------- Schlachtfeld ----------
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(battle, pendingSpell) {
                        // Stack unter dem Finger suchen (gemeinsame Trefferermittlung
                        // fuer Tap und Langdruck – K1-17)
                        fun hitStack(offset: Offset): BattleStack? {
                            val wx = offset.x - fieldOrigin.x
                            val wy = offset.y - fieldOrigin.y
                            var best: BattleStack? = null
                            var bestD = Float.MAX_VALUE
                            battle.stacks.filter { it.count > 0 }.forEach { s ->
                                val (px0, py0) = CombatEngineHex.center(s.x, s.y, hexSize)
                                val cx = px0
                                val cy = py0 * BATTLE_TILT
                                val d = (wx - cx) * (wx - cx) + (wy - cy) * (wy - cy)
                                if (d < bestD) { bestD = d; best = s }
                            }
                            return if (bestD < (hexSize * 1.4f) * (hexSize * 1.4f)) best else null
                        }

                        // K1-17: Langdruck auf anvisierbaren Feind -> Schadensvorschau
                        fun handleLongPress(offset: Offset) {
                            val actor = actorStack ?: return
                            if (battle.finished || pendingSpell != null) return
                            val tapped = hitStack(offset) ?: return
                            if (tapped.side == actor.side) return
                            val (meleeIds, rangedIds) = targetIds
                            if (tapped.id !in meleeIds && tapped.id !in rangedIds) return
                            previewTarget = tapped
                        }

                        fun handleTap(offset: Offset) {
                            val wx = offset.x - fieldOrigin.x
                            val wy = offset.y - fieldOrigin.y
                            val tapped = hitStack(offset)

                            // Mauer-/Tor-Segment angetippt? (leere Hexes in Spalte 6)
                            if (battle.siege && actorStack != null && actorStack.side == 0) {
                                var wallY = -1
                                var wallD = Float.MAX_VALUE
                                for (wy in 0 until CombatEngine.FIELD_H) {
                                    val (cx0, cy0) = CombatEngineHex.center(CombatEngine.WALL_X, wy, hexSize)
                                    val cx = cx0
                                    val cy = cy0 * BATTLE_TILT
                                    val d = (wx - cx) * (wx - cx) + (wy - cy) * (wy - cy)
                                    if (d < wallD) { wallD = d; wallY = wy }
                                }
                                if (wallY >= 0 && wallD < (hexSize * 1.4f) * (hexSize * 1.4f) && tapped == null) {
                                    val seg = CombatEngine.wallSegmentAt(wallY)
                                    if (CombatEngine.wallAlive(battle, seg)) {
                                        if (pendingSpell != null) {
                                            pendingSpell = null // Zauber wirken nicht auf Stein
                                            return
                                        }
                                        vm.battleAttack(actorStack.id, CombatEngine.WALL_ID_BASE - seg)
                                        return
                                    }
                                }
                            }
                            if (tapped == null) return

                            // Zauber wirken?
                            if (pendingSpell != null) {
                                val (side, spellId) = pendingSpell!!
                                vm.battleCast(side, spellId, tapped.id)
                                pendingSpell = null
                                return
                            }

                            // Angriff mit aktuellem Stack
                            if (actorStack != null && tapped.side != actorStack.side) {
                                vm.battleAttack(actorStack.id, tapped.id)
                            }
                        }

                        detectTapGestures(
                            onLongPress = { offset -> handleLongPress(offset) },
                            onTap = { offset -> handleTap(offset) }
                        )
                    }
            ) {
                // Feldgröße berechnen (Basis-Hexgröße 30, auf Canvas skalieren)
                val fieldW = CombatEngine.FIELD_W
                val fieldH = CombatEngine.FIELD_H
                val baseHex = 30f
                val wBase = baseHex * 1.7320508f
                val mapW = (fieldW + 0.5f) * wBase
                val mapH = (fieldH + 0.5f) * baseHex * 1.5f * BATTLE_TILT
                val scale = min(size.width / mapW, size.height / mapH) * 0.95f
                val effHex = baseHex * scale
                hexSize = effHex
                val w2 = effHex * 1.7320508f
                val originX = (size.width - mapW * scale) / 2f
                val originY = (size.height - mapH * scale) / 2f + effHex * 0.2f
                fieldOrigin = Offset(originX, originY)

                // Hintergrund: sonnenbeschienene Lichtung, Vignette
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0xFF55703A), Color(0xFF37502A), Color(0xFF1D2A16)),
                        center = Offset(size.width * 0.5f, size.height * 0.42f),
                        radius = size.width * 0.85f
                    )
                )
                glow(size.width * 0.3f, size.height * 0.2f, size.width * 0.5f, Color(0x33FFEEB0), 0.5f)
                drawRect(
                    Brush.radialGradient(
                        listOf(Color.Transparent, Color(0x88000000)),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.width * 0.85f
                    )
                )
                // Grasbüschel als Deko
                val bgRnd = java.util.Random(42)
                repeat(16) {
                    val bx = bgRnd.nextFloat() * size.width
                    val by = bgRnd.nextFloat() * size.height
                    tuft(bx, by, effHex * 0.6f, Color(0x33255A18), Color(0x33A8D878))
                }

                for (y in 0 until fieldH) {
                    for (x in 0 until fieldW) {
                        val px = x * w2 + (if (y % 2 == 0) 0f else w2 / 2f)
                        val py = y * effHex * 1.5f * BATTLE_TILT
                        battleHex(originX + px, originY + py, effHex, if ((x + y) % 2 == 0) 0.015f else -0.015f, 0f)
                    }
                }

                // Ziel-Markierungen für den aktiven Stack (Feinde & Mauern)
                if (actorStack != null && !battle.finished) {
                    val (meleeIds, rangedIds) = targetIds
                    battle.stacks.filter { it.count > 0 && it.id in meleeIds && it.id !in rangedIds }.forEach { t ->
                        val px = t.x * w2 + (if (t.y % 2 == 0) 0f else w2 / 2f)
                        val py = t.y * effHex * 1.5f * BATTLE_TILT
                        targetHex(originX + px, originY + py, effHex, pulse.value, Blood)
                    }
                    battle.stacks.filter { it.count > 0 && it.id in rangedIds }.forEach { t ->
                        val px = t.x * w2 + (if (t.y % 2 == 0) 0f else w2 / 2f)
                        val py = t.y * effHex * 1.5f * BATTLE_TILT
                        targetHex(originX + px, originY + py, effHex, pulse.value, Gold)
                    }
                    if (battle.siege) {
                        for (seg in 0..4) {
                            val wallId = CombatEngine.WALL_ID_BASE - seg
                            if (CombatEngine.wallAlive(battle, seg) && (wallId in meleeIds || wallId in rangedIds)) {
                                CombatEngine.wallHexesOfSegment(seg).forEach { wy ->
                                    val px = CombatEngine.WALL_X * w2 + (if (wy % 2 == 0) 0f else w2 / 2f)
                                    val py = wy * effHex * 1.5f * BATTLE_TILT
                                    targetHex(originX + px, originY + py, effHex, pulse.value, Gold)
                                }
                            }
                        }
                    }
                }

                val countSp = with(density) { (effHex * 0.45f).toSp() }

                // Belagerungsmauern (Spalte 6) unter den Einheiten zeichnen
                if (battle.siege) {
                    for (seg in 0..4) {
                        val hp = battle.walls.getOrNull(seg) ?: 0
                        val hpMax = if (seg == 2) CombatEngine.GATE_HP else CombatEngine.WALL_HP
                        val hexes = CombatEngine.wallHexesOfSegment(seg)
                        hexes.forEach { wy ->
                            val px = CombatEngine.WALL_X * w2 + (if (wy % 2 == 0) 0f else w2 / 2f)
                            val py = wy * effHex * 1.5f * BATTLE_TILT
                            siegeWallHex(originX + px, originY + py, effHex, seg == 2, hp, hpMax)
                        }
                    }
                }

                // Maler-Algorithmus: Stacks hinten (kleines y) zuerst zeichnen,
                // sonst uebermalen ferne Einheiten nahe (Overlap-Bug)
                battle.stacks.filter { it.count > 0 }.sortedBy { it.y * 100 + it.x }.forEach { stack ->
                    val px = stack.x * w2 + (if (stack.y % 2 == 0) 0f else w2 / 2f)
                    val py = stack.y * effHex * 1.5f * BATTLE_TILT
                    val cx = originX + px
                    val cy = originY + py
                    val isActor = stack.id == battle.actor
                    val sideColor = if (stack.side == 0) PlayerBlue else Blood

                    // Bodenring; aktive Einheit mit goldenem Puls
                    if (isActor) activeHex(cx, cy, effHex, pulse.value) else unitBase(cx, cy, effHex, sideColor)

                    creatureFigure(cx, cy + effHex * 0.05f, effHex * 1.15f, stack.creatureId, vm.content, facing = if (stack.side == 0) 1f else -1f)
                    drawText(
                        textMeasurer, "${stack.count}",
                        topLeft = Offset(cx - effHex * 0.5f, cy + effHex * 0.25f),
                        style = TextStyle(fontSize = countSp, color = Color(0xFFF2E8D0), fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                    )
                    // HP-Balken unter der Einheit
                    val creature = vm.content.creature(stack.creatureId)
                    val hpMax = (stack.count * (creature?.hp ?: 10)).toFloat()
                    if (hpMax > 0) {
                        val frac = (stack.hpLeft / hpMax).coerceIn(0f, 1f)
                        val barY = cy + effHex * 0.78f
                        drawRect(
                            Color(0xCC0A0D12),
                            topLeft = Offset(cx - effHex * 0.5f, barY),
                            size = Size(effHex, effHex * 0.13f)
                        )
                        drawRect(
                            if (frac > 0.5f) Positive else if (frac > 0.25f) Color(0xFFD9B23C) else Negative,
                            topLeft = Offset(cx - effHex * 0.5f + 1f, barY + 1f),
                            size = Size((effHex - 2f) * frac, effHex * 0.13f - 2f)
                        )
                        drawRect(
                            GoldDark.copy(alpha = 0.8f),
                            topLeft = Offset(cx - effHex * 0.5f, barY),
                            size = Size(effHex, effHex * 0.13f),
                            style = Stroke(0.8f)
                        )
                    }
                    if (stack.defending) {
                        drawCircle(
                            SteelLight.copy(alpha = 0.9f), radius = effHex * 0.66f,
                            center = Offset(cx, cy), style = Stroke(width = 2f)
                        )
                    }
                }
            }

            if (pendingSpell != null) {
                Text(
                    "Zauberziel antippen …",
                    color = GoldLight,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(6.dp)
                        .background(BgPanelTop.copy(alpha = 0.92f), RoundedCornerShape(6.dp))
                        .ornate()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // ---------- Log ----------
        Text(
            battle.log.lastOrNull() ?: "",
            color = TextDim,
            fontSize = 12.sp,
            modifier = Modifier
                .fillMaxWidth()
                .metalBar()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )

        // ---------- Aktionen ----------
        Row(
            Modifier
                .fillMaxWidth()
                .metalBar(top = false)
                .background(BgDeep2)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (heroTurn) {
                OrnateButton("Zauber", onClick = { showSpellDialog = true }, icon = GI.SPELL, accent = ManaBlue)
                OrnateButton("Überspringen", onClick = { vm.battleSkipCast(mySide) }, icon = GI.ARROW_RIGHT, accent = TextDim)
            } else if (actorStack != null) {
                val ranged = remember(battle, actorStack.id) {
                    CombatEngine.rangedTargets(battle, vm.content, actorStack.id)
                }
                CreaturePortrait(actorStack.creatureId, vm.content, 26.dp)
                Text(
                    "${vm.content.creatureName(actorStack.creatureId)}: " +
                        (if (ranged.isNotEmpty()) "Fernkampf – Ziel antippen" else "Nahkampf – Ziel antippen"),
                    color = TextMain,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.CenterVertically).weight(1f)
                )
                OrnateButton("Warten", onClick = { vm.battleWait(actorStack.id) }, enabled = !actorStack.waited, icon = GI.WAIT, accent = TextDim)
                OrnateButton("Verteidigen", onClick = { vm.battleDefend(actorStack.id) }, icon = GI.SHIELD)
            } else {
                Spacer(Modifier.weight(1f))
            }
            OrnateButton("Auto", onClick = { vm.battleAutoResolve() }, icon = GI.AUTO)
            // K1-14 Kapitulation: Loesegeld kaufen die Armee komplett frei
            // (Flucht kostet nur die Rumpfarmee, Kapitulation nur Gold)
            val capCost = remember(battle) { vm.battleCapitulationCost() }
            if (!battle.finished && capCost > 0) {
                val gold = state.player(battle.attackerPlayer).resources[Resource.GOLD] ?: 0
                OrnateButton(
                    "Kapitulieren (${capCost}g)",
                    onClick = { vm.battleCapitulate() },
                    enabled = gold >= capCost,
                    icon = GI.GOLD,
                    accent = GoldDark
                )
            }
            if (battle.siege || battle.source.startsWith("bank") || battle.source.startsWith("guard")) {
                OrnateButton("Fliehen", onClick = { vm.battleFlee() }, icon = GI.FLEE, accent = Blood)
            }
        }
    }

    // ---------- Zauber-Dialog ----------
    if (showSpellDialog) {
        val spells = remember(battle) { CombatEngine.castableSpells(state, vm.content, mySide) }
        EldoriaDialog(
            onDismissRequest = { showSpellDialog = false },
            title = "Zauber wirken",
            icon = GI.SPELL,
            content = {
                if (spells.isEmpty()) {
                    Text(
                        "Kein Zauber verfügbar (Mana erschöpft oder bereits gewirkt).",
                        color = TextDim, fontSize = 12.sp
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    spells.forEach { spell ->
                        Column {
                            ChoiceChip(
                                text = "${spell.name} (${spell.manaCost} MP)",
                                selected = false,
                                onClick = {
                                    showSpellDialog = false
                                    pendingSpell = mySide to spell.id
                                },
                                modifier = Modifier.fillMaxWidth(),
                                icon = GI.MANA,
                                accent = ManaBlue
                            )
                            Text(
                                spell.description,
                                fontSize = 11.sp, color = TextDim,
                                modifier = Modifier.padding(start = 10.dp, top = 2.dp)
                            )
                        }
                    }
                }
            },
            buttons = {
                OrnateButton("Schließen", onClick = { showSpellDialog = false }, modifier = Modifier.fillMaxWidth(), accent = TextDim)
            }
        )
        }

        // ---------- Schadensvorschau-Dialog (K1-17: Langdruck auf Feind) ----------
        val pvTarget = previewTarget
        val pvActor = actorStack
        if (pvTarget != null && pvActor != null && !battle.finished) {
            val preview = remember(pvTarget.id, pvActor.id, battle) {
                CombatEngine.damagePreview(state, vm.content, pvActor.id, pvTarget.id)
            }
            if (preview == null) {
                previewTarget = null // Zug/Ziel inzwischen ungueltig geworden
            } else {
                EldoriaDialog(
                    onDismissRequest = { previewTarget = null },
                    title = "Schadensvorschau",
                    icon = GI.SWORDS,
                    content = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "🗡 ${vm.content.creatureName(pvActor.creatureId)} ×${pvActor.count} → " +
                                    "${vm.content.creatureName(pvTarget.creatureId)} ×${pvTarget.count}",
                                color = TextMain, fontSize = 12.sp
                            )
                            Text(
                                if (preview.ranged) "🏹 Fernkampf" else "⚔ Nahkampf",
                                color = if (preview.ranged) GoldLight else Blood,
                                fontSize = 12.sp
                            )
                            Text(
                                "Schaden: ${preview.dmgMin}–${preview.dmgMax}",
                                color = GoldLight, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Serif
                            )
                            Text(
                                if (preview.killsMax > 0) "Verluste: ${preview.killsMin}–${preview.killsMax}" else "Verluste: keine",
                                color = if (preview.killsMax > 0) Negative else TextDim, fontSize = 12.sp
                            )
                            if (preview.meleePenalty) {
                                Text("⚠ Nahkampf-Malus: Schütze schlägt halbiert zu", color = Color(0xFFD9B23C), fontSize = 11.sp)
                            }
                            if (preview.distancePenalty) {
                                Text("⚠ Distanzmalus: über ${CombatEngine.RANGED_FULL_RANGE} Hexes halber Schaden", color = Color(0xFFD9B23C), fontSize = 11.sp)
                            }
                            if (preview.retPossible) {
                                Text("↩ Vergeltung: ${preview.retMin}–${preview.retMax} Schaden", color = TextMain, fontSize = 12.sp)
                            } else {
                                Text("Keine Vergeltung", color = TextDim, fontSize = 11.sp)
                            }
                            Text("Ohne Glück und Moral eingerechnet", color = TextDim, fontSize = 10.sp)
                        }
                    },
                    buttons = {
                        OrnateButton(
                            "Angriff",
                            onClick = {
                                vm.battleAttack(pvActor.id, pvTarget.id)
                                previewTarget = null
                            },
                            icon = GI.SWORDS
                        )
                        OrnateButton("Abbrechen", onClick = { previewTarget = null }, accent = TextDim)
                    }
                )
            }
        }
    }
}

/** Spielerbasisfarben (HoMM6: Angle-Blau gegen Blut-Rot). */
private val PlayerBlue = Color(0xFF3D7FD9)

// Hex-Zentren im Schlachtfeld (identisch zur Karten-Logik)
object CombatEngineHex {
    fun center(x: Int, y: Int, size: Float): Pair<Float, Float> {
        val w = size * 1.7320508f
        val px = x * w + (if (y % 2 == 0) 0f else w / 2f)
        val py = y * size * 1.5f
        return px to py
    }
}

/** Belagerungsmauer-Segment (Stein mit Fugen, Tor mit Bogen; HP-Risse). */
private fun DrawScope.siegeWallHex(cx: Float, cy: Float, size: Float, gate: Boolean, hp: Int, hpMax: Int) {
    val frac = if (hpMax > 0) hp.toFloat() / hpMax else 1f
    if (hp <= 0) {
        // Trümmerfeld
        val rnd = java.util.Random((cx * 13 + cy).toLong())
        repeat(5) {
            val rx = cx + (rnd.nextFloat() - 0.5f) * size
            val ry = cy + (rnd.nextFloat() - 0.3f) * size * 0.8f
            circ(rx, ry, size * 0.08f, Color(0xFF5A544C))
        }
        return
    }
    val stoneA = Color(0xFFB0A898); val stoneB = Color(0xFF6E675C)
    val baseY = cy + size * 0.55f
    if (gate) {
        // Tor: Mauer mit Holztor-Bogen
        drawPath(hexPath(cx, cy, size), vg(Color(0xFF9A9284), stoneB, cy - size / 2, cy + size / 2))
        val arch = Path().apply {
            moveTo(cx - size * 0.28f, baseY)
            lineTo(cx - size * 0.28f, cy - size * 0.05f)
            quadraticBezierTo(cx, cy - size * 0.42f, cx + size * 0.28f, cy - size * 0.05f)
            lineTo(cx + size * 0.28f, baseY)
            close()
        }
        drawPath(arch, vg(Color(0xFF6B4520), Color(0xFF3A2410), cy - size * 0.4f, baseY))
        ln(cx, cy - size * 0.3f, cx, baseY, Color(0xFF1A0F04), 1.5f)
        for (i in 1..2) ln(cx - size * 0.28f, cy - size * 0.2f + i * size * 0.16f, cx + size * 0.28f, cy - size * 0.2f + i * size * 0.16f, Color(0xFF1A0F04), 1.2f)
        drawPath(hexPath(cx, cy, size - 1f), Color(0x33000000), style = Stroke(1.4f))
    } else {
        // Zinnenmauer
        rrect(cx - size * 0.62f, cy - size * 0.1f, size * 1.24f, size * 0.65f, 2f, lg(stoneA, stoneB, cx - size * 0.6f, cy - size * 0.1f, cx + size * 0.6f, baseY))
        for (i in 0..3) rrect(cx - size * 0.6f + i * size * 0.33f, cy - size * 0.22f, size * 0.14f, size * 0.14f, 1f, vg(Color(0xFFC0B8A8), stoneA, cy - size * 0.22f, cy - size * 0.08f))
        // Fugen
        for (r in 0..2) ln(cx - size * 0.62f, cy + r * size * 0.2f, cx + size * 0.62f, cy + r * size * 0.2f, Color(0x33554F46), 1f)
        drawPath(hexPath(cx, cy, size - 1f), Color(0x33000000), style = Stroke(1.2f))
    }
    // Risse je nach HP
    if (frac < 0.99f) {
        val cracks = ((1f - frac) * 4).toInt().coerceIn(1, 4)
        val rnd = java.util.Random(99L)
        repeat(cracks) {
            val x0 = cx + (rnd.nextFloat() - 0.5f) * size * 0.9f
            val y0 = cy - size * 0.15f + rnd.nextFloat() * size * 0.5f
            ln(x0, y0, x0 + size * 0.16f, y0 + size * 0.2f, Color(0x66000000), 1.6f)
        }
    }
}
