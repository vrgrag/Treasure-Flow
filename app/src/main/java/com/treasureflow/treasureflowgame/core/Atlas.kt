package com.treasureflow.treasureflowgame.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.treasureflow.treasureflowgame.R
import java.util.concurrent.ConcurrentHashMap

/** Shared bitmap cache. The boot screen fills it before the menu appears. */
object Atlas {

    private val decoded = ConcurrentHashMap<Int, Bitmap>()

    val fruits = intArrayOf(
        R.drawable.art_fruit_a, R.drawable.art_fruit_b, R.drawable.art_fruit_c, R.drawable.art_fruit_d,
        R.drawable.art_fruit_e, R.drawable.art_fruit_f, R.drawable.art_fruit_g, R.drawable.art_fruit_h
    )

    val berries = intArrayOf(
        R.drawable.art_berry_a, R.drawable.art_berry_b, R.drawable.art_berry_c, R.drawable.art_berry_d,
        R.drawable.art_berry_e, R.drawable.art_berry_f, R.drawable.art_berry_g, R.drawable.art_berry_h
    )

    val bells = intArrayOf(
        R.drawable.art_bell_1, R.drawable.art_bell_2, R.drawable.art_bell_3, R.drawable.art_bell_4,
        R.drawable.art_bell_5, R.drawable.art_bell_6, R.drawable.art_bell_7
    )

    val blockers = intArrayOf(
        R.drawable.art_boulder, R.drawable.art_stump, R.drawable.art_box, R.drawable.art_roots,
        R.drawable.art_vine, R.drawable.art_hedge, R.drawable.art_branch, R.drawable.art_barrel,
        R.drawable.art_log, R.drawable.art_crate, R.drawable.art_mushrooms, R.drawable.art_rocks,
        R.drawable.art_thorns
    )

    val roadside = intArrayOf(
        R.drawable.art_plant_1, R.drawable.art_plant_2, R.drawable.art_plant_3, R.drawable.art_plant_4,
        R.drawable.art_stone_1, R.drawable.art_stone_2, R.drawable.art_stone_3, R.drawable.art_stone_4,
        R.drawable.art_tree, R.drawable.art_bush
    )

    /** Everything the first run needs; loaded one by one so the boot bar is honest. */
    fun runtimeSet(): List<Int> {
        val set = ArrayList<Int>()
        set.add(R.drawable.brand_logo)
        set.add(R.drawable.art_flow_head)
        set.add(R.drawable.art_flow_tail)
        set.add(R.drawable.art_rmark)
        set.add(R.drawable.art_coin)
        set.add(R.drawable.art_gem)
        set.add(R.drawable.art_chest)
        set.add(R.drawable.art_shield)
        fruits.forEach { set.add(it) }
        berries.forEach { set.add(it) }
        bells.forEach { set.add(it) }
        blockers.forEach { set.add(it) }
        roadside.forEach { set.add(it) }
        Meadow.entries.forEach { set.add(it.scene) }
        return set
    }

    fun sprite(context: Context, id: Int): Bitmap? {
        decoded[id]?.let { if (!it.isRecycled) return it }
        return read(context, id)
    }

    fun warm(context: Context, id: Int) {
        read(context, id)
    }

    private fun read(context: Context, id: Int): Bitmap? = try {
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        BitmapFactory.decodeResource(context.resources, id, options)?.also { decoded[id] = it }
    } catch (oom: OutOfMemoryError) {
        decoded.clear()
        null
    } catch (broken: Exception) {
        null
    }
}
