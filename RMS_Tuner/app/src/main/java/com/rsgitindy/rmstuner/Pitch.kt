package com.rsgitindy.rmstuner
import kotlin.math.*
data class Reading(val note:String,val octave:Int,val cents:Double,val hz:Double)
object Pitch {
 fun reading(hz:Double,a4:Double=440.0):Reading {
  val midi=69+12*ln(hz/a4)/ln(2.0); val n=midi.roundToInt()
  return Reading(arrayOf("C","C♯","D","D♯","E","F","F♯","G","G♯","A","A♯","B")[Math.floorMod(n,12)],Math.floorDiv(n,12)-1,(midi-n)*100,hz)
 }
 // YIN cumulative mean normalized difference, with parabolic interpolation.
 fun detect(x:FloatArray,rate:Int):Double? {
  val half=x.size/2; val maxLag=min(half-1,rate/25); val minLag=max(2,rate/5000)
  if(maxLag<=minLag+1 || sqrt(x.sumOf{(it*it).toDouble()}/x.size)<0.003) return null
  val d=DoubleArray(maxLag+1); var sum=0.0
  for(t in 1..maxLag){var v=0.0; for(i in 0 until half){val z=x[i]-x[i+t];v+=z*z};sum+=v;d[t]=if(sum>0) v*t/sum else 1.0}
  var t=minLag
  while(t<maxLag-1){if(d[t]<0.15){while(t<maxLag-1 && d[t+1]<d[t])t++; val a=d[t-1];val b=d[t];val c=d[t+1];val den=a-2*b+c;val shift=if(abs(den)>1e-12) (0.5*(a-c)/den).coerceIn(-0.5,0.5) else 0.0;return rate/(t+shift)};t++}
  return null
 }
}
