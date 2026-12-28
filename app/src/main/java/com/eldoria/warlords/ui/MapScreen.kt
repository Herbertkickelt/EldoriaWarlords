package com.eldoria.warlords.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.GameEngine
import com.eldoria.warlords.core.Hex
import com.eldoria.warlords.core.HexMath
import com.eldoria.warlords.core.HeroSystem
import kotlin.math.min

private const val HEX_SIZE = 34f

private data class TextSizes(val emoji: TextUnit, val objectIcon: TextUnit, val small: TextUnit, val hero: TextUnit)

private data class Camera(var offsetX: Float = 0f, var offsetY: Float = 0f, var scale: Float = 1f)

@Composable
fun MapScreen(vm: GameViewModel) {
    val state = vm.state ?: return
    var camera by remember { mutableStateOf(Camera()) }
    var initialized by remember { mutableStateOf(false) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var showLog by remember { mutableStateOf(false) }

    // Tutorial (erste Partie, 4 Schritte)
    val tutorialSteps = remember(vm.settings.language) {
        val en = vm.settings.language == "en"
        listOf(
            if (en) "Tap a highlighted hex: your hero moves, collects gold and fights guards." else "Tippe ein markiertes Feld: Dein Held bewegt sich, sammelt Gold und kämpft Wächter an.",
            if (en) "Tap a 🏰 town chip below: build one building per day and recruit creatures." else "Tippe unten auf einen 🏰 Stadt-Chip: 1 Gebäude pro Tag bauen und Kreaturen rekrutieren.",
            if (en) "'End day' lets all AI players take their turn. Week 2 brings creature growth!" else "'Tag beenden' lässt alle KI-Spieler ziehen. Woche 2 bringt Kreaturen-Wachstum!",
            if (en) "Capture mines for income, forts conquer nearby mines, and the Tear of Asha wins instantly. Good luck!" else "Minen bringen Einkommen, Festungen erobern Minen im Umkreis, die Träne der Ascha gewinnt sofort. Viel Erfolg!"
        )
    }
    var tutorialStep by remember { mutableStateOf(0) }
    if (!vm.settings.tutorialDone && tutorialStep < tutorialSteps.size && state.battle == null && state.winner == null) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
        Column(
            Modifier
                .padding(24.dp)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xF0241c13))
                    .border(2.dp, Color(0xFFe8b64c), RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(
                    (if (vm.settings.language == "en") "Tutorial " else "Tutorial ") + (tutorialStep + 1) + "/" + tutorialSteps.size,
                    color = Color(0xFFe8b64c), fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                Text(
                    tutorialSteps[tutorialStep],
                    color = Color(0xFFe8dcc0), fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.TextButton(onClick = {
                        vm.updateSettings { it.copy(tutorialDone = true) }
                    }) {
                        Text(if (vm.settings.language == "en") "Skip" else "Überspringen", fontSize = 12.sp, color = Color(0xFFa89877))
                    }
                    androidx.compose.material3.Button(
                        onClick = {
                            if (tutorialStep + 1 >= tutorialSteps.size) {
                                vm.updateSettings { it.copy(tutorialDone = true) }
                            } else {
                                tutorialStep++
                            }
                        },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFF7a5c1f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            if (tutorialStep + 1 >= tutorialSteps.size)
                                (if (vm.settings.language == "en") "Let's go!" else "Los geht's!")
                            else
                                (if (vm.settings.language == "en") "Next" else "Weiter"),
                            fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    // Hotseat: Spielerwechsel-Dialog, wenn der aktive Mensch wechselt
    val humanCount = state.players.count { p -> p.isHuman && p.id !in state.eliminated }
    var handoffSeen by remember(state.seed) { mutableStateOf(state.activePlayer) }
    var showHandoff by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(state.activePlayer) {
        if (humanCount > 1 && handoffSeen != state.activePlayer) {
            handoffSeen = state.activePlayer
            showHandoff = true
        }
    }
    // pulsierender Auswahl-Ring
    val selPulse = if (vm.settings.animations) {
        androidx.compose.animation.core.rememberInfiniteTransition(label = "selPulse")
            .animateFloat(
                initialValue = 0.92f,
                targetValue = 1.1f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = androidx.compose.animation.core.tween(700),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                ),
                label = "sel"
            )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(1f) }
    }
    if (showHandoff) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showHandoff = false },
            title = { Text("🔄 Spielerwechsel") },
            text = {
                Text(
                    "${state.player(state.activePlayer).name} (${vm.content.faction(state.player(state.activePlayer).factionId)?.name}) ist jetzt am Zug.",
                    color = Color(0xFFe8dcc0)
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showHandoff = false }) {
                    Text("Los!")
                }
            }
        )
    }

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val textSizes = remember(density) {
        with(density) {
            TextSizes(
                emoji = (HEX_SIZE * 0.9f).toSp(),
                objectIcon = (HEX_SIZE * 1.0f).toSp(),
                small = (HEX_SIZE * 0.5f).toSp(),
                hero = (HEX_SIZE * 0.65f).toSp()
            )
        }
    }
    val playerColor = playerColor(state, state.activePlayer)

    val reachable = remember(state, vm.selectedHeroId) {
        vm.selectedHeroId?.let { GameEngine.reachableTiles(state, vm.content, it) } ?: emptyMap()
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF100d09))) {

        // ---------- Kopfzeile ----------
        ResourceBar(state)
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0xDD241c13))
                .padding(horizontal = 10.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(10.dp)
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(playerColor)
                )
                Text(
                    "  ${state.player(state.activePlayer).name}",
                    color = Color(0xFFe8dcc0), fontSize = 13.sp, fontWeight = FontWeight.Bold
                )
            }
            Text(
                "Tag ${state.day} · Woche ${(state.day - 1) / 7 + 1}",
                color = Color(0xFFcbbfa5), fontSize = 13.sp
            )
            Text(
                if (state.player(state.activePlayer).isHuman) "Dein Zug" else "…",
                color = Color(0xFFe8b64c), fontSize = 12.sp
            )
        }

        // ---------- Karte ----------
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        canvasSize = size
                        if (!initialized && size.width > 0) {
                            initialized = true
                            fitCamera(camera, size, state.mapW, state.mapH)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (camera.scale * zoom).coerceIn(0.35f, 3f)
                            camera.offsetX += pan.x
                            camera.offsetY += pan.y
                            camera.scale = newScale
                        }
                    }
                    .pointerInput(state, vm.selectedHeroId) {
                        detectTapGestures { offset ->
                            val wx = (offset.x - camera.offsetX) / camera.scale
                            val wy = (offset.y - camera.offsetY) / camera.scale
                            // 3D: nächstgelegenen Hex (inkl. Elevation) suchen
                            var best = Hex(0, 0)
                            var bestD = Float.MAX_VALUE
                            val estY = (wy / MAP_TILT / (HEX_SIZE * 1.5f)).toInt()
                            val estX = (wx / (HEX_SIZE * 1.7320508f)).toInt()
                            for (dy in -2..2) for (dx in -2..2) {
                                val hx = estX + dx
                                val hy = estY + dy
                                if (!state.inBounds(hx, hy)) continue
                                val (px, py) = HexMath.hexCenterPixel(hx, hy, HEX_SIZE)
                                val elev = elevationFactor(state.terrainAt(hx, hy)) * HEX_SIZE * 0.14f
                                val sx = px
                                val sy = py * MAP_TILT - elev
                                val d = (wx - sx) * (wx - sx) + (wy - sy) * (wy - sy)
                                if (d < bestD) { bestD = d; best = Hex(hx, hy) }
                            }
                            val hex = if (bestD < (HEX_SIZE * 1.5f) * (HEX_SIZE * 1.5f)) best else null
                            if (hex != null && state.inBounds(hex.x, hex.y)) {
                                // eigener Held angetippt? → auswählen
                                val heroThere = state.heroAt(hex.x, hex.y)
                                if (heroThere != null && heroThere.owner == state.activePlayer) {
                                    vm.selectHero(heroThere.id)
                                } else {
                                    vm.tapTile(hex.x, hex.y)
                                }
                            }
                        }
                    }
            ) {
                withTransform({
                    translate(camera.offsetX, camera.offsetY)
                    scale(camera.scale, camera.scale, pivot = Offset.Zero)
                }) {
                    drawWorld(state, vm, textMeasurer, textSizes, reachable, selPulse.value)
                }
            }

            if (showLog) {
                LogOverlay(
                    state,
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .width(260.dp)
                )
            }
        }

        }

    // ---------- Fußzeile: Städte, Helden, Aktionen ----------
        Column(Modifier.fillMaxWidth().background(Color(0xE6241c13))) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Städte
                vm.ownTowns().forEach { town ->
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF3a2f22))
                            .clickable { vm.overlay = GameViewModel.Overlay.Town(town.id) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🏰", fontSize = 16.sp)
                        Text(
                            " ${town.name}",
                            color = Color(0xFFe8dcc0), fontSize = 12.sp
                        )
                    }
                }
                // Helden
                vm.ownHeroes().forEach { hero ->
                    val selected = vm.selectedHeroId == hero.id
                    val stats = remember(hero, state.day) { HeroSystem.heroStats(hero, vm.content) }
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) Color(0xFF6b5426) else Color(0xFF3a2f22))
                            .border(
                                1.dp,
                                if (selected) Color(0xFFe8b64c) else Color.Transparent,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                vm.selectHero(hero.id)
                                vm.overlay = GameViewModel.Overlay.Hero(hero.id)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🐎", fontSize = 14.sp)
                        Column {
                            Text(
                                hero.name,
                                color = if (selected) Color(0xFFe8b64c) else Color(0xFFe8dcc0),
                                fontSize = 11.sp
                            )
                            Text(
                                "⬆${hero.level}  ${hero.army.stacks.sumOf { it.count }}",
                                color = Color(0xFFcbbfa5), fontSize = 10.sp
                            )
                        }
                        Text(
                            "  ${hero.movementLeft}/${stats.movement}",
                            color = Color(0xFF8fb58f), fontSize = 10.sp
                        )
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Button(
                    onClick = { showLog = !showLog },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4a3b22))
                ) { Text(if (showLog) "📜 Log ▲" else "📜 Log ▼", fontSize = 12.sp) }

                val heroSelected = vm.ownHeroes().firstOrNull { it.id == vm.selectedHeroId }
                Button(
                    onClick = { heroSelected?.let { vm.overlay = GameViewModel.Overlay.Hero(it.id) } },
                    enabled = heroSelected != null,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4a3b22))
                ) { Text("🛡️ Held", fontSize = 12.sp) }

                Button(
                    onClick = { vm.endDay() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7a5c1f))
                ) { Text("⏭ Tag beenden", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }

    // Kamera ggf. initial anpassen, wenn State wechselt (neue Partie)
    LaunchedEffect(state.seed) {
        if (canvasSize.width > 0) {
            fitCamera(camera, canvasSize, state.mapW, state.mapH)
        }
    }
}

private fun fitCamera(camera: Camera, size: IntSize, mapW: Int, mapH: Int) {
    val w = HEX_SIZE * 1.7320508f
    val mapWidthPx = (mapW + 0.5f) * w
    val mapHeightPx = (mapH + 0.5f) * HEX_SIZE * 1.5f * MAP_TILT + HEX_SIZE * 0.9f
    val cw = size.width.toFloat()
    val ch = size.height.toFloat()
    val scale = min(cw / mapWidthPx, ch / mapHeightPx) * 0.96f
    camera.scale = scale
    camera.offsetX = (cw - mapWidthPx * scale) / 2f
    camera.offsetY = (ch - mapHeightPx * scale) / 2f
}

private fun DrawScope.drawWorld(
    state: com.eldoria.warlords.core.GameState,
    vm: GameViewModel,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    textSizes: TextSizes,
    reachable: Map<Int, Int>,
    selPulse: Float = 1f
) {
    // Terrain + Nebel (3D-Prismen, Maler-Algorithmus von hinten nach vorn)
    val tileTops = HashMap<Int, Float>()   // idx -> Deckflächen-y (für Objekte)
    for (y in 0 until state.mapH) {
        for (x in 0 until state.mapW) {
            val idx = state.idx(x, y)
            val (cx, py) = HexMath.hexCenterPixel(x, y, HEX_SIZE)
            val explored = state.explored.getOrNull(state.activePlayer)?.contains(idx) == true
            if (!explored) {
                fogPrism(cx, py * MAP_TILT, HEX_SIZE, 0f)
                continue
            }
            val terrainId = state.terrainAt(x, y)
            val elev = elevationFactor(terrainId) * HEX_SIZE * 0.14f
            val cyTop = py * MAP_TILT - elev
            tileTops[idx] = cyTop
            val top: Color; val side: Color
            when (terrainId) {
                "forest" -> { top = Color(0xFF3a6b2e); side = Color(0xFF3a6b2e) }
                "hills" -> { top = Color(0xFF7a8a5a); side = Color(0xFF7a8a5a) }
                "mountain" -> { top = Color(0xFF8a8a8a); side = Color(0xFF8a8a8a) }
                "water" -> { top = Color(0xFF3a7ab8); side = Color(0xFF274f7e) }
                "swamp" -> { top = Color(0xFF4a5a48); side = Color(0xFF4a5a48) }
                "sand" -> { top = Color(0xFFd2bd8a); side = Color(0xFFd2bd8a) }
                "snow" -> { top = Color(0xFFe8eef2); side = Color(0xFFc2ccd4) }
                else -> { top = Color(0xFF5a8a48); side = Color(0xFF5a8a48) }
            }
            hexPrism(cx, cyTop, HEX_SIZE, elev, top, side)
            if (vm.settings.fancyTerrain) terrainDetails(cx, cyTop, HEX_SIZE, terrainId, idx)
        }
    }

    fun topOf(x: Int, y: Int): Float =
        tileTops[state.idx(x, y)] ?: (HexMath.hexCenterPixel(x, y, HEX_SIZE).second * MAP_TILT)


    // Küsten: Schaum an Wasser->Land, Sand-Saum an Land->Wasser
    for (y in 0 until state.mapH) for (x in 0 until state.mapW) {
        val idx = state.idx(x, y)
        if (state.explored.getOrNull(state.activePlayer)?.contains(idx) != true) continue
        val t = state.terrainAt(x, y)
        val (cx, _) = HexMath.hexCenterPixel(x, y, HEX_SIZE)
        val cyTop = topOf(x, y)
        HexMath.neighbors(x, y).forEach { (nx, ny) ->
            if (!state.inBounds(nx, ny)) return@forEach
            val nt = state.terrainAt(nx, ny)
            if (nt == t) return@forEach
            if (t != "water" && nt != "water") return@forEach
            val (ncx, _) = HexMath.hexCenterPixel(nx, ny, HEX_SIZE)
            val ncy = topOf(nx, ny)
            val mx = (cx + ncx) / 2f
            val my = (cyTop + ncy) / 2f
            val dx = ncx - cx
            val dy = ncy - cyTop
            val len = kotlin.math.sqrt(dx * dx + dy * dy)
            if (len == 0f) return@forEach
            val px = -dy / len
            val py = dx / len
            val half = HEX_SIZE * 0.46f
            if (t == "water") {
                drawLine(Color(0x99e8f4f8), Offset(mx + px * half, my + py * half), Offset(mx - px * half, my - py * half), strokeWidth = 3f)
            } else {
                drawLine(Color(0xFFcdb88a), Offset(mx + px * half * 0.75f, my + py * half * 0.75f), Offset(mx - px * half * 0.75f, my - py * half * 0.75f), strokeWidth = 4f)
            }
        }
    }

    // Wege als durchgehende Pfade (nur erforscht)
    for (y in 0 until state.mapH) for (x in 0 until state.mapW) {
        val idx = state.idx(x, y)
        if (!state.roadAt(x, y)) continue
        if (state.explored.getOrNull(state.activePlayer)?.contains(idx) != true) continue
        val (cx, _) = HexMath.hexCenterPixel(x, y, HEX_SIZE)
        val cyTop = topOf(x, y)
        HexMath.neighbors(x, y).forEach { (nx, ny) ->
            if (!state.inBounds(nx, ny)) return@forEach
            val nIdx = state.idx(nx, ny)
            if (!state.roadAt(nx, ny) || nIdx < idx) return@forEach
            val (ncx, _) = HexMath.hexCenterPixel(nx, ny, HEX_SIZE)
            val ncy = topOf(nx, ny)
            drawLine(Color(0xFF7a5c34), Offset(cx, cyTop), Offset(ncx, ncy), strokeWidth = HEX_SIZE * 0.26f)
            drawLine(Color(0xFFc9a86e), Offset(cx, cyTop), Offset(ncx, ncy), strokeWidth = HEX_SIZE * 0.13f)
        }
    }


    // Erreichbarkeit des ausgewählten Helden (auf den Deckflächen)
    val showReach = vm.settings.showReachable
    reachable.forEach { (idx, _) ->
        if (!showReach) return@forEach
        val x = idx % state.mapW
        val y = idx / state.mapW
        val (cx, _) = HexMath.hexCenterPixel(x, y, HEX_SIZE)
        drawPath(hexPath(cx, topOf(x, y), HEX_SIZE), Color(0x44ffffff))
    }

    // Objekte (jedes mit eigener Grafik)
    state.objects.filter { !it.taken }.forEach { obj ->
        if (!GameEngine.isExplored(state, state.activePlayer, obj.x, obj.y)) return@forEach
        val (cx, _) = HexMath.hexCenterPixel(obj.x, obj.y, HEX_SIZE)
        val cy = topOf(obj.x, obj.y)
        val res = obj.resource?.let { runCatching { com.eldoria.warlords.core.Resource.valueOf(it) }.getOrNull() }
        when (obj.type) {
            "MINE" -> mine(cx, cy, HEX_SIZE, res, obj.owner?.let { playerColor(state, it) })
            "PILE" -> pile(cx, cy, HEX_SIZE, res ?: com.eldoria.warlords.core.Resource.GOLD)
            "CHEST" -> chest(cx, cy, HEX_SIZE)
            "ARTIFACT" -> {
                val art = obj.artifactId?.let { vm.content.artifact(it) }
                artifactIcon(cx, cy, HEX_SIZE, art?.slot, art?.rarity)
            }
            "GUARD" -> {
                val creatureId = obj.guards.firstOrNull()?.creatureId
                guard(cx, cy, HEX_SIZE, creatureId, vm.content)
                val count = obj.guards.sumOf { it.count }
                drawText(
                    textMeasurer, "$count",
                    topLeft = Offset(cx + HEX_SIZE * 0.15f, cy - HEX_SIZE * 0.75f),
                    style = TextStyle(fontSize = textSizes.small, color = Color(0xFFe8b64c), fontWeight = FontWeight.Bold)
                )
            }
            "BANK" -> bank(cx, cy, HEX_SIZE)
            "SHRINE" -> shrine(cx, cy, HEX_SIZE)
            "WHEEL" -> windmill(cx, cy, HEX_SIZE)
            "FORT" -> {
                // AoC-Halo: Radius andeuten
                drawCircle(Color(0x22ffffff), HEX_SIZE * 2.6f, Offset(cx, cy))
                drawCircle(Color(0x33e8b64c), HEX_SIZE * 2.6f, Offset(cx, cy), style = Stroke(width = 2f))
                fortress(cx, cy, HEX_SIZE, obj.owner?.let { playerColor(state, it) })
            }
            "TEAR" -> tearOfAsha(cx, cy, HEX_SIZE)
        }
    }

    // Städte – je Fraktion eigene Grafik
    state.towns.sortedBy { it.y }.forEach { town ->
        if (!GameEngine.isExplored(state, state.activePlayer, town.x, town.y)) return@forEach
        val (cx, _) = HexMath.hexCenterPixel(town.x, town.y, HEX_SIZE)
        town(cx, topOf(town.x, town.y), HEX_SIZE, town.factionId, playerColor(state, town.owner))
    }

    // Helden – Reiter mit Banner
    state.heroes.filter { it.alive && it.inTownId == null }.forEach { hero ->
        if (!GameEngine.isExplored(state, state.activePlayer, hero.x, hero.y)) return@forEach
        val (cx, _) = HexMath.hexCenterPixel(hero.x, hero.y, HEX_SIZE)
        val cy = topOf(hero.x, hero.y)
        val selected = vm.selectedHeroId == hero.id
        heroFigure(cx, cy, HEX_SIZE, hero.factionId, playerColor(state, hero.owner), selected)
        if (selected) {
            drawCircle(
                Color(0x66e8b64c), HEX_SIZE * 0.62f * selPulse,
                center = Offset(cx, cy + HEX_SIZE * 0.1f)
            )
        }
        drawText(
            textMeasurer, hero.name.take(1),
            topLeft = Offset(cx - HEX_SIZE * 0.1f, cy - HEX_SIZE * 0.05f),
            style = TextStyle(
                fontSize = textSizes.hero,
                color = Color(0xFF1b140e),
                fontWeight = FontWeight.Bold
            )
        )
    }
}
