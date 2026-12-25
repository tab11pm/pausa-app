package com.tabek.mindfulpause.ui.motion

internal object Motion {
    const val APP_LOAD_MIN = 1000L
    const val EROSION_TURN = 3990
    const val PORTAL = 2500
    const val EMERGENCE = 1340
    const val ARRIVAL = 320
    const val LIGHT_RETURN = 410
    const val PRESS = 105
    const val EXIT_GLEAM = 1340
    const val ORBIT_EXIT = true // false restores the butterfly, including its immediate trip home.
    const val ORBIT_BURST = 1040
    const val ORBIT_TAIL = 540
    val EXIT_REWARD = if (ORBIT_EXIT) ORBIT_BURST + ORBIT_TAIL else 1040
    const val QUESTION = 860
    const val KEY_RESET = 190
    const val KEY_SEAT = 105
    const val UNLOCK = .90f
    const val DIVE = 1540
    const val APPEAR = 180
    const val FIRST_COIN = 1250
    const val SINGLE_COIN = 860
    const val COIN_STEP = 620
    const val COIN_SETTLE = 460
    const val CLOSE = 320
    const val WAVE = 1200
    const val MORPH = 380
    const val SUMMARY = 270
    const val DETAIL = 360
}

internal fun remainingAppLoadTime(elapsedMs: Long) =
    (Motion.APP_LOAD_MIN - elapsedMs).coerceIn(0L, Motion.APP_LOAD_MIN)

internal fun Float.unit() = coerceIn(0f, 1f)
internal fun Float.smooth(): Float {
    val t = unit()
    return t * t * (3 - 2 * t)
}

internal fun unlocks(progress: Float, released: Boolean) = released && progress >= Motion.UNLOCK

// All window callbacks run on the main thread.
internal class WindowDecision {
    private var decided = false
    private var pendingExit = false

    fun accept(active: Boolean, waitForBurst: Boolean = false): Boolean {
        if (!active || decided) return false
        decided = true
        pendingExit = waitForBurst
        return true
    }

    // The animation, reduced-motion fallback and watchdog can all finish the same window.
    fun takeExit(active: Boolean): Boolean {
        if (!active || !pendingExit) return false
        pendingExit = false
        return true
    }
}
