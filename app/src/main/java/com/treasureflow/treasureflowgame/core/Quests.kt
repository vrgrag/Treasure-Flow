package com.treasureflow.treasureflowgame.core

import com.treasureflow.treasureflowgame.R
import java.util.Random

enum class Chore(val label: Int) {
    PICKUPS(R.string.quest_pickups),
    BELLS(R.string.quest_bells),
    METRES(R.string.quest_metres),
    RUN_SCORE(R.string.quest_score),
    RUNS(R.string.quest_runs)
}

class Quest(val chore: Chore, val goal: Int, val reward: Int) {

    val done: Int
        get() = when (chore) {
            Chore.PICKUPS -> Vault.pickupsToday
            Chore.BELLS -> Vault.bellsToday
            Chore.METRES -> Vault.metresToday
            Chore.RUN_SCORE -> Vault.bestRunToday
            Chore.RUNS -> Vault.runsToday
        }

    val share: Float get() = (done.toFloat() / goal).coerceIn(0f, 1f)

    val complete: Boolean get() = done >= goal
}

/** Three chores per calendar day, picked from the day number so they are stable. */
object Quests {

    fun today(): List<Quest> {
        val dice = Random(Vault.dayStamp.toLong() * 31L + 7L)
        val pool = Chore.entries.toMutableList()
        val picked = ArrayList<Quest>(3)
        repeat(3) {
            val chore = pool.removeAt(dice.nextInt(pool.size))
            picked.add(Quest(chore, goalFor(chore, dice), rewardFor(chore)))
        }
        return picked
    }

    private fun goalFor(chore: Chore, dice: Random): Int = when (chore) {
        Chore.PICKUPS -> 60 + dice.nextInt(5) * 20
        Chore.BELLS -> 5 + dice.nextInt(4)
        Chore.METRES -> 800 + dice.nextInt(5) * 200
        Chore.RUN_SCORE -> 1500 + dice.nextInt(6) * 500
        Chore.RUNS -> 3 + dice.nextInt(3)
    }

    private fun rewardFor(chore: Chore): Int = when (chore) {
        Chore.PICKUPS -> 60
        Chore.BELLS -> 90
        Chore.METRES -> 70
        Chore.RUN_SCORE -> 120
        Chore.RUNS -> 50
    }
}

/** Seven day login ladder. */
object Gifts {

    const val LENGTH = 7

    private val ladder = intArrayOf(50, 80, 120, 170, 230, 320, 500)

    fun rewardOf(day: Int): Int = ladder[(day - 1).coerceIn(0, LENGTH - 1)]

    fun ladderCopy(): IntArray = ladder.copyOf()
}
