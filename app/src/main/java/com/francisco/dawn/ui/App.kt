package com.francisco.dawn.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.francisco.dawn.game.GameState
import com.francisco.dawn.game.Screen

@Composable
fun App(s: GameState) {
    BackHandler(enabled = s.screen in setOf(Screen.INVENTORY, Screen.TRAIN, Screen.SHOP, Screen.SUMMONS, Screen.WORLDS)) {
        s.screen = Screen.CAMP
    }
    BackHandler(enabled = s.screen == Screen.BATTLE || s.screen == Screen.BOARD) { /* no se sale por accidente */ }

    Box(Modifier.fillMaxSize().background(Pal.bg).safeDrawingPadding()) {
        when (s.screen) {
            Screen.CAMP -> CampScreen(s)
            Screen.INVENTORY -> InventoryScreen(s)
            Screen.TRAIN -> TrainScreen(s)
            Screen.SHOP -> ShopScreen(s)
            Screen.SUMMONS -> SummonsScreen(s)
            Screen.WORLDS -> WorldsScreen(s)
            Screen.BOARD -> BoardScreen(s)
            Screen.BATTLE -> BattleScreen(s)
            Screen.SUMMARY -> SummaryScreen(s)
        }
        if (s.screen != Screen.BOARD) Toast(s.toast) { s.toast = null }
    }
}

@Composable
private fun SummaryScreen(s: GameState) {
    val r = s.summary ?: run { s.screen = Screen.CAMP; return }
    Column(
        Modifier.fillMaxSize().background(Pal.bg).padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Sprite(if (r.victory) "i_boss" else if (r.lostGold > 0) "i_elite" else "i_start", Modifier.padding(8.dp).height(72.dp).fillMaxWidth())
        PText(r.title, Modifier.fillMaxWidth(), size = 26.sp, bold = true, align = TextAlign.Center,
            color = if (r.victory) Pal.gold else Pal.text, shadow = true)
        Spacer(Modifier.height(10.dp))
        PText(r.text, Modifier.fillMaxWidth(), size = 15.sp, align = TextAlign.Center, color = Pal.dim)
        Spacer(Modifier.height(16.dp))
        PixelPanel(Modifier.fillMaxWidth()) {
            Line("Experiencia ganada", "+${r.xp}")
            Line("Oro ganado", "+${r.gold}")
            if (r.lostGold > 0) Line("Oro perdido", "-${r.lostGold}", Pal.bad)
            Line("Enemigos vencidos", "${r.kills}")
            Line("Objetos encontrados", "${r.items}")
        }
        Spacer(Modifier.height(20.dp))
        PixelButton("Volver al campamento", Modifier.fillMaxWidth(), color = Color(0xFF38B764)) { s.closeSummary() }
    }
}

@Composable
private fun Line(k: String, v: String, color: Color = Pal.text) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        PText(k, Modifier.weight(1f), size = 15.sp, color = Pal.dim)
        PText(v, size = 15.sp, bold = true, color = color)
    }
}
