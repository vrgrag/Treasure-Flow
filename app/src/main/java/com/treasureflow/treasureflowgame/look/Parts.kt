package com.treasureflow.treasureflowgame.look

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.treasureflow.treasureflowgame.core.Atlas
import com.treasureflow.treasureflowgame.core.Chime
import kotlin.math.max
import kotlin.math.min

const val SPAN = ViewGroup.LayoutParams.MATCH_PARENT
const val HUG = ViewGroup.LayoutParams.WRAP_CONTENT

/** Wide capsule button with a carved gold rim, used on every menu. */
class PillButton(
    context: Context,
    text: String,
    private val face: Int = Hue.leaf,
    private val textSizeDp: Float = 19f
) : View(context) {

    var caption: String = text
        set(value) {
            field = value
            invalidate()
        }

    var dimmed: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body = RectF()
    private var held = false
    private var action: (() -> Unit)? = null

    init {
        isClickable = true
    }

    fun whenTapped(block: () -> Unit) {
        action = block
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        setMeasuredDimension(
            resolveSize(context.pxi(250f), widthSpec),
            resolveSize(context.pxi(62f), heightSpec)
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                held = true
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                if (held) {
                    held = false
                    invalidate()
                    Chime.play(Chime.Clip.TAP)
                    Chime.buzz()
                    action?.invoke()
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                held = false
                invalidate()
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val lift = px(6f)
        val drop = if (held) lift * 0.6f else 0f
        val radius = height * 0.42f
        val alpha = if (dimmed) 120 else 255

        body.set(px(2f), lift * 0.7f, width - px(2f), height - px(1f))
        paint.shader = null
        paint.color = alphaOf(shade(face, 0.5f), alpha)
        canvas.drawRoundRect(body, radius, radius, paint)

        body.set(px(2f), drop, width - px(2f), height - lift + drop)
        paint.shader = LinearGradient(
            0f, body.top, 0f, body.bottom, glow(face, 0.28f), shade(face, 0.86f), Shader.TileMode.CLAMP
        )
        paint.alpha = alpha
        canvas.drawRoundRect(body, radius, radius, paint)
        paint.shader = null
        paint.alpha = 255

        val sheen = RectF(
            body.left + px(10f), body.top + px(5f),
            body.right - px(10f), body.top + body.height() * 0.4f
        )
        paint.color = Color.argb(if (dimmed) 30 else 70, 255, 255, 255)
        canvas.drawRoundRect(sheen, sheen.height() / 2f, sheen.height() / 2f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = px(3f)
        paint.color = alphaOf(Hue.gold, alpha)
        canvas.drawRoundRect(body, radius, radius, paint)
        paint.style = Paint.Style.FILL

        val size = px(textSizeDp)
        canvas.letter(
            caption, body.centerX(), body.centerY() + size * 0.36f, size,
            alphaOf(Hue.cream, alpha), Hue.ink, px(4.5f)
        )
    }
}

/** Round glyph button for back / pause. */
class DotButton(context: Context, private val glyph: String, private val face: Int = Hue.leafDeep) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var held = false
    private var action: (() -> Unit)? = null

    init {
        isClickable = true
    }

    fun whenTapped(block: () -> Unit) {
        action = block
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val side = resolveSize(context.pxi(48f), widthSpec)
        setMeasuredDimension(side, resolveSize(context.pxi(48f), heightSpec))
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                held = true
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                if (held) {
                    held = false
                    invalidate()
                    Chime.play(Chime.Clip.TAP)
                    action?.invoke()
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                held = false
                invalidate()
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f - px(3f)
        val drop = if (held) px(2f) else 0f
        paint.color = shade(face, 0.55f)
        canvas.drawCircle(cx, cy + px(3f), r, paint)
        paint.shader = LinearGradient(0f, cy - r, 0f, cy + r, glow(face, 0.3f), face, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy + drop, r, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = px(3f)
        paint.color = Hue.gold
        canvas.drawCircle(cx, cy + drop, r, paint)
        paint.style = Paint.Style.FILL
        val size = px(21f)
        canvas.letter(glyph, cx, cy + drop + size * 0.36f, size, Hue.cream, Hue.ink, px(3.5f))
    }
}

/** Left-to-right fill bar. Used by the boot screen and the bell meter. */
class SapBar(
    context: Context,
    private val from: Int = Hue.gold,
    private val to: Int = Hue.amber,
    private val withPercent: Boolean = false
) : View(context) {

    var level: Float = 0f
        set(value) {
            val next = value.coerceIn(0f, 1f)
            if (next != field) {
                field = next
                invalidate()
            }
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val frame = RectF()

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        setMeasuredDimension(
            resolveSize(context.pxi(220f), widthSpec),
            resolveSize(context.pxi(24f), heightSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val r = h / 2f
        frame.set(0f, 0f, width.toFloat(), h)
        paint.color = Color.argb(225, 12, 40, 26)
        canvas.drawRoundRect(frame, r, r, paint)

        val inner = RectF(frame.left + px(3f), frame.top + px(3f), frame.right - px(3f), frame.bottom - px(3f))
        paint.color = Color.argb(255, 8, 26, 17)
        canvas.drawRoundRect(inner, r, r, paint)

        val span = inner.width() * level
        if (span > px(1f)) {
            val fill = RectF(inner.left, inner.top, inner.left + max(span, inner.height()), inner.bottom)
            paint.shader = LinearGradient(fill.left, 0f, fill.right, 0f, from, to, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(fill, r, r, paint)
            paint.shader = null
            val sheen = RectF(fill.left + px(4f), fill.top + px(2.5f), fill.right - px(4f), fill.top + fill.height() * 0.42f)
            if (sheen.right > sheen.left) {
                paint.color = Color.argb(110, 255, 255, 255)
                canvas.drawRoundRect(sheen, sheen.height() / 2f, sheen.height() / 2f, paint)
            }
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = px(2f)
        paint.color = Color.argb(190, 255, 226, 150)
        canvas.drawRoundRect(frame, r, r, paint)
        paint.style = Paint.Style.FILL

        if (withPercent) {
            val size = h * 0.56f
            canvas.letter("${(level * 100).toInt()}%", width / 2f, h / 2f + size * 0.36f, size, Hue.cream, Hue.ink, px(3f))
        }
    }
}

/** Full-screen artwork, centre-cropped, with an optional darkening veil. */
class Scenery(context: Context, private var art: Int, private val veil: Int = 0x59000000) : View(context) {

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    fun show(art: Int) {
        this.art = art
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val bitmap = Atlas.sprite(context, art)
        if (bitmap == null) {
            canvas.drawColor(Hue.night)
            return
        }
        val factor = max(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
        val w = bitmap.width * factor
        val h = bitmap.height * factor
        canvas.drawBitmap(
            bitmap, null,
            RectF((width - w) / 2f, (height - h) / 2f, (width + w) / 2f, (height + h) / 2f), paint
        )
        canvas.drawColor(veil)
    }
}

/** Aspect-preserving sprite. */
class Emblem(context: Context, private var art: Int) : View(context) {

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    fun show(art: Int) {
        this.art = art
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val bitmap = Atlas.sprite(context, art) ?: return
        val factor = min(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
        val w = bitmap.width * factor
        val h = bitmap.height * factor
        canvas.drawBitmap(
            bitmap, null,
            RectF((width - w) / 2f, (height - h) / 2f, (width + w) / 2f, (height + h) / 2f), paint
        )
    }
}

/** Text drawn with the same outline as the HUD, sized in dp. */
class Caption(
    context: Context,
    text: String,
    private val sizeDp: Float = 18f,
    private val fill: Int = Hue.cream,
    private val align: Paint.Align = Paint.Align.CENTER,
    private val edge: Int = Hue.ink
) : View(context) {

    var text: String = text
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val wanted = measureLetters(text, context.px(sizeDp)) + context.px(12f)
        setMeasuredDimension(
            resolveSize(wanted.toInt(), widthSpec),
            resolveSize(context.pxi(sizeDp * 1.5f), heightSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        val size = px(sizeDp)
        val x = when (align) {
            Paint.Align.LEFT -> 0f
            Paint.Align.RIGHT -> width.toFloat()
            else -> width / 2f
        }
        canvas.letter(text, x, height / 2f + size * 0.36f, size, fill, edge, px(sizeDp * 0.22f), align)
    }
}

/** Sliding on/off chip used by the options screen. */
class ToggleChip(context: Context, on: Boolean) : View(context) {

    var on: Boolean = on
        private set

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val track = RectF()
    private var slide = if (on) 1f else 0f
    private var action: ((Boolean) -> Unit)? = null

    init {
        isClickable = true
    }

    fun whenSwitched(block: (Boolean) -> Unit) {
        action = block
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        setMeasuredDimension(
            resolveSize(context.pxi(66f), widthSpec),
            resolveSize(context.pxi(36f), heightSpec)
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            on = !on
            Chime.play(Chime.Clip.TAP)
            action?.invoke(on)
            animateSlide()
        }
        return true
    }

    private fun animateSlide() {
        val target = if (on) 1f else 0f
        post(object : Runnable {
            override fun run() {
                slide += (target - slide) * 0.35f
                invalidate()
                if (kotlin.math.abs(target - slide) > 0.01f) postDelayed(this, 16)
                else {
                    slide = target
                    invalidate()
                }
            }
        })
    }

    override fun onDraw(canvas: Canvas) {
        track.set(0f, 0f, width.toFloat(), height.toFloat())
        val radius = height / 2f
        paint.color = if (on) Hue.leaf else shade(Hue.night, 1.4f)
        canvas.drawRoundRect(track, radius, radius, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = px(2.5f)
        paint.color = Hue.gold
        canvas.drawRoundRect(track, radius, radius, paint)
        paint.style = Paint.Style.FILL

        val knobR = radius - px(5f)
        val cx = radius + slide * (width - radius * 2f)
        paint.color = Hue.cream
        canvas.drawCircle(cx, radius, knobR, paint)
    }
}

fun plate(context: Context, fill: Int = Hue.nightSoft, rim: Int = Hue.gold, radiusDp: Float = 24f): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = context.px(radiusDp)
        colors = intArrayOf(alphaOf(glow(fill, 0.12f), 242), alphaOf(shade(fill, 0.78f), 246))
        orientation = GradientDrawable.Orientation.TOP_BOTTOM
        setStroke(context.pxi(3f), rim)
    }

/** Shared screen header: round back key, centred title, balanced spacer. */
fun crestBar(context: Context, title: String, onBack: () -> Unit): LinearLayout {
    val back = DotButton(context, "\u2039")
    back.whenTapped(onBack)
    return LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = android.view.Gravity.CENTER_VERTICAL
        addView(back, LinearLayout.LayoutParams(context.pxi(46f), context.pxi(46f)))
        addView(
            Caption(context, title, 21f, Hue.gold),
            LinearLayout.LayoutParams(0, context.pxi(46f), 1f)
        )
        addView(View(context), LinearLayout.LayoutParams(context.pxi(46f), context.pxi(46f)))
    }
}

fun column(context: Context, build: LinearLayout.() -> Unit = {}): LinearLayout =
    LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        build()
    }

fun row(context: Context, build: LinearLayout.() -> Unit = {}): LinearLayout =
    LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        build()
    }

fun stackParams(width: Int, height: Int, gravity: Int): FrameLayout.LayoutParams =
    FrameLayout.LayoutParams(width, height, gravity)

fun lineParams(width: Int, height: Int, weight: Float = 0f, top: Int = 0): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(width, height, weight).apply { topMargin = top }
