package com.treasureflow.treasureflowgame.screen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import com.treasureflow.treasureflowgame.R
import com.treasureflow.treasureflowgame.core.Atlas
import com.treasureflow.treasureflowgame.core.Chime
import com.treasureflow.treasureflowgame.core.Gifts
import com.treasureflow.treasureflowgame.core.Meadow
import com.treasureflow.treasureflowgame.core.Vault
import com.treasureflow.treasureflowgame.look.Caption
import com.treasureflow.treasureflowgame.look.HUG
import com.treasureflow.treasureflowgame.look.Hue
import com.treasureflow.treasureflowgame.look.PillButton
import com.treasureflow.treasureflowgame.look.SPAN
import com.treasureflow.treasureflowgame.look.Scenery
import com.treasureflow.treasureflowgame.look.alphaOf
import com.treasureflow.treasureflowgame.look.column
import com.treasureflow.treasureflowgame.look.compact
import com.treasureflow.treasureflowgame.look.crestBar
import com.treasureflow.treasureflowgame.look.letter
import com.treasureflow.treasureflowgame.look.lineParams
import com.treasureflow.treasureflowgame.look.plate
import com.treasureflow.treasureflowgame.look.px
import com.treasureflow.treasureflowgame.look.pxi
import com.treasureflow.treasureflowgame.look.row
import com.treasureflow.treasureflowgame.look.shade
import com.treasureflow.treasureflowgame.look.stackParams

/** Seven day login ladder. One reward per calendar day, no network involved. */
class GiftScreen : AppCompatActivity() {

    private lateinit var purseLine: Caption
    private lateinit var ladder: LinearLayout
    private lateinit var takeKey: PillButton
    private lateinit var statusLine: Caption

    private class GiftCell(context: Context, val day: Int, val reward: Int) : View(context) {

        var state: Int = 0 // 0 locked, 1 today, 2 taken
            set(value) {
                field = value
                invalidate()
            }

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val box = RectF()

        override fun onDraw(canvas: Canvas) {
            box.set(px(3f), px(3f), width - px(3f), height - px(3f))
            val radius = px(14f)

            paint.color = when (state) {
                1 -> shade(Hue.leaf, 0.9f)
                2 -> shade(Hue.night, 1.25f)
                else -> shade(Hue.night, 1.05f)
            }
            canvas.drawRoundRect(box, radius, radius, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = px(if (state == 1) 3.5f else 2f)
            paint.color = if (state == 1) Hue.gold else alphaOf(Hue.cream, 110)
            canvas.drawRoundRect(box, radius, radius, paint)
            paint.style = Paint.Style.FILL

            Atlas.sprite(context, R.drawable.art_coin)?.let { coin ->
                val size = box.height() * 0.42f
                val left = box.centerX() - size / 2f
                val top = box.top + box.height() * 0.16f
                paint.color = Color.WHITE
                paint.alpha = if (state == 2) 120 else 255
                canvas.drawBitmap(coin, null, RectF(left, top, left + size, top + size), paint)
                paint.alpha = 255
            }

            canvas.letter("D$day", box.centerX(), box.top + px(13f), px(10f), Hue.cream, Hue.ink, px(3f))
            canvas.letter(
                if (state == 2) "OK" else "+$reward",
                box.centerX(), box.bottom - px(9f), px(11f),
                if (state == 2) Hue.teal else Hue.gold, Hue.ink, px(3.5f)
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        Vault.bind(applicationContext)
        Vault.rollOver()
        Chime.open(applicationContext)

        val root = FrameLayout(this)
        root.addView(
            Scenery(this, Meadow.at(Vault.favouriteZone).scene, 0x99000000.toInt()),
            FrameLayout.LayoutParams(SPAN, SPAN)
        )

        val body = column(this) { setPadding(pxi(18f), pxi(22f), pxi(18f), pxi(22f)) }
        body.addView(crestBar(this, getString(R.string.daily_gift)) { finish() }, lineParams(SPAN, HUG))

        purseLine = Caption(this, "", 16f, Hue.gold)
        body.addView(purseLine, lineParams(SPAN, HUG, top = pxi(4f)))

        val card = column(this) {
            background = plate(this@GiftScreen)
            setPadding(pxi(14f), pxi(14f), pxi(14f), pxi(16f))
        }

        ladder = column(this)
        card.addView(ladder, lineParams(SPAN, HUG))

        statusLine = Caption(this, "", 14f, Hue.cream)
        card.addView(statusLine, lineParams(SPAN, HUG, top = pxi(10f)))

        takeKey = PillButton(this, getString(R.string.claim), Hue.leaf, 18f)
        takeKey.whenTapped { take() }
        card.addView(takeKey, lineParams(SPAN, pxi(58f), top = pxi(10f)))

        body.addView(card, lineParams(SPAN, HUG, top = pxi(12f)))
        root.addView(body, stackParams(SPAN, SPAN, Gravity.TOP))
        setContentView(root)
        rebuild()
    }

    private fun rebuild() {
        purseLine.text = "${compact(Vault.purse)} coins"
        ladder.removeAllViews()

        val rewards = Gifts.ladderCopy()
        val waiting = Vault.giftWaiting
        val nextDay = if (waiting) {
            if (Vault.giftTakenOn == Vault.today() - 1) (Vault.giftDay % Gifts.LENGTH) + 1 else 1
        } else {
            Vault.giftDay
        }

        var line = row(this)
        rewards.forEachIndexed { index, reward ->
            val day = index + 1
            val cell = GiftCell(this, day, reward)
            cell.state = when {
                !waiting && day == Vault.giftDay -> 2
                day < nextDay -> 2
                day == nextDay && waiting -> 1
                else -> 0
            }
            line.addView(cell, LinearLayout.LayoutParams(0, pxi(86f), 1f))
            if (line.childCount == 4 || index == rewards.lastIndex) {
                ladder.addView(line, lineParams(SPAN, HUG, top = pxi(6f)))
                line = row(this)
            }
        }

        if (waiting) {
            statusLine.text = getString(R.string.today_reward, Gifts.rewardOf(nextDay))
            takeKey.caption = getString(R.string.claim)
            takeKey.dimmed = false
        } else {
            statusLine.text = getString(R.string.come_back)
            takeKey.caption = getString(R.string.claimed)
            takeKey.dimmed = true
        }
    }

    private fun take() {
        val reward = Vault.takeGift()
        if (reward > 0) {
            Chime.play(Chime.Clip.CHEST)
            rebuild()
        }
    }
}
