package com.tabek.mindfulpause.ui.motion

import com.tabek.mindfulpause.data.*
import org.junit.Assert.*
import org.junit.Test

class MotionTest {
    @Test fun unlockOnlyOnReleaseAtThreshold() {
        assertFalse(unlocks(0f, true))
        assertFalse(unlocks(.89f, true))
        assertTrue(unlocks(.90f, true))
        assertFalse(unlocks(1f, false))
    }

    @Test fun oneDecisionPerActiveWindow() {
        val old = WindowDecision()
        assertFalse(old.accept(false))
        val current = WindowDecision()
        assertTrue(current.accept(true))
        assertFalse(current.accept(true))
        assertFalse(current.accept(false))
        assertTrue(WindowDecision().accept(true))
    }

    @Test fun countsAtTheRimAndNeverGroupsTheFirstTen() {
        for (n in listOf(0, 1, 2, 5, 6, 9, 10, 11, 12, 35, 1000)) {
            val t = CollectionTiming(n)
            assertEquals(minOf(n, 11), t.slots)
            assertEquals(0, t.collected(0f))
            for (i in 0 until t.slots) {
                val impact = t.impact(i).toFloat()
                if (i > 0) assertTrue(impact - t.impact(i - 1) >= 600f)
                assertEquals(if (i == 10 && n > 11) n - 10 else 0, t.stackSize(i))
                assertEquals(i, t.collected(impact - .01f))
                assertEquals(if (i == 10) n else i+1, t.collected(impact))
            }
            assertEquals(n, t.collected(t.closing-1f))
            assertEquals(n, t.collected(t.closed+3000f))
        }
        assertTrue(CollectionTiming(1).closed < CollectionTiming(2).closed)
        assertEquals(CollectionTiming(12).closed, CollectionTiming(1000).closed)
    }

    @Test fun soundFollowsTheFirstContactOfEachVisibleCoinOrStack() {
        for (n in listOf(0, 1, 4, 10, 11, 12, 1000)) {
            val t = CollectionTiming(n)
            for (slot in 0 until t.slots) {
                val rim = t.impact(slot).toFloat()
                val contact = rim + t.fallMs(slot)
                val coin = CoinFlight(t, slot)
                coin.update(contact)
                assertEquals(t.floorY(slot), coin.y, .001f)
                assertNull(t.landingBetween(rim, contact - 1f))
                assertEquals(slot, t.landingBetween(contact - 1f, contact))
                assertNull(t.landingBetween(contact, contact + 16f))
                assertNull(t.landingBetween(rim, contact + 200f))
            }
            for (frame in listOf(8, 17, 33, 64)) {
                val hits = (frame..t.closed step frame).mapNotNull { ms ->
                    t.landingBetween((ms - frame).toFloat(), ms.toFloat())
                }
                assertEquals((0 until t.slots).toList(), hits)
            }
            assertNull(t.landingBetween(0f, t.closed.toFloat()))
        }
    }

    @Test fun eachCoinFacesForwardAloneThenLandsBelowTheRim() {
        val timing = CollectionTiming(12)
        val coins = List(timing.slots) { CoinFlight(timing, it) }
        coins.forEachIndexed { index, coin ->
            val impact = timing.impact(index).toFloat()
            coins.forEach { it.update(impact - 235f) }
            assertEquals(2, coin.layer)
            assertEquals(0f, coin.yaw, .001f)
            assertEquals(0f, coin.x, .01f)
            assertTrue(coin.y < -34f)
            assertEquals(1, coins.count { it.layer == 2 && it.y < -34f })
            coin.update(impact - 1f)
            assertTrue(coin.y < 0f)
            coin.update(impact)
            assertEquals(0f, coin.y, .001f)
            assertEquals(1, coin.layer)
            coin.update(impact + 1f)
            assertTrue(coin.y > 0f)
        }
        coins.forEach { it.update(timing.closing.toFloat()) }
        assertTrue(coins.all { it.y in 24f..76f && it.layer == 1 })
        assertTrue(coins.zipWithNext().all { (lower, upper) -> lower.y > upper.y })
        val atClose = coins.map { it.y }
        coins.forEach { it.update(timing.closed + 3000f) }
        assertEquals(atClose, coins.map { it.y })
    }

    @Test fun selectionSurvivesReorderAndFallsBackWhenMissing() {
        val now = System.currentTimeMillis()
        fun events(pkg: String, exits: Int, opens: Int) = List(exits + opens) { i ->
            PauseEvent(now, pkg, if (i < exits) Choice.REFLECTED else Choice.CONTINUED)
        }
        val raw = events("A",18,7) + events("B",2,3)
        val stats = computeStats(raw,now,Period.WEEK,7)
        assertEquals(20, stats.reflected)
        assertEquals(30, stats.total)
        assertEquals(66, stats.reflectPercent)
        assertEquals(66, stats.page(0).percent)
        assertEquals(72, stats.page(stats.indexFor("A")).percent)
        assertEquals(40, stats.page(stats.indexFor("B")).percent)
        val reversed = stats.copy(perApp = stats.perApp.reversed())
        assertEquals(40, reversed.page(reversed.indexFor("B")).percent)
        assertEquals(0, stats.indexFor("deleted"))
        assertEquals(100, AppBreakdown("A",1,0).percent)
        assertEquals(0, AppBreakdown("B",0,1).percent)
        assertEquals(0, computeStats(emptyList(),now,Period.TODAY,7).page(0).percent)
        assertEquals(30, raw.size)
    }
}
