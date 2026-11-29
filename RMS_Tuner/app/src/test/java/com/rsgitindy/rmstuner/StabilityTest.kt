package com.rsgitindy.rmstuner
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*
class StabilityTest {
 @Test fun noisySine(){val rng=java.util.Random(42);for(noise in listOf(.01,.03,.06)){val x=FloatArray(4096){i->(.3*sin(2*PI*440*i/48000)+noise*rng.nextGaussian()).toFloat()};assertEquals(440.0,Pitch.detect(x,48000)!!,3.0)}}
 @Test fun gateDoesNotChase(){val g=NoiseGate();repeat(500){assertTrue(g.update(-35.0,false,true,-60.0)<=-50)};assertTrue(g.accept(-40.0,g.update(-40.0,true,true,-60.0)))}
 @Test fun noteConfirmation(){val t=NoteTracker();val a=Pitch.reading(440.0);val b=Pitch.reading(220.0);assertNull(t.accept(a,0,100));assertEquals(a,t.accept(a,100,100));assertNull(t.accept(b,120,100));assertEquals(a,t.accept(a,140,100));assertNull(t.accept(b,160,100));assertEquals(b,t.accept(b,260,100));assertNull(t.accept(null,280,100))}
}
