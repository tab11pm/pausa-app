package com.tabek.mindfulpause.ui.motion

import kotlin.math.*

/** Reused pose in capsule coordinates. Time zero for each coin is its crossing of the rim. */
internal class CoinFlight(timing: CollectionTiming, private val slot: Int) {
    val stack = timing.stackSize(slot)
    private val impact = timing.impact(slot)
    private val floor = 76f - slot * min(10f, 50f / max(1, timing.slots - 1))
    private val restX = (slot % 3 - 1) * 5f
    private val fall = 36f + 1.65f * floor
    var layer = -1
    var x = 0f
    var y = 0f
    var scale = 1f
    var yaw = 0f
    var pitch = 0f
    var tilt = 0f

    fun update(ms: Float) {
        val dt = ms - impact
        // Bring each replacement out from behind the bowl on the right, one full orbit early.
        val entry = if (slot < 5) 1f else ((dt + 5 * Motion.COIN_STEP) / 520f).smooth()
        if (entry == 0f) {
            layer = -1
            return
        }
        val angle = PI.toFloat() * (.5f - (dt + 465f) * 2f / (5 * Motion.COIN_STEP))
        val depth = sin(angle)
        val lift = ((dt + 550f) / 270f).smooth()
        layer = when {
            dt >= 0f -> 1
            entry < 1f || depth < 0f && lift == 0f -> 0
            else -> 2
        }
        // Rise out of the near arc, face the viewer, then turn edge-on during free fall.
        val turn = ((dt + 172f) / 260f).smooth()
        val landed = ((dt + 24f) / (fall + 24f)).smooth()
        val after = max(0f, dt - fall)
        val bounce = if (after < 275f) sin(after * .043f) * exp(-after * .016f) else 0f
        val drop = ((dt + 170f) / 170f).unit()
        val inside = (dt / fall).unit()
        val speed = 84f / 170f
        val depthY = inside * (speed * fall + inside * (floor - speed * fall))
        y = (depth * 33f + 9f) * (1f - lift) - 42f * lift + 42f * drop * drop + depthY - 11f * bounce
        x = 117f * entry * cos(angle) * (1f - lift) + 10f * sin(lift * PI.toFloat()) + restX * landed
        scale = (.62f + .38f * entry) * ((.84f + .18f * depth) * (1f - lift) + 1.09f * lift - .17f * landed)
        // Spin independently of the orbital period so neighbours never all turn edge-on together.
        yaw = ((dt + 445f) * .00335f + .14f * restX) * (1f - lift) + PI.toFloat() * turn
        pitch = .87f * ((dt + 40f) / (fall + 40f)).smooth() - .18f * bounce
        tilt = 11f * cos(angle) * (1f - lift) + restX * (.44f * landed + 2.2f * bounce)
    }
}
