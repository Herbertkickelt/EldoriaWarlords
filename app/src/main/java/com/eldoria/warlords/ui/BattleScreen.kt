package com.eldoria.warlords.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.BattleStack
import com.eldoria.warlords.core.CombatEngine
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

    val mySide = 0 // Der Mensch ist immer der Angreifer (er initiiert)

    // Puls-Animation für die aktive Einheit
    val pulse = if (vm.settings.animations) {
        androidx.compose.animation.core.rememberInfiniteTransition(label = "activePulse")
            .animateFloat(
                initialValue = 0.88f,
                targetValue = 1.06f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = androidx.compose.animation.core.tween(650),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                ),
                label = "pulse"
            )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(1f) }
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

    Column(Modifier.fillMaxSize().background(Color(0xFF0f0c08))) {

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
                .background(Color(0xE6241c13))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "⚔ R${battle.round}  💪${powers[0] ?: 0} ⟷ ${powers[1] ?: 0}",
                color = Color(0xFFe8b64c),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.padding(end = 8.dp)
            )
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(battle.queue.take(10)) { actorId ->
                    val isCurrent = actorId == battle.actor
                    val stack = battle.stacks.firstOrNull { it.id == actorId }
                    val label = when {
                        actorId == CombatEngine.HERO_TURN_ATTACKER -> "🧙"
                        actorId == CombatEngine.HERO_TURN_DEFENDER -> "😈"
                        stack != null -> "${creatureEmoji(stack.creatureId)}${stack.count}"
                        else -> "?"
                    }
                    val side = when {
                        actorId == CombatEngine.HERO_TURN_ATTACKER -> 0
                        actorId == CombatEngine.HERO_TURN_DEFENDER -> 1
                        stack != null -> stack.side
                        else -> 0
                    }
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(
                                when {
                                    isCurrent -> Color(0xFFe8b64c)
                                    side == 0 -> Color(0xFF3a5a7a)
                                    else -> Color(0xFF7a3a3a)
                                }
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(label, fontSize = 11.sp, color = if (isCurrent) Color(0xFF1b140e) else Color.White)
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
                        detectTapGestures { offset ->
                            val wx = offset.x - fieldOrigin.x
                            val wy = offset.y - fieldOrigin.y
                            // nächstliegendes Hex suchen
                            var best: BattleStack? = null
                            var bestD = Float.MAX_VALUE
                            battle.stacks.filter { it.count > 0 }.forEach { s ->
                                val (px0, py0) = CombatEngineHex.center(s.x, s.y, hexSize)
                                val cx = px0
                                val cy = py0 * BATTLE_TILT
                                val d = (wx - cx) * (wx - cx) + (wy - cy) * (wy - cy)
                                if (d < bestD) { bestD = d; best = s }
                            }
                            val tapped = if (bestD < (hexSize * 1.4f) * (hexSize * 1.4f)) best else null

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
                                            return@detectTapGestures
                                        }
                                        vm.battleAttack(actorStack.id, CombatEngine.WALL_ID_BASE - seg)
                                        return@detectTapGestures
                                    }
                                }
                            }
                            if (tapped == null) return@detectTapGestures

                            // Zauber wirken?
                            if (pendingSpell != null) {
                                val (side, spellId) = pendingSpell!!
                                vm.battleCast(side, spellId, tapped.id)
                                pendingSpell = null
                                return@detectTapGestures
                            }

                            // Angriff mit aktuellem Stack
                            if (actorStack != null && tapped.side != actorStack.side) {
                                vm.battleAttack(actorStack.id, tapped.id)
                            }
                        }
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

                // Hintergrund: radiales Licht + Terrainflecken
                drawRect(
                    Brush.radialGradient(
                        listOf(Color(0xFF2b3820), Color(0xFF141a0e)),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.width * 0.75f
                    )
                )
                val bgRnd = java.util.Random(42)
                repeat(14) {
                    val bx = bgRnd.nextFloat() * size.width
                    val by = bgRnd.nextFloat() * size.height
                    drawOval(
                        Color(0x14FFFFFF),
                        topLeft = Offset(bx, by),
                        size = Size(bgRnd.nextFloat() * 60f + 20f, bgRnd.nextFloat() * 24f + 8f)
                    )
                }

                for (y in 0 until fieldH) {
                    for (x in 0 until fieldW) {
                        val px = x * w2 + (if (y % 2 == 0) 0f else w2 / 2f)
                        val py = y * effHex * 1.5f * BATTLE_TILT
                        battleHex(originX + px, originY + py, effHex)
                    }
                }

                // Ziel-Markierungen für den aktiven Stack (Feinde & Mauern)
                if (actorStack != null && !battle.finished) {
                    val (meleeIds, rangedIds) = targetIds
                    battle.stacks.filter { it.count > 0 && it.id in meleeIds && it.id !in rangedIds }.forEach { t ->
                        val px = t.x * w2 + (if (t.y % 2 == 0) 0f else w2 / 2f)
                        val py = t.y * effHex * 1.5f * BATTLE_TILT
                        targetHex(originX + px, originY + py, effHex, Color(0xFFe05a3a))
                    }
                    battle.stacks.filter { it.count > 0 && it.id in rangedIds }.forEach { t ->
                        val px = t.x * w2 + (if (t.y % 2 == 0) 0f else w2 / 2f)
                        val py = t.y * effHex * 1.5f * BATTLE_TILT
                        targetHex(originX + px, originY + py, effHex, Color(0xFFc8a23c))
                    }
                    if (battle.siege) {
                        for (seg in 0..4) {
                            val wallId = CombatEngine.WALL_ID_BASE - seg
                            if (CombatEngine.wallAlive(battle, seg) && (wallId in meleeIds || wallId in rangedIds)) {
                                CombatEngine.wallHexesOfSegment(seg).forEach { wy ->
                                    val px = CombatEngine.WALL_X * w2 + (if (wy % 2 == 0) 0f else w2 / 2f)
                                    val py = wy * effHex * 1.5f * BATTLE_TILT
                                    targetHex(originX + px, originY + py, effHex, Color(0xFFc8a23c))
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

                battle.stacks.filter { it.count > 0 }.forEach { stack ->
                    val px = stack.x * w2 + (if (stack.y % 2 == 0) 0f else w2 / 2f)
                    val py = stack.y * effHex * 1.5f * BATTLE_TILT
                    val cx = originX + px
                    val cy = originY + py
                    val isActor = stack.id == battle.actor
                    val sideColor = if (stack.side == 0) Color(0xFF4a90d9) else Color(0xFFd94a4a)

                    // Podest mit Puls für die aktive Einheit
                    podest(cx, cy + effHex * 0.42f, effHex * 0.52f, sideColor, isActor, pulse.value)

                    creatureFigure(cx, cy + effHex * 0.05f, effHex * 1.15f, stack.creatureId, vm.content, facing = if (stack.side == 0) 1 else -1)
                    drawText(
                        textMeasurer, "${stack.count}",
                        topLeft = Offset(cx - effHex * 0.5f, cy + effHex * 0.25f),
                        style = TextStyle(fontSize = countSp, color = Color(0xFFe8dcc0), fontWeight = FontWeight.Bold)
                    )
                    // HP-Balken
                    val creature = vm.content.creature(stack.creatureId)
                    val hpMax = (stack.count * (creature?.hp ?: 10)).toFloat()
                    if (hpMax > 0) {
                        val frac = (stack.hpLeft / hpMax).coerceIn(0f, 1f)
                        drawRect(
                            Color(0xFF553322),
                            topLeft = Offset(cx - effHex * 0.5f, cy + effHex * 0.75f),
                            size = androidx.compose.ui.geometry.Size(effHex, effHex * 0.14f)
                        )
                        drawRect(
                            if (frac > 0.5f) Color(0xFF5aa05a) else if (frac > 0.25f) Color(0xFFc8b23c) else Color(0xFFc85a3c),
                            topLeft = Offset(cx - effHex * 0.5f, cy + effHex * 0.75f),
                            size = androidx.compose.ui.geometry.Size(effHex * frac, effHex * 0.14f)
                        )
                    }
                    if (stack.defending) {
                        drawCircle(
                            Color(0xFF9ab8d9), radius = effHex * 0.66f,
                            center = Offset(cx, cy), style = Stroke(width = 2.5f)
                        )
                    }
                }
            }

            if (pendingSpell != null) {
                Text(
                    "Zauberziel antippen …",
                    color = Color(0xFFe8b64c),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(6.dp)
                        .background(Color(0xCC1b140e), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // ---------- Log ----------
        Text(
            battle.log.lastOrNull() ?: "",
            color = Color(0xFFcbbfa5),
            fontSize = 12.sp,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xCC1b140e))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )

        // ---------- Aktionen ----------
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0xE6241c13))
                .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            if (heroTurn) {
                Button(
                    onClick = { showSpellDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4a3b22))
                ) { Text("✨ Zauber", fontSize = 12.sp) }
                Button(
                    onClick = { vm.battleSkipCast(mySide) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4a3b22))
                ) { Text("⏩ Überspringen", fontSize = 12.sp) }
            } else if (actorStack != null) {
                val melee = remember(battle, actorStack.id) {
                    CombatEngine.meleeTargets(battle, vm.content, actorStack.id)
                }
                val ranged = remember(battle, actorStack.id) {
                    CombatEngine.rangedTargets(battle, vm.content, actorStack.id)
                }
                Text(
                    "🎯 ${creatureEmoji(actorStack.creatureId)} ${vm.content.creatureName(actorStack.creatureId)}: " +
                        (if (ranged.isNotEmpty()) "Fernkampf – Ziel antippen" else "Nahkampf – Ziel antippen"),
                    color = Color(0xFFe8dcc0),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                Button(
                    onClick = { vm.battleWait(actorStack.id) },
                    enabled = !actorStack.waited,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4a3b22))
                ) { Text("⏳", fontSize = 14.sp) }
                Button(
                    onClick = { vm.battleDefend(actorStack.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4a3b22))
                ) { Text("🛡️", fontSize = 14.sp) }
            }
            Button(
                onClick = { vm.battleAutoResolve() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7a5c1f))
            ) { Text("🤖 Auto", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            if (battle.siege || battle.source.startsWith("bank") || battle.source.startsWith("guard")) {
                Button(
                    onClick = { vm.battleFlee() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6b2a1f))
                ) { Text("🏃 Fliehen", fontSize = 12.sp) }
            }
        }
    }

    // ---------- Zauber-Dialog ----------
    if (showSpellDialog) {
        val spells = remember(battle) { CombatEngine.castableSpells(state, vm.content, mySide) }
        AlertDialog(
            onDismissRequest = { showSpellDialog = false },
            title = { Text("✨ Zauber wirken") },
            text = {
                Column {
                    if (spells.isEmpty()) {
                        Text(
                            "Kein Zauber verfügbar (Mana erschöpft oder bereits gewirkt).",
                            color = Color(0xFFe8dcc0)
                        )
                    }
                    spells.forEach { spell ->
                        TextButton(onClick = {
                            showSpellDialog = false
                            pendingSpell = mySide to spell.id
                        }) {
                            Column {
                                Text(
                                    "${spell.name} (${spell.manaCost} MP)",
                                    color = Color(0xFFe8b64c), fontWeight = FontWeight.Bold
                                )
                                Text(spell.description, fontSize = 11.sp, color = Color(0xFFcbbfa5))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpellDialog = false }) { Text("Schließen") }
            }
        )
    }
}

// Hex-Zentren im Schlachtfeld (identisch zur Karten-Logik)
object CombatEngineHex {
    fun center(x: Int, y: Int, size: Float): Pair<Float, Float> {
        val w = size * 1.7320508f
        val px = x * w + (if (y % 2 == 0) 0f else w / 2f)
        val py = y * size * 1.5f
        return px to py
    }
}

private fun battleHexPath(cx: Float, cy: Float, size: Float): Path {
    val p = Path()
    val h = size * 0.8660254f
    p.moveTo(cx + h, cy - size / 2)
    p.lineTo(cx + h, cy + size / 2)
    p.lineTo(cx, cy + size)
    p.lineTo(cx - h, cy + size / 2)
    p.lineTo(cx - h, cy - size / 2)
    p.lineTo(cx, cy - size)
    p.close()
    return p
}
