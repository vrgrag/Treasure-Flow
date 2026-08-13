package com.treasureflow.treasureflowgame.drift.form

import org.json.JSONObject

/**
 * Parsed config-endpoint body.
 *
 * [answered] is independent of [allowed]: a timeout is not a native
 * verdict and must not be written down.
 */
data class DriftNote(
    val allowed: Boolean,
    val link: String? = null,
    val note: String? = null,
    val ttl: Long? = null,
    val answered: Boolean = true,
) {
    val hasLink: Boolean get() = !link.isNullOrEmpty()

    companion object {
        fun parse(body: String): DriftNote = try {
            val raw = JSONObject(body)
            val ttl = if (!raw.has("expires") || raw.isNull("expires")) {
                null
            } else {
                when (val value = raw.opt("expires")) {
                    is Number -> value.toLong()
                    else -> value?.toString()?.toLongOrNull()
                }
            }
            DriftNote(
                allowed = raw.optBoolean("ok", false),
                link = raw.optString("url").takeIf { it.isNotEmpty() },
                note = raw.optString("message").takeIf { it.isNotEmpty() },
                ttl = ttl,
                answered = true,
            )
        } catch (t: Throwable) {
            verdict("parse: ${t.message}")
        }

        fun verdict(note: String): DriftNote =
            DriftNote(allowed = false, note = note, answered = true)

        fun silence(note: String): DriftNote =
            DriftNote(allowed = false, note = note, answered = false)
    }
}
