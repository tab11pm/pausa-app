package com.tabek.mindfulpause.ui.screens

import androidx.compose.ui.unit.dp
import com.tabek.mindfulpause.ui.motion.AppArt
import com.tabek.mindfulpause.ui.motion.art
import com.tabek.mindfulpause.ui.theme.Iris
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsCardsTest {
    @Test fun placeholderUsesThePackageAndPreservesLoadedIconColors() {
        val art = mutableMapOf<String, AppArt>()
        val original = art.art("a.player").tint
        assertEquals(Iris, art.art("").tint)
        assertNotEquals(original, art.art("b.player").tint)
        art["b.player"] = AppArt("Видео", tint = Iris)
        assertEquals(Iris, art.art("b.player").tint)
        assertEquals(original, art.art("a.player").tint)
    }

    @Test fun portraitCardsLeaveVisibleNeighbours() {
        val screen = 384.dp
        val width = statsCardWidth(screen, 1f)
        assertEquals(230.4f, width.value, .01f)
        assertEquals(1.12f, statsCardHeight(screen, 1f) / width, .001f)
        assertTrue((screen - width) / 2 > 48.dp)
    }

    @Test fun largerTypeWidensTheCardWithoutPushingNeighboursOffScreen() {
        for (screen in listOf(320.dp, 360.dp, 412.dp, 800.dp)) {
            val normal = statsCardWidth(screen, 1f)
            val large = statsCardWidth(screen, 1.55f)
            val largest = statsCardWidth(screen, 2f)
            assertTrue(normal <= large && large <= largest)
            assertTrue(largest < screen)
            assertEquals(largest, statsCardWidth(screen, 3f))
        }
    }
}
