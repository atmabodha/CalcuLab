package com.example.calculator.viewmodel

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.example.calculator.bill.BillScanResult
import com.example.calculator.bill.BillScannerEngine
import com.example.calculator.engine.AngleMode
import com.example.calculator.engine.EvalErrorType
import com.example.calculator.voice.VoiceAlternative
import com.example.calculator.voice.VoiceErrorType

@Immutable
data class CalculationHistoryItem(
    val id: Long,
    val expression: String,
    val rawExpression: String,
    val formattedResult: String,
    val rawResult: String,
    val angleMode: AngleMode
)

@Immutable
data class VoiceUiState(
    val isListening: Boolean = false,
    val audioLevel: Float = 0f,
    val partialTranscript: String = "",
    val partialFormulaPreview: String = "",
    val lastHeardTranscript: String = "",
    val alternatives: List<VoiceAlternative> = emptyList(),
    val statusError: VoiceErrorType? = null,
    val unrecognizedTranscript: String? = null
)

@Stable
data class BillScannerUiState(
    val isSheetOpen: Boolean = false,
    val selectedEngine: BillScannerEngine = BillScannerEngine.GEMINI_FLASH_LITE,
    val previewBitmap: Bitmap? = null,
    val isAnalyzing: Boolean = false,
    val scanResult: BillScanResult? = null,
    val errorMessage: String? = null
)

@Immutable
data class CalculatorUiState(
    val expression: String = "",
    val cursorPosition: Int = 0,
    val previousExpression: String = "",
    val lastEvaluatedRawExpression: String = "",
    val livePreview: String? = null,
    val error: EvalErrorType? = null,
    val isScientificMode: Boolean = false,
    val isSecondFunction: Boolean = false,
    val angleMode: AngleMode = AngleMode.DEG,
    val lastAnswer: Double = 0.0,
    val hasLastAnswer: Boolean = false,
    val justEvaluated: Boolean = false,
    val isDarkTheme: Boolean = true,
    val history: List<CalculationHistoryItem> = emptyList(),
    val isHistorySheetOpen: Boolean = false,
    val voice: VoiceUiState = VoiceUiState(),
    val billScanner: BillScannerUiState = BillScannerUiState()
)
