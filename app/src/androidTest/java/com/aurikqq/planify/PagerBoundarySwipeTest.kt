package com.aurikqq.planify

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PagerBoundarySwipeTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun inwardSwipesChangeTabsAndOutwardSwipesRequestNavigation() {
        val boundarySwipes = mutableListOf<Boolean>()
        var dragDistance = 0f
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                val pager = rememberPagerState(pageCount = { 2 })
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize()
                        .testTag("pager")
                        .screenSwipe(pager, pager) { left, extent ->
                            SwipeAction(extent, move = { dragDistance = it }) { complete, _ ->
                                if (complete) boundarySwipes.add(left)
                            }
                        }
                ) { page ->
                    Box(Modifier.fillMaxSize().testTag("page-$page"))
                }
            }
        }

        val pager = compose.onNodeWithTag("pager")
        pager.performTouchInput {
            down(Offset(width * 0.2f, height * 0.5f))
            moveTo(Offset(width * 0.8f, height * 0.5f))
        }
        compose.runOnIdle {
            assertTrue(dragDistance > 0f)
            assertTrue(boundarySwipes.isEmpty())
        }
        pager.performTouchInput { up() }
        compose.runOnIdle { assertEquals(listOf(false), boundarySwipes) }

        pager.performTouchInput { swipeLeft(startX = width * 0.8f, endX = width * 0.2f) }
        compose.onNodeWithTag("page-1").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(false), boundarySwipes) }

        pager.performTouchInput { swipeLeft(startX = width * 0.8f, endX = width * 0.2f) }
        compose.runOnIdle { assertEquals(listOf(false, true), boundarySwipes) }

        pager.performTouchInput { swipeRight(startX = width * 0.2f, endX = width * 0.8f) }
        compose.onNodeWithTag("page-0").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(false, true), boundarySwipes) }
    }
}
