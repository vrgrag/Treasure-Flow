package com.treasureflow.treasureflowgame.drift

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.treasureflow.treasureflowgame.drift.skin.DriftHushPane
import com.treasureflow.treasureflowgame.drift.skin.hideStatusKeepNav
import com.treasureflow.treasureflowgame.drift.span.DriftBell
import com.treasureflow.treasureflowgame.drift.span.DriftKeep
import com.treasureflow.treasureflowgame.drift.span.DriftWire
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * No-connection. Owns its retry loop so the router coroutine is never
 * left hanging. Prefetches FCM token before restarting the hub.
 */
class DriftHushActivity : AppCompatActivity() {

    private lateinit var wire: DriftWire
    private lateinit var pane: DriftHushPane
    private var resumeUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideStatusKeepNav()
        wire = DriftWire(this)
        resumeUrl = intent.getStringExtra(EXTRA_RESUME_URL)
        pane = DriftHushPane(this) {
            if (!pane.busy) {
                pane.busy = true
                lifecycleScope.launch {
                    if (!attemptResume()) pane.busy = false
                }
            }
        }
        setContentView(pane)
        lifecycleScope.launch {
            wire.statusStream().collect { pulse ->
                if (pulse == DriftWire.Pulse.Online) attemptResume()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideStatusKeepNav()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusKeepNav()
    }

    private suspend fun attemptResume(): Boolean {
        if (!wire.isReachable()) return false
        withTimeoutOrNull(3_000L) { DriftBell.fetchToken() }
            ?.also { DriftKeep(this).writePushToken(it) }
        val saved = resumeUrl
        val next = if (!saved.isNullOrEmpty()) {
            Intent(this, DriftPaneActivity::class.java)
                .putExtra(DriftPaneActivity.EXTRA_TARGET_URL, saved)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        } else {
            Intent(this, DriftHubActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(next)
        finish()
        return true
    }

    companion object {
        const val EXTRA_RESUME_URL = "drift_resume_href"
    }
}
