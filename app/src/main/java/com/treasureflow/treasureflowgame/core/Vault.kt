package com.treasureflow.treasureflowgame.core

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import java.util.TimeZone

/** One finished run kept for the local ranking board. */
class Feat(val score: Int, val land: Int, val bells: Int, val day: Int)

/**
 * Player state. Everything is local, so the game never waits for a network call.
 */
object Vault {

    private const val STORE = "treasure_flow_state"
    private const val BOARD_SIZE = 10

    private lateinit var slot: SharedPreferences

    var purse: Int = 0
        private set
    var topScore: Int = 0
        private set
    var topStreak: Int = 0
        private set
    var runsPlayed: Int = 0
        private set
    var favouriteZone: Int = 0
    var effectsOn: Boolean = true
    var rumbleOn: Boolean = true

    /** Ranking board, best first. */
    val board = ArrayList<Feat>()

    // daily counters, reset when the calendar day changes
    var dayStamp: Int = 0
        private set
    var pickupsToday: Int = 0
        private set
    var bellsToday: Int = 0
        private set
    var metresToday: Int = 0
        private set
    var bestRunToday: Int = 0
        private set
    var runsToday: Int = 0
        private set
    var questClaims: Int = 0
        private set

    // daily gift
    var giftDay: Int = 0
        private set
    var giftTakenOn: Int = -1
        private set

    val ready: Boolean get() = this::slot.isInitialized

    val giftWaiting: Boolean get() = giftTakenOn != today()

    fun today(): Int {
        val now = System.currentTimeMillis()
        return ((now + TimeZone.getDefault().getOffset(now)) / 86_400_000L).toInt()
    }

    fun bind(context: Context) {
        if (ready) return
        slot = context.applicationContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        purse = slot.getInt("purse", 0)
        topScore = slot.getInt("top_score", 0)
        topStreak = slot.getInt("top_streak", 0)
        runsPlayed = slot.getInt("runs", 0)
        favouriteZone = slot.getInt("zone", 0)
        effectsOn = slot.getBoolean("effects", true)
        rumbleOn = slot.getBoolean("rumble", true)

        dayStamp = slot.getInt("day", 0)
        pickupsToday = slot.getInt("day_pickups", 0)
        bellsToday = slot.getInt("day_bells", 0)
        metresToday = slot.getInt("day_metres", 0)
        bestRunToday = slot.getInt("day_best", 0)
        runsToday = slot.getInt("day_runs", 0)
        questClaims = slot.getInt("day_claims", 0)

        giftDay = slot.getInt("gift_day", 0)
        giftTakenOn = slot.getInt("gift_taken", -1)

        readBoard(slot.getString("board", null))
        rollOver()
    }

    /** Clears the daily counters when a new calendar day starts. */
    fun rollOver() {
        val now = today()
        if (dayStamp == now) return
        dayStamp = now
        pickupsToday = 0
        bellsToday = 0
        metresToday = 0
        bestRunToday = 0
        runsToday = 0
        questClaims = 0
        flush()
    }

    private fun readBoard(raw: String?) {
        board.clear()
        if (raw.isNullOrEmpty()) return
        runCatching {
            val list = JSONArray(raw)
            for (index in 0 until list.length()) {
                val row = list.getJSONObject(index)
                board.add(
                    Feat(
                        row.optInt("s"),
                        row.optInt("l"),
                        row.optInt("b"),
                        row.optInt("d")
                    )
                )
            }
        }
    }

    private fun writeBoard(): String {
        val list = JSONArray()
        board.forEach { feat ->
            list.put(
                org.json.JSONObject()
                    .put("s", feat.score)
                    .put("l", feat.land)
                    .put("b", feat.bells)
                    .put("d", feat.day)
            )
        }
        return list.toString()
    }

    private fun flush() {
        if (!ready) return
        slot.edit()
            .putInt("purse", purse)
            .putInt("top_score", topScore)
            .putInt("top_streak", topStreak)
            .putInt("runs", runsPlayed)
            .putInt("zone", favouriteZone)
            .putBoolean("effects", effectsOn)
            .putBoolean("rumble", rumbleOn)
            .putInt("day", dayStamp)
            .putInt("day_pickups", pickupsToday)
            .putInt("day_bells", bellsToday)
            .putInt("day_metres", metresToday)
            .putInt("day_best", bestRunToday)
            .putInt("day_runs", runsToday)
            .putInt("day_claims", questClaims)
            .putInt("gift_day", giftDay)
            .putInt("gift_taken", giftTakenOn)
            .putString("board", writeBoard())
            .apply()
    }

    fun keepPreferences() = flush()

    /** Folds one finished run into the permanent record. Returns true on a new best. */
    fun record(score: Int, coins: Int, streak: Int, zone: Int, bells: Int, metres: Int, pickups: Int): Boolean {
        rollOver()
        val beaten = score > topScore
        if (beaten) topScore = score
        if (streak > topStreak) topStreak = streak
        purse += coins
        runsPlayed++
        favouriteZone = zone

        pickupsToday += pickups
        bellsToday += bells
        metresToday += metres
        runsToday++
        if (score > bestRunToday) bestRunToday = score

        board.add(Feat(score, zone, bells, dayStamp))
        board.sortByDescending { it.score }
        while (board.size > BOARD_SIZE) board.removeAt(board.size - 1)

        flush()
        return beaten
    }

    fun addCoins(amount: Int) {
        purse += amount
        flush()
    }

    fun markQuestClaimed(index: Int) {
        questClaims = questClaims or (1 shl index)
        flush()
    }

    fun questClaimed(index: Int): Boolean = questClaims and (1 shl index) != 0

    /** Takes today's gift and returns the reward, or zero when it was already taken. */
    fun takeGift(): Int {
        rollOver()
        val now = today()
        if (giftTakenOn == now) return 0
        giftDay = if (giftTakenOn == now - 1) (giftDay % Gifts.LENGTH) + 1 else 1
        giftTakenOn = now
        val reward = Gifts.rewardOf(giftDay)
        purse += reward
        flush()
        return reward
    }

    fun wipe() {
        purse = 0
        topScore = 0
        topStreak = 0
        runsPlayed = 0
        favouriteZone = 0
        board.clear()
        pickupsToday = 0
        bellsToday = 0
        metresToday = 0
        bestRunToday = 0
        runsToday = 0
        questClaims = 0
        giftDay = 0
        giftTakenOn = -1
        flush()
    }
}
