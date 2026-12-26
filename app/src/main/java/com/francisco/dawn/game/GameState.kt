package com.francisco.dawn.game

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Screen { CAMP, INVENTORY, TRAIN, SHOP, SUMMONS, WORLDS, BOARD, BATTLE, SUMMARY }

/** Una decisión en el tablero (evento, cofre, mercader…). */
data class BoardEvent(
    val icon: String,
    val title: String,
    val text: String,
    val options: List<Pair<String, () -> Unit>>,
    val shop: Boolean = false
)

data class Reward(
    val xp: Int,
    val gold: Int,
    val item: Item?,
    val consumable: Consumable?,
    val levelsGained: Int,
    val boss: Boolean
)

data class RunSummary(
    val title: String,
    val text: String,
    val gold: Int,
    val xp: Int,
    val kills: Int,
    val items: Int,
    val lostGold: Int,
    val victory: Boolean
)

/** Todo el estado del juego y sus acciones. La interfaz solo lee de aquí y llama funciones. */
class GameState(context: Context) {
    private val prefs = context.getSharedPreferences("dawn", Context.MODE_PRIVATE)
    private val rng = Random(System.nanoTime())

    var save by mutableStateOf(load())
        private set
    var screen by mutableStateOf(Screen.CAMP)
    var inventoryFilter by mutableStateOf<Slot?>(null)
    var battle by mutableStateOf<Battle?>(null)
        private set
    var battleId by mutableIntStateOf(0)
        private set
    var boardEvent by mutableStateOf<BoardEvent?>(null)
        private set
    var reward by mutableStateOf<Reward?>(null)
        private set
    var summary by mutableStateOf<RunSummary?>(null)
        private set
    var message by mutableStateOf("")
        private set
    var toast by mutableStateOf<String?>(null)

    /** La interfaz conecta aquí los sonidos. */
    var sfx: (String) -> Unit = {}

    private var battleKind = TileType.BATALLA
    private var battleGoldMult = 1.0

    init {
        if (save.items.isEmpty()) newGame()
        if (save.shop.isEmpty()) refreshShop(free = true)
        if (save.run != null) {
            screen = Screen.BOARD
            message = "Continúas tu aventura."
        }
    }

    // ================================================================= guardado

    private fun load(): SaveData = try {
        prefs.getString("save", null)?.let { SaveJson.read(it) } ?: SaveData()
    } catch (_: Exception) {
        SaveData()
    }

    private fun update(f: (SaveData) -> SaveData) {
        save = f(save)
        prefs.edit().putString("save", SaveJson.write(save)).apply()
    }

    private fun newId(): Long {
        val id = save.nextId
        save = save.copy(nextId = id + 1)
        return id
    }

    private fun newGame() {
        var s = SaveData()
        save = s
        val sword = Loot.generate(newId(), 1, Rarity.COMUN, rng, Slot.ARMA)
            .copy(kind = "i_sword", name = "Espada de madera", baseAtk = 3, baseMag = 0, baseMp = 0, baseHp = 0, baseDef = 0)
        val armor = Loot.generate(newId(), 1, Rarity.COMUN, rng, Slot.ARMADURA)
            .copy(name = "Peto de madera", baseDef = 2, baseHp = 8, baseMp = 0, baseMag = 0)
        s = save.copy(
            items = listOf(sword, armor),
            equipped = mapOf(Slot.ARMA to sword.id, Slot.ARMADURA to armor.id)
        )
        save = s
        update { it }
    }

    fun resetGame() {
        prefs.edit().remove("save").apply()
        save = SaveData()
        newGame()
        refreshShop(free = true)
        battle = null
        boardEvent = null
        reward = null
        summary = null
        screen = Screen.CAMP
    }

    fun toggleSound() = update { it.copy(sound = !it.sound) }

    // ================================================================= héroe y equipo

    val equippedItems: List<Item> get() = save.equipped.values.mapNotNull { id -> save.items.find { it.id == id } }
    fun equippedIn(slot: Slot): Item? = save.equipped[slot]?.let { id -> save.items.find { it.id == id } }
    val stats: HeroStats get() = computeStats(save.hero, equippedItems)
    fun isEquipped(item: Item) = save.equipped[item.slot] == item.id

    fun equip(item: Item) {
        update { it.copy(equipped = it.equipped + (item.slot to item.id)) }
        sfx("select")
    }

    fun unequip(slot: Slot) = update { it.copy(equipped = it.equipped - slot) }

    fun sell(item: Item) {
        if (isEquipped(item)) return
        update { it.copy(items = it.items.filter { x -> x.id != item.id }, gold = it.gold + item.sellPrice) }
        sfx("coin")
    }

    /** Vende todos los objetos comunes que no tienes puestos. */
    fun sellCommons(): Int {
        val junk = save.items.filter { it.rarity == Rarity.COMUN && !isEquipped(it) }
        if (junk.isEmpty()) return 0
        val gold = junk.sumOf { it.sellPrice }
        update { s -> s.copy(items = s.items - junk.toSet(), gold = s.gold + gold) }
        sfx("coin")
        return gold
    }

    fun upgrade(item: Item): Boolean {
        if (item.upgrade >= 10 || save.gold < item.upgradeCost) return false
        val up = item.copy(upgrade = item.upgrade + 1)
        update { s -> s.copy(gold = s.gold - item.upgradeCost, items = s.items.map { if (it.id == item.id) up else it }) }
        sfx("forge")
        return true
    }

    fun allocate(a: Attr) {
        if (save.hero.freePoints <= 0) return
        update { s ->
            s.copy(hero = s.hero.copy(attrs = s.hero.attrs + (a to s.hero.attr(a) + 1), freePoints = s.hero.freePoints - 1))
        }
        sfx("select")
    }

    fun train(a: Attr): Boolean {
        val cost = trainCost(save.hero.trained)
        if (save.gold < cost) return false
        update { s ->
            s.copy(gold = s.gold - cost, hero = s.hero.copy(attrs = s.hero.attrs + (a to s.hero.attr(a) + 1), trained = s.hero.trained + 1))
        }
        sfx("levelup")
        return true
    }

    fun upgradeSummon(def: SummonDef): Boolean {
        val lv = save.summonLevels[def.id] ?: 1
        if (lv >= 5) return false
        val cost = summonUpgradeCost(def, lv)
        if (save.gold < cost) return false
        update { s -> s.copy(gold = s.gold - cost, summonLevels = s.summonLevels + (def.id to lv + 1)) }
        sfx("summon")
        return true
    }

    // ================================================================= tienda

    private val shopTier get() = max(1, max(save.hero.level, enemyLevel(save.cleared.coerceAtMost(3), 1, save.cycle)))

    fun refreshShop(free: Boolean = false): Boolean {
        if (!free && save.gold < 50) return false
        val list = (0 until 4).map { i ->
            val r = Loot.rollRarity(rng, bonus = 8, minRarity = if (i == 0) Rarity.RARO else Rarity.COMUN)
            Loot.generate(newId(), shopTier, r, rng, Slot.entries[i])
        }
        update { it.copy(shop = list, gold = if (free) it.gold else it.gold - 50) }
        if (!free) sfx("coin")
        return true
    }

    fun buy(item: Item): Boolean {
        val price = Loot.price(item)
        if (save.gold < price) return false
        update { s -> s.copy(gold = s.gold - price, shop = s.shop.filter { it.id != item.id }, items = s.items + item) }
        sfx("coin")
        return true
    }

    fun buy(c: Consumable): Boolean {
        val have = save.consumables[c] ?: 0
        if (save.gold < c.price || have >= c.max) return false
        update { s -> s.copy(gold = s.gold - c.price, consumables = s.consumables + (c to have + 1)) }
        sfx("coin")
        return true
    }

    // ================================================================= mundos y tablero

    fun worldUnlocked(i: Int) = i <= save.cleared
    fun worldCleared(i: Int) = i < save.cleared

    fun startRun(world: Int) {
        if (!worldUnlocked(world)) return
        val tiles = mutableListOf<TileType>()
        repeat(11) { tiles.add(TileType.BATALLA) }
        repeat(2) { tiles.add(TileType.ELITE) }
        repeat(3) { tiles.add(TileType.COFRE) }
        repeat(2) { tiles.add(TileType.FOGATA) }
        repeat(3) { tiles.add(TileType.EVENTO) }
        tiles.add(TileType.SANTUARIO)
        tiles.add(TileType.TIENDA)
        tiles.shuffle(rng)
        // Que no queden dos élites juntas
        for (i in 1 until tiles.size) {
            if (tiles[i] == TileType.ELITE && tiles[i - 1] == TileType.ELITE) {
                val j = tiles.indexOfFirst { it == TileType.BATALLA }
                if (j >= 0) { tiles[j] = TileType.ELITE; tiles[i] = TileType.BATALLA }
            }
        }
        val board = listOf(TileType.INICIO) + tiles
        val st = stats
        update {
            it.copy(
                run = RunState(world, it.cycle, board, hp = st.maxHp, mp = st.maxMp),
                runs = it.runs + 1
            )
        }
        message = "Llegas a ${WORLDS[world].name}. ¡Tira el dado!"
        screen = Screen.BOARD
        sfx("select")
    }

    val run get() = save.run
    val currentLevel get() = run?.let { enemyLevel(it.world, it.lap, it.cycle) } ?: 1

    fun rollDie(): Int {
        sfx("dice")
        return rng.nextInt(1, 7)
    }

    /** Usa un objeto fuera de batalla. */
    fun useOnBoard(c: Consumable): Boolean {
        val r = run ?: return false
        val have = save.consumables[c] ?: 0
        if (have <= 0 || !c.onBoard || c == Consumable.DADO) return false
        val st = stats
        val nr = when (c) {
            Consumable.POCION -> r.copy(hp = min(st.maxHp, r.hp + st.maxHp * 40 / 100))
            Consumable.HIPOCION -> r.copy(hp = min(st.maxHp, r.hp + st.maxHp * 80 / 100))
            Consumable.ETER -> r.copy(mp = min(st.maxMp, r.mp + st.maxMp / 2))
            else -> r
        }
        update { it.copy(run = nr, consumables = it.consumables + (c to have - 1)) }
        sfx("heal")
        message = "Usas ${c.label}."
        return true
    }

    fun spendLoadedDie(): Boolean {
        val have = save.consumables[Consumable.DADO] ?: 0
        if (have <= 0) return false
        update { it.copy(consumables = it.consumables + (Consumable.DADO to have - 1)) }
        return true
    }

    /**
     * Mueve al héroe [steps] casillas. Devuelve la lista de posiciones por las que pasa
     * para que la interfaz anime el recorrido. Al terminar, la interfaz llama a [arrive].
     */
    fun planMove(steps: Int): List<Int> {
        val r = run ?: return emptyList()
        val path = mutableListOf<Int>()
        var p = r.pos
        var lap = r.lap
        for (i in 0 until steps) {
            p = (p + 1) % r.board.size
            path.add(p)
            if (p == 0) {
                lap++
                if (lap > LAPS_PER_RUN) break   // el jefe espera en la casilla de inicio
            }
        }
        return path
    }

    fun arrive(path: List<Int>) {
        val r = run ?: return
        var lap = r.lap
        var hp = r.hp
        var gold = 0
        val st = stats
        for (p in path) {
            if (p == 0) {
                lap++
                if (lap <= LAPS_PER_RUN) {
                    val g = ((20 + 6 * enemyLevel(r.world, lap, r.cycle)) * (1 + st.goldBonus / 100.0)).roundToInt()
                    gold += g
                    hp = min(st.maxHp, hp + st.maxHp / 10)
                }
            }
        }
        val final = path.lastOrNull() ?: r.pos
        update {
            it.copy(
                gold = it.gold + gold,
                run = r.copy(pos = final, lap = min(lap, LAPS_PER_RUN + 1), hp = hp, goldEarned = r.goldEarned + gold)
            )
        }
        if (gold > 0) {
            sfx("coin")
            toast = "¡Vuelta completa! +$gold de oro. Los enemigos se hacen más fuertes."
        }
        if (lap > LAPS_PER_RUN) {
            startBattle(WORLDS[r.world].boss, enemyLevel(r.world, LAPS_PER_RUN, r.cycle) + 3, TileType.INICIO)
            return
        }
        resolveTile(r.board[final])
    }

    private fun resolveTile(t: TileType) {
        val r = run ?: return
        val world = WORLDS[r.world]
        val lvl = currentLevel
        val st = stats
        when (t) {
            TileType.BATALLA -> startBattle(world.enemies[rng.nextInt(world.enemies.size)], lvl + rng.nextInt(0, 2), t)
            TileType.ELITE -> startBattle(world.elite, lvl + 1, t)
            TileType.COFRE -> openChest()
            TileType.FOGATA -> {
                val hpGain = min(st.maxHp - r.hp, st.maxHp * 35 / 100)
                val mpGain = min(st.maxMp - r.mp, st.maxMp * 35 / 100)
                update { it.copy(run = r.copy(hp = r.hp + hpGain, mp = r.mp + mpGain)) }
                sfx("heal")
                message = "Descansas junto al fuego. +$hpGain de vida, +$mpGain PM."
            }
            TileType.SANTUARIO -> {
                update { it.copy(run = r.copy(energy = min(100, r.energy + 50))) }
                sfx("summon")
                message = "El santuario brilla. +50 de energía de invocación."
            }
            TileType.TIENDA -> openMerchant()
            TileType.EVENTO -> randomEvent()
            TileType.INICIO -> {
                val g = min(st.maxHp - r.hp, st.maxHp * 15 / 100)
                update { it.copy(run = r.copy(hp = r.hp + g)) }
                message = "Descansas en el campamento base. +$g de vida."
            }
        }
    }

    private fun openChest() {
        val r = run ?: return
        val lvl = currentLevel
        val st = stats
        val gold = ((20 + 8 * lvl) * (0.8 + rng.nextDouble() * 0.4) * (1 + st.goldBonus / 100.0)).roundToInt()
        val item: Item? = if (rng.nextInt(100) < 45 + st.luck / 2)
            Loot.generate(newId(), lvl, Loot.rollRarity(rng, bonus = st.luck / 2), rng) else null
        val cons: Consumable? = if (item == null && rng.nextInt(100) < 50)
            listOf(Consumable.POCION, Consumable.ETER, Consumable.BOMBA, Consumable.PANACEA)[rng.nextInt(4)] else null
        val text = "Encuentras $gold de oro" + when {
            item != null -> " y ${item.displayName}"
            cons != null -> " y ${cons.label}"
            else -> ""
        }
        update { s ->
            s.copy(
                gold = s.gold + gold,
                items = if (item != null) s.items + item else s.items,
                consumables = if (cons != null) s.consumables + (cons to min(cons.max, (s.consumables[cons] ?: 0) + 1)) else s.consumables,
                run = r.copy(goldEarned = r.goldEarned + gold, itemsFound = r.itemsFound + if (item != null) 1 else 0)
            )
        }
        sfx("chest")
        message = "$text."
    }

    private fun openMerchant() {
        boardEvent = BoardEvent(
            "i_shop", "Mercader ambulante",
            "\"¡Pasa, pasa! Precios justos para héroes valientes.\"",
            listOf("Salir" to { closeEvent("Te despides del mercader.") }),
            shop = true
        )
    }

    fun closeEvent(text: String? = null) {
        boardEvent = null
        if (text != null) message = text
    }

    private fun showResult(icon: String, title: String, text: String) {
        boardEvent = BoardEvent(icon, title, text, listOf("Continuar" to { closeEvent(text) }))
    }

    private fun randomEvent() {
        val r = run ?: return
        val st = stats
        val lvl = currentLevel
        when (rng.nextInt(7)) {
            0 -> boardEvent = BoardEvent(
                "i_event", "Fuente misteriosa", "El agua brilla con una luz extraña.",
                listOf(
                    "Beber" to {
                        val cur = run!!
                        if (rng.nextInt(100) < 65) {
                            update { it.copy(run = cur.copy(hp = min(st.maxHp, cur.hp + st.maxHp / 2), mp = min(st.maxMp, cur.mp + st.maxMp / 2))) }
                            sfx("heal")
                            showResult("i_heart", "¡Qué alivio!", "Recuperas mucha vida y PM.")
                        } else {
                            val loss = st.maxHp * 15 / 100
                            update { it.copy(run = cur.copy(hp = max(1, cur.hp - loss))) }
                            sfx("hurt")
                            showResult("i_event", "Agua podrida", "Te sientes mal. Pierdes $loss de vida.")
                        }
                    },
                    "Seguir" to { closeEvent("Sigues tu camino.") }
                )
            )
            1 -> boardEvent = BoardEvent(
                "i_dice", "Altar del dado", "Un altar antiguo pide sangre a cambio de suerte.",
                listOf(
                    "Ofrecer sangre (-25% vida)" to {
                        val cur = run!!
                        val loss = st.maxHp / 4
                        val d = rng.nextInt(1, 7)
                        sfx("dice")
                        var nr = cur.copy(hp = max(1, cur.hp - loss))
                        when {
                            d <= 2 -> {
                                update { it.copy(run = nr) }
                                showResult("i_dice", "Sacaste $d", "El altar se queda en silencio. No pasa nada.")
                            }
                            d <= 5 -> {
                                val g = (15 + 6 * lvl) * d
                                nr = nr.copy(goldEarned = nr.goldEarned + g)
                                update { it.copy(run = nr, gold = it.gold + g) }
                                sfx("coin")
                                showResult("i_coin", "Sacaste $d", "Caen monedas del altar: +$g de oro.")
                            }
                            else -> {
                                val item = Loot.generate(newId(), lvl + 1, Loot.rollRarity(rng, 20, Rarity.RARO), rng)
                                nr = nr.copy(itemsFound = nr.itemsFound + 1)
                                update { it.copy(run = nr, items = it.items + item) }
                                sfx("chest")
                                showResult("i_star", "¡Sacaste 6!", "El altar te entrega ${item.displayName} (${item.rarity.label}).")
                            }
                        }
                    },
                    "Ignorar" to { closeEvent("Mejor no tentar a la suerte.") }
                )
            )
            2 -> boardEvent = BoardEvent(
                "i_coin", "Viajero perdido", "\"¿Me das algo de oro para comer? Te daré algo a cambio.\"",
                listOf(
                    "Darle 40 de oro" to {
                        if (save.gold < 40) {
                            closeEvent("No tienes suficiente oro.")
                        } else {
                            val c = listOf(Consumable.HIPOCION, Consumable.ETER, Consumable.BOMBA, Consumable.TONICO, Consumable.CARGA)[rng.nextInt(5)]
                            update { s -> s.copy(gold = s.gold - 40, consumables = s.consumables + (c to min(c.max, (s.consumables[c] ?: 0) + 1))) }
                            sfx("chest")
                            showResult(c.icon, "¡Gracias!", "El viajero te regala: ${c.label}.")
                        }
                    },
                    "Ignorar" to { closeEvent("Sigues tu camino.") }
                )
            )
            3 -> {
                if (rng.nextInt(100) < st.dodge * 2 + 20) {
                    showResult("i_star", "Trampa", "Pisas una trampa, pero la esquivas a tiempo.")
                } else {
                    val loss = st.maxHp * 12 / 100
                    update { it.copy(run = r.copy(hp = max(1, r.hp - loss))) }
                    sfx("hurt")
                    showResult("i_battle", "¡Trampa!", "Unas púas salen del suelo. Pierdes $loss de vida.")
                }
            }
            4 -> boardEvent = BoardEvent(
                "i_battle", "Emboscada", "Unos ojos brillan entre las sombras. Si peleas, ganarás el doble de oro.",
                listOf(
                    "Pelear" to {
                        boardEvent = null
                        val w = WORLDS[r.world]
                        battleGoldMult = 2.0
                        startBattle(w.enemies[rng.nextInt(w.enemies.size)], lvl + 1, TileType.BATALLA)
                    },
                    "Intentar huir" to {
                        if (rng.nextInt(100) < 50 + st.spd) closeEvent("Logras escabullirte.")
                        else {
                            boardEvent = null
                            val w = WORLDS[r.world]
                            message = "¡No pudiste huir!"
                            startBattle(w.enemies[rng.nextInt(w.enemies.size)], lvl + 1, TileType.BATALLA)
                        }
                    }
                )
            )
            5 -> boardEvent = BoardEvent(
                "i_chest", "Cofre sospechoso", "Un cofre dorado… ¿no se acaba de mover?",
                listOf(
                    "Abrirlo" to {
                        if (rng.nextInt(100) < 50) {
                            val item = Loot.generate(newId(), lvl + 1, Loot.rollRarity(rng, 15, Rarity.RARO), rng)
                            update { s -> s.copy(items = s.items + item, run = s.run?.let { rr -> rr.copy(itemsFound = rr.itemsFound + 1) }) }
                            sfx("chest")
                            showResult(item.kind, "¡Tesoro!", "Dentro hay ${item.displayName} (${item.rarity.label}).")
                        } else {
                            boardEvent = null
                            message = "¡Era una trampa!"
                            startBattle(WORLDS[r.world].elite, lvl + 1, TileType.ELITE)
                        }
                    },
                    "Dejarlo" to { closeEvent("Mejor no arriesgarse.") }
                )
            )
            else -> boardEvent = BoardEvent(
                "i_star", "Maestro errante", "\"Por 80 de oro te enseño un truco que nunca olvidarás.\"",
                listOf(
                    "Pagar 80 de oro" to {
                        if (save.gold < 80) closeEvent("No tienes suficiente oro.")
                        else {
                            update { s -> s.copy(gold = s.gold - 80, hero = s.hero.copy(freePoints = s.hero.freePoints + 1)) }
                            sfx("levelup")
                            showResult("i_star", "¡Aprendiste algo!", "Ganas 1 punto de atributo. Úsalo en Entrenar.")
                        }
                    },
                    "No, gracias" to { closeEvent("El maestro se encoge de hombros.") }
                )
            )
        }
    }

    /** Abandona el tablero y vuelve al campamento conservando todo. */
    fun retreat() {
        val r = run ?: return
        summary = RunSummary(
            "Regresas al campamento", "Te retiras a tiempo. Conservas todo lo que ganaste.",
            r.goldEarned, r.xpEarned, r.kills, r.itemsFound, 0, false
        )
        update { it.copy(run = null) }
        screen = Screen.SUMMARY
    }

    // ================================================================= batalla

    private fun startBattle(enemyId: String, level: Int, kind: TileType) {
        val r = run ?: return
        val def = ENEMIES.getValue(enemyId)
        val inv = save.consumables.toMutableMap()
        battleKind = kind
        battle = Battle(def, level, stats, r.hp, r.mp, r.energy, save.hero.level, save.summonLevels, inv, rng)
        battleId++
        reward = null
        screen = Screen.BATTLE
        sfx(if (def.boss) "boss" else "select")
    }

    /** La batalla terminó y la pantalla ya mostró todo. */
    fun finishBattle() {
        val b = battle ?: return
        val r = run ?: return
        val st = stats
        val cons = b.inventory.filterValues { it > 0 }
        when (b.outcome) {
            Outcome.VICTORY -> {
                val xp = b.xpReward
                val gold = (b.goldReward * battleGoldMult).roundToInt()
                battleGoldMult = 1.0
                val dropChance = when {
                    b.def.boss -> 100
                    b.def.elite -> 75
                    else -> 22 + st.luck / 2
                }
                val item = if (rng.nextInt(100) < dropChance) {
                    val rarity = when {
                        b.def.boss -> if (rng.nextInt(100) < 30 + st.luck / 2) Rarity.LEGENDARIO else Rarity.EPICO
                        b.def.elite -> Loot.rollRarity(rng, 20 + st.luck / 2, Rarity.RARO)
                        else -> Loot.rollRarity(rng, st.luck / 2)
                    }
                    Loot.generate(newId(), b.level, rarity, rng)
                } else null
                val consDrop = if (item == null && rng.nextInt(100) < 18) Consumable.POCION else null
                var hero = save.hero.copy(xp = save.hero.xp + xp)
                var levels = 0
                while (hero.xp >= xpToNext(hero.level)) {
                    hero = hero.copy(xp = hero.xp - xpToNext(hero.level), level = hero.level + 1, freePoints = hero.freePoints + 3)
                    levels++
                }
                // Al subir de nivel recuperas algo de vida
                val newStats = computeStats(hero, equippedItems)
                var hp = b.hero.hp
                var mp = b.hero.mp
                if (levels > 0) {
                    hp = min(newStats.maxHp, hp + newStats.maxHp * 25 / 100)
                    mp = min(newStats.maxMp, mp + newStats.maxMp * 25 / 100)
                }
                val newCons = cons.toMutableMap()
                if (consDrop != null) newCons[consDrop] = min(consDrop.max, (newCons[consDrop] ?: 0) + 1)
                reward = Reward(xp, gold, item, consDrop, levels, b.def.boss)
                update { s ->
                    s.copy(
                        hero = hero, gold = s.gold + gold,
                        items = if (item != null) s.items + item else s.items,
                        consumables = newCons, kills = s.kills + 1,
                        bossKills = s.bossKills + if (b.def.boss) 1 else 0,
                        run = r.copy(
                            hp = hp, mp = mp, energy = b.energy, goldEarned = r.goldEarned + gold, xpEarned = r.xpEarned + xp,
                            kills = r.kills + 1, itemsFound = r.itemsFound + if (item != null) 1 else 0
                        )
                    )
                }
                sfx(if (levels > 0) "levelup" else "victory")
            }
            Outcome.FLED -> {
                update { s -> s.copy(consumables = cons, run = r.copy(hp = b.hero.hp, mp = b.hero.mp, energy = b.energy)) }
                battle = null
                screen = Screen.BOARD
                message = "Escapaste de ${b.def.name}."
            }
            Outcome.DEFEAT -> {
                val lost = r.goldEarned * 30 / 100
                summary = RunSummary(
                    "Has caído", "Despiertas en el campamento. Pierdes parte del oro de esta aventura, pero conservas tu experiencia y objetos.",
                    r.goldEarned - lost, r.xpEarned, r.kills, r.itemsFound, lost, false
                )
                update { s -> s.copy(consumables = cons, gold = max(0, s.gold - lost), run = null) }
                battle = null
                screen = Screen.SUMMARY
                sfx("defeat")
            }
            null -> {}
        }
    }

    /** Después de ver la recompensa: vuelve al tablero o termina el mundo si era el jefe. */
    fun closeReward() {
        val b = battle
        val r = run
        val wasBoss = reward?.boss == true
        reward = null
        battle = null
        if (wasBoss && r != null) {
            val world = r.world
            var cycleUp = false
            update { s ->
                var cleared = max(s.cleared, world + 1)
                var cycle = s.cycle
                if (cleared >= WORLDS.size && r.cycle == s.cycle) {
                    cleared = 0
                    cycle += 1
                    cycleUp = true
                }
                s.copy(cleared = cleared, cycle = cycle, run = null)
            }
            refreshShop(free = true)
            summary = RunSummary(
                "¡${WORLDS[world].name} liberado!",
                if (cycleUp) "Derrotaste a los cuatro jefes. La oscuridad regresa más fuerte: comienza el Ciclo ${save.cycle + 1}."
                else if (world + 1 < WORLDS.size) "Se abre el camino a ${WORLDS[world + 1].name}."
                else "Venciste otra vez a este jefe.",
                r.goldEarned, r.xpEarned, r.kills, r.itemsFound, 0, true
            )
            screen = Screen.SUMMARY
            return
        }
        screen = Screen.BOARD
        if (b != null) message = "Venciste a ${b.def.name}."
    }

    fun closeSummary() {
        summary = null
        screen = Screen.CAMP
    }
}
