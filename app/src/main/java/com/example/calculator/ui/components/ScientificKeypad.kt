package com.example.calculator.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.calculator.engine.AngleMode
import com.example.calculator.viewmodel.CalculatorAction

@Composable
fun ScientificKeypad(
    isSecondFunction: Boolean,
    angleMode: AngleMode,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier,
    rowHeight: Dp = 48.dp,
    spacing: Dp = 7.dp
) {
    val angleLabel = if (angleMode == AngleMode.DEG) {
        stringResource(R.string.angle_mode_deg)
    } else {
        stringResource(R.string.angle_mode_rad)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("scientific_keypad"),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        // Row 1: 2nd, sin/sin⁻¹, cos/cos⁻¹, tan/tan⁻¹, DEG/RAD
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            CalculatorKey(
                label = stringResource(R.string.key_second),
                role = if (isSecondFunction) KeyRole.SCIENTIFIC_ACTIVE else KeyRole.SCIENTIFIC,
                testTag = "key_second",
                contentDescriptionText = "Second inverse functions",
                fontSize = 14.sp,
                cornerRadius = 14.dp,
                onClick = { onAction(CalculatorAction.ToggleSecond) },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = if (isSecondFunction) "sin⁻¹" else "sin",
                role = KeyRole.SCIENTIFIC,
                testTag = if (isSecondFunction) "key_asin" else "key_sin",
                contentDescriptionText = if (isSecondFunction) "Inverse sine" else "Sine",
                fontSize = 14.sp,
                cornerRadius = 14.dp,
                onClick = {
                    onAction(
                        CalculatorAction.Function(if (isSecondFunction) "sin⁻¹(" else "sin(")
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = if (isSecondFunction) "cos⁻¹" else "cos",
                role = KeyRole.SCIENTIFIC,
                testTag = if (isSecondFunction) "key_acos" else "key_cos",
                contentDescriptionText = if (isSecondFunction) "Inverse cosine" else "Cosine",
                fontSize = 14.sp,
                cornerRadius = 14.dp,
                onClick = {
                    onAction(
                        CalculatorAction.Function(if (isSecondFunction) "cos⁻¹(" else "cos(")
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = if (isSecondFunction) "tan⁻¹" else "tan",
                role = KeyRole.SCIENTIFIC,
                testTag = if (isSecondFunction) "key_atan" else "key_tan",
                contentDescriptionText = if (isSecondFunction) "Inverse tangent" else "Tangent",
                fontSize = 14.sp,
                cornerRadius = 14.dp,
                onClick = {
                    onAction(
                        CalculatorAction.Function(if (isSecondFunction) "tan⁻¹(" else "tan(")
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = angleLabel,
                role = KeyRole.SCIENTIFIC_ACTIVE,
                testTag = "key_angle_mode",
                contentDescriptionText = stringResource(R.string.angle_mode_toggle_cd),
                fontSize = 13.sp,
                cornerRadius = 14.dp,
                onClick = { onAction(CalculatorAction.ToggleAngleMode) },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
        }

        // Row 2: ln/eˣ, log/10ˣ, exp/2ˣ, √/∛, x²/x³
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            CalculatorKey(
                label = if (isSecondFunction) "eˣ" else "ln",
                role = KeyRole.SCIENTIFIC,
                testTag = if (isSecondFunction) "key_e_pow" else "key_ln",
                contentDescriptionText = if (isSecondFunction) "e to the power x" else "Natural logarithm",
                fontSize = 14.sp,
                cornerRadius = 14.dp,
                onClick = {
                    onAction(
                        if (isSecondFunction) CalculatorAction.EPower else CalculatorAction.Function("ln(")
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = if (isSecondFunction) "10ˣ" else "log",
                role = KeyRole.SCIENTIFIC,
                testTag = if (isSecondFunction) "key_10_pow" else "key_log",
                contentDescriptionText = if (isSecondFunction) "10 to the power x" else "Base 10 logarithm",
                fontSize = 14.sp,
                cornerRadius = 14.dp,
                onClick = {
                    onAction(
                        if (isSecondFunction) CalculatorAction.TenPower else CalculatorAction.Function("log(")
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = if (isSecondFunction) "2ˣ" else "exp",
                role = KeyRole.SCIENTIFIC,
                testTag = if (isSecondFunction) "key_2_pow" else "key_exp",
                contentDescriptionText = if (isSecondFunction) "2 to the power x" else "Exponential function",
                fontSize = 14.sp,
                cornerRadius = 14.dp,
                onClick = {
                    onAction(
                        if (isSecondFunction) CalculatorAction.TwoPower else CalculatorAction.Function("exp(")
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = if (isSecondFunction) "∛" else "√",
                role = KeyRole.SCIENTIFIC,
                testTag = if (isSecondFunction) "key_cbrt" else "key_sqrt",
                contentDescriptionText = if (isSecondFunction) "Cube root" else "Square root",
                fontSize = 17.sp,
                cornerRadius = 14.dp,
                onClick = {
                    onAction(
                        CalculatorAction.Function(if (isSecondFunction) "∛(" else "√(")
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = if (isSecondFunction) "x³" else "x²",
                role = KeyRole.SCIENTIFIC,
                testTag = if (isSecondFunction) "key_cube" else "key_square",
                contentDescriptionText = if (isSecondFunction) "Cube" else "Square",
                fontSize = 15.sp,
                cornerRadius = 14.dp,
                onClick = {
                    onAction(
                        if (isSecondFunction) CalculatorAction.Cube else CalculatorAction.Square
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
        }

        // Row 3: (, ), xʸ, 1/x, x!
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            CalculatorKey(
                label = "(",
                role = KeyRole.SCIENTIFIC,
                testTag = "key_open_paren",
                contentDescriptionText = "Open parenthesis",
                fontSize = 16.sp,
                cornerRadius = 14.dp,
                useMonospace = true,
                onClick = { onAction(CalculatorAction.OpenParen) },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = ")",
                role = KeyRole.SCIENTIFIC,
                testTag = "key_close_paren",
                contentDescriptionText = "Close parenthesis",
                fontSize = 16.sp,
                cornerRadius = 14.dp,
                useMonospace = true,
                onClick = { onAction(CalculatorAction.CloseParen) },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = "xʸ",
                role = KeyRole.SCIENTIFIC,
                testTag = "key_power",
                contentDescriptionText = "Power",
                fontSize = 15.sp,
                cornerRadius = 14.dp,
                onClick = { onAction(CalculatorAction.BinaryOperator("^")) },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = "1/x",
                role = KeyRole.SCIENTIFIC,
                testTag = "key_reciprocal",
                contentDescriptionText = "Reciprocal",
                fontSize = 14.sp,
                cornerRadius = 14.dp,
                onClick = { onAction(CalculatorAction.Reciprocal) },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = "x!",
                role = KeyRole.SCIENTIFIC,
                testTag = "key_factorial",
                contentDescriptionText = "Factorial",
                fontSize = 15.sp,
                cornerRadius = 14.dp,
                onClick = { onAction(CalculatorAction.Factorial) },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
        }

        // Row 4: π, e, |x|, EE, Ans
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            CalculatorKey(
                label = "π",
                role = KeyRole.SCIENTIFIC,
                testTag = "key_pi",
                contentDescriptionText = "Pi",
                fontSize = 17.sp,
                cornerRadius = 14.dp,
                onClick = { onAction(CalculatorAction.Constant("π")) },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = "e",
                role = KeyRole.SCIENTIFIC,
                testTag = "key_euler",
                contentDescriptionText = "Euler number e",
                fontSize = 16.sp,
                cornerRadius = 14.dp,
                onClick = { onAction(CalculatorAction.Constant("e")) },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = "|x|",
                role = KeyRole.SCIENTIFIC,
                testTag = "key_abs",
                contentDescriptionText = "Absolute value",
                fontSize = 14.sp,
                cornerRadius = 14.dp,
                onClick = { onAction(CalculatorAction.Function("abs(")) },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = "EE",
                role = KeyRole.SCIENTIFIC,
                testTag = "key_ee",
                contentDescriptionText = "Scientific notation exponent",
                fontSize = 14.sp,
                cornerRadius = 14.dp,
                onClick = { onAction(CalculatorAction.ExponentTen) },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
            CalculatorKey(
                label = stringResource(R.string.key_ans),
                role = KeyRole.SCIENTIFIC,
                testTag = "key_ans",
                contentDescriptionText = "Previous answer",
                fontSize = 14.sp,
                cornerRadius = 14.dp,
                onClick = { onAction(CalculatorAction.Ans) },
                modifier = Modifier
                    .weight(1f)
                    .height(rowHeight)
            )
        }
    }
}
