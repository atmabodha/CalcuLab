package com.example.calculator.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.calculator.engine.AngleMode
import com.example.calculator.engine.EvalErrorType
import com.example.calculator.engine.ExpressionCursorHelper
import com.example.calculator.viewmodel.CalculatorUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCalculatorColors
import kotlinx.coroutines.delay

@Composable
fun CalculatorDisplay(
    state: CalculatorUiState,
    onToggleAngleMode: () -> Unit,
    onEditLastFormula: () -> Unit,
    onSetCursorPosition: (Int) -> Unit,
    onMoveCursorLeft: () -> Unit,
    onMoveCursorRight: () -> Unit,
    compactHeight: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalCalculatorColors.current
    val clipboardManager = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    var showCopiedBadge by remember { mutableStateOf(false) }

    LaunchedEffect(showCopiedBadge) {
        if (showCopiedBadge) {
            delay(1400L)
            showCopiedBadge = false
        }
    }

    val expressionMapping = remember(state.expression) {
        ExpressionCursorHelper.formatWithCursorMapping(state.expression)
    }
    val formattedExpression = expressionMapping.displayText
    val displayCursorOffset = remember(expressionMapping, state.cursorPosition) {
        expressionMapping.rawToDisplayOffset(state.cursorPosition)
    }
    val showCursor = state.expression.isNotEmpty() && !state.justEvaluated

    // Smooth blinking cursor that stays solid immediately after typing or moving
    var isCursorBlinkVisible by remember { mutableStateOf(true) }
    LaunchedEffect(state.expression, state.cursorPosition, showCursor) {
        isCursorBlinkVisible = true
        if (!showCursor) return@LaunchedEffect
        while (true) {
            delay(540L)
            isCursorBlinkVisible = !isCursorBlinkVisible
        }
    }

    val expressionScrollState = rememberScrollState()
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var viewportWidthPx by remember { mutableIntStateOf(0) }

    // Keep the active cursor smoothly scrolled into view when typing or moving left/right
    LaunchedEffect(displayCursorOffset, formattedExpression, textLayoutResult, viewportWidthPx) {
        val layout = textLayoutResult ?: return@LaunchedEffect
        if (state.expression.isEmpty()) {
            expressionScrollState.scrollTo(0)
            return@LaunchedEffect
        }
        val safeOffset = displayCursorOffset.coerceIn(0, layout.layoutInput.text.length)
        val cursorX = layout.getCursorRect(safeOffset).left
        val currentScroll = expressionScrollState.value.toFloat()
        val margin = 48f
        if (viewportWidthPx > 0) {
            val visibleStart = currentScroll + margin
            val visibleEnd = currentScroll + viewportWidthPx - margin
            when {
                cursorX < visibleStart -> {
                    expressionScrollState.animateScrollTo((cursorX - margin).toInt().coerceAtLeast(0))
                }
                cursorX > visibleEnd -> {
                    expressionScrollState.animateScrollTo(
                        (cursorX - viewportWidthPx + margin).toInt().coerceIn(0, expressionScrollState.maxValue)
                    )
                }
            }
        }
    }

    val mainFontSize = remember(formattedExpression.length, compactHeight) {
        val len = formattedExpression.length
        if (compactHeight) {
            when {
                len <= 10 -> 36.sp
                len <= 15 -> 29.sp
                len <= 22 -> 23.sp
                else -> 19.sp
            }
        } else {
            when {
                len <= 9 -> 46.sp
                len <= 14 -> 37.sp
                len <= 20 -> 29.sp
                else -> 23.sp
            }
        }
    }

    val errorMessage = when (state.error) {
        EvalErrorType.DIVIDE_BY_ZERO -> stringResource(R.string.error_divide_by_zero)
        EvalErrorType.DOMAIN -> stringResource(R.string.error_domain)
        EvalErrorType.OVERFLOW -> stringResource(R.string.error_overflow)
        EvalErrorType.SYNTAX -> stringResource(R.string.error_syntax)
        null -> null
    }

    val displayShape = RoundedCornerShape(24.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(displayShape)
            .testTag("calculator_display"),
        shape = displayShape,
        border = BorderStroke(1.dp, colors.displayBorder),
        color = colors.displayBottom
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(colors.displayTop, colors.displayBottom)
                        )
                    )
                    val glowColor = if (state.isScientificMode) {
                        colors.accentScientific.copy(alpha = 0.08f)
                    } else {
                        colors.accentPrimary.copy(alpha = 0.06f)
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor, glowColor.copy(alpha = 0f)),
                            center = Offset(size.width * 0.9f, size.height * 0.1f),
                            radius = size.width * 0.65f
                        )
                    )
                }
                .padding(
                    horizontal = 18.dp,
                    vertical = if (compactHeight) 10.dp else 14.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Status Indicators Row (Angle Mode, Mode Indicator, Edit Last & Copy)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val angleLabel = if (state.angleMode == AngleMode.DEG) {
                        stringResource(R.string.angle_mode_deg)
                    } else {
                        stringResource(R.string.angle_mode_rad)
                    }
                    val angleCd = stringResource(R.string.angle_mode_toggle_cd)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (state.isScientificMode) {
                            colors.scientificActiveBg
                        } else {
                            colors.chromeSurface
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (state.isScientificMode) {
                                colors.accentScientific.copy(alpha = 0.45f)
                            } else {
                                colors.displayBorder
                            }
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .testTag("display_angle_mode_pill")
                            .semantics { contentDescription = "$angleCd: $angleLabel" }
                            .clickable(onClick = onToggleAngleMode)
                    ) {
                        Text(
                            text = angleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.isScientificMode) {
                                colors.accentScientific
                            } else {
                                colors.textSecondary
                            },
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.isScientificMode) colors.accentScientific
                                    else colors.accentPrimary
                                )
                        )
                        Text(
                            text = if (state.isScientificMode) "SCI" else "STD",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }

                    if (state.isSecondFunction && state.isScientificMode) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = colors.accentPrimary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "2ND",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Right-side Quick Actions: Edit Last (when previous breadcrumb is hidden) & Copy
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.previousExpression.isEmpty() && state.lastEvaluatedRawExpression.isNotEmpty()) {
                        val editLastCd = stringResource(R.string.edit_formula_cd)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.chromeSurface,
                            border = BorderStroke(1.dp, colors.displayBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .testTag("edit_last_formula_button")
                                .semantics { contentDescription = editLastCd }
                                .clickable(onClick = onEditLastFormula)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = colors.accentPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(R.string.edit_last_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    val copyValue = state.livePreview ?: formattedExpression.takeIf { state.expression.isNotEmpty() }
                    if (copyValue != null) {
                        val copyCd = stringResource(R.string.copy_result_cd)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .testTag("copy_result_button")
                                .semantics { contentDescription = copyCd }
                                .clickable {
                                    clipboardManager.setText(AnnotatedString(copyValue.replace(",", "")))
                                    showCopiedBadge = true
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (showCopiedBadge) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = if (showCopiedBadge) colors.accentScientific else colors.textSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            if (showCopiedBadge) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.copied_feedback),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accentScientific
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (compactHeight) 4.dp else 8.dp))

            // Previous Expression Breadcrumb (tappable to restore & edit; disappears when typing new formula)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.previousExpression.isNotEmpty(),
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(140))
                ) {
                    val editCd = stringResource(R.string.edit_formula_cd)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.chromeSurface.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, colors.displayBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("edit_previous_formula_pill")
                            .semantics { contentDescription = "$editCd: ${state.previousExpression}" }
                            .clickable(onClick = onEditLastFormula)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = state.previousExpression,
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 13.sp),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End,
                                modifier = Modifier.testTag("previous_expression_text")
                            )
                        }
                    }
                }
            }

            // Primary Active Expression / Result Line with Tap-Anywhere Movable Blinking Cursor
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { viewportWidthPx = it.width }
                    .horizontalScroll(expressionScrollState),
                contentAlignment = Alignment.CenterEnd
            ) {
                val cursorColor = colors.accentPrimary
                Text(
                    text = formattedExpression,
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = if (state.justEvaluated) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = mainFontSize,
                        lineHeight = mainFontSize * 1.15f,
                        letterSpacing = (-0.8).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (state.error != null) colors.errorText else colors.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.End,
                    onTextLayout = { textLayoutResult = it },
                    modifier = Modifier
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .pointerInput(expressionMapping, state.expression) {
                            detectTapGestures { tapOffset ->
                                val layout = textLayoutResult ?: return@detectTapGestures
                                if (state.expression.isEmpty()) return@detectTapGestures
                                val tappedDisplayIdx = layout.getOffsetForPosition(tapOffset)
                                val rawIdx = expressionMapping.displayToRawOffset(tappedDisplayIdx)
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetCursorPosition(rawIdx)
                            }
                        }
                        .drawWithContent {
                            drawContent()
                            if (showCursor && isCursorBlinkVisible) {
                                val layout = textLayoutResult ?: return@drawWithContent
                                val safeOffset = displayCursorOffset.coerceIn(0, layout.layoutInput.text.length)
                                val rect = layout.getCursorRect(safeOffset)
                                val caretWidthPx = 2.5.dp.toPx()
                                val caretX = (rect.left - caretWidthPx / 2f)
                                    .coerceIn(0f, (size.width - caretWidthPx).coerceAtLeast(0f))
                                val verticalInset = rect.height * 0.12f
                                drawRoundRect(
                                    color = cursorColor,
                                    topLeft = Offset(caretX, rect.top + verticalInset),
                                    size = Size(caretWidthPx, (rect.height - verticalInset * 2f).coerceAtLeast(8f)),
                                    cornerRadius = CornerRadius(caretWidthPx / 2f, caretWidthPx / 2f)
                                )
                            }
                        }
                        .testTag("main_display_text")
                )
            }

            Spacer(modifier = Modifier.height(if (compactHeight) 4.dp else 6.dp))

            // Bottom Row: Precision Cursor Step Buttons (left) + Live Preview / Error (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cursor Left / Right Nudge Controls
                if (state.expression.isNotEmpty()) {
                    val canMoveLeft = state.justEvaluated || state.cursorPosition > 0
                    val canMoveRight = !state.justEvaluated && state.cursorPosition < state.expression.length
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CursorStepButton(
                            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescriptionText = stringResource(R.string.cursor_move_left_cd),
                            enabled = canMoveLeft,
                            testTag = "cursor_left_button",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onMoveCursorLeft()
                            }
                        )
                        CursorStepButton(
                            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescriptionText = stringResource(R.string.cursor_move_right_cd),
                            enabled = canMoveRight,
                            testTag = "cursor_right_button",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onMoveCursorRight()
                            }
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                // Live Preview OR Error Indicator
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    AnimatedContent(
                        targetState = Pair(errorMessage, state.livePreview),
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                        label = "preview_or_error"
                    ) { (err, preview) ->
                        when {
                            err != null -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.testTag("display_error_text")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = colors.errorText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.errorText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            preview != null -> {
                                Text(
                                    text = "= $preview",
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = if (compactHeight) 17.sp else 20.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("live_preview_text")
                                )
                            }
                            else -> {
                                Spacer(modifier = Modifier.height(1.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CursorStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescriptionText: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = LocalCalculatorColors.current
    val shape = RoundedCornerShape(8.dp)

    Surface(
        shape = shape,
        color = if (enabled) colors.chromeSurface else colors.chromeSurface.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) colors.displayBorder else colors.displayBorder.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .size(width = 36.dp, height = 28.dp)
            .clip(shape)
            .testTag(testTag)
            .semantics { contentDescription = contentDescriptionText }
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) colors.textPrimary else colors.textSecondary.copy(alpha = 0.35f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
