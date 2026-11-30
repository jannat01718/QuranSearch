package com.islamic.sangi.logic

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.sin

/**
 * The two built-in sounds of the HTML (`synth("chime")` / `synth("bell")`), rendered to 16-bit mono PCM.
 *
 * Same maths as the Web Audio code: every tone is a sine whose gain goes from 0.0001 up to `vol` over 0.03 s
 * (exponentialRampToValueAtTime) and back down to 0.0001 at the end of `dur`; the oscillator stops 0.05 s later.
 * Chime = 523.25 / 659.25 / 783.99 / 1046.5 Hz, 0.42 s apart, 1.4 s each, vol 0.3.
 * Bell  = 880 Hz (3 s, .35) + 1320 Hz (2.2 s, .15) + 2217 Hz (1.4 s, .07), all starting together.
 *
 * Pure Kotlin (no Android classes), so it can be run with plain kotlinc.
 */
object ToneSynth {
    const val SAMPLE_RATE = 44100
    private const val FLOOR = 0.0001
    private const val ATTACK = 0.03
    private const val TAIL = 0.05

    private class Tone(val freq: Double, val start: Double, val dur: Double, val vol: Double)

    private val CHIME = listOf(523.25, 659.25, 783.99, 1046.5).mapIndexed { i, f -> Tone(f, i * 0.42, 1.4, 0.3) }
    private val BELL = listOf(Tone(880.0, 0.0, 3.0, 0.35), Tone(1320.0, 0.0, 2.2, 0.15), Tone(2217.0, 0.0, 1.4, 0.07))

    private fun tones(kind: String) = if (kind == "bell") BELL else CHIME

    /** Gain of one tone [t] seconds after its own start (the two exponential ramps of tone()). */
    private fun gain(t: Double, dur: Double, vol: Double): Double = when {
        t < 0.0 || t >= dur -> 0.0
        t < ATTACK -> FLOOR * (vol / FLOOR).pow(t / ATTACK)
        else -> vol * (FLOOR / vol).pow((t - ATTACK) / (dur - ATTACK))
    }

    /** Length of the whole sound in seconds (end of the last tone + the 0.05 s the oscillator keeps running). */
    fun seconds(kind: String): Double = tones(kind).maxOf { it.start + it.dur } + TAIL

    fun durationMs(kind: String): Long = ceil(seconds(kind) * 1000.0).toLong()

    private val cache = HashMap<String, ShortArray>()

    /** PCM for "chime" or "bell" (anything else = chime, like the HTML). Rendered once, then reused. */
    @Synchronized
    fun pcm(kind: String): ShortArray {
        val key = if (kind == "bell") "bell" else "chime"
        return cache.getOrPut(key) { render(key) }
    }

    fun render(kind: String): ShortArray {
        val list = tones(kind)
        val n = ceil(seconds(kind) * SAMPLE_RATE).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            var sum = 0.0
            for (tone in list) {
                val local = t - tone.start
                val g = gain(local, tone.dur, tone.vol)
                if (g > 0.0) sum += g * sin(2.0 * PI * tone.freq * local)
            }
            out[i] = (sum * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }
}
