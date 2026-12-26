package com.francisco.dawn.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.francisco.dawn.R
import com.francisco.dawn.game.Item
import com.francisco.dawn.game.Status

object Pal {
    val bg = Color(0xFF1A1C2C)
    val panel = Color(0xFF262B44)
    val panelLight = Color(0xFF3A4466)
    val edge = Color(0xFF0E0F17)
    val text = Color(0xFFF4F4F4)
    val dim = Color(0xFF94B0C2)
    val gold = Color(0xFFFFCD75)
    val hp = Color(0xFFB13E53)
    val hpLight = Color(0xFFEF7D57)
    val mp = Color(0xFF3B5DC9)
    val mpLight = Color(0xFF41A6F6)
    val xp = Color(0xFF38B764)
    val energy = Color(0xFF7B3FA0)
    val energyLight = Color(0xFFC27ADF)
    val good = Color(0xFFA7F070)
    val bad = Color(0xFFEF7D57)
    val button = Color(0xFF3B5DC9)
    val buttonDark = Color(0xFF29366F)
}

val PixelFont = FontFamily(
    Font(R.font.pixelify_regular, FontWeight.Normal),
    Font(R.font.pixelify_bold, FontWeight.Bold)
)

@Composable
fun PText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 15.sp,
    color: Color = Pal.text,
    bold: Boolean = false,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
    shadow: Boolean = false
) {
    Box(modifier) {
        if (shadow) {
            BasicText(
                text, Modifier.offset(1.dp, 1.dp),
                style = TextStyle(fontFamily = PixelFont, fontSize = size, color = Color.Black,
                    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = align, lineHeight = size * 1.2),
                maxLines = maxLines, overflow = TextOverflow.Ellipsis
            )
        }
        BasicText(
            text,
            style = TextStyle(fontFamily = PixelFont, fontSize = size, color = color,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = align, lineHeight = size * 1.2),
            maxLines = maxLines, overflow = TextOverflow.Ellipsis
        )
    }
}

/** Panel con borde doble estilo retro. */
@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    color: Color = Pal.panel,
    padding: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .border(2.dp, Pal.edge)
            .padding(2.dp)
            .border(2.dp, Pal.panelLight)
            .background(color)
            .padding(padding),
        content = content
    )
}

@Composable
fun PixelButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Pal.button,
    icon: String? = null,
    size: TextUnit = 15.sp,
    sub: String? = null,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val c = if (enabled) color else Color(0xFF333C57)
    val shade = darker(c)
    Box(
        modifier
            .clickable(source, indication = null, enabled = enabled) { onClick() }
            .border(2.dp, Pal.edge)
            .background(shade)
            .padding(bottom = if (pressed) 0.dp else 3.dp)
            .background(c)
            .padding(horizontal = 8.dp, vertical = 7.dp)
            .offset(y = if (pressed) 1.dp else 0.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                Sprite(icon, Modifier.size(22.dp))
                Spacer(Modifier.width(6.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PText(text, size = size, bold = true, color = if (enabled) Pal.text else Pal.dim,
                    align = TextAlign.Center, shadow = enabled)
                if (sub != null) PText(sub, size = 11.sp, color = if (enabled) Pal.gold else Pal.dim, align = TextAlign.Center)
            }
        }
    }
}

private fun darker(c: Color) = Color(c.red * 0.6f, c.green * 0.6f, c.blue * 0.6f, 1f)

/** Barra de vida, PM, experiencia o energía. */
@Composable
fun Bar(
    value: Int,
    max: Int,
    color: Color,
    modifier: Modifier = Modifier,
    light: Color = color,
    label: String? = null,
    height: Dp = 14.dp,
    extra: Int = 0,
    extraColor: Color = Color(0xFF73EFF7)
) {
    val frac by animateFloatAsState(
        if (max <= 0) 0f else (value.toFloat() / max).coerceIn(0f, 1f), tween(350), label = "bar"
    )
    val extraFrac = if (max <= 0) 0f else (extra.toFloat() / max).coerceIn(0f, 1f - frac)
    Box(
        modifier
            .height(height)
            .border(2.dp, Pal.edge)
            .background(Color(0xFF14161F))
    ) {
        Row(Modifier.fillMaxHeight()) {
            if (frac > 0f) {
                Column(Modifier.fillMaxHeight().weight(frac.coerceAtLeast(0.0001f))) {
                    Box(Modifier.fillMaxWidth().height(height / 3).background(light))
                    Box(Modifier.fillMaxWidth().weight(1f).background(color))
                }
            }
            if (extraFrac > 0f) Box(Modifier.fillMaxHeight().weight(extraFrac).background(extraColor))
            val rest = 1f - frac - extraFrac
            if (rest > 0.0001f) Spacer(Modifier.weight(rest))
        }
        if (label != null) {
            PText(label, Modifier.align(Alignment.Center), size = (height.value * 0.72f).sp, bold = true, shadow = true)
        }
    }
}

@Composable
fun StatusChips(statuses: Map<Status, Int>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        statuses.forEach { (s, t) ->
            Box(
                Modifier.border(1.dp, Pal.edge).background(Color(s.color)).padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                PText("${s.label} $t", size = 10.sp, color = Color(0xFF1A1C2C), bold = true)
            }
        }
    }
}

@Composable
fun ItemIcon(item: Item, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .border(2.dp, Color(item.rarity.color))
            .background(Color(0xFF14161F))
            .padding(3.dp)
    ) {
        Sprite(item.kind, Modifier.matchParentSize(), recolor = itemRecolor(item))
    }
}

@Composable
fun GoldLabel(amount: Int, modifier: Modifier = Modifier, size: TextUnit = 16.sp) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Sprite("i_coin", Modifier.size((size.value * 1.3f).dp))
        Spacer(Modifier.width(4.dp))
        PText("$amount", size = size, color = Pal.gold, bold = true, shadow = true)
    }
}

/** Encabezado de pantalla con botón para regresar. */
@Composable
fun ScreenHeader(title: String, gold: Int?, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelButton("<", Modifier.width(48.dp), color = Pal.panelLight) { onBack() }
        Spacer(Modifier.width(10.dp))
        PText(title, Modifier.weight(1f), size = 22.sp, bold = true, shadow = true)
        if (gold != null) GoldLabel(gold)
    }
}

@Composable
fun BoxScope.Toast(text: String?, onDone: () -> Unit) {
    if (text == null) return
    androidx.compose.runtime.LaunchedEffect(text) {
        kotlinx.coroutines.delay(2600)
        onDone()
    }
    Box(Modifier.align(Alignment.TopCenter).padding(top = 70.dp, start = 20.dp, end = 20.dp)) {
        PixelPanel(color = Color(0xFF333C57)) {
            PText(text, size = 14.sp, align = TextAlign.Center)
        }
    }
}
