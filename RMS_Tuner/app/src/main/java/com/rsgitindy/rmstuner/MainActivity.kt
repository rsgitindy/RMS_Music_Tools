package com.rsgitindy.rmstuner

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.util.Locale
import kotlin.math.max

class MainActivity : Activity() {
    private companion object {
        const val SAMPLE_RATE = 48000
        const val SAVE_RECORDING = 42
    }
    private lateinit var deck: Turntable
    private var worker: Thread? = null
    private var resumed = false
    @Volatile private var running = false
    @Volatile private var recorder: AudioRecord? = null
    @Volatile private var learning = LearningRequest()
    @Volatile private var noiseReset = 0
    @Volatile private var config = Config()
    @Volatile private var captureRequest: FieldRecording? = null
    private var pendingRecording: FieldRecording? = null
    private var recordingNote = ""
    private val detector = PitchDetector(SAMPLE_RATE)
    private var handledLearning = 0
    private var awake = true
    private var strobe = true
    private var damping = 2
    private val prefs by lazy { getSharedPreferences("tuner", MODE_PRIVATE) }

    private data class LearningRequest(val revision: Int = 0, val learn: Boolean = false)
    private data class Config(
        val a4: Double = 440.0, val tolerance: Double = 3.0, val interval: Int = 250,
        val automatic: Boolean = true, val threshold: Double = -45.0, val hold: Boolean = true,
        val target: Int? = null, val stability: Int = 100, val mode: String = "Stage",
        val profile: Int = 0, val tuning: Tuning = Tuning()
    ) {
        fun targetHz(note: Int) = tuning.target(note, a4, profile)
        fun reading(hz: Double, confirmed: Int? = null) = tuning.reading(hz, a4, profile, target, confirmed)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val temperament = Temperament.values().firstOrNull { it.name == prefs.getString("temperament", "") }
        config = Config(
            prefs.getFloat("a4", 440f).toDouble(), prefs.getFloat("tol", 3f).toDouble(),
            prefs.getInt("interval", 250), prefs.getBoolean("auto", true),
            prefs.getFloat("threshold", -45f).toDouble(), prefs.getBoolean("hold", true),
            prefs.getInt("target", -1).takeIf { it >= 0 }, prefs.getInt("stability", 100),
            prefs.getString("mode", "Stage") ?: "Stage",
            prefs.getInt("profile", 0).coerceIn(InstrumentProfiles.names.indices),
            Tuning(temperament ?: Temperament.AUTOMATIC, prefs.getInt("tonic", 0).coerceIn(0, 11),
                List(12) { prefs.getFloat("offset"+it, 0f).toDouble() },
                prefs.getInt("hornFundamental", 29).coerceIn(24, 84),
                prefs.getInt("hornPartial", 4).coerceIn(1, 16))
        )
        awake = prefs.getBoolean("awake", true)
        strobe = prefs.getBoolean("strobe", true)
        damping = prefs.getInt("damping", 2).coerceIn(0, 3)
        deck = Turntable(this, ::gear, ::reference, ::chooseStage, ::sensitivity, ::record)
        setContentView(deck)
        updateControls()
        if (!hasMic()) requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
    }

    private fun hasMic() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun updateControls() {
        if (awake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val q = config
        deck.configure(q.a4, q.tolerance, q.mode, q.target, q.automatic, q.threshold, strobe, damping)
    }

    private fun save(reset: Boolean = true) {
        val q = config
        prefs.edit().putFloat("a4", q.a4.toFloat()).putFloat("tol", q.tolerance.toFloat())
            .putInt("interval", q.interval).putBoolean("auto", q.automatic)
            .putFloat("threshold", q.threshold.toFloat()).putBoolean("hold", q.hold)
            .putInt("target", q.target ?: -1).putString("mode", q.mode).putInt("profile", q.profile)
            .putInt("stability", q.stability).putBoolean("awake", awake).putBoolean("strobe", strobe).putInt("damping", damping)
            .putString("temperament", q.tuning.profile.name).putInt("tonic", q.tuning.tonic)
            .putInt("hornFundamental", q.tuning.fundamental).putInt("hornPartial", q.tuning.partial)
            .apply { q.tuning.custom.forEachIndexed { i, cents -> putFloat("offset"+i, cents.toFloat()) } }.apply()
        if (reset) deck.clear() else if (!q.hold) deck.discardHeld()
        updateControls()
    }

    private fun gear() {
        AlertDialog.Builder(this).setTitle("RMS Tuner")
            .setItems(arrayOf("Tuning", "Pitch Detection", "Display & Behavior", "User Guide", "Technical Reference", "About RMS Tuner")) { _, index ->
                when (index) {
                    0 -> tuningMenu()
                    1 -> detectionMenu()
                    2 -> displayMenu()
                    3 -> help()
                    4 -> technicalReference()
                    5 -> AlertDialog.Builder(this).setTitle("About RMS Tuner")
                        .setMessage("Version 0.4.3\nAndroid chromatic strobe tuner\nRMS Music Tools")
                        .setPositiveButton("Close", null).show()
                }
            }.show()
    }

    private fun tuningMenu() {
        AlertDialog.Builder(this).setTitle("Tuning").setItems(arrayOf(
            "Instrument and temperament · " + InstrumentProfiles.names[config.profile],
            "A4 reference · " + config.a4 + " Hz", "Concert pitch target",
            "In-tune tolerance · ±" + config.tolerance + " cents")) { _, i ->
            when(i) { 0 -> settings(); 1 -> reference(); 2 -> chooseTarget(); 3 -> numericPreference(0) }
        }.show()
    }

    private fun detectionMenu() {
        AlertDialog.Builder(this).setTitle("Pitch Detection").setItems(arrayOf(
            "Detection mode · " + config.mode, "Sensitivity · " + if (config.automatic) "Automatic" else "Manual",
            "Note stability · " + config.stability + " ms", "Learn / clear background")) { _, i ->
            when(i) { 0, 3 -> chooseStage(); 1 -> sensitivity(); 2 -> numericPreference(1) }
        }.show()
    }

    private fun numericPreference(which: Int) {
        val p = panel()
        val labels = arrayOf("In-tune tolerance (cents)", "Note stability (ms)", "Display averaging and refresh (ms)")
        val values = arrayOf(config.tolerance.toString(), config.stability.toString(), config.interval.toString())
        val field = p.field(labels[which], values[which])
        dialog(labels[which], p) {
            config = when(which) {
                0 -> config.copy(tolerance = field.number(.5, 15.0, config.tolerance))
                1 -> config.copy(stability = field.number(50.0, 350.0, config.stability.toDouble()).toInt())
                else -> config.copy(interval = field.number(25.0, 1000.0, config.interval.toDouble()).toInt())
            }
            save()
        }
    }

    private fun displayMenu() {
        val p = panel()
        p.addView(Button(this).apply { text = "Display averaging and refresh · " + config.interval + " ms"; setOnClickListener { numericPreference(2) } })
        val dampingChoice = p.select("Fader Damping", arrayOf("Off", "Light", "Normal", "Heavy"), damping)
        dampingChoice.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (damping != position) { damping = position; save(false) }
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
        p.toggle("Hold last reading", config.hold).setOnCheckedChangeListener { _, v -> config = config.copy(hold = v); save(false) }
        p.toggle("Keep screen awake", awake).setOnCheckedChangeListener { _, v -> awake = v; save(false) }
        p.toggle("Show strobe rings", strobe).setOnCheckedChangeListener { _, v -> strobe = v; save(false) }
        AlertDialog.Builder(this).setTitle("Display & Behavior").setView(p).setPositiveButton("Close", null).show()
    }

    private fun technicalReference() {
        AlertDialog.Builder(this).setTitle("Technical Reference").setItems(arrayOf(
            "Hz and cents", "dBFS", "Temperament and stretch", "Detection and sensitivity")) { _, i ->
            val details = arrayOf("Hz measures cycles per second. A cent is 1/100 of an equal-tempered semitone. A4 is the reference pitch.",
                "dBFS measures digital amplitude relative to full scale (0 dBFS), not sound pressure level.",
                "Equal temperament divides an octave into 12 equal ratios. Just and Pythagorean tuning depend on tonal center. Piano stretch is register-dependent; horn harmonic tuning depends on fundamental and partial.",
                "Normal uses time-domain pitch estimation; Stage uses harmonic spectral analysis. Focus restricts the target. Sensitivity gates input; averaging controls display response.")
            AlertDialog.Builder(this).setTitle("Technical Reference").setMessage(details[i]).setPositiveButton("Close", null).show()
        }.show()
    }

    private fun chooseStage() {
        AlertDialog.Builder(this).setTitle("Detection mode")
            .setItems(arrayOf("Normal", "Stage", "Focus / target", "Learn background (2 seconds)",
                "Clear learned background")) { _, index ->
                when (index) {
                    0, 1 -> {
                        config = config.copy(mode = if (index == 0) "Normal" else "Stage", target = null)
                        save()
                    }
                    2 -> chooseTarget()
                    3, 4 -> {
                        learning = LearningRequest(learning.revision + 1, index == 3)
                        deck.signal(false, 0.0, config.hold,
                            if (index == 3) "Learning background…" else "Listening…")
                    }
                }
            }.show()
    }

    private fun setTarget(note: Int?) {
        config = config.copy(target = note)
        save()
    }

    private fun chooseTarget() {
        val reading = deck.reading
        AlertDialog.Builder(this).setTitle("Concert pitch target")
            .setItems(arrayOf("Automatic chromatic", "Lock current note", "Select concert note")) { _, index ->
                when (index) {
                    0 -> setTarget(null)
                    1 -> if (reading != null) setTarget(reading.midi) else toast("Play a note first")
                    2 -> manualTarget()
                }
            }.show()
    }

    private fun manualTarget() {
        val notes = (24..107).toList()
        val q = config
        val labels = notes.map { Pitch.name(it) + "   " + format("%.2f Hz", q.targetHz(it)) }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Concert note (sounding pitch)")
            .setSingleChoiceItems(labels, notes.indexOf(q.target ?: 69)) { dialog, index ->
                setTarget(notes[index])
                dialog.dismiss()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun reference() {
        val panel = panel()
        val ref = panel.field("A4 reference (400–480 Hz)", config.a4.toString())
        dialog("A4 reference", panel) {
            config = config.copy(a4 = ref.number(400.0, 480.0, config.a4))
            save()
        }
    }

    private fun sensitivity() {
        val panel = panel()
        val automatic = panel.toggle("Automatic sensitivity", config.automatic)
        val threshold = panel.field("Manual threshold (dBFS)", config.threshold.toString(), true)
        threshold.isEnabled = !automatic.isChecked
        automatic.setOnCheckedChangeListener { _, enabled -> threshold.isEnabled = !enabled }
        panel.addView(Button(this).apply {
            text = "Reset automatic sensitivity"
            setOnClickListener { noiseReset++; toast("Sensitivity reset") }
        })
        dialog("Sensitivity", panel) {
            noiseReset++
            config = config.copy(automatic = automatic.isChecked, threshold = threshold.number(-85.0, -5.0, config.threshold))
            save(false)
        }
    }

    private fun settings() {
        val panel = panel()
        val q = config
        val instrument = panel.select("Instrument frequency range", InstrumentProfiles.names, q.profile)
        val temperament = panel.select("Temperament / stretch", Temperament.values().map { it.label }.toTypedArray(),
            q.tuning.profile.ordinal)
        val active = TextView(this)
        panel.addView(active)
        val context = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        panel.addView(context)
        val tonic = context.select("Tonal center", Array(12) { Pitch.name(it + 60).dropLast(1) }, q.tuning.tonic)
        val fundamental = context.select("Horn fundamental (sounding)", Array(61) { Pitch.name(it + 24) },
            q.tuning.fundamental - 24)
        val partial = context.select("Harmonic partial", Array(16) { (it+1).toString() }, q.tuning.partial - 1)
        val custom = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        context.addView(custom)
        val offsets = List(12) { custom.field(Pitch.name(it + 60).dropLast(1) + " offset (cents)",
            q.tuning.custom[it].toString(), true) }
        val updateProfile = {
            val selected = Temperament.values()[temperament.selectedItemPosition.coerceAtLeast(0)]
            val selectedInstrument = instrument.selectedItemPosition.coerceAtLeast(0)
            active.text = "Active profile  " + q.tuning.copy(profile = selected).active(selectedInstrument).label
            context.visibility = if (selected in setOf(Temperament.JUST, Temperament.PYTHAGOREAN,
                    Temperament.HORN, Temperament.CUSTOM)) View.VISIBLE else View.GONE
            // Each spinner and its label share a container.
            (tonic.parent as View).visibility = if (selected == Temperament.JUST || selected == Temperament.PYTHAGOREAN) View.VISIBLE else View.GONE
            (fundamental.parent as View).visibility = if (selected == Temperament.HORN) View.VISIBLE else View.GONE
            (partial.parent as View).visibility = if (selected == Temperament.HORN) View.VISIBLE else View.GONE
            custom.visibility = if (selected == Temperament.CUSTOM) View.VISIBLE else View.GONE
        }
        val listener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) = updateProfile()
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
        instrument.onItemSelectedListener = listener
        temperament.onItemSelectedListener = listener
        updateProfile()
        dialog("Instrument and temperament", panel) {
            config = q.copy(
                profile = instrument.selectedItemPosition,
                tuning = Tuning(Temperament.values()[temperament.selectedItemPosition], tonic.selectedItemPosition,
                    offsets.mapIndexed { i, field -> field.number(-40.0, 40.0, q.tuning.custom[i]) },
                    fundamental.selectedItemPosition + 24, partial.selectedItemPosition + 1)
            )
            save(config.copy(hold = q.hold) != q)
        }
    }

    private fun panel() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val pad = (20 * resources.displayMetrics.density).toInt()
        setPadding(pad, pad / 2, pad, pad / 2)
    }

    private fun LinearLayout.field(label: String, initial: String, signed: Boolean = false): EditText {
        addView(TextView(this@MainActivity).apply { text = label })
        return EditText(this@MainActivity).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or
                if (signed) android.text.InputType.TYPE_NUMBER_FLAG_SIGNED else 0
            contentDescription = label
            setText(initial)
            addView(this)
        }
    }

    private fun LinearLayout.toggle(label: String, initial: Boolean) = CheckBox(this@MainActivity).apply {
        text = label
        isChecked = initial
        addView(this)
    }

    private fun LinearLayout.select(label: String, items: Array<String>, selected: Int): Spinner {
        val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
        row.addView(TextView(this@MainActivity).apply { text = label })
        val spinner = Spinner(this@MainActivity).apply {
            contentDescription = label
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, items)
            setSelection(selected)
        }
        row.addView(spinner)
        addView(row)
        return spinner
    }

    private fun EditText.number(low: Double, high: Double, fallback: Double) =
        text.toString().toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceIn(low, high) ?: fallback

    private fun dialog(title: String, panel: LinearLayout, save: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setView(ScrollView(this).apply { addView(panel) })
            .setNegativeButton("Cancel", null).setPositiveButton("Save") { _, _ -> save() }.show()
    }

    private fun help() {
        val panel = panel()
        val sections = resources.getStringArray(R.array.tuner_help)
        for (section in sections) {
            panel.addView(TextView(this).apply {
                text = section
                textSize = 16f
                setPadding(0, 0, 0, (14 * resources.displayMetrics.density).toInt())
            })
        }
        AlertDialog.Builder(this).setTitle("User Guide")
            .setView(ScrollView(this).apply { addView(panel) }).setPositiveButton("Close", null).show()
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    private fun record() {
        if (!running || recorder == null) {
            toast("Microphone unavailable")
            return
        }
        if (captureRequest != null || pendingRecording != null) return
        recordingNote = ""
        captureRequest = FieldRecording(SAMPLE_RATE)
        deck.recordingState("Recording…", false)
    }

    private fun askRecordingNote() {
        val note = EditText(this).apply {
            hint = "Venue, instrument, or background noise"
            setText(recordingNote)
            filters = arrayOf(android.text.InputFilter.LengthFilter(180))
        }
        AlertDialog.Builder(this).setTitle("Note for this 8-second recording")
            .setView(note).setCancelable(false)
            .setNegativeButton("Discard") { _, _ -> clearRecording() }
            .setPositiveButton("Choose where to save") { _, _ ->
                recordingNote = note.text.toString().trim()
                val label = recordingNote.replace(Regex("[^\\p{L}\\p{N} _-]"), " ").trim().take(54)
                val stamp = java.text.SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(java.util.Date())
                val name = if (label.isBlank()) "RMS-$stamp.wav" else "RMS-$stamp-$label.wav"
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "audio/wav"
                    putExtra(Intent.EXTRA_TITLE, name)
                }
                try {
                    startActivityForResult(intent, SAVE_RECORDING)
                } catch (_: android.content.ActivityNotFoundException) {
                    toast("No file picker available")
                    askRecordingNote()
                }
            }.show()
    }

    private fun clearRecording() {
        pendingRecording = null
        recordingNote = ""
        deck.recordingState("Record", true)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != SAVE_RECORDING) return
        val recording = pendingRecording ?: return
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) {
            askRecordingNote()
            return
        }
        val note = recordingNote
        deck.recordingState("Saving…", false)
        Thread({
            val saved = runCatching {
                requireNotNull(contentResolver.openOutputStream(uri, "wt")).use { recording.write(it, note) }
            }.isSuccess
            runOnUiThread {
                if (!isDestroyed) {
                    if (saved) {
                        clearRecording()
                        toast("WAV recording saved")
                    } else {
                        toast("Could not save. Choose a location to retry.")
                        askRecordingNote()
                    }
                }
            }
        }, "RMS Tuner WAV save").start()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        start()
    }

    override fun onPause() {
        resumed = false
        running = false
        if (captureRequest != null) {
            captureRequest = null
            clearRecording()
        }
        try { recorder?.stop() } catch (_: IllegalStateException) {}
        deck.signal(false, 0.0, config.hold, "Listening…")
        super.onPause()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, results)
        if (requestCode == 1) {
            if (hasMic()) start() else deck.signal(false, 0.0, false, "Microphone permission required")
        }
    }

    private fun start() {
        if (worker != null || isFinishing || isDestroyed || !hasMic()) return
        running = true
        worker = Thread({
            var audio: AudioRecord? = null
            var failed = false
            try {
                val rate = SAMPLE_RATE
                val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                require(min > 0)
                val opened = openRecorder(rate, max(min, 32768))
                audio = opened
                recorder = opened
                capture(opened)
                failed = running
            } catch (_: Exception) {
                failed = running
            } finally {
                recorder = null
                try { audio?.stop() } catch (_: IllegalStateException) {}
                audio?.release()
                runOnUiThread {
                    worker = null
                    if (failed) {
                        running = false
                        if (captureRequest != null) {
                            captureRequest = null
                            clearRecording()
                        }
                        deck.signal(false, 0.0, config.hold, "Microphone unavailable")
                    } else if (window.decorView.isAttachedToWindow && resumed) {
                        start()
                    }
                }
            }
        }, "RMS Tuner microphone").apply { start() }
    }

    private fun capture(audio: AudioRecord) {
        val frame = FloatArray(8192)
        val pcm = ShortArray(1024)
        detector.reset()
        val gate = NoiseGate()
        val tracking = Tracking()
        var current = config
        var reset = noiseReset
        var filled = 0
        var completed: FieldRecording? = null
        while (running) {
            val count = audio.read(pcm, 0, pcm.size)
            if (count <= 0) break
            val requestRecording = captureRequest
            if (requestRecording != null && requestRecording !== completed && requestRecording.append(pcm, count)) {
                completed = requestRecording
                runOnUiThread {
                    if (captureRequest === requestRecording) {
                        captureRequest = null
                        pendingRecording = requestRecording
                        deck.recordingState("Recorded", false)
                        askRecordingNote()
                    }
                }
            }
            System.arraycopy(frame, count, frame, 0, frame.size - count)
            for (i in 0 until count) frame[frame.size - count + i] = pcm[i] / 32768f
            filled = (filled + count).coerceAtMost(frame.size)
            if (filled < frame.size) continue
            val now = SystemClock.elapsedRealtime()
            val q = config
            val request = learning
            if (q.copy(hold = current.hold) != current || handledLearning != request.revision) {
                tracking.reset()
                detector.reset()
            }
            current = q
            if (handledLearning != request.revision) {
                detector.learn(if (request.learn) 94 else 0)
                handledLearning = request.revision
            }
            if (reset != noiseReset) {
                gate.reset()
                reset = noiseReset
            }
            val target = q.target?.let(q::targetHz)
            val wasLearning = detector.learning
            val hz = detector.detect(frame, now, q.mode, q.profile, target)
            val db = Pitch.level(frame)
            val threshold = gate.update(db, hz != null, q.automatic, q.threshold)
            val accepted = if (gate.accept(db, threshold)) hz else null
            val confirmation = if (q.mode == "Stage" && q.target == null) max(150, q.stability) else q.stability
            val update = tracking.add(accepted, now, q.interval, confirmation, q::reading)
            val status = if (wasLearning) "Learning background…" else "Listening…"
            runOnUiThread {
                if (running && config == q && learning == request) {
                    deck.meter(db, threshold)
                    update.display?.let { deck.show(it, q.targetHz(it.midi)) }
                    deck.signal(update.live && !wasLearning, update.motionCents, q.hold, status)
                }
            }
        }
    }

    private fun openRecorder(rate: Int, buffer: Int): AudioRecord {
        val manager = getSystemService(AUDIO_SERVICE) as AudioManager
        val sources = buildList {
            if (manager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true") {
                add(MediaRecorder.AudioSource.UNPROCESSED)
            }
            add(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            add(MediaRecorder.AudioSource.MIC)
        }
        for (source in sources) {
            var audio: AudioRecord? = null
            try {
                audio = AudioRecord(source, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, buffer)
                if (audio.state == AudioRecord.STATE_INITIALIZED) {
                    audio.startRecording()
                    if (audio.recordingState == AudioRecord.RECORDSTATE_RECORDING) return audio
                }
            } catch (_: IllegalStateException) {}
            catch (_: IllegalArgumentException) {}
            audio?.release()
        }
        error("No microphone source available")
    }
}

internal fun format(pattern: String, vararg values: Any): String = String.format(Locale.US, pattern, *values)
