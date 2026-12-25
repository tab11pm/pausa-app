package com.tabek.mindfulpause.ui.motion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tabek.mindfulpause.ui.theme.Midnight
import com.tabek.mindfulpause.ui.theme.Iris
import com.tabek.mindfulpause.ui.theme.TextPrimary

private val timing = CollectionTiming(10)

@Composable
private fun CollectionFrame(ms: Float, wait: Boolean = false, turn: Float = 0f) {
    val coins = List(timing.slots) { AppArt(('A' + it).toString()) }
    Column(Modifier.background(Midnight).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(344.dp,300.dp), contentAlignment = Alignment.Center) {
            Capsule(coins, timing, {ms}, {turn}, Modifier.matchParentSize().alpha(1-turn))
            if (turn > 0f) {
                ParticleRing(20f/30, Iris, {turn}, false, Modifier.matchParentSize().alpha(turn))
                Text("20 из 30", Modifier.alpha(turn), color = TextPrimary)
            }
        }
        CollectionLabel(coins, timing, {ms},wait,Modifier.alpha(1-turn))
    }
}

@Preview @Composable private fun TenthCoin() = CollectionFrame(timing.impact(9) - 230f)
@Preview @Composable private fun Closing() = CollectionFrame(timing.closing + 40f)
@Preview @Composable private fun Waiting() = CollectionFrame(timing.closed.toFloat(), true)
@Preview @Composable private fun Turning() = CollectionFrame(timing.closed.toFloat(), turn = .6f)
