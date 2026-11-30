package com.rsgitindy.rmstuner

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow

enum class Temperament(val label: String) {
    AUTOMATIC("Automatic"), NONE("None (equal temperament)"),
    UPRIGHT("Upright piano stretch"), GRAND("Grand piano stretch"),
    CONCERT("Concert grand stretch"), JUST("Just intonation"),
    PYTHAGOREAN("Pythagorean"), CUSTOM("Custom pitch classes"),
    HORN("Horn harmonic partial")
}

data class Tuning(
    val profile: Temperament = Temperament.AUTOMATIC,
    val tonic: Int = 0,
    val custom: List<Double> = List(12) { 0.0 },
    val fundamental: Int = 29,
    val partial: Int = 4
) {
    fun active(instrument: Int) = if (profile == Temperament.AUTOMATIC) {
        when (instrument) {
            11 -> Temperament.UPRIGHT
            12 -> Temperament.GRAND
            13 -> Temperament.CONCERT
            else -> Temperament.NONE
        }
    } else profile

    fun target(note: Int, a4: Double, instrument: Int): Double {
        val active = active(instrument)
        return a4 * 2.0.pow((note - 69) / 12.0 + offset(note, active) / 1200.0)
    }

    fun reading(hz: Double, a4: Double, instrument: Int, lock: Int?, confirmed: Int? = null): Reading? {
        val nearest = lock ?: confirmed ?: if (active(instrument) == Temperament.NONE) Pitch.midi(hz, a4)
        else {
            val estimate = Pitch.midi(hz, a4)
            (estimate - 2..estimate + 2).minBy { abs(Pitch.cents(hz, target(it, a4, instrument))) }
        }
        val cents = Pitch.cents(hz, target(nearest, a4, instrument))
        if (lock != null && abs(cents) > Pitch.FOCUS_CENTS + 1e-8) return null
        return Pitch.forNote(nearest, cents, hz)
    }

    private fun offset(note: Int, active: Temperament): Double {
        val degree = Math.floorMod(note - tonic, 12)
        val anchor = Math.floorMod(69 - tonic, 12)
        return when (active) {
            Temperament.JUST -> ratioOffset(just, degree) - ratioOffset(just, anchor)
            Temperament.PYTHAGOREAN -> ratioOffset(pythagorean, degree) - ratioOffset(pythagorean, anchor)
            Temperament.CUSTOM -> custom[Math.floorMod(note, 12)] - custom[9]
            Temperament.UPRIGHT -> stretch(note, upright)
            Temperament.GRAND -> stretch(note, grand)
            Temperament.CONCERT -> stretch(note, concert)
            Temperament.HORN -> {
                val semitones = Pitch.cents(partial.toDouble(), 1.0) / 100.0
                val nearest = floor(semitones + 0.5).toInt()
                if (note == fundamental + nearest && note != 69) (semitones - nearest) * 100 else 0.0
            }
            else -> 0.0
        }
    }

    private fun stretch(note: Int, curve: DoubleArray): Double {
        val key = note.coerceIn(anchors.first(), anchors.last())
        val hi = anchors.indexOfFirst { it >= key }
        if (hi == 0) return curve[0]
        val lo = hi - 1
        val fraction = (key - anchors[lo]).toDouble() / (anchors[hi] - anchors[lo])
        return curve[lo] + fraction * (curve[hi] - curve[lo])
    }

    private fun ratioOffset(scale: DoubleArray, degree: Int) = 1200 * ln(scale[degree]) / ln(2.0) - 100 * degree

    companion object {
        private val just = doubleArrayOf(1.0, 16.0/15, 9.0/8, 6.0/5, 5.0/4, 4.0/3,
            45.0/32, 3.0/2, 8.0/5, 5.0/3, 9.0/5, 15.0/8)
        private val pythagorean = doubleArrayOf(1.0, 256.0/243, 9.0/8, 32.0/27,
            81.0/64, 4.0/3, 729.0/512, 3.0/2, 128.0/81, 27.0/16, 16.0/9, 243.0/128)
        private val anchors = intArrayOf(21, 33, 45, 57, 69, 81, 93, 105, 108)
        private val upright = doubleArrayOf(-22.0, -13.0, -6.0, -2.0, 0.0, 3.0, 10.0, 26.0, 34.0)
        private val grand = doubleArrayOf(-16.0, -9.0, -4.0, -1.5, 0.0, 2.5, 9.0, 24.0, 32.0)
        private val concert = doubleArrayOf(-11.0, -6.0, -3.0, -1.0, 0.0, 2.0, 8.0, 23.0, 31.0)
    }
}
