package com.rsgitindy.rmstuner
import android.Manifest
import android.app.*
import android.os.Bundle
import android.content.pm.PackageManager
import android.graphics.*
import android.media.*
import android.view.*
import android.widget.*
import kotlin.math.*
class MainActivity:Activity(){
 private lateinit var display:TunerView
 private var worker:Thread?=null
 @Volatile private var running=false
 @Volatile private var a4=440.0
 @Volatile private var tolerance=3.0
 private var strobe=true
 private val prefs by lazy { getSharedPreferences("tuner",MODE_PRIVATE) }
 override fun onCreate(b:Bundle?){super.onCreate(b);window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);a4=prefs.getFloat("a4",440f).toDouble();tolerance=prefs.getFloat("tol",3f).toDouble();strobe=prefs.getBoolean("strobe",true)
 val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(Color.BLACK)}
 val top=Button(this).apply{text="RMS Tuner  •  Settings";setOnClickListener{settings()}}
 display=TunerView();root.addView(top);root.addView(display,LinearLayout.LayoutParams(-1,0,1f));setContentView(root)
 if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),1)
 }
 override fun onResume(){super.onResume();start()}
 override fun onPause(){stop();super.onPause()}
 override fun onRequestPermissionsResult(r:Int,p:Array<String>,g:IntArray){super.onRequestPermissionsResult(r,p,g);if(r==1 && g.firstOrNull()==PackageManager.PERMISSION_GRANTED)start() else {display.message="Microphone permission required";display.invalidate()}}
 private fun settings(){val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,12,24,12)}
 fun field(label:String,value:Double):EditText{panel.addView(TextView(this).apply{text=label});return EditText(this).apply{inputType=8194;setText(value.toString());panel.addView(this)}}
 val ref=field("A4 reference (Hz)",a4);val tol=field("In-tune tolerance (cents)",tolerance);val check=CheckBox(this).apply{text="Show strobe-style indicator";isChecked=strobe;panel.addView(this)}
 AlertDialog.Builder(this).setTitle("Tuner settings").setView(panel).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->a4=ref.text.toString().toDoubleOrNull()?.coerceIn(400.0,480.0)?:a4;tolerance=tol.text.toString().toDoubleOrNull()?.coerceIn(0.5,15.0)?:tolerance;strobe=check.isChecked;prefs.edit().putFloat("a4",a4.toFloat()).putFloat("tol",tolerance.toFloat()).putBoolean("strobe",strobe).apply();display.invalidate()}.show()
 }
 private fun start(){if(running || worker?.isAlive==true || checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return
 running=true;worker=Thread{
 var rec:AudioRecord?=null
 try{val rate=48000;val min=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);require(min>0)
 val audio=AudioRecord(MediaRecorder.AudioSource.MIC,rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,max(min,16384));rec=audio;audio.startRecording()
 val frame=FloatArray(4096);val chunk=ShortArray(1024);var filled=0
 while(running){val n=audio.read(chunk,0,chunk.size);if(n<=0)break;System.arraycopy(frame,n,frame,0,frame.size-n);for(i in 0 until n)frame[frame.size-n+i]=chunk[i]/32768f;filled+=n;if(filled<frame.size)continue
 val hz=Pitch.detect(frame,rate);val reading=hz?.let{Pitch.reading(it,a4)};runOnUiThread{if(running){display.reading=reading;display.message="Listening…";display.invalidate()}}
 }
 }catch(e:Exception){runOnUiThread{display.message="Microphone unavailable";display.invalidate()}}finally{try{rec?.stop()}catch(_:Exception){};rec?.release();running=false}
 }.apply{start()}
 }
 private fun stop(){running=false;worker?.join(300);display.reading=null;display.invalidate()}
 inner class TunerView:View(this@MainActivity){
 var reading:Reading?=null;var message="Listening…";private val p=Paint(3);private var phase=0.0;private var last=0L
 override fun onDraw(c:Canvas){super.onDraw(c);val w=width.toFloat();val h=height.toFloat();val r=reading;val color=if(r==null)Color.GRAY else if(abs(r.cents)<=tolerance)0xff69ff16.toInt() else if(r.cents<0)0xffffae00.toInt() else 0xffff5757.toInt()
 fun text(s:String,x:Float,y:Float,size:Float,col:Int){p.color=col;p.textSize=size;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.DEFAULT_BOLD;c.drawText(s,x,y,p)}
 text("A4 "+a4.toInt()+" Hz",w/2,h*.07f,min(w,h)*.045f,Color.LTGRAY)
 text(r?.let{it.note+it.octave}?: "—",w/2,h*.43f,min(w*.40f,h*.36f),color)
 text(if(r==null)message else if(abs(r.cents)<=tolerance)"IN TUNE" else if(r.cents<0)"FLAT" else "SHARP",w/2,h*.53f,min(w,h)*.065f,color)
 val left=w*.08f;val right=w*.92f;val y=h*.64f
 for(i in 0..20){val x=left+(right-left)*i/20;p.color=if(i==10)Color.WHITE else Color.GRAY;p.strokeWidth=if(i==10)4f else 2f;c.drawLine(x,y- if(i%5==0)18f else 8f,x,y+12,p)}
 if(r!=null){val x=left+(right-left)*((r.cents.coerceIn(-50.0,50.0)+50)/100).toFloat();p.color=color;c.drawCircle(x,y-27,10f,p)}
 text("-50",left,y+40,24f,Color.GRAY);text("0",w/2,y+40,24f,Color.GRAY);text("+50",right,y+40,24f,Color.GRAY)
 if(strobe && r!=null){val now=android.os.SystemClock.elapsedRealtime();val dt=if(last==0L)0.0 else ((now-last)/1000.0).coerceAtMost(.05);last=now;phase+=r.cents*dt*4
 for(row in 0..3){val step=w/(12*(row+1));var x=((phase*(row+1)%step+step)%step).toFloat()-step;p.color=color;while(x<w){c.drawRect(x,h*.72f+row*h*.025f,x+step*.45f,h*.74f+row*h*.025f,p);x+=step}};postInvalidateOnAnimation()}
 text(r?.let{String.format(java.util.Locale.US,"%+.1f ¢   %.2f Hz",it.cents,it.hz)}?:"",w/2,h*.94f,min(w,h)*.065f,color)
 }
 }
}
