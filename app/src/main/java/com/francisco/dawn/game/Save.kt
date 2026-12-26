package com.francisco.dawn.game

import org.json.JSONArray
import org.json.JSONObject

enum class TileType(val icon: String, val label: String) {
    INICIO("i_start", "Inicio"),
    BATALLA("i_battle", "Batalla"),
    ELITE("i_elite", "Élite"),
    COFRE("i_chest", "Cofre"),
    FOGATA("i_fire", "Fogata"),
    EVENTO("i_event", "Evento"),
    SANTUARIO("i_shrine", "Santuario"),
    TIENDA("i_shop", "Mercader")
}

/** Una partida en curso en el tablero de un mundo. */
data class RunState(
    val world: Int,
    val cycle: Int,
    val board: List<TileType>,
    val pos: Int = 0,
    val lap: Int = 1,
    val hp: Int,
    val mp: Int,
    val energy: Int = 0,
    val goldEarned: Int = 0,
    val xpEarned: Int = 0,
    val kills: Int = 0,
    val itemsFound: Int = 0
)

data class SaveData(
    val hero: HeroData = HeroData(),
    val gold: Int = 150,
    val items: List<Item> = emptyList(),
    val equipped: Map<Slot, Long> = emptyMap(),
    val consumables: Map<Consumable, Int> = mapOf(Consumable.POCION to 3, Consumable.ETER to 1),
    val summonLevels: Map<String, Int> = SUMMONS.associate { it.id to 1 },
    val cycle: Int = 0,
    val cleared: Int = 0,
    val nextId: Long = 1,
    val shop: List<Item> = emptyList(),
    val kills: Int = 0,
    val bossKills: Int = 0,
    val runs: Int = 0,
    val sound: Boolean = true,
    val run: RunState? = null
)

/** Convierte la partida a JSON y de regreso. */
object SaveJson {

    fun write(s: SaveData): String {
        val o = JSONObject()
        o.put("v", 1)
        o.put("hero", JSONObject().apply {
            put("level", s.hero.level); put("xp", s.hero.xp)
            put("free", s.hero.freePoints); put("trained", s.hero.trained)
            put("attrs", JSONObject().apply { s.hero.attrs.forEach { (k, v) -> put(k.name, v) } })
        })
        o.put("gold", s.gold)
        o.put("items", JSONArray().apply { s.items.forEach { put(item(it)) } })
        o.put("equipped", JSONObject().apply { s.equipped.forEach { (k, v) -> put(k.name, v) } })
        o.put("cons", JSONObject().apply { s.consumables.forEach { (k, v) -> put(k.name, v) } })
        o.put("summons", JSONObject().apply { s.summonLevels.forEach { (k, v) -> put(k, v) } })
        o.put("cycle", s.cycle); o.put("cleared", s.cleared); o.put("nextId", s.nextId)
        o.put("shop", JSONArray().apply { s.shop.forEach { put(item(it)) } })
        o.put("kills", s.kills); o.put("bossKills", s.bossKills); o.put("runs", s.runs)
        o.put("sound", s.sound)
        s.run?.let { r ->
            o.put("run", JSONObject().apply {
                put("world", r.world); put("cycle", r.cycle); put("pos", r.pos); put("lap", r.lap)
                put("hp", r.hp); put("mp", r.mp); put("energy", r.energy)
                put("gold", r.goldEarned); put("xp", r.xpEarned); put("kills", r.kills); put("found", r.itemsFound)
                put("board", JSONArray().apply { r.board.forEach { put(it.name) } })
            })
        }
        return o.toString()
    }

    fun read(text: String): SaveData {
        val o = JSONObject(text)
        val h = o.getJSONObject("hero")
        val attrsO = h.getJSONObject("attrs")
        val hero = HeroData(
            level = h.optInt("level", 1), xp = h.optInt("xp", 0),
            attrs = Attr.entries.associateWith { attrsO.optInt(it.name, 3) },
            freePoints = h.optInt("free", 0), trained = h.optInt("trained", 0)
        )
        val items = o.optJSONArray("items")?.let { a -> (0 until a.length()).map { item(a.getJSONObject(it)) } } ?: emptyList()
        val eqO = o.optJSONObject("equipped") ?: JSONObject()
        val equipped = Slot.entries.mapNotNull { s -> if (eqO.has(s.name)) s to eqO.getLong(s.name) else null }.toMap()
        val consO = o.optJSONObject("cons") ?: JSONObject()
        val cons = Consumable.entries.associateWith { consO.optInt(it.name, 0) }.filterValues { it > 0 }
        val sumO = o.optJSONObject("summons") ?: JSONObject()
        val summons = SUMMONS.associate { it.id to sumO.optInt(it.id, 1) }
        val shop = o.optJSONArray("shop")?.let { a -> (0 until a.length()).map { item(a.getJSONObject(it)) } } ?: emptyList()
        val run = o.optJSONObject("run")?.let { r ->
            val b = r.getJSONArray("board")
            RunState(
                world = r.getInt("world"), cycle = r.getInt("cycle"),
                board = (0 until b.length()).map { TileType.valueOf(b.getString(it)) },
                pos = r.optInt("pos"), lap = r.optInt("lap", 1), hp = r.getInt("hp"), mp = r.getInt("mp"),
                energy = r.optInt("energy"), goldEarned = r.optInt("gold"), xpEarned = r.optInt("xp"),
                kills = r.optInt("kills"), itemsFound = r.optInt("found")
            )
        }
        return SaveData(
            hero = hero, gold = o.optInt("gold", 0), items = items, equipped = equipped, consumables = cons,
            summonLevels = summons, cycle = o.optInt("cycle"), cleared = o.optInt("cleared"),
            nextId = o.optLong("nextId", 1), shop = shop, kills = o.optInt("kills"),
            bossKills = o.optInt("bossKills"), runs = o.optInt("runs"), sound = o.optBoolean("sound", true), run = run
        )
    }

    private fun item(i: Item) = JSONObject().apply {
        put("id", i.id); put("slot", i.slot.name); put("kind", i.kind); put("name", i.name)
        put("tier", i.tier); put("rarity", i.rarity.name)
        put("atk", i.baseAtk); put("def", i.baseDef); put("hp", i.baseHp); put("mp", i.baseMp); put("mag", i.baseMag)
        put("up", i.upgrade); put("tint", i.tint)
        put("aff", JSONObject().apply { i.affixes.forEach { (k, v) -> put(k.name, v) } })
    }

    private fun item(o: JSONObject): Item {
        val a = o.optJSONObject("aff") ?: JSONObject()
        return Item(
            id = o.getLong("id"), slot = Slot.valueOf(o.getString("slot")), kind = o.getString("kind"),
            name = o.getString("name"), tier = o.getInt("tier"), rarity = Rarity.valueOf(o.getString("rarity")),
            baseAtk = o.optInt("atk"), baseDef = o.optInt("def"), baseHp = o.optInt("hp"),
            baseMp = o.optInt("mp"), baseMag = o.optInt("mag"),
            affixes = Affix.entries.filter { a.has(it.name) }.associateWith { a.getInt(it.name) },
            upgrade = o.optInt("up"), tint = o.optLong("tint", 0xFF94B0C2)
        )
    }
}
