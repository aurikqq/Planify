package com.aurikqq.planify.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp

@Composable
fun AnimatedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    disabledContainerColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    disabledContentColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    content: @Composable RowScope.() -> Unit
) {
    val container by animateColorAsState(
        targetValue = if (enabled) containerColor
        else disabledContainerColor.compositeOver(MaterialTheme.colorScheme.background),
        label = "buttonContainer"
    )
    val contentCol by animateColorAsState(if (enabled) contentColor else disabledContentColor, label = "buttonContent")

    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        contentPadding = contentPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = contentCol,
            disabledContainerColor = container,
            disabledContentColor = contentCol
        ),
        content = content
    )
}

@Composable
fun AnimatedElevatedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.elevatedShape,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    disabledContainerColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    disabledContentColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    elevation: ButtonElevation = ButtonDefaults.elevatedButtonElevation(),
    content: @Composable RowScope.() -> Unit
) {
    val container by animateColorAsState(if (enabled) containerColor else disabledContainerColor.compositeOver(MaterialTheme.colorScheme.surface), label = "elevatedButtonContainer")
    val contentCol by animateColorAsState(if (enabled) contentColor else disabledContentColor, label = "elevatedButtonContent")

    ElevatedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        contentPadding = contentPadding,
        elevation = elevation,
        colors = ButtonDefaults.elevatedButtonColors(
            containerColor = container,
            contentColor = contentCol,
            disabledContainerColor = container,
            disabledContentColor = contentCol
        ),
        content = content
    )
}

@Composable
fun AnimatedTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.filledTonalShape,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    disabledContainerColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    disabledContentColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    content: @Composable RowScope.() -> Unit
) {
    val container by animateColorAsState(
        targetValue = if (enabled) containerColor
        else disabledContainerColor.compositeOver(MaterialTheme.colorScheme.background),
        label = "tonalButtonContainer"
    )
    val contentCol by animateColorAsState(if (enabled) contentColor else disabledContentColor, label = "tonalButtonContent")

    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        contentPadding = contentPadding,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = container,
            contentColor = contentCol,
            disabledContainerColor = container,
            disabledContentColor = contentCol
        ),
        content = content
    )
}

@Composable
fun AnimatedTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.textShape,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    disabledContentColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    content: @Composable RowScope.() -> Unit
) {
    val contentCol by animateColorAsState(if (enabled) contentColor else disabledContentColor, label = "textButtonContent")

    androidx.compose.material3.TextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        contentPadding = contentPadding,
        colors = ButtonDefaults.textButtonColors(
            contentColor = contentCol,
            disabledContentColor = contentCol
        ),
        content = content
    )
}


@Composable
fun noteActionColors(): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return if (isSystemInDarkTheme()) colors.secondaryContainer to colors.onSecondaryContainer
    else colors.surfaceContainerHigh to colors.primary
}

@Composable
fun AnimatedNoteActionButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    keepElevationWhenDisabled: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val (container, foreground) = noteActionColors()
    if (isSystemInDarkTheme()) {
        AnimatedTonalButton(onClick, enabled = enabled, containerColor = container,
            contentColor = foreground, content = content)
    } else {
        AnimatedElevatedButton(
            onClick,
            enabled = enabled,
            containerColor = container,
            contentColor = foreground,
            elevation = if (keepElevationWhenDisabled) {
                ButtonDefaults.elevatedButtonElevation(defaultElevation = 1.dp, disabledElevation = 1.dp)
            } else {
                ButtonDefaults.elevatedButtonElevation()
            },
            content = content
        )
    }
}
