package com.francisco.dawn.game

/** Atributos que el jugador reparte al subir de nivel o entrenando con oro. */
enum class Attr(val label: String, val short: String, val desc: String) {
    FUE("Fuerza", "FUE", "Más ataque físico"),
    VIT("Vitalidad", "VIT", "Más vida y defensa"),
    MAG("Magia", "MAG", "Más poder mágico y PM"),
    AGI("Agilidad", "AGI", "Más velocidad y esquiva"),
    SUE("Suerte", "SUE", "Mejores dados, críticos y botín")
}

enum class Element(val label: String) {
    FISICO("Físico"), FUEGO("Fuego"), HIELO("Hielo"), RAYO("Rayo"),
    SOMBRA("Sombra"), SAGRADO("Sagrado"), CAOS("Caos")
}

/** Estados alterados. Los positivos se marcan con [good]. */
enum class Status(val label: String, val good: Boolean, val color: Long) {
    QUEMADURA("Quemadura", false, 0xFFEF7D57),
    VENENO("Veneno", false, 0xFF38B764),
    ATURDIDO("Aturdido", false, 0xFFFFCD75),
    LENTO("Lento", false, 0xFF41A6F6),
    DEBIL("Débil", false, 0xFF94B0C2),
    VULNERABLE("Vulnerable", false, 0xFFB13E53),
    MALDICION("Maldición", false, 0xFF7B3FA0),
    PESADO("Pesado", false, 0xFF566C86),
    CEGUERA("Ceguera", false, 0xFF333C57),
    SELLADO("Sellado", false, 0xFF5D275D),
    ESCUDO("Escudo", true, 0xFF73EFF7),
    REGEN("Regeneración", true, 0xFFA7F070),
    FURIA("Furia", true, 0xFFEF7D57),
    REFLEJO("Reflejo", true, 0xFFC27ADF)
}

enum class Slot(val label: String) {
    ARMA("Arma"), ARMADURA("Armadura"), CASCO("Casco"), AMULETO("Amuleto")
}

enum class Rarity(val label: String, val color: Long, val mult: Double, val affixes: Int) {
    COMUN("Común", 0xFFB0B8C4, 1.0, 0),
    RARO("Raro", 0xFF41A6F6, 1.25, 1),
    EPICO("Épico", 0xFFC27ADF, 1.55, 2),
    LEGENDARIO("Legendario", 0xFFFFCD75, 1.9, 3)
}

/** Bonificaciones extra que pueden tener los objetos raros o mejores. */
enum class Affix(val label: String, val percent: Boolean) {
    HP("Vida", false), MP("PM", false), ATK("Ataque", false), MAG("Poder mágico", false),
    DEF("Defensa", false), SPD("Velocidad", false), CRIT("Crítico", true),
    ROBO("Robo de vida", true), QUEMAR("Prob. de quemar", true),
    ORO("Oro extra", true), ENERGIA("Energía de invocación", true)
}

data class Item(
    val id: Long,
    val slot: Slot,
    val kind: String,          // sprite del ícono: i_sword, i_axe, ...
    val name: String,
    val tier: Int,             // nivel del objeto
    val rarity: Rarity,
    val baseAtk: Int = 0,
    val baseDef: Int = 0,
    val baseHp: Int = 0,
    val baseMp: Int = 0,
    val baseMag: Int = 0,
    val affixes: Map<Affix, Int> = emptyMap(),
    val upgrade: Int = 0,      // +0 a +10 en la forja
    val tint: Long = 0xFF94B0C2  // color del material (filo, armadura, casco)
) {
    private fun up(v: Int) = if (v == 0) 0 else (v * (1.0 + 0.12 * upgrade)).toInt().coerceAtLeast(v + upgrade)
    val atk get() = up(baseAtk) + (affixes[Affix.ATK] ?: 0)
    val def get() = up(baseDef) + (affixes[Affix.DEF] ?: 0)
    val hp get() = up(baseHp) + (affixes[Affix.HP] ?: 0)
    val mp get() = up(baseMp) + (affixes[Affix.MP] ?: 0)
    val mag get() = up(baseMag) + (affixes[Affix.MAG] ?: 0)
    val displayName get() = if (upgrade > 0) "$name +$upgrade" else name

    /** Valor aproximado para comparar objetos. */
    val score get() = atk * 3 + def * 3 + hp + mp + mag * 3 +
        affixes.entries.sumOf { (a, v) -> if (a.percent) v * 3 else v * 2 }

    val sellPrice get() = (8 + tier * 4) * (rarity.ordinal + 1) + upgrade * 15
    val upgradeCost get() = (40 * (upgrade + 1) * (1 + tier / 5.0) * (rarity.ordinal + 1)).toInt()
}

/** Consumibles que se compran en la tienda y se usan en batalla o en el tablero. */
enum class Consumable(
    val label: String, val icon: String, val price: Int, val desc: String,
    val inBattle: Boolean, val onBoard: Boolean, val max: Int = 9
) {
    POCION("Poción", "i_potion", 30, "Recupera 40% de vida", true, true),
    HIPOCION("Hi-Poción", "i_hipotion", 90, "Recupera 80% de vida", true, true),
    ETER("Éter", "i_ether", 40, "Recupera 50% de PM", true, true),
    PANACEA("Panacea", "i_antidote", 25, "Cura todos los estados negativos", true, true),
    BOMBA("Bomba", "i_bomb", 60, "Daño fijo grande (menos a jefes)", true, false),
    TONICO("Tónico de furia", "i_tonic", 45, "Ataque +30% por 3 turnos", true, false),
    CARGA("Cristal de energía", "i_energy", 120, "Llena la energía de invocación", true, false),
    DADO("Dado trucado", "i_dice", 50, "En el tablero, eliges cuánto avanzar", false, true),
    FENIX("Pluma de fénix", "i_feather", 300, "Te revive una vez con 30% de vida", false, false, 1)
}
