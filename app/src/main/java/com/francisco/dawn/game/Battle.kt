package com.francisco.dawn.game

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Side { HERO, ENEMY }

data class StatusInst(var turns: Int, var value: Int = 0)

class Fighter(
    val name: String,
    var maxHp: Int, var hp: Int,
    var maxMp: Int, var mp: Int,
    var atk: Int, var def: Int, var mag: Int, var spd: Int
) {
    val statuses = linkedMapOf<Status, StatusInst>()
    fun has(s: Status) = statuses.containsKey(s)
    fun hpFrac() = hp.toDouble() / maxHp
    val shield get() = statuses[Status.ESCUDO]?.value ?: 0
}

enum class EvType {
    LOG, DICE, HERO_LUNGE, ENEMY_LUNGE, HIT_ENEMY, HIT_HERO, HEAL_HERO, HEAL_ENEMY,
    MISS, SPELL, SUMMON, STATUS, CHARGE, VICTORY, DEFEAT, FLED, REVIVE
}

/** Un paso de la batalla, con una foto del estado para que la pantalla lo anime en orden. */
data class Ev(
    val type: EvType,
    val text: String,
    val side: Side?,
    val amount: Int,
    val crit: Boolean,
    val element: Element?,
    val dice: List<Int>,
    val sprite: String?,
    val heroHp: Int, val heroMp: Int, val enemyHp: Int, val energy: Int,
    val heroShield: Int, val enemyShield: Int,
    val heroStatus: Map<Status, Int>, val enemyStatus: Map<Status, Int>
)

sealed class Action {
    data object Attack : Action()
    data object Defend : Action()
    data class Cast(val spell: Spell) : Action()
    data class Use(val item: Consumable) : Action()
    data class Summon(val def: SummonDef) : Action()
    data object Flee : Action()
    data object Skip : Action()
}

enum class Outcome { VICTORY, DEFEAT, FLED }

private val DICE_MULT = doubleArrayOf(0.7, 0.85, 1.0, 1.1, 1.25, 1.75)

class Battle(
    val def: EnemyDef,
    val level: Int,
    val stats: HeroStats,
    heroHp: Int,
    heroMp: Int,
    startEnergy: Int,
    val heroLevel: Int,
    private val summonLevels: Map<String, Int>,
    val inventory: MutableMap<Consumable, Int>,
    private val rng: Random = Random.Default
) {
    val hero = Fighter("Héroe", stats.maxHp, heroHp, stats.maxMp, heroMp, stats.atk, stats.def, stats.mag, stats.spd)
    val enemy: Fighter
    var energy = startEnergy; private set
    var outcome: Outcome? = null; private set
    var intent: Move; private set
    var charging = false; private set
    var round = 1; private set
    private val usedOnce = mutableSetOf<String>()
    private var defending = false
    private var events = mutableListOf<Ev>()

    init {
        val l = level
        val hp = ((20 + 12 * l) * def.hp).roundToInt()
        val atk = ((8 + 4.5 * l) * def.atk).roundToInt()
        enemy = Fighter(
            def.name, hp, hp, 0, 0, atk,
            ((2 + 1.6 * l) * def.def).roundToInt(), atk,
            ((4 + 0.6 * l) * def.spd).roundToInt().coerceAtLeast(1)
        )
        intent = pickIntent()
    }

    // ----------------------------------------------------------------- info para la UI

    val isBoss get() = def.boss
    val canFlee get() = !def.boss && !hero.has(Status.PESADO)
    val canSummon get() = energy >= 100 && !hero.has(Status.SELLADO)
    val heroStunned get() = hero.has(Status.ATURDIDO)

    fun intentText(): String = when {
        charging -> "¡Va a usar ${intent.name}! Defiéndete"
        intent.kind == MoveKind.CARGA -> "Se prepara para algo fuerte…"
        intent.kind == MoveKind.ATAQUE || intent.kind == MoveKind.MULTI -> "Va a atacar"
        intent.kind == MoveKind.HECHIZO -> "Prepara un hechizo"
        intent.kind == MoveKind.BUFF -> "Se va a fortalecer"
        intent.kind == MoveKind.DEBUFF -> "Planea debilitarte"
        intent.kind == MoveKind.DRENAR -> "Quiere tu vida"
        intent.kind == MoveKind.CURAR -> "Se quiere curar"
        else -> ""
    }

    fun fleeChance(): Int {
        val base = 55 + (effSpd(hero) - effSpd(enemy)) * 3 - if (def.elite) 20 else 0
        return base.coerceIn(15, 90)
    }

    val xpReward get() = ((5 + 3 * level) * when { def.boss -> 6.0; def.elite -> 2.0; else -> 1.0 }).roundToInt()
    val goldReward get() = ((6 + 2 * level) * when { def.boss -> 10.0; def.elite -> 2.5; else -> 1.0 } *
        (1 + stats.goldBonus / 100.0)).roundToInt()

    fun introEvents(): List<Ev> {
        events = mutableListOf()
        log(if (def.intro.isNotEmpty()) def.intro else "¡Aparece ${def.name}!")
        return events
    }

    // ----------------------------------------------------------------- turno

    fun act(a: Action): List<Ev> {
        events = mutableListOf()
        if (outcome != null) return events
        defending = a is Action.Defend && !hero.has(Status.ATURDIDO)
        val heroFirst = effSpd(hero) >= effSpd(enemy)
        if (heroFirst) {
            heroTurn(a)
            if (outcome == null) enemyTurn()
        } else {
            enemyTurn()
            if (outcome == null) heroTurn(a)
        }
        defending = false
        round++
        return events
    }

    private fun heroTurn(a: Action) {
        if (hero.has(Status.ATURDIDO)) {
            log("¡Estás aturdido y pierdes el turno!")
            endTurn(hero, Side.HERO)
            return
        }
        when (a) {
            Action.Attack -> heroAttack()
            Action.Defend -> {
                val mp = max(1, hero.maxMp / 10)
                hero.mp = min(hero.maxMp, hero.mp + mp)
                gainEnergy(10)
                log("Te pones en guardia. Recuperas $mp PM.")
            }
            is Action.Cast -> castSpell(a.spell)
            is Action.Use -> useItem(a.item)
            is Action.Summon -> summon(a.def)
            Action.Flee -> {
                if (!canFlee) {
                    log("¡No puedes huir!")
                } else if (rng.nextInt(100) < fleeChance()) {
                    outcome = Outcome.FLED
                    push(EvType.FLED, "Escapas a toda prisa.")
                    return
                } else {
                    log("¡No lograste escapar!")
                }
            }
            Action.Skip -> log("Esperas.")
        }
        if (outcome == null) endTurn(hero, Side.HERO)
    }

    private fun heroAttack() {
        push(EvType.HERO_LUNGE, "")
        if (hero.has(Status.CEGUERA) && rng.nextInt(100) < 40) {
            push(EvType.MISS, "¡Fallaste por la ceguera!", Side.ENEMY); return
        }
        val eDodge = if (def.boss) 0 else ((effSpd(enemy) - effSpd(hero)) * 1.5).roundToInt().coerceIn(0, 15)
        if (rng.nextInt(100) < eDodge) {
            push(EvType.MISS, "${enemy.name} esquiva tu ataque.", Side.ENEMY); return
        }
        val dice = mutableListOf(rng.nextInt(1, 7))
        if (rng.nextInt(100) < stats.luck) dice.add(rng.nextInt(1, 7))
        val best = dice.max()
        push(EvType.DICE, if (dice.size > 1) "¡La suerte te da otro dado!" else "", dice = dice, amount = best)
        var mult = DICE_MULT[best - 1]
        var crit = best == 6
        if (!crit && rng.nextInt(100) < stats.crit) {
            crit = true; mult *= 1.5
        }
        val raw = effAtk(hero) * mult
        val dmg = physical(raw, effDef(enemy)) * elementMult(Element.FISICO)
        val dealt = damageEnemy(dmg, crit, Element.FISICO, if (crit) "¡Crítico!" else "")
        if (outcome != null) return
        if (stats.lifesteal > 0 && dealt > 0) healHero(dealt * stats.lifesteal / 100, silent = true)
        if (stats.burn > 0 && rng.nextInt(100) < stats.burn) applyStatus(enemy, Side.ENEMY, Status.QUEMADURA, 3)
        gainEnergy(12)
    }

    private fun castSpell(sp: Spell) {
        if (hero.mp < sp.mp) { log("No tienes PM suficientes."); return }
        hero.mp -= sp.mp
        val m = effMag(hero)
        when (sp.kind) {
            SpellKind.DANO, SpellKind.DRENAR -> {
                push(EvType.SPELL, "Lanzas ${sp.name}.", Side.ENEMY, element = sp.element)
                var dmg = magical(m * sp.power, enemy.def) * elementMult(sp.element)
                if (enemy.has(Status.REFLEJO)) {
                    log("¡La coraza refleja la mitad del hechizo!")
                    dmg /= 2
                    damageHero(dmg, sp.element, "")
                    if (outcome != null) return
                }
                val dealt = damageEnemy(dmg, false, sp.element, weakText(sp.element))
                if (outcome != null) return
                if (sp.kind == SpellKind.DRENAR) healHero(dealt / 2)
                if (sp.status != null && rng.nextInt(100) < statusChance(sp.status, sp.chance)) {
                    applyStatus(enemy, Side.ENEMY, sp.status, sp.turns)
                }
                gainEnergy(8)
            }
            SpellKind.CURA -> {
                push(EvType.SPELL, "Lanzas ${sp.name}.", Side.HERO, element = sp.element)
                healHero((hero.maxHp * sp.power + m).roundToInt())
            }
            SpellKind.ESCUDO -> {
                push(EvType.SPELL, "Lanzas ${sp.name}.", Side.HERO, element = sp.element)
                applyStatus(hero, Side.HERO, Status.ESCUDO, sp.turns, (hero.maxHp * sp.power).roundToInt())
            }
            SpellKind.PURIFICAR -> {
                push(EvType.SPELL, "Lanzas ${sp.name}.", Side.HERO, element = sp.element)
                clearNegatives(hero)
                applyStatus(hero, Side.HERO, Status.REGEN, sp.turns)
            }
        }
    }

    private fun useItem(c: Consumable) {
        val have = inventory[c] ?: 0
        if (have <= 0) { log("No te quedan."); return }
        inventory[c] = have - 1
        when (c) {
            Consumable.POCION -> { log("Usas una Poción."); healHero(hero.maxHp * 40 / 100) }
            Consumable.HIPOCION -> { log("Usas una Hi-Poción."); healHero(hero.maxHp * 80 / 100) }
            Consumable.ETER -> {
                val mp = hero.maxMp / 2
                hero.mp = min(hero.maxMp, hero.mp + mp)
                push(EvType.HEAL_HERO, "Usas un Éter. +$mp PM.", Side.HERO, amount = 0)
            }
            Consumable.PANACEA -> { log("Usas una Panacea."); clearNegatives(hero); push(EvType.STATUS, "Te sientes limpio.", Side.HERO) }
            Consumable.BOMBA -> {
                push(EvType.SPELL, "¡Lanzas una Bomba!", Side.ENEMY, element = Element.FUEGO)
                val frac = when { def.boss -> 0.07; def.elite -> 0.18; else -> 0.25 }
                damageEnemy(max(20.0, enemy.maxHp * frac), false, Element.FUEGO, "")
            }
            Consumable.TONICO -> { log("Bebes un Tónico de furia."); applyStatus(hero, Side.HERO, Status.FURIA, 3) }
            Consumable.CARGA -> { energy = 100; push(EvType.STATUS, "¡Tu energía de invocación está al máximo!", Side.HERO) }
            else -> log("Eso no sirve en batalla.")
        }
    }

    private fun summon(s: SummonDef) {
        if (!canSummon) { log("No puedes invocar ahora."); return }
        energy = 0
        val lv = summonLevels[s.id] ?: 1
        val lessTurns = (lv - 1) / 2
        push(EvType.SUMMON, "¡Invocas a ${s.name}!", Side.ENEMY, sprite = s.id)
        when (s.id) {
            "salamandra" -> {
                val dmg = magical(effMag(hero) * (3.0 + 0.4 * (lv - 1)), enemy.def) * elementMult(Element.FUEGO)
                damageEnemy(dmg, true, Element.FUEGO, weakText(Element.FUEGO))
                if (outcome != null) return
                applyStatus(enemy, Side.ENEMY, Status.QUEMADURA, 3)
                log("Las llamas también te alcanzan…")
                applyStatus(hero, Side.HERO, Status.QUEMADURA, 4 - lessTurns)
            }
            "golem" -> {
                val sh = (hero.maxHp * (0.6 + 0.08 * (lv - 1))).roundToInt()
                applyStatus(hero, Side.HERO, Status.ESCUDO, 3, sh)
                applyStatus(hero, Side.HERO, Status.REFLEJO, 3)
                log("La piedra te cubre, pero te pesa.")
                applyStatus(hero, Side.HERO, Status.PESADO, 4 - lessTurns)
            }
            "espectro" -> {
                var steal = enemy.hp * (0.22 + 0.03 * (lv - 1))
                if (def.boss) steal = min(steal, enemy.maxHp * (0.08 + 0.01 * (lv - 1)))
                val dealt = damageEnemy(steal, false, Element.SOMBRA, "")
                if (outcome != null) return
                healHero(dealt)
                log("Una voz fría te susurra…")
                applyStatus(hero, Side.HERO, Status.MALDICION, 5 - lessTurns)
            }
            "dragon" -> {
                hero.mp = 0
                val backfire = 30 - 5 * (lv - 1)
                if (rng.nextInt(100) < backfire) {
                    log("¡El Dragón del Caos se vuelve contra ti!")
                    damageHero(hero.maxHp * 0.30, Element.CAOS, "")
                    if (outcome == null) applyStatus(hero, Side.HERO, Status.ATURDIDO, 1)
                } else {
                    val power = (effAtk(hero) + effMag(hero)) / 2.0 * (5.0 + 0.6 * (lv - 1))
                    damageEnemy(physical(power, enemy.def) * elementMult(Element.CAOS), true, Element.CAOS, "¡CAOS!")
                }
            }
        }
    }

    // ----------------------------------------------------------------- enemigo

    private fun enemyTurn() {
        if (enemy.has(Status.ATURDIDO)) {
            log("${enemy.name} está aturdido.")
            if (charging) {
                charging = false
                log("¡El aturdimiento interrumpe su ataque!")
                intent = pickIntent()
            }
            endTurn(enemy, Side.ENEMY)
            return
        }
        val actions = if (def.doubleBelow > 0 && enemy.hpFrac() < def.doubleBelow) 2 else 1
        for (i in 0 until actions) {
            if (outcome != null) return
            enemyAct()
        }
        if (outcome == null) endTurn(enemy, Side.ENEMY)
    }

    private fun enemyAct() {
        val m = intent
        if (m.kind == MoveKind.CARGA && !charging) {
            charging = true
            push(EvType.CHARGE, "${enemy.name} se prepara para ${m.name}. ¡Defiéndete!", Side.ENEMY)
            return
        }
        charging = false
        if (m.once) usedOnce.add(m.name)
        execute(m)
        if (outcome == null) intent = pickIntent()
    }

    private fun execute(m: Move) {
        val atkV = effAtk(enemy)
        fun variance() = 0.9 + rng.nextDouble() * 0.2
        when (m.kind) {
            MoveKind.ATAQUE, MoveKind.CARGA -> {
                push(EvType.ENEMY_LUNGE, "${enemy.name} usa ${m.name}.")
                if (m.kind != MoveKind.CARGA && heroDodges()) return
                val crit = m.kind == MoveKind.ATAQUE && rng.nextInt(100) < 5
                val raw = atkV * m.power * variance() * if (crit) 1.5 else 1.0
                val dmg = if (m.element == Element.FISICO) physical(raw, effDef(hero)) else magical(raw, effDef(hero))
                damageHero(dmg, m.element, if (crit) "¡Golpe crítico!" else "")
                if (outcome == null) maybeStatus(m)
            }
            MoveKind.MULTI -> {
                push(EvType.ENEMY_LUNGE, "${enemy.name} usa ${m.name}.")
                repeat(2) {
                    if (outcome != null) return
                    if (!heroDodges()) damageHero(physical(atkV * m.power * variance(), effDef(hero)), Element.FISICO, "")
                }
            }
            MoveKind.HECHIZO -> {
                push(EvType.SPELL, "${enemy.name} lanza ${m.name}.", Side.HERO, element = m.element)
                damageHero(magical(atkV * m.power * variance(), effDef(hero)), m.element, "")
                if (outcome == null) maybeStatus(m)
            }
            MoveKind.BUFF -> {
                val s = m.status ?: return
                log("${enemy.name} usa ${m.name}.")
                if (s == Status.ESCUDO) applyStatus(enemy, Side.ENEMY, s, m.turns, (enemy.maxHp * m.power).roundToInt())
                else applyStatus(enemy, Side.ENEMY, s, m.turns)
            }
            MoveKind.DEBUFF -> {
                push(EvType.ENEMY_LUNGE, "${enemy.name} usa ${m.name}.")
                if (m.power > 0) {
                    damageHero(physical(atkV * m.power * variance(), effDef(hero)), m.element, "")
                    if (outcome != null) return
                }
                maybeStatus(m)
            }
            MoveKind.DRENAR -> {
                push(EvType.ENEMY_LUNGE, "${enemy.name} usa ${m.name}.")
                if (heroDodges()) return
                val dealt = damageHero(physical(atkV * m.power * variance(), effDef(hero)), Element.SOMBRA, "")
                if (outcome == null && dealt > 0) healEnemy(dealt / 2)
            }
            MoveKind.CURAR -> {
                log("${enemy.name} usa ${m.name}.")
                healEnemy((enemy.maxHp * m.power).roundToInt())
            }
        }
    }

    private fun maybeStatus(m: Move) {
        val s = m.status ?: return
        if (rng.nextInt(100) < m.chance) {
            applyStatus(hero, Side.HERO, s, m.turns)
            m.status2?.let { applyStatus(hero, Side.HERO, it, m.turns) }
        }
    }

    private fun heroDodges(): Boolean {
        if (rng.nextInt(100) < stats.dodge) {
            push(EvType.MISS, "¡Esquivas el ataque!", Side.HERO)
            return true
        }
        return false
    }

    private fun pickIntent(): Move {
        val f = enemy.hpFrac()
        val options = def.moves.filter { m ->
            f < m.onlyBelow && f > m.onlyAbove && !(m.once && m.name in usedOnce) &&
                !(m.kind == MoveKind.BUFF && m.status != null && enemy.has(m.status)) &&
                !(m.kind == MoveKind.DEBUFF && m.status != null && m.power == 0.0 && hero.has(m.status)) &&
                !(m.kind == MoveKind.CURAR && f > 0.85)
        }.ifEmpty { def.moves.take(1) }
        val total = options.sumOf { it.weight }
        var r = rng.nextInt(total)
        for (m in options) {
            r -= m.weight
            if (r < 0) return m
        }
        return options.last()
    }

    // ----------------------------------------------------------------- reglas

    private fun effSpd(f: Fighter): Int {
        var s = f.spd.toDouble()
        if (f.has(Status.LENTO)) s *= 0.7
        if (f.has(Status.PESADO)) s *= 0.5
        return max(1, s.roundToInt())
    }

    private fun effAtk(f: Fighter): Double {
        var a = f.atk.toDouble()
        if (f.has(Status.FURIA)) a *= 1.3
        if (f.has(Status.DEBIL)) a *= 0.7
        return a
    }

    private fun effMag(f: Fighter): Double {
        var a = f.mag.toDouble()
        if (f.has(Status.DEBIL)) a *= 0.85
        return a
    }

    private fun effDef(f: Fighter): Double {
        var d = f.def.toDouble()
        if (f.has(Status.MALDICION)) d *= 0.8
        return d
    }

    private fun physical(raw: Double, def: Number): Double { val d = def.toDouble(); return raw * raw / (raw + d) }
    private fun magical(raw: Double, def: Number): Double { val d = def.toDouble() * 0.5; return raw * raw / (raw + d) }

    private fun elementMult(e: Element) = when (e) {
        in def.weak -> 1.5
        in def.resist -> if (e == Element.FISICO) 0.65 else 0.5
        else -> 1.0
    }

    private fun weakText(e: Element) = when (e) {
        in def.weak -> "¡Es débil a ${e.label.lowercase()}!"
        in def.resist -> "Resiste ${e.label.lowercase()}…"
        else -> ""
    }

    private fun statusChance(s: Status, chance: Int) =
        if (def.boss && (s == Status.ATURDIDO || s == Status.LENTO)) chance / 2 else chance

    private fun damageEnemy(amount: Double, crit: Boolean, e: Element, note: String): Int {
        var dmg = amount
        if (enemy.has(Status.VULNERABLE)) dmg *= 1.3
        var d = max(1, dmg.roundToInt())
        val sh = enemy.statuses[Status.ESCUDO]
        if (sh != null) {
            val absorbed = min(sh.value, d)
            sh.value -= absorbed
            d -= absorbed
            if (sh.value <= 0) enemy.statuses.remove(Status.ESCUDO)
            if (d == 0) { push(EvType.HIT_ENEMY, "El escudo absorbe el golpe.", Side.ENEMY, 0, crit, e); return 0 }
        }
        enemy.hp = max(0, enemy.hp - d)
        push(EvType.HIT_ENEMY, note, Side.ENEMY, d, crit, e)
        if (enemy.hp <= 0) {
            outcome = Outcome.VICTORY
            push(EvType.VICTORY, "¡${enemy.name} ha caído!")
        }
        return d
    }

    private fun damageHero(amount: Double, e: Element, note: String): Int {
        var dmg = amount
        if (defending) dmg *= 0.4
        if (hero.has(Status.VULNERABLE)) dmg *= 1.3
        var d = max(1, dmg.roundToInt())
        val sh = hero.statuses[Status.ESCUDO]
        if (sh != null) {
            val absorbed = min(sh.value, d)
            sh.value -= absorbed
            d -= absorbed
            if (sh.value <= 0) hero.statuses.remove(Status.ESCUDO)
        }
        gainEnergy(8)
        if (d == 0) {
            push(EvType.HIT_HERO, "Tu escudo lo absorbe todo.", Side.HERO, 0, false, e)
            return 0
        }
        hero.hp = max(0, hero.hp - d)
        push(EvType.HIT_HERO, if (defending && note.isEmpty()) "Te defiendes y reduces el daño." else note,
            Side.HERO, d, false, e)
        if (hero.has(Status.REFLEJO) && enemy.hp > 0) {
            val back = max(1, d * 30 / 100)
            enemy.hp = max(0, enemy.hp - back)
            push(EvType.HIT_ENEMY, "La piedra devuelve el golpe.", Side.ENEMY, back, false, Element.FISICO)
            if (enemy.hp <= 0) {
                outcome = Outcome.VICTORY
                push(EvType.VICTORY, "¡${enemy.name} ha caído!")
                return d
            }
        }
        if (hero.hp <= 0) heroFalls()
        return d
    }

    private fun heroFalls() {
        val f = inventory[Consumable.FENIX] ?: 0
        if (f > 0) {
            inventory[Consumable.FENIX] = f - 1
            hero.hp = max(1, hero.maxHp * 30 / 100)
            clearNegatives(hero)
            push(EvType.REVIVE, "¡La Pluma de fénix arde y te devuelve a la vida!", Side.HERO, hero.hp)
        } else {
            outcome = Outcome.DEFEAT
            push(EvType.DEFEAT, "Has caído…")
        }
    }

    private fun healHero(amount: Int, silent: Boolean = false) {
        var a = amount
        if (hero.has(Status.MALDICION)) a /= 2
        a = min(a, hero.maxHp - hero.hp)
        if (a <= 0) return
        hero.hp += a
        push(EvType.HEAL_HERO, if (silent) "" else "Recuperas $a de vida.", Side.HERO, a)
    }

    private fun healEnemy(amount: Int) {
        val a = min(amount, enemy.maxHp - enemy.hp)
        if (a <= 0) return
        enemy.hp += a
        push(EvType.HEAL_ENEMY, "${enemy.name} recupera $a de vida.", Side.ENEMY, a)
    }

    private fun gainEnergy(base: Int) {
        energy = min(100, energy + (base * (1 + stats.energyBonus / 100.0)).roundToInt())
    }

    private fun applyStatus(f: Fighter, side: Side, s: Status, turns: Int, value: Int = 0) {
        val cur = f.statuses[s]
        if (s == Status.ESCUDO) {
            f.statuses[s] = StatusInst(max(turns, cur?.turns ?: 0), (cur?.value ?: 0) + value)
        } else {
            f.statuses[s] = StatusInst(max(turns, cur?.turns ?: 0))
        }
        val who = if (side == Side.HERO) "Tienes" else "${f.name} tiene"
        push(EvType.STATUS, "$who ${s.label.lowercase()}.", side)
    }

    private fun clearNegatives(f: Fighter) {
        f.statuses.keys.filter { !it.good }.forEach { f.statuses.remove(it) }
    }

    /** Fin del turno de un luchador: daño por veneno o quemadura, regeneración y duración de estados. */
    private fun endTurn(f: Fighter, side: Side) {
        val isHero = side == Side.HERO
        val dotPct = when { isHero -> 6; def.boss -> 2; else -> 4 }
        if (f.has(Status.QUEMADURA)) dot(f, side, f.maxHp * dotPct / 100, "La quemadura duele.")
        if (outcome != null) return
        if (f.has(Status.VENENO)) dot(f, side, f.maxHp * (dotPct - 1) / 100, "El veneno te debilita.".let {
            if (isHero) it else "${f.name} sufre por el veneno."
        })
        if (outcome != null) return
        if (f.has(Status.REGEN)) {
            val pct = if (isHero) 8 else 5
            if (isHero) healHero(f.maxHp * pct / 100) else healEnemy(f.maxHp * pct / 100)
        }
        val it = f.statuses.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            e.value.turns -= 1
            if (e.value.turns <= 0) it.remove()
        }
    }

    private fun dot(f: Fighter, side: Side, amount: Int, text: String) {
        val d = max(1, amount)
        f.hp = max(0, f.hp - d)
        push(if (side == Side.HERO) EvType.HIT_HERO else EvType.HIT_ENEMY, text, side, d, false, null)
        if (f.hp <= 0) {
            if (side == Side.ENEMY) {
                outcome = Outcome.VICTORY
                push(EvType.VICTORY, "¡${enemy.name} ha caído!")
            } else heroFalls()
        }
    }

    // ----------------------------------------------------------------- eventos

    private fun log(text: String) = push(EvType.LOG, text)

    private fun push(
        type: EvType, text: String, side: Side? = null, amount: Int = 0, crit: Boolean = false,
        element: Element? = null, dice: List<Int> = emptyList(), sprite: String? = null
    ) {
        events.add(
            Ev(
                type, text, side, amount, crit, element, dice, sprite,
                hero.hp, hero.mp, enemy.hp, energy, hero.shield, enemy.shield,
                hero.statuses.mapValues { it.value.turns }, enemy.statuses.mapValues { it.value.turns }
            )
        )
    }
}
