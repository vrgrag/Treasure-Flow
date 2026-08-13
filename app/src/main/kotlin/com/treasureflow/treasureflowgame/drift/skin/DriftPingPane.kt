package com.treasureflow.treasureflowgame.drift.skin

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.treasureflow.treasureflowgame.R
import kotlin.math.roundToInt

/**
 * Push opt-in. Buttons sit near the bottom of the screen (nav-bar
 * inset only — no cutout / status padding, so they stay centred in
 * landscape).
 */
internal class DriftPingPane(
    context: Context,
    onAccept: () -> Unit,
    onSkip: () -> Unit,
) : FrameLayout(context) {

    private val art = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
    }
    private val accept = DriftGoldBar(context, "Accept")
    private val skip = DriftGoldBar(context, "Skip", muted = true)
    private val stack = LinearLayout(context).apply {
        gravity = Gravity.CENTER_HORIZONTAL
        elevation = 12f
    }
    private var navBottom = 0

    init {
        setBackgroundColor(Color.parseColor("#12301F"))
        addView(art, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        accept.onTap(onAccept)
        skip.onTap(onSkip)
        addView(
            stack,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL),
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
        art.setImageResource(if (land) R.drawable.drift_ping_h else R.drawable.drift_ping_v)
        val lift = navBottom + dp(if (land) 18 else 24)

        stack.removeAllViews()
        if (land) {
            stack.orientation = LinearLayout.HORIZONTAL
            val bw = (w * 0.26f).roundToInt()
            val bh = dp(52)
            val gap = dp(18)
            stack.addView(accept, LinearLayout.LayoutParams(bw, bh).apply { marginEnd = gap / 2 })
            stack.addView(skip, LinearLayout.LayoutParams(bw, bh).apply { marginStart = gap / 2 })
        } else {
            stack.orientation = LinearLayout.VERTICAL
            val bw = (w * 0.70f).roundToInt()
            val ah = dp(56)
            val sh = dp(50)
            val gap = dp(12)
            stack.addView(accept, LinearLayout.LayoutParams(bw, ah).apply { bottomMargin = gap })
            stack.addView(skip, LinearLayout.LayoutParams(bw, sh))
        }
        val lp = stack.layoutParams as LayoutParams
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        lp.topMargin = 0
        lp.bottomMargin = lift
        stack.layoutParams = lp
        stack.bringToFront()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()
}
