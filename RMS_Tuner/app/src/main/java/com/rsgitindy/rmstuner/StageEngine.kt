package com.rsgitindy.rmstuner
import kotlin.math.*

/** Windowed, zero-padded FFT with interpolated peaks and harmonic scoring. */
class StageEngine(private val rate:Int=48000,private val size:Int=16384){
 data class Peak(val hz:Double,val power:Double)
 data class Candidate(val hz:Double,val score:Double)
 private val re=DoubleArray(size);private val im=DoubleArray(size)
 private var background=DoubleArray(size/2);private var learnFrames=0
 private var learned=0
 private var tracked:Double?=null
 private var lastSeen=0L
 private var challenger:Candidate?=null
 private var challengeStart=0L
 private var challengeSeen=0L
 fun resetTracking(){tracked=null;lastSeen=0;challenger=null}
 fun learn(frames:Int=94){background.fill(0.0);learnFrames=frames;learned=0;resetTracking()}
 val learning get()=learnFrames>0
 private fun spectrum(x:FloatArray):DoubleArray{
  re.fill(0.0);im.fill(0.0)
  val n=min(x.size,size);val mean=x.takeLast(n).average()
  for(i in 0 until n)re[i]=(x[x.size-n+i]-mean)*(.5-.5*cos(2*PI*i/(n-1)))
  var j=0
  for(i in 1 until size){var bit=size shr 1;while(j and bit !=0){j=j xor bit;bit=bit shr 1};j=j xor bit;if(i<j){val t=re[i];re[i]=re[j];re[j]=t}}
  var len=2
  while(len<=size){val angle=-2*PI/len;val cr=cos(angle);val ci=sin(angle)
   for(start in 0 until size step len){var wr=1.0;var wi=0.0
    for(k in 0 until len/2){val a=start+k;val b=a+len/2;val tr=wr*re[b]-wi*im[b];val ti=wr*im[b]+wi*re[b];re[b]=re[a]-tr;im[b]=im[a]-ti;re[a]+=tr;im[a]+=ti;val next=wr*cr-wi*ci;wi=wr*ci+wi*cr;wr=next}}
   len*=2}
  return DoubleArray(size/2){re[it]*re[it]+im[it]*im[it]}
 }
 fun detect(x:FloatArray,now:Long,mode:String,low:Double,high:Double,target:Double?=null):Double?{
  val raw=spectrum(x)
  if(learning){for(i in raw.indices)background[i]+=raw[i];learned++;learnFrames--;return null}
  val power=DoubleArray(raw.size){i->(raw[i]-(if(learned>0)1.5*background[i]/learned else 0.0)).coerceAtLeast(0.0)}
  val bin=rate.toDouble()/size
  val maxBin=min(power.size-2,(min(12000.0,high*6)/bin).toInt())
  val top=(max(2,(low/bin).toInt())..maxBin).maxOfOrNull{power[it]}?:return null
  if(top<1e-7)return null
  val peaks=ArrayList<Peak>()
  for(i in 2..maxBin){val b=power[i];if(b<top*.0008||b<=power[i-1]||b<power[i+1])continue
   val a=ln(power[i-1].coerceAtLeast(1e-20));val c=ln(power[i+1].coerceAtLeast(1e-20));val m=ln(b);val den=a-2*m+c
   val shift=if(abs(den)>1e-12)(.5*(a-c)/den).coerceIn(-.5,.5) else 0.0
   peaks.add(Peak((i+shift)*bin,b))
  }
  val strong=peaks.sortedByDescending{it.power}.take(32)
  fun near(f:Double)=strong.minByOrNull{abs(it.hz-f)}?.takeIf{abs(it.hz-f)<=max(bin*.85,f*.008)}
  val candidates=ArrayList<Candidate>()
  for(p in strong)for(h in 1..5){
   val f=p.hz/h;if(f !in low..high)continue
   if(target!=null&&abs(Pitch.cents(f,target))>Pitch.FOCUS_CENTS)continue
   val fundamental=near(f);var score=0.0;var count=0;var sum=0.0;var weights=0.0
   for(k in 1..6){val q=near(f*k)?:continue;val weight=sqrt(q.power/top)/sqrt(k.toDouble());score+=weight;count++;sum+=q.hz/k*weight;weights+=weight}
   if(fundamental==null&&(count<3||near(f*2)==null||near(f*3)==null))continue
   if(fundamental!=null&&fundamental.power<top*.008&&count<2)continue
   if(weights==0.0)continue
   val hz=sum/weights
   if(target!=null&&abs(Pitch.cents(hz,target))>Pitch.FOCUS_CENTS)continue
   if(fundamental==null)score*=.75
   if(candidates.none{abs(1200*ln(it.hz/hz)/ln(2.0))<25})candidates.add(Candidate(hz,score))
  }
  val ranked=candidates.sortedByDescending{it.score};val best=ranked.firstOrNull()?:return null
  val prior=tracked?.takeIf{now-lastSeen<650}
  val match=prior?.let{f->ranked.firstOrNull{abs(1200*ln(it.hz/f)/ln(2.0))<70}}
  // A short intrusion must not evict an established note. A distinct, persistently
  // dominant candidate can take over even when the old note is still audible.
  val defending = mode=="Stage" && target==null && match!=null && match.score>=best.score*.62
  var sustained = false
  if(defending && match != best && match != null && match.score < best.score * .75 &&
      abs(Pitch.cents(best.hz, match.hz)) > 75) {
   val previous = challenger
   if(previous == null || now - challengeSeen > 70 || abs(Pitch.cents(best.hz, previous.hz)) > 35) {
    challengeStart = now
   }
   challenger = best
   challengeSeen = now
   sustained = now - challengeStart >= 160
  } else {
   challenger = null
  }
  val chosen=if(defending && !sustained) requireNotNull(match) else best
  val rival=ranked.firstOrNull{abs(1200*ln(it.hz/chosen.hz)/ln(2.0))>75}
  if(target==null&&chosen!=match&&rival!=null&&rival.score>chosen.score*.85)return null
  if(chosen.score<.12)return null
  tracked=chosen.hz;lastSeen=now
  return chosen.hz
 }
}
object InstrumentProfiles{
 val names=arrayOf("Universal","Flute","Clarinet","Alto saxophone","Tenor saxophone","Trumpet","French horn","Trombone","Euphonium","Tuba","Electronic keyboard","Upright piano","Grand piano","Concert grand piano")
 val ranges=arrayOf(25.0 to 5000.0,250.0 to 2200.0,140.0 to 2000.0,130.0 to 900.0,100.0 to 700.0,150.0 to 1200.0,55.0 to 900.0,55.0 to 650.0,40.0 to 650.0,25.0 to 400.0,
  25.0 to 5000.0,25.0 to 4300.0,25.0 to 4300.0,25.0 to 4300.0)
}
