package com.tabek.mindfulpause.overlay

import com.tabek.mindfulpause.ui.motion.Motion
import com.tabek.mindfulpause.ui.motion.smooth
import com.tabek.mindfulpause.ui.motion.unit
import kotlin.math.*
import kotlin.random.Random

/** Positions and stroke sizes in units of the sphere's apparent radius. */
internal class OrbitField(lowRam: Boolean) {
    companion object {
        const val COVER = 170f
        private const val CAMERA = 3f
        private const val FOCAL = 2.828427f // sqrt(camera² - 1)
    }

    val rings = Random(853).let { random -> Array(if (lowRam) 62 else 118) { Ring(random) } }
    var lift = 0f
        private set
    var burst = 0f
        private set
    var squeeze = 0f
        private set

    fun update(ms: Float) {
        val t = min(ms, Motion.ORBIT_BURST.toFloat())
        val remaining = 1f - (t / 424f).unit()
        lift = 1f - remaining * remaining * remaining
        burst = ((ms - Motion.ORBIT_BURST) / Motion.ORBIT_TAIL).unit()
        squeeze = ((t - Motion.ORBIT_BURST + 155f) / 155f).smooth()
        val grow = ((t - 52f) / 302f).smooth()
        val radius = grow * (1f + .065f * (1f - ((t - 328f) / 158f).smooth()) - .58f * squeeze)
        val yaw = -.47f * t * .001f - .35f * lift - .22f * squeeze
        val pitch = .15f * sin(.0016f * t)
        val cy = cos(yaw)
        val sy = sin(yaw)
        val cp = cos(pitch)
        val sp = sin(pitch)
        for (ring in rings) {
            val x = ring.u * cy + ring.w * sy
            val z = ring.w * cy - ring.u * sy
            ring.project(x, ring.v * cp - z * sp, ring.v * sp + z * cp, t, radius, burst)
        }
    }

    class Ring(random: Random) {
        val v = random.nextFloat() * 2f - 1f
        private val longitude = random.nextFloat() * 2f * PI.toFloat()
        val u = cos(longitude) * sqrt(1f - v * v)
        val w = sin(longitude) * sqrt(1f - v * v)
        val shade = random.nextInt(5)
        private val phase = random.nextFloat()
        private val period = 1020f + 550f * random.nextFloat()
        private val reach = .12f + .15f * random.nextFloat()
        private val speed = 2.4f + random.nextFloat() * 3.6f
        private val tumble = random.nextFloat() * 280f - 140f
        var x = 0f
        var y = 0f
        var major = 0f
        var minor = 0f
        var angle = 0f
        var stroke = 0f
        var alpha = 0f
        var trail = 0f

        fun project(nx: Float, ny: Float, nz: Float, ms: Float, radius: Float, burst: Float) {
            // The ray reaches the shell at precisely the point where its ripple starts.
            val cycle = (phase + ms / period) % 1f
            val ray = (cycle / .24f).unit()
            val age = ((cycle - .24f) / .76f).unit()
            val a = reach * (1f - (1f - age) * (1f - age))
            val c = sqrt(1f - a * a)
            // Project a circular section of the sphere. At the silhouette its radial axis vanishes.
            val d = CAMERA - nz * c
            val denom = d * d - (1f - nz * nz) * a * a
            val k = radius * FOCAL / denom
            val delay = phase * .076f
            val flight = ((burst - delay) / (1f - delay)).unit()
            val travel = flight * (2f - flight)
            val distance = k * (CAMERA * c - nz) * ray + speed * travel
            x = nx * distance
            y = ny * distance
            angle = atan2(ny, nx) * (180f / PI.toFloat()) + tumble * travel
            val splinter = if (phase < .60f) (flight / .16f).smooth() else 0f
            val size = a * k * (1f + 2.2f * travel) * (1f - burst) * (1f - splinter)
            major = size * sqrt(denom)
            minor = size * abs(CAMERA * nz - c)
            stroke = if (ray < 1f) .012f else (.0025f + .018f * (1f - age)) * (1f + nz * .18f)
            stroke *= 1f - .52f * splinter
            alpha = (.84f + .16f * nz) * ((1f - age) * 4f).smooth() * (1f - burst.smooth())
            val tail = min(.22f / max(.22f, ray), (1f - ray) * 4f)
            trail = tail * (1f - travel) + splinter * (.05f + .36f * phase) * (1f - flight)
        }
    }
}
