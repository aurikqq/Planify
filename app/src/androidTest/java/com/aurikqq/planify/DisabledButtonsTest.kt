package com.aurikqq.planify

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.aurikqq.planify.components.AnimatedButton
import com.aurikqq.planify.components.AnimatedElevatedButton
import com.aurikqq.planify.components.AnimatedTonalButton
import com.aurikqq.planify.ui.theme.PlanifyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DisabledButtonsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun disabledButtonContainersHideTheBackground() {
        compose.setContent {
            PlanifyTheme {
                Column {
                    val background = Brush.horizontalGradient(listOf(Color.Black, Color.White))
                    val bounds = Modifier.size(width = 160.dp, height = 48.dp)
                    Box(bounds.background(background)) {
                        AnimatedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxSize().testTag("filled")) {}
                    }
                    Box(bounds.background(background)) {
                        AnimatedTonalButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxSize().testTag("tonal")) {}
                    }
                    Box(bounds.background(background)) {
                        AnimatedElevatedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxSize().testTag("elevated")) {}
                    }
                }
            }
        }

        for (tag in listOf("filled", "tonal", "elevated")) {
            val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
            val middle = pixels.height / 2
            assertEquals(tag, pixels[pixels.width / 4, middle], pixels[pixels.width * 3 / 4, middle])
        }
    }
}
