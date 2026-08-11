package com.treasureflow.treasureflowgame.screen

import android.content.Intent
import android.graphics.Color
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
import com.treasureflow.treasureflowgame.core.Vault
import com.treasureflow.treasureflowgame.flow.Ending
import com.treasureflow.treasureflowgame.flow.FlowBoard
import com.treasureflow.treasureflowgame.flow.RunSim
import com.treasureflow.treasureflowgame.look.Caption
import com.treasureflow.treasureflowgame.look.DotButton
import com.treasureflow.treasureflowgame.look.HUG
import com.treasureflow.treasureflowgame.look.Hue
import com.treasureflow.treasureflowgame.look.PillButton
import com.treasureflow.treasureflowgame.look.SPAN
import com.treasureflow.treasureflowgame.look.Scenery
import com.treasureflow.treasureflowgame.look.column
import com.treasureflow.treasureflowgame.look.compact
import com.treasureflow.treasureflowgame.look.lineParams
import com.treasureflow.treasureflowgame.look.plate
import com.treasureflow.treasureflowgame.look.pxi
import com.treasureflow.treasureflowgame.look.row
import com.treasureflow.treasureflowgame.look.stackParams

/** The run itself. Pause and the result card live here as overlays. */
class RunScreen : AppCompatActivity() {

    companion object {
        const val LAND = "land"
    }

    private lateinit var land: Meadow
    private lateinit var sim: RunSim
    private lateinit var board: FlowBoard
    private lateinit var veil: FrameLayout
    private var banked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Vault.bind(applicationContext)
        Chime.open(applicationContext)

        land = Meadow.at(intent.getIntExtra(LAND, Vault.favouriteZone))
        sim = RunSim(land, System.nanoTime())

        val root = FrameLayout(this)
        root.addView(Scenery(this, land.scene, 0x4D000000), FrameLayout.LayoutParams(SPAN, SPAN))

        board = FlowBoard(this, sim)
        board.onFinish = { ending -> showCard(ending) }
        root.addView(board, FrameLayout.LayoutParams(SPAN, SPAN))

        val pauseKey = DotButton(this, "II")
        pauseKey.whenTapped { openPause() }
        root.addView(
            pauseKey,
            stackParams(pxi(48f), pxi(48f), Gravity.BOTTOM or Gravity.END).apply {
                bottomMargin = pxi(22f)
                marginEnd = pxi(20f)
            }
        )

        veil = FrameLayout(this).apply {
            setBackgroundColor(0xCC08210F.toInt())
            visibility = View.GONE
            isClickable = true
        }
        root.addView(veil, FrameLayout.LayoutParams(SPAN, SPAN))

        setContentView(root)
    }

    // ---- pause -------------------------------------------------------------

    private fun openPause() {
        if (!sim.running || veil.visibility == View.VISIBLE) return
        Chime.play(Chime.Clip.OPEN)
        board.halted = true
        veil.removeAllViews()

        val card = column(this) {
            background = plate(this@RunScreen)
            setPadding(pxi(22f), pxi(22f), pxi(22f), pxi(22f))
            gravity = Gravity.CENTER_HORIZONTAL
        }
        card.addView(Caption(this, getString(R.string.paused), 26f, Hue.gold), lineParams(SPAN, HUG))
        card.addView(
            Caption(this, "${getString(R.string.score)}  ${compact(sim.score)}", 17f, Hue.cream),
            lineParams(SPAN, HUG, top = pxi(10f))
        )

        val resume = PillButton(this, getString(R.string.resume), Hue.leaf)
        resume.whenTapped { closePause() }
        card.addView(resume, lineParams(SPAN, pxi(62f), top = pxi(18f)))

        val again = PillButton(this, getString(R.string.run_again), Hue.teal, 17f)
        again.whenTapped { restart() }
        card.addView(again, lineParams(SPAN, pxi(58f), top = pxi(10f)))

        val home = PillButton(this, getString(R.string.home), Hue.berry, 17f)
        home.whenTapped { leave() }
        card.addView(home, lineParams(SPAN, pxi(58f), top = pxi(10f)))

        veil.addView(card, stackParams(pxi(300f), HUG, Gravity.CENTER))
        veil.visibility = View.VISIBLE
    }

    private fun closePause() {
        Chime.play(Chime.Clip.CLOSE)
        veil.visibility = View.GONE
        veil.removeAllViews()
        board.halted = false
    }

    // ---- result ------------------------------------------------------------

    private fun showCard(ending: Ending) {
        if (banked) return
        banked = true
        val landIndex = Meadow.entries.indexOf(land)
        val beforePurse = Vault.purse
        val best = Vault.record(
            score = sim.score,
            coins = sim.coins,
            streak = sim.peakStreak,
            zone = landIndex,
            bells = sim.bells,
            metres = sim.travelled.toInt(),
            pickups = sim.picked
        )
        val unlocked = Meadow.entries.firstOrNull { it.toll in (beforePurse + 1)..Vault.purse }

        if (ending == Ending.CHEST_REACHED) Chime.play(Chime.Clip.REWARD)
        unlocked?.let { Chime.play(Chime.Clip.UNLOCK) }

        board.halted = true
        veil.removeAllViews()

        val card = column(this) {
            background = plate(this@RunScreen)
            setPadding(pxi(22f), pxi(20f), pxi(22f), pxi(20f))
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val headline = if (ending == Ending.CHEST_REACHED) R.string.run_complete else R.string.run_failed
        card.addView(
            Caption(this, getString(headline), 22f, if (ending == Ending.CHEST_REACHED) Hue.gold else Hue.rose),
            lineParams(SPAN, HUG)
        )
        if (best) {
            card.addView(Caption(this, getString(R.string.new_best), 16f, Hue.teal), lineParams(SPAN, HUG, top = pxi(4f)))
        }

        card.addView(
            Caption(this, compact(sim.score), 40f, Hue.cream),
            lineParams(SPAN, HUG, top = pxi(8f))
        )

        card.addView(statLine(getString(R.string.bells), "${sim.bells}/${RunSim.BELL_TARGET}"), lineParams(SPAN, HUG, top = pxi(12f)))
        card.addView(statLine(getString(R.string.streak), sim.peakStreak.toString()), lineParams(SPAN, HUG, top = pxi(4f)))
        card.addView(statLine(getString(R.string.distance), "${sim.travelled.toInt()} m"), lineParams(SPAN, HUG, top = pxi(4f)))
        card.addView(statLine(getString(R.string.coins), "+${sim.coins}"), lineParams(SPAN, HUG, top = pxi(4f)))
        card.addView(statLine(getString(R.string.best), compact(Vault.topScore)), lineParams(SPAN, HUG, top = pxi(4f)))

        unlocked?.let {
            card.addView(
                Caption(this, "${getString(it.title)} unlocked!", 15f, Hue.gold),
                lineParams(SPAN, HUG, top = pxi(10f))
            )
        }

        val again = PillButton(this, getString(R.string.run_again), Hue.leaf)
        again.whenTapped { restart() }
        card.addView(again, lineParams(SPAN, pxi(62f), top = pxi(16f)))

        val home = PillButton(this, getString(R.string.home), Hue.berry, 17f)
        home.whenTapped { leave() }
        card.addView(home, lineParams(SPAN, pxi(58f), top = pxi(10f)))

        veil.addView(card, stackParams(pxi(310f), HUG, Gravity.CENTER))
        veil.visibility = View.VISIBLE
    }

    private fun statLine(title: String, value: String): View = row(this) {
        gravity = Gravity.CENTER_VERTICAL
        addView(
            Caption(this@RunScreen, title, 15f, Hue.cream, Paint.Align.LEFT),
            LinearLayout.LayoutParams(0, pxi(24f), 1f)
        )
        addView(
            Caption(this@RunScreen, value, 16f, Hue.gold, Paint.Align.RIGHT),
            LinearLayout.LayoutParams(HUG, pxi(24f))
        )
    }

    // ---- flow control ------------------------------------------------------

    private fun restart() {
        Chime.play(Chime.Clip.TAP)
        finish()
        overridePendingTransition(0, 0)
        startActivity(Intent(this, RunScreen::class.java).putExtra(LAND, Meadow.entries.indexOf(land)))
        overridePendingTransition(0, 0)
    }

    private fun leave() {
        Chime.play(Chime.Clip.CLOSE)
        finish()
    }

    override fun onPause() {
        super.onPause()
        board.pause()
        if (sim.running && veil.visibility != View.VISIBLE) openPause()
    }

    override fun onResume() {
        super.onResume()
        board.halted = veil.visibility == View.VISIBLE
        board.resume()
    }

    @Deprecated("Back opens the pause card instead of dropping the run")
    override fun onBackPressed() {
        when {
            !sim.running -> leave()
            veil.visibility == View.VISIBLE -> closePause()
            else -> openPause()
        }
    }
}
