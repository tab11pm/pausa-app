package com.tabek.mindfulpause.overlay

import com.tabek.mindfulpause.ui.motion.smooth

// Each 50 ms of pause1_huli_nado selects closed, parted, rounded or open lips.
private const val MOUTH_CUES = "000000012211333211001110000000000"

internal fun pauseMouthAt(positionMs: Int): Int =
    MOUTH_CUES.getOrNull(positionMs / 50)?.digitToInt() ?: 0

// The loudest vowel lands at 650 ms. Pull back before it and recoil more slowly.
internal fun speechImpulse(ms: Int): Float {
    fun beat(start: Int, peak: Int, end: Int): Float {
        val t = if (ms < peak) (ms - start).toFloat() / (peak - start)
                else (end - ms).toFloat() / (end - peak)
        return t.smooth()
    }
    return -.24f * beat(300, 453, 560) + beat(520, 650, 895) +
        .47f * beat(965, 1080, 1300)
}
