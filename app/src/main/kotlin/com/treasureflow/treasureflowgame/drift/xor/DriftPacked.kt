package com.treasureflow.treasureflowgame.drift.xor

/**
 * Packed secrets for the gray shell. Plaintext must never appear here.
 * Re-run `python tools/pack_secrets.py` after changing the mixer seed.
 */
internal object DriftPacked {

    val CONFIG_ENDPOINT_BYTES = intArrayOf(
        34, 200, 64, 85, 119, 22, 209, 149, 6, 19, 212, 252,
        110, 210, 20, 21, 129, 145, 236, 246, 137, 164, 26, 16,
        50, 122, 171, 252, 194, 228, 26, 12, 66, 27, 247, 101,
    )

    val ATTRIBUTION_KEY_BYTES = intArrayOf(
        61, 238, 71, 127, 54, 120, 186, 192, 71, 38, 130, 215,
        92, 144, 83, 6, 208, 138, 199, 243, 204, 231,
    )

    val MESSAGING_PROJECT_BYTES = intArrayOf(
        127, 141, 2, 20, 48, 31, 198, 141, 71, 86, 130, 168,
    )

    val CHROME_VERSION_BYTES = intArrayOf(
        123, 136, 13, 11, 52, 2, 201, 140, 67, 89, 159, 165,
        41,
    )

    val WEBKIT_VERSION_BYTES = intArrayOf(
        127, 143, 3, 11, 55, 26,
    )

    fun configEndpoint(): String = DriftMixer.unveil(CONFIG_ENDPOINT_BYTES)
    fun attributionKey(): String = DriftMixer.unveil(ATTRIBUTION_KEY_BYTES)
    fun messagingProject(): String = DriftMixer.unveil(MESSAGING_PROJECT_BYTES)
    fun chromeVersion(): String = DriftMixer.unveil(CHROME_VERSION_BYTES)
    fun webkitVersion(): String = DriftMixer.unveil(WEBKIT_VERSION_BYTES)
}
