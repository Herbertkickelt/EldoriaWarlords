package com.eldoria.warlords.ui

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
import com.eldoria.warlords.core.HexMath
import com.eldoria.warlords.core.HeroSystem
import kotlin.math.min

private const val HEX_SIZE = 34f

private data class Camera(var offsetX: Float = 0f, var offsetY: Float = 0f, var scale: Float = 1f)

@Composable
fun MapScreen(vm: GameViewModel) {
    val state = vm.state ?: return
    var camera by remember { mutableStateOf(Camera()) }
    var initialized by remember { mutableStateOf(false) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var showLog by remember { mutableStateOf(false) }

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
                            val hex = HexMath.pixelToHex(wx, wy, HEX_SIZE)
                            if (state.inBounds(hex.x, hex.y)) {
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
                    drawWorld(state, vm, textMeasurer, textSizes, reachable)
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
    val mapHeightPx = (mapH + 0.5f) * HEX_SIZE * 1.5f
    val density = 1f // Canvas-Größe ist bereits in Pixeln
    val cw = size.width * density
    val ch = size.height * density
    val scale = min(cw / mapWidthPx, ch / mapHeightPx) * 0.96f
    camera.scale = scale
    camera.offsetX = (cw - mapWidthPx * scale) / 2f
    camera.offsetY = (ch - mapHeightPx * scale) / 2f
}

private data class TextSizes(val emoji: TextUnit, val objectIcon: TextUnit, val small: TextUnit, val hero: TextUnit)

private fun DrawScope.drawWorld(
    state: com.eldoria.warlords.core.GameState,
    vm: GameViewModel,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    textSizes: TextSizes,
    reachable: Map<Int, Int>
) {
    // Terrain + Nebel
    for (y in 0 until state.mapH) {
        for (x in 0 until state.mapW) {
            val idx = state.idx(x, y)
            val (cx, cy) = HexMath.hexCenterPixel(x, y, HEX_SIZE)
            val path = hexPath(cx, cy, HEX_SIZE)
            val explored = state.explored.getOrNull(state.activePlayer)?.contains(idx) == true
            if (!explored) {
                drawPath(path, Color(0xFF0d0b08))
                continue
            }
            drawPath(path, TERRAIN_COLORS[state.terrainAt(x, y)] ?: Color.DarkGray)
            drawPath(path, Color(0x22000000), style = Stroke(width = 1.5f))
            if (state.roadAt(x, y)) {
                drawPath(hexPath(cx, cy, HEX_SIZE * 0.45f), Color(0xFF9c7c4a))
            }
        }
    }

    // Erreichbarkeit des ausgewählten Helden
    reachable.forEach { (idx, _) ->
        val x = idx % state.mapW
        val y = idx / state.mapW
        val (cx, cy) = HexMath.hexCenterPixel(x, y, HEX_SIZE)
        drawPath(hexPath(cx, cy, HEX_SIZE), Color(0x55ffffff))
    }

    // Objekte
    state.objects.filter { !it.taken }.forEach { obj ->
        if (!GameEngine.isExplored(state, state.activePlayer, obj.x, obj.y)) return@forEach
        val (cx, cy) = HexMath.hexCenterPixel(obj.x, obj.y, HEX_SIZE)
        when (obj.type) {
            "MINE" -> {
                drawText(
                    textMeasurer, "⛏️",
                    topLeft = Offset(cx - HEX_SIZE * 0.4f, cy - HEX_SIZE * 0.55f),
                    style = TextStyle(fontSize = textSizes.emoji)
                )
                val ownerColor = obj.owner?.let { playerColor(state, it) } ?: Color(0xFFb0a89a)
                drawCircle(ownerColor, radius = 4f, center = Offset(cx + HEX_SIZE * 0.55f, cy - HEX_SIZE * 0.4f))
            }
            "PILE" -> drawText(
                textMeasurer, "💰",
                topLeft = Offset(cx - HEX_SIZE * 0.4f, cy - HEX_SIZE * 0.55f),
                style = TextStyle(fontSize = textSizes.emoji)
            )
            "CHEST" -> drawText(
                textMeasurer, "🧰",
                topLeft = Offset(cx - HEX_SIZE * 0.4f, cy - HEX_SIZE * 0.55f),
                style = TextStyle(fontSize = textSizes.emoji)
            )
            "ARTIFACT" -> drawText(
                textMeasurer, "💎",
                topLeft = Offset(cx - HEX_SIZE * 0.4f, cy - HEX_SIZE * 0.55f),
                style = TextStyle(fontSize = textSizes.emoji)
            )
            "GUARD" -> {
                drawText(
                    textMeasurer, "☠️",
                    topLeft = Offset(cx - HEX_SIZE * 0.4f, cy - HEX_SIZE * 0.55f),
                    style = TextStyle(fontSize = textSizes.emoji)
                )
                val count = obj.guards.sumOf { it.count }
                drawText(
                    textMeasurer, "$count",
                    topLeft = Offset(cx + HEX_SIZE * 0.2f, cy - HEX_SIZE * 0.6f),
                    style = TextStyle(fontSize = textSizes.small, color = Color(0xFFe8b64c))
                )
            }
        }
    }

    // Städte
    state.towns.forEach { town ->
        if (!GameEngine.isExplored(state, state.activePlayer, town.x, town.y)) return@forEach
        val (cx, cy) = HexMath.hexCenterPixel(town.x, town.y, HEX_SIZE)
        drawCircle(playerColor(state, town.owner), radius = HEX_SIZE * 0.72f, center = Offset(cx, cy))
        drawCircle(Color(0xFF241c13), radius = HEX_SIZE * 0.6f, center = Offset(cx, cy))
        drawText(
            textMeasurer, "🏰",
            topLeft = Offset(cx - HEX_SIZE * 0.45f, cy - HEX_SIZE * 0.6f),
            style = TextStyle(fontSize = textSizes.objectIcon)
        )
    }

    // Helden
    state.heroes.filter { it.alive && it.inTownId == null }.forEach { hero ->
        if (!GameEngine.isExplored(state, state.activePlayer, hero.x, hero.y)) return@forEach
        val (cx, cy) = HexMath.hexCenterPixel(hero.x, hero.y, HEX_SIZE)
        val selected = vm.selectedHeroId == hero.id
        drawCircle(playerColor(state, hero.owner), radius = HEX_SIZE * 0.5f, center = Offset(cx, cy))
        drawCircle(
            if (selected) Color(0xFFe8b64c) else Color(0xFF241c13),
            radius = HEX_SIZE * 0.4f, center = Offset(cx, cy)
        )
        drawText(
            textMeasurer, hero.name.take(1),
            topLeft = Offset(cx - HEX_SIZE * 0.25f, cy - HEX_SIZE * 0.38f),
            style = TextStyle(
                fontSize = textSizes.hero,
                color = if (selected) Color(0xFF1b140e) else playerColor(state, hero.owner),
                fontWeight = FontWeight.Bold
            )
        )
    }

    // ausgewählter Held: Marker
    vm.selectedHeroId?.let { hid ->
        val hero = state.hero(hid) ?: return@let
        if (hero.alive && hero.inTownId == null) {
            val (cx, cy) = HexMath.hexCenterPixel(hero.x, hero.y, HEX_SIZE)
            drawCircle(
                Color(0xFFe8b64c), radius = HEX_SIZE * 0.58f,
                center = Offset(cx, cy), style = Stroke(width = 3f)
            )
        }
    }
}

private fun hexPath(cx: Float, cy: Float, size: Float): Path {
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
