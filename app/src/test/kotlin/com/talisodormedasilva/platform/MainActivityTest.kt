package com.talisodormedasilva.platform

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.ViewModelProvider
import com.talisodormedasilva.presentation.CalendarViewModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS")
@LooperMode(LooperMode.Mode.PAUSED)
class MainActivityTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun realApplicationWiringLoadsEmptyRoomDatabaseIntoCalendar() {
        compose.onNodeWithTag("month-heading").assertExists()
        compose.waitUntil(timeoutMillis = 10_000) {
            !ViewModelProvider(compose.activity)[CalendarViewModel::class.java].state.value.isLoading
        }
        val state = ViewModelProvider(compose.activity)[CalendarViewModel::class.java].state.value
        compose.onNodeWithTag("calendar").assertExists()
        compose.onNodeWithTag("month-grid").assertExists()
        assertTrue(state.itemsByDate.isEmpty())
    }
}
