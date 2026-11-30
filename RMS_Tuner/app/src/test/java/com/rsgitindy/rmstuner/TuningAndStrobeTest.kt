package com.rsgitindy.rmstuner

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.pow

class TuningAndStrobeTest {
    @Test fun automaticAndManualProfiles() {
        val auto = Tuning()
        assertEquals(Temperament.NONE, auto.active(0))
        assertEquals(Temperament.NONE, auto.active(6))
        assertEquals(Temperament.NONE, auto.active(10))
        for ((i, preset) in listOf(Temperament.UPRIGHT, Temperament.GRAND, Temperament.CONCERT).withIndex()) {
            assertEquals(preset, auto.active(11 + i))
        }
        val manual = Tuning(profile = Temperament.PYTHAGOREAN)
        assertEquals(manual.active(6), manual.active(11))
        val equal = Tuning(profile = Temperament.NONE)
        for (note in 12..120) {
            assertEquals(442 * 2.0.pow((note - 69) / 12.0), equal.target(note, 442.0, 11), 0.0)
        }
    }

    @Test fun targetsFollowSourcedRatiosAndRemainAnchored() {
        val just = Tuning(profile = Temperament.JUST)
        val fifths = Tuning(profile = Temperament.PYTHAGOREAN)
        assertEquals(1.25, just.target(64, 440.0, 0) / just.target(60, 440.0, 0), 1e-12)
        assertEquals(81.0/64, fifths.target(64, 440.0, 0) / fifths.target(60, 440.0, 0), 1e-12)
        assertEquals(1.5, just.copy(tonic = 2).let { it.target(69, 440.0, 0) / it.target(62, 440.0, 0) }, 1e-12)

        val horn = Tuning(profile = Temperament.HORN, fundamental = 36, partial = 7)
        assertEquals(7.0, horn.target(70, 440.0, 0) / horn.target(36, 440.0, 0), 1e-12)
        val custom = Tuning(profile = Temperament.CUSTOM, custom = List(12) { it.toDouble() * 2 })
        assertEquals(-18.0, Pitch.cents(custom.target(60, 440.0, 0), Tuning().target(60, 440.0, 0)), 1e-9)
        for (profile in Temperament.values()) {
            assertEquals(443.0, custom.copy(profile = profile).target(69, 443.0, 11), 0.0)
        }
    }

    @Test fun pianoInterpolationAndCorrectedFocus() {
        val equal = Tuning()
        val grand = Tuning(profile = Temperament.GRAND)
        fun offset(n: Int) = Pitch.cents(grand.target(n, 440.0, 0), equal.target(n, 440.0, 0))
        assertEquals(-16.0, offset(21), 1e-8)
        assertEquals(-6.5, offset(39), 1e-8)
        assertEquals(32.0, offset(108), 1e-8)
        val hz = grand.target(105, 440.0, 0)
        assertEquals(105, grand.reading(hz, 440.0, 0, null)!!.midi)
        assertEquals(0.0, grand.reading(hz, 440.0, 0, 105)!!.cents, 1e-8)
        assertNull(grand.reading(hz * 2.0.pow(76.0/1200), 440.0, 0, 105))
        assertEquals(74.0, grand.reading(hz * 2.0.pow(74.0/1200), 440.0, 0, 105)!!.cents, 1e-8)
    }

    @Test fun strobeRatiosDirectionToleranceAndLoss() {
        for (direction in listOf(1, -1)) {
            val state = StrobeMotion()
            repeat(10) { state.advance(.016, direction * 28.0, 3.0, true, true) }
            val phases = state.phases.copyOf()
            assertTrue(phases[0] * direction > 0)
            assertEquals(phases[0] * 2, phases[1], .0001f)
            assertEquals(phases[0] * 4, phases[2], .0001f)
            repeat(60) { state.advance(.016, 0.0, 3.0, true, true) }
            val stopped = state.phases.copyOf()
            state.advance(.016, 0.0, 3.0, true, true)
            assertArrayEquals(stopped, state.phases, .0001f)
            assertTrue(state.reflection != 0f)
            repeat(150) { state.advance(.016, 20.0, 3.0, false, true) }
            assertArrayEquals(stopped, state.phases, .0001f)
            assertEquals(0f, state.reflection, .0001f)
        }
    }

    @Test fun intonationColorsStayContinuousAtHighTolerance() {
        assertEquals(0xff70f54c.toInt(), intonationColor(3.0, 3.0))
        assertEquals(0xffffd740.toInt(), intonationColor(-10.0, 3.0))
        assertEquals(0xffff4f38.toInt(), intonationColor(-26.0, 3.0))
        assertEquals(intonationColor(0.0, 15.0), intonationColor(-15.0, 15.0))
        assertEquals(intonationColor(15.00001, 15.0), intonationColor(-15.00001, 15.0))
        assertEquals(0xffffd740.toInt(), intonationColor(17.5, 15.0))
    }
}
