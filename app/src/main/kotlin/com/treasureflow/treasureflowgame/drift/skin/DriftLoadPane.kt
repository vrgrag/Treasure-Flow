package com.treasureflow.treasureflowgame.drift.skin

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import com.treasureflow.treasureflowgame.R
import kotlin.math.roundToInt

/** Router loading surface: artwork + cycling caption + progress bar. */
internal class DriftLoadPane(context: Context) : FrameLayout(context) {

    private val art = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        setImageResource(coverArt())
    }
    private val caption = TextView(context).apply {
        setTextColor(0xEBFFFFFF.toInt())
        textSize = 22f
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        gravity = Gravity.CENTER
        paintFlags = paintFlags or Paint.FAKE_BOLD_TEXT_FLAG
        setShadowLayer(6f, 0f, 2f, 0xB3000000.toInt())
    }
    private val track = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 1000
        progress = 50
        isIndeterminate = false
    }

    private var dotsAt = 0L
    private var dots = 0

    private val ticker = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            if (now - dotsAt > 300L) {
                dotsAt = now
                dots = (dots + 1) % 4
                caption.text = "Loading" + ".".repeat(dots)
            }
            postDelayed(this, 80L)
        }
    }

    init {
        setBackgroundColor(Color.parseColor("#12301F"))
        addView(art, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(caption, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        addView(track, LayoutParams(LayoutParams.MATCH_PARENT, dp(18), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        post(ticker)
    }

    fun setProgress(value: Float) {
        track.progress = (value.coerceIn(0f, 1f) * 1000).roundToInt()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        art.setImageResource(coverArt())
        val land = w > h
        val capLp = caption.layoutParams as LayoutParams
        capLp.bottomMargin = (h * if (land) 0.20f else 0.22f).roundToInt()
        caption.layoutParams = capLp
        val barLp = track.layoutParams as LayoutParams
        barLp.width = if (land) (w * 0.60f).roundToInt() else w - dp(64)
        barLp.bottomMargin = (h * if (land) 0.10f else 0.14f).roundToInt()
        track.layoutParams = barLp
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    private fun coverArt(): Int =
        if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            R.drawable.drift_warm_h
        } else {
            R.drawable.drift_warm_v
        }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()
}
