package com.eldoria.warlords.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.GameEngine
import com.eldoria.warlords.core.Hex
import com.eldoria.warlords.core.Resource
import com.eldoria.warlords.core.HexMath
import kotlin.math.min
import com.eldoria.warlords.core.HeroSystem

private const val HEX_SIZE = 34f

@Composable
fun MapScreen(vm: GameViewModel) {
    val state = vm.state ?: return
    var camera by remember { mutableStateOf(Camera()) }
    var initialized by remember { mutableStateOf(false) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var showLog by remember { mutableStateOf(false) }
    var infoPopup by remember { mutableStateOf<TileInfo?>(null) }

    // Tutorial (erste Partie, 4 Schritte)
    val tutorialSteps = remember(vm.settings.language) {
        val en = vm.settings.language == "en"
        listOf(
            if (en) "Tap a highlighted hex: your hero moves, collects gold and fights guards." else "Tippe ein markiertes Feld: Dein Held bewegt sich, sammelt Gold und kämpft Wächter an.",
            if (en) "Tap a town chip below: build one building per day and recruit creatures." else "Tippe unten auf einen Stadt-Chip: 1 Gebäude pro Tag bauen und Kreaturen rekrutieren.",
            if (en) "'End day' lets all AI players take their turn. Week 2 brings creature growth!" else "'Tag beenden' lässt alle KI-Spieler ziehen. Woche 2 bringt Kreaturen-Wachstum!",
            if (en) "Capture mines for income, forts conquer nearby mines, and the Tear of Asha wins instantly. Good luck!" else "Minen bringen Einkommen, Festungen erobern Minen im Umkreis, die Träne der Ascha gewinnt sofort. Viel Erfolg!"
        )
    }
    var tutorialStep by remember { mutableStateOf(0) }
    if (!vm.settings.tutorialDone && tutorialStep < tutorialSteps.size && state.battle == null && state.winner == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            OrnatePanel(Modifier.padding(24.dp)) {
                Text(
                    "Tutorial ${tutorialStep + 1}/${tutorialSteps.size}",
                    color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif, letterSpacing = 1.sp
                )
                Text(
                    tutorialSteps[tutorialStep],
                    color = TextMain, fontSize = 14.sp, lineHeight = 19.sp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrnateButton(
                        if (vm.settings.language == "en") "Skip" else "Überspringen",
                        onClick = { vm.updateSettings { it.copy(tutorialDone = true) } },
                        accent = TextDim
                    )
                    OrnateButton(
                        if (tutorialStep + 1 >= tutorialSteps.size)
                            (if (vm.settings.language == "en") "Let's go!" else "Los geht's!")
                        else
                            (if (vm.settings.language == "en") "Next" else "Weiter"),
                        onClick = {
                            if (tutorialStep + 1 >= tutorialSteps.size) {
                                vm.updateSettings { it.copy(tutorialDone = true) }
                            } else {
                                tutorialStep++
                            }
                        },
                        modifier = Modifier.weight(1f),
                        icon = GI.ARROW_RIGHT
                    )
                }
            }
        }
    }

    // Hotseat: Spielerwechsel-Dialog, wenn der aktive Mensch wechselt
    val humanCount = state.players.count { p -> p.isHuman && p.id !in state.eliminated }
    var handoffSeen by remember(state.seed) { mutableStateOf(state.activePlayer) }
    var showHandoff by remember { mutableStateOf(false) }
    LaunchedEffect(state.activePlayer) {
        if (humanCount > 1 && handoffSeen != state.activePlayer) {
            handoffSeen = state.activePlayer
            showHandoff = true
        }
    }
    // pulsierender Auswahl-Ring
    val selPulse = if (vm.settings.animations) {
        rememberInfiniteTransition(label = "selPulse").animateFloat(
            initialValue = 0.92f, targetValue = 1.1f,
            animationSpec = infiniteRepeatable(animation = tween(700), repeatMode = RepeatMode.Reverse),
            label = "sel"
        )
    } else {
        remember { mutableStateOf(1f) }
    }
    // Wasser-Glitzern
    val shimmer = if (vm.settings.animations && vm.settings.fancyTerrain) {
        rememberInfiniteTransition(label = "shimmer").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(3800), repeatMode = RepeatMode.Reverse),
            label = "sh"
        )
    } else remember { mutableStateOf(0.5f) }
    if (showHandoff) {
        EldoriaDialog(
            onDismissRequest = { showHandoff = false },
            title = "Spielerwechsel",
            icon = GI.HERO,
            content = {
                Text(
                    "${state.player(state.activePlayer).name} (${vm.content.faction(state.player(state.activePlayer).factionId)?.name}) ist jetzt am Zug.",
                    color = TextMain, fontSize = 13.sp, lineHeight = 17.sp
                )
            },
            buttons = {
                OrnateButton("Los!", onClick = { showHandoff = false }, modifier = Modifier.fillMaxWidth())
            }
        )
    }

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val badgeSp = remember(density) { with(density) { (HEX_SIZE * 0.5f).toSp() } }
    val playerColor = playerColor(state, state.activePlayer)

    val reachable = remember(state, vm.selectedHeroId) {
        vm.selectedHeroId?.let { GameEngine.reachableTiles(state, vm.content, it) } ?: emptyMap()
    }

    Column(Modifier.fillMaxSize().background(BgDeep)) {

        // ---------- Kopfzeile: Metallbar mit Wappen ----------
        ResourceBar(state)
        Row(
            Modifier
                .fillMaxWidth()
                .metalBar()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlayerEmblem(playerColor, 16.dp)
                Text(
                    "  ${state.player(state.activePlayer).name}",
                    color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            }
            Text(
                "Tag ${state.day} · Woche ${(state.day - 1) / 7 + 1}",
                color = TextDim, fontSize = 12.sp
            )
            Text(
                if (state.player(state.activePlayer).isHuman) "Dein Zug" else "…",
                color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold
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
                        fun pickHex(offset: Offset): Hex? {
                            // Perspektiv-Inverse: alle Kacheln projizieren, naechste nehmen
                            val vpX = state.mapW * HEX_SIZE * 1.7320508f / 2f
                            val vpY = -HEX_SIZE * 4f
                            val maxPy = state.mapH * HEX_SIZE * 1.5f
                            var best = Hex(0, 0)
                            var bestD = Float.MAX_VALUE
                            for (ty in 0 until state.mapH) for (tx in 0 until state.mapW) {
                                val (px, py) = HexMath.hexCenterPixel(tx, ty, HEX_SIZE)
                                val elev = elevationFactor(state.terrainAt(tx, ty)) * HEX_SIZE * 0.14f
                                val per = 1f / (1f + (maxPy - py) * PERSP_K)
                                val sx = vpX + (px - vpX) * per
                                val sy = (vpY + (py - vpY) * per) - elev
                                val d = (offset.x - camera.offsetX - sx * camera.scale).let { it * it } +
                                        (offset.y - camera.offsetY - sy * camera.scale).let { it * it }
                                if (d < bestD) { bestD = d; best = Hex(tx, ty) }
                            }
                            return if (bestD < (HEX_SIZE * 1.2f) * (HEX_SIZE * 1.2f) * camera.scale * camera.scale) best else null
                        }
                        detectTapGestures(
                            onTap = { offset ->
                                val hex = pickHex(offset) ?: return@detectTapGestures
                                if (state.inBounds(hex.x, hex.y)) {
                                    val heroThere = state.heroAt(hex.x, hex.y)
                                    if (heroThere != null && heroThere.owner == state.activePlayer) {
                                        vm.selectHero(heroThere.id)
                                    } else {
                                        vm.tapTile(hex.x, hex.y)
                                    }
                                }
                            },
                            onLongPress = { offset ->
                                val hex = pickHex(offset) ?: return@detectTapGestures
                                if (state.inBounds(hex.x, hex.y)) {
                                    infoPopup = tileInfo(state, vm, hex.x, hex.y)
                                }
                            }
                        )
                    }
            ) {
                drawWorld(state, vm, textMeasurer, badgeSp, reachable, selPulse.value, shimmer.value * 2f, camera, size.width.toFloat(), size.height.toFloat())
            }

            infoPopup?.let { info ->
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { infoPopup = null },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(info.emoji, fontSize = 20.sp)
                            Text(
                                "  " + info.title,
                                color = Color(0xFFe8b64c), fontSize = 17.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            info.lines.forEach { line ->
                                Text(line, color = Color(0xFFe8dcc0), fontSize = 13.sp, lineHeight = 17.sp)
                            }
                        }
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = { infoPopup = null }) {
                            Text("Schließen", color = Color(0xFFe8b64c))
                        }
                    }
                )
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
        Column(Modifier.fillMaxWidth().metalBar(top = false).background(BgDeep2)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Städte
                vm.ownTowns().forEach { town ->
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(BgPanelTop)
                            .clickable { vm.overlay = GameViewModel.Overlay.Town(town.id) }
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GameIcon(GI.TOWN, 15.dp, tint = Gold)
                        Text(town.name, color = TextMain, fontSize = 12.sp, fontFamily = FontFamily.Serif)
                    }
                }
                // Helden
                vm.ownHeroes().forEach { hero ->
                    val selected = vm.selectedHeroId == hero.id
                    val stats = remember(hero, state.day) { HeroSystem.heroStats(hero, vm.content) }
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) BgPanelLight else BgPanelTop)
                            .clickable {
                                vm.selectHero(hero.id)
                                vm.overlay = GameViewModel.Overlay.Hero(hero.id)
                            }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        PlayerEmblem(playerColor(state, hero.owner), 20.dp, icon = GI.HERO)
                        Column {
                            Text(
                                hero.name,
                                color = if (selected) GoldLight else TextMain, fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                GameIcon(GI.MOVEMENT, 9.dp, tint = MoveGreen)
                                Text("${hero.movementLeft}/${stats.movement}", color = TextDim, fontSize = 10.sp)
                                GameIcon(GI.XP, 9.dp, tint = Gold)
                                Text("${hero.level}", color = TextDim, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OrnateButton(
                    if (showLog) "Log ▲" else "Log ▼",
                    onClick = { showLog = !showLog },
                    icon = GI.LOG,
                    accent = TextDim
                )
                val heroSelected = vm.ownHeroes().firstOrNull { it.id == vm.selectedHeroId }
                OrnateButton(
                    "Held",
                    onClick = { heroSelected?.let { vm.overlay = GameViewModel.Overlay.Hero(it.id) } },
                    enabled = heroSelected != null,
                    icon = GI.HERO
                )
                OrnateButton(
                    "Tag beenden",
                    onClick = { vm.endDay() },
                    modifier = Modifier.weight(1f),
                    icon = GI.END_TURN
                )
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

private data class Camera(var offsetX: Float = 0f, var offsetY: Float = 0f, var scale: Float = 1f, var visibleCount: Int = 0)

private fun fitCamera(camera: Camera, size: IntSize, mapW: Int, mapH: Int) {
    val w = HEX_SIZE * 1.7320508f
    val hexH = HEX_SIZE * 1.5f
    val mapWidthPx = (mapW + 0.5f) * w
    // perspektivische Gesamthoehe: oben wird per<1 gestaucht, unten (nah) bleibt per≈1
    val maxPy = mapH * hexH
    val vpYw = -HEX_SIZE * 4f
    val perTop = 1f / (1f + maxPy * PERSP_K)
    val worldTop = (0f - vpYw) * perTop
    val worldHeight = (maxPy - vpYw) - worldTop
    val cw = size.width.toFloat()
    val ch = size.height.toFloat()
    val scale = min(cw / mapWidthPx, ch * 0.88f / worldHeight)
    camera.scale = scale
    // Karte unten verankern (Nahbereich), Fluchtpunkt oben
    camera.offsetX = (cw - mapWidthPx * scale) / 2f
    camera.offsetY = -0.08f * ch - worldTop * scale
}

private fun DrawScope.drawWorld(
    state: com.eldoria.warlords.core.GameState,
    vm: GameViewModel,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    badgeSp: androidx.compose.ui.unit.TextUnit,
    reachable: Map<Int, Int>,
    selPulse: Float = 1f,
    shimmerPhase: Float = 0.5f,
    camera: Camera,
    canvasW: Float,
    canvasH: Float
) {
    // ---------- Perspektiv-Projektion (Fluchtpunkt) ----------
    val vpXw = state.mapW * HEX_SIZE * 1.7320508f / 2f   // Fluchtpunkt X (Kartenmitte)
    val vpYw = -HEX_SIZE * 4f                            // Fluchtpunkt Y (ueber der Karte)
    val maxPyWorld = state.mapH * HEX_SIZE * 1.5f
    // Aerial Perspective: ferne Kacheln in Dunst tauchen (HoMM6-Tiefe)
    val HAZE = Color(0xFF293449)
    fun dusty(c: Color, f: Float): Color = androidx.compose.ui.graphics.lerp(c, HAZE, f.coerceIn(0f, 0.85f))
    fun proj(px: Float, py: Float, z: Float): Triple<Float, Float, Float> {
        // Tiefe: py=0 (oben/fern) wird gestaucht, py=maxPy (unten/nah) bleibt per≈1
        val per = 1f / (1f + (maxPyWorld - py) * PERSP_K)
        val sx = canvasW / 2f + ((px - vpXw) * per) * camera.scale + camera.offsetX
        val sy = canvasH * 0.14f + ((py - vpYw) * per + z) * camera.scale + camera.offsetY
        return Triple(sx, sy, per * camera.scale)
    }
    fun topProj(x: Int, y: Int): Triple<Float, Float, Float> {
        val (px, py) = HexMath.hexCenterPixel(x, y, HEX_SIZE)
        val elev = elevationFactor(state.terrainAt(x, y)) * HEX_SIZE * 0.14f
        val (sx, sy, sc) = proj(px, py, elev)
        return Triple(sx, sy - elev * 0f, sc)   // Deckflachen-Position (elev steckt schon in proj)
    }

    // ---------- Himmel + Horizont-Dunst ----------
    drawRect(Brush.verticalGradient(
        listOf(Color(0xFF0A1220), Color(0xFF14223A), Color(0xFF1E2E44), Color(0xFF2C3A2E), Color(0xFF182014)),
        startY = 0f, endY = canvasH
    ))
    val horizonY = canvasH * 0.10f
    glow(canvasW / 2f, horizonY, canvasW * 0.8f, Color(0xFF8FB8D8), 0.22f)
    ln(0f, horizonY, canvasW, horizonY, Color(0x3AD8E8F4), 2f)

    // ---------- Terrain + Nebel (3D-Prismen, Maler-Algorithmus hinten -> vorn) ----------
    val tileTops = HashMap<Int, Float>()   // idx -> Deckflaechen-y
    val tileScale = HashMap<Int, Float>()  // idx -> perspektivischer Skalierfaktor
    val exploredSet = state.explored.getOrNull(state.activePlayer)
    // LOD: Fern-Modus batcht Deckflaechen, Mittel-Modus ohne Details
    val mega = camera.visibleCount > 9000
    val simple = mega || camera.visibleCount > 2500
    var visibleTiles = 0
    val terrainBatch = if (mega) HashMap<String, Path>() else null
    val fogBatch = if (mega) Path() else null
    for (y in 0 until state.mapH) {
        for (x in 0 until state.mapW) {
            val idx = state.idx(x, y)
            val (px, py) = HexMath.hexCenterPixel(x, y, HEX_SIZE)
            val explored = exploredSet?.contains(idx) == true
            val elev0 = elevationFactor(if (explored) state.terrainAt(x, y) else "grass") * HEX_SIZE * 0.14f
            val (cx, cyTop, sc) = proj(px, py, elev0)
            tileTops[idx] = cyTop
            tileScale[idx] = sc
            // Aerial Perspective: ferne Kacheln in Dunst tauchen (HoMM6-Tiefe)
            val fog = (1f - sc / camera.scale).coerceIn(0f, 1f) * 0.55f
            // Viewport-Culling: ausserhalb des Bildschirms nicht zeichnen
            val onscreen = cx > -HEX_SIZE * 2.5f && cx < canvasW + HEX_SIZE * 2.5f &&
                cyTop > -HEX_SIZE * 3.5f && cyTop < canvasH + HEX_SIZE * 2.5f
            if (!onscreen) continue
            visibleTiles++
            if (mega) {
                if (!explored) fogBatch!!.addPath(hexPath(cx, cyTop, HEX_SIZE * sc))
                else {
                    // Aerial auch im Batch-Modus: Dunst in 5 Stufen quantisieren (Key bleibt batching-freundlich)
                    val fogLvl = (fog / 0.14f).toInt().coerceIn(0, 4)
                    terrainBatch!!.getOrPut(state.terrainAt(x, y) + "_" + fogLvl) { Path() }.addPath(hexPath(cx, cyTop, HEX_SIZE * sc))
                }
                continue
            }
            if (!explored) {
                fogPrism(cx, cyTop, HEX_SIZE * sc, elev0)
                HexMath.neighbors(x, y).forEach { (nx, ny) ->
                    if (state.inBounds(nx, ny) && exploredSet?.contains(state.idx(nx, ny)) == true) {
                        val (fx, fy, fsc) = proj(px, py, 0f)
                        fogEdge(fx, fy, HEX_SIZE * fsc, state.idx(nx, ny))
                    }
                }
                continue
            }
            val terrainId = state.terrainAt(x, y)
            hexPrism(cx, cyTop, HEX_SIZE * sc, elev0, dusty(TerrainColors.top(terrainId), fog), dusty(TerrainColors.side(terrainId), fog * 1.15f))
            if (vm.settings.fancyTerrain && !simple) {
                terrainDetails(cx, cyTop, HEX_SIZE * sc, terrainId, idx)
                if (terrainId == "water") waterShimmer(cx, cyTop, HEX_SIZE * sc, shimmerPhase, idx)
            }
        }
    }
    camera.visibleCount = visibleTiles
    if (mega) {
        drawPath(fogBatch!!, Color(0xFF10141C))
        terrainBatch!!.forEach { (key, p) ->
            val t = key.substringBefore('_')
            val fogLvl = key.substringAfter('_', "0").toIntOrNull() ?: 0
            drawPath(p, dusty(TerrainColors.top(t), fogLvl * 0.14f))
            drawPath(p, Color(0x14000000), style = Stroke(1f))
        }
    }

    fun topOf(x: Int, y: Int): Float =
        tileTops[state.idx(x, y)] ?: topProj(x, y).second
    fun scaleOf(x: Int, y: Int): Float =
        tileScale[state.idx(x, y)] ?: 1f

    // Küsten: Schaum an Wasser->Land, Sand-Saum an Land->Wasser (projiziert)
    for (y in 0 until state.mapH) for (x in 0 until state.mapW) {
        val idx = state.idx(x, y)
        if (exploredSet?.contains(idx) != true) continue
        val t = state.terrainAt(x, y)
        val (cx, cyTop) = topProj(x, y)
        val sc = scaleOf(x, y)
        HexMath.neighbors(x, y).forEach { (nx, ny) ->
            if (!state.inBounds(nx, ny)) return@forEach
            val nt = state.terrainAt(nx, ny)
            if (nt == t) return@forEach
            if (t != "water" && nt != "water") return@forEach
            val (ncx, ncy) = topProj(nx, ny)
            val mx = (cx + ncx) / 2f
            val my = (cyTop + ncy) / 2f
            val dx = ncx - cx
            val dy = ncy - cyTop
            val len = kotlin.math.sqrt(dx * dx + dy * dy)
            if (len == 0f) return@forEach
            val px = -dy / len
            val py = dx / len
            val half = HEX_SIZE * 0.46f * sc
            if (t == "water") coastFoam(mx + px * half, my + py * half, mx - px * half, my - py * half, 3f)
            else coastSand(mx + px * half * 0.75f, my + py * half * 0.75f, mx - px * half * 0.75f, my - py * half * 0.75f, 4f)
        }
    }

    // Wege als Kopfsteinpflaster (nur erforscht, projiziert)
    for (y in 0 until state.mapH) for (x in 0 until state.mapW) {
        val idx = state.idx(x, y)
        if (!state.roadAt(x, y)) continue
        if (exploredSet?.contains(idx) != true) continue
        val (cx, cyTop) = topProj(x, y)
        HexMath.neighbors(x, y).forEach { (nx, ny) ->
            if (!state.inBounds(nx, ny)) return@forEach
            val nIdx = state.idx(nx, ny)
            if (!state.roadAt(nx, ny) || nIdx < idx) return@forEach
            val (ncx, ncy) = topProj(nx, ny)
            road(cx, cyTop, ncx, ncy, HEX_SIZE * 0.26f * scaleOf(x, y))
        }
    }

    // Erreichbarkeit des ausgewählten Helden (goldene Felder, projiziert)
    val showReach = vm.settings.showReachable
    reachable.forEach { (idx, _) ->
        if (!showReach) return@forEach
        val x = idx % state.mapW
        val y = idx / state.mapW
        val (cx, cyTop, sc) = topProj(x, y)
        drawPath(hexPath(cx, cyTop, HEX_SIZE * sc - 1f), Gold.copy(alpha = 0.16f))
        drawPath(hexPath(cx, cyTop, HEX_SIZE * sc - 2.5f), Gold.copy(alpha = 0.55f), style = Stroke(1.4f))
    }

    // Sprites (Objekte, Staedte, Helden) gemeinsam projiziert zeichnen –
    // Maler-Algorithmus hinten -> vorn (y aufsteigend), damit sich nichts ueberlappt
    val sprites = mutableListOf<Pair<Int, () -> Unit>>()
    state.objects.filter { !it.taken }.forEach { obj ->
        if (!GameEngine.isExplored(state, state.activePlayer, obj.x, obj.y)) return@forEach
        sprites.add(obj.y to {
            val (cx, cy, sc) = topProj(obj.x, obj.y)
            val s = HEX_SIZE * sc
            val res = obj.resource?.let { runCatching { com.eldoria.warlords.core.Resource.valueOf(it) }.getOrNull() }
            when (obj.type) {
                "MINE" -> mine(cx, cy, s, obj.owner?.let { playerColor(state, it) })
                "PILE" -> resourcePile(cx, cy, s, res ?: com.eldoria.warlords.core.Resource.GOLD)
                "CHEST" -> chest(cx, cy, s)
                "ARTIFACT" -> artifact(cx, cy, s, obj.x * 31 + obj.y, shimmerPhase * 2f)
                "GUARD" -> {
                    val creatureId = obj.guards.firstOrNull()?.creatureId
                    guardFigure(cx, cy, s, creatureId, vm.content)
                    val count = obj.guards.sumOf { it.count }
                    drawText(
                        textMeasurer, "$count",
                        topLeft = Offset(cx + s * 0.15f, cy - s * 0.75f),
                        style = TextStyle(fontSize = badgeSp, color = GoldLight, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                    )
                }
                "BANK" -> bankBuilding(cx, cy, s)
                "SHRINE" -> shrine(cx, cy, s, Tears)
                "WHEEL" -> windmill(cx, cy, s, shimmerPhase)
                "FORT" -> {
                    // AoC-Halo: Radius andeuten (perspektivisch skaliert)
                    drawCircle(Gold.copy(alpha = 0.06f), s * 2.6f, Offset(cx, cy))
                    drawCircle(Gold.copy(alpha = 0.22f), s * 2.6f, Offset(cx, cy), style = Stroke(width = 1.5f))
                    village(cx, cy, s, obj.owner?.let { playerColor(state, it) })
                }
                "TEAR" -> tear(cx, cy, s, true)
            }
        })
    }

    // Städte – je Fraktion eigene Grafik
    state.towns.forEach { town ->
        if (!GameEngine.isExplored(state, state.activePlayer, town.x, town.y)) return@forEach
        sprites.add(town.y to {
            val (cx, cy, sc) = topProj(town.x, town.y)
            slopeShadow(cx, cy, HEX_SIZE * sc, 0f)
            town(cx, cy, HEX_SIZE * sc, town.factionId, playerColor(state, town.owner))
        })
    }

    // Helden – Reiter mit Banner in Spielerfarbe
    state.heroes.filter { it.alive && it.inTownId == null }.forEach { hero ->
        if (!GameEngine.isExplored(state, state.activePlayer, hero.x, hero.y)) return@forEach
        sprites.add(hero.y to {
            val (cx, cy, sc) = topProj(hero.x, hero.y)
            val selected = vm.selectedHeroId == hero.id
            heroFigure(cx, cy, HEX_SIZE * sc, hero.factionId, playerColor(state, hero.owner), selected, selPulse)
        })
    }
    sprites.sortedBy { it.first }.forEach { it.second() }

    // Vignette (HoMM6-Atmosphäre): Bildränder sanft abdunkeln
    val vinR = (if (canvasW > canvasH) canvasW else canvasH) * 0.75f
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0x59000000)),
            center = Offset(canvasW / 2f, canvasH * 0.55f),
            radius = vinR
        )
    )
}


// ============================================================
//  Langdruck-Info-Popup
// ============================================================

private data class TileInfo(val emoji: String, val title: String, val lines: List<String>)

private fun armySummary(state: com.eldoria.warlords.core.GameState, content: com.eldoria.warlords.core.GameContent, army: com.eldoria.warlords.core.Army): String {
    if (army.stacks.none { it.count > 0 }) return "keine Truppen"
    val power = army.stacks.sumOf { st ->
        (content.creature(st.creatureId)?.let { com.eldoria.warlords.core.creatureScore(it) } ?: 0) * st.count
    }
    val units = army.stacks.sumOf { it.count }
    return army.stacks.joinToString(", ") { content.creatureName(it.creatureId) + " x" + it.count } +
        "  (Kraft ~" + power + ", " + units + " Einheiten)"
}

private fun tileInfo(state: com.eldoria.warlords.core.GameState, vm: GameViewModel, x: Int, y: Int): TileInfo {
    val content = vm.content
    val explored = GameEngine.isExplored(state, state.activePlayer, x, y)
    val terrainId = state.terrainAt(x, y)
    val terrainName = when (terrainId) {
        "grass" -> "Grasland"; "forest" -> "Wald"; "hills" -> "Huegel"
        "mountain" -> "Gebirge"; "water" -> "Wasser"; "swamp" -> "Sumpf"
        "sand" -> "Wueste"; "snow" -> "Schneefeld"; else -> terrainId
    }
    val cost = HexMath.tileCost(state, content, x, y)
    val costLine = if (cost < 0) "unpassierbar" else "Bewegungskosten: " + cost

    if (!explored) {
        return TileInfo("🌫️", "Unbekanntes Gebiet", listOf("Noch nicht erforscht.", "Gelaende: " + terrainName))
    }

    // Held an dieser Position?
    state.heroAt(x, y)?.let { h ->
        val stats = HeroSystem.heroStats(h, content)
        val lines = listOf(
            "Fraktion: " + (content.faction(h.factionId)?.name ?: h.factionId) + "  ·  " + state.player(h.owner).name,
            "Level " + h.level + "  ·  XP " + h.xp,
            "Angriff " + stats.attack + " · Verteidigung " + stats.defense +
                " · Zauberkraft " + stats.power + " · Wissen " + stats.knowledge,
            "Bewegung: " + h.movementLeft + "/" + stats.movement + "  ·  Mana: " + h.mana,
            "Armeekraft ~" + com.eldoria.warlords.core.HeroSystem.heroPower(h, content),
            "Artefakte: " + h.artifacts.size + "  ·  Zauber: " + h.spells.size,
            "Armee: " + armySummary(state, content, h.army)
        )
        val hDef = content.heroDef(h.defId)
        return TileInfo("🐎", h.name + (if (hDef?.title?.isNotBlank() == true) " – " + hDef.title else ""), lines)
    }

    // Stadt?
    state.townAt(x, y)?.let { t ->
        val stationed = state.heroes.firstOrNull { it.alive && it.inTownId == t.id && it.owner == t.owner }
        val garrisonPower = t.garrison.stacks.sumOf { st ->
            (content.creature(st.creatureId)?.let { com.eldoria.warlords.core.creatureScore(it) } ?: 0) * st.count
        }
        val lines = mutableListOf(
            "Besitzer: " + state.player(t.owner).name + "  ·  Fraktion: " + (content.faction(t.factionId)?.name ?: t.factionId),
            "Gebaeude: " + t.buildings.size,
            "Garnison: " + armySummary(state, content, t.garrison) + "  (Kraft ~" + garrisonPower + ")"
        )
        stationed?.let { lines.add("Stationierter Held: " + it.name + " (Level " + it.level + ")") }
        val daily = t.buildings.sumOf { bId -> content.building(bId)?.effects?.get("income_gold") ?: 0 }
        if (daily > 0) lines.add("Gold-Einkommen aus Gebaeuden: " + daily + "/Tag")
        return TileInfo("🏰", t.name, lines)
    }

    // Objekt?
    state.objectAt(x, y)?.let { obj ->
        val res = obj.resource?.let { runCatching { Resource.valueOf(it) }.getOrNull() }
        when (obj.type) {
            "MINE" -> {
                val resName = when (res) {
                    Resource.GOLD -> "Goldmine"; Resource.WOOD -> "Saegewerk"; Resource.ORE -> "Erzgrube"
                    Resource.CRYSTAL -> "Kristallmine"; Resource.GEMS -> "Edelsteinmine"
                    Resource.AETHER -> "Aetherquelle"; else -> obj.resource ?: "Mine"
                }
                val ownerLine = obj.owner?.let { "Erobert von: " + state.player(it).name } ?: "Noch nicht erobert (Karte antippen zum Erobern)"
                return TileInfo("⛏️", resName, listOf(ownerLine, "Einkommen: " + obj.amount + " pro Tag"))
            }
            "PILE" -> return TileInfo("💰", "Rohstoffhaufen", listOf(
                GameEngine.resName(res ?: Resource.GOLD) + ": " + obj.amount,
                "Betreten zum Aufsammeln."
            ))
            "CHEST" -> return TileInfo("🧰", "Truhe", listOf(
                obj.amount.toString() + " Gold und Erfahrung",
                "Betreten zum Oeffnen."
            ))
            "ARTIFACT" -> {
                val art = obj.artifactId?.let { content.artifact(it) }
                return TileInfo("💎", art?.name ?: "Artefakt", listOf(
                    "Seltenheit: " + (art?.rarity ?: "?"),
                    art?.description ?: "",
                    "Slot: " + (art?.slot ?: "?"),
                    "Betreten zum Aufsammeln."
                ).filter { it.isNotBlank() })
            }
            "GUARD" -> {
                val power = obj.guards.sumOf { st ->
                    (content.creature(st.creatureId)?.let { com.eldoria.warlords.core.creatureScore(it) } ?: 0) * st.count
                }
                val lines = mutableListOf("Bewachte Position – Kampf beim Angriff!")
                obj.guards.forEach { st ->
                    lines.add(content.creatureName(st.creatureId) + " x" + st.count + "  (Kraft ~" +
                        ((content.creature(st.creatureId)?.let { com.eldoria.warlords.core.creatureScore(it) } ?: 0) * st.count) + ")")
                }
                lines.add("Gesamt: ~" + power)
                return TileInfo("☠️", "Waechter", lines)
            }
            "BANK" -> {
                val lines = mutableListOf("Kreaturenbank: " + obj.amount + " Gold Beute")
                obj.artifactId?.let { lines.add("Zusaetzlich: " + (content.artifact(it)?.name ?: it)) }
                obj.guards.forEach { st -> lines.add("Wacht: " + content.creatureName(st.creatureId) + " x" + st.count) }
                lines.add("Einmalig pluenderbar – starke Wache!")
                return TileInfo("🏦", "Kreaturenbank", lines)
            }
            "SHRINE" -> return TileInfo("📜", "Lernstein", listOf(
                "Sofort " + obj.amount + " Erfahrungspunkte",
                "Betreten zum Lernen."
            ))
            "WHEEL" -> return TileInfo("🌬️", "Windmuehle", listOf(
                "Schenkt einmalig " + obj.amount + " " + (obj.resource ?: ""),
                "Betreten zum Empfangen."
            ))
            "FORT" -> {
                val ownerLine = obj.owner?.let { "Erobert von: " + state.player(it).name } ?: "Noch neutral"
                return TileInfo("🏰", "Festung (Area of Control)", listOf(
                    ownerLine,
                    "Eroberung wechselt ALLE Minen im Umkreis von 3 Feldern!",
                    "Wacht: " + obj.guards.sumOf { it.count } + " Einheiten"
                ))
            }
            "TEAR" -> return TileInfo("🏆", "Traene der Ascha", listOf(
                "SOFORTIGER SIEG beim Erobern + " + obj.amount + " Gold!",
                "Wacht: " + obj.guards.sumOf { it.count } + " Einheiten (Boss!)",
                "Wage den Angriff nur mit einer grossen Armee."
            ))
        }
    }

    // Nur Gelaende
    return TileInfo("📍", terrainName, listOf(costLine))
}
