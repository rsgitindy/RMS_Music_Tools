package com.rsgitindy.rmstuner
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*
class StabilityTest {
 @Test fun noisySine(){val rng=java.util.Random(42);for(noise in listOf(.01,.03,.06)){val x=FloatArray(4096){i->(.3*sin(2*PI*440*i/48000)+noise*rng.nextGaussian()).toFloat()};assertEquals(440.0,Pitch.detect(x,48000)!!,3.0)}}
 @Test fun automaticStartsAtMinus40AndTracksOnlyBackground() {
  val g = NoiseGate()
  val first = g.update(-53.0, false, true, -60.0)
  assertEquals(-40.0, first, .001)
  assertFalse(g.accept(-53.0, first))
  repeat(500) { g.update(-35.0, false, true, -60.0) }
  val adapted = g.update(-12.0, true, true, -60.0)
  assertEquals(-29.0, adapted, .01)
  assertFalse(g.accept(-35.0, adapted))
  assertTrue(g.accept(-25.0, adapted))
  assertEquals(-60.0, g.update(-35.0, false, false, -60.0), .001)
  g.reset()
  assertEquals(-40.0, g.update(-65.0, false, true, -60.0), .001)
 }
 @Test fun noteConfirmation(){val t=NoteTracker();val a=Pitch.reading(440.0);val b=Pitch.reading(220.0);assertNull(t.accept(a,0,100));assertEquals(a,t.accept(a,100,100));assertNull(t.accept(b,120,100));assertEquals(a,t.accept(a,140,100));assertNull(t.accept(b,160,100));assertEquals(b,t.accept(b,260,100));assertNull(t.accept(null,280,100))}
}
