package com.treasureflow.treasureflowgame.drift.form

/** Locked experience for this install. */
enum class DriftLane(val wire: String) {
    Web("web"),
    Native("native"),
    Pending("pending");

    companion object {
        fun fromWire(raw: String?): DriftLane = when (raw) {
            "web" -> Web
            "native" -> Native
            else -> Pending
        }
    }
}
