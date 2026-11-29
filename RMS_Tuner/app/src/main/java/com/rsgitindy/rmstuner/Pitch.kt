package com.rsgitindy.rmstuner
import kotlin.math.*
data class Reading(val note:String,val octave:Int,val cents:Double,val hz:Double)
object Pitch {
 private val names=arrayOf("C","C♯","D","E♭","E","F","F♯","G","A♭","A","B♭","B")
 fun midi(hz:Double,a4:Double)= (69+12*ln(hz/a4)/ln(2.0)).roundToInt()
 fun name(n:Int)=names[Math.floorMod(n,12)]+(Math.floorDiv(n,12)-1)
 fun level(x:FloatArray)=20*log10(sqrt(x.sumOf{(it*it).toDouble()}/x.size).coerceAtLeast(0.000001))
 fun reading(hz:Double,a4:Double=440.0):Reading=targetReading(hz,a4,null)!!
 fun targetReading(hz:Double,a4:Double,target:Int?):Reading?{
 val m=69+12*ln(hz/a4)/ln(2.0);val n=target?:m.roundToInt();val cents=(m-n)*100
 if(target!=null&&abs(cents)>75)return null
 return Reading(names[Math.floorMod(n,12)],Math.floorDiv(n,12)-1,cents,hz)
 }
 fun detect(x:FloatArray,rate:Int):Double? {
 val half=x.size/2;val maxLag=min(half-1,rate/25);val minLag=max(2,rate/5000)
 if(maxLag<=minLag+1||level(x)<-100)return null
 val d=DoubleArray(maxLag+1);var sum=0.0
 for(t in 1..maxLag){var v=0.0;for(i in 0 until half){val z=x[i]-x[i+t];v+=z*z};sum+=v;d[t]=if(sum>0)v*t/sum else 1.0}
 var t=minLag
 while(t<maxLag-1){if(d[t]<0.15){while(t<maxLag-1&&d[t+1]<d[t])t++;val a=d[t-1];val b=d[t];val c=d[t+1];val den=a-2*b+c;val shift=if(abs(den)>1e-12)(0.5*(a-c)/den).coerceIn(-0.5,0.5) else 0.0;return rate/(t+shift)};t++}
 return null
 }
}
class Response {
 private val values=java.util.ArrayDeque<Pair<Long,Double>>()
 private var note:String?=null
 var changed=false;private set
 fun reset(){values.clear();note=null;changed=false}
 fun add(r:Reading,now:Long,interval:Int,a4:Double,target:Int?):Reading{
 val key=r.note+r.octave;changed=key!=note;if(changed){values.clear();note=key}
 values.addLast(now to ln(r.hz));while(values.size>1&&now-values.first.first>interval)values.removeFirst()
 return Pitch.targetReading(exp(values.map{it.second}.average()),a4,target)?:r
 }
}
