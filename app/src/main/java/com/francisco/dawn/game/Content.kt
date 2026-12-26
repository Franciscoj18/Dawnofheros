package com.francisco.dawn.game

// ============================================================== hechizos

enum class SpellKind { DANO, CURA, ESCUDO, DRENAR, PURIFICAR }

data class Spell(
    val id: String, val name: String, val level: Int, val mp: Int,
    val power: Double, val element: Element, val kind: SpellKind,
    val status: Status? = null, val chance: Int = 0, val turns: Int = 0,
    val desc: String
)

val SPELLS = listOf(
    Spell("fuego", "Bola de fuego", 1, 5, 1.4, Element.FUEGO, SpellKind.DANO, Status.QUEMADURA, 25, 3,
        "Daño de fuego. Puede quemar."),
    Spell("curar", "Curar", 1, 6, 0.30, Element.SAGRADO, SpellKind.CURA,
        desc = "Recupera 30% de vida más tu poder mágico."),
    Spell("escarcha", "Escarcha", 3, 7, 1.3, Element.HIELO, SpellKind.DANO, Status.LENTO, 40, 2,
        "Daño de hielo. Puede volver lento al enemigo."),
    Spell("rayo", "Rayo", 5, 9, 1.9, Element.RAYO, SpellKind.DANO, Status.ATURDIDO, 15, 1,
        "Mucho daño eléctrico. Puede aturdir."),
    Spell("barrera", "Barrera", 7, 8, 0.40, Element.SAGRADO, SpellKind.ESCUDO, Status.ESCUDO, 100, 3,
        "Escudo que absorbe 40% de tu vida máxima."),
    Spell("purificar", "Purificar", 8, 6, 0.0, Element.SAGRADO, SpellKind.PURIFICAR, Status.REGEN, 100, 3,
        "Quita estados negativos y da regeneración."),
    Spell("drenar", "Drenar", 10, 10, 1.5, Element.SOMBRA, SpellKind.DRENAR,
        desc = "Daño de sombra. Te cura la mitad del daño."),
    Spell("luz", "Luz sagrada", 14, 14, 2.4, Element.SAGRADO, SpellKind.DANO,
        desc = "Gran daño sagrado. Ideal contra no-muertos y demonios."),
    Spell("meteoro", "Meteoro", 20, 22, 3.2, Element.FUEGO, SpellKind.DANO, Status.QUEMADURA, 100, 3,
        "Daño de fuego enorme y quemadura segura.")
)

// ============================================================== invocaciones

data class SummonDef(
    val id: String, val name: String, val sprite: String, val element: Element,
    val power: String, val risk: String, val baseCost: Int
)

val SUMMONS = listOf(
    SummonDef("salamandra", "Salamandra Ígnea", "salamander", Element.FUEGO,
        "Llamarada de fuego enorme y quema al enemigo.",
        "Las llamas te alcanzan: quedas quemado varios turnos.", 150),
    SummonDef("golem", "Gólem de Piedra", "golem", Element.FISICO,
        "Te da un escudo gigante y refleja parte del daño.",
        "Quedas pesado: pierdes velocidad y no puedes huir.", 150),
    SummonDef("espectro", "Espectro Vampírico", "specter", Element.SOMBRA,
        "Roba vida del enemigo y te la da.",
        "Maldición: curas la mitad y bajas tu defensa.", 200),
    SummonDef("dragon", "Dragón del Caos", "dragon", Element.CAOS,
        "El golpe más fuerte del juego.",
        "Gasta todos tus PM y puede volverse contra ti.", 250)
)

/** Lo que cuesta subir una invocación al siguiente nivel (máximo 5). */
fun summonUpgradeCost(def: SummonDef, level: Int) = (def.baseCost * level * level * 1.5).toInt()

// ============================================================== enemigos

enum class MoveKind { ATAQUE, CARGA, HECHIZO, MULTI, BUFF, DEBUFF, DRENAR, CURAR }

data class Move(
    val name: String,
    val kind: MoveKind,
    val power: Double = 1.0,
    val weight: Int = 1,
    val element: Element = Element.FISICO,
    val status: Status? = null,
    val chance: Int = 100,
    val turns: Int = 2,
    val status2: Status? = null,
    val onlyBelow: Double = 1.01,   // solo si la vida del enemigo está por debajo de esta fracción
    val onlyAbove: Double = -1.0,
    val once: Boolean = false
)

data class EnemyDef(
    val id: String,
    val name: String,
    val sprite: String,
    val recolor: Map<Char, Long> = emptyMap(),
    val hp: Double = 1.0, val atk: Double = 1.0, val def: Double = 1.0, val spd: Double = 1.0,
    val weak: Set<Element> = emptySet(),
    val resist: Set<Element> = emptySet(),
    val moves: List<Move>,
    val boss: Boolean = false,
    val elite: Boolean = false,
    val doubleBelow: Double = -1.0,   // actúa dos veces por turno con vida bajo esta fracción
    val intro: String = ""
)

private val atk = Move("Atacar", MoveKind.ATAQUE, 1.0, 5)

val ENEMIES: Map<String, EnemyDef> = listOf(
    // ---------------------------------------------------- Mundo 1: Bosque Susurrante
    EnemyDef("limo", "Limo verde", "slime", hp = 0.9, atk = 0.85, def = 0.8, spd = 0.7,
        weak = setOf(Element.FUEGO),
        moves = listOf(atk, Move("Salpicar ácido", MoveKind.ATAQUE, 0.8, 2, status = Status.VENENO, chance = 35, turns = 3))),
    EnemyDef("lobo", "Lobo gris", "wolf", hp = 0.85, atk = 1.05, spd = 1.3,
        moves = listOf(atk, Move("Desgarrar", MoveKind.ATAQUE, 1.3, 2),
            Move("Aullido", MoveKind.BUFF, weight = 1, status = Status.FURIA, turns = 2))),
    EnemyDef("hongo", "Hongo venenoso", "mushroom", hp = 1.0, atk = 0.8, spd = 0.6,
        weak = setOf(Element.FUEGO),
        moves = listOf(Move("Cabezazo", MoveKind.ATAQUE, 0.9, 4),
            Move("Esporas tóxicas", MoveKind.DEBUFF, 0.5, 3, status = Status.VENENO, turns = 3))),
    EnemyDef("lobo_alfa", "Lobo alfa", "wolf", mapOf('g' to 0xFF566C86, 'G' to 0xFF333C57, 'r' to 0xFFFF004D),
        hp = 1.6, atk = 1.25, spd = 1.4, elite = true,
        moves = listOf(atk, Move("Aullido", MoveKind.BUFF, weight = 1, status = Status.FURIA, turns = 2),
            Move("Embestida", MoveKind.CARGA, 2.4, 2))),
    EnemyDef("raiz", "Raíz Antigua", "treant", hp = 3.2, atk = 1.2, def = 1.3, spd = 0.7, boss = true,
        weak = setOf(Element.FUEGO), resist = setOf(Element.HIELO),
        intro = "El bosque entero cruje. ¡La Raíz Antigua despierta!",
        moves = listOf(Move("Ramazo", MoveKind.ATAQUE, 1.0, 4),
            Move("Enredadera", MoveKind.ATAQUE, 0.8, 2, status = Status.ATURDIDO, chance = 35, turns = 1),
            Move("Esporas", MoveKind.DEBUFF, 0.4, 2, status = Status.VENENO, turns = 3),
            Move("Savia curativa", MoveKind.CURAR, 0.12, 2, onlyBelow = 0.6),
            Move("Furia del bosque", MoveKind.CARGA, 2.6, 3, onlyBelow = 0.5))),

    // ---------------------------------------------------- Mundo 2: Cavernas de Cristal
    EnemyDef("murcielago", "Murciélago", "bat", hp = 0.75, atk = 0.9, spd = 1.5,
        weak = setOf(Element.RAYO),
        moves = listOf(Move("Mordisco", MoveKind.ATAQUE, 0.9, 4),
            Move("Chupar sangre", MoveKind.DRENAR, 1.0, 2),
            Move("Chillido", MoveKind.DEBUFF, 0.0, 1, status = Status.CEGUERA, chance = 70, turns = 2))),
    EnemyDef("esqueleto", "Esqueleto", "skeleton", hp = 1.0, atk = 1.1, def = 1.2,
        weak = setOf(Element.SAGRADO), resist = setOf(Element.SOMBRA),
        moves = listOf(Move("Tajo", MoveKind.ATAQUE, 1.0, 4), Move("Golpe óseo", MoveKind.ATAQUE, 1.3, 2),
            Move("Rearmarse", MoveKind.BUFF, 0.25, 1, status = Status.ESCUDO, turns = 2))),
    EnemyDef("arana", "Araña de cristal", "spider", hp = 0.9, atk = 1.0, spd = 1.1,
        weak = setOf(Element.FUEGO), resist = setOf(Element.HIELO),
        moves = listOf(Move("Picadura", MoveKind.ATAQUE, 0.9, 4, status = Status.VENENO, chance = 40, turns = 3),
            Move("Telaraña", MoveKind.DEBUFF, 0.0, 2, status = Status.LENTO, turns = 2))),
    EnemyDef("minero", "Minero maldito", "knight", mapOf('G' to 0xFFA0522D, 'd' to 0xFF6B3E26, 'o' to 0xFF73EFF7),
        hp = 1.7, atk = 1.3, def = 1.3, elite = true,
        moves = listOf(Move("Picazo", MoveKind.ATAQUE, 1.0, 4),
            Move("Romper armadura", MoveKind.DEBUFF, 0.6, 2, status = Status.VULNERABLE, turns = 2),
            Move("Golpe sísmico", MoveKind.CARGA, 2.4, 2))),
    EnemyDef("golem_cristal", "Gólem de Cristal", "golem", hp = 3.2, atk = 1.25, def = 1.8, spd = 0.5, boss = true,
        weak = setOf(Element.RAYO), resist = setOf(Element.FISICO),
        intro = "Las paredes vibran. ¡El Gólem de Cristal bloquea la salida!",
        moves = listOf(Move("Puñetazo", MoveKind.ATAQUE, 1.0, 4),
            Move("Coraza espejo", MoveKind.BUFF, 0.0, 2, status = Status.REFLEJO, turns = 2),
            Move("Puño sísmico", MoveKind.CARGA, 2.7, 3),
            Move("Lluvia de fragmentos", MoveKind.HECHIZO, 1.4, 3, Element.FISICO,
                status = Status.VULNERABLE, turns = 2, onlyBelow = 0.5))),

    // ---------------------------------------------------- Mundo 3: Desierto Carmesí
    EnemyDef("escorpion", "Escorpión", "scorpion", hp = 0.95, atk = 1.1,
        weak = setOf(Element.HIELO),
        moves = listOf(Move("Pinza", MoveKind.ATAQUE, 1.0, 4),
            Move("Aguijón", MoveKind.ATAQUE, 0.8, 3, status = Status.VENENO, chance = 60, turns = 3))),
    EnemyDef("momia", "Momia", "skeleton", mapOf('w' to 0xFFE8D8A8, 'k' to 0xFF6B3E26),
        hp = 1.25, atk = 1.0, spd = 0.7, weak = setOf(Element.FUEGO, Element.SAGRADO),
        moves = listOf(Move("Golpe", MoveKind.ATAQUE, 1.0, 4),
            Move("Vendas", MoveKind.DEBUFF, 0.5, 2, status = Status.LENTO, turns = 2),
            Move("Maldición antigua", MoveKind.DEBUFF, 0.0, 1, status = Status.MALDICION, turns = 3))),
    EnemyDef("bandido", "Bandido", "knight", mapOf('G' to 0xFFC88A5D, 'd' to 0xFFB13E53, 'o' to 0xFFFFCD75),
        hp = 0.95, atk = 1.2, spd = 1.3,
        moves = listOf(Move("Tajo", MoveKind.ATAQUE, 1.0, 4),
            Move("Arena a los ojos", MoveKind.DEBUFF, 0.3, 2, status = Status.CEGUERA, turns = 2),
            Move("Puñalada", MoveKind.ATAQUE, 1.4, 1))),
    EnemyDef("chacal", "Chacal rabioso", "wolf", mapOf('g' to 0xFFE0A040, 'G' to 0xFFA0522D, 'r' to 0xFFFF004D),
        hp = 1.6, atk = 1.3, spd = 1.5, elite = true,
        moves = listOf(atk, Move("Frenesí", MoveKind.MULTI, 0.65, 3),
            Move("Embestida", MoveKind.CARGA, 2.4, 2))),
    EnemyDef("faraon", "Faraón Maldito", "pharaoh", hp = 3.4, atk = 1.2, def = 1.2, spd = 0.9, boss = true,
        weak = setOf(Element.SAGRADO), resist = setOf(Element.FUEGO),
        intro = "Una risa seca sale del sarcófago. ¡El Faraón Maldito se levanta!",
        moves = listOf(Move("Cetro", MoveKind.ATAQUE, 1.0, 3),
            Move("Plaga", MoveKind.DEBUFF, 0.5, 2, status = Status.VENENO, turns = 3, status2 = Status.DEBIL),
            Move("Juicio del sol", MoveKind.CARGA, 2.6, 3, Element.FUEGO),
            Move("Tormenta de arena", MoveKind.HECHIZO, 1.5, 2, status = Status.CEGUERA, turns = 2, onlyBelow = 0.6),
            Move("Resurrección", MoveKind.CURAR, 0.25, 9, onlyBelow = 0.3, once = true))),

    // ---------------------------------------------------- Mundo 4: Ciudadela del Abismo
    EnemyDef("ojo", "Ojo del vacío", "eye", hp = 0.85, atk = 1.0,
        weak = setOf(Element.SAGRADO),
        moves = listOf(Move("Rayo ocular", MoveKind.HECHIZO, 1.1, 4, Element.SOMBRA),
            Move("Mirada paralizante", MoveKind.DEBUFF, 0.3, 1, status = Status.ATURDIDO, chance = 35, turns = 1))),
    EnemyDef("caballero", "Caballero oscuro", "knight", hp = 1.3, atk = 1.25, def = 1.5,
        weak = setOf(Element.SAGRADO, Element.RAYO),
        moves = listOf(Move("Tajo oscuro", MoveKind.ATAQUE, 1.0, 4),
            Move("Guardia", MoveKind.BUFF, 0.25, 1, status = Status.ESCUDO, turns = 2),
            Move("Ejecución", MoveKind.CARGA, 2.4, 2))),
    EnemyDef("sabueso", "Sabueso infernal", "wolf", mapOf('g' to 0xFFB13E53, 'G' to 0xFF5D275D, 'r' to 0xFFFFCD75),
        hp = 1.0, atk = 1.25, spd = 1.4, weak = setOf(Element.HIELO), resist = setOf(Element.FUEGO),
        moves = listOf(Move("Mordisco ígneo", MoveKind.ATAQUE, 1.0, 4, status = Status.QUEMADURA, chance = 35, turns = 3),
            Move("Aliento de fuego", MoveKind.HECHIZO, 1.3, 2, Element.FUEGO))),
    EnemyDef("limo_abisal", "Limo abisal", "slime", mapOf('L' to 0xFF7B3FA0, 'l' to 0xFFC27ADF, 'D' to 0xFF5D275D),
        hp = 2.0, atk = 1.2, elite = true, weak = setOf(Element.SAGRADO, Element.FUEGO),
        moves = listOf(Move("Absorber", MoveKind.DRENAR, 1.0, 3),
            Move("Dividirse", MoveKind.BUFF, 0.0, 1, status = Status.REGEN, turns = 3),
            Move("Aplastar", MoveKind.CARGA, 2.5, 2))),
    EnemyDef("abismo", "Señor del Abismo", "demon", hp = 3.8, atk = 1.35, def = 1.4, spd = 1.0, boss = true,
        weak = setOf(Element.SAGRADO), resist = setOf(Element.SOMBRA, Element.CAOS), doubleBelow = 0.5,
        intro = "La oscuridad toma forma. ¡El Señor del Abismo te estaba esperando!",
        moves = listOf(Move("Garra", MoveKind.ATAQUE, 1.0, 3),
            Move("Sello del vacío", MoveKind.DEBUFF, 0.0, 2, status = Status.SELLADO, turns = 3),
            Move("Llamarada abisal", MoveKind.HECHIZO, 1.5, 2, Element.CAOS, status = Status.QUEMADURA, chance = 60, turns = 3),
            Move("Aniquilación", MoveKind.CARGA, 2.8, 2),
            Move("Drenar alma", MoveKind.DRENAR, 1.2, 2, onlyBelow = 0.5)))
).associateBy { it.id }

// ============================================================== mundos

data class World(
    val index: Int,
    val name: String,
    val desc: String,
    val enemies: List<String>,
    val elite: String,
    val boss: String,
    val bg: Long,        // fondo
    val tile: Long,      // casillas
    val accent: Long
)

val WORLDS = listOf(
    World(0, "Bosque Susurrante", "Árboles viejos, limos y lobos hambrientos.",
        listOf("limo", "lobo", "hongo"), "lobo_alfa", "raiz", 0xFF16261C, 0xFF2D4A33, 0xFFA7F070),
    World(1, "Cavernas de Cristal", "Túneles brillantes llenos de huesos y telarañas.",
        listOf("murcielago", "esqueleto", "arana"), "minero", "golem_cristal", 0xFF141B2E, 0xFF263A5C, 0xFF73EFF7),
    World(2, "Desierto Carmesí", "Arena roja, tumbas y bandidos sin piedad.",
        listOf("escorpion", "momia", "bandido"), "chacal", "faraon", 0xFF2E1A14, 0xFF5C3826, 0xFFFFCD75),
    World(3, "Ciudadela del Abismo", "El origen de la oscuridad. Nadie ha vuelto.",
        listOf("ojo", "caballero", "sabueso"), "limo_abisal", "abismo", 0xFF1A1024, 0xFF3A2450, 0xFFC27ADF)
)

/** Nivel de los enemigos según mundo, vuelta del tablero y ciclo de dificultad. */
fun enemyLevel(world: Int, lap: Int, cycle: Int) = 1 + world * 6 + (lap - 1) * 2 + cycle * 26

const val LAPS_PER_RUN = 3
