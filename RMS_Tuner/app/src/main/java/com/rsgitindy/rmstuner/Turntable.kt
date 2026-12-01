package com.rsgitindy.rmstuner

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

internal class Turntable(
    context: Context, settings: () -> Unit, reference: () -> Unit,
    mode: () -> Unit, sensitivity: () -> Unit, record: () -> Unit
) : ViewGroup(context) {
    private val surface = DeckSurface(context)
    private val gear = button("☰", "Settings and help", settings)
    private val a4 = button("", "A4 reference", reference)
    private val detection = button("", "Detection mode", mode)
    private val gate = button("", "Sensitivity", sensitivity)
    private val recordButton = button("", "Record eight seconds of audio", record)
    private val buttons = listOf(gear, a4, detection)
    init { gear.background = null; gate.background = null; gate.alpha = 0.01f }
    private var landscape = false
    private var scale = 1f
    private var xOrigin = 0f
    private var yOrigin = 0f
    private var minimumTouch = 0
    private var lastMeterPaint = 0L
    private var lastAccessibilityUpdate = 0L
    private var displayedTargetHz: Double? = null

    val reading get() = surface.reading

    init {
        setBackgroundColor(Color.BLACK)
        addView(surface)
        buttons.forEach { addView(it) }
        addView(recordButton)
        addView(gate)
        recordingState("Record", true)
    }

    fun recordingState(label: String, enabled: Boolean) {
        recordButton.text = ""
        recordButton.background = null
        surface.recording = !enabled
        surface.invalidate()
        recordButton.contentDescription = if (enabled) "Record eight seconds of audio" else label
        recordButton.isEnabled = enabled
    }

    private fun button(label: String, description: String, click: () -> Unit) = Button(context).apply {
        text = label
        contentDescription = description
        isAllCaps = false
        gravity = Gravity.CENTER
        setTextColor(0xfffff5e7.toInt())
        ellipsize = TextUtils.TruncateAt.END
        maxLines = 2
        setPadding(3, 0, 3, 0)
        minimumWidth = 0
        minimumHeight = 0
        minWidth = 0
        minHeight = 0
        stateListAnimator = null
        val gloss = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xff45413e.toInt(), 0xff1d1b1a.toInt(), 0xff090909.toInt()))
        gloss.cornerRadius = 10 * resources.displayMetrics.density
        gloss.setStroke(1.coerceAtLeast(resources.displayMetrics.density.roundToInt()), 0xffaaa097.toInt())
        background = RippleDrawable(ColorStateList.valueOf(0x65ffffff), gloss, null)
        setOnClickListener { click() }
    }

    fun configure(reference: Double, tolerance: Double, mode: String, target: Int?,
                  automatic: Boolean, threshold: Double, rings: Boolean, damping: Int) {
        a4.text = format("A4 = %.1f Hz", reference)
        a4.contentDescription = "A4 reference, " + format("%.1f hertz", reference)
        val modeLabel = if (target != null) "● Focus · " + Pitch.name(target) + " ▾" else "● " + mode + " Mode ▾"
        detection.text = SpannableString(modeLabel).apply {
            setSpan(ForegroundColorSpan(0xff72f33d.toInt()), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        detection.contentDescription = if (target != null) "Detection mode, Focus, " + Pitch.name(target)
            else "Detection mode, " + mode
        gate.text = ""
        gate.contentDescription = if (automatic) "Sensitivity, automatic" else "Sensitivity, manual threshold $threshold dBFS"
        surface.tolerance = tolerance
        surface.rings = rings
        surface.damping = damping
        surface.target = target
        surface.invalidate()
    }

    fun clear() {
        surface.reading = null
        surface.live = false
        surface.message = "Listening…"
        displayedTargetHz = null
        surface.contentDescription = surface.message
        surface.invalidate()
    }

    fun discardHeld() {
        if (!surface.live) clear()
    }

    fun meter(db: Double, threshold: Double) {
        surface.level = db
        surface.threshold = threshold
    }

    fun show(reading: Reading, targetHz: Double) {
        surface.reading = reading
        displayedTargetHz = targetHz
    }

    fun signal(live: Boolean, cents: Double?, hold: Boolean, status: String) {
        val stateChanged = surface.live != live || surface.message != status || (!hold && surface.reading != null && !live)
        if (!live && surface.live && hold) {
            surface.reading = surface.reading?.copy(cents = surface.motionCents)
        }
        surface.live = live
        cents?.let { surface.motionCents = it }
        surface.message = status
        if (!live && !hold) surface.reading = null
        val now = SystemClock.uptimeMillis()
        if (stateChanged || now - lastAccessibilityUpdate >= 250) {
            lastAccessibilityUpdate = now
            val r = surface.reading
            val level = if (surface.level < -60) "Input below −60 dBFS" else format("Input %.0f dBFS", surface.level)
            val pitch = if (r == null) status else {
                val qualifier = if (live) "" else "Holding "
                val error = if (live) surface.motionCents else r.cents
                qualifier + format("%s%d, %.2f hertz, %+.1f cents", r.note, r.octave, r.hz, error)
            }
            val target = displayedTargetHz?.takeIf { r != null }?.let { format(". Target %.2f hertz", it) } ?: ""
            surface.contentDescription = "$pitch$target. $level"
        }
        if (stateChanged || live || now - lastMeterPaint >= 80) {
            lastMeterPaint = now
            surface.invalidate()
        }
    }

    private fun positions() = if (landscape) LANDSCAPE_CONTROLS else PORTRAIT_CONTROLS

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        landscape = w > h
        val virtualWidth = if (landscape) 860f else 400f
        val virtualHeight = if (landscape) 420f else 880f
        scale = min(w / virtualWidth, h / virtualHeight)
        xOrigin = (w - scale * virtualWidth) / 2
        yOrigin = (h - scale * virtualHeight) / 2
        minimumTouch = ceil(48 * resources.displayMetrics.density).toInt()
        surface.measure(exact(w), exact(h))
        surface.setLayout(landscape, scale, xOrigin, yOrigin)
        for ((i, rect) in positions().withIndex()) {
            val button = buttons[i]
            val styledSize = (if (i == 0) 30f else if (!landscape) 18f else 22f) * scale
            button.setTextSize(TypedValue.COMPLEX_UNIT_PX, styledSize.coerceAtLeast(1f))
            button.measure(exact((rect.width() * scale).roundToInt().coerceAtLeast(minimumTouch)),
                exact((rect.height() * scale).roundToInt().coerceAtLeast(minimumTouch)))
        }
        recordButton.setTextSize(TypedValue.COMPLEX_UNIT_PX, (19 * scale).coerceAtLeast(1f))
        gate.measure(exact(((if (landscape) 54 else 320) * scale).roundToInt().coerceAtLeast(minimumTouch)), exact(((if (landscape) 290 else 55) * scale).roundToInt().coerceAtLeast(minimumTouch)))
        recordButton.measure(exact((43 * scale).roundToInt().coerceAtLeast(minimumTouch)),
            exact((43 * scale).roundToInt().coerceAtLeast(minimumTouch)))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        surface.layout(0, 0, width, height)
        var nextTop = 0
        for ((i, rect) in positions().withIndex()) {
            val button = buttons[i]
            val left = (xOrigin + rect.centerX() * scale - button.measuredWidth / 2f).roundToInt()
                .coerceIn(0, (width - button.measuredWidth).coerceAtLeast(0))
            val desiredTop = (yOrigin + rect.centerY() * scale - button.measuredHeight / 2f).roundToInt()
            val top = (if (landscape) desiredTop.coerceAtLeast(nextTop) else desiredTop).coerceAtMost((height - button.measuredHeight).coerceAtLeast(0))
            button.layout(left, top, left + button.measuredWidth, top + button.measuredHeight)
            nextTop = top + button.measuredHeight
        }
        val gx = if (landscape) 99f else 200f
        val gy = if (landscape) 225f else 359f
        val gl = (xOrigin + gx * scale - gate.measuredWidth / 2f).roundToInt()
        val gt = (yOrigin + gy * scale - gate.measuredHeight / 2f).roundToInt()
        gate.layout(gl, gt, gl + gate.measuredWidth, gt + gate.measuredHeight)
        val recordX = if (landscape) 249f else 62f
        val recordY = if (landscape) 340f else 531f
        val recordLeft = (xOrigin + recordX * scale - recordButton.measuredWidth / 2f).roundToInt()
            .coerceIn(0, (width - recordButton.measuredWidth).coerceAtLeast(0))
        val recordTop = (yOrigin + recordY * scale - recordButton.measuredHeight / 2f).roundToInt()
            .coerceIn(0, (height - recordButton.measuredHeight).coerceAtLeast(0))
        recordButton.layout(recordLeft, recordTop, recordLeft + recordButton.measuredWidth,
            recordTop + recordButton.measuredHeight)
    }

    private fun exact(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)

    private companion object {
        val PORTRAIT_CONTROLS = arrayOf(RectF(310f, 42f, 370f, 92f), RectF(48f, 150f, 192f, 200f),
            RectF(205f, 150f, 360f, 200f))
        val LANDSCAPE_CONTROLS = arrayOf(RectF(777f, 100f, 833f, 154f), RectF(623f, 177f, 833f, 227f),
            RectF(623f, 245f, 833f, 299f))
    }
}

private class DeckSurface(context: Context) : View(context) {
    var recording = false
    var damping = 2
    private val faders = FaderMotion()
    private var lastFaderDraw = 0L
    var reading: Reading? = null
    var live = false
    var level = -120.0
    var threshold = -40.0
    var message = "Listening…"
    var tolerance = 3.0
    var motionCents = 0.0
    var rings = true
    var target: Int? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val panelPortrait by lazy { BitmapFactory.decodeResource(resources, R.drawable.deck_portrait) }
    private val panelLandscape by lazy { BitmapFactory.decodeResource(resources, R.drawable.deck_landscape) }
    private val arm by lazy { BitmapFactory.decodeResource(resources, R.drawable.deck_tonearm) }
    private val brand by lazy { BitmapFactory.decodeResource(resources, R.drawable.deck_brand) }
    private val motion = StrobeMotion()
    private val ringPaths = Array(3) { Path() }
    private val groovePath = Path()
    private val panel = RectF()
    private val panelClip = Path()
    private val art = RectF()
    private val platterClip = Path()
    private val grooveClip = Path()
    private val discShader = RadialGradient(0f, 0f, 1f,
        intArrayOf(Color.BLACK, 0xff090909.toInt(), 0xff151515.toInt(), Color.BLACK, 0xff181818.toInt()),
        floatArrayOf(0f, .44f, .72f, .91f, 1f), Shader.TileMode.CLAMP)
    private val reflectionShader = SweepGradient(0f, 0f,
        intArrayOf(0x00ffffff, 0x30c6d2dd, 0x00ffffff, 0x00ffffff, 0x22c6d2dd, 0x00ffffff, 0x00ffffff),
        floatArrayOf(0f, .045f, .12f, .46f, .54f, .62f, 1f))
    private val trackShader = LinearGradient(0f, -10f, 0f, 10f,
        0xff777573.toInt(), 0xff22201d.toInt(), Shader.TileMode.CLAMP)
    private val capShader = LinearGradient(-16f, -14f, 16f, 15f,
        intArrayOf(0xff94704c.toInt(), 0xfff6eee6.toInt(), 0xff81746b.toInt(), 0xffdedad1.toInt(), 0xff96643a.toInt()),
        floatArrayOf(0f, .24f, .49f, .73f, 1f), Shader.TileMode.CLAMP)
    private val ringColors = intArrayOf(0xffcdfac0.toInt(), 0xffe9ee42.toInt(), 0xffefefed.toInt())
    private var lastDraw = 0L
    private var landscape = false
    private var scale = 1f
    private var xOrigin = 0f
    private var yOrigin = 0f
    private val parchment = 0xfffff0dc.toInt()
    private val idle = 0xffa7a49f.toInt()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        isFocusable = true
        contentDescription = message
        platterClip.addCircle(0f, 0f, 1f, Path.Direction.CW)
        grooveClip.fillType = Path.FillType.EVEN_ODD
        grooveClip.addCircle(0f, 0f, .81f, Path.Direction.CW)
        grooveClip.addCircle(0f, 0f, .51f, Path.Direction.CW)
        for (i in 0..47) groovePath.addCircle(0f, 0f, .51f + i * .0063f, Path.Direction.CW)
        val marks = intArrayOf(64, 60, 56)
        for (ring in marks.indices) {
            val outer = .944f - .073f * ring
            val inner = outer - .035f
            val count = marks[ring]
            for (i in 0 until count) {
                val a = 2 * Math.PI * i / count
                val b = a + (2 * Math.PI / count) * .48
                fun x(r: Float, angle: Double) = (r * kotlin.math.cos(angle)).toFloat()
                fun y(r: Float, angle: Double) = (r * kotlin.math.sin(angle)).toFloat()
                ringPaths[ring].apply {
                    moveTo(x(inner, a), y(inner, a))
                    lineTo(x(outer, a), y(outer, a))
                    lineTo(x(outer, b), y(outer, b))
                    lineTo(x(inner, b), y(inner, b))
                    close()
                }
            }
        }
    }

    fun setLayout(wide: Boolean, factor: Float, left: Float, top: Float) {
        landscape = wide
        scale = factor
        xOrigin = left
        yOrigin = top
        panel.set(0f, 0f, if (wide) 860f else 400f, if (wide) 420f else 880f)
        panelClip.reset()
        panelClip.addRoundRect(panel, 31f, 31f, Path.Direction.CW)
    }

    override fun onDraw(c: Canvas) {
        if (scale <= 0f) return
        val frame = SystemClock.uptimeMillis()
        val elapsed = if (lastDraw == 0L) 0.0 else ((frame - lastDraw) / 1000.0).coerceIn(0.0, .05)
        lastDraw = if (live || abs(motion.reflection) > 0f) frame else 0
        motion.advance(elapsed, motionCents, tolerance, live, rings)
        val r = reading
        val dt = if (lastFaderDraw == 0L) 0.0 else (frame - lastFaderDraw).coerceAtLeast(0L) / 1000.0
        lastFaderDraw = frame
        val moving = faders.advance(dt, ((level + 60) / 60).coerceIn(0.0, 1.0),
            if (live && r != null) ((motionCents + 20) / 40).coerceIn(0.0, 1.0) else null,
            r != null, damping)
        val tint = r?.let { intonationColor(if (live) motionCents else it.cents, tolerance) } ?: idle
        c.save()
        c.translate(xOrigin, yOrigin)
        c.scale(scale, scale)
        c.clipPath(panelClip)
        p.color = Color.WHITE
        c.drawBitmap(if (landscape) panelLandscape else panelPortrait, null, panel, p)
        c.save()
        val bx = if (landscape) 718f else 151f
        val by = if (landscape) 92f else 77f
        c.rotate(-10f, bx, by)
        val brandHalf = if (landscape) 109f else 126f
        val brandHeight = brandHalf * 31f / 109f
        art.set(bx - brandHalf, by - brandHeight, bx + brandHalf, by + brandHeight)
        c.drawBitmap(brand, null, art, p)
        c.restore()
        if (landscape) {
            fader(c, 99f, 354f, 96f, true, true, tint)
            fader(c, 163f, 354f, 96f, true, false, tint)
            platter(c, 416f, 210f, 178f, tint)
            tonearm(c, 463f, 24f, 621f, 396f)
            recordLight(c, 249f, 340f)
        } else {
            fader(c, 359f, 54f, 345f, false, true, tint)
            fader(c, 434f, 54f, 345f, false, false, tint)
            platter(c, 184.5f, 676f, 166f, tint)
            tonearm(c, 237.5f, 495f, 381.5f, 834f)
            recordLight(c, 62f, 531f)
        }
        c.restore()
        if (live || moving || abs(motion.reflection) > 0f) postInvalidateOnAnimation()
    }

    private fun recordLight(c: Canvas, x: Float, y: Float) {
        p.color = 0xff171717.toInt()
        c.drawCircle(x, y, 15f, p)
        p.color = 0xffb5aaa0.toInt()
        c.drawCircle(x, y, 12f, p)
        p.color = if (recording) 0xffff4545.toInt() else 0xff8d2020.toInt()
        c.drawCircle(x, y, 8f, p)
    }

    private fun platter(c: Canvas, x: Float, y: Float, radius: Float, tint: Int) {
        c.save()
        c.translate(x, y)
        c.scale(radius, radius)
        p.color = 0xaa000000.toInt()
        c.drawCircle(.012f, .016f, 1.01f, p)
        c.clipPath(platterClip)
        p.color = Color.WHITE
        p.shader = discShader
        c.drawCircle(0f, 0f, 1f, p)
        p.shader = null

        p.style = Paint.Style.STROKE
        p.strokeWidth = .0023f
        p.color = 0xff202020.toInt()
        c.drawPath(groovePath, p)
        p.style = Paint.Style.FILL
        c.save()
        c.clipPath(grooveClip)
        c.rotate(177f + motion.reflection)
        p.shader = reflectionShader
        p.color = Color.WHITE
        c.drawCircle(0f, 0f, .82f, p)
        p.shader = null
        c.restore()

        if (rings) {
            for (i in ringPaths.indices) {
                c.save()
                c.rotate(motion.phases[i])
                p.color = if (reading != null) ringColors[i] else 0xff555550.toInt()
                c.drawPath(ringPaths[i], p)
                c.restore()
            }
            if (reading != null) {
                p.color = tint and 0x00ffffff or 0x33000000
                c.drawRoundRect(-.065f, -1f, .065f, -.62f, .035f, .035f, p)
                p.color = tint
                c.drawRoundRect(-.020f, -1f, .020f, -.62f, .01f, .01f, p)
            }
        }
        c.restore()

        val r = reading
        val note = r?.let { it.note + it.octave } ?: target?.let(Pitch::name) ?: "—"
        label(c, r?.let { format("%.2f Hz", it.hz) } ?: message, x, y - radius * .42f,
            radius * if (r != null) .155f else .094f, parchment, true)
        noteLabel(c, note, x, y + radius * .28f, radius * if (note.length > 2) .65f else .82f, tint)
        if (r != null) {
            val cents = if (live) motionCents else r.cents
            label(c, format("%+.1f¢", cents), x, y + radius * .56f, radius * .23f, tint, true)
            if (!live) label(c, "HOLD", x, y + radius * .69f, radius * .085f, parchment, true)
        }
    }

    private fun tonearm(c: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        p.color = Color.WHITE
        val scale = min((right - left) / arm.width, (bottom - top) / arm.height)
        val halfWidth = arm.width * scale / 2
        val halfHeight = arm.height * scale / 2
        val x = (left + right) / 2
        val y = (top + bottom) / 2
        art.set(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight)
        c.drawBitmap(arm, null, art, p)
    }

    private fun fader(c: Canvas, position: Float, start: Float, end: Float, vertical: Boolean, input: Boolean, tint: Int) {
        val r = reading
        val inputAmount = ((level + 60) / 60).coerceIn(0.0, 1.0)
        val cents = if (live) motionCents else r?.cents ?: 0.0
        val fraction = if (input) faders.input else faders.intonation
        val length = abs(end - start)
        val point = (length * fraction).toFloat()
        c.save()
        if (vertical) {
            c.translate(position, start)
            c.rotate(-90f)
        } else {
            c.translate(start, position)
        }
        p.color = 0xff070707.toInt()
        c.drawRoundRect(-11f, -12f, length + 11f, 12f, 10f, 10f, p)
        p.shader = trackShader
        c.drawRoundRect(-8f, -9f, length + 8f, 9f, 8f, 8f, p)
        p.shader = null
        p.color = 0xff050505.toInt()
        c.drawRoundRect(-6f, -6f, length + 6f, 6f, 6f, 6f, p)
        if (point > 0 && (input || r != null)) {
            p.color = tint and 0x00ffffff or 0x3b000000
            c.drawRoundRect(-1f, -6f, point + 1f, 6f, 4f, 4f, p)
            p.color = tint
            c.drawRoundRect(0f, -2.5f, point, 2.5f, 2.5f, 2.5f, p)
        }
        if (input) {
            for (i in 0 until 36) {
                val segment = i / 36.0
                p.color = when {
                    inputAmount <= segment -> 0xff2c2b26.toInt()
                    segment < .65 -> 0xff62ef33.toInt()
                    segment < .85 -> 0xffefd92c.toInt()
                    else -> 0xffffaa23.toInt()
                }
                val near = if (vertical) -30f else -29f
                c.drawRoundRect(i * length / 36, near, (i + .73f) * length / 36, near + 10f, 1f, 1f, p)
            }
            val thresholdX = ((threshold + 60) / 60).coerceIn(0.0, 1.0).toFloat() * length
            p.color = parchment
            p.strokeWidth = 1.3f
            c.drawLine(thresholdX, -31f, thresholdX, -18f, p)
        }
        if (input || r != null) cap(c, point, if (input) null else tint)
        c.restore()

        if (vertical) {
            val titleX = position + if (input) -8f else 17f
            label(c, if (input) "Input Meter" else "Intonation", titleX, 46f, 15f, parchment)
            label(c, if (input) "(dBFS)" else "(cents)", titleX, 62f, 15f, parchment)
        } else {
            label(c, if (input) "Input Meter (dBFS)" else "Intonation (cents)", start + 57f, position - if (input) 68f else 25f,
                15f, parchment)
        }
        val low = if (input) -60 else -20
        val high = if (input) 0 else 20
        val step = if (input) 10 else 5
        for (value in low..high step step) {
            val offset = (value - low) * length / (high - low)
            val text = if (value > 0) "+$value" else value.toString()
            if (vertical) {
                label(c, text, position + if (input) -42f else 36f, start - offset + 5f, 16f, parchment)
            } else {
                val x = start + offset
                val y = position + if (input) -45f else 34f
                c.save()
                c.rotate(90f, x, y)
                label(c, text, x, y + 5f, 15f, parchment)
                c.restore()
            }
        }
    }

    private fun cap(c: Canvas, x: Float, dot: Int?) {
        c.save()
        c.translate(x, 0f)
        p.color = 0xb8000000.toInt()
        c.drawRoundRect(-17f, -11f, 18f, 17f, 5f, 5f, p)
        p.shader = capShader
        p.color = Color.WHITE
        c.drawRoundRect(-16f, -14f, 16f, 14f, 5f, 5f, p)
        p.shader = null
        p.color = 0xafffffff.toInt()
        p.strokeWidth = 1f
        c.drawLine(0f, -11f, 0f, 11f, p)
        if (dot == null) {
            label(c, "*", 0f, 7f, 22f, 0xff292522.toInt(), true)
        }
        if (dot != null) {
            p.color = 0xff302b22.toInt()
            c.drawCircle(0f, 0f, 7f, p)
            p.color = dot
            c.drawCircle(0f, 0f, 5.5f, p)
        }
        c.restore()
    }

    private fun noteLabel(c: Canvas, note: String, x: Float, y: Float, size: Float, color: Int) {
        val index = note.indexOfFirst { it == '♯' || it == '♭' || it == '#' || it == 'b' }
        if (index < 0) { label(c, note, x, y, size, color, true); return }
        val left = note.substring(0, index)
        val accidental = note.substring(index, index + 1)
        val right = note.substring(index + 1)
        p.typeface = Typeface.DEFAULT_BOLD
        p.color = color
        p.textAlign = Paint.Align.LEFT
        p.textSize = size
        val lw = p.measureText(left)
        val rw = p.measureText(right)
        p.textSize = size * .5f
        val aw = p.measureText(accidental)
        val gap = size * .025f
        val start = x - (lw + aw + rw + 2 * gap) / 2
        p.textSize = size
        c.drawText(left, start, y, p)
        p.textSize = size * .5f
        c.drawText(accidental, start + lw + gap, y - size * .38f, p)
        p.textSize = size
        c.drawText(right, start + lw + aw + 2 * gap, y, p)
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false) {
        p.color = color
        p.textSize = size
        p.textAlign = Paint.Align.CENTER
        p.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        c.drawText(text, x, y, p)
    }
}
