package com.tabek.mindfulpause.ui.screens

import com.tabek.mindfulpause.data.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeScreenTest {
    @Test fun countMatchesRussianGrammar() {
        assertEquals("Выбери приложения", pauseScope(0))
        for (n in listOf(1, 21, 101)) assertEquals("В $n приложении", pauseScope(n))
        for (n in listOf(2, 5, 11, 12, 111)) assertEquals("В $n приложениях", pauseScope(n))
    }

    @Test fun filtersKeepWeeklyOrderAndIncludeLimitsWithoutDoubleCounting() {
        val chat = AppInfo("chat", "Чат", null, 50, true)
        val video = AppInfo("video", "Видео", null, 50, true)
        val reader = AppInfo("books", "Книги", null, 70, false)
        val timer = AppInfo("timer", "Таймер", null, 0, false)
        fun select(filter: AppFilter) = appsForFilter(
            listOf(chat, timer, video, reader), filter, setOf("video", "timer"), setOf("books", "video"),
        )
        assertEquals(listOf(video, chat), select(AppFilter.SOCIAL))
        assertEquals(listOf(reader, video, timer), select(AppFilter.ACTIVE))
        assertEquals(listOf(reader, video, chat, timer), select(AppFilter.ALL))
    }

    @Test fun remainingTimeDoesNotLoseAMinuteAtTheStart() {
        assertEquals("15 мин", formatRemaining(15 * 60_000L - 5))
        assertEquals("меньше минуты", formatRemaining(59_999))
        assertEquals("1 ч", formatRemaining(3_600_000))
        assertEquals("1 ч 5 мин", formatRemaining(3_900_000))
    }
}
