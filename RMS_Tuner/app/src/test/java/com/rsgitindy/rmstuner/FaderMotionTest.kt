package com.rsgitindy.rmstuner
import org.junit.Assert.*
import org.junit.Test
class FaderMotionTest {
    @Test fun timeConstantAndFrameIndependence() {
        val a = FaderMotion()
        val b = FaderMotion()
        a.advance(.060, 1.0, null, false, 2)
        repeat(6) { b.advance(.010, 1.0, null, false, 2) }
        assertEquals(1 - kotlin.math.exp(-1.0), a.input, 1e-9)
        assertEquals(a.input, b.input, 1e-9)
        val old = a.input
        a.advance(.200, 0.0, null, false, 2)
        assertEquals(old * kotlin.math.exp(-1.0), a.input, 1e-9)
    }
    @Test fun holdAndOff() {
        val f = FaderMotion()
        f.advance(.01, .7, .8, true, 0)
        assertEquals(.7, f.input, 0.0)
        assertEquals(.8, f.intonation, 0.0)
        f.advance(.1, 0.0, null, true, 2)
        assertEquals(.8, f.intonation, 0.0)
        f.advance(.1, 0.0, null, false, 2)
        assertEquals(.5, f.intonation, 0.0)
    }
}
