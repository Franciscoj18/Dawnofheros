package com.francisco.dawn.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.francisco.dawn.game.BoardEvent
import com.francisco.dawn.game.Consumable
import com.francisco.dawn.game.GameState
import com.francisco.dawn.game.LAPS_PER_RUN
import com.francisco.dawn.game.TileType
import com.francisco.dawn.game.WORLDS
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Posición (columna, fila) de cada casilla alrededor de un rectángulo de 6×8. */
private fun tileCell(i: Int): Pair<Int, Int> = when {
    i <= 5 -> i to 0
    i <= 12 -> 5 to (i - 5)
    i <= 17 -> (5 - (i - 12)) to 7
    else -> 0 to (7 - (i - 17))
}

@Composable
fun BoardScreen(s: GameState) {
    val run = s.run ?: return
    val world = WORLDS[run.world]
    val st = s.stats
    val scope = rememberCoroutineScope()
    var displayPos by remember { mutableIntStateOf(run.pos) }
    var moving by remember { mutableStateOf(false) }
    var dieFace by remember { mutableIntStateOf(1) }
    var showItems by remember { mutableStateOf(false) }
    var showLoaded by remember { mutableStateOf(false) }
    var confirmRetreat by remember { mutableStateOf(false) }
    val hop = remember { Animatable(0f) }

    LaunchedEffect(run.pos) { if (!moving) displayPos = run.pos }

    fun go(fixed: Int?) {
        if (moving || s.boardEvent != null) return
        moving = true
        scope.launch {
            repeat(9) {
                dieFace = Random.nextInt(1, 7)
                delay(55)
            }
            val v = fixed ?: s.rollDie()
            dieFace = v
            delay(300)
            val path = s.planMove(v)
            for (p in path) {
                displayPos = p
                s.sfx("step")
                hop.snapTo(0f)
                hop.animateTo(1f, tween(170))
                delay(40)
            }
            hop.snapTo(0f)
            moving = false
            s.arrive(path)
        }
    }

    Box(Modifier.fillMaxSize().background(Color(world.bg))) {
        Column(Modifier.fillMaxSize().padding(8.dp)) {
            // ------------------------------------------------ HUD
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    PText(world.name, size = 17.sp, bold = true, color = Color(world.accent), shadow = true)
                    PText(
                        if (run.lap > LAPS_PER_RUN) "¡El jefe espera!" else "Vuelta ${run.lap}/$LAPS_PER_RUN · Enemigos nivel ${s.currentLevel}",
                        size = 12.sp, color = Pal.dim
                    )
                }
                GoldLabel(s.save.gold)
            }
            Spacer(Modifier.height(4.dp))
            Bar(run.hp, st.maxHp, Pal.hp, Modifier.fillMaxWidth(), light = Pal.hpLight, label = "Vida ${run.hp}/${st.maxHp}")
            Spacer(Modifier.height(3.dp))
            Row {
                Bar(run.mp, st.maxMp, Pal.mp, Modifier.weight(1f), light = Pal.mpLight, label = "PM ${run.mp}/${st.maxMp}", height = 12.dp)
                Spacer(Modifier.width(4.dp))
                Bar(run.energy, 100, Pal.energy, Modifier.weight(1f), light = Pal.energyLight, label = "Energía ${run.energy}", height = 12.dp)
            }
            Spacer(Modifier.height(6.dp))

            // ------------------------------------------------ tablero
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val tile: Dp = minOf(maxWidth / 6, maxHeight / 8)
                val left = (maxWidth - tile * 6) / 2
                Box(Modifier.offset(x = left).size(tile * 6, tile * 8)) {
                    run.board.forEachIndexed { i, t ->
                        val (cx, cy) = tileCell(i)
                        TileView(t, i == displayPos, world.tile, world.accent,
                            Modifier.offset(tile * cx, tile * cy).size(tile).padding(2.dp))
                    }
                    // ficha del héroe
                    val (hx, hy) = tileCell(displayPos)
                    Sprite(
                        "hero_mini",
                        Modifier.offset(tile * hx + tile * 0.15f, tile * hy - tile * 0.25f - (hop.value * (1 - hop.value) * 4 * 14).dp)
                            .size(tile * 0.7f),
                        recolor = heroRecolor(s)
                    )
                    // centro
                    Column(
                        Modifier.offset(tile, tile).size(tile * 4, tile * 6).padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PixelPanel(Modifier.fillMaxWidth().heightIn(min = 70.dp), color = Color(0xCC1A1C2C), padding = 6.dp) {
                            PText(s.message, size = 13.sp, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                        Spacer(Modifier.weight(1f))
                        DieFace(dieFace, 64.dp)
                        Spacer(Modifier.weight(1f))
                        PixelButton(if (moving) "…" else "Tirar dado", Modifier.fillMaxWidth(), enabled = !moving,
                            color = Color(0xFF38B764), size = 17.sp) { go(null) }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PixelButton("Objetos", Modifier.weight(1f), enabled = !moving, size = 12.sp, color = Pal.panelLight) { showItems = true }
                            val loaded = s.save.consumables[Consumable.DADO] ?: 0
                            PixelButton("Dado ($loaded)", Modifier.weight(1f), enabled = !moving && loaded > 0, size = 12.sp,
                                color = Color(0xFF8F563B)) { showLoaded = true }
                        }
                        Spacer(Modifier.height(4.dp))
                        PixelButton("Volver al campamento", Modifier.fillMaxWidth(), enabled = !moving, size = 11.sp,
                            color = Color(0xFF5D275D)) { confirmRetreat = true }
                    }
                }
            }
        }
        Toast(s.toast) { s.toast = null }
    }

    s.boardEvent?.let { BoardEventDialog(s, it) }

    if (showItems) {
        Dialog(onDismissRequest = { showItems = false }) {
            PixelPanel(Modifier.fillMaxWidth()) {
                PText("Usar objeto", size = 18.sp, bold = true)
                Spacer(Modifier.height(8.dp))
                listOf(Consumable.POCION, Consumable.HIPOCION, Consumable.ETER).forEach { c ->
                    val have = s.save.consumables[c] ?: 0
                    PixelButton("${c.label} ($have)", Modifier.fillMaxWidth().padding(bottom = 6.dp), enabled = have > 0,
                        icon = c.icon, sub = c.desc) { s.useOnBoard(c) }
                }
                PixelButton("Cerrar", Modifier.fillMaxWidth(), color = Pal.panelLight) { showItems = false }
            }
        }
    }

    if (showLoaded) {
        Dialog(onDismissRequest = { showLoaded = false }) {
            PixelPanel(Modifier.fillMaxWidth()) {
                PText("Dado trucado: ¿cuánto avanzas?", size = 17.sp, bold = true)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..6).forEach { n ->
                        PixelButton("$n", Modifier.weight(1f)) {
                            showLoaded = false
                            if (s.spendLoadedDie()) go(n)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                PixelButton("Cancelar", Modifier.fillMaxWidth(), color = Pal.panelLight) { showLoaded = false }
            }
        }
    }

    if (confirmRetreat) {
        Dialog(onDismissRequest = { confirmRetreat = false }) {
            PixelPanel(Modifier.fillMaxWidth()) {
                PText("¿Volver al campamento?", size = 18.sp, bold = true)
                PText("Conservas todo el oro, la experiencia y los objetos de esta aventura, pero el tablero se reinicia.",
                    size = 13.sp, color = Pal.dim)
                Spacer(Modifier.height(10.dp))
                PixelButton("Sí, volver", Modifier.fillMaxWidth(), color = Color(0xFFB13E53)) {
                    confirmRetreat = false; s.retreat()
                }
                Spacer(Modifier.height(6.dp))
                PixelButton("Seguir aquí", Modifier.fillMaxWidth(), color = Pal.panelLight) { confirmRetreat = false }
            }
        }
    }
}

@Composable
private fun TileView(t: TileType, current: Boolean, base: Long, accent: Long, modifier: Modifier) {
    val bg = when (t) {
        TileType.INICIO -> Color(0xFF5D275D)
        TileType.ELITE -> Color(0xFF5C2430)
        else -> Color(base)
    }
    Box(
        modifier
            .border(2.dp, if (current) Color(accent) else Pal.edge)
            .background(bg)
            .padding(5.dp)
    ) {
        Sprite(t.icon, Modifier.fillMaxSize())
    }
}

/** Cara de un dado dibujada con puntos. */
@Composable
fun DieFace(value: Int, size: Dp, modifier: Modifier = Modifier, color: Color = Color(0xFFF4F4F4)) {
    Canvas(modifier.size(size)) {
        val s = this.size.width
        drawRoundRect(Color(0xFF1A1C2C), cornerRadius = CornerRadius(s * 0.12f))
        drawRoundRect(color, topLeft = Offset(s * 0.06f, s * 0.06f), size = Size(s * 0.88f, s * 0.88f),
            cornerRadius = CornerRadius(s * 0.1f))
        val r = s * 0.085f
        fun pip(x: Float, y: Float) = drawCircle(Color(0xFF1A1C2C), r, Offset(s * x, s * y))
        val a = 0.28f; val m = 0.5f; val b = 0.72f
        when (value) {
            1 -> pip(m, m)
            2 -> { pip(a, a); pip(b, b) }
            3 -> { pip(a, a); pip(m, m); pip(b, b) }
            4 -> { pip(a, a); pip(b, a); pip(a, b); pip(b, b) }
            5 -> { pip(a, a); pip(b, a); pip(m, m); pip(a, b); pip(b, b) }
            else -> { pip(a, a); pip(b, a); pip(a, m); pip(b, m); pip(a, b); pip(b, b) }
        }
    }
}

@Composable
private fun BoardEventDialog(s: GameState, e: BoardEvent) {
    Dialog(onDismissRequest = {}) {
        PixelPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).border(2.dp, Pal.panelLight).background(Color(0xFF14161F)).padding(5.dp)) {
                    Sprite(e.icon, Modifier.fillMaxSize())
                }
                Spacer(Modifier.width(10.dp))
                PText(e.title, size = 19.sp, bold = true, color = Pal.gold)
            }
            Spacer(Modifier.height(8.dp))
            PText(e.text, size = 14.sp)
            if (e.shop) {
                Spacer(Modifier.height(6.dp))
                GoldLabel(s.save.gold, size = 14.sp)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.heightIn(max = 300.dp)) {
                    ConsumableList(
                        s, Modifier.fillMaxWidth(),
                        listOf(Consumable.POCION, Consumable.HIPOCION, Consumable.ETER, Consumable.PANACEA,
                            Consumable.BOMBA, Consumable.DADO)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(Modifier.verticalScroll(rememberScrollState())) {
                e.options.forEach { (label, action) ->
                    PixelButton(label, Modifier.fillMaxWidth().padding(bottom = 6.dp)) { action() }
                }
            }
        }
    }
}
