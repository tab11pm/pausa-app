package com.tabek.mindfulpause.ui.motion

import com.tabek.mindfulpause.data.AppBreakdown
import com.tabek.mindfulpause.data.Stats

internal class CollectionTiming(val count: Int) {
    // Keep an eleventh real icon when only one app would otherwise be in the stack.
    val individual = if (count > 11) 10 else count
    val slots = minOf(11, count)
    val closing = if (slots == 0) 0 else impact(slots - 1) + Motion.COIN_SETTLE
    val closed = closing + Motion.CLOSE

    fun impact(slot: Int): Int =
        if (slots == 1) Motion.SINGLE_COIN else Motion.FIRST_COIN + Motion.COIN_STEP * slot

    fun stackSize(slot: Int) = if (slot == individual) count - individual else 0

    fun collected(ms: Float): Int {
        for (i in 0 until slots) if (ms < impact(i)) return i
        return count
    }
}

internal fun Stats.indexFor(pkg: String?) = perApp.indexOfFirst { it.packageName == pkg } + 1
internal fun Stats.page(index: Int) = perApp.getOrNull(index - 1) ?: AppBreakdown("", reflected, continued)
internal val AppBreakdown.percent: Int get() = if (total == 0) 0 else reflected * 100 / total
internal val AppBreakdown.share: Float get() = if (total == 0) 0f else reflected.toFloat() / total
