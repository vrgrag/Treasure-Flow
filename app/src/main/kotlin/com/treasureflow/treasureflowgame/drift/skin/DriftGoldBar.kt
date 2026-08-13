package com.treasureflow.treasureflowgame.drift.skin

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Mahogany pill on the gold plaque. Gold-on-gold vanished into the
 * artwork; dark fill + cream label + gold rim is the readable pair.
 * Label is geometrically centred (line metrics, not baseline).
 */
internal class DriftGoldBar(
    context: Context,
    private val caption: String,
    private val muted: Boolean = false,
) : View(context) {

    var busy: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private var held = false
    private var action: (() -> Unit)? = null
    private val shade = RectF()
    private val body = RectF()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val drop = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99000000.toInt()
    }
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFF4D4.toInt()
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val spin = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = 0xFFFFF4D4.toInt()
        strokeCap = Paint.Cap.ROUND
    }
    private var spinAngle = 0f

    init {
        elevation = 10f
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = caption
        isClickable = true
        isFocusable = true
    }

    fun onTap(block: () -> Unit) {
        action = block
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val density = resources.displayMetrics.density
        val minW = (120 * density).roundToInt()
        val minH = (44 * density).roundToInt()
        setMeasuredDimension(
            resolveSize(minW, widthMeasureSpec),
            resolveSize(minH, heightMeasureSpec),
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val pad = h * 0.08f
        shade.set(pad, pad * 1.4f, w - pad, h - pad * 0.4f)
        body.set(pad, pad * 0.4f, w - pad, h - pad * 1.2f)
        val top = if (muted) 0xFF4A2814.toInt() else 0xFF8B2410.toInt()
        val bot = if (muted) 0xFF1C0C06.toInt() else 0xFF3B0E08.toInt()
        fill.shader = LinearGradient(
            0f, body.top, 0f, body.bottom,
            top, bot, Shader.TileMode.CLAMP,
        )
        rim.color = if (muted) 0xFFC9922B.toInt() else 0xFFFFE082.toInt()
        rim.strokeWidth = h * 0.055f
        label.textSize = h * 0.36f
        label.letterSpacing = 0.06f
    }

    override fun onDraw(canvas: Canvas) {
        val r = min(body.height(), body.width()) * 0.42f
        val scale = if (held && !busy) 0.96f else 1f
        canvas.save()
        canvas.scale(scale, scale, width / 2f, height / 2f)
        canvas.drawRoundRect(shade, r, r, drop)
        canvas.drawRoundRect(body, r, r, fill)
        canvas.drawRoundRect(body, r, r, rim)
        if (busy) {
            val cx = body.centerX()
            val cy = body.centerY()
            val rad = min(body.width(), body.height()) * 0.22f
            canvas.drawArc(cx - rad, cy - rad, cx + rad, cy + rad, spinAngle, 270f, false, spin)
            spinAngle = (spinAngle + 8f) % 360f
            postInvalidateOnAnimation()
        } else {
            val fm = label.fontMetrics
            val ty = body.centerY() - (fm.ascent + fm.descent) / 2f
            label.setShadowLayer(3f, 0f, 1.5f, 0xCC1A0500.toInt())
            canvas.drawText(caption, body.centerX(), ty, label)
        }
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (busy) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                held = true
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                if (held) {
                    held = false
                    invalidate()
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
}
