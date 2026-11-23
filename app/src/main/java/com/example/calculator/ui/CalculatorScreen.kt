package com.example.calculator.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.calculator.ui.components.BillScannerBottomSheet
import com.example.calculator.ui.components.CalculatorDisplay
import com.example.calculator.ui.components.HistoryBottomSheet
import com.example.calculator.ui.components.ScientificKeypad
import com.example.calculator.ui.components.StandardKeypad
import com.example.calculator.ui.components.VoiceListeningBanner
import com.example.calculator.viewmodel.CalculatorAction
import com.example.calculator.viewmodel.CalculatorUiState
import com.example.calculator.voice.LocalVoiceRecognizer
import com.example.calculator.voice.VoiceErrorType
import com.example.calculator.voice.VoiceRecognitionEvent
import com.example.ui.theme.LocalCalculatorColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun CalculatorScreen(
    state: CalculatorUiState,
    onAction: (CalculatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCalculatorColors.current
    val context = LocalContext.current
    val latestOnAction by rememberUpdatedState(onAction)

    val voiceRecognizer = remember(context) {
        LocalVoiceRecognizer(context) { event ->
            when (event) {
                VoiceRecognitionEvent.Ready -> latestOnAction(CalculatorAction.VoiceListeningStarted)
                is VoiceRecognitionEvent.AudioLevel -> latestOnAction(CalculatorAction.VoiceAudioLevelChanged(event.level))
                is VoiceRecognitionEvent.PartialTranscript -> latestOnAction(CalculatorAction.VoicePartialTranscript(event.text))
                is VoiceRecognitionEvent.FinalTranscript -> latestOnAction(CalculatorAction.VoiceFinalResults(event.candidates))
                is VoiceRecognitionEvent.Error -> latestOnAction(CalculatorAction.VoiceError(event.errorType))
            }
        }
    }

    DisposableEffect(voiceRecognizer) {
        onDispose {
            voiceRecognizer.release()
        }
    }

    val startVoiceCapture = remember(voiceRecognizer) {
        {
            latestOnAction(CalculatorAction.VoiceListeningStarted)
            voiceRecognizer.startListening()
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            latestOnAction(CalculatorAction.VoiceError(VoiceErrorType.PERMISSION_DENIED))
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val cameraPermissionDeniedText = stringResource(R.string.bill_camera_permission_denied)
    val imageLoadErrorText = stringResource(R.string.bill_image_load_error)
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }

    val decodeAndAnalyzeUri: (Uri) -> Unit = { uri ->
        coroutineScope.launch {
            val decoded = withContext(Dispatchers.IO) {
                decodeScaledBitmap(context, uri)
            }
            if (decoded != null) {
                latestOnAction(CalculatorAction.AnalyzeBillBitmap(decoded))
            } else {
                latestOnAction(CalculatorAction.BillScannerError(imageLoadErrorText))
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriStr = pendingCameraUriString
        pendingCameraUriString = null
        if (success && uriStr != null) {
            decodeAndAnalyzeUri(Uri.parse(uriStr))
        }
    }

    val launchCameraCapture: () -> Unit = {
        try {
            val billsDir = File(context.cacheDir, "bills").apply { mkdirs() }
            val photoFile = File(billsDir, "bill_${System.currentTimeMillis()}.jpg")
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingCameraUriString = contentUri.toString()
            takePictureLauncher.launch(contentUri)
        } catch (_: Exception) {
            pendingCameraUriString = null
            latestOnAction(CalculatorAction.BillScannerError(cameraPermissionDeniedText))
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            latestOnAction(CalculatorAction.BillScannerError(cameraPermissionDeniedText))
        }
    }

    val onTakeBillPhotoClick: () -> Unit = {
        val hasCameraPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCameraPermission) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            decodeAndAnalyzeUri(uri)
        }
    }

    val onUploadBillPhotoClick: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val onVoiceButtonClick: () -> Unit = {
        if (state.voice.isListening) {
            voiceRecognizer.stopListening()
            onAction(CalculatorAction.VoiceListeningStopped)
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                startVoiceCapture()
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.canvasBackground,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWideLayout = maxWidth >= 640.dp
            val isCompactHeight = maxHeight < 700.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isWideLayout) 960.dp else 560.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (state.isScientificMode && !isWideLayout) 8.dp else 11.dp)
            ) {
                // Top Precision Header Bar
                TopInstrumentBar(
                    isDarkTheme = state.isDarkTheme,
                    hasHistory = state.history.isNotEmpty(),
                    onOpenHistory = { onAction(CalculatorAction.OpenHistory) },
                    onToggleTheme = { onAction(CalculatorAction.ToggleTheme) }
                )

                // Recessed Instrument Display
                CalculatorDisplay(
                    state = state,
                    onToggleAngleMode = { onAction(CalculatorAction.ToggleAngleMode) },
                    onEditLastFormula = { onAction(CalculatorAction.EditLastFormula) },
                    onSetCursorPosition = { onAction(CalculatorAction.SetCursorPosition(it)) },
                    onMoveCursorLeft = { onAction(CalculatorAction.MoveCursorLeft) },
                    onMoveCursorRight = { onAction(CalculatorAction.MoveCursorRight) },
                    compactHeight = isCompactHeight || (state.isScientificMode && !isWideLayout),
                    modifier = Modifier.weight(
                        weight = when {
                            isWideLayout -> 0.30f
                            state.isScientificMode -> 0.24f
                            else -> 0.33f
                        },
                        fill = true
                    )
                )

                // Offline Voice Live Listening / Status Banner
                VoiceListeningBanner(
                    voiceState = state.voice,
                    onStopListening = {
                        voiceRecognizer.stopListening()
                        onAction(CalculatorAction.VoiceListeningStopped)
                    },
                    onSelectAlternative = { alt ->
                        onAction(CalculatorAction.SelectVoiceAlternative(alt))
                    },
                    onDismissStatus = { onAction(CalculatorAction.DismissVoiceStatus) }
                )

                // Prominent Mode Switcher (Standard / Scientific Toggle) + Camera Bill & Voice Mic Buttons
                ModeAndVoiceStrip(
                    isScientificMode = state.isScientificMode,
                    isVoiceListening = state.voice.isListening,
                    isBillScannerOpen = state.billScanner.isSheetOpen,
                    onSelectMode = { enabled -> onAction(CalculatorAction.SetScientific(enabled)) },
                    onToggleScientific = { onAction(CalculatorAction.ToggleScientific) },
                    onCameraBillClick = { onAction(CalculatorAction.OpenBillScanner) },
                    onVoiceClick = onVoiceButtonClick
                )

                // Adaptive Keypad Region
                if (isWideLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.70f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AnimatedVisibility(
                            visible = state.isScientificMode,
                            enter = expandHorizontally(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) + fadeIn(tween(200)),
                            exit = shrinkHorizontally(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ) + fadeOut(tween(150)),
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight()
                        ) {
                            ScientificKeypad(
                                isSecondFunction = state.isSecondFunction,
                                angleMode = state.angleMode,
                                onAction = onAction,
                                rowHeight = 56.dp,
                                spacing = 8.dp,
                                modifier = Modifier.fillMaxHeight()
                            )
                        }

                        StandardKeypad(
                            onAction = onAction,
                            compact = isCompactHeight,
                            spacing = 10.dp,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(if (state.isScientificMode) 0.76f else 0.67f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimatedVisibility(
                            visible = state.isScientificMode,
                            enter = expandVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) + fadeIn(tween(200)),
                            exit = shrinkVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ) + fadeOut(tween(150))
                        ) {
                            ScientificKeypad(
                                isSecondFunction = state.isSecondFunction,
                                angleMode = state.angleMode,
                                onAction = onAction,
                                rowHeight = if (isCompactHeight) 44.dp else 48.dp,
                                spacing = 6.dp
                            )
                        }

                        StandardKeypad(
                            onAction = onAction,
                            compact = state.isScientificMode || isCompactHeight,
                            spacing = if (state.isScientificMode) 7.dp else 10.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (state.isHistorySheetOpen) {
        HistoryBottomSheet(
            history = state.history,
            onDismiss = { onAction(CalculatorAction.CloseHistory) },
            onEditFormula = { onAction(CalculatorAction.EditHistoryFormula(it)) },
            onSelectResult = { onAction(CalculatorAction.SelectHistoryItem(it)) },
            onClearHistory = { onAction(CalculatorAction.ClearHistory) }
        )
    }

    if (state.billScanner.isSheetOpen) {
        BillScannerBottomSheet(
            billState = state.billScanner,
            onDismiss = { onAction(CalculatorAction.CloseBillScanner) },
            onSelectEngine = { onAction(CalculatorAction.SelectBillScannerEngine(it)) },
            onRetryScan = { onAction(CalculatorAction.RetryBillScan) },
            onTakePhoto = onTakeBillPhotoClick,
            onUploadPhoto = onUploadBillPhotoClick,
            onToggleItem = { onAction(CalculatorAction.ToggleBillItem(it)) },
            onAddItem = { name, price -> onAction(CalculatorAction.AddBillItem(name, price)) },
            onRemoveItem = { onAction(CalculatorAction.RemoveBillItem(it)) },
            onSendFormulaToCalculator = { onAction(CalculatorAction.SendBillFormulaToCalculator) },
            onSendTotalToCalculator = { onAction(CalculatorAction.SendBillTotalToCalculator) }
        )
    }
}

@Composable
private fun TopInstrumentBar(
    isDarkTheme: Boolean,
    hasHistory: Boolean,
    onOpenHistory: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val colors = LocalCalculatorColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(colors.accentPrimary)
            )
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                ),
                color = colors.textPrimary
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier.testTag("history_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.history_open_cd),
                        tint = colors.textSecondary
                    )
                }
                if (hasHistory) {
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp, end = 10.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colors.accentPrimary)
                    )
                }
            }

            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("theme_toggle_button")
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = stringResource(R.string.theme_toggle_cd),
                    tint = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun ModeAndVoiceStrip(
    isScientificMode: Boolean,
    isVoiceListening: Boolean,
    isBillScannerOpen: Boolean,
    onSelectMode: (Boolean) -> Unit,
    onToggleScientific: () -> Unit,
    onCameraBillClick: () -> Unit,
    onVoiceClick: () -> Unit
) {
    val colors = LocalCalculatorColors.current
    val haptics = LocalHapticFeedback.current
    val toggleCd = stringResource(R.string.toggle_scientific_cd)
    val cameraCd = stringResource(R.string.bill_camera_button_cd)
    val voiceCd = if (isVoiceListening) {
        stringResource(R.string.voice_stop_cd)
    } else {
        stringResource(R.string.voice_button_cd)
    }

    val cameraBg by animateColorAsState(
        targetValue = if (isBillScannerOpen) colors.accentScientific else colors.chromeSurface,
        animationSpec = tween(180),
        label = "camera_btn_bg"
    )
    val cameraIconTint by animateColorAsState(
        targetValue = if (isBillScannerOpen) colors.equalsKeyText else colors.accentScientific,
        animationSpec = tween(180),
        label = "camera_btn_tint"
    )

    val voiceBg by animateColorAsState(
        targetValue = if (isVoiceListening) colors.accentPrimary else colors.chromeSurface,
        animationSpec = tween(180),
        label = "voice_btn_bg"
    )
    val voiceIconTint by animateColorAsState(
        targetValue = if (isVoiceListening) colors.equalsKeyText else colors.accentPrimary,
        animationSpec = tween(180),
        label = "voice_btn_tint"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(16.dp),
            color = colors.chromeSurface,
            border = BorderStroke(1.dp, colors.displayBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModeSegmentPill(
                    label = stringResource(R.string.mode_standard),
                    icon = Icons.Rounded.Calculate,
                    selected = !isScientificMode,
                    accentColor = colors.accentPrimary,
                    testTag = "standard_mode_button",
                    contentDescriptionText = stringResource(R.string.mode_standard),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectMode(false)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                ModeSegmentPill(
                    label = stringResource(R.string.mode_scientific),
                    icon = Icons.Rounded.Functions,
                    selected = isScientificMode,
                    accentColor = colors.accentScientific,
                    testTag = "scientific_toggle_button",
                    contentDescriptionText = toggleCd,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleScientific()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // Tactile Camera Bill Scanner Trigger Button
        val actionBtnShape = RoundedCornerShape(16.dp)
        Surface(
            modifier = Modifier
                .size(48.dp)
                .minimumInteractiveComponentSize()
                .clip(actionBtnShape)
                .testTag("camera_bill_button")
                .semantics { contentDescription = cameraCd }
                .clickable(
                    interactionSource = null,
                    indication = ripple(bounded = true),
                    role = Role.Button,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCameraBillClick()
                    }
                ),
            shape = actionBtnShape,
            color = cameraBg,
            border = if (isBillScannerOpen) {
                null
            } else {
                BorderStroke(1.dp, colors.accentScientific.copy(alpha = 0.45f))
            },
            shadowElevation = if (isBillScannerOpen) 4.dp else 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PhotoCamera,
                    contentDescription = null,
                    tint = cameraIconTint,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        // Tactile Offline Voice Input Trigger Button
        Surface(
            modifier = Modifier
                .size(48.dp)
                .minimumInteractiveComponentSize()
                .clip(actionBtnShape)
                .testTag("voice_input_button")
                .semantics { contentDescription = voiceCd }
                .clickable(
                    interactionSource = null,
                    indication = ripple(bounded = true),
                    role = Role.Button,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onVoiceClick()
                    }
                ),
            shape = actionBtnShape,
            color = voiceBg,
            border = if (isVoiceListening) {
                null
            } else {
                BorderStroke(1.dp, colors.accentPrimary.copy(alpha = 0.45f))
            },
            shadowElevation = if (isVoiceListening) 4.dp else 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isVoiceListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = voiceIconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun ModeSegmentPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    testTag: String,
    contentDescriptionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCalculatorColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) colors.digitKeyBg else Color.Transparent,
        animationSpec = tween(180),
        label = "segment_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.textPrimary else colors.textSecondary,
        animationSpec = tween(180),
        label = "segment_fg"
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) accentColor else colors.textSecondary,
        animationSpec = tween(180),
        label = "segment_icon"
    )

    val shape = RoundedCornerShape(12.dp)

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .testTag(testTag)
            .semantics { contentDescription = contentDescriptionText }
            .clickable(
                interactionSource = null,
                indication = ripple(bounded = true),
                role = Role.Tab,
                onClick = onClick
            ),
        shape = shape,
        color = bgColor,
        border = if (selected) BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)) else null
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun decodeScaledBitmap(
    context: Context,
    uri: Uri,
    maxDimension: Int = 2048
): Bitmap? {
    return try {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
            return null
        }

        var inSampleSize = 1
        val maxSide = maxOf(boundsOptions.outWidth, boundsOptions.outHeight)
        while (maxSide / inSampleSize > maxDimension) {
            inSampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
        }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val rotationDegrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) {
                bitmap.recycle()
            }
            rotated
        } else {
            bitmap
        }
    } catch (_: Exception) {
        null
    }
}
