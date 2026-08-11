package com.treasureflow.treasureflowgame.flow

import com.treasureflow.treasureflowgame.core.Atlas
import com.treasureflow.treasureflowgame.core.Meadow
import java.util.Random
import kotlin.math.abs
import kotlin.math.min

enum class Token { FRUIT, BERRY, COIN, GEM, BELL, SHIELD, BLOCKER, CHEST }

enum class Pulse {
    FRUIT, BERRY, COIN, GEM, BELL, LAST_BELL, RFLOW_END,
    SHIELD_FOUND, SHIELD_SPENT, KNOCK, STREAK_STEP, STREAK_LOST, CHEST, RUN_ENDED
}

enum class Ending { CHEST_REACHED, KNOCKED_OUT }

class Marker(val token: Token, val art: Int, val lane: Int, var range: Float) {
    var used = false
    var spin = 0f
}

/**
 * Pure run simulation: no Android types, so the balance can be exercised in tests.
 * Distances are metres in front of the flow; the flow itself always sits at zero.
 */
class RunSim(val meadow: Meadow, seed: Long) {

    companion object {
        const val LANES = 3
        const val HORIZON = 34f
        const val REACH = 0.75f
        const val BELL_TARGET = 7
        const val BELL_STEP = 88f
        const val RFLOW_SECONDS = 10f
        const val CHEST_RUN_OUT = 130f
        private const val GRAB_WINDOW = 1.4f
    }

    private val dice = Random(seed)

    val markers = ArrayList<Marker>()

    var lane: Int = 1
        private set
    var glide: Float = 1f
        private set

    var travelled = 0f
        private set
    var elapsed = 0f
        private set
    var score = 0
        private set
    var coins = 0
        private set
    var streak = 0
        private set
    var peakStreak = 0
        private set
    var bells = 0
        private set
    var picked = 0
        private set
    var lives = 2
        private set
    var shielded = false
        private set
    var rflowLeft = 0f
        private set
    var rflowSpent = false
        private set
    var ending: Ending? = null
        private set

    val running: Boolean get() = ending == null
    val inRFlow: Boolean get() = rflowLeft > 0f

    private var nextRow = 16f
    private var nextBell = BELL_STEP
    private var chestAt = -1f
    private var shieldDropped = false
    private var berryChain = 0

    var onPulse: ((Pulse, Marker?) -> Unit)? = null

    val speed: Float
        get() {
            val ramp = 1f + min(travelled / 1400f, 0.75f)
            return meadow.flowSpeed * ramp * if (inRFlow) 1.06f else 1f
        }

    val multiplier: Float
        get() = (1f + min(streak, 40) / 40f) * if (inRFlow) 3f else 1f

    fun steer(direction: Int) {
        if (!running) return
        val wanted = (lane + direction).coerceIn(0, LANES - 1)
        if (wanted != lane) lane = wanted
    }

    fun advance(dt: Float) {
        if (!running) return
        val step = dt.coerceIn(0f, 0.05f)
        elapsed += step
        val travel = speed * step
        travelled += travel

        glide += (lane - glide) * min(1f, step * 14f)
        if (abs(lane - glide) < 0.004f) glide = lane.toFloat()

        if (rflowLeft > 0f) {
            rflowLeft -= step
            if (rflowLeft <= 0f) {
                rflowLeft = 0f
                chestAt = travelled + CHEST_RUN_OUT
                onPulse?.invoke(Pulse.RFLOW_END, null)
            }
        }

        var index = 0
        while (index < markers.size) {
            val marker = markers[index]
            marker.range -= travel
            marker.spin += step
            if (!marker.used && marker.range <= REACH && marker.range > -GRAB_WINDOW) {
                resolve(marker)
            }
            if (marker.range < -GRAB_WINDOW) markers.removeAt(index) else index++
        }

        fill()
    }

    private fun resolve(marker: Marker) {
        if (marker.token != Token.CHEST && marker.lane != lane) return
        marker.used = true
        when (marker.token) {
            Token.FRUIT -> {
                berryChain = 0
                collect(10, 0, Pulse.FRUIT, marker)
            }
            Token.BERRY -> {
                berryChain++
                val chainBonus = if (berryChain >= 3) 12 else 0
                collect(14 + chainBonus, 0, Pulse.BERRY, marker)
            }
            Token.COIN -> {
                berryChain = 0
                collect(6, 2, Pulse.COIN, marker)
            }
            Token.GEM -> {
                berryChain = 0
                collect(60, 10, Pulse.GEM, marker)
            }
            Token.SHIELD -> {
                shielded = true
                onPulse?.invoke(Pulse.SHIELD_FOUND, marker)
            }
            Token.BELL -> {
                berryChain = 0
                bells++
                collect(120, 4, Pulse.BELL, marker)
                if (bells >= BELL_TARGET && !rflowSpent) {
                    rflowSpent = true
                    rflowLeft = RFLOW_SECONDS
                    onPulse?.invoke(Pulse.LAST_BELL, marker)
                } else {
                    nextBell = travelled + BELL_STEP
                }
            }
            Token.BLOCKER -> knock(marker)
            Token.CHEST -> {
                score += 240 + peakStreak * 6 + bells * 30
                coins += 40
                ending = Ending.CHEST_REACHED
                onPulse?.invoke(Pulse.CHEST, marker)
                onPulse?.invoke(Pulse.RUN_ENDED, null)
            }
        }
    }

    private fun collect(points: Int, purse: Int, pulse: Pulse, marker: Marker) {
        score += (points * multiplier).toInt()
        coins += purse
        picked++
        streak++
        if (streak > peakStreak) peakStreak = streak
        onPulse?.invoke(pulse, marker)
        if (streak % 10 == 0) onPulse?.invoke(Pulse.STREAK_STEP, null)
    }

    private fun knock(marker: Marker) {
        if (inRFlow) return
        if (shielded) {
            shielded = false
            onPulse?.invoke(Pulse.SHIELD_SPENT, marker)
            return
        }
        val hadStreak = streak
        streak = 0
        berryChain = 0
        lives--
        onPulse?.invoke(Pulse.KNOCK, marker)
        if (hadStreak >= 5) onPulse?.invoke(Pulse.STREAK_LOST, null)
        if (lives <= 0) {
            ending = Ending.KNOCKED_OUT
            onPulse?.invoke(Pulse.RUN_ENDED, null)
        }
    }

    // ---- generation --------------------------------------------------------

    private fun fill() {
        val edge = travelled + HORIZON
        while (nextRow < edge) {
            buildRow(nextRow - travelled)
            nextRow += if (inRFlow) meadow.rowGap * 0.6f else meadow.rowGap
        }
        if (chestAt > 0f && chestAt < edge) {
            markers.add(Marker(Token.CHEST, com.treasureflow.treasureflowgame.R.drawable.art_chest, 1, chestAt - travelled))
            chestAt = -1f
        }
    }

    private fun buildRow(range: Float) {
        val bellDue = bells < BELL_TARGET && !rflowSpent && travelled + range >= nextBell
        val free = BooleanArray(LANES) { true }

        if (!inRFlow && !bellDue && dice.nextFloat() < meadow.blockerOdds) {
            val walls = if (travelled > 320f && dice.nextFloat() < 0.35f) 2 else 1
            var placed = 0
            var guard = 0
            while (placed < walls && guard++ < 8) {
                val slot = dice.nextInt(LANES)
                if (!free[slot]) continue
                if (free.count { it } <= 1) break
                free[slot] = false
                placed++
                markers.add(Marker(Token.BLOCKER, Atlas.blockers[dice.nextInt(Atlas.blockers.size)], slot, range))
            }
        }

        if (bellDue) {
            val slot = openLane(free)
            free[slot] = false
            markers.add(Marker(Token.BELL, Atlas.bells[bells.coerceIn(0, Atlas.bells.size - 1)], slot, range))
            nextBell = travelled + range + BELL_STEP
        }

        if (!shielded && !shieldDropped && travelled > BELL_STEP * 2.5f && dice.nextFloat() < 0.35f) {
            val slot = openLane(free)
            free[slot] = false
            shieldDropped = true
            markers.add(Marker(Token.SHIELD, com.treasureflow.treasureflowgame.R.drawable.art_shield, slot, range))
        }

        val treatChance = if (inRFlow) 0.95f else 0.62f
        for (slot in 0 until LANES) {
            if (!free[slot]) continue
            if (dice.nextFloat() > treatChance) continue
            when {
                dice.nextFloat() < 0.06f ->
                    markers.add(Marker(Token.GEM, com.treasureflow.treasureflowgame.R.drawable.art_gem, slot, range))
                dice.nextFloat() < 0.22f ->
                    markers.add(Marker(Token.COIN, com.treasureflow.treasureflowgame.R.drawable.art_coin, slot, range))
                dice.nextFloat() < 0.42f -> {
                    val art = Atlas.berries[dice.nextInt(Atlas.berries.size)]
                    val cluster = if (inRFlow) 4 else 3
                    for (i in 0 until cluster) {
                        markers.add(Marker(Token.BERRY, art, slot, range + i * 2.1f))
                    }
                }
                else ->
                    markers.add(Marker(Token.FRUIT, Atlas.fruits[dice.nextInt(Atlas.fruits.size)], slot, range))
            }
        }
    }

    private fun openLane(free: BooleanArray): Int {
        val options = (0 until LANES).filter { free[it] }
        if (options.isEmpty()) return dice.nextInt(LANES)
        return options[dice.nextInt(options.size)]
    }
}
