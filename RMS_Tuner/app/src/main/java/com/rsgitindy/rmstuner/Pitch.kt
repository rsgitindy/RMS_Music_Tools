package com.rsgitindy.rmstuner
import kotlin.math.*
data class Reading(val note:String,val octave:Int,val cents:Double,val hz:Double) {
 val midi: Int get() = Pitch.midiOf(note, octave)
}
object Pitch {
 const val FOCUS_CENTS = 75.0
 private val names=arrayOf("C","C♯","D","E♭","E","F","F♯","G","A♭","A","B♭","B")
 fun cents(hz: Double, target: Double) = 1200 * ln(hz / target) / ln(2.0)
 fun midiOf(note: String, octave: Int) = (octave + 1) * 12 + names.indexOf(note)
 fun forNote(note: Int, cents: Double, hz: Double) =
  Reading(names[Math.floorMod(note, 12)], Math.floorDiv(note, 12) - 1, cents, hz)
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
 while(t<maxLag-1){if(d[t]<0.12){while(t<maxLag-1&&d[t+1]<d[t])t++;val a=d[t-1];val b=d[t];val c=d[t+1];val den=a-2*b+c;val shift=if(abs(den)>1e-12)(0.5*(a-c)/den).coerceIn(-0.5,0.5) else 0.0;return rate/(t+shift)};t++}
 return null
 }
}
class Response {
 private val values=java.util.ArrayDeque<Pair<Long,Double>>()
 private val pending = java.util.ArrayDeque<Pair<Long, Double>>()
 private var note: Int? = null
 var changed = false
  private set
 fun reset() {
  values.clear()
  pending.clear()
  note = null
  changed = false
 }

 fun add(r: Reading, now: Long, interval: Int, a4: Double, target: Int?): Reading =
  add(r, now, interval) { hz -> Pitch.targetReading(hz, a4, target) ?: r }

 fun add(r: Reading, now: Long, interval: Int, read: (Double) -> Reading): Reading {
  changed = r.midi != note
  if (changed) {
   reset()
   changed = true
   note = r.midi
  }
  while (values.isNotEmpty() && now - values.first.first > interval) values.removeFirst()
  val log = ln(r.hz)
  val previous = values.peekLast()
  if (previous != null && abs(log - previous.second) * 1200 / ln(2.0) > 25) {
   val candidate = pending.peekLast()
   if (candidate != null && (now - candidate.first > 65 ||
       abs(log - candidate.second) * 1200 / ln(2.0) > 20)) pending.clear()
   pending.addLast(now to log)
   if (pending.size < 3 && now - pending.first.first < 65) {
    return read(exp(values.map { it.second }.average()))
   }
   values.clear()
   values.addAll(pending)
  } else {
   values.addLast(now to log)
  }
  pending.clear()
  return read(exp(values.map { it.second }.average()))
 }
}

class NoiseGate {
 private var floor = -46.0
 private var active = false
 fun reset() { floor = -46.0; active = false }
 fun update(db: Double, pitched: Boolean, automatic: Boolean, manual: Double): Double {
  if (!automatic) return manual
  if (!pitched) {
   val background = db.coerceIn(-46.0, -26.0)
   val weight = if (background > floor) .02 else .005
   floor += (background - floor) * weight
  }
  return floor + 6.0
 }
 fun accept(db:Double,gate:Double):Boolean {active=db>=gate-(if(active)3.0 else 0.0);return active}
}
class NoteTracker {
 private var accepted:String?=null
 private var candidate:String?=null
 private var since=0L
 private var last=0L
 var confirmed: Reading? = null
  private set
 fun reset(){accepted=null;candidate=null;since=0;last=0;confirmed=null}
 fun accept(r:Reading?,now:Long,confirmation:Int):Reading? {
  if(r==null){candidate=null;return null}
  val key=r.note+r.octave
  if(key==accepted){candidate=null;last=now;confirmed=r;return r}
  if(key!=candidate||now-last>150){candidate=key;since=now}
  last=now
  if(now-since>=confirmation){accepted=key;candidate=null;confirmed=r;return r}
  return null
 }
}
