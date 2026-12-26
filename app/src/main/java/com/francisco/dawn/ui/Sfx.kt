package com.francisco.dawn.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.francisco.dawn.R

/** Efectos de sonido cortos con SoundPool. */
class Sfx(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()

    private val ids: Map<String, Int> = mapOf(
        "select" to R.raw.select, "coin" to R.raw.coin, "dice" to R.raw.dice, "step" to R.raw.step,
        "hit" to R.raw.hit, "crit" to R.raw.crit, "hurt" to R.raw.hurt, "miss" to R.raw.miss,
        "heal" to R.raw.heal, "magic" to R.raw.magic, "summon" to R.raw.summon, "levelup" to R.raw.levelup,
        "victory" to R.raw.victory, "defeat" to R.raw.defeat, "chest" to R.raw.chest, "boss" to R.raw.boss,
        "forge" to R.raw.forge
    ).mapValues { (_, res) -> pool.load(context, res, 1) }

    var enabled = true

    fun play(name: String) {
        if (!enabled) return
        val id = ids[name] ?: return
        pool.play(id, 0.8f, 0.8f, 1, 0, 1f)
    }

    fun release() = pool.release()
}
