package com.treasureflow.treasureflowgame.look

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View

/** Colours taken from the artwork: polished gold over deep fruit-garden green. */
object Hue {
    val gold = Color.parseColor("#FFD54A")
    val goldDeep = Color.parseColor("#C98A10")
    val amber = Color.parseColor("#FF9F1C")
    val leaf = Color.parseColor("#3FA34D")
    val leafDeep = Color.parseColor("#1E6B36")
    val night = Color.parseColor("#12301F")
    val nightSoft = Color.parseColor("#1D4630")
    val cream = Color.parseColor("#FFF6E0")
    val berry = Color.parseColor("#8E2DE2")
    val berryDeep = Color.parseColor("#5B189B")
    val teal = Color.parseColor("#2EC4B6")
    val tealDeep = Color.parseColor("#12857B")
    val rose = Color.parseColor("#FF5D73")
    val roseDeep = Color.parseColor("#C22F45")
    val ink = Color.parseColor("#123021")
}

fun Context.px(value: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

fun Context.pxi(value: Float): Int = px(value).toInt()

fun View.px(value: Float): Float = context.px(value)

fun View.pxi(value: Float): Int = context.pxi(value)

fun heavyFace(): Typeface = Typeface.create("sans-serif-black", Typeface.BOLD)

fun shade(color: Int, factor: Float): Int = Color.rgb(
    (Color.red(color) * factor).toInt().coerceIn(0, 255),
    (Color.green(color) * factor).toInt().coerceIn(0, 255),
    (Color.blue(color) * factor).toInt().coerceIn(0, 255)
)

fun glow(color: Int, factor: Float): Int = Color.rgb(
    (Color.red(color) + (255 - Color.red(color)) * factor).toInt().coerceIn(0, 255),
    (Color.green(color) + (255 - Color.green(color)) * factor).toInt().coerceIn(0, 255),
    (Color.blue(color) + (255 - Color.blue(color)) * factor).toInt().coerceIn(0, 255)
)

fun alphaOf(color: Int, alpha: Int): Int =
    Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

private val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = heavyFace() }

/** Outlined lettering: keeps HUD numbers readable over bright fruit artwork. */
fun Canvas.letter(
    text: String,
    x: Float,
    y: Float,
    size: Float,
    fill: Int,
    edge: Int = Hue.ink,
    edgeWidth: Float = size * 0.18f,
    align: Paint.Align = Paint.Align.CENTER
) {
    letterPaint.textSize = size
    letterPaint.textAlign = align
    letterPaint.style = Paint.Style.STROKE
    letterPaint.strokeJoin = Paint.Join.ROUND
    letterPaint.strokeWidth = edgeWidth
    letterPaint.color = edge
    drawText(text, x, y, letterPaint)
    letterPaint.style = Paint.Style.FILL
    letterPaint.color = fill
    drawText(text, x, y, letterPaint)
}

fun measureLetters(text: String, size: Float): Float {
    letterPaint.textSize = size
    letterPaint.style = Paint.Style.FILL
    return letterPaint.measureText(text)
}

fun compact(value: Int): String = when {
    value >= 1_000_000 -> String.format("%.1fM", value / 1_000_000f)
    value >= 10_000 -> String.format("%.1fK", value / 1000f)
    else -> value.toString()
}
