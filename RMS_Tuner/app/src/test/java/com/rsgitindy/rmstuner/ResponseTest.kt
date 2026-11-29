package com.rsgitindy.rmstuner
import org.junit.Test
import org.junit.Assert.*
class ResponseTest {
 @Test fun target(){assertNull(Pitch.targetReading(440.0,440.0,70));assertEquals("B♭",Pitch.targetReading(466.16,440.0,70)!!.note)}
 @Test fun average(){val s=Response();s.add(Pitch.reading(439.0),0,250,440.0,null);val r=s.add(Pitch.reading(441.0),100,250,440.0,null);assertEquals(440.0,r.hz,.01);assertEquals(523.25,s.add(Pitch.reading(523.25),120,250,440.0,null).hz,.01);assertTrue(s.changed)}
 @Test fun level(){assertEquals(-20.0,Pitch.level(FloatArray(100){.1f}),.001)}
}
