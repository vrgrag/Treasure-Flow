package com.treasureflow.treasureflowgame.screen

import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import com.treasureflow.treasureflowgame.R
import com.treasureflow.treasureflowgame.core.Meadow
import com.treasureflow.treasureflowgame.core.Vault
import com.treasureflow.treasureflowgame.look.Caption
import com.treasureflow.treasureflowgame.look.HUG
import com.treasureflow.treasureflowgame.look.Hue
import com.treasureflow.treasureflowgame.look.SPAN
import com.treasureflow.treasureflowgame.look.Scenery
import com.treasureflow.treasureflowgame.look.column
import com.treasureflow.treasureflowgame.look.compact
import com.treasureflow.treasureflowgame.look.crestBar
import com.treasureflow.treasureflowgame.look.lineParams
import com.treasureflow.treasureflowgame.look.plate
import com.treasureflow.treasureflowgame.look.pxi
import com.treasureflow.treasureflowgame.look.row
import com.treasureflow.treasureflowgame.look.stackParams

/** Local ranking board: the ten best runs stored on the device. */
class RankScreen : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        Vault.bind(applicationContext)

        val root = FrameLayout(this)
        root.addView(
            Scenery(this, Meadow.at(Vault.favouriteZone).scene, 0x99000000.toInt()),
            FrameLayout.LayoutParams(SPAN, SPAN)
        )

        val body = column(this) { setPadding(pxi(18f), pxi(22f), pxi(18f), pxi(22f)) }
        body.addView(crestBar(this, getString(R.string.ranking)) { finish() }, lineParams(SPAN, HUG))

        val card = column(this) {
            background = plate(this@RankScreen)
            setPadding(pxi(16f), pxi(14f), pxi(16f), pxi(16f))
        }

        card.addView(summary(getString(R.string.best), compact(Vault.topScore)), lineParams(SPAN, HUG))
        card.addView(summary(getString(R.string.streak), Vault.topStreak.toString()), lineParams(SPAN, HUG, top = pxi(2f)))
        card.addView(summary("Runs", Vault.runsPlayed.toString()), lineParams(SPAN, HUG, top = pxi(2f)))

        if (Vault.board.isEmpty()) {
            card.addView(
                Caption(this, getString(R.string.no_runs_yet), 14f, Hue.cream),
                lineParams(SPAN, HUG, top = pxi(18f))
            )
        } else {
            Vault.board.forEachIndexed { index, feat ->
                card.addView(rankRow(index + 1, feat.score, getString(Meadow.at(feat.land).title), feat.bells),
                    lineParams(SPAN, HUG, top = pxi(if (index == 0) 16f else 6f)))
            }
        }

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(card)
        }
        body.addView(scroll, lineParams(SPAN, 0, 1f, top = pxi(10f)))
        root.addView(body, stackParams(SPAN, SPAN, Gravity.TOP))
        setContentView(root)
    }

    private fun summary(title: String, value: String): View = row(this) {
        gravity = Gravity.CENTER_VERTICAL
        addView(
            Caption(this@RankScreen, title, 15f, Hue.cream, Paint.Align.LEFT),
            LinearLayout.LayoutParams(0, pxi(24f), 1f)
        )
        addView(
            Caption(this@RankScreen, value, 16f, Hue.gold, Paint.Align.RIGHT),
            LinearLayout.LayoutParams(HUG, pxi(24f))
        )
    }

    private fun rankRow(place: Int, score: Int, land: String, bells: Int): View = row(this) {
        gravity = Gravity.CENTER_VERTICAL
        val tint = when (place) {
            1 -> Hue.gold
            2 -> Hue.teal
            3 -> Hue.amber
            else -> Hue.cream
        }
        addView(
            Caption(this@RankScreen, "$place", 18f, tint, Paint.Align.LEFT),
            LinearLayout.LayoutParams(pxi(30f), pxi(30f))
        )
        addView(
            column(this@RankScreen) {
                addView(
                    Caption(this@RankScreen, compact(score), 17f, Hue.cream, Paint.Align.LEFT),
                    lineParams(SPAN, pxi(22f))
                )
                addView(
                    Caption(this@RankScreen, "$land  ·  $bells/7", 12f, Hue.gold, Paint.Align.LEFT),
                    lineParams(SPAN, pxi(18f))
                )
            },
            LinearLayout.LayoutParams(0, HUG, 1f)
        )
    }
}
