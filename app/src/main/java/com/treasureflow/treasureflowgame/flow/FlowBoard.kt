package com.treasureflow.treasureflowgame.flow

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import com.treasureflow.treasureflowgame.R
import com.treasureflow.treasureflowgame.core.Atlas
import com.treasureflow.treasureflowgame.core.Chime
import com.treasureflow.treasureflowgame.look.Hue
import com.treasureflow.treasureflowgame.look.alphaOf
import com.treasureflow.treasureflowgame.look.compact
import com.treasureflow.treasureflowgame.look.letter
import com.treasureflow.treasureflowgame.look.px
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the three lanes in perspective and feeds swipes to the simulation.
 * The flow keeps a short position history, which is what paints the golden
 * trail and, during R-Flow, its signature curved shape.
 */
class FlowBoard(context: Context, val sim: RunSim) : View(context), Choreographer.FrameCallback {

    var halted: Boolean = false
    var onFinish: ((Ending) -> Unit)? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shape = Path()
    private val box = RectF()

    private var lastFrame = 0L
    private var alive = false
    private var clock = 0f
    private var endingAt = -1f

    private var horizonY = 0f
    private var baseY = 0f
    private var spread = 0f
    private var centreX = 0f

    private val trail = ArrayList<FloatArray>()
    private val sparks = ArrayList<Spark>()
    private val notes = ArrayList<Note>()

    private var hintFade = 3.4f
    private var rmarkFade = 0f
    private var shakeLeft = 0f

    private var touchX = 0f
    private var touchY = 0f
    private var touchAt = 0L
    private var swiped = false

    private class Spark(
        var x: Float, var y: Float, var vx: Float, var vy: Float,
        var life: Float, val span: Float, val tint: Int, val size: Float
    )

    private class Note(var x: Float, var y: Float, var life: Float, val span: Float, val text: String, val tint: Int)

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        sim.onPulse = { pulse, marker -> react(pulse, marker) }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        resume()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        pause()
    }

    fun resume() {
        if (alive) return
        alive = true
        lastFrame = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun pause() {
        alive = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!alive) return
        val dt = if (lastFrame == 0L) 0.016f else ((frameTimeNanos - lastFrame) / 1_000_000_000.0).toFloat()
        lastFrame = frameTimeNanos
        if (!halted) {
            val step = dt.coerceIn(0.001f, 0.05f)
            clock += step
            sim.advance(step)
            pushTrail(step)
            driftSparks(step)
            if (hintFade > 0f) hintFade -= step
            if (rmarkFade > 0f) rmarkFade -= step
            if (shakeLeft > 0f) shakeLeft -= step
            if (endingAt > 0f && clock >= endingAt) {
                endingAt = -1f
                pause()
                sim.ending?.let { onFinish?.invoke(it) }
            }
        }
        invalidate()
        Choreographer.getInstance().postFrameCallback(this)
    }

    // ---- events ------------------------------------------------------------

    private fun react(pulse: Pulse, marker: Marker?) {
        when (pulse) {
            Pulse.FRUIT -> {
                Chime.play(Chime.Clip.FRUIT, 0.9f)
                burst(marker, Hue.amber, 9, "+${(10 * sim.multiplier).toInt()}")
            }
            Pulse.BERRY -> {
                Chime.play(Chime.Clip.BERRY, 0.85f)
                burst(marker, Hue.berry, 8, "+${(14 * sim.multiplier).toInt()}")
            }
            Pulse.COIN -> {
                Chime.play(Chime.Clip.FRUIT, 0.7f)
                burst(marker, Hue.gold, 10, null)
            }
            Pulse.GEM -> {
                Chime.play(Chime.Clip.REWARD, 0.8f)
                burst(marker, Hue.teal, 16, "+${(60 * sim.multiplier).toInt()}")
            }
            Pulse.BELL -> {
                Chime.play(Chime.Clip.BELL)
                Chime.buzz(14)
                burst(marker, Hue.gold, 22, "BELL ${sim.bells}/7")
            }
            Pulse.LAST_BELL -> {
                Chime.play(Chime.Clip.BELL_ROW)
                Chime.play(Chime.Clip.RFLOW)
                Chime.buzz(40)
                rmarkFade = 1.6f
                burst(marker, Hue.gold, 40, null)
            }
            Pulse.RFLOW_END -> Chime.play(Chime.Clip.CLOSE, 0.6f)
            Pulse.SHIELD_FOUND -> {
                Chime.play(Chime.Clip.UNLOCK, 0.8f)
                burst(marker, Hue.teal, 18, "SHIELD")
            }
            Pulse.SHIELD_SPENT -> {
                Chime.play(Chime.Clip.HIT, 0.7f)
                Chime.buzz(30)
                shakeLeft = 0.18f
                burst(marker, Hue.teal, 20, "BLOCKED")
            }
            Pulse.KNOCK -> {
                Chime.play(Chime.Clip.HIT)
                Chime.buzz(55)
                shakeLeft = 0.34f
                burst(marker, Hue.rose, 20, null)
            }
            Pulse.STREAK_STEP -> {
                Chime.play(Chime.Clip.STREAK, 0.75f)
                note(centreX, baseY - px(150f), "STREAK ${sim.streak}", Hue.gold)
            }
            Pulse.STREAK_LOST -> Chime.play(Chime.Clip.STREAK_LOST, 0.8f)
            Pulse.CHEST -> {
                Chime.play(Chime.Clip.CHEST)
                burst(marker, Hue.gold, 48, null)
            }
            Pulse.RUN_ENDED -> {
                if (sim.ending == Ending.KNOCKED_OUT) Chime.play(Chime.Clip.DEFEAT)
                endingAt = clock + 1.0f
            }
        }
    }

    private fun burst(marker: Marker?, tint: Int, count: Int, text: String?) {
        if (width == 0) return
        val depth = perspective(marker?.range ?: 0f)
        val x = laneX(marker?.lane?.toFloat() ?: sim.glide, depth)
        val y = rowY(depth)
        repeat(count) {
            sparks.add(
                Spark(
                    x, y,
                    (Math.random().toFloat() - 0.5f) * px(320f),
                    (Math.random().toFloat() - 0.75f) * px(300f),
                    0.55f, 0.55f, tint, px(3f + Math.random().toFloat() * 4f)
                )
            )
        }
        text?.let { note(x, y - px(18f), it, tint) }
    }

    private fun note(x: Float, y: Float, text: String, tint: Int) {
        notes.add(Note(x, y, 0.95f, 0.95f, text, tint))
    }

    private fun driftSparks(dt: Float) {
        var i = 0
        while (i < sparks.size) {
            val spark = sparks[i]
            spark.life -= dt
            spark.x += spark.vx * dt
            spark.y += spark.vy * dt
            spark.vy += px(760f) * dt
            if (spark.life <= 0f) sparks.removeAt(i) else i++
        }
        i = 0
        while (i < notes.size) {
            val note = notes[i]
            note.life -= dt
            note.y -= px(58f) * dt
            if (note.life <= 0f) notes.removeAt(i) else i++
        }
    }

    private fun pushTrail(dt: Float) {
        trail.add(0, floatArrayOf(sim.glide, 0f))
        for (point in trail) point[1] += sim.speed * dt
        while (trail.size > 90 || (trail.isNotEmpty() && trail.last()[1] > RunSim.HORIZON)) {
            trail.removeAt(trail.size - 1)
        }
    }

    // ---- input -------------------------------------------------------------

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (halted || !sim.running) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchX = event.x
                touchY = event.y
                touchAt = event.eventTime
                swiped = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!swiped) {
                    val dx = event.x - touchX
                    if (abs(dx) > px(26f)) {
                        swiped = true
                        sim.steer(if (dx > 0f) 1 else -1)
                        Chime.buzz(10)
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                if (!swiped) {
                    val dx = event.x - touchX
                    val dy = event.y - touchY
                    val quick = event.eventTime - touchAt < 320
                    if (abs(dx) > px(26f)) {
                        sim.steer(if (dx > 0f) 1 else -1)
                    } else if (quick && abs(dx) < px(26f) && abs(dy) < px(40f)) {
                        sim.steer(if (event.x > width / 2f) 1 else -1)
                    }
                }
            }
        }
        return true
    }

    // ---- projection --------------------------------------------------------

    private fun perspective(range: Float): Float = 1f / (1f + (range / RunSim.HORIZON) * 3.4f)

    private fun rowY(depth: Float): Float = horizonY + (baseY - horizonY) * depth

    private fun laneX(lane: Float, depth: Float): Float = centreX + (lane - 1f) * spread * depth

    // ---- drawing -----------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        horizonY = height * 0.28f
        baseY = height * 0.82f
        spread = width * 0.235f
        centreX = width / 2f

        val shakeX = if (shakeLeft > 0f) sin(clock * 70f) * px(9f) * (shakeLeft / 0.34f) else 0f
        canvas.save()
        canvas.translate(shakeX, 0f)

        drawRoad(canvas)
        drawRoadside(canvas)
        drawMarkers(canvas)
        drawTrail(canvas)
        drawFlow(canvas)
        drawSparks(canvas)
        canvas.restore()

        drawNotes(canvas)
        drawRMark(canvas)
        drawHud(canvas)
    }

    private fun drawRoad(canvas: Canvas) {
        val nearDepth = perspective(-4f)
        val farDepth = perspective(RunSim.HORIZON)
        val halfNear = spread * 1.55f * nearDepth
        val halfFar = spread * 1.55f * farDepth
        val nearY = rowY(nearDepth)
        val farY = rowY(farDepth)

        shape.reset()
        shape.moveTo(centreX - halfFar, farY)
        shape.lineTo(centreX + halfFar, farY)
        shape.lineTo(centreX + halfNear, nearY)
        shape.lineTo(centreX - halfNear, nearY)
        shape.close()

        // a dark track under bright artwork keeps every pickup readable
        paint.shader = LinearGradient(
            0f, farY, 0f, nearY,
            Color.argb(236, 22, 52, 34), Color.argb(250, 12, 30, 20), Shader.TileMode.CLAMP
        )
        canvas.drawPath(shape, paint)
        paint.shader = null

        // rungs running towards the player sell the speed
        val period = 4.2f
        var range = period - (sim.travelled % period)
        while (range < RunSim.HORIZON) {
            val depth = perspective(range)
            val y = rowY(depth)
            val half = spread * 1.55f * depth
            paint.color = Color.argb((90 * depth).toInt().coerceIn(14, 110), 255, 244, 205)
            canvas.drawRect(centreX - half, y, centreX + half, y + px(6f) * depth, paint)
            range += period
        }

        // golden lane rails
        for (edge in intArrayOf(-1, 1)) {
            railPath(edge * 1.55f, farDepth, nearDepth, px(9f))
            paint.shader = LinearGradient(0f, farY, 0f, nearY, alphaOf(Hue.goldDeep, 150), Hue.gold, Shader.TileMode.CLAMP)
            canvas.drawPath(shape, paint)
            paint.shader = null
        }
        for (divider in intArrayOf(-1, 1)) {
            railPath(divider * 0.5f, farDepth, nearDepth, px(5f))
            paint.color = Color.argb(190, 255, 240, 190)
            canvas.drawPath(shape, paint)
        }
        paint.color = Color.WHITE
        paint.alpha = 255
    }

    private fun railPath(laneOffset: Float, farDepth: Float, nearDepth: Float, widthPx: Float) {
        val farX = centreX + laneOffset * spread * farDepth
        val nearX = centreX + laneOffset * spread * nearDepth
        val farY = rowY(farDepth)
        val nearY = rowY(nearDepth)
        val farHalf = widthPx * farDepth
        val nearHalf = widthPx * nearDepth
        shape.reset()
        shape.moveTo(farX - farHalf, farY)
        shape.lineTo(farX + farHalf, farY)
        shape.lineTo(nearX + nearHalf, nearY)
        shape.lineTo(nearX - nearHalf, nearY)
        shape.close()
    }

    /** Decorative plants that scroll along both shoulders of the track. */
    private fun drawRoadside(canvas: Canvas) {
        val period = 11f
        var range = period - (sim.travelled % period)
        var index = ((sim.travelled / period).toInt()) % Atlas.roadside.size
        while (range < RunSim.HORIZON) {
            val depth = perspective(range)
            if (depth > 0.16f) {
                for (side in intArrayOf(-1, 1)) {
                    val art = Atlas.roadside[(index + if (side < 0) 0 else 3) % Atlas.roadside.size]
                    val bitmap = Atlas.sprite(context, art)
                    if (bitmap != null) {
                        val h = px(150f) * depth
                        val w = h * bitmap.width / bitmap.height
                        val x = centreX + side * spread * 2.25f * depth
                        val y = rowY(depth)
                        box.set(x - w / 2f, y - h, x + w / 2f, y)
                        paint.alpha = (255 * min(1f, depth * 3.2f)).toInt()
                        canvas.drawBitmap(bitmap, null, box, paint)
                        paint.alpha = 255
                    }
                }
            }
            range += period
            index = (index + 1) % Atlas.roadside.size
        }
    }

    private fun drawMarkers(canvas: Canvas) {
        val ordered = sim.markers.sortedByDescending { it.range }
        for (marker in ordered) {
            if (marker.used && marker.token != Token.BLOCKER) continue
            if (marker.range > RunSim.HORIZON || marker.range < -1.6f) continue
            val bitmap = Atlas.sprite(context, marker.art) ?: continue
            val depth = perspective(marker.range)
            val x = laneX(marker.lane.toFloat(), depth)
            val y = rowY(depth)

            val baseSize = when (marker.token) {
                Token.BLOCKER -> 215f
                Token.CHEST -> 300f
                Token.BELL -> 175f
                Token.SHIELD -> 150f
                Token.GEM -> 140f
                else -> 130f
            }
            val h = px(baseSize) * depth
            val w = h * bitmap.width / bitmap.height
            val hover = if (marker.token == Token.BLOCKER) 0f else sin(marker.spin * 4f + marker.lane) * px(6f) * depth
            // fade the far end in so nothing pops into existence at the horizon
            val entry = ((RunSim.HORIZON - marker.range) / 7f).coerceIn(0f, 1f)

            paint.color = Color.argb((90 * depth * entry).toInt().coerceIn(6, 90), 0, 0, 0)
            canvas.drawOval(x - w * 0.36f, y - px(6f) * depth, x + w * 0.36f, y + px(10f) * depth, paint)

            if (marker.token == Token.BELL || marker.token == Token.GEM || marker.token == Token.SHIELD) {
                paint.shader = RadialGradient(
                    x, y - h * 0.5f + hover, h * 0.85f,
                    alphaOf(if (marker.token == Token.BELL) Hue.gold else Hue.teal, (150 * entry).toInt()),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
                canvas.drawCircle(x, y - h * 0.5f + hover, h * 0.85f, paint)
                paint.shader = null
            }

            box.set(x - w / 2f, y - h + hover, x + w / 2f, y + hover)
            paint.color = Color.WHITE
            paint.alpha = (255 * entry).toInt()
            canvas.drawBitmap(bitmap, null, box, paint)
            paint.alpha = 255
        }
    }

    private fun drawTrail(canvas: Canvas) {
        if (trail.size < 3) return
        val boosted = sim.inRFlow
        shape.reset()
        var started = false
        for (point in trail) {
            val depth = perspective(point[1])
            val x = laneX(point[0], depth)
            val y = rowY(depth) - px(14f) * depth
            if (!started) {
                shape.moveTo(x, y)
                started = true
            } else {
                shape.lineTo(x, y)
            }
        }
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND

        paint.strokeWidth = px(if (boosted) 26f else 16f)
        paint.color = alphaOf(Hue.goldDeep, if (boosted) 150 else 90)
        canvas.drawPath(shape, paint)

        paint.strokeWidth = px(if (boosted) 13f else 8f)
        paint.color = alphaOf(Hue.gold, if (boosted) 235 else 170)
        canvas.drawPath(shape, paint)

        paint.strokeWidth = px(if (boosted) 5f else 3f)
        paint.color = Color.argb(if (boosted) 230 else 150, 255, 252, 226)
        canvas.drawPath(shape, paint)

        paint.style = Paint.Style.FILL
    }

    private fun drawFlow(canvas: Canvas) {
        val depth = perspective(0f)
        val x = laneX(sim.glide, depth)
        val y = rowY(depth)
        val bitmap = Atlas.sprite(context, R.drawable.art_flow_head)
        val pulse = 1f + sin(clock * 9f) * 0.04f
        val h = px(if (sim.inRFlow) 148f else 128f) * pulse

        paint.shader = RadialGradient(
            x, y - h * 0.35f, h * 0.95f,
            alphaOf(Hue.gold, if (sim.inRFlow) 190 else 120), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y - h * 0.35f, h * 0.95f, paint)
        paint.shader = null

        if (sim.shielded) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = px(4f)
            paint.color = alphaOf(Hue.teal, 210)
            canvas.drawCircle(x, y - h * 0.38f, h * 0.6f, paint)
            paint.style = Paint.Style.FILL
        }

        if (bitmap != null) {
            val w = h * bitmap.width / bitmap.height
            box.set(x - w / 2f, y - h, x + w / 2f, y)
            paint.color = Color.WHITE
            paint.alpha = 255
            canvas.drawBitmap(bitmap, null, box, paint)
        } else {
            paint.color = Hue.gold
            canvas.drawCircle(x, y - h * 0.4f, h * 0.34f, paint)
        }
    }

    private fun drawSparks(canvas: Canvas) {
        for (spark in sparks) {
            val fade = (spark.life / spark.span).coerceIn(0f, 1f)
            paint.color = alphaOf(spark.tint, (255 * fade).toInt())
            canvas.drawCircle(spark.x, spark.y, spark.size * (0.5f + fade * 0.8f), paint)
        }
    }

    private fun drawNotes(canvas: Canvas) {
        for (note in notes) {
            val fade = (note.life / note.span).coerceIn(0f, 1f)
            val size = px(19f)
            canvas.letter(
                note.text, note.x, note.y, size,
                alphaOf(note.tint, (255 * fade).toInt()),
                Color.argb((220 * fade).toInt(), 12, 40, 26), px(4f)
            )
        }
    }

    private fun drawRMark(canvas: Canvas) {
        if (rmarkFade <= 0f) return
        val bitmap = Atlas.sprite(context, R.drawable.art_rmark) ?: return
        val fade = (rmarkFade / 1.6f).coerceIn(0f, 1f)
        val h = height * (0.34f + (1f - fade) * 0.1f)
        val w = h * bitmap.width / bitmap.height
        box.set(centreX - w / 2f, height * 0.3f, centreX + w / 2f, height * 0.3f + h)
        paint.alpha = (235 * fade).toInt()
        canvas.drawBitmap(bitmap, null, box, paint)
        paint.alpha = 255
        val size = px(30f)
        canvas.letter(
            resources.getString(R.string.r_flow), centreX, height * 0.3f - px(14f), size,
            Hue.gold, Hue.ink, px(6f)
        )
    }

    private fun drawHud(canvas: Canvas) {
        val top = px(18f) + paddingTop

        val scoreSize = px(34f)
        canvas.letter(compact(sim.score), px(20f), top + scoreSize, scoreSize, Hue.cream, Hue.ink, px(6f), Paint.Align.LEFT)

        val streakSize = px(16f)
        val streakText = if (sim.streak > 0) "STREAK ${sim.streak}  x${"%.1f".format(sim.multiplier)}" else "STREAK 0"
        canvas.letter(
            streakText, px(21f), top + scoreSize + px(20f), streakSize,
            if (sim.streak >= 10) Hue.gold else Hue.cream, Hue.ink, px(4f), Paint.Align.LEFT
        )

        // bell meter
        val dot = px(11f)
        val gap = px(7f)
        val totalWidth = RunSim.BELL_TARGET * (dot * 2) + (RunSim.BELL_TARGET - 1) * gap
        var cx = width - px(20f) - totalWidth + dot
        val cy = top + dot + px(4f)
        for (index in 0 until RunSim.BELL_TARGET) {
            val filled = index < sim.bells
            paint.color = if (filled) Hue.gold else Color.argb(120, 10, 36, 24)
            canvas.drawCircle(cx, cy, dot, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = px(2f)
            paint.color = if (filled) Color.argb(230, 255, 250, 220) else Color.argb(150, 255, 236, 175)
            canvas.drawCircle(cx, cy, dot, paint)
            paint.style = Paint.Style.FILL
            cx += dot * 2 + gap
        }

        if (sim.inRFlow) {
            val barWidth = width * 0.5f
            box.set(centreX - barWidth / 2f, top + px(58f), centreX + barWidth / 2f, top + px(74f))
            paint.color = Color.argb(200, 10, 36, 24)
            canvas.drawRoundRect(box, box.height() / 2f, box.height() / 2f, paint)
            val left = box.left
            box.right = left + barWidth * (sim.rflowLeft / RunSim.RFLOW_SECONDS)
            paint.color = Hue.gold
            canvas.drawRoundRect(box, box.height() / 2f, box.height() / 2f, paint)
        }

        // lives as flow drops
        val heartY = top + px(96f)
        for (index in 0 until 2) {
            val hx = px(26f) + index * px(26f)
            paint.color = if (index < sim.lives) Hue.rose else Color.argb(110, 10, 36, 24)
            canvas.drawCircle(hx, heartY, px(8f), paint)
        }

        if (hintFade > 0f) {
            val fade = min(1f, hintFade / 1.2f)
            val size = px(18f)
            canvas.letter(
                resources.getString(R.string.swipe_hint), centreX, height * 0.62f, size,
                alphaOf(Hue.cream, (235 * fade).toInt()), Color.argb((220 * fade).toInt(), 12, 40, 26), px(5f)
            )
        }
    }
}
