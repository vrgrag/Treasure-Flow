package com.treasureflow.treasureflowgame.core

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.treasureflow.treasureflowgame.R

/** Short effects only; the pack ships no music track. */
object Chime {

    enum class Clip(val res: Int) {
        TAP(R.raw.snd_tap),
        OPEN(R.raw.snd_open),
        CLOSE(R.raw.snd_close),
        FRUIT(R.raw.snd_fruit),
        BERRY(R.raw.snd_berry),
        BELL(R.raw.snd_bell),
        BELL_ROW(R.raw.snd_bells),
        RFLOW(R.raw.snd_rflow),
        STREAK(R.raw.snd_streak),
        STREAK_LOST(R.raw.snd_break),
        HIT(R.raw.snd_hit),
        CHEST(R.raw.snd_chest),
        REWARD(R.raw.snd_reward),
        UNLOCK(R.raw.snd_unlock),
        DEFEAT(R.raw.snd_defeat)
    }

    private var pool: SoundPool? = null
    private val handles = HashMap<Clip, Int>()
    private val lastFired = HashMap<Clip, Long>()
    private var host: Context? = null

    fun open(context: Context) {
        host = context.applicationContext
        if (pool != null) return
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        pool = SoundPool.Builder().setMaxStreams(7).setAudioAttributes(attributes).build()
    }

    /** Loads one clip; the boot screen ticks its bar per call. */
    fun preload(clip: Clip) {
        val context = host ?: return
        if (handles.containsKey(clip)) return
        runCatching { handles[clip] = pool?.load(context, clip.res, 1) ?: 0 }
    }

    fun play(clip: Clip, volume: Float = 1f) {
        if (!Vault.effectsOn) return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - (lastFired[clip] ?: 0L) < 40L) return
        lastFired[clip] = now
        val handle = handles[clip] ?: return
        runCatching { pool?.play(handle, volume, volume, 1, 0, 1f) }
    }

    fun buzz(millis: Long = 16L) {
        if (!Vault.rumbleOn) return
        val context = host ?: return
        runCatching {
            val motor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                motor.vibrate(VibrationEffect.createOneShot(millis, 80))
            } else {
                @Suppress("DEPRECATION")
                motor.vibrate(millis)
            }
        }
    }
}
