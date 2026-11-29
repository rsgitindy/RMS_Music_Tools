package com.rsgitindy.rmstuner
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*
class StageEngineTest{
 private fun signal(vararg tones:Pair<Double,Double>)=FloatArray(8192){i->tones.sumOf{(f,a)->a*sin(2*PI*f*i/48000)}.toFloat()}
 @Test fun sine(){assertEquals(440.0,StageEngine().detect(signal(440.0 to .3),0,"Stage",25.0,5000.0)!!,1.0)}
 @Test fun competing(){val e=StageEngine();assertEquals(440.0,e.detect(signal(440.0 to .3,261.63 to .1,329.63 to .08),0,"Stage",25.0,5000.0)!!,2.0)}
 @Test fun focus(){assertEquals(440.0,StageEngine().detect(signal(440.0 to .1,261.63 to .4),0,"Stage",418.0,462.0,440.0)!!,2.0)}
 @Test fun ambiguous(){assertNull(StageEngine().detect(signal(440.0 to .3,261.63 to .3),0,"Stage",25.0,5000.0))}
 @Test fun harmonics(){assertEquals(220.0,StageEngine().detect(signal(220.0 to .08,440.0 to .3,660.0 to .2,880.0 to .12),0,"Stage",25.0,5000.0)!!,2.0)}
 @Test fun background(){val e=StageEngine();e.learn(2);repeat(2){assertNull(e.detect(signal(261.63 to .3),it.toLong(),"Stage",25.0,5000.0))};assertEquals(440.0,e.detect(signal(261.63 to .3,440.0 to .2),50,"Stage",25.0,5000.0)!!,2.0)}
}
