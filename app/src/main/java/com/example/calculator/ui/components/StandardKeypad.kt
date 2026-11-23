package com.example.calculator.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.calculator.viewmodel.CalculatorAction

@Composable
fun StandardKeypad(
    onAction: (CalculatorAction) -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
    spacing: Dp = 10.dp
) {
    val digitFontSize = if (compact) 22.sp else 27.sp
    val opFontSize = if (compact) 23.sp else 28.sp
    val ctrlFontSize = if (compact) 18.sp else 21.sp
    val cornerRadius = if (compact) 16.dp else 20.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("standard_keypad"),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        // Row 1: AC, ±, %, ÷
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            CalculatorKey(
                label = stringResource(R.string.key_clear_all),
                role = KeyRole.CONTROL,
                testTag = "key_ac",
                contentDescriptionText = "All clear",
                fontSize = ctrlFontSize,
                cornerRadius = cornerRadius,
                onClick = { onAction(CalculatorAction.ClearAll) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            CalculatorKey(
                label = "±",
                role = KeyRole.OPERATOR,
                testTag = "key_toggle_sign",
                contentDescriptionText = "Toggle plus or minus sign",
                fontSize = opFontSize,
                cornerRadius = cornerRadius,
                onClick = { onAction(CalculatorAction.ToggleSign) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            CalculatorKey(
                label = "%",
                role = KeyRole.OPERATOR,
                testTag = "key_percent",
                contentDescriptionText = "Percent",
                fontSize = ctrlFontSize,
                cornerRadius = cornerRadius,
                onClick = { onAction(CalculatorAction.Percent) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            CalculatorKey(
                label = "÷",
                role = KeyRole.OPERATOR,
                testTag = "key_divide",
                contentDescriptionText = "Divide",
                fontSize = opFontSize,
                cornerRadius = cornerRadius,
                onClick = { onAction(CalculatorAction.BinaryOperator("÷")) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // Row 2: 7, 8, 9, ×
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            DigitRowKeys(
                digits = listOf('7', '8', '9'),
                fontSize = digitFontSize,
                cornerRadius = cornerRadius,
                onAction = onAction
            )
            CalculatorKey(
                label = "×",
                role = KeyRole.OPERATOR,
                testTag = "key_multiply",
                contentDescriptionText = "Multiply",
                fontSize = opFontSize,
                cornerRadius = cornerRadius,
                onClick = { onAction(CalculatorAction.BinaryOperator("×")) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // Row 3: 4, 5, 6, −
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            DigitRowKeys(
                digits = listOf('4', '5', '6'),
                fontSize = digitFontSize,
                cornerRadius = cornerRadius,
                onAction = onAction
            )
            CalculatorKey(
                label = "−",
                role = KeyRole.OPERATOR,
                testTag = "key_subtract",
                contentDescriptionText = "Subtract",
                fontSize = opFontSize,
                cornerRadius = cornerRadius,
                onClick = { onAction(CalculatorAction.BinaryOperator("−")) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // Row 4: 1, 2, 3, +
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            DigitRowKeys(
                digits = listOf('1', '2', '3'),
                fontSize = digitFontSize,
                cornerRadius = cornerRadius,
                onAction = onAction
            )
            CalculatorKey(
                label = "+",
                role = KeyRole.OPERATOR,
                testTag = "key_add",
                contentDescriptionText = "Add",
                fontSize = opFontSize,
                cornerRadius = cornerRadius,
                onClick = { onAction(CalculatorAction.BinaryOperator("+")) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // Row 5: 0, ., ⌫, =
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            CalculatorKey(
                label = "0",
                role = KeyRole.DIGIT,
                testTag = "key_digit_0",
                contentDescriptionText = "0",
                fontSize = digitFontSize,
                cornerRadius = cornerRadius,
                useMonospace = true,
                onClick = { onAction(CalculatorAction.Digit('0')) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            CalculatorKey(
                label = ".",
                role = KeyRole.DIGIT,
                testTag = "key_decimal",
                contentDescriptionText = "Decimal point",
                fontSize = opFontSize,
                cornerRadius = cornerRadius,
                useMonospace = true,
                onClick = { onAction(CalculatorAction.Decimal) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            CalculatorKey(
                label = "⌫",
                role = KeyRole.DIGIT,
                testTag = "key_backspace",
                contentDescriptionText = stringResource(R.string.key_backspace_cd),
                icon = Icons.AutoMirrored.Rounded.Backspace,
                cornerRadius = cornerRadius,
                onClick = { onAction(CalculatorAction.Backspace) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            CalculatorKey(
                label = "=",
                role = KeyRole.EQUALS,
                testTag = "key_equals",
                contentDescriptionText = stringResource(R.string.key_equals_cd),
                fontSize = opFontSize,
                cornerRadius = cornerRadius,
                onClick = { onAction(CalculatorAction.Evaluate) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.DigitRowKeys(
    digits: List<Char>,
    fontSize: androidx.compose.ui.unit.TextUnit,
    cornerRadius: Dp,
    onAction: (CalculatorAction) -> Unit
) {
    for (digit in digits) {
        CalculatorKey(
            label = digit.toString(),
            role = KeyRole.DIGIT,
            testTag = "key_digit_$digit",
            contentDescriptionText = digit.toString(),
            fontSize = fontSize,
            cornerRadius = cornerRadius,
            useMonospace = true,
            onClick = { onAction(CalculatorAction.Digit(digit)) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}
