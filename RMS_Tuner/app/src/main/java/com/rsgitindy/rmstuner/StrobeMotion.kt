package com.rsgitindy.rmstuner

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sin

internal class StrobeMotion {
    val phases = FloatArray(3)
    var reflection = 0f
        private set
    private var reflectionTime = 0.0
    private var velocity = 0.0

    fun advance(seconds: Double, cents: Double, tolerance: Double, live: Boolean, ringsEnabled: Boolean) {
        if (live) {
            if (ringsEnabled) {
                val speed = sign(cents) * max(abs(cents) - tolerance, 0.0) * 0.42
                velocity += (speed - velocity) * (1 - exp(-seconds / 0.07))
                for (i in phases.indices) {
                    phases[i] = ((phases[i] + velocity * seconds * (1 shl i)) % 360).toFloat()
                }
            } else {
                velocity = 0.0
            }
            reflectionTime = (reflectionTime + seconds) % 5.0
            val angle = 8 * sin(reflectionTime * 2 * Math.PI / 5)
            reflection += ((angle - reflection) * (1 - exp(-seconds / 0.12))).toFloat()
        } else {
            velocity = 0.0
            reflection *= exp(-seconds / 0.25).toFloat()
            if (abs(reflection) < .05f) {
                reflection = 0f
                reflectionTime = 0.0
            }
        }
    }
}

internal fun intonationColor(cents: Double, tolerance: Double): Int {
    val error = abs(cents)
    val yellowAt = if (tolerance < 10) 10.0 else (tolerance + 20) / 2
    val green = 0xff70f54c.toInt()
    val yellow = 0xffffd740.toInt()
    val red = 0xffff4f38.toInt()
    return when {
        error <= tolerance -> green
        error < yellowAt -> blendColor(green, yellow, (error - tolerance) / (yellowAt - tolerance))
        error < 20 -> blendColor(yellow, red, (error - yellowAt) / (20 - yellowAt))
        else -> red
    }
}

private fun blendColor(from: Int, to: Int, fraction: Double): Int {
    fun channel(shift: Int): Int {
        val a = from ushr shift and 255
        val b = to ushr shift and 255
        return (a + (b - a) * fraction).toInt() shl shift
    }
    return 0xff000000.toInt() or channel(16) or channel(8) or channel(0)
}
