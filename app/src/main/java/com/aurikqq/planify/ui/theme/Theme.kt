package com.aurikqq.planify.ui.theme

import android.os.Build
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.aurikqq.planify.LocalSeasonalEffects
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40

    /* Other default colors to override
    background = Color(0xFFFFFBFE),
    surface = Color(0xFFFFFBFE),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
    */
)

@Composable
fun PlanifyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    seasonalEffectsVisible: Boolean = LocalSeasonalEffects.current,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val colorScheme = remember(darkTheme, dynamicColor) {
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> DarkColorScheme
            else -> LightColorScheme
        }
    }

    val colors = animateColorScheme(colorScheme)

    MaterialTheme(
        colorScheme = colors,
        typography = Typography,
        motionScheme = remember { MotionScheme.expressive() }
    ) {
        CompositionLocalProvider(
            LocalSeasonalEffects provides seasonalEffectsVisible,
            com.aurikqq.planify.LocalSnowfallCovered provides remember { mutableStateOf(false) },
            content = content
        )
    }
}


@Composable
fun animateColorScheme(
    targetScheme: ColorScheme,
    durationMillis: Int = 400
): ColorScheme {
    var displayed by remember { mutableStateOf(targetScheme) }
    LaunchedEffect(targetScheme) {
        val previous = displayed
        if (previous === targetScheme) return@LaunchedEffect
        animate(0f, 1f, animationSpec = tween(durationMillis)) { fraction, _ ->
            displayed = blendColorSchemes(previous, targetScheme, fraction)
        }
        displayed = targetScheme
    }
    return displayed
}

private fun blendColorSchemes(from: ColorScheme, to: ColorScheme, fraction: Float): ColorScheme {
    fun blend(color: (ColorScheme) -> Color): Color = lerp(color(from), color(to), fraction)

    return ColorScheme(
        primary = blend { it.primary },
        onPrimary = blend { it.onPrimary },
        primaryContainer = blend { it.primaryContainer },
        onPrimaryContainer = blend { it.onPrimaryContainer },

        inversePrimary = blend { it.inversePrimary },

        secondary = blend { it.secondary },
        onSecondary = blend { it.onSecondary },
        secondaryContainer = blend { it.secondaryContainer },
        onSecondaryContainer = blend { it.onSecondaryContainer },

        tertiary = blend { it.tertiary },
        onTertiary = blend { it.onTertiary },
        tertiaryContainer = blend { it.tertiaryContainer },
        onTertiaryContainer = blend { it.onTertiaryContainer },

        background = blend { it.background },
        onBackground = blend { it.onBackground },

        surface = blend { it.surface },
        onSurface = blend { it.onSurface },
        surfaceVariant = blend { it.surfaceVariant },
        onSurfaceVariant = blend { it.onSurfaceVariant },

        surfaceTint = blend { it.surfaceTint },

        inverseSurface = blend { it.inverseSurface },
        inverseOnSurface = blend { it.inverseOnSurface },

        outline = blend { it.outline },
        outlineVariant = blend { it.outlineVariant },

        error = blend { it.error },
        onError = blend { it.onError },
        errorContainer = blend { it.errorContainer },
        onErrorContainer = blend { it.onErrorContainer },

        scrim = blend { it.scrim },

        surfaceBright = blend { it.surfaceBright },
        surfaceDim = blend { it.surfaceDim },

        surfaceContainer = blend { it.surfaceContainer },
        surfaceContainerLow = blend { it.surfaceContainerLow },
        surfaceContainerLowest = blend { it.surfaceContainerLowest },
        surfaceContainerHigh = blend { it.surfaceContainerHigh },
        surfaceContainerHighest = blend { it.surfaceContainerHighest },

        primaryFixed = blend { it.primaryFixed },
        primaryFixedDim = blend { it.primaryFixedDim },
        onPrimaryFixed = blend { it.onPrimaryFixed },
        onPrimaryFixedVariant = blend { it.onPrimaryFixedVariant },

        secondaryFixed = blend { it.secondaryFixed },
        secondaryFixedDim = blend { it.secondaryFixedDim },
        onSecondaryFixed = blend { it.onSecondaryFixed },
        onSecondaryFixedVariant = blend { it.onSecondaryFixedVariant },

        tertiaryFixed = blend { it.tertiaryFixed },
        tertiaryFixedDim = blend { it.tertiaryFixedDim },
        onTertiaryFixed = blend { it.onTertiaryFixed },
        onTertiaryFixedVariant = blend { it.onTertiaryFixedVariant },
    )
}
