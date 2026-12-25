package com.tabek.mindfulpause.overlay

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyNotchesTest {
    @Test fun passesEachNotchOnceAndLeavesTheLockForConfirmation() {
        val key = KeyNotches(0f, 0)
        assertFalse(key.crossed(.24f, 100))
        assertTrue(key.crossed(.25f, 120))
        assertFalse(key.crossed(.22f, 210))
        assertFalse(key.crossed(.26f, 300))
        assertTrue(key.crossed(.5f, 390))
        assertTrue(key.crossed(.75f, 510))
        assertFalse(key.crossed(1f, 620))
    }

    @Test fun rapidSwipesAndRegrabbingDoNotReplaySkippedClicks() {
        val key = KeyNotches(.4f, 100)
        assertFalse(key.crossed(.54f, 121))
        assertFalse(key.crossed(.56f, 220))
        assertTrue(key.crossed(.77f, 240))
        assertFalse(KeyNotches(0f, 0).crossed(.90f, 90))
        assertFalse(KeyNotches(.65f, 0).crossed(.55f, 100))
    }
}
