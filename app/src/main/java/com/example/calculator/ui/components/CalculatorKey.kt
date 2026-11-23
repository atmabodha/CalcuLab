package com.example.calculator.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCalculatorColors
import com.example.ui.theme.SpaceGroteskFontFamily

enum class KeyRole {
    DIGIT,
    OPERATOR,
    SCIENTIFIC,
    SCIENTIFIC_ACTIVE,
    CONTROL,
    EQUALS
}

@Composable
fun CalculatorKey(
    label: String,
    role: KeyRole,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescriptionText: String = label,
    icon: ImageVector? = null,
    fontSize: TextUnit = 24.sp,
    cornerRadius: Dp = 18.dp,
    useMonospace: Boolean = false
) {
    val colors = LocalCalculatorColors.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "key_press_scale"
    )

    val targetContainerColor = when (role) {
        KeyRole.DIGIT -> colors.digitKeyBg
        KeyRole.OPERATOR -> colors.operatorKeyBg
        KeyRole.SCIENTIFIC -> colors.scientificKeyBg
        KeyRole.SCIENTIFIC_ACTIVE -> colors.scientificActiveBg
        KeyRole.CONTROL -> colors.controlKeyBg
        KeyRole.EQUALS -> colors.equalsKeyBg
    }

    val targetContentColor = when (role) {
        KeyRole.DIGIT -> colors.digitKeyText
        KeyRole.OPERATOR -> colors.operatorKeyText
        KeyRole.SCIENTIFIC -> colors.scientificKeyText
        KeyRole.SCIENTIFIC_ACTIVE -> colors.scientificActiveText
        KeyRole.CONTROL -> colors.controlKeyText
        KeyRole.EQUALS -> colors.equalsKeyText
    }

    val borderColor: Color? = when (role) {
        KeyRole.DIGIT -> colors.digitKeyBorder
        KeyRole.OPERATOR -> colors.operatorKeyBorder
        KeyRole.SCIENTIFIC -> colors.scientificKeyBorder
        KeyRole.SCIENTIFIC_ACTIVE -> colors.accentScientific.copy(alpha = 0.7f)
        KeyRole.CONTROL -> colors.controlKeyBorder
        KeyRole.EQUALS -> null
    }

    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = tween(durationMillis = 150),
        label = "key_bg_color"
    )
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = tween(durationMillis = 150),
        label = "key_fg_color"
    )

    val shape = RoundedCornerShape(cornerRadius)

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .testTag(testTag)
            .semantics { contentDescription = contentDescriptionText }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = contentColor.copy(alpha = 0.25f)),
                role = Role.Button,
                onClick = {
                    val feedback = if (role == KeyRole.EQUALS || role == KeyRole.CONTROL) {
                        HapticFeedbackType.LongPress
                    } else {
                        HapticFeedbackType.TextHandleMove
                    }
                    haptics.performHapticFeedback(feedback)
                    onClick()
                }
            ),
        shape = shape,
        color = containerColor,
        border = borderColor?.let { BorderStroke(1.dp, it) },
        tonalElevation = if (role == KeyRole.EQUALS) 4.dp else 1.dp,
        shadowElevation = if (role == KeyRole.EQUALS) 3.dp else 0.dp
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Text(
                    text = label,
                    style = TextStyle(
                        fontFamily = if (useMonospace) JetBrainsMonoFontFamily else SpaceGroteskFontFamily,
                        fontWeight = when (role) {
                            KeyRole.EQUALS, KeyRole.OPERATOR -> FontWeight.Bold
                            KeyRole.SCIENTIFIC, KeyRole.SCIENTIFIC_ACTIVE -> FontWeight.SemiBold
                            else -> FontWeight.Medium
                        },
                        fontSize = fontSize,
                        fontFeatureSettings = "tnum"
                    ),
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible
                )
            }
        }
    }
}
