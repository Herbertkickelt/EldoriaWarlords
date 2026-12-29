package com.eldoria.warlords.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.util.lerp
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
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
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
import androidx.compose.ui.res.imageResource
import com.eldoria.warlords.R
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.sp
import com.eldoria.warlords.core.GameEngine
import com.eldoria.warlords.core.Hex
import com.eldoria.warlords.core.Resource
import com.eldoria.warlords.core.HexMath
import kotlin.math.min
import com.eldoria.warlords.core.HeroSystem
import kotlin.math.sin

const val HEX_SIZE = 46f

// Mesh-Zeichnung: HWUI moduliert Vertex-Farben mit der Paint-Farbe -> Weiss
// setzen. File-Level statt pro Frame (0-Allok-Ziel); Draw laeuft auf dem
// Main-Thread, Thread-Sicherheit ist damit unproblematisch.
private val MESH_PAINT = Paint().apply { color = Color.White }

// ============================================================
//  Performance-Sonde (Stufe 4): Frame-Abstand von drawWorld messen
//  und alle 60 Frames per Log.d("EldoriaPerf") ausgeben. PERF_LOG ist
//  eine const -> bei false streicht der Compiler den Zweig komplett
//  (toter Code, kein Mess-Overhead im normalen Betrieb).
// ============================================================
private const val PERF_LOG = false
private const val PERF_LOG_EVERY = 60

// Sonde-Zustand (Datei-privat, nur im PERF_LOG-Zweig beruehrt)
private var perfFrames = 0
private var perfLastMs = 0L
private var perfSumMs = 0L

@Composable
fun MapScreen(vm: GameViewModel) {
    val state = vm.state ?: return
    var camera by remember { mutableStateOf(Camera()) }
    var initialized by remember { mutableStateOf(false) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var showLog by remember { mutableStateOf(false) }
    var infoPopup by remember { mutableStateOf<TileInfo?>(null) }
    var tapFlash by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    LaunchedEffect(tapFlash) {
        if (tapFlash != null) {
            delay(450)
            tapFlash = null
        }
    }

    // Pfadvorschau (My-hom-Fluss): 1. Tap = Route zeigen, Tap aufs Ziel = Ritt
    var plannedTarget by remember { mutableStateOf<Hex?>(null) }
    var plannedPath by remember { mutableStateOf<List<Hex>?>(null) }
    LaunchedEffect(vm.selectedHeroId, state) {
        plannedTarget = null
        plannedPath = null
    }

    // Animierte Ritte: alte Position -> neue Position mit Startzeit
    var heroAnim by remember { mutableStateOf<Map<String, Triple<Offset, Offset, Long>>>(emptyMap()) }
    var lastHeroPos by remember(state.seed) { mutableStateOf<Map<String, Hex>>(emptyMap()) }
    LaunchedEffect(state) {
        val now = android.os.SystemClock.uptimeMillis()
        val cur = state.heroes.filter { it.alive }.associate { it.id to Hex(it.x, it.y) }
        val next = heroAnim.toMutableMap()
        next.keys.retainAll { id -> (now - (next[id]?.third ?: 0L)) < 400L && id in cur }
        cur.forEach { (id, hex) ->
            val old = lastHeroPos[id]
            if (old != null && old != hex) {
                next[id] = Triple(mhCenter(old.x, old.y), mhCenter(hex.x, hex.y), now)
            }
        }
        heroAnim = next
        lastHeroPos = cur
    }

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
    // My-hom-Zeitbasis fuer animierte Grafiken (Wellen, Banner, Windmuehler, Nebel).
    // State<Float> durchreichen: .value (und *20f) wird erst im Canvas-Draw gelesen,
    // damit die 60fps-Animation nur den Draw invalidiert, nicht die Komposition.
    val mapTime: State<Float> = if (vm.settings.animations) {
        rememberInfiniteTransition(label = "mapTime").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(20000, easing = androidx.compose.animation.core.LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "mt"
        )
    } else remember { mutableStateOf(0f) }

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
    // My-hom-Portraits (hell/dunkel je Fraktions-Stil, Fallback generisch)
    val portraitLight = ImageBitmap.imageResource(R.drawable.portrait_hero_light)
    val portraitDark = ImageBitmap.imageResource(R.drawable.portrait_hero_dark)
    val plateSp = remember(density) { with(density) { 11f.toSp() } }
    val countSp = remember(density) { with(density) { 10f.toSp() } }
    val levelSp = remember(density) { with(density) { 9f.toSp() } }
    val playerColor = playerColor(state, state.activePlayer)

    val reachable = remember(state, vm.selectedHeroId) {
        vm.selectedHeroId?.let { GameEngine.reachableTiles(state, vm.content, it) } ?: emptyMap()
    }

    // Terrain-Mesh (Stufe 1): neu bauen bei Karten-, Fog- oder Spielerwechsel
    val mesh = remember(
        state.seed, state.terrain, state.explored.getOrNull(state.activePlayer),
        state.activePlayer, state.mapW, state.mapH
    ) { buildMapMesh(state, state.activePlayer) }

    // Kamera auf Weltpunkt zentrieren (Minimap-Tap)
    fun centerOnWorld(px: Float, py: Float) {
        camera = camera.copy(x = px, y = py)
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
                Text(
                    "  ·  " + if (state.player(state.activePlayer).isHuman) "Dein Zug" else "…",
                    color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
            }
            Text(
                "Tag ${state.day} · Woche ${(state.day - 1) / 7 + 1}",
                color = TextDim, fontSize = 12.sp
            )
            OrnateIconButton(
                GI.END_TURN,
                onClick = { vm.endDay() },
                size = 34.dp,
                iconSize = 17.dp,
                tint = Gold,
                glow = true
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
                            camera = fitCamera(camera, size, state.mapW, state.mapH)
                        }
                    }
                    .pointerInput(state, vm.selectedHeroId) {
                        // Ein einziger manueller Gesture-Handler: Tap, Long-Press,
                        // Pan und Pinch-Zoom in einer Coroutine – keine Detektor-
                        // Konflikte, jedes Ereignis deterministisch verarbeitet.
                        val slop = viewConfiguration.touchSlop
                        fun pickHex(offset: Offset): Hex? {
                            val (wx, wy) = HexMath.screenToWorld(
                                offset.x, offset.y, camera.x, camera.y, camera.zoom,
                                size.width.toFloat(), size.height.toFloat()
                            )
                            // Sichtbare Hoehen wie im Renderer (Mesh-Elevation):
                            // Picks gegen die GEZEICHNETEN Zentren - sonst landen
                            // Taps auf Berge/Huegel in der Reihe darueber
                            val elevAt = { x: Int, y: Int ->
                                val t = state.terrainAt(x, y)
                                if (t == "water") -3f else elevationFactor(t) * 7.5f
                            }
                            // Objekt-Pick VOR Terrain-Pick: Staedte/Burgen/Helden
                            // ragen als hohe Figuren ueber ihre Kachel (Stadt bis
                            // 64 px Burgturm + Elevation, Reihenabstand nur ~50 px)
                            // - ein Tap auf die sichtbare Figur muss deren Kachel
                            // waehlen, nicht die Reihe darueber (gemeldeter Bug)
                            fun capsule(x: Int, y: Int, halfW: Float, up: Float, down: Float): Hex? {
                                if (!state.inBounds(x, y)) return null
                                val c = mhCenter(x, y)
                                val topY = c.y - elevAt(x, y)
                                return if (kotlin.math.abs(wx - c.x) <= halfW &&
                                    wy >= topY - up && wy <= topY + down
                                ) Hex(x, y) else null
                            }
                            // Helden zuerst (primary Interaktion), dann Staedte,
                            // dann Kartenobjekte
                            state.heroes.filter { it.alive && it.inTownId == null }
                                .forEach { hero ->
                                    if (GameEngine.isExplored(state, state.activePlayer, hero.x, hero.y)) {
                                        capsule(hero.x, hero.y, 26f, 26f, 30f)?.let { return it }
                                    }
                                }
                            state.towns.forEach { town ->
                                if (GameEngine.isExplored(state, state.activePlayer, town.x, town.y)) {
                                    capsule(town.x, town.y, 34f, 68f, 16f)?.let { return it }
                                }
                            }
                            state.objects.filter { !it.taken }.forEach { obj ->
                                if (!GameEngine.isExplored(state, state.activePlayer, obj.x, obj.y)) return@forEach
                                val (halfW, up, down) = when (obj.type) {
                                    "BANK" -> Triple(30f, 80f, 12f)
                                    "WHEEL" -> Triple(30f, 40f, 12f)
                                    "FORT" -> Triple(26f, 32f, 10f)
                                    "MINE" -> Triple(26f, 24f, 20f)
                                    "GUARD" -> Triple(22f, 22f, 12f)
                                    else -> Triple(20f, 24f, 12f)
                                }
                                capsule(obj.x, obj.y, halfW, up, down)?.let { return it }
                            }
                            return HexMath.pickHexAtWorld(wx, wy, state.mapW, state.mapH, HEX_SIZE, MyHom.TILT, elevAt)
                        }
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downPos = down.position
                            val downTime = android.os.SystemClock.uptimeMillis()
                            var isTransform = false
                            var lastCentroid = downPos
                            var prevSpread = -1f
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                val centroid = if (pressed.size == 1) {
                                    pressed[0].position
                                } else {
                                    val a = pressed[0].position
                                    val b = pressed[1].position
                                    Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
                                }
                                // Pinch-Zoom (2 Finger)
                                if (pressed.size >= 2) {
                                    val spread = (pressed[0].position - pressed[1].position).getDistance()
                                    if (prevSpread > 0f && spread > 4f) {
                                        val factor = spread / prevSpread
                                        // Untere Grenze: Hexes mindestens ~28px breit
                                        val minZoom = 28f / (HEX_SIZE * MyHom.SQRT3)
                                        camera = camera.copy(
                                            zoom = (camera.zoom * factor).coerceIn(minZoom, 3f)
                                        )
                                        isTransform = true
                                    }
                                    prevSpread = spread
                                } else {
                                    prevSpread = -1f
                                }
                                // Pan (Zentroid-Delta in Weltkoordinaten)
                                val delta = centroid - lastCentroid
                                val dist = delta.getDistance()
                                if (dist > 0f && (isTransform || dist > slop)) {
                                    isTransform = true
                                    camera = camera.copy(
                                        x = camera.x - delta.x / camera.zoom,
                                        y = camera.y - delta.y / camera.zoom
                                    )
                                }
                                lastCentroid = centroid
                                if (isTransform) event.changes.forEach { it.consume() }
                            }
                            // Finger losgelassen: Tap oder Long-Press?
                            if (!isTransform) {
                                val holdMs = android.os.SystemClock.uptimeMillis() - downTime
                                val hex = pickHex(downPos)
                                // Tap-Feedback: Goldring an der angetippten Stelle
                                val (mwx, mwy) = HexMath.screenToWorld(
                                    downPos.x, downPos.y, camera.x, camera.y, camera.zoom,
                                    size.width.toFloat(), size.height.toFloat()
                                )
                                tapFlash = mwx to mwy
                                if (hex != null && state.inBounds(hex.x, hex.y)) {
                                    if (holdMs >= 550L) {
                                        infoPopup = tileInfo(state, vm, hex.x, hex.y)
                                    } else {
                                        val heroThere = state.heroAt(hex.x, hex.y)
                                        val sel = vm.selectedHeroId?.let { state.hero(it) }
                                        if (heroThere != null && heroThere.owner == state.activePlayer) {
                                            vm.selectHero(heroThere.id)
                                        } else if (sel != null && sel.owner == state.activePlayer && sel.alive &&
                                            (hex.x != sel.x || hex.y != sel.y)
                                        ) {
                                            // Pfadvorschau-Fluss: 1. Tap zeigt Route, Tap aufs Ziel startet
                                            if (plannedTarget == hex) {
                                                vm.tapTile(hex.x, hex.y)
                                            } else {
                                                val path = GameEngine.pathTo(
                                                    state, vm.content, sel.id, hex.x, hex.y
                                                )
                                                plannedPath = path
                                                plannedTarget = if (path != null) hex else null
                                            }
                                        } else {
                                            vm.tapTile(hex.x, hex.y)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ) {
                drawWorld(state, vm, textMeasurer, reachable, camera, mapTime, size.width.toFloat(), size.height.toFloat(), plateSp, countSp, levelSp, tapFlash, plannedPath, heroAnim, portraitLight, portraitDark, mesh)
            }

            MiniMap(
                state, camera, vm.selectedHeroId,
                canvasSize.width.toFloat(), canvasSize.height.toFloat(),
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .width(136.dp)
                    .height(104.dp)
            ) { wpx, wpy -> centerOnWorld(wpx, wpy) }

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
                    "Zentrieren",
                    onClick = {
                        if (canvasSize.width > 0) {
                            camera = fitCamera(camera, canvasSize, state.mapW, state.mapH)
                        }
                    },
                    accent = TextDim,
                    icon = GI.MAP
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
            camera = fitCamera(camera, canvasSize, state.mapW, state.mapH)
        }
    }
}

private data class Camera(
    val x: Float = 0f,          // Welt-X im Bildschirmzentrum (My-hom-Modell)
    val y: Float = 0f,          // Welt-Y im Bildschirmzentrum
    val zoom: Float = 1f,
    val fitZoom: Float = 1f     // Zoom der Passung (untere Grenze fuer Gesten)
)

private fun fitCamera(camera: Camera, size: IntSize, mapW: Int, mapH: Int): Camera {
    val worldW = (mapW + 0.5f) * HEX_SIZE * MyHom.SQRT3
    val worldH = (mapH * HEX_SIZE * 1.5f + HEX_SIZE) * MyHom.TILT
    val cw = size.width.toFloat()
    val ch = size.height.toFloat()
    val fitZoom = min(cw * 0.96f / worldW, ch * 0.88f / worldH)
    // Mindest-Zoom: Hexes mindestens 35px breit -> fingerfreundliches Tap-Erlebnis
    val minUsableZoom = 35f / (HEX_SIZE * MyHom.SQRT3)
    // TODO: Bei Mindest-Zoom (zoom > fitZoom) spaeter auf ausgewaehlten Helden zentieren
    // immutable: neue Kamera zurueckgeben, nicht mutieren (copy-Schreib loest Redraw aus)
    return camera.copy(
        zoom = maxOf(fitZoom, minUsableZoom),
        fitZoom = fitZoom,
        x = worldW / 2f,
        y = worldH / 2f
    )
}

// ============================================================
//  drawWorld - Renderer-Aufbau (Grafik-Overhaul Stufen 1-4, Logik
//  unberuehrt): Terrain-Mesh -> Deko (Reach/Kueste/Details/Ember)
//  -> Wolken -> Roads -> Sprites -> Fogbanks -> Route -> Rays/Grain.
// ============================================================
private fun DrawScope.drawWorld(
    state: com.eldoria.warlords.core.GameState,
    vm: GameViewModel,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    reachable: Map<Int, Int>,
    camera: Camera,
    mapTime: State<Float>,
    canvasW: Float,
    canvasH: Float,
    plateSp: androidx.compose.ui.unit.TextUnit,
    countSp: androidx.compose.ui.unit.TextUnit,
    levelSp: androidx.compose.ui.unit.TextUnit,
    tapFlash: Pair<Float, Float>? = null,
    plannedPath: List<Hex>? = null,
    heroAnim: Map<String, Triple<Offset, Offset, Long>> = emptyMap(),
    portraitLight: ImageBitmap? = null,
    portraitDark: ImageBitmap? = null,
    mesh: MapMesh
) {
    // Perf-Sonde: uptimeMillis-Delta zum letzten drawWorld-Aufruf, Mittel-
    // wert alle PERF_LOG_EVERY Frames. Bei PERF_LOG=false toter Code.
    if (PERF_LOG) {
        val now = android.os.SystemClock.uptimeMillis()
        if (perfLastMs != 0L) {
            perfSumMs += now - perfLastMs
            if (++perfFrames >= PERF_LOG_EVERY) {
                android.util.Log.d("EldoriaPerf", "drawWorld: $perfFrames Frames, ~${perfSumMs / perfFrames} ms/Frame")
                perfFrames = 0
                perfSumMs = 0L
            }
        }
        perfLastMs = now
    }
    // Zeit erst hier lesen (Draw-Phase): 60fps-Animation invalidiert nur den Draw;
    // bei animations=false konstant 0f
    val time = mapTime.value * 20f
    val exploredSet = state.explored.getOrNull(state.activePlayer)
    fun elevOf(x: Int, y: Int): Float {
        val t = state.terrainAt(x, y)
        return if (t == "water") -3f else elevationFactor(t) * 7.5f
    }

    // ---------- Hintergrund: dunkles See/Slate-Radial (My-hom) ----------
    mhBackdrop(canvasW, canvasH)

    val drawables = mutableListOf<Pair<Float, () -> Unit>>()

    withTransform({
        translate(canvasW / 2f, canvasH / 2f)
        scale(camera.zoom, camera.zoom)
        translate(-camera.x, -camera.y)
    }) {
        // Terrain als ein nahtloses Dreiecks-Mesh - ein drawVertices statt
        // einer Kachel je Hex; Fog steckt in den Eckfarben.
        // Sichtbares Welt-Rechteck (inkl. Rand) EINMAL je Frame berechnen:
        // Basis fuer Chunk-Culling und das animateWater-Sichtband.
        val viewMargin = HEX_SIZE * 4f
        val viewLeft = camera.x - canvasW / (2f * camera.zoom) - viewMargin
        val viewRight = camera.x + canvasW / (2f * camera.zoom) + viewMargin
        val viewTop = camera.y - canvasH / (2f * camera.zoom) - viewMargin
        val viewBottom = camera.y + canvasH / (2f * camera.zoom) + viewMargin
        // Stufe 2: Wasser vor dem Zeichnen in-place animieren (Wellen +
        // Gischt), nur bei aktivierten Animationen; sonst einmalig die
        // Basiswerte zuruecksetzen, falls ein frueherer Frame mutiert hat
        // (Freeze-Fix, waterDirty-Flag im Mesh)
        if (vm.settings.animations) {
            animateWater(mesh, time, viewTop, viewBottom)
        } else if (mesh.waterDirty) {
            restoreWaterBase(mesh)
        }
        // Chunks ausserhalb des Sichtrechtecks ueberspringen (AABB je Chunk,
        // Stride 4: minX, maxX, minY, maxY) - Mega-Karten zeichnen nur noch
        // die sichtbaren Zeilenbaender
        val aabb = mesh.chunkAabb
        mesh.meshes.forEachIndexed { ci, chunk ->
            val b = ci * 4
            if (aabb[b] > viewRight || aabb[b + 1] < viewLeft ||
                aabb[b + 2] > viewBottom || aabb[b + 3] < viewTop
            ) return@forEachIndexed
            drawIntoCanvas { canvas -> canvas.drawVertices(chunk, BlendMode.SrcOver, MESH_PAINT) }
        }

        // Pass 1: Dekoration je Kachel (Reach, Kueste, Sprites, Details);
        // die Terrain-Flaeche selbst liefert der drawVertices-Aufruf oben.
        for (y in 0 until state.mapH) {
            for (x in 0 until state.mapW) {
                val idx = state.idx(x, y)
                val c = mhCenter(x, y)
                val explored = exploredSet?.contains(idx) == true
                // Frustum-Culling (Screen-Koordinaten wie im Original)
                val sx = (c.x - camera.x) * camera.zoom + canvasW / 2f
                val sy = (c.y - camera.y) * camera.zoom + canvasH / 2f
                val margin = HEX_SIZE * 3f * camera.zoom
                if (sx < -margin || sx > canvasW + margin || sy < -margin * 1.5f || sy > canvasH + margin * 1.5f) continue

                val t = state.terrainAt(x, y)
                val isWater = t == "water"
                val elev = elevOf(x, y)
                val v = MyHom.variantOf(idx)
                val topY = c.y - elev

                if (!explored) {
                    // Mesh zeichnet die Fog-Flaeche; Dekoration (Sprites, Reach,
                    // Kueste) nur fuer erkundete Kacheln - sonst wuerde Fog leaken
                    continue
                }

                // Erreichbarkeit: Tuerkis-Tonung + Rand (klar sichtbar)
                if (vm.settings.showReachable && reachable.containsKey(idx)) {
                    val reach = mhPoly(mhVertices(c.x, topY, HEX_SIZE - 2.5f))
                    drawPath(reach, rgba(72, 200, 178, 0.14f))
                    drawPath(reach, rgba(72, 220, 190, 0.45f), style = Stroke(1.1f))
                }

                // animierter Kuestenschaum (Land -> Wasser)
                if (!isWater) {
                    HexMath.neighbors(x, y).forEach { (nx, ny) ->
                        if (!state.inBounds(nx, ny)) return@forEach
                        if (exploredSet?.contains(state.idx(nx, ny)) != true) return@forEach
                        if (state.terrainAt(nx, ny) != "water") return@forEach
                        val nc = mhCenter(nx, ny)
                        val mx = (c.x + nc.x) * 0.5f
                        val my = (topY + nc.y + 3f) * 0.5f
                        val dx = nc.x - c.x
                        val dy = nc.y - c.y
                        val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                        val nxp = -dy / len
                        val nyp = dx / len
                        val foamAlpha = 0.25f + sin(time * 2f + x + y) * 0.08f
                        drawLine(
                            rgba(195, 232, 240, foamAlpha),
                            Offset(mx + nxp * 16f, my + nyp * 12f),
                            Offset(mx - nxp * 16f, my - nyp * 12f),
                            3.2f
                        )
                    }
                }

                // Baeume/Berge als Y-sortierte Sprites, sonst Boden-Details
                if (state.objectAt(x, y) == null && state.townAt(x, y) == null) {
                    when {
                        t == "forest" -> drawables.add(topY + 18f to {
                            mhTree(c.x - 12f, topY + 6f, 0.9f, v > 0.5f, false)
                            mhTree(c.x + 10f, topY - 2f, 1.05f, v <= 0.5f, false)
                        })
                        t == "mountain" -> drawables.add(topY + 18f to { mhMountain(c.x, topY + 4f, v) })
                        t == "snow" && v > 0.62f -> drawables.add(topY + 18f to {
                            mhTree(c.x - 8f, topY + 2f, 0.72f, true, true)
                        })
                        else -> mhTerrainDetail(c.x, topY, t, v, time)
                    }
                    if (t == "sand" && v > 0.45f &&
                        HexMath.neighbors(x, y).any { (nx, ny) ->
                            state.inBounds(nx, ny) && state.terrainAt(nx, ny) == "mountain"
                        }
                    ) {
                        mhEmberFissure(c.x, topY, v, time)
                        // Stufe 3: aufsteigende Glut-Funken ueber dem Riss
                        mhEmbers(c.x, topY, v, time)
                    }
                }
            }
        }

        // Stufe 3: treibende Wolkenschatten ueber dem Terrain (Weltkoordina-
        // ten, daher im Kamera-withTransform). Zwischen Dekoration (Pass 1)
        // und Strassen (Pass 2), damit der Schatten unter Roads/Sprites/
        // Fogbanks liegt. Nur bei aktivierten Animationen: bei animations=
        // false driftet nichts, die Wolken wuerden als statische dunkle
        // Flecken auf der Karte festkleben (Alternative time=0-Stand-
        // position bewusst verworfen).
        if (vm.settings.animations) {
            mhCloudShadows(mesh.worldW, mesh.worldH, time)
        }

        // Pass 2: Kopfsteinpflaster-Strassen + Bruecken (Strasse ueber Wasser)
        for (y in 0 until state.mapH) for (x in 0 until state.mapW) {
            if (!state.roadAt(x, y)) continue
            if (exploredSet?.contains(state.idx(x, y)) != true) continue
            val c1 = mhCenter(x, y)
            val y1 = c1.y - elevOf(x, y)
            if (state.terrainAt(x, y) == "water") {
                mhBridge(c1.x, y1)
                continue
            }
            HexMath.neighbors(x, y).forEach { (nx, ny) ->
                if (!state.inBounds(nx, ny)) return@forEach
                val nIdx = state.idx(nx, ny)
                if (!state.roadAt(nx, ny) || nIdx < state.idx(x, y)) return@forEach
                val c2 = mhCenter(nx, ny)
                mhRoadSegment(c1.x, y1, c2.x, c2.y - elevOf(nx, ny))
            }
        }

        // Pass 3: Strukturen, Staedte, Helden (Y-sortiert, 2.5D-Maler)
        state.objects.filter { !it.taken }.forEach { obj ->
            if (!GameEngine.isExplored(state, state.activePlayer, obj.x, obj.y)) return@forEach
            val c = mhCenter(obj.x, obj.y)
            val topY = c.y - elevOf(obj.x, obj.y)
            drawables.add(topY + 8f to {
                val ownerCol = obj.owner?.let { playerColor(state, it) }
                val guards = obj.guards.sumOf { it.count }
                when (obj.type) {
                    "MINE" -> mhMine(c.x, topY + 4f, MyHom.resourceColor(obj.resource), ownerCol, time)
                    "PILE" -> mhPile(c.x, topY, MyHom.resourceColor(obj.resource))
                    "CHEST" -> mhChest(c.x, topY)
                    "ARTIFACT" -> mhArtifact(c.x, topY, time, obj.x * 31 + obj.y)
                    "GUARD" -> mhGuardToken(c.x, topY, textMeasurer, guards, countSp)
                    "BANK" -> {
                        mhBank(c.x, topY)
                        if (guards > 0) mhGuardToken(c.x + 16f, topY + 4f, textMeasurer, guards, countSp)
                    }
                    "SHRINE" -> mhShrine(c.x, topY, Color(0xFF58DBE8), time)
                    "WHEEL" -> mhWindmill(c.x, topY, time)
                    "FORT" -> {
                        // dezenter AoC-Hinweis (Eldoria-Mechanik: erobert Minen im Umkreis)
                        drawCircle(Gold.copy(alpha = 0.05f), HEX_SIZE * 2.4f, Offset(c.x, topY))
                        mhFort(c.x, topY, ownerCol ?: Color(0xFF9C9282), time)
                    }
                    "TEAR" -> {
                        mhTear(c.x, topY + 6f, time)
                        if (guards > 0) mhGuardToken(c.x + 16f, topY + 4f, textMeasurer, guards, countSp)
                    }
                }
            })
        }

        state.towns.forEach { town ->
            if (!GameEngine.isExplored(state, state.activePlayer, town.x, town.y)) return@forEach
            val c = mhCenter(town.x, town.y)
            val topY = c.y - elevOf(town.x, town.y)
            drawables.add(topY + 8f to {
                val ownerCol = playerColor(state, town.owner)
                mhTown(c.x, topY, town.factionId, ownerCol, time, textMeasurer, town.name, ownerCol, plateSp)
            })
        }

        state.heroes.filter { it.alive && it.inTownId == null }.forEach { hero ->
            if (!GameEngine.isExplored(state, state.activePlayer, hero.x, hero.y)) return@forEach
            // Animierter Ritt: alte -> neue Kachelposition interpolieren (350 ms)
            val c = heroAnim[hero.id]?.let { (from, to, start) ->
                val t = ((android.os.SystemClock.uptimeMillis() - start) / 350f).coerceIn(0f, 1f)
                Offset(lerp(from.x, to.x, t), lerp(from.y, to.y, t))
            } ?: mhCenter(hero.x, hero.y)
            val topY = c.y - elevOf(hero.x, hero.y)
            val ownerCol = playerColor(state, hero.owner)
            drawables.add(topY + 10f to {
                val portrait = if (portraitDark != null && portraitLight != null) {
                    if (mhTownStyle(hero.factionId).first) portraitDark else portraitLight
                } else null
                mhHeroToken(
                    c.x, topY + 18f, vm.selectedHeroId == hero.id, ownerCol, hero.level, time,
                    textMeasurer, levelSp, portrait
                ) {
                    heroFigure(c.x, topY + 10f, 40f, hero.factionId, ownerCol, false, 1f)
                }
            })
        }
        drawables.sortedBy { it.first }.forEach { it.second() }

        // Pass 5: treibende Nebelbaenke an der Explorationsfrontier
        for (y in 0 until state.mapH) for (x in 0 until state.mapW) {
            if (exploredSet?.contains(state.idx(x, y)) == true) continue
            val hasExploredNeighbor = HexMath.neighbors(x, y).any { (nx, ny) ->
                state.inBounds(nx, ny) && exploredSet?.contains(state.idx(nx, ny)) == true
            }
            if (!hasExploredNeighbor) continue
            val c = mhCenter(x, y)
            mhFogBank(c.x, c.y, time, x, y)
        }

        // Pass 4: Geplante Route (My-hom-Stil) - gruen heute, amber spaeter
        plannedPath?.let { path ->
            val hero = vm.selectedHeroId?.let { state.hero(it) }
            if (hero != null && path.isNotEmpty()) {
                var running = 0
                var prev = mhCenter(hero.x, hero.y).let { Offset(it.x, it.y - elevOf(hero.x, hero.y)) }
                val moveLeft = hero.movementLeft
                path.forEachIndexed { i, hex ->
                    val c = mhCenter(hex.x, hex.y)
                    val cur = Offset(c.x, c.y - elevOf(hex.x, hex.y))
                    val cost = HexMath.tileCost(state, vm.content, hex.x, hex.y).coerceAtLeast(0)
                    running += cost
                    val today = running <= moveLeft
                    val col = if (today) Color(0xFF4ADE80) else Color(0xFFF5B942)
                    drawLine(rgba(0, 0, 0, 0.55f), prev, cur, 4.5f)
                    drawLine(
                        col, prev, cur, 2.4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))
                    )
                    val isLast = i == path.lastIndex
                    drawCircle(if (isLast) col else col.copy(alpha = 0.8f), if (isLast) 8f else 4.2f, cur)
                    if (isLast) {
                        mhPlate(textMeasurer, running.toString() + " BP", cur.x, cur.y - 28f, col, countSp)
                    }
                    prev = cur
                }
            }
        }

        // Tap-Feedback: Goldring an der angetippten Weltstelle
        tapFlash?.let { (fx, fy) ->
            drawCircle(Gold.copy(alpha = 0.85f), HEX_SIZE * 0.34f, Offset(fx, fy), style = Stroke(2.6f))
            drawCircle(Gold.copy(alpha = 0.3f), HEX_SIZE * 0.55f, Offset(fx, fy), style = Stroke(1.4f))
        }
    }

    // Stufe 3: diagonale Lichtstrahlen von links-oben im Screen-Space – nur
    // bei Animationen (sonst laege ein unbewegtes Overlay auf jedem Frame,
    // das nichts mehr atmosphaerisch vermittelt); vor Grain/Vignette, damit
    // beide das Licht noch leicht brechen.
    if (vm.settings.animations) mhLightRays(canvasW, canvasH, time)

    // Screen-Space: Oel-Canvas-Grain + atmosphaerische Vignette (My-hom)
    MyHom.grainOverlay(this)
    mhVignette(canvasW, canvasH)
}


// ============================================================
//  Minimap (HoMM6-Style, oben rechts): Terrain, Nebel, Helden,
//  Staedte, Viewport-Rechteck, Tap-to-Jump
// ============================================================

@Composable
private fun MiniMap(
    state: com.eldoria.warlords.core.GameState,
    camera: Camera,
    selectedHeroId: String?,
    viewW: Float,
    viewH: Float,
    modifier: Modifier,
    onJump: (Float, Float) -> Unit
) {
    val worldW = (state.mapW + 0.5f) * HEX_SIZE * MyHom.SQRT3
    val worldH = (state.mapH * HEX_SIZE * 1.5f + HEX_SIZE) * MyHom.TILT
    val bitmap = remember(state) {
        val w = state.mapW
        val h = state.mapH
        val pixels = IntArray(w * h)
        val exploredSet = state.explored.getOrNull(state.activePlayer)
        val fog = 0xFF0C121B.toInt()
        val road = 0xFFB59D78.toInt()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = state.idx(x, y)
                pixels[idx] = when {
                    exploredSet?.contains(idx) != true -> fog
                    state.roadAt(x, y) -> road
                    else -> MyHom.terrainTop(state.terrainAt(x, y)).toArgb()
                }
            }
        }
        android.graphics.Bitmap.createBitmap(pixels, w, h, android.graphics.Bitmap.Config.ARGB_8888)
            .asImageBitmap()
    }
    var mmSize by remember { mutableStateOf(IntSize.Zero) }

    Canvas(
        modifier
            .onSizeChanged { mmSize = it }
            .pointerInput(bitmap) {
                detectTapGestures { tap ->
                    val cw = mmSize.width.toFloat().coerceAtLeast(1f)
                    val ch = mmSize.height.toFloat().coerceAtLeast(1f)
                    val s = min(cw / bitmap.width, ch / bitmap.height)
                    val offX = (cw - bitmap.width * s) / 2f
                    val offY = (ch - bitmap.height * s) / 2f
                    val tx = ((tap.x - offX) / s).toInt().coerceIn(0, state.mapW - 1)
                    val ty = ((tap.y - offY) / s).toInt().coerceIn(0, state.mapH - 1)
                    val c = mhCenter(tx, ty)
                    onJump(c.x, c.y)
                }
            }
    ) {
        // Rahmen-Hintergrund
        drawRoundRect(
            Color(0xE60C121B), Offset.Zero, size,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f)
        )
        val s = min(size.width / bitmap.width, size.height / bitmap.height)
        val dw = bitmap.width * s
        val dh = bitmap.height * s
        val offX = (size.width - dw) / 2f
        val offY = (size.height - dh) / 2f
        drawImage(
            bitmap,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bitmap.width, bitmap.height),
            dstOffset = IntOffset(offX.toInt(), offY.toInt()),
            dstSize = IntSize(dw.toInt(), dh.toInt())
        )
        // Staedte (Quadrate) + Helden (Punkte) in Spielerfarbe
        state.towns.forEach { t ->
            if (state.explored.getOrNull(state.activePlayer)?.contains(state.idx(t.x, t.y)) != true) return@forEach
            drawRect(
                playerColor(state, t.owner),
                Offset(offX + t.x * s - 2f, offY + t.y * s - 2f),
                Size(6f, 6f)
            )
        }
        state.heroes.filter { it.alive }.forEach { hero ->
            if (state.explored.getOrNull(state.activePlayer)?.contains(state.idx(hero.x, hero.y)) != true) return@forEach
            drawCircle(playerColor(state, hero.owner), 3.2f, Offset(offX + (hero.x + 0.5f) * s, offY + (hero.y + 0.5f) * s))
            if (hero.id == selectedHeroId) {
                drawCircle(GoldLight, 4.5f, Offset(offX + (hero.x + 0.5f) * s, offY + (hero.y + 0.5f) * s), style = Stroke(1.2f))
            }
        }
        // Viewport-Rechteck aus Welt-Kamera
        if (camera.zoom > 0f && viewW > 0f) {
            val worldLeft = camera.x - viewW / (2f * camera.zoom)
            val worldTop = camera.y - viewH / (2f * camera.zoom)
            val rx = worldLeft / worldW * dw + offX
            val ry = worldTop / worldH * dh + offY
            val rw = (viewW / camera.zoom) / worldW * dw
            val rh = (viewH / camera.zoom) / worldH * dh
            drawRect(
                rgba(245, 208, 120, 0.9f),
                Offset(rx, ry),
                Size(rw.coerceAtLeast(2f), rh.coerceAtLeast(2f)),
                style = Stroke(1.4f)
            )
        }
        drawRoundRect(
            Gold.copy(alpha = 0.55f), Offset.Zero, size,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f),
            style = Stroke(1f)
        )
    }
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
