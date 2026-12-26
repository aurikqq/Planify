package com.aurikqq.planify

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.aurikqq.planify.components.noteActionColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityPlanInput(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    label: String,
    activities: List<ActivityDefinition>,
    prefix: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fieldModifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val cursor = value.selection.end
    val typed = remember(value.text, cursor) {
        val start = value.text.lastIndexOf('\n', cursor - 1) + 1
        value.text.substring(start, cursor)
    }
    val suggestions = remember(typed, value.selection, value.composition, activities, prefix, focused, enabled) {
        if (!enabled || !focused || !value.selection.collapsed || value.composition != null) emptyList()
        else activitySuggestions(activities, typed, prefix).filter {
            activityCompletion(typed, prefix, it.title).isNotEmpty()
        }
    }
    var selected by remember(value.text, value.selection, suggestions) { mutableIntStateOf(0) }
    val suggestion = suggestions.getOrNull(selected)
    val completion = suggestion?.let { activityCompletion(typed, prefix, it.title) }.orEmpty()
    val visible = completion.isNotEmpty()
    val multiple = visible && suggestions.size > 1
    var textTop by remember { mutableFloatStateOf(0f) }
    val field = remember { object { var coordinates: LayoutCoordinates? = null } }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var fieldHeight by remember { mutableIntStateOf(0) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val caret = textLayout?.let { it.getCursorRect(cursor.coerceIn(0, it.layoutInput.text.length)) }
    val cursorCenter = caret?.center?.y ?: 0f
    val bringCaretIntoView = remember { BringIntoViewRequester() }
    val imeHeight = WindowInsets.ime.getBottom(density)
    val caretBottom = caret?.let { (textTop + it.bottom).coerceIn(0f, fieldHeight.toFloat()) }
    LaunchedEffect(focused, imeHeight, value.text, cursor, caretBottom, density) {
        if (focused && imeHeight > 0 && caret != null && caretBottom != null && fieldHeight > 0) {
            val clearance = with(density) { 32.dp.toPx() }
            val caretHeight = caret.height
            // The field scrolls internally after it reaches its height limit.
            bringCaretIntoView.bringIntoView(
                Rect(0f, (caretBottom - caretHeight).coerceAtLeast(0f), 1f, caretBottom + clearance)
            )
        }
    }
    val buttonSize = 34.dp
    val buttonSpacing = 4.dp
    val buttonInset = 10.dp
    val buttonStep = buttonSize + buttonSpacing
    val halfButton = buttonSize / 2
    val centerInset = halfButton + 4.dp + if (multiple) buttonStep else 0.dp
    val buttonY by animateDpAsState(with(density) {
        (textTop + cursorCenter).toDp().coerceIn(
            centerInset,
            (fieldHeight.toDp() - centerInset).coerceAtLeast(centerInset)
        )
    }, label = "activityCompletionPosition")
    val ghostColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    val transformation = remember(cursor, completion, ghostColor) { VisualTransformation { text ->
        if (!visible || cursor > text.length) TransformedText(text, OffsetMapping.Identity)
        else {
            val result = buildAnnotatedString {
                append(text.subSequence(0, cursor))
                withStyle(SpanStyle(color = ghostColor)) { append(completion) }
                append(text.subSequence(cursor, text.length))
            }
            TransformedText(result, object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = if (offset <= cursor) offset else offset + completion.length
                override fun transformedToOriginal(offset: Int) = when {
                    offset <= cursor -> offset
                    offset <= cursor + completion.length -> cursor
                    else -> offset - completion.length
                }
            })
        }
    } }
    Box(modifier.bringIntoViewRequester(bringCaretIntoView).onPlaced {
        field.coordinates = it
        fieldHeight = it.size.height
    }) {
        BasicTextField(
            value = value,
            enabled = enabled,
            onValueChange = onValueChange,
            modifier = fieldModifier.fillMaxWidth().defaultMinSize(minHeight = 120.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            interactionSource = interaction,
            visualTransformation = transformation,
            onTextLayout = { textLayout = it },
            decorationBox = { inner ->
                OutlinedTextFieldDefaults.DecorationBox(
                    value = value.text,
                    innerTextField = {
                        Box(Modifier.onGloballyPositioned { text ->
                            val parent = field.coordinates
                            if (parent != null && parent.isAttached) {
                                textTop = parent.localPositionOf(text, Offset.Zero).y
                            }
                        }) { inner() }
                    },
                    enabled = enabled,
                    singleLine = false,
                    visualTransformation = transformation,
                    interactionSource = interaction,
                    label = { Text(label) },
                    trailingIcon = { Spacer(Modifier.width(buttonSize + buttonInset + 6.dp)) }
                )
            }
        )
        val (containerColor, contentColor) = noteActionColors()
        val colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
        AnimatedVisibility(visible, Modifier.align(Alignment.TopEnd).offset { androidx.compose.ui.unit.IntOffset(0, (buttonY - halfButton).roundToPx()) }.padding(end = buttonInset),
            enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            FilledIconButton(onClick = {
                if (completion.isNotEmpty()) {
                    val text = value.text.substring(0, cursor) + completion + value.text.substring(cursor)
                    onValueChange(TextFieldValue(text, TextRange(cursor + completion.length)))
                }
            }, modifier = Modifier.size(buttonSize), colors = colors) {
                Icon(Icons.AutoMirrored.Filled.KeyboardReturn, stringResource(R.string.activity_accept))
            }
        }
        AnimatedVisibility(multiple, Modifier.align(Alignment.TopEnd).offset { androidx.compose.ui.unit.IntOffset(0, (buttonY - halfButton - buttonStep).roundToPx()) }.padding(end = buttonInset),
            enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            FilledIconButton(onClick = { if (suggestions.isNotEmpty()) selected = (selected + suggestions.size - 1) % suggestions.size },
                modifier = Modifier.size(buttonSize), colors = colors) {
                Icon(Icons.Default.KeyboardArrowUp, stringResource(R.string.activity_previous))
            }
        }
        AnimatedVisibility(multiple, Modifier.align(Alignment.TopEnd).offset { androidx.compose.ui.unit.IntOffset(0, (buttonY - halfButton + buttonStep).roundToPx()) }.padding(end = buttonInset),
            enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            FilledIconButton(onClick = { if (suggestions.isNotEmpty()) selected = (selected + 1) % suggestions.size },
                modifier = Modifier.size(buttonSize), colors = colors) {
                Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.activity_next))
            }
        }
    }
}
