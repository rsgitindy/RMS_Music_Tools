package com.rsgitindy.rmstuner
import android.Manifest
import android.app.*
import android.os.Bundle
import android.os.SystemClock
import android.content.pm.PackageManager
import android.graphics.*
import android.media.*
import android.view.*
import android.widget.*
import kotlin.math.*

class MainActivity:Activity(){
 private lateinit var display:TunerView
 private lateinit var modeButton:Button
 private lateinit var stageButton:Button
 @Volatile private var learnRequest=0
 private var worker:Thread?=null
 @Volatile private var running=false
 @Volatile private var noiseReset=0
 @Volatile private var recorder:AudioRecord?=null
 @Volatile private var config=Config()
 private var awake=true
 private var strobe=true
 private val prefs by lazy {getSharedPreferences("tuner",MODE_PRIVATE)}
 data class Config(val a4:Double=440.0,val tolerance:Double=3.0,val interval:Int=250,val automatic:Boolean=true,val threshold:Double=-45.0,val hold:Boolean=true,val target:Int?=null,val stability:Int=100,val mode:String="Stage",val profile:Int=0)
 override fun onCreate(b:Bundle?){
 super.onCreate(b)
 config=Config(prefs.getFloat("a4",440f).toDouble(),prefs.getFloat("tol",3f).toDouble(),prefs.getInt("interval",250),prefs.getBoolean("auto",true),prefs.getFloat("threshold",-45f).toDouble(),prefs.getBoolean("hold",true),prefs.getInt("target",-1).takeIf{it>=0},prefs.getInt("stability",100),prefs.getString("mode","Stage")?:"Stage",prefs.getInt("profile",0).coerceIn(0,9))
 awake=prefs.getBoolean("awake",true);strobe=prefs.getBoolean("strobe",true);applyAwake()
 val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(Color.BLACK)}
 val bar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
 modeButton=Button(this).apply{setOnClickListener{chooseTarget()}}
 bar.addView(modeButton,LinearLayout.LayoutParams(0,-2,1f))
 stageButton=Button(this).apply{setOnClickListener{chooseStage()}};bar.addView(stageButton,LinearLayout.LayoutParams(0,-2,1f))
 bar.addView(Button(this).apply{text="Settings";setOnClickListener{settings()}},LinearLayout.LayoutParams(0,-2,1f))
 display=TunerView();root.addView(bar);root.addView(display,LinearLayout.LayoutParams(-1,0,1f));setContentView(root);updateMode()
 if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),1)
 }
 private fun applyAwake(){if(awake)window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)}
 private fun updateMode(){modeButton.text=config.target?.let{"Locked: "+Pitch.name(it)}?:"Auto • Target";stageButton.text=if(config.target!=null)"Focus" else config.mode}
 private fun chooseStage(){AlertDialog.Builder(this).setTitle("Detection mode").setItems(arrayOf("Normal","Stage","Focus (select note)","Learn background (2 seconds)","Clear learned background")){_,i->when(i){0,1->{config=config.copy(mode=if(i==0)"Normal" else "Stage",target=null);display.reading=null;display.live=false;save()};2->manualTarget();3->{learnRequest++;display.live=false;display.message="Learning background…";display.invalidate()};4->{learnRequest--;display.invalidate()}}}.show()}
 private fun save(){val q=config;prefs.edit().putFloat("a4",q.a4.toFloat()).putFloat("tol",q.tolerance.toFloat()).putInt("interval",q.interval).putBoolean("auto",q.automatic).putFloat("threshold",q.threshold.toFloat()).putBoolean("hold",q.hold).putInt("target",q.target?:-1).putString("mode",q.mode).putInt("profile",q.profile).putInt("stability",q.stability).putBoolean("awake",awake).putBoolean("strobe",strobe).apply();applyAwake();updateMode();display.invalidate()}
 private fun setTarget(n:Int?){config=config.copy(target=n);display.reading=null;display.live=false;save()}
 private fun chooseTarget(){val r=display.reading
 AlertDialog.Builder(this).setTitle("Concert pitch mode").setItems(arrayOf("Automatic chromatic","Lock current note","Select concert note")){_,i->when(i){0->setTarget(null);1->if(r!=null)setTarget(Pitch.midi(r.hz,config.a4)) else Toast.makeText(this,"Play a note first",Toast.LENGTH_SHORT).show();2->manualTarget()}}.show()}
 private fun manualTarget(){val notes=(24..107).toList();val labels=notes.map{Pitch.name(it)}.toTypedArray();AlertDialog.Builder(this).setTitle("Concert note (sounding pitch)").setSingleChoiceItems(labels,notes.indexOf(config.target?:69)){d,i->setTarget(notes[i]);d.dismiss()}.setNegativeButton("Cancel",null).show()}
 override fun onResume(){super.onResume();applyAwake();start()}
 override fun onPause(){stop();super.onPause()}
 override fun onRequestPermissionsResult(r:Int,p:Array<String>,g:IntArray){super.onRequestPermissionsResult(r,p,g);if(r==1 && g.firstOrNull()==PackageManager.PERMISSION_GRANTED)start() else {display.message="Microphone permission required";display.invalidate()}}
 private fun settings(){
 val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,12,24,12)}
 fun field(label:String,value:String,signed:Boolean=false):EditText{panel.addView(TextView(this).apply{text=label});return EditText(this).apply{inputType=if(signed)12290 else 8194;setText(value);panel.addView(this)}}
 fun toggle(label:String,value:Boolean)=CheckBox(this).apply{text=label;isChecked=value;panel.addView(this)}
 val q=config;val ref=field("A4 reference (Hz)",q.a4.toString());val tol=field("In-tune tolerance (cents)",q.tolerance.toString())
 val interval=field("Display response (25–1000 ms; default 250)",q.interval.toString())
 val stability=field("Note stability (50–350 ms)",q.stability.toString());val auto=toggle("Automatic sensitivity",q.automatic);val threshold=field("Manual threshold (dBFS)",q.threshold.toString(),true)
 threshold.isEnabled=!auto.isChecked;auto.setOnCheckedChangeListener{_,v->threshold.isEnabled=!v}
 panel.addView(Button(this).apply{text="Reset automatic sensitivity";setOnClickListener{noiseReset++;Toast.makeText(this@MainActivity,"Sensitivity reset",Toast.LENGTH_SHORT).show()}});val hold=toggle("Hold last reading",q.hold);val keep=toggle("Keep screen awake",awake);val stro=toggle("Show strobe-style indicator",strobe)
 panel.addView(TextView(this).apply{text="Instrument frequency profile"});val profile=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,InstrumentProfiles.names);setSelection(q.profile);panel.addView(this)}
 val scroll=ScrollView(this).apply{addView(panel)}
 AlertDialog.Builder(this).setTitle("Tuner settings").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->
 config=config.copy(a4=ref.text.toString().toDoubleOrNull()?.takeIf{it.isFinite()}?.coerceIn(400.0,480.0)?:q.a4,tolerance=tol.text.toString().toDoubleOrNull()?.takeIf{it.isFinite()}?.coerceIn(.5,15.0)?:q.tolerance,interval=interval.text.toString().toIntOrNull()?.coerceIn(25,1000)?:q.interval,automatic=auto.isChecked,threshold=threshold.text.toString().toDoubleOrNull()?.takeIf{it.isFinite()}?.coerceIn(-85.0,-5.0)?:q.threshold,hold=hold.isChecked,stability=stability.text.toString().toIntOrNull()?.coerceIn(50,350)?:q.stability,profile=profile.selectedItemPosition.coerceIn(0,9))
 awake=keep.isChecked;strobe=stro.isChecked;display.reading=null;display.live=false;save()
 }.show()
 }
 private fun start(){
 if(running||worker?.isAlive==true||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return
 running=true;worker=Thread{
 var rec:AudioRecord?=null
 try{
 val rate=48000;val min=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);require(min>0)
 val audio=openRecorder(rate,max(min,32768));rec=audio;recorder=audio
 val frame=FloatArray(8192);val engine=StageEngine(rate);var seenLearn=learnRequest;val chunk=ShortArray(1024);var filled=0;val gateControl=NoiseGate();var resetSeen=noiseReset;val tracker=NoteTracker();var lastValid=0L;var lastUpdate=0L;var lastMeter=0L;var lastConfig=config;val smoother=Response()
 while(running){
 val n=audio.read(chunk,0,chunk.size);if(n<=0)break
 System.arraycopy(frame,n,frame,0,frame.size-n);for(i in 0 until n)frame[frame.size-n+i]=chunk[i]/32768f;filled+=n;if(filled<frame.size)continue
 val now=SystemClock.elapsedRealtime();val q=config
 if(q!=lastConfig){smoother.reset();tracker.reset();engine.resetTracking();lastUpdate=0;lastValid=0;lastConfig=q}
 if(resetSeen!=noiseReset){gateControl.reset();resetSeen=noiseReset}
 if(seenLearn!=learnRequest){engine.learn(if(learnRequest>seenLearn)94 else 0);seenLearn=learnRequest;tracker.reset();smoother.reset()}
 val db=Pitch.level(frame);val range=InstrumentProfiles.ranges[q.profile];val target=q.target?.let{q.a4*2.0.pow((it-69)/12.0)};val low=if(target!=null)target*.95 else range.first;val high=if(target!=null)target*1.05 else range.second
 val spectral=if(q.mode=="Stage"||target!=null||engine.learning)engine.detect(frame,now,q.mode,low,high,target) else null
 val hz=if(engine.learning)null else if(q.mode=="Normal"&&target==null)Pitch.detect(frame.copyOfRange(frame.size-4096,frame.size),rate)?.takeIf{it in low..high} else spectral?.let{f->val y=Pitch.detect(frame.copyOfRange(frame.size-4096,frame.size),rate);if(y!=null&&abs(1200*ln(y/f)/ln(2.0))<20)(f+y)/2 else f}
 val gate=gateControl.update(db,hz!=null,q.automatic,q.threshold)
 val raw=if(gateControl.accept(db,gate))hz?.let{Pitch.targetReading(it,q.a4,q.target)} else null
 val reading=tracker.accept(raw,now,if(q.mode=="Stage"&&q.target==null)max(150,q.stability) else q.stability)
 if(reading!=null){
 if(lastValid==0L||now-lastValid>300)smoother.reset()
 lastValid=now
 val averaged=smoother.add(reading,now,q.interval,q.a4,q.target)
 if(lastUpdate==0L||now-lastUpdate>=q.interval){lastUpdate=now;runOnUiThread{if(running&&config==q){display.reading=averaged;display.live=true;display.message="Listening…";display.invalidate()}}}
 }else if(lastValid==0L||now-lastValid>300){
 runOnUiThread{if(running&&config==q){display.live=false;display.message=if(engine.learning)"Learning background…" else "Listening…";if(!q.hold)display.reading=null;display.invalidate()}}
 }
 if(now-lastMeter>=80){lastMeter=now;runOnUiThread{if(running){display.level=db;display.gate=gate;display.invalidate()}}}
 }
 }catch(e:Exception){runOnUiThread{display.message="Microphone unavailable";display.live=false;display.invalidate()}}finally{recorder=null;try{rec?.stop()}catch(_:Exception){};rec?.release();running=false}
 }.apply{start()}
 }
 private fun openRecorder(rate:Int,buffer:Int):AudioRecord{
 val manager=getSystemService(AUDIO_SERVICE) as AudioManager
 val sources=mutableListOf<Int>();if(manager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED)=="true")sources.add(MediaRecorder.AudioSource.UNPROCESSED);sources.add(MediaRecorder.AudioSource.VOICE_RECOGNITION);sources.add(MediaRecorder.AudioSource.MIC)
 for(source in sources){var a:AudioRecord?=null;try{a=AudioRecord(source,rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,buffer);if(a.state==AudioRecord.STATE_INITIALIZED){a.startRecording();if(a.recordingState==AudioRecord.RECORDSTATE_RECORDING)return a}}catch(_:Exception){};a?.release()};error("No microphone source available")
 }
 private fun stop(){running=false;try{recorder?.stop()}catch(_:Exception){};worker?.join(500);display.live=false;display.invalidate()}
 inner class TunerView:View(this@MainActivity){
 var reading:Reading?=null;var live=false;var level=-90.0;var gate=-45.0;var message="Listening…";private val p=Paint(3);private var phase=0.0;private var last=0L
 override fun onDraw(c:Canvas){
 super.onDraw(c);val w=width.toFloat();val h=height.toFloat();if(w<1||h<1)return
 val q=config;val r=reading;val color=if(r==null)Color.GRAY else if(abs(r.cents)<=q.tolerance)0xff76ff32.toInt() else 0xffffb52e.toInt();val unit=min(w,h)
 fun text(s:String,x:Float,y:Float,size:Float,col:Int){p.color=col;p.textSize=size;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.DEFAULT_BOLD;c.drawText(s,x,y,p)}
 fun line(x1:Float,y1:Float,x2:Float,y2:Float,col:Int,width:Float){p.color=col;p.strokeWidth=width;c.drawLine(x1,y1,x2,y2,p)}
 val mx=w*.045f;val mt=h*.15f;val mb=h*.70f
 fun meter(db:Double)=mb-(mb-mt)*((db.coerceIn(-80.0,0.0)+80)/80).toFloat()
 p.color=0xff333333.toInt();c.drawRect(mx,mt,mx+w*.035f,mb,p);p.color=color;c.drawRect(mx,meter(level),mx+w*.035f,mb,p)
 text("dBFS",w*.075f,h*.10f,unit*.035f,Color.LTGRAY)
 for(db in listOf(0,-20,-40,-60,-80))text(db.toString(),w*.115f,meter(db.toDouble())+unit*.012f,unit*.032f,Color.GRAY)
 line(mx,meter(gate),w*.16f,meter(gate),0xffffff00.toInt(),unit*.006f)
 text("A4 "+q.a4.toInt()+" Hz",w*.56f,h*.07f,unit*.045f,Color.LTGRAY)
 p.color=color;p.style=Paint.Style.STROKE;p.strokeWidth=unit*.012f;c.drawRoundRect(w*.20f,h*.13f,w*.93f,h*.57f,unit*.02f,unit*.02f,p);p.style=Paint.Style.FILL
 val label=r?.let{it.note+it.octave}?:q.target?.let{Pitch.name(it)}?:"—"
 text(label,w*.565f,h*.42f,min(w*.25f,h*.29f),color)
 text(if(r==null)message else if(!live)"HOLD" else if(abs(r.cents)<=q.tolerance)"IN TUNE" else if(r.cents<0)"FLAT" else "SHARP",w*.565f,h*.52f,unit*.06f,color)
 if(strobe&&r!=null){val now=SystemClock.elapsedRealtime();val dt=if(last==0L)0.0 else ((now-last)/1000.0).coerceAtMost(.05);last=now;if(live)phase+=r.cents*dt*4
 val l=w*.22f;val rr=w*.91f;val step=(rr-l)/14;p.color=color;var x=l+((phase%step+step)%step).toFloat()-step
 c.save();c.clipRect(l,h*.59f,rr,h*.64f);while(x<rr){c.drawRect(x,h*.59f,x+step*.45f,h*.64f,p);x+=step};c.restore();if(live)postInvalidateOnAnimation()}
 text(r?.let{String.format(java.util.Locale.US,"%.2f Hz",it.hz)}?:"",w*.35f,h*.74f,unit*.065f,color)
 text(r?.let{String.format(java.util.Locale.US,"%+.1f ¢",it.cents)}?:"",w*.78f,h*.74f,unit*.065f,color)
 val left=w*.10f;val right=w*.90f;val y=h*.85f
 line(left,y,right,y,color,unit*.006f)
 for(i in listOf(-50,-20,0,20,50)){val x=left+(right-left)*(i+50)/100;line(x,y-h*.035f,x,y+h*.035f,color,unit*.005f);text(if(i>0)"+$i" else "$i",x,h*.96f,unit*.05f,color)}
 if(r!=null){val x=left+(right-left)*((r.cents.coerceIn(-50.0,50.0)+50)/100).toFloat();p.color=color;c.drawRoundRect(x-unit*.027f,y-h*.048f,x+unit*.027f,y+h*.048f,unit*.009f,unit*.009f,p)}
 }
 }
}
