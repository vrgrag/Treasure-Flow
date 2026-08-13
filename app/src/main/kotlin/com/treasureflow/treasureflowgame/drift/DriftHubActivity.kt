package com.treasureflow.treasureflowgame.drift

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.treasureflow.treasureflowgame.BuildConfig
import com.treasureflow.treasureflowgame.drift.form.DriftLane
import com.treasureflow.treasureflowgame.drift.form.DriftNote
import com.treasureflow.treasureflowgame.drift.sieve.DriftHref
import com.treasureflow.treasureflowgame.drift.skin.DriftLoadPane
import com.treasureflow.treasureflowgame.drift.skin.hideStatusKeepNav
import com.treasureflow.treasureflowgame.drift.span.DriftAsk
import com.treasureflow.treasureflowgame.drift.span.DriftBell
import com.treasureflow.treasureflowgame.drift.span.DriftHand
import com.treasureflow.treasureflowgame.drift.span.DriftKeep
import com.treasureflow.treasureflowgame.drift.span.DriftTrack
import com.treasureflow.treasureflowgame.drift.span.DriftWire
import com.treasureflow.treasureflowgame.screen.LoaderScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * LAUNCHER. Decides WebView vs native game once per install.
 */
class DriftHubActivity : AppCompatActivity() {

    private lateinit var vault: DriftKeep
    private lateinit var wire: DriftWire
    private lateinit var ask: DriftAsk
    private lateinit var pane: DriftLoadPane

    private val tracker: DriftTrack
        get() = (application as DriftKernel).tracker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideStatusKeepNav()

        vault = DriftKeep(this)
        wire = DriftWire(this)
        ask = DriftAsk()
        DriftBell.ensureChannel(this)

        val lane = resolveLane()
        val pushUrl = DriftBell.extractUrl(intent)

        if (pushUrl != null && lane == DriftLane.Web && DriftHand.offer(pushUrl)) {
            info("warm push handed to the live shell")
            finish()
            return
        }

        if (lane == DriftLane.Pending && pushUrl == null && !wire.hasAnyAdapter()) {
            info("first run with no link, offline first frame")
            startActivity(Intent(this, DriftHushActivity::class.java))
            finish()
            return
        }

        if (pushUrl != null && lane != DriftLane.Native) vault.stashPushLink(pushUrl)

        pane = DriftLoadPane(this)
        setContentView(pane)
        lifecycleScope.launch { route(lane) }
    }

    override fun onResume() {
        super.onResume()
        hideStatusKeepNav()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusKeepNav()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val pushUrl = DriftBell.extractUrl(intent) ?: return
        when (vault.readLane()) {
            DriftLane.Native -> info("push tap while native, game stays")
            DriftLane.Web -> {
                if (DriftHand.offer(pushUrl)) finish() else openShell(pushUrl)
            }
            DriftLane.Pending -> vault.stashPushLink(pushUrl)
        }
    }

    private fun resolveLane(): DriftLane {
        val stored = vault.readLane()
        if (stored != DriftLane.Native) return stored
        if (BuildConfig.DEBUG && !BuildConfig.STICKY_VERDICT) {
            vault.writeLane(DriftLane.Pending)
            info("native verdict cleared for this QA build")
            return DriftLane.Pending
        }
        return stored
    }

    private suspend fun route(lane: DriftLane) {
        if (BuildConfig.DEBUG && BuildConfig.PROBE_LINK.isNotEmpty()) {
            info("probe link configured")
            pane.setProgress(1f)
            openShell(BuildConfig.PROBE_LINK)
            return
        }
        if (lane == DriftLane.Native) {
            openGame()
            return
        }
        pane.setProgress(0.12f)
        if (!awaitConnection(lane)) return
        when (lane) {
            DriftLane.Web -> resolveReturning()
            else -> resolveFirstLaunch()
        }
    }

    private suspend fun awaitConnection(lane: DriftLane): Boolean {
        if (wire.hasAnyAdapter()) return true
        val arrived = withTimeoutOrNull(com.treasureflow.treasureflowgame.drift.brand.DriftMark.CONNECT_GRACE_MS) {
            wire.statusStream().first { it == DriftWire.Pulse.Online }
        } != null
        if (arrived) return true
        val resume = if (lane == DriftLane.Web && vault.hasUsableLink()) vault.readCachedLink() else null
        startActivity(
            Intent(this, DriftHushActivity::class.java).apply {
                if (!resume.isNullOrEmpty()) {
                    putExtra(DriftHushActivity.EXTRA_RESUME_URL, resume)
                }
            },
        )
        finish()
        return false
    }

    private suspend fun resolveFirstLaunch() {
        tracker.ignite(this)
        tracker.retrace(this)
        pane.setProgress(0.35f)
        val reply = askBackend(firstLaunch = true)
        pane.setProgress(0.95f)
        if (reply.allowed && reply.hasLink) {
            commitWeb(reply)
            pane.setProgress(1f)
            openShell(reply.link)
            return
        }
        when {
            !reply.answered -> info("endpoint unreachable, game for now, decision left open")
            !tracker.hasAttributionData() -> info("nothing behind the answer, game for now, decision left open")
            !BuildConfig.STICKY_VERDICT -> info("backend ruled native; not persisted (QA build)")
            else -> {
                vault.writeLane(DriftLane.Native)
                info("backend ruled native (${reply.note})")
            }
        }
        pane.setProgress(1f)
        openGame()
    }

    private suspend fun resolveReturning() {
        val pushed = DriftHref.sanitize(vault.takePushLink())
        if (pushed != null) {
            openShell(pushed)
            return
        }
        tracker.ignite(this)
        tracker.retrace(this)
        pane.setProgress(0.45f)
        val reply = askBackend(firstLaunch = false)
        pane.setProgress(0.95f)
        val cached = vault.readCachedLink()
        when {
            reply.allowed && reply.hasLink -> {
                commitWeb(reply)
                pane.setProgress(1f)
                openShell(reply.link)
            }
            !cached.isNullOrEmpty() -> {
                pane.setProgress(1f)
                openShell(cached)
            }
            else -> {
                startActivity(Intent(this, DriftHushActivity::class.java))
                finish()
            }
        }
    }

    private suspend fun askBackend(firstLaunch: Boolean): DriftNote {
        val body = withContext(Dispatchers.IO) {
            tracker.collectBody(firstLaunch)
        }
        ask.decorate(body, this, tracker)
        pane.setProgress(if (firstLaunch) 0.7f else 0.75f)
        return ask.query(body)
    }

    private fun commitWeb(reply: DriftNote) {
        vault.writeLane(DriftLane.Web)
        reply.link?.let(vault::writeCachedLink)
        vault.writeLinkTtl(reply.ttl ?: 0L)
    }

    private fun openShell(url: String?) {
        val target = DriftHref.sanitize(url)
        if (target == null) {
            openGame()
            return
        }
        val offerInvite = (BuildConfig.DEBUG && BuildConfig.FORCE_INVITE) ||
            vault.shouldOfferInvite(this)
        val next = if (offerInvite) {
            Intent(this, DriftPingActivity::class.java)
                .putExtra(DriftPingActivity.EXTRA_TARGET_URL, target)
        } else {
            Intent(this, DriftPaneActivity::class.java)
                .putExtra(DriftPaneActivity.EXTRA_TARGET_URL, target)
        }
        startActivity(next.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }

    private fun openGame() {
        startActivity(
            Intent(this, LoaderScreen::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finish()
    }

    private fun info(message: String) {
        if (BuildConfig.DEBUG) Log.i(TAG, message)
    }

    private companion object {
        const val TAG = "DriftHub"
    }
}
