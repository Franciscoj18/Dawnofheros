package com.francisco.dawn.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.francisco.dawn.game.GameState
import com.francisco.dawn.game.Item
import com.francisco.dawn.game.Slot
import kotlin.math.min

/** Lee assets/sprites.txt y convierte cada dibujo en una imagen, con recoloreo opcional. */
object SpriteBank {
    private class Def(val w: Int, val h: Int, val rows: List<String>)

    private val palette = HashMap<Char, Long>()
    private val defs = HashMap<String, Def>()
    private val cache = HashMap<String, ImageBitmap>()
    private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        var mode = ""
        var cur: Pair<String, Def>? = null
        val rows = mutableListOf<String>()
        fun flush() {
            cur?.let { (n, d) -> defs[n] = Def(d.w, d.h, rows.toList()) }
            rows.clear()
        }
        context.assets.open("sprites.txt").bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (raw in lines) {
                val line = raw.trimEnd()
                if (line.isEmpty() || line.startsWith("#")) continue
                when {
                    line.startsWith("@palette") -> { flush(); cur = null; mode = "pal" }
                    line.startsWith("@sprite") -> {
                        flush()
                        val p = line.split(" ").filter { it.isNotBlank() }
                        cur = p[1] to Def(p[2].toInt(), p[3].toInt(), emptyList())
                        mode = "spr"
                    }
                    mode == "pal" -> {
                        val p = line.split(" ").filter { it.isNotBlank() }
                        palette[p[0][0]] = 0xFF000000 or p[1].removePrefix("#").toLong(16)
                    }
                    mode == "spr" -> rows.add(line)
                }
            }
        }
        flush()
        loaded = true
    }

    fun has(name: String) = defs.containsKey(name)

    fun size(name: String): IntSize = defs[name]?.let { IntSize(it.w, it.h) } ?: IntSize(16, 16)

    fun get(name: String, recolor: Map<Char, Long> = emptyMap()): ImageBitmap {
        val key = name + recolor.entries.sortedBy { it.key }.joinToString { "${it.key}${it.value}" }
        return cache.getOrPut(key) {
            val d = defs[name] ?: Def(1, 1, listOf("."))
            val px = IntArray(d.w * d.h)
            for (y in 0 until d.h) {
                val r = d.rows.getOrElse(y) { "" }
                for (x in 0 until d.w) {
                    val ch = r.getOrElse(x) { '.' }
                    if (ch == '.') continue
                    val c = recolor[ch] ?: palette[ch] ?: continue
                    px[y * d.w + x] = c.toInt()
                }
            }
            Bitmap.createBitmap(px, d.w, d.h, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
    }
}

/** Dibuja un sprite en pixel art, escalado sin suavizar y centrado. */
@Composable
fun Sprite(
    name: String,
    modifier: Modifier = Modifier,
    recolor: Map<Char, Long> = emptyMap(),
    flip: Boolean = false,
    filter: ColorFilter? = null,
    alpha: Float = 1f
) {
    val bmp = remember(name, recolor) { SpriteBank.get(name, recolor) }
    Canvas(modifier) {
        val s = min(size.width / bmp.width, size.height / bmp.height)
        val w = (bmp.width * s).toInt()
        val h = (bmp.height * s).toInt()
        val ox = ((size.width - w) / 2).toInt()
        val oy = ((size.height - h) / 2).toInt()
        scale(if (flip) -1f else 1f, 1f, pivot = Offset(size.width / 2, size.height / 2)) {
            drawImage(
                bmp, srcOffset = IntOffset.Zero, srcSize = IntSize(bmp.width, bmp.height),
                dstOffset = IntOffset(ox, oy), dstSize = IntSize(w, h),
                filterQuality = FilterQuality.None, colorFilter = filter, alpha = alpha
            )
        }
    }
}

fun darker(c: Long, f: Double = 0.62): Long {
    val r = ((c shr 16 and 0xFF) * f).toLong()
    val g = ((c shr 8 and 0xFF) * f).toLong()
    val b = ((c and 0xFF) * f).toLong()
    return 0xFF000000 or (r shl 16) or (g shl 8) or b
}

/** Colores del héroe según su equipo: armadura, casco y filo del arma. */
fun heroRecolor(state: GameState): Map<Char, Long> {
    val m = HashMap<Char, Long>()
    state.equippedIn(Slot.ARMADURA)?.let { m['a'] = it.tint; m['A'] = darker(it.tint) }
    state.equippedIn(Slot.CASCO)?.let { m['e'] = it.tint; m['E'] = darker(it.tint) }
        ?: run { m['e'] = 0xFF6B3E26; m['E'] = 0xFF4A2A1A }   // sin casco: pelo café
    state.equippedIn(Slot.ARMA)?.let { m['x'] = it.tint; m['X'] = darker(it.tint) }
    return m
}

fun itemRecolor(item: Item): Map<Char, Long> = mapOf(
    'x' to item.tint, 'X' to darker(item.tint),
    'a' to item.tint, 'A' to darker(item.tint),
    'e' to item.tint, 'E' to darker(item.tint)
)
