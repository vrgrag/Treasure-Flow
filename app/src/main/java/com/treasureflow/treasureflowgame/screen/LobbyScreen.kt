package com.treasureflow.treasureflowgame.screen

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import com.treasureflow.treasureflowgame.R
import com.treasureflow.treasureflowgame.core.Atlas
import com.treasureflow.treasureflowgame.core.Chime
import com.treasureflow.treasureflowgame.core.Meadow
import com.treasureflow.treasureflowgame.core.Vault
import com.treasureflow.treasureflowgame.look.Caption
import com.treasureflow.treasureflowgame.look.DotButton
import com.treasureflow.treasureflowgame.look.Emblem
import com.treasureflow.treasureflowgame.look.HUG
import com.treasureflow.treasureflowgame.look.Hue
import com.treasureflow.treasureflowgame.look.PillButton
import com.treasureflow.treasureflowgame.look.SPAN
import com.treasureflow.treasureflowgame.look.Scenery
import com.treasureflow.treasureflowgame.look.alphaOf
import com.treasureflow.treasureflowgame.look.column
import com.treasureflow.treasureflowgame.look.compact
import com.treasureflow.treasureflowgame.look.letter
import com.treasureflow.treasureflowgame.look.lineParams
import com.treasureflow.treasureflowgame.look.px
import com.treasureflow.treasureflowgame.look.pxi
import com.treasureflow.treasureflowgame.look.row
import com.treasureflow.treasureflowgame.look.shade
import com.treasureflow.treasureflowgame.look.stackParams
import kotlin.math.max

/** Home screen: brand, coin purse, land picker and the play button. */
class LobbyScreen : AppCompatActivity() {

    private lateinit var backdrop: Scenery
    private lateinit var purseLine: Caption
    private lateinit var bestLine: Caption
    private lateinit var hintLine: Caption
    private val tiles = ArrayList<LandTile>()
    private var picked = 0

    /** Land thumbnail with its name and unlock state. */
    private inner class LandTile(context: Context, val land: Meadow) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val box = RectF()
        var chosen = false
            set(value) {
                field = value
                invalidate()
            }

        init {
            isClickable = true
        }

        override fun onMeasure(widthSpec: Int, heightSpec: Int) {
            setMeasuredDimension(
                resolveSize(context.pxi(126f), widthSpec),
                resolveSize(context.pxi(158f), heightSpec)
            )
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_UP) {
                Chime.play(Chime.Clip.TAP)
                choose(land)
            }
            return true
        }

        override fun onDraw(canvas: Canvas) {
            val radius = px(18f)
            box.set(px(4f), px(4f), width - px(4f), height - px(4f))

            paint.color = shade(Hue.night, 1.1f)
            canvas.drawRoundRect(box, radius, radius, paint)

            Atlas.sprite(context, land.scene)?.let { art ->
                canvas.save()
                val clip = android.graphics.Path()
                clip.addRoundRect(box, radius, radius, android.graphics.Path.Direction.CW)
                canvas.clipPath(clip)
                val factor = max(box.width() / art.width, box.height() / art.height)
                val w = art.width * factor
                val h = art.height * factor
                canvas.drawBitmap(
                    art, null,
                    RectF(box.centerX() - w / 2f, box.centerY() - h / 2f, box.centerX() + w / 2f, box.centerY() + h / 2f),
                    paint
                )
                canvas.restore()
            }

            paint.color = Color.argb(if (land.open) 90 else 190, 8, 26, 17)
            canvas.drawRoundRect(box, radius, radius, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = px(if (chosen) 4f else 2.5f)
            paint.color = if (chosen) Hue.gold else alphaOf(Hue.cream, 130)
            canvas.drawRoundRect(box, radius, radius, paint)
            paint.style = Paint.Style.FILL

            val title = context.getString(land.title)
            val size = px(13f)
            canvas.letter(title, box.centerX(), box.bottom - px(16f), size, Hue.cream, Hue.ink, px(4f))

            if (!land.open) {
                val lockSize = px(15f)
                canvas.letter("LOCKED", box.centerX(), box.centerY() - px(6f), lockSize, Hue.gold, Hue.ink, px(4.5f))
                canvas.letter(
                    "${compact(land.toll)} coins", box.centerX(), box.centerY() + px(14f), px(12f),
                    Hue.cream, Hue.ink, px(4f)
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        Vault.bind(applicationContext)
        Chime.open(applicationContext)
        picked = Vault.favouriteZone.coerceIn(0, Meadow.entries.size - 1)
        if (!Meadow.at(picked).open) picked = 0

        val root = FrameLayout(this)
        backdrop = Scenery(this, Meadow.at(picked).scene, 0x80000000.toInt())
        root.addView(backdrop, FrameLayout.LayoutParams(SPAN, SPAN))

        val body = column(this) {
            setPadding(pxi(18f), pxi(24f), pxi(18f), pxi(26f))
        }

        purseLine = Caption(this, "", 17f, Hue.gold, Paint.Align.LEFT)
        val gear = DotButton(this, "\u2699")
        gear.whenTapped { startActivity(Intent(this@LobbyScreen, TuneScreen::class.java)) }

        val topBar = row(this) {
            gravity = Gravity.CENTER_VERTICAL
            addView(purseLine, LinearLayout.LayoutParams(0, pxi(34f), 1f))
            addView(gear, LinearLayout.LayoutParams(pxi(46f), pxi(46f)))
        }
        body.addView(topBar, lineParams(SPAN, HUG))

        body.addView(Emblem(this, R.drawable.brand_logo), lineParams(SPAN, 0, 1f, top = pxi(6f)))

        bestLine = Caption(this, "", 16f, Hue.cream)
        body.addView(bestLine, lineParams(SPAN, HUG))

        body.addView(
            Caption(this, getString(R.string.select_land), 15f, Hue.gold),
            lineParams(SPAN, HUG, top = pxi(12f))
        )

        val strip = row(this) { setPadding(pxi(2f), pxi(6f), pxi(2f), pxi(6f)) }
        Meadow.entries.forEach { land ->
            val tile = LandTile(this, land)
            tiles.add(tile)
            strip.addView(tile, LinearLayout.LayoutParams(pxi(126f), pxi(158f)).apply { marginEnd = pxi(10f) })
        }
        val scroller = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(strip)
        }
        body.addView(scroller, lineParams(SPAN, HUG))

        hintLine = Caption(this, "", 14f, Hue.cream)
        body.addView(hintLine, lineParams(SPAN, HUG, top = pxi(6f)))

        val play = PillButton(this, getString(R.string.play), Hue.leaf, 22f)
        play.whenTapped { launchRun() }
        body.addView(play, lineParams(SPAN, pxi(66f), top = pxi(10f)))

        val daily = PillButton(this, getString(R.string.daily_gift), Hue.gold, 13f)
        daily.whenTapped { startActivity(Intent(this@LobbyScreen, GiftScreen::class.java)) }
        val quests = PillButton(this, getString(R.string.missions), Hue.teal, 13f)
        quests.whenTapped { startActivity(Intent(this@LobbyScreen, QuestScreen::class.java)) }
        val ranks = PillButton(this, getString(R.string.ranking), Hue.berry, 13f)
        ranks.whenTapped { startActivity(Intent(this@LobbyScreen, RankScreen::class.java)) }

        val shortcuts = row(this) {
            addView(daily, LinearLayout.LayoutParams(0, pxi(54f), 1f).apply { marginEnd = pxi(8f) })
            addView(quests, LinearLayout.LayoutParams(0, pxi(54f), 1f).apply { marginEnd = pxi(8f) })
            addView(ranks, LinearLayout.LayoutParams(0, pxi(54f), 1f))
        }
        body.addView(shortcuts, lineParams(SPAN, HUG, top = pxi(10f)))

        root.addView(body, stackParams(SPAN, SPAN, Gravity.TOP))
        setContentView(root)
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun choose(land: Meadow) {
        if (!land.open) {
            hintLine.text = getString(R.string.locked_at, compact(land.toll))
            Chime.play(Chime.Clip.CLOSE, 0.7f)
            return
        }
        picked = Meadow.entries.indexOf(land)
        Vault.favouriteZone = picked
        Vault.keepPreferences()
        backdrop.show(land.scene)
        hintLine.text = ""
        refresh()
    }

    private fun refresh() {
        purseLine.text = "${compact(Vault.purse)} coins"
        bestLine.text = "${getString(R.string.best)}  ${compact(Vault.topScore)}"
        tiles.forEach { it.chosen = it.land == Meadow.at(picked) }
    }

    private fun launchRun() {
        startActivity(Intent(this, RunScreen::class.java).putExtra(RunScreen.LAND, picked))
    }
}
