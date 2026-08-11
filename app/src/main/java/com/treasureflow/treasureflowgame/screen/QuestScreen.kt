package com.treasureflow.treasureflowgame.screen

import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import com.treasureflow.treasureflowgame.R
import com.treasureflow.treasureflowgame.core.Chime
import com.treasureflow.treasureflowgame.core.Meadow
import com.treasureflow.treasureflowgame.core.Quest
import com.treasureflow.treasureflowgame.core.Quests
import com.treasureflow.treasureflowgame.core.Vault
import com.treasureflow.treasureflowgame.look.Caption
import com.treasureflow.treasureflowgame.look.HUG
import com.treasureflow.treasureflowgame.look.Hue
import com.treasureflow.treasureflowgame.look.PillButton
import com.treasureflow.treasureflowgame.look.SPAN
import com.treasureflow.treasureflowgame.look.SapBar
import com.treasureflow.treasureflowgame.look.Scenery
import com.treasureflow.treasureflowgame.look.column
import com.treasureflow.treasureflowgame.look.compact
import com.treasureflow.treasureflowgame.look.crestBar
import com.treasureflow.treasureflowgame.look.lineParams
import com.treasureflow.treasureflowgame.look.plate
import com.treasureflow.treasureflowgame.look.pxi
import com.treasureflow.treasureflowgame.look.row
import com.treasureflow.treasureflowgame.look.stackParams

/** Three chores that refresh with the calendar day. */
class QuestScreen : AppCompatActivity() {

    private lateinit var purseLine: Caption
    private lateinit var list: LinearLayout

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
        body.addView(crestBar(this, getString(R.string.missions)) { finish() }, lineParams(SPAN, HUG))

        purseLine = Caption(this, "", 16f, Hue.gold)
        body.addView(purseLine, lineParams(SPAN, HUG, top = pxi(4f)))
        body.addView(
            Caption(this, getString(R.string.quests_reset), 13f, Hue.cream),
            lineParams(SPAN, HUG, top = pxi(2f))
        )

        list = column(this)
        body.addView(list, lineParams(SPAN, HUG, top = pxi(12f)))

        root.addView(body, stackParams(SPAN, SPAN, Gravity.TOP))
        setContentView(root)
        rebuild()
    }

    private fun rebuild() {
        purseLine.text = "${compact(Vault.purse)} coins"
        list.removeAllViews()
        Quests.today().forEachIndexed { index, quest ->
            list.addView(questCard(index, quest), lineParams(SPAN, HUG, top = pxi(10f)))
        }
    }

    private fun questCard(index: Int, quest: Quest): View {
        val card = column(this) {
            background = plate(this@QuestScreen)
            setPadding(pxi(16f), pxi(14f), pxi(16f), pxi(14f))
        }

        card.addView(
            Caption(this, getString(quest.chore.label, quest.goal), 15f, Hue.cream, Paint.Align.LEFT),
            lineParams(SPAN, pxi(24f))
        )

        val bar = SapBar(this, Hue.gold, Hue.amber)
        bar.level = quest.share
        card.addView(bar, lineParams(SPAN, pxi(18f), top = pxi(8f)))

        val claimed = Vault.questClaimed(index)
        val footer = row(this) {
            gravity = Gravity.CENTER_VERTICAL
        }
        footer.addView(
            Caption(
                this, "${quest.done.coerceAtMost(quest.goal)} / ${quest.goal}   +${quest.reward}",
                13f, Hue.gold, Paint.Align.LEFT
            ),
            LinearLayout.LayoutParams(0, pxi(34f), 1f)
        )

        val claim = PillButton(
            this,
            if (claimed) getString(R.string.claimed) else getString(R.string.claim),
            if (claimed || !quest.complete) Hue.nightSoft else Hue.leaf,
            14f
        )
        claim.dimmed = claimed || !quest.complete
        claim.whenTapped {
            if (!claimed && quest.complete) {
                Vault.addCoins(quest.reward)
                Vault.markQuestClaimed(index)
                Chime.play(Chime.Clip.REWARD)
                rebuild()
            }
        }
        footer.addView(claim, LinearLayout.LayoutParams(pxi(116f), pxi(46f)))

        card.addView(footer, lineParams(SPAN, HUG, top = pxi(6f)))
        return card
    }
}
