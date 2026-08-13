package com.treasureflow.treasureflowgame.drift.skin

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.treasureflow.treasureflowgame.R
import kotlin.math.roundToInt

/**
 * No-Wi-Fi. Retry sits near the bottom of the screen (nav-bar inset
 * only — no cutout padding).
 */
internal class DriftHushPane(
    context: Context,
    onRetry: () -> Unit,
) : FrameLayout(context) {

    private val art = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
    }
    private val retry = DriftGoldBar(context, "Retry")
    private var navBottom = 0

    var busy: Boolean
        get() = retry.busy
        set(value) {
            retry.busy = value
        }

    init {
        setBackgroundColor(Color.parseColor("#12301F"))
        addView(art, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        retry.onTap(onRetry)
        addView(
            retry,
            LayoutParams(LayoutParams.WRAP_CONTENT, dp(54), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL),
        )
        clipToPadding = false
        clipChildren = false
        fitsSystemWindows = false
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            if (width > 0 && height > 0) place(width, height)
            insets
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w == 0 || h == 0) return
        post { place(w, h) }
    }

    private fun place(w: Int, h: Int) {
        val land = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        art.setImageResource(if (land) R.drawable.drift_hush_h else R.drawable.drift_hush_v)
        val bw = (w * if (land) 0.30f else 0.55f).roundToInt()
        val bh = dp(54)
        val lp = retry.layoutParams as LayoutParams
        lp.width = bw
        lp.height = bh
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        lp.topMargin = 0
        lp.bottomMargin = navBottom + dp(if (land) 18 else 24)
        retry.layoutParams = lp
        retry.bringToFront()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()
}
