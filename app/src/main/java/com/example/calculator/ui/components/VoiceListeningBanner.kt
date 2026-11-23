package com.example.calculator.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.calculator.viewmodel.VoiceUiState
import com.example.calculator.voice.VoiceAlternative
import com.example.calculator.voice.VoiceErrorType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCalculatorColors

@Composable
fun VoiceListeningBanner(
    voiceState: VoiceUiState,
    onStopListening: () -> Unit,
    onSelectAlternative: (VoiceAlternative) -> Unit,
    onDismissStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCalculatorColors.current
    val hasHeardSummary = !voiceState.isListening &&
        voiceState.statusError == null &&
        voiceState.unrecognizedTranscript == null &&
        voiceState.lastHeardTranscript.isNotEmpty()

    val hasBanner = voiceState.isListening ||
        voiceState.statusError != null ||
        voiceState.unrecognizedTranscript != null ||
        hasHeardSummary

    AnimatedVisibility(
        visible = hasBanner,
        enter = expandVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) + fadeIn(tween(180)),
        exit = shrinkVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            )
        ) + fadeOut(tween(140)),
        modifier = modifier.fillMaxWidth()
    ) {
        val isErrorBanner = !voiceState.isListening &&
            (voiceState.statusError != null || voiceState.unrecognizedTranscript != null)

        val borderColor = when {
            voiceState.isListening -> colors.accentPrimary.copy(alpha = 0.65f)
            hasHeardSummary -> colors.displayBorder
            voiceState.statusError == VoiceErrorType.MODEL_DOWNLOADING -> colors.accentScientific.copy(alpha = 0.5f)
            else -> colors.errorText.copy(alpha = 0.45f)
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.chromeSurface,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_status_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = if (hasHeardSummary) 7.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    voiceState.isListening -> VoiceLevelVisualizer(level = voiceState.audioLevel)
                    hasHeardSummary -> Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = colors.accentScientific,
                        modifier = Modifier.size(16.dp)
                    )
                    else -> Icon(
                        imageVector = if (voiceState.statusError == VoiceErrorType.MODEL_DOWNLOADING) {
                            Icons.Rounded.GraphicEq
                        } else {
                            Icons.Rounded.Info
                        },
                        contentDescription = null,
                        tint = if (voiceState.statusError == VoiceErrorType.MODEL_DOWNLOADING) {
                            colors.accentScientific
                        } else {
                            colors.errorText
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    when {
                        voiceState.isListening -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = colors.scientificActiveBg
                                ) {
                                    Text(
                                        text = stringResource(R.string.voice_offline_badge),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = colors.accentScientific,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (voiceState.partialFormulaPreview.isNotEmpty()) {
                                    Text(
                                        text = voiceState.partialFormulaPreview,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = colors.accentPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = if (voiceState.partialTranscript.isNotEmpty()) {
                                    "“${voiceState.partialTranscript}”"
                                } else {
                                    stringResource(R.string.voice_listening_prompt)
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                color = colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("voice_transcript_text")
                            )
                        }
                        hasHeardSummary -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.voice_heard_label,
                                        voiceState.lastHeardTranscript
                                    ),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    modifier = Modifier.testTag("voice_heard_text")
                                )
                                voiceState.alternatives.forEachIndexed { idx, alt ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = colors.scientificActiveBg,
                                        border = BorderStroke(1.dp, colors.accentScientific.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .testTag("voice_alt_chip_$idx")
                                            .clickable { onSelectAlternative(alt) }
                                    ) {
                                        Text(
                                            text = alt.displayExpression,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = colors.accentScientific,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                        isErrorBanner -> {
                            val message = when {
                                voiceState.unrecognizedTranscript != null -> stringResource(
                                    R.string.voice_parse_error,
                                    voiceState.unrecognizedTranscript
                                )
                                voiceState.statusError == VoiceErrorType.PERMISSION_DENIED ->
                                    stringResource(R.string.voice_permission_denied)
                                voiceState.statusError == VoiceErrorType.UNAVAILABLE ->
                                    stringResource(R.string.voice_unavailable)
                                voiceState.statusError == VoiceErrorType.TIMEOUT ->
                                    stringResource(R.string.voice_timeout)
                                voiceState.statusError == VoiceErrorType.MODEL_DOWNLOADING ->
                                    stringResource(R.string.voice_model_downloading)
                                else -> stringResource(R.string.voice_no_match)
                            }
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                color = colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("voice_error_text")
                            )
                        }
                    }
                }

                if (voiceState.isListening) {
                    val stopCd = stringResource(R.string.voice_stop_cd)
                    Surface(
                        shape = CircleShape,
                        color = colors.accentPrimary,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .testTag("voice_stop_button")
                            .semantics { contentDescription = stopCd }
                            .clickable(onClick = onStopListening)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                tint = colors.equalsKeyText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    val dismissCd = stringResource(R.string.voice_dismiss_cd)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .testTag("voice_dismiss_button")
                            .semantics { contentDescription = dismissCd }
                            .clickable(onClick = onDismissStatus)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceLevelVisualizer(level: Float) {
    val colors = LocalCalculatorColors.current
    val multipliers = listOf(0.55f, 0.9f, 1.0f, 0.8f, 0.5f)

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(26.dp)
    ) {
        multipliers.forEachIndexed { idx, mult ->
            val targetHeight = (6f + (level.coerceIn(0.08f, 1f) * 18f * mult)).dp
            val animatedHeight by animateDpAsState(
                targetValue = targetHeight,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "voice_bar_$idx"
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(animatedHeight)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (idx == 2) colors.accentPrimary else colors.accentScientific)
            )
        }
    }
}
