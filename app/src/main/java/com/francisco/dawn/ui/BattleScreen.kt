package com.francisco.dawn.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.francisco.dawn.game.Action
import com.francisco.dawn.game.Battle
import com.francisco.dawn.game.Consumable
import com.francisco.dawn.game.Element
import com.francisco.dawn.game.Ev
import com.francisco.dawn.game.EvType
import com.francisco.dawn.game.GameState
import com.francisco.dawn.game.Outcome
import com.francisco.dawn.game.SPELLS
import com.francisco.dawn.game.SUMMONS
import com.francisco.dawn.game.Side
import com.francisco.dawn.game.Status
import com.francisco.dawn.game.WORLDS
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private data class Floater(val id: Int, val text: String, val color: Color, val side: Side, val big: Boolean)
private data class Fx(val id: Int, val color: Color, val side: Side)

private enum class Menu { MAIN, MAGIC, ITEMS, SUMMON }

private fun elementColor(e: Element?) = when (e) {
    Element.FUEGO -> Color(0xFFEF7D57)
    Element.HIELO -> Color(0xFF73EFF7)
    Element.RAYO -> Color(0xFFFFCD75)
    Element.SOMBRA -> Color(0xFF7B3FA0)
    Element.SAGRADO -> Color(0xFFFFF4C0)
    Element.CAOS -> Color(0xFFFF004D)
    else -> Color(0xFFF4F4F4)
}

@Composable
fun BattleScreen(s: GameState) {
    val b = s.battle ?: return
    val key = s.battleId
    val world = WORLDS[s.run?.world ?: 0]
    val scope = rememberCoroutineScope()

    var heroHp by remember(key) { mutableIntStateOf(b.hero.hp) }
    var heroMp by remember(key) { mutableIntStateOf(b.hero.mp) }
    var enemyHp by remember(key) { mutableIntStateOf(b.enemy.hp) }
    var energy by remember(key) { mutableIntStateOf(b.energy) }
    var heroShield by remember(key) { mutableIntStateOf(0) }
    var enemyShield by remember(key) { mutableIntStateOf(0) }
    var heroStatus by remember(key) { mutableStateOf<Map<Status, Int>>(emptyMap()) }
    var enemyStatus by remember(key) { mutableStateOf<Map<Status, Int>>(emptyMap()) }
    var busy by remember(key) { mutableStateOf(true) }
    var menu by remember(key) { mutableStateOf(Menu.MAIN) }
    val log = remember(key) { mutableStateListOf<String>() }
    val floaters = remember(key) { mutableStateListOf<Floater>() }
    val effects = remember(key) { mutableStateListOf<Fx>() }
    var nextId by remember(key) { mutableIntStateOf(0) }
    var dice by remember(key) { mutableStateOf<List<Int>>(emptyList()) }
    var summonSprite by remember(key) { mutableStateOf<String?>(null) }
    var finished by remember(key) { mutableStateOf(false) }

    val enemyShake = remember(key) { Animatable(0f) }
    val enemyFlash = remember(key) { Animatable(0f) }
    val enemyLunge = remember(key) { Animatable(0f) }
    val enemyAlpha = remember(key) { Animatable(1f) }
    val heroShake = remember(key) { Animatable(0f) }
    val heroFlash = remember(key) { Animatable(0f) }
    val heroLunge = remember(key) { Animatable(0f) }
    val summonScale = remember(key) { Animatable(0f) }

    fun addLog(t: String) {
        if (t.isBlank()) return
        log.add(t)
        while (log.size > 3) log.removeAt(0)
    }

    fun snap(e: Ev) {
        heroHp = e.heroHp; heroMp = e.heroMp; enemyHp = e.enemyHp; energy = e.energy
        heroShield = e.heroShield; enemyShield = e.enemyShield
        heroStatus = e.heroStatus; enemyStatus = e.enemyStatus
    }

    fun float(text: String, color: Color, side: Side, big: Boolean = false) {
        val id = nextId++
        floaters.add(Floater(id, text, color, side, big))
        scope.launch { delay(950); floaters.removeAll { it.id == id } }
    }

    fun fx(color: Color, side: Side) {
        val id = nextId++
        effects.add(Fx(id, color, side))
        scope.launch { delay(520); effects.removeAll { it.id == id } }
    }

    suspend fun shake(a: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>) {
        for (v in listOf(8f, -7f, 5f, -3f, 0f)) a.animateTo(v, tween(45))
    }

    suspend fun play(evs: List<Ev>) {
        busy = true
        for (e in evs) {
            when (e.type) {
                EvType.LOG -> { snap(e); addLog(e.text); delay(520) }
                EvType.DICE -> {
                    s.sfx("dice")
                    repeat(7) { dice = e.dice.map { Random.nextInt(1, 7) }; delay(55) }
                    dice = e.dice
                    addLog(e.text)
                    delay(520)
                }
                EvType.HERO_LUNGE -> scope.launch {
                    heroLunge.animateTo(1f, tween(120)); heroLunge.animateTo(0f, tween(160))
                }
                EvType.ENEMY_LUNGE -> {
                    addLog(e.text)
                    scope.launch { enemyLunge.animateTo(1f, tween(120)); enemyLunge.animateTo(0f, tween(160)) }
                    delay(260)
                }
                EvType.HIT_ENEMY -> {
                    snap(e)
                    if (e.amount > 0) {
                        float(if (e.crit) "${e.amount}!" else "${e.amount}", if (e.crit) Pal.gold else Pal.text, Side.ENEMY, e.crit)
                        s.sfx(if (e.crit) "crit" else "hit")
                        scope.launch { enemyFlash.snapTo(1f); enemyFlash.animateTo(0f, tween(260)) }
                        scope.launch { shake(enemyShake) }
                    }
                    addLog(e.text)
                    delay(430)
                    dice = emptyList()
                }
                EvType.HIT_HERO -> {
                    snap(e)
                    if (e.amount > 0) {
                        float("${e.amount}", Pal.bad, Side.HERO)
                        s.sfx("hurt")
                        scope.launch { heroFlash.snapTo(1f); heroFlash.animateTo(0f, tween(260)) }
                        scope.launch { shake(heroShake) }
                    }
                    addLog(e.text)
                    delay(430)
                }
                EvType.HEAL_HERO, EvType.HEAL_ENEMY -> {
                    snap(e)
                    if (e.amount > 0) float("+${e.amount}", Pal.good, e.side ?: Side.HERO)
                    s.sfx("heal")
                    addLog(e.text)
                    delay(420)
                }
                EvType.MISS -> {
                    float("Falló", Pal.dim, e.side ?: Side.ENEMY)
                    s.sfx("miss")
                    addLog(e.text)
                    delay(420)
                    dice = emptyList()
                }
                EvType.SPELL -> {
                    snap(e)
                    fx(elementColor(e.element), e.side ?: Side.ENEMY)
                    s.sfx("magic")
                    addLog(e.text)
                    delay(480)
                }
                EvType.SUMMON -> {
                    snap(e)
                    addLog(e.text)
                    s.sfx("summon")
                    summonSprite = SUMMONS.find { it.id == e.sprite }?.sprite
                    summonScale.snapTo(0.2f)
                    summonScale.animateTo(1f, tween(380))
                    delay(800)
                    summonScale.animateTo(0f, tween(250))
                    summonSprite = null
                }
                EvType.STATUS -> { snap(e); addLog(e.text); delay(360) }
                EvType.CHARGE -> { snap(e); addLog(e.text); s.sfx("boss"); delay(750) }
                EvType.VICTORY -> {
                    snap(e); addLog(e.text)
                    enemyAlpha.animateTo(0f, tween(600))
                    delay(250)
                }
                EvType.DEFEAT -> { snap(e); addLog(e.text); delay(1000) }
                EvType.FLED -> { snap(e); addLog(e.text); delay(500) }
                EvType.REVIVE -> {
                    snap(e); float("¡Revive!", Pal.gold, Side.HERO, true); s.sfx("levelup"); addLog(e.text); delay(900)
                }
            }
        }
        busy = false
        if (b.outcome != null && !finished) {
            finished = true
            s.finishBattle()
        }
    }

    fun act(a: Action) {
        if (busy || b.outcome != null) return
        menu = Menu.MAIN
        val evs = b.act(a)
        scope.launch { play(evs) }
    }

    LaunchedEffect(key) {
        enemyAlpha.snapTo(1f)
        play(b.introEvents())
    }

    // =================================================================== dibujo
    Column(Modifier.fillMaxSize().background(Pal.bg)) {
        // ---------------------------------------------- enemigo
        PixelPanel(Modifier.fillMaxWidth().padding(6.dp), padding = 6.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PText(b.def.name, Modifier.weight(1f), size = 16.sp, bold = true,
                    color = when { b.def.boss -> Pal.gold; b.def.elite -> Pal.bad; else -> Pal.text })
                if (b.def.elite) PText("ÉLITE ", size = 12.sp, color = Pal.bad, bold = true)
                if (b.def.boss) PText("JEFE ", size = 12.sp, color = Pal.gold, bold = true)
                PText("Nv ${b.level}", size = 13.sp, color = Pal.dim)
            }
            Bar(enemyHp, b.enemy.maxHp, Pal.hp, Modifier.fillMaxWidth(), light = Pal.hpLight,
                label = "$enemyHp/${b.enemy.maxHp}", extra = enemyShield)
            Spacer(Modifier.height(3.dp))
            if (enemyStatus.isNotEmpty()) StatusChips(enemyStatus)
            if (!busy && b.outcome == null) {
                PText(b.intentText(), size = 12.sp, color = if (b.charging) Pal.bad else Pal.dim, bold = b.charging)
            }
        }

        // ---------------------------------------------- arena
        Box(
            Modifier.fillMaxWidth().weight(1f).padding(horizontal = 6.dp)
                .border(2.dp, Pal.edge)
                .background(Brush.verticalGradient(listOf(Color(world.bg), Color(world.tile), Color(world.bg))))
        ) {
            val enemySize = when { b.def.boss -> 210.dp; b.def.elite -> 170.dp; else -> 150.dp }
            // aura de carga
            if (b.charging && !busy) ChargeAura(Modifier.align(Alignment.TopEnd).offset((-14).dp, 10.dp).size(enemySize))
            Box(
                Modifier.align(Alignment.TopEnd)
                    .offset(x = (-14 + enemyShake.value - enemyLunge.value * 40).dp, y = (10 + enemyLunge.value * 30).dp)
                    .size(enemySize)
                    .alpha(enemyAlpha.value)
            ) {
                IdleSprite(b.def.sprite, b.def.recolor, Modifier.fillMaxSize())
                if (enemyFlash.value > 0f) {
                    Sprite(b.def.sprite, Modifier.fillMaxSize(), recolor = b.def.recolor,
                        filter = androidx.compose.ui.graphics.ColorFilter.tint(Color.White), alpha = enemyFlash.value)
                }
            }
            Box(
                Modifier.align(Alignment.BottomStart)
                    .offset(x = (16 + heroShake.value + heroLunge.value * 50).dp, y = (-10 - heroLunge.value * 30).dp)
                    .size(112.dp)
            ) {
                Sprite("hero", Modifier.fillMaxSize(), recolor = heroRecolor(s))
                if (heroFlash.value > 0f) {
                    Sprite("hero", Modifier.fillMaxSize(), recolor = heroRecolor(s),
                        filter = androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFFFF4040)), alpha = heroFlash.value * 0.8f)
                }
            }
            // efectos de hechizo
            effects.forEach { f -> SpellFx(f, enemySize) }
            // números
            floaters.forEach { f -> FloatNumber(f) }
            // dados
            if (dice.isNotEmpty()) {
                Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    dice.forEach { DieFace(it, 58.dp) }
                }
            }
            // invocación
            summonSprite?.let {
                Box(Modifier.fillMaxSize().background(Color(0x66000000)))
                Sprite(it, Modifier.align(Alignment.Center).size(230.dp).scale(summonScale.value))
            }
        }

        // ---------------------------------------------- registro
        PixelPanel(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp).heightIn(min = 64.dp),
            color = Color(0xFF14161F), padding = 6.dp) {
            log.forEachIndexed { i, l ->
                PText(l, size = 13.sp, color = if (i == log.lastIndex) Pal.text else Pal.dim, maxLines = 2)
            }
        }

        // ---------------------------------------------- héroe
        PixelPanel(Modifier.fillMaxWidth().padding(horizontal = 6.dp), padding = 6.dp) {
            Bar(heroHp, b.hero.maxHp, Pal.hp, Modifier.fillMaxWidth(), light = Pal.hpLight,
                label = "Vida $heroHp/${b.hero.maxHp}", extra = heroShield)
            Spacer(Modifier.height(3.dp))
            Row {
                Bar(heroMp, b.hero.maxMp, Pal.mp, Modifier.weight(1f), light = Pal.mpLight, label = "PM $heroMp", height = 12.dp)
                Spacer(Modifier.width(4.dp))
                Bar(energy, 100, Pal.energy, Modifier.weight(1f), light = Pal.energyLight,
                    label = if (energy >= 100) "¡Invocación lista!" else "Energía $energy", height = 12.dp)
            }
            if (heroStatus.isNotEmpty()) { Spacer(Modifier.height(3.dp)); StatusChips(heroStatus) }
        }

        // ---------------------------------------------- comandos
        Box(Modifier.fillMaxWidth().height(196.dp).padding(6.dp)) {
            val enabled = !busy && b.outcome == null
            if (enabled && b.heroStunned) {
                PixelButton("Estás aturdido · Continuar", Modifier.fillMaxWidth().align(Alignment.Center),
                    color = Color(0xFF8F563B)) { act(Action.Skip) }
            } else when (menu) {
                Menu.MAIN -> MainMenu(b, enabled, { act(it) }) { menu = it }
                Menu.MAGIC -> SubMenu("Magia", { menu = Menu.MAIN }) {
                    SPELLS.filter { it.level <= b.heroLevel }.forEach { sp ->
                        PixelButton("${sp.name} · ${sp.mp} PM", Modifier.fillMaxWidth().padding(bottom = 5.dp),
                            enabled = enabled && heroMp >= sp.mp, color = Color(0xFF3B5DC9), size = 13.sp, sub = sp.desc) {
                            act(Action.Cast(sp))
                        }
                    }
                    val next = SPELLS.firstOrNull { it.level > b.heroLevel }
                    if (next != null) PText("Siguiente hechizo en nivel ${next.level}: ${next.name}", size = 11.sp, color = Pal.dim)
                }
                Menu.ITEMS -> SubMenu("Objetos", { menu = Menu.MAIN }) {
                    val list = Consumable.entries.filter { it.inBattle && (b.inventory[it] ?: 0) > 0 }
                    if (list.isEmpty()) PText("No tienes objetos para batalla. Cómpralos en la tienda.", size = 13.sp, color = Pal.dim)
                    list.forEach { c ->
                        PixelButton("${c.label} (${b.inventory[c]})", Modifier.fillMaxWidth().padding(bottom = 5.dp),
                            enabled = enabled, icon = c.icon, size = 13.sp, sub = c.desc, color = Color(0xFF8F563B)) {
                            act(Action.Use(c))
                        }
                    }
                }
                Menu.SUMMON -> SubMenu("Invocar", { menu = Menu.MAIN }) {
                    if (b.hero.has(Status.SELLADO)) PText("¡Tus invocaciones están selladas!", size = 13.sp, color = Pal.bad)
                    else if (energy < 100) PText("Necesitas la energía al 100% (tienes $energy).", size = 13.sp, color = Pal.dim)
                    SUMMONS.forEach { d ->
                        PixelButton("${d.name} · Nv ${s.save.summonLevels[d.id] ?: 1}", Modifier.fillMaxWidth().padding(bottom = 5.dp),
                            enabled = enabled && b.canSummon, color = Color(0xFF7B3FA0), size = 13.sp, sub = "Riesgo: ${d.risk}") {
                            act(Action.Summon(d))
                        }
                    }
                }
            }
        }
    }

    s.reward?.let { RewardOverlay(s, it) }
}

@Composable
private fun MainMenu(b: Battle, enabled: Boolean, act: (Action) -> Unit, open: (Menu) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PixelButton("Atacar", Modifier.weight(1f), enabled = enabled, color = Color(0xFFB13E53), icon = "i_sword", size = 16.sp) { act(Action.Attack) }
            PixelButton("Defender", Modifier.weight(1f), enabled = enabled, color = Color(0xFF566C86), icon = "i_helmet", size = 16.sp) { act(Action.Defend) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PixelButton("Magia", Modifier.weight(1f), enabled = enabled, color = Color(0xFF3B5DC9), icon = "i_staff", size = 16.sp) { open(Menu.MAGIC) }
            PixelButton("Objetos", Modifier.weight(1f), enabled = enabled, color = Color(0xFF8F563B), icon = "i_potion", size = 16.sp) { open(Menu.ITEMS) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PixelButton("Invocar", Modifier.weight(1f), enabled = enabled, color = if (b.canSummon) Color(0xFFC27ADF) else Color(0xFF5D275D),
                icon = "i_shrine", size = 16.sp) { open(Menu.SUMMON) }
            PixelButton(if (b.canFlee) "Huir ${b.fleeChance()}%" else "Huir", Modifier.weight(1f), enabled = enabled && b.canFlee,
                color = Color(0xFF257179), size = 15.sp) { act(Action.Flee) }
        }
    }
}

@Composable
private fun SubMenu(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelButton("<", Modifier.width(46.dp), color = Pal.panelLight) { onBack() }
            Spacer(Modifier.width(8.dp))
            PText(title, size = 17.sp, bold = true)
        }
        Spacer(Modifier.height(5.dp))
        Column(Modifier.verticalScroll(rememberScrollState())) { content() }
    }
}

@Composable
private fun IdleSprite(name: String, recolor: Map<Char, Long>, modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "idle")
    val y by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "y")
    Sprite(name, modifier.offset(y = (y * 5).dp), recolor = recolor)
}

@Composable
private fun ChargeAura(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "aura")
    val a by t.animateFloat(0.15f, 0.55f, infiniteRepeatable(tween(400), RepeatMode.Reverse), label = "a")
    Canvas(modifier) {
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFF004D).copy(alpha = a), Color.Transparent)), size.minDimension * 0.6f)
    }
}

@Composable
private fun BoxScope.SpellFx(f: Fx, enemySize: androidx.compose.ui.unit.Dp) {
    val p = remember(f.id) { Animatable(0f) }
    LaunchedEffect(f.id) { p.animateTo(1f, tween(500)) }
    val mod = if (f.side == Side.ENEMY) Modifier.align(Alignment.TopEnd).offset((-14).dp, 10.dp).size(enemySize)
    else Modifier.align(Alignment.BottomStart).offset(16.dp, (-10).dp).size(112.dp)
    Canvas(mod) {
        val r = size.minDimension / 2 * (0.3f + p.value)
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(f.color.copy(alpha = (1 - p.value) * 0.55f), r, c)
        drawCircle(f.color.copy(alpha = 1 - p.value), r * 1.1f, c, style = Stroke(width = 8f))
        for (i in 0 until 10) {
            val ang = i * 0.628f + p.value
            val d = r * 1.2f
            drawRect(
                f.color.copy(alpha = 1 - p.value),
                topLeft = Offset(c.x + kotlin.math.cos(ang) * d - 6, c.y + kotlin.math.sin(ang) * d - 6),
                size = androidx.compose.ui.geometry.Size(12f, 12f)
            )
        }
    }
}

@Composable
private fun BoxScope.FloatNumber(f: Floater) {
    val p = remember(f.id) { Animatable(0f) }
    LaunchedEffect(f.id) { p.animateTo(1f, tween(900)) }
    val base = if (f.side == Side.ENEMY) Modifier.align(Alignment.TopEnd).offset((-80).dp, 70.dp)
    else Modifier.align(Alignment.BottomStart).offset(60.dp, (-110).dp)
    PText(
        f.text,
        base.offset(y = (-p.value * 46).dp).alpha(1f - p.value * p.value),
        size = if (f.big) 30.sp else 24.sp, bold = true, color = f.color, shadow = true
    )
}

@Composable
private fun RewardOverlay(s: GameState, r: com.francisco.dawn.game.Reward) {
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
        PixelPanel(Modifier.fillMaxWidth().padding(20.dp)) {
            PText(if (r.boss) "¡Jefe derrotado!" else "¡Victoria!", Modifier.fillMaxWidth(), size = 26.sp, bold = true,
                color = Pal.gold, align = TextAlign.Center, shadow = true)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                PText("+${r.xp} XP", size = 18.sp, bold = true, color = Pal.good)
                GoldLabel(r.gold, size = 18.sp)
            }
            if (r.levelsGained > 0) {
                Spacer(Modifier.height(8.dp))
                PText("¡Subiste ${if (r.levelsGained == 1) "un nivel" else "${r.levelsGained} niveles"}! " +
                    "Ahora eres nivel ${s.save.hero.level}. Reparte tus puntos en Entrenar.",
                    size = 14.sp, color = Pal.gold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            r.item?.let { item ->
                Spacer(Modifier.height(10.dp))
                PText("Botín", size = 13.sp, color = Pal.dim)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ItemIcon(item, 52.dp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        PText(item.displayName, size = 15.sp, bold = true, color = Color(item.rarity.color))
                        PText(itemLines(item).joinToString(" · "), size = 12.sp, color = Pal.dim)
                    }
                }
                val cur = s.equippedIn(item.slot)
                if (!s.isEquipped(item) && (cur == null || item.score > cur.score)) {
                    Spacer(Modifier.height(6.dp))
                    PixelButton("Equipar ahora", Modifier.fillMaxWidth(), color = Color(0xFF38B764), size = 13.sp) {
                        s.equip(item)
                        s.toast = "Te pusiste ${item.displayName}."
                    }
                }
            }
            r.consumable?.let {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Sprite(it.icon, Modifier.size(28.dp)); Spacer(Modifier.width(6.dp))
                    PText("Encontraste: ${it.label}", size = 14.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            PixelButton("Continuar", Modifier.fillMaxWidth(), color = Color(0xFF38B764)) { s.closeReward() }
        }
    }
}
