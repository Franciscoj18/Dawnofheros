package com.francisco.dawn.game

import kotlin.math.min

/** Datos permanentes del héroe (se guardan). */
data class HeroData(
    val level: Int = 1,
    val xp: Int = 0,
    val attrs: Map<Attr, Int> = Attr.entries.associateWith { 3 },
    val freePoints: Int = 0,
    val trained: Int = 0          // veces que se ha entrenado con oro
) {
    fun attr(a: Attr) = attrs[a] ?: 0
}

fun xpToNext(level: Int) = 20 + 12 * level + 2 * level * level

/** Lo que cuesta entrenar un atributo con oro (sube con cada entrenamiento). */
fun trainCost(trained: Int) = (60 * Math.pow(1.16, trained.toDouble())).toInt()

/** Estadísticas finales del héroe con su equipo. */
data class HeroStats(
    val maxHp: Int,
    val maxMp: Int,
    val atk: Int,
    val def: Int,
    val mag: Int,
    val spd: Int,
    val crit: Int,       // % de crítico extra
    val dodge: Int,      // % de esquiva
    val luck: Int,       // % de tirar dos dados y quedarte con el mejor
    val lifesteal: Int,  // % del daño físico que recuperas
    val burn: Int,       // % de quemar al atacar
    val goldBonus: Int,  // % de oro extra
    val energyBonus: Int // % de energía de invocación extra
)

fun computeStats(h: HeroData, equipped: Collection<Item>): HeroStats {
    val fue = h.attr(Attr.FUE)
    val vit = h.attr(Attr.VIT)
    val mag = h.attr(Attr.MAG)
    val agi = h.attr(Attr.AGI)
    val sue = h.attr(Attr.SUE)
    fun aff(a: Affix) = equipped.sumOf { it.affixes[a] ?: 0 }
    val lv = h.level
    return HeroStats(
        maxHp = 40 + 8 * lv + 10 * vit + equipped.sumOf { it.hp },
        maxMp = 10 + 2 * lv + 4 * mag + equipped.sumOf { it.mp },
        atk = 4 + 2 * fue + lv + equipped.sumOf { it.atk },
        def = 2 + vit + lv / 2 + equipped.sumOf { it.def },
        mag = 4 + 2 * mag + lv + equipped.sumOf { it.mag },
        spd = 5 + agi + aff(Affix.SPD),
        crit = min(50, 3 + sue + aff(Affix.CRIT)),
        dodge = min(30, (agi * 0.6).toInt()),
        luck = min(60, sue * 2),
        lifesteal = min(25, aff(Affix.ROBO)),
        burn = min(40, aff(Affix.QUEMAR)),
        goldBonus = sue * 2 + aff(Affix.ORO),
        energyBonus = aff(Affix.ENERGIA)
    )
}
