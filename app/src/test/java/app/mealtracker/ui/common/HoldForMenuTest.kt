package app.mealtracker.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import app.mealtracker.ui.theme.AppIcons
import app.mealtracker.ui.theme.MealTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HoldForMenuTest {
    @get:Rule val compose = createComposeRule()

    @Test fun tapOpensHoldOffersActionsSwipeDoesNothing() {
        val events = mutableListOf<String>()
        lateinit var pager: androidx.compose.foundation.pager.PagerState
        compose.setContent {
            MealTrackerTheme {
                // As on the Today screen: the row sits on a card that swipes sideways.
                pager = androidx.compose.foundation.pager.rememberPagerState { 2 }
                androidx.compose.foundation.pager.HorizontalPager(pager) { page ->
                    if (page == 0) HoldForMenu(
                        listOf(RowAction("Edit", AppIcons.Edit) { events += "edit" }, RowAction("Delete", AppIcons.Delete) { events += "delete" }),
                        Modifier.fillMaxWidth().height(64.dp).testTag("row"),
                        onClick = { events += "open" },
                    ) { Text("Porridge with banana", Modifier.padding(16.dp)) }
                    else Text("Next card")
                }
            }
        }
        compose.onNodeWithTag("row").performClick()
        compose.onNodeWithText("Delete").assertDoesNotExist()
        // A sideways swipe starting on the row moves the card and does nothing to the row.
        compose.onNodeWithTag("row").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(1, pager.currentPage)
        assertEquals(listOf("open"), events)
        compose.runOnIdle { kotlinx.coroutines.runBlocking { pager.scrollToPage(0) } }

        compose.onNodeWithTag("row").performTouchInput { longClick() }
        compose.onNodeWithText("Edit").assertExists()
        compose.onNodeWithText("Delete").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Delete").assertDoesNotExist()
        assertEquals(listOf("open", "delete"), events)
    }
}
