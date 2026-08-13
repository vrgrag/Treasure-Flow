package com.treasureflow.treasureflowgame.drift.xor

/**
 * XOR keystream used by [DriftPacked] so endpoint / SDK keys never
 * land in the APK string table.
 *
 * [FINGERPRINT] Change [SEED_PHRASE] and [STREAM_LEN] on every fork,
 * then re-run `python tools/pack_secrets.py`.
 */
internal object DriftMixer {

    // [FINGERPRINT]
    private const val SEED_PHRASE = "nQ8!vL2kWp"

    // [FINGERPRINT] 16..48
    private const val STREAM_LEN = 33

    private val tape: IntArray by lazy(::spinTape)

    private fun spinTape(): IntArray {
        var hash = 0x811C9DC5.toInt()
        for (ch in SEED_PHRASE) {
            hash = hash xor ch.code
            hash *= 0x01000193
        }
        var state = if (hash == 0) 0x9E3779B9.toInt() else hash
        val out = IntArray(STREAM_LEN)
        for (i in 0 until STREAM_LEN) {
            state = state xor (state shl 13)
            state = state xor (state ushr 17)
            state = state xor (state shl 5)
            out[i] = (state ushr 16) and 0xFF
        }
        return out
    }

    fun unveil(packed: IntArray): String {
        if (packed.isEmpty()) return ""
        val chars = CharArray(packed.size)
        for (i in packed.indices) {
            val byte = (packed[i] xor tape[i % STREAM_LEN] xor (i and 0xFF)) and 0xFF
            chars[i] = byte.toChar()
        }
        return String(chars)
    }
}
