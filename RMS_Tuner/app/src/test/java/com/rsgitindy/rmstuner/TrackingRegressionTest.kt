package com.rsgitindy.rmstuner

import org.junit.Assert.*
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

class TrackingRegressionTest {
    private class Stream(val mode: String, val interval: Int, val midi: Int, val competing: Boolean) {
        private val tuning = Tuning(profile = Temperament.NONE)
        private val lock = midi.takeIf { mode == "Focus" }
        private val detector = PitchDetector(48000)
        private val noiseGate = NoiseGate()
        private val tracker = Tracking()
        private val rng = Random(406)
        private val frame = FloatArray(8192)
        private var phase = 0.0
        private var otherPhase = 0.0
        private var total = 0L
        val now get() = total * 1000 / 48000
        var display: Reading? = null
        var last = Tracking.Update(false)
        var amplitude = .32
        var threshold = -59.0
        private val register = tuning.target(midi, 440.0, 0)

        fun emit(frames: Int, from: Double, to: Double = from, callback: (Int, Tracking.Update) -> Unit = { _, _ -> }) {
            val count = frames * 1024
            repeat(frames) { hop ->
                System.arraycopy(frame, 1024, frame, 0, frame.size - 1024)
                for (i in 0 until 1024) {
                    val cents = from + (to - from) * (1024 * hop + i) / count
                    val hz = register * 2.0.pow(cents / 1200)
                    phase += 2 * PI * hz / 48000
                    otherPhase += 2 * PI * register * 1.31 / 48000
                    val others = if (competing && amplitude >= .1) .076 * sin(otherPhase) + .014 * rng.nextGaussian() else 0.0
                    frame[i + frame.size - 1024] = (amplitude * sin(phase) + others).toFloat()
                }
                total += 1024
                if (total >= frame.size) {
                    val target = lock?.let { register }
                    val hz = detector.detect(frame, now, if (mode == "Normal") mode else "Stage", 0, target)
                    val db = Pitch.level(frame)
                    val gate = noiseGate.update(db, hz != null, false, threshold)
                    last = tracker.add(hz.takeIf { noiseGate.accept(db, gate) }, now, interval,
                        if (mode == "Stage") 150 else 100) { f, confirmed ->
                        tuning.reading(f, 440.0, 0, lock, confirmed)
                    }
                    last.display?.let { display = it }
                    callback(hop, last)
                }
            }
        }
    }

    @Test fun followsPhaseContinuousStepsInBothDirections() {
        for (mode in listOf("Normal", "Stage", "Focus")) {
            for (midi in listOf(33, 69, 83)) {
                for (interval in listOf(25, 250, 1000)) {
                    val stream = Stream(mode, interval, midi, mode != "Normal")
                    stream.emit(18, -35.0)
                    assertTrue("$mode $midi initial acquisition", stream.last.live)
                    for (target in listOf(37.0, -35.0)) {
                        val start = stream.now
                        var motionTime = Long.MAX_VALUE
                        var displayTime = Long.MAX_VALUE
                        val frames = (2 * interval + 360) * 48000 / (1024 * 1000)
                        stream.emit(frames, target) { _, update ->
                            assertTrue("$mode $midi unexpectedly lost accepted input", update.live)
                            if (abs((update.motionCents ?: 999.0) - target) < 7) {
                                motionTime = min(motionTime, stream.now - start)
                            }
                            if (abs((update.display?.cents ?: 999.0) - target) < 7) {
                                displayTime = min(displayTime, stream.now - start)
                            }
                        }
                        println("$mode MIDI $midi / ${interval}ms / $target cents: motion ${motionTime}ms, Hz display ${displayTime}ms")
                        assertTrue("$mode $midi motion reacquisition $motionTime ms", motionTime <= 320)
                        // After a gradual estimator transition the display can use one window of
                        // settling and then wait for its next configured refresh.
                        assertTrue("$mode $midi display reacquisition $displayTime ms", displayTime <= 2 * interval + 300)
                    }
                }
            }
        }
    }

    @Test fun sweepsAcrossSemitoneWithoutLosingDetection() {
        for (mode in listOf("Normal", "Stage")) {
            for (interval in listOf(25, 1000)) {
                val stream = Stream(mode, interval, 69, mode == "Stage")
                stream.emit(22, -30.0)
                for ((from, to) in listOf(-30.0 to 135.0, 135.0 to -30.0)) {
                    stream.emit(36, from, to) { _, update -> assertTrue(update.live) }
                    stream.emit(14, to) { _, update -> assertTrue(update.live) }
                    assertEquals(if (to > 0) 70 else 69, stream.display!!.midi)
                    assertEquals(if (to > 0) 35.0 else -30.0, stream.last.motionCents!!, 6.0)
                }
            }
        }
    }

    @Test fun vibratoSilenceAndGateReacquisition() {
        for (mode in listOf("Normal", "Stage", "Focus")) {
            val stream = Stream(mode, 1000, 69, mode == "Stage")
            stream.emit(20, 0.0)
            var min = 0.0
            var max = 0.0
            var previous = 0.0
            for (i in 0 until 47) {
                val cents = 27 * sin(2 * PI * i / 10.0)
                stream.emit(1, previous, cents) { _, update ->
                    assertTrue(update.live)
                    min = minOf(min, update.motionCents ?: 0.0)
                    max = maxOf(max, update.motionCents ?: 0.0)
                }
                previous = cents
            }
            assertTrue("$mode vibrato $min to $max cents", min < -8 && max > 8)
            stream.amplitude = .001
            stream.threshold = -37.0
            stream.emit(26, 0.0)
            assertFalse("$mode gate did not expire", stream.last.live)
            stream.amplitude = .32
            stream.emit(20, 40.0)
            assertTrue("$mode did not reacquire", stream.last.live)
            assertEquals(40.0, stream.last.motionCents!!, 6.0)
        }
    }

    @Test fun stageBriefHigherNoteDoesNotEvictTrackButSustainedDominantNoteDoes() {
        val e = StageEngine()
        fun chord(old: Double, next: Double) = FloatArray(8192) { i ->
            (old * sin(2 * PI * 440 * i / 48000) + next * sin(2 * PI * 525 * i / 48000)).toFloat()
        }
        assertEquals(440.0, e.detect(chord(.24, .12), 0, "Stage", 25.0, 5000.0)!!, 2.0)
        for (now in 20L..160L step 20) {
            assertEquals(440.0, e.detect(chord(.21, .31), now, "Stage", 25.0, 5000.0)!!, 2.0)
        }
        assertEquals(525.0, e.detect(chord(.21, .31), 180, "Stage", 25.0, 5000.0)!!, 2.0)
    }
}
