package com.rsgitindy.rmstuner

import kotlin.math.abs
import kotlin.math.pow

internal class PitchDetector(rate: Int) {
    private val sampleRate = rate
    private val stage = StageEngine(rate)
    private val yinFrame = FloatArray(4096)
    private val focusRatio = 2.0.pow(Pitch.FOCUS_CENTS / 1200.0)
    val learning get() = stage.learning

    fun reset() = stage.resetTracking()
    fun learn(frames: Int) = stage.learn(frames)

    fun detect(frame: FloatArray, now: Long, mode: String, instrument: Int, target: Double?): Double? {
        val (low, high) = if (target != null) target / focusRatio to target * focusRatio
            else InstrumentProfiles.ranges[instrument]
        val learningFrame = stage.learning
        val normal = mode == "Normal" && target == null
        val spectral = if (!normal || learningFrame) stage.detect(frame, now, mode, low, high, target) else null
        if (learningFrame || (!normal && spectral == null)) return null
        System.arraycopy(frame, frame.size - yinFrame.size, yinFrame, 0, yinFrame.size)
        val yin = Pitch.detect(yinFrame, sampleRate)?.takeIf { it in low..high }
        if (normal) return yin
        return spectral?.let { f ->
            if (yin != null && abs(Pitch.cents(yin, f)) < 20) (f + yin) / 2 else f
        }
    }
}

internal class Tracking {
    data class Update(val live: Boolean, val display: Reading? = null, val motionCents: Double? = null)

    private val tracker = NoteTracker()
    private val average = Response()
    private val motion = Response()
    private var lastValid: Long? = null
    private var lastDisplay: Long? = null

    fun reset() {
        tracker.reset()
        average.reset()
        motion.reset()
        lastValid = null
        lastDisplay = null
    }

    fun add(hz: Double?, now: Long, interval: Int, confirmation: Int,
            read: (Double, Int?) -> Reading?): Update {
        val raw = hz?.let { read(it, null) }
        val detected = lastValid
        if (detected != null && now - detected > 300) reset()
        val confirmed = tracker.accept(raw, now, confirmation)
        val visible = tracker.confirmed
        if (raw != null) lastValid = now
        val live = lastValid != null && visible != null
        if (raw == null || visible == null) return Update(live)

        val coherent = confirmed ?: read(raw.hz, visible.midi)?.takeIf { abs(it.cents) <= 145 }
            ?: return Update(live)
        fun forVisible(hz: Double) = read(hz, visible.midi) ?: coherent
        val fast = motion.add(coherent, now, 85, ::forVisible)
        val averaged = average.add(coherent, now, interval, ::forVisible)
        val shownAt = lastDisplay
        val display = if (shownAt == null || average.changed || now - shownAt >= interval) {
            lastDisplay = now
            averaged
        } else null
        return Update(live, display, fast.cents)
    }
}
