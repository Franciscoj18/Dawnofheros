package com.francisco.dawn.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.francisco.dawn.game.Affix
import com.francisco.dawn.game.Attr
import com.francisco.dawn.game.Consumable
import com.francisco.dawn.game.GameState
import com.francisco.dawn.game.HeroStats
import com.francisco.dawn.game.Item
import com.francisco.dawn.game.Loot
import com.francisco.dawn.game.Rarity
import com.francisco.dawn.game.SUMMONS
import com.francisco.dawn.game.Screen
import com.francisco.dawn.game.Slot
import com.francisco.dawn.game.WORLDS
import com.francisco.dawn.game.enemyLevel
import com.francisco.dawn.game.summonUpgradeCost
import com.francisco.dawn.game.trainCost
import com.francisco.dawn.game.xpToNext
import kotlin.math.sin

// ======================================================================= campamento

@Composable
fun CampScreen(s: GameState) {
    val save = s.save
    val st = s.stats
    var settings by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .background(Pal.bg)
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                PText("Dawn of Heroes", size = 26.sp, bold = true, color = Pal.gold, shadow = true)
                PText("Campamento · Ciclo ${save.cycle + 1}", size = 13.sp, color = Pal.dim)
            }
            GoldLabel(save.gold, size = 18.sp)
        }
        Spacer(Modifier.height(10.dp))

        PixelPanel(Modifier.fillMaxWidth(), padding = 8.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SlotBox(s, Slot.ARMA)
                    SlotBox(s, Slot.CASCO)
                }
                HeroScene(s, Modifier.weight(1f).height(190.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SlotBox(s, Slot.ARMADURA)
                    SlotBox(s, Slot.AMULETO)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PText("Nivel ${save.hero.level}", size = 17.sp, bold = true)
                Spacer(Modifier.width(10.dp))
                Bar(save.hero.xp, xpToNext(save.hero.level), Pal.xp, Modifier.weight(1f), light = Pal.good,
                    label = "${save.hero.xp}/${xpToNext(save.hero.level)} XP")
            }
        }
        Spacer(Modifier.height(10.dp))
        StatsPanel(st)

        if (save.hero.freePoints > 0) {
            Spacer(Modifier.height(10.dp))
            PixelButton("¡Tienes ${save.hero.freePoints} puntos para repartir!", Modifier.fillMaxWidth(),
                color = Color(0xFFB13E53), icon = "i_star") { s.screen = Screen.TRAIN }
        }

        Spacer(Modifier.height(12.dp))
        PixelButton("Aventura", Modifier.fillMaxWidth(), color = Color(0xFF38B764), icon = "i_battle", size = 20.sp) {
            s.screen = Screen.WORLDS
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton("Equipo", Modifier.weight(1f), icon = "i_sword") { s.inventoryFilter = null; s.screen = Screen.INVENTORY }
            PixelButton("Entrenar", Modifier.weight(1f), icon = "i_star") { s.screen = Screen.TRAIN }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton("Tienda", Modifier.weight(1f), icon = "i_shop") { s.screen = Screen.SHOP }
            PixelButton("Invocar", Modifier.weight(1f), icon = "i_shrine", color = Color(0xFF7B3FA0)) { s.screen = Screen.SUMMONS }
        }
        Spacer(Modifier.height(12.dp))
        PixelPanel(Modifier.fillMaxWidth(), color = Color(0xFF1F2236)) {
            PText("Mundos liberados: ${save.cleared}/4 · Jefes vencidos: ${save.bossKills} · Enemigos: ${save.kills}",
                size = 12.sp, color = Pal.dim)
        }
        Spacer(Modifier.height(8.dp))
        PixelButton("Ajustes", Modifier.fillMaxWidth(), color = Pal.panelLight, size = 13.sp) { settings = true }
    }
    if (settings) SettingsDialog(s) { settings = false }
}

@Composable
private fun HeroScene(s: GameState, modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "idle")
    val phase by t.animateFloat(0f, 6.283f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "p")
    val flick by t.animateFloat(0f, 1f, infiniteRepeatable(tween(260), RepeatMode.Reverse), label = "f")
    Box(
        modifier
            .padding(horizontal = 6.dp)
            .border(2.dp, Pal.edge)
            .background(Brush.verticalGradient(listOf(Color(0xFF1B2A4A), Color(0xFF29366F), Color(0xFF2D4A33))))
    ) {
        // estrellas
        Sprite("i_star", Modifier.size(10.dp).offset(14.dp, 12.dp), alpha = 0.5f + flick * 0.5f)
        Sprite("i_star", Modifier.size(8.dp).align(Alignment.TopEnd).offset((-18).dp, 22.dp), alpha = 1f - flick * 0.5f)
        // suelo
        Box(Modifier.fillMaxWidth().height(30.dp).align(Alignment.BottomCenter).background(Color(0xFF257179)))
        Box(Modifier.fillMaxWidth().height(6.dp).align(Alignment.BottomCenter).offset(y = (-30).dp).background(Color(0xFF38B764)))
        Sprite(
            "hero", Modifier.size(132.dp).align(Alignment.BottomCenter)
                .offset(x = (-10).dp, y = (-14 + sin(phase) * 3).dp),
            recolor = heroRecolor(s)
        )
        Sprite("i_fire", Modifier.size((30 + flick * 4).dp).align(Alignment.BottomEnd).offset((-10).dp, (-16).dp))
    }
}

@Composable
private fun SlotBox(s: GameState, slot: Slot) {
    val item = s.equippedIn(slot)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
        s.inventoryFilter = slot; s.screen = Screen.INVENTORY
    }) {
        if (item != null) ItemIcon(item, 54.dp)
        else Box(
            Modifier.size(54.dp).border(2.dp, Pal.panelLight).background(Color(0xFF14161F)),
            contentAlignment = Alignment.Center
        ) { PText("+", size = 22.sp, color = Pal.dim) }
        PText(slot.label, size = 11.sp, color = Pal.dim)
    }
}

@Composable
fun StatsPanel(st: HeroStats) {
    PixelPanel(Modifier.fillMaxWidth()) {
        val rows = listOf(
            "Vida" to "${st.maxHp}", "PM" to "${st.maxMp}",
            "Ataque" to "${st.atk}", "Defensa" to "${st.def}",
            "Magia" to "${st.mag}", "Velocidad" to "${st.spd}",
            "Crítico" to "${st.crit}%", "Esquiva" to "${st.dodge}%",
            "Dado extra" to "${st.luck}%", "Oro extra" to "${st.goldBonus}%"
        )
        rows.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                pair.forEach { (k, v) ->
                    Row(Modifier.weight(1f).padding(end = 10.dp)) {
                        PText(k, Modifier.weight(1f), size = 14.sp, color = Pal.dim)
                        PText(v, size = 14.sp, bold = true)
                    }
                }
            }
        }
        if (st.lifesteal > 0 || st.burn > 0 || st.energyBonus > 0) {
            PText(
                listOfNotNull(
                    if (st.lifesteal > 0) "Robo de vida ${st.lifesteal}%" else null,
                    if (st.burn > 0) "Quemar ${st.burn}%" else null,
                    if (st.energyBonus > 0) "Energía +${st.energyBonus}%" else null
                ).joinToString(" · "), size = 12.sp, color = Pal.good
            )
        }
    }
}

@Composable
private fun SettingsDialog(s: GameState, onClose: () -> Unit) {
    var confirm by remember { mutableStateOf(0) }
    Dialog(onDismissRequest = onClose) {
        PixelPanel(Modifier.fillMaxWidth()) {
            PText("Ajustes", size = 20.sp, bold = true)
            Spacer(Modifier.height(10.dp))
            PixelButton(if (s.save.sound) "Sonido: activado" else "Sonido: apagado", Modifier.fillMaxWidth()) { s.toggleSound() }
            Spacer(Modifier.height(10.dp))
            PixelButton(
                when (confirm) { 0 -> "Borrar partida"; 1 -> "¿Seguro? Se pierde todo"; else -> "Toca otra vez para borrar" },
                Modifier.fillMaxWidth(), color = Color(0xFFB13E53)
            ) {
                if (confirm >= 2) { s.resetGame(); onClose() } else confirm++
            }
            Spacer(Modifier.height(10.dp))
            PText("Cómo jugar: tira el dado en el tablero, pelea por turnos y vuelve al campamento a mejorar. " +
                "Defiéndete cuando un enemigo cargue un ataque fuerte. Las invocaciones hacen mucho daño, pero cada una tiene un precio.",
                size = 12.sp, color = Pal.dim)
            Spacer(Modifier.height(10.dp))
            PixelButton("Cerrar", Modifier.fillMaxWidth(), color = Pal.panelLight) { onClose() }
        }
    }
}

// ======================================================================= equipo

fun itemLines(i: Item): List<String> {
    val l = mutableListOf<String>()
    if (i.atk > 0) l.add("Ataque +${i.atk}")
    if (i.def > 0) l.add("Defensa +${i.def}")
    if (i.hp > 0) l.add("Vida +${i.hp}")
    if (i.mp > 0) l.add("PM +${i.mp}")
    if (i.mag > 0) l.add("Poder mágico +${i.mag}")
    i.affixes.forEach { (a, v) ->
        if (a in setOf(Affix.ATK, Affix.DEF, Affix.HP, Affix.MP, Affix.MAG)) return@forEach
        l.add("${a.label} +$v${if (a.percent) "%" else ""}")
    }
    return l
}

@Composable
private fun CompareText(s: GameState, item: Item) {
    if (s.isEquipped(item)) { PText("EQUIPADO", size = 12.sp, color = Pal.good, bold = true); return }
    val cur = s.equippedIn(item.slot)
    val diff = item.score - (cur?.score ?: 0)
    when {
        cur == null -> PText("Nuevo espacio", size = 12.sp, color = Pal.good)
        diff > 0 -> PText("Mejor (+$diff)", size = 12.sp, color = Pal.good)
        diff < 0 -> PText("Peor ($diff)", size = 12.sp, color = Pal.bad)
        else -> PText("Igual", size = 12.sp, color = Pal.dim)
    }
}

@Composable
fun InventoryScreen(s: GameState) {
    var selected by remember { mutableStateOf<Item?>(null) }
    val filter = s.inventoryFilter
    val items = s.save.items
        .filter { filter == null || it.slot == filter }
        .sortedWith(compareByDescending<Item> { s.isEquipped(it) }.thenByDescending { it.score })
    Column(Modifier.fillMaxSize().background(Pal.bg)) {
        ScreenHeader("Equipo", s.save.gold) { s.screen = Screen.CAMP }
        Row(Modifier.padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val tabs = listOf<Slot?>(null) + Slot.entries
            tabs.forEach { t ->
                PixelButton(t?.label ?: "Todo", Modifier.weight(1f), size = 11.sp,
                    color = if (filter == t) Color(0xFFB13E53) else Pal.panelLight) { s.inventoryFilter = t }
            }
        }
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            PText("${s.save.items.size} objetos", Modifier.weight(1f), size = 13.sp, color = Pal.dim)
            PixelButton("Vender comunes", size = 12.sp, color = Color(0xFF8F563B)) {
                val g = s.sellCommons()
                s.toast = if (g > 0) "Vendiste los objetos comunes por $g de oro." else "No hay objetos comunes para vender."
            }
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(items, key = { it.id }) { item ->
                PixelPanel(Modifier.fillMaxWidth().clickable { selected = item }, padding = 6.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ItemIcon(item, 46.dp)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            PText(item.displayName, size = 15.sp, color = Color(item.rarity.color), bold = true, maxLines = 1)
                            PText(itemLines(item).take(3).joinToString(" · "), size = 12.sp, color = Pal.dim, maxLines = 2)
                        }
                        Spacer(Modifier.width(6.dp))
                        CompareText(s, item)
                    }
                }
            }
        }
    }
    val fresh = selected?.let { sel -> s.save.items.find { it.id == sel.id } }
    if (fresh != null) ItemDialog(s, fresh) { selected = null }
}

@Composable
private fun ItemDialog(s: GameState, item: Item, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        PixelPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ItemIcon(item, 64.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    PText(item.displayName, size = 18.sp, bold = true, color = Color(item.rarity.color))
                    PText("${item.rarity.label} · ${item.slot.label} · Nivel ${item.tier}", size = 12.sp, color = Pal.dim)
                }
            }
            Spacer(Modifier.height(8.dp))
            itemLines(item).forEach { PText(it, size = 14.sp) }
            val cur = s.equippedIn(item.slot)
            if (cur != null && cur.id != item.id) {
                Spacer(Modifier.height(6.dp))
                PText("Tienes puesto: ${cur.displayName}", size = 12.sp, color = Pal.dim)
                PText(itemLines(cur).joinToString(" · "), size = 12.sp, color = Pal.dim)
            }
            Spacer(Modifier.height(10.dp))
            if (!s.isEquipped(item)) {
                PixelButton("Equipar", Modifier.fillMaxWidth(), color = Color(0xFF38B764)) { s.equip(item); onClose() }
                Spacer(Modifier.height(6.dp))
            }
            if (item.upgrade < 10) {
                PixelButton("Mejorar a +${item.upgrade + 1}", Modifier.fillMaxWidth(), enabled = s.save.gold >= item.upgradeCost,
                    sub = "${item.upgradeCost} de oro") {
                    if (s.upgrade(item)) s.toast = "¡${item.name} ahora es +${item.upgrade + 1}!"
                }
            } else PText("Mejora al máximo (+10)", size = 13.sp, color = Pal.gold)
            Spacer(Modifier.height(6.dp))
            if (!s.isEquipped(item)) {
                PixelButton("Vender", Modifier.fillMaxWidth(), color = Color(0xFF8F563B), sub = "${item.sellPrice} de oro") {
                    s.sell(item); onClose()
                }
                Spacer(Modifier.height(6.dp))
            }
            PixelButton("Cerrar", Modifier.fillMaxWidth(), color = Pal.panelLight) { onClose() }
        }
    }
}

// ======================================================================= entrenar

@Composable
fun TrainScreen(s: GameState) {
    val h = s.save.hero
    val cost = trainCost(h.trained)
    Column(Modifier.fillMaxSize().background(Pal.bg)) {
        ScreenHeader("Entrenar", s.save.gold) { s.screen = Screen.CAMP }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            PixelPanel(Modifier.fillMaxWidth()) {
                PText("Puntos libres: ${h.freePoints}", size = 17.sp, bold = true, color = if (h.freePoints > 0) Pal.gold else Pal.text)
                PText("Ganas 3 puntos por nivel. También puedes entrenar con oro: cuesta $cost ahora y sube un poco cada vez.",
                    size = 12.sp, color = Pal.dim)
            }
            Spacer(Modifier.height(8.dp))
            Attr.entries.forEach { a ->
                PixelPanel(Modifier.fillMaxWidth().padding(bottom = 6.dp), padding = 8.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row {
                                PText(a.label, size = 16.sp, bold = true)
                                Spacer(Modifier.width(8.dp))
                                PText("${h.attr(a)}", size = 16.sp, bold = true, color = Pal.gold)
                            }
                            PText(a.desc, size = 12.sp, color = Pal.dim)
                        }
                        PixelButton("+1", Modifier.width(52.dp), enabled = h.freePoints > 0, color = Color(0xFF38B764)) { s.allocate(a) }
                        Spacer(Modifier.width(6.dp))
                        PixelButton("Oro", Modifier.width(72.dp), enabled = s.save.gold >= cost, size = 13.sp, sub = "$cost") {
                            if (s.train(a)) s.toast = "${a.label} sube a ${h.attr(a) + 1}."
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            StatsPanel(s.stats)
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ======================================================================= tienda

@Composable
fun ShopScreen(s: GameState) {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().background(Pal.bg)) {
        ScreenHeader("Tienda", s.save.gold) { s.screen = Screen.CAMP }
        Row(Modifier.padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PixelButton("Objetos", Modifier.weight(1f), color = if (tab == 0) Color(0xFFB13E53) else Pal.panelLight) { tab = 0 }
            PixelButton("Equipo", Modifier.weight(1f), color = if (tab == 1) Color(0xFFB13E53) else Pal.panelLight) { tab = 1 }
        }
        Spacer(Modifier.height(8.dp))
        if (tab == 0) ConsumableList(s, Modifier.weight(1f), Consumable.entries)
        else {
            LazyColumn(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(s.save.shop, key = { it.id }) { item ->
                    val price = Loot.price(item)
                    PixelPanel(Modifier.fillMaxWidth(), padding = 6.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ItemIcon(item, 46.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                PText(item.displayName, size = 15.sp, color = Color(item.rarity.color), bold = true, maxLines = 1)
                                PText(itemLines(item).joinToString(" · "), size = 12.sp, color = Pal.dim, maxLines = 3)
                                CompareText(s, item)
                            }
                            PixelButton("Comprar", enabled = s.save.gold >= price, size = 12.sp, sub = "$price") {
                                if (s.buy(item)) s.toast = "Compraste ${item.name}. Está en tu equipo."
                            }
                        }
                    }
                }
                item {
                    PixelButton("Renovar mercancía", Modifier.fillMaxWidth(), enabled = s.save.gold >= 50,
                        color = Color(0xFF8F563B), sub = "50 de oro") { s.refreshShop() }
                    PText("La mercancía también se renueva al vencer a un jefe.", size = 12.sp, color = Pal.dim)
                }
            }
        }
    }
}

@Composable
fun ConsumableList(s: GameState, modifier: Modifier, list: List<Consumable>) {
    LazyColumn(modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(list) { c ->
            val have = s.save.consumables[c] ?: 0
            PixelPanel(Modifier.fillMaxWidth(), padding = 6.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).border(2.dp, Pal.panelLight).background(Color(0xFF14161F)).padding(4.dp)) {
                        Sprite(c.icon, Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        PText(c.label, size = 15.sp, bold = true)
                        PText(c.desc, size = 12.sp, color = Pal.dim)
                        PText("Tienes $have/${c.max}", size = 12.sp, color = Pal.gold)
                    }
                    PixelButton("Comprar", enabled = s.save.gold >= c.price && have < c.max, size = 12.sp, sub = "${c.price}") {
                        s.buy(c)
                    }
                }
            }
        }
    }
}

// ======================================================================= invocaciones

@Composable
fun SummonsScreen(s: GameState) {
    Column(Modifier.fillMaxSize().background(Pal.bg)) {
        ScreenHeader("Invocaciones", s.save.gold) { s.screen = Screen.CAMP }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            PText("En batalla, llena la barra de energía atacando, recibiendo golpes o defendiendo. " +
                "Con la barra llena puedes invocar. Cada invocación es muy poderosa, pero tiene un riesgo. " +
                "Al mejorarlas hacen más y su castigo dura menos.", size = 13.sp, color = Pal.dim)
            Spacer(Modifier.height(10.dp))
            SUMMONS.forEach { d ->
                val lv = s.save.summonLevels[d.id] ?: 1
                PixelPanel(Modifier.fillMaxWidth().padding(bottom = 8.dp), color = Color(0xFF2B2440)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(84.dp).border(2.dp, Pal.edge).background(Color(0xFF14161F))) {
                            Sprite(d.sprite, Modifier.fillMaxSize().padding(4.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            PText(d.name, size = 17.sp, bold = true)
                            PText("Nivel $lv/5 · ${d.element.label}", size = 12.sp, color = Pal.gold)
                            Spacer(Modifier.height(4.dp))
                            PText("Poder: ${d.power}", size = 12.sp, color = Pal.good)
                            PText("Riesgo: ${d.risk}", size = 12.sp, color = Pal.bad)
                            PText(summonNumbers(d.id, lv), size = 11.sp, color = Pal.dim)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    if (lv < 5) {
                        val cost = summonUpgradeCost(d, lv)
                        PixelButton("Mejorar a nivel ${lv + 1}", Modifier.fillMaxWidth(), enabled = s.save.gold >= cost,
                            color = Color(0xFF7B3FA0), sub = "$cost de oro") {
                            if (s.upgradeSummon(d)) s.toast = "${d.name} sube a nivel ${lv + 1}."
                        }
                    } else PText("¡Nivel máximo!", size = 13.sp, color = Pal.gold, bold = true)
                }
            }
        }
    }
}

private fun summonNumbers(id: String, lv: Int): String {
    val less = (lv - 1) / 2
    return when (id) {
        "salamandra" -> "Daño: ${"%.1f".format(3.0 + 0.4 * (lv - 1))}× tu magia · Te quemas ${4 - less} turnos"
        "golem" -> "Escudo: ${60 + 8 * (lv - 1)}% de tu vida · Pesado ${4 - less} turnos"
        "espectro" -> "Roba ${22 + 3 * (lv - 1)}% de su vida (jefes: ${8 + (lv - 1)}% máx.) · Maldición ${5 - less} turnos"
        else -> "Daño: ${"%.1f".format(5.0 + 0.6 * (lv - 1))}× · ${30 - 5 * (lv - 1)}% de que te ataque a ti"
    }
}

// ======================================================================= mundos

@Composable
fun WorldsScreen(s: GameState) {
    Column(Modifier.fillMaxSize().background(Pal.bg)) {
        ScreenHeader("Aventura", s.save.gold) { s.screen = Screen.CAMP }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            PixelPanel(Modifier.fillMaxWidth(), color = Color(0xFF3A1F2E)) {
                PText("Ciclo ${s.save.cycle + 1}", size = 18.sp, bold = true, color = Pal.gold)
                PText(
                    if (s.save.cycle == 0) "Vence al jefe de cada mundo para abrir el siguiente. Cada tablero tiene 3 vueltas y al final espera el jefe."
                    else "La oscuridad volvió más fuerte. Los enemigos son mucho más duros, pero el botín también es mejor.",
                    size = 12.sp, color = Pal.dim
                )
            }
            Spacer(Modifier.height(10.dp))
            WORLDS.forEach { w ->
                val unlocked = s.worldUnlocked(w.index)
                val cleared = s.worldCleared(w.index)
                val boss = com.francisco.dawn.game.ENEMIES.getValue(w.boss)
                PixelPanel(Modifier.fillMaxWidth().padding(bottom = 8.dp), color = Color(w.tile)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(76.dp).border(2.dp, Pal.edge).background(Color(w.bg))) {
                            Sprite(boss.sprite, Modifier.fillMaxSize().padding(4.dp), alpha = if (unlocked) 1f else 0.25f)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            PText("${w.index + 1}. ${w.name}", size = 16.sp, bold = true, color = if (unlocked) Pal.text else Pal.dim)
                            PText(w.desc, size = 12.sp, color = Pal.dim)
                            PText("Jefe: ${boss.name} · Nivel de enemigos ${enemyLevel(w.index, 1, s.save.cycle)}+",
                                size = 12.sp, color = Color(w.accent))
                            if (cleared) PText("Superado: puedes volver a farmear", size = 12.sp, color = Pal.good)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    PixelButton(if (unlocked) "Entrar" else "Bloqueado", Modifier.fillMaxWidth(), enabled = unlocked,
                        color = Color(0xFF38B764)) { s.startRun(w.index) }
                }
            }
            PText("Consejo: lleva pociones. Si un enemigo dice que se prepara para algo fuerte, ¡defiéndete!",
                size = 12.sp, color = Pal.dim, align = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
        }
    }
}
