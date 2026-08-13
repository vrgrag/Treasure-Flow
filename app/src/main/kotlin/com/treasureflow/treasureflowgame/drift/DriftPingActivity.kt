package com.treasureflow.treasureflowgame.drift

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.treasureflow.treasureflowgame.drift.skin.DriftPingPane
import com.treasureflow.treasureflowgame.drift.skin.hideStatusKeepNav
import com.treasureflow.treasureflowgame.drift.span.DriftKeep

/**
 * Push opt-in. Shown once before the WebView. Skip snoozes 3 days.
 * System deny is permanent. API < 33 still shows this screen once.
 */
class DriftPingActivity : AppCompatActivity() {

    private lateinit var vault: DriftKeep
    private var targetUrl: String? = null

    private val askOs = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) vault.markPushAllowed(true) else vault.markPushBlockedByOs()
        proceed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideStatusKeepNav()
        vault = DriftKeep(this)
        targetUrl = intent.getStringExtra(EXTRA_TARGET_URL)
        setContentView(
            DriftPingPane(
                this,
                onAccept = ::onAccept,
                onSkip = {
                    vault.armInviteCooldown()
                    proceed()
                },
            ),
        )
    }

    override fun onResume() {
        super.onResume()
        hideStatusKeepNav()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusKeepNav()
    }

    private fun onAccept() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            vault.markPushAllowed(true)
            proceed()
            return
        }
        if (vault.osGranted()) {
            vault.markPushAllowed(true)
            proceed()
            return
        }
        vault.markOsAsked()
        askOs.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun proceed() {
        startActivity(
            Intent(this, DriftPaneActivity::class.java)
                .putExtra(DriftPaneActivity.EXTRA_TARGET_URL, targetUrl)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
        finish()
    }

    companion object {
        const val EXTRA_TARGET_URL = "drift_ping_dest"
    }
}
