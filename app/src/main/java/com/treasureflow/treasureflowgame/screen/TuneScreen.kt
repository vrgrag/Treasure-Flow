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
import com.treasureflow.treasureflowgame.core.Chime
import com.treasureflow.treasureflowgame.core.Meadow
import com.treasureflow.treasureflowgame.core.Vault
import com.treasureflow.treasureflowgame.look.Caption
import com.treasureflow.treasureflowgame.look.DotButton
import com.treasureflow.treasureflowgame.look.HUG
import com.treasureflow.treasureflowgame.look.Hue
import com.treasureflow.treasureflowgame.look.PillButton
import com.treasureflow.treasureflowgame.look.SPAN
import com.treasureflow.treasureflowgame.look.Scenery
import com.treasureflow.treasureflowgame.look.ToggleChip
import com.treasureflow.treasureflowgame.look.column
import com.treasureflow.treasureflowgame.look.lineParams
import com.treasureflow.treasureflowgame.look.plate
import com.treasureflow.treasureflowgame.look.pxi
import com.treasureflow.treasureflowgame.look.row
import com.treasureflow.treasureflowgame.look.stackParams

/** Options plus the two legal pages. */
class TuneScreen : AppCompatActivity() {

    private lateinit var sheet: FrameLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        Vault.bind(applicationContext)
        Chime.open(applicationContext)

        val root = FrameLayout(this)
        root.addView(
            Scenery(this, Meadow.at(Vault.favouriteZone).scene, 0x99000000.toInt()),
            FrameLayout.LayoutParams(SPAN, SPAN)
        )

        val body = column(this) { setPadding(pxi(18f), pxi(22f), pxi(18f), pxi(22f)) }

        val back = DotButton(this, "\u2039")
        back.whenTapped { finish() }
        val header = row(this) {
            gravity = Gravity.CENTER_VERTICAL
            addView(back, LinearLayout.LayoutParams(pxi(46f), pxi(46f)))
            addView(
                Caption(this@TuneScreen, getString(R.string.settings), 22f, Hue.gold),
                LinearLayout.LayoutParams(0, pxi(46f), 1f)
            )
            addView(View(this@TuneScreen), LinearLayout.LayoutParams(pxi(46f), pxi(46f)))
        }
        body.addView(header, lineParams(SPAN, HUG))

        val card = column(this) {
            background = plate(this@TuneScreen)
            setPadding(pxi(18f), pxi(16f), pxi(18f), pxi(18f))
        }

        card.addView(switchRow(getString(R.string.sound_effects), Vault.effectsOn) {
            Vault.effectsOn = it
            Vault.keepPreferences()
        }, lineParams(SPAN, HUG))

        card.addView(switchRow(getString(R.string.vibration), Vault.rumbleOn) {
            Vault.rumbleOn = it
            Vault.keepPreferences()
            if (it) Chime.buzz(30)
        }, lineParams(SPAN, HUG, top = pxi(6f)))

        card.addView(infoRow(getString(R.string.language), getString(R.string.english)), lineParams(SPAN, HUG, top = pxi(6f)))
        card.addView(infoRow(getString(R.string.version), "1.0.0"), lineParams(SPAN, HUG, top = pxi(2f)))

        val privacy = PillButton(this, getString(R.string.privacy_policy), Hue.teal, 16f)
        privacy.whenTapped { PageScreen.show(this, getString(R.string.privacy_policy), PageScreen.PRIVACY) }
        card.addView(privacy, lineParams(SPAN, pxi(58f), top = pxi(14f)))

        val support = PillButton(this, getString(R.string.support), Hue.leaf, 16f)
        support.whenTapped { PageScreen.show(this, getString(R.string.support), PageScreen.SUPPORT) }
        card.addView(support, lineParams(SPAN, pxi(58f), top = pxi(10f)))

        val reset = PillButton(this, getString(R.string.reset_progress), Hue.rose, 16f)
        reset.whenTapped { askReset() }
        card.addView(reset, lineParams(SPAN, pxi(58f), top = pxi(10f)))

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(card)
        }
        body.addView(scroll, lineParams(SPAN, 0, 1f, top = pxi(10f)))
        root.addView(body, stackParams(SPAN, SPAN, Gravity.TOP))

        sheet = FrameLayout(this).apply {
            setBackgroundColor(0xCC08210F.toInt())
            visibility = View.GONE
            isClickable = true
        }
        root.addView(sheet, FrameLayout.LayoutParams(SPAN, SPAN))

        setContentView(root)
    }

    private fun switchRow(title: String, state: Boolean, onChange: (Boolean) -> Unit): View {
        val chip = ToggleChip(this, state)
        chip.whenSwitched(onChange)
        return row(this) {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, pxi(8f), 0, pxi(8f))
            addView(
                Caption(this@TuneScreen, title, 16f, Hue.cream, Paint.Align.LEFT),
                LinearLayout.LayoutParams(0, pxi(36f), 1f)
            )
            addView(chip, LinearLayout.LayoutParams(pxi(66f), pxi(36f)))
        }
    }

    private fun infoRow(title: String, value: String): View = row(this) {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, pxi(8f), 0, pxi(8f))
        addView(
            Caption(this@TuneScreen, title, 16f, Hue.cream, Paint.Align.LEFT),
            LinearLayout.LayoutParams(0, pxi(26f), 1f)
        )
        addView(
            Caption(this@TuneScreen, value, 15f, Hue.gold, Paint.Align.RIGHT),
            LinearLayout.LayoutParams(HUG, pxi(26f))
        )
    }

    private fun askReset() {
        sheet.removeAllViews()
        val card = column(this) {
            background = plate(this@TuneScreen)
            setPadding(pxi(20f), pxi(20f), pxi(20f), pxi(20f))
            gravity = Gravity.CENTER_HORIZONTAL
        }
        card.addView(Caption(this, getString(R.string.confirm_reset), 18f, Hue.cream), lineParams(SPAN, HUG))

        val yes = PillButton(this, getString(R.string.yes), Hue.rose, 16f)
        yes.whenTapped {
            Vault.wipe()
            sheet.visibility = View.GONE
            finish()
        }
        card.addView(yes, lineParams(SPAN, pxi(56f), top = pxi(16f)))

        val no = PillButton(this, getString(R.string.no), Hue.leaf, 16f)
        no.whenTapped { sheet.visibility = View.GONE }
        card.addView(no, lineParams(SPAN, pxi(56f), top = pxi(10f)))

        sheet.addView(card, stackParams(pxi(290f), HUG, Gravity.CENTER))
        sheet.visibility = View.VISIBLE
    }

    @Deprecated("Back closes the confirm sheet first")
    override fun onBackPressed() {
        if (sheet.visibility == View.VISIBLE) {
            sheet.visibility = View.GONE
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }
}
