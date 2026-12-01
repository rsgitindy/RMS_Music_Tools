package com.rsgitindy.rmstuner

import kotlin.math.abs
import kotlin.math.exp

/** Rendering-only normalized cap positions. No feedback into measurement. */
internal class FaderMotion {
    var input = 0.0
        private set
    var intonation = .5
        private set
    private var hasNote = false
    fun advance(dt: Double, level: Double, pitch: Double?, held: Boolean, mode: Int): Boolean {
        val factor = when (mode) { 1 -> .5; 3 -> 2.0; else -> 1.0 }
        fun step(old: Double, target: Double, tau: Double): Double {
            if (mode == 0 || abs(old - target) < .0005) return target
            return old + (target - old) * (1 - exp(-dt.coerceAtLeast(0.0) / (tau * factor)))
        }
        input = step(input, level, if (level > input) .060 else .200)
        if (!held) { hasNote = false; intonation = .5 }
        if (pitch != null) {
            intonation = if (!hasNote) pitch else step(intonation, pitch, .120)
            hasNote = true
        }
        return abs(input - level) >= .0005 || (pitch != null && abs(intonation - pitch) >= .0005)
    }
}
