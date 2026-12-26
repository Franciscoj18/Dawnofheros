package com.francisco.dawn.game

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/** Crea objetos al azar según su nivel y rareza. */
object Loot {

    private data class Material(val minTier: Int, val name: String, val tint: Long)

    private val materials = listOf(
        Material(1, "de madera", 0xFFA0522D),
        Material(4, "de bronce", 0xFFE0A040),
        Material(8, "de hierro", 0xFF94B0C2),
        Material(14, "de acero", 0xFFF4F4F4),
        Material(21, "de cristal", 0xFF73EFF7),
        Material(30, "carmesí", 0xFFEF7D57),
        Material(42, "del abismo", 0xFFC27ADF),
        Material(56, "celestial", 0xFFFFCD75)
    )

    private data class Kind(
        val slot: Slot, val icon: String, val noun: String, val atk: Double = 0.0, val def: Double = 0.0,
        val hp: Double = 0.0, val mp: Double = 0.0, val mag: Double = 0.0, val legend: String
    )

    private val kinds = listOf(
        Kind(Slot.ARMA, "i_sword", "Espada", atk = 1.0, legend = "Filo del Amanecer"),
        Kind(Slot.ARMA, "i_axe", "Hacha", atk = 1.18, legend = "Hacha del Titán"),
        Kind(Slot.ARMA, "i_spear", "Lanza", atk = 1.05, hp = 0.3, legend = "Lanza Solar"),
        Kind(Slot.ARMA, "i_dagger", "Daga", atk = 0.85, legend = "Colmillo de Sombra"),
        Kind(Slot.ARMA, "i_mace", "Maza", atk = 0.95, def = 0.3, legend = "Martillo del Juicio"),
        Kind(Slot.ARMA, "i_staff", "Bastón", atk = 0.45, mag = 1.2, mp = 0.5, legend = "Báculo Estelar"),
        Kind(Slot.ARMADURA, "i_armor", "Peto", def = 1.0, hp = 1.0, legend = "Égida del Alba"),
        Kind(Slot.ARMADURA, "i_armor", "Cota", def = 0.85, hp = 1.25, legend = "Manto del Guardián"),
        Kind(Slot.ARMADURA, "i_armor", "Túnica", def = 0.6, hp = 0.7, mp = 1.0, mag = 0.5, legend = "Túnica Arcana"),
        Kind(Slot.CASCO, "i_helmet", "Yelmo", def = 1.0, hp = 1.0, legend = "Corona del Héroe"),
        Kind(Slot.CASCO, "i_helmet", "Capucha", def = 0.6, hp = 0.6, mp = 1.0, legend = "Capucha del Sabio"),
        Kind(Slot.AMULETO, "i_amulet", "Amuleto", mag = 1.0, mp = 1.0, legend = "Corazón de Fénix"),
        Kind(Slot.AMULETO, "i_amulet", "Talismán", hp = 1.0, mp = 0.6, mag = 0.5, legend = "Ojo del Destino")
    )

    private fun material(tier: Int) = materials.last { tier >= it.minTier }

    /** Rareza al azar. [bonus] mueve la probabilidad hacia lo raro (suerte, élites, jefes). */
    fun rollRarity(rng: Random, bonus: Int = 0, minRarity: Rarity = Rarity.COMUN): Rarity {
        val roll = rng.nextInt(1000) + bonus * 10
        val r = when {
            roll >= 975 -> Rarity.LEGENDARIO
            roll >= 860 -> Rarity.EPICO
            roll >= 580 -> Rarity.RARO
            else -> Rarity.COMUN
        }
        return if (r.ordinal < minRarity.ordinal) minRarity else r
    }

    private fun affixValue(a: Affix, t: Int, rng: Random): Int {
        val base = when (a) {
            Affix.HP -> 4 + 2.0 * t
            Affix.MP -> 3 + 1.0 * t
            Affix.ATK -> 1 + t / 2.0
            Affix.MAG -> 1 + t / 2.0
            Affix.DEF -> 1 + t / 3.0
            Affix.SPD -> 1 + t / 6.0
            Affix.CRIT -> min(8.0, 2 + t / 10.0)
            Affix.ROBO -> min(8.0, 3 + t / 15.0)
            Affix.QUEMAR -> min(20.0, 8 + t / 8.0)
            Affix.ORO -> min(30.0, 8 + t / 5.0)
            Affix.ENERGIA -> min(30.0, 10 + t / 5.0)
        }
        return max(1, (base * (0.8 + rng.nextDouble() * 0.4)).toInt())
    }

    fun generate(id: Long, tier: Int, rarity: Rarity, rng: Random, slot: Slot? = null): Item {
        val t = max(1, tier)
        val pool = if (slot == null) kinds else kinds.filter { it.slot == slot }
        val k = pool[rng.nextInt(pool.size)]
        val m = rarity.mult * (0.92 + rng.nextDouble() * 0.16)
        val mat = material(t)
        fun s(f: Double, base: Double, per: Double) = if (f == 0.0) 0 else max(1, (f * (base + per * t) * m).toInt())
        val atk = s(k.atk, 2.0, 1.5)
        val def = s(k.def, 1.0, if (k.slot == Slot.CASCO) 0.5 else 0.9)
        val hp = s(k.hp, 5.0, if (k.slot == Slot.CASCO) 1.5 else 3.0)
        val mp = s(k.mp, 3.0, 1.0)
        val mag = s(k.mag, 2.0, 1.3)

        val possible = Affix.entries.shuffled(rng).take(rarity.affixes)
        val affixes = possible.associateWith { affixValue(it, t, rng) }.toMutableMap()
        if (k.icon == "i_dagger" && Affix.CRIT !in affixes) affixes[Affix.CRIT] = affixValue(Affix.CRIT, t, rng)

        val name = if (rarity == Rarity.LEGENDARIO) k.legend else "${k.noun} ${mat.name}"
        val tint = if (rarity == Rarity.LEGENDARIO) 0xFFFFCD75 else mat.tint
        return Item(
            id = id, slot = k.slot, kind = k.icon, name = name, tier = t, rarity = rarity,
            baseAtk = atk, baseDef = def, baseHp = hp, baseMp = mp, baseMag = mag,
            affixes = affixes, tint = tint
        )
    }

    /** Precio en la tienda. */
    fun price(item: Item) = ((25 + item.tier * 9) * (item.rarity.ordinal + 1.0).pow(1.5)).toInt()
}
