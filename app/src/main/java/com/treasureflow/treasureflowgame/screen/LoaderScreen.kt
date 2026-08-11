package com.treasureflow.treasureflowgame.screen

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import com.treasureflow.treasureflowgame.R
import com.treasureflow.treasureflowgame.core.Atlas
import com.treasureflow.treasureflowgame.core.Chime
import com.treasureflow.treasureflowgame.core.Vault
import com.treasureflow.treasureflowgame.look.Hue
import com.treasureflow.treasureflowgame.look.SPAN
import com.treasureflow.treasureflowgame.look.SapBar
import com.treasureflow.treasureflowgame.look.column
import com.treasureflow.treasureflowgame.look.letter
import com.treasureflow.treasureflowgame.look.lineParams
import com.treasureflow.treasureflowgame.look.px
import com.treasureflow.treasureflowgame.look.pxi
import com.treasureflow.treasureflowgame.look.stackParams
import kotlin.math.max
import kotlin.math.min

/**
 * Warm-up screen. The bar is driven by the work that actually happens: decoding
 * artwork, loading effects and reading the save file. It can never finish early.
 */
class LoaderScreen : AppCompatActivity() {

    private lateinit var bar: SapBar
    private val ticker = Handler(Looper.getMainLooper())

    @Volatile private var done = 0
    @Volatile private var total = 1
    @Volatile private var warmed = false
    private var openedAt = 0L
    private var handedOver = false

    /** Picks the portrait or landscape artwork for the current device rotation. */
    private class BootArt(context: android.content.Context) : View(context) {
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        private val box = RectF()

        override fun onDraw(canvas: Canvas) {
            val wide = width > height
            val art = if (wide) R.drawable.boot_landscape else R.drawable.boot_portrait
            val bitmap = Atlas.sprite(context, art)
            if (bitmap == null) {
                canvas.drawColor(Hue.night)
                return
            }
            val factor = max(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
            val w = bitmap.width * factor
            val h = bitmap.height * factor
            box.set((width - w) / 2f, (height - h) / 2f, (width + w) / 2f, (height + h) / 2f)
            canvas.drawBitmap(bitmap, null, box, paint)
        }
    }

    /** "Loading" with dots that cycle while the work runs. */
    private class BootWord(context: android.content.Context) : View(context) {
        private var dots = 0
        private var swappedAt = 0L

        override fun onMeasure(widthSpec: Int, heightSpec: Int) {
            setMeasuredDimension(
                resolveSize(context.pxi(240f), widthSpec),
                resolveSize(context.pxi(36f), heightSpec)
            )
        }

        override fun onDraw(canvas: Canvas) {
            val now = SystemClock.uptimeMillis()
            if (now - swappedAt > 360L) {
                swappedAt = now
                dots = (dots + 1) % 4
            }
            val size = px(22f)
            canvas.letter(
                context.getString(R.string.loading) + ".".repeat(dots),
                width / 2f, height / 2f + size * 0.36f, size, Hue.cream, Hue.ink, px(6f), Paint.Align.CENTER
            )
            postInvalidateOnAnimation()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )

        val root = FrameLayout(this)
        root.setBackgroundColor(Hue.night)
        root.addView(BootArt(this), FrameLayout.LayoutParams(SPAN, SPAN))

        bar = SapBar(this, Hue.gold, Hue.amber, withPercent = true)

        val footer = column(this) {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(pxi(30f), 0, pxi(30f), pxi(44f))
            addView(BootWord(this@LoaderScreen), lineParams(SPAN, pxi(36f)))
            addView(bar, lineParams(SPAN, pxi(26f), top = pxi(10f)))
        }
        root.addView(footer, stackParams(SPAN, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        setContentView(root)

        openedAt = SystemClock.uptimeMillis()
        warmUp()
        ticker.post(pump)
    }

    private fun warmUp() {
        val art = Atlas.runtimeSet() + listOf(R.drawable.boot_portrait, R.drawable.boot_landscape)
        val clips = Chime.Clip.entries
        total = art.size + clips.size + 2
        Thread({
            Vault.bind(applicationContext)
            done++
            Chime.open(applicationContext)
            clips.forEach {
                Chime.preload(it)
                done++
            }
            art.forEach {
                Atlas.warm(applicationContext, it)
                done++
            }
            done++
            warmed = true
        }, "treasure-warmup").apply { priority = Thread.MAX_PRIORITY }.start()
    }

    private val pump = object : Runnable {
        override fun run() {
            val real = done.toFloat() / total.toFloat()
            val paced = (SystemClock.uptimeMillis() - openedAt) / MIN_SHOW_MS
            bar.level = min(min(real, paced), 1f)
            if (warmed && bar.level >= 0.999f && !handedOver) {
                handedOver = true
                startActivity(Intent(this@LoaderScreen, LobbyScreen::class.java))
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                finish()
                return
            }
            ticker.postDelayed(this, 16L)
        }
    }

    override fun onDestroy() {
        ticker.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    @Deprecated("The warm-up must not be cancelled")
    override fun onBackPressed() {
        // intentionally ignored
    }

    private companion object {
        const val MIN_SHOW_MS = 2100f
    }
}
