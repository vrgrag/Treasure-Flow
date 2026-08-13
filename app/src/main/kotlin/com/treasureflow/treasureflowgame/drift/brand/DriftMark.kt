package com.treasureflow.treasureflowgame.drift.brand

import com.treasureflow.treasureflowgame.drift.xor.DriftPacked

/**
 * Identity + timing knobs for the gray shell.
 *
 * [FINGERPRINT] PACKAGE_ID / MARKET_ID / DISPLAY_NAME must match
 * applicationId and the store listing.
 */
object DriftMark {

    const val PACKAGE_ID: String = "com.treasureflow.treasureflowgame"
    const val MARKET_ID: String = "com.treasureflow.treasureflowgame"
    const val DISPLAY_NAME: String = "Treasure Flow"

    val configEndpoint: String get() = DriftPacked.configEndpoint()
    val attributionKey: String get() = DriftPacked.attributionKey()
    val messagingProject: String get() = DriftPacked.messagingProject()

    const val INVITE_COOLDOWN_SECONDS: Long = 3L * 24 * 60 * 60

    const val REACH_PROBE_TIMEOUT_MS: Int = 3_200
    const val OFFLINE_DEBOUNCE_MS: Long = 750L
    const val CONNECT_GRACE_MS: Long = 3_200L

    const val ATTRIBUTION_TIMEOUT_MS: Long = 28_000L
    const val ATTRIBUTION_TIMEOUT_MS_RESUME: Long = 9_000L
    const val ATTRIBUTION_TIMEOUT_MS_RETRACE: Long = 7_500L
    const val DEEP_LINK_TIMEOUT_MS: Long = 4_500L
    const val GATE_TIMEOUT_MS: Long = 14_000L

    /** Wait for FCM on a live network before the first config POST. */
    const val TOKEN_WAIT_MS: Long = 8_000L

    const val HEARTBEAT_MS: Long = 5_500L
    const val CHAIN_SETTLE_MS: Long = 650L
    const val COVER_MAX_MS: Long = 18_000L
    const val REDIRECT_RETRY_MAX: Int = 4
    const val RENDERER_RECOVERY_MAX: Int = 3
    const val SAFE_AREA_DELAY_MS: Long = 850L
}
