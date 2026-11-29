package com.rsgitindy.rmstuner
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*
class PitchTest {
 @Test fun reference(){val r=Pitch.reading(440.0);assertEquals("A",r.note);assertEquals(4,r.octave);assertEquals(0.0,r.cents,0.001)}
 @Test fun octave(){assertEquals(2,Pitch.reading(110.0).octave)}
 @Test fun sine(){for(hz in listOf(55.0,110.0,440.0,1000.0)){val x=FloatArray(4096){sin(2*PI*hz*it/48000).toFloat()};assertEquals(hz,Pitch.detect(x,48000)!!,hz*.003)}}
 @Test fun silence(){assertNull(Pitch.detect(FloatArray(4096),48000))}
}
