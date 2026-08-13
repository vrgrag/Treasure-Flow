package com.treasureflow.treasureflowgame.drift

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.treasureflow.treasureflowgame.BuildConfig
import com.treasureflow.treasureflowgame.drift.span.DriftTrack

/**
 * Process entry. Firebase + AppsFlyer [DriftTrack.prime] only —
 * [DriftTrack.ignite] waits for a live connection in the router.
 */
class DriftKernel : Application() {

    lateinit var tracker: DriftTrack
        private set

    override fun onCreate() {
        super.onCreate()
        runCatching { FirebaseApp.initializeApp(this) }
            .onFailure { warn("Firebase unavailable: ${it.message}") }
        tracker = DriftTrack(this)
        tracker.prime()
    }

    private fun warn(message: String) {
        if (BuildConfig.DEBUG) Log.w(TAG, message)
    }

    private companion object {
        const val TAG = "DriftKernel"
    }
}
