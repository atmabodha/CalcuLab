package com.example.calculator.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.calculator.bill.BillLineItem
import com.example.calculator.bill.BillScanResult
import com.example.calculator.bill.BillScannerEngine
import com.example.calculator.bill.BillScannerRepository
import com.example.calculator.bill.HybridBillScannerRepository
import com.example.calculator.engine.AngleMode
import com.example.calculator.engine.EvalResult
import com.example.calculator.engine.ExpressionCursorHelper
import com.example.calculator.engine.MathEvaluator
import com.example.calculator.voice.VoiceErrorType
import com.example.calculator.voice.VoiceMathParser
import com.example.calculator.voice.VoiceParseResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.floor
import kotlin.math.round

private const val TAG = "CalculatorViewModel"

class CalculatorViewModel(
    private val billScannerRepository: BillScannerRepository = HybridBillScannerRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalculatorUiState())
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    private var nextHistoryId = 1L
    private var nextBillItemId = 100L
    private var billAnalysisJob: Job? = null

    companion object {
        private val BINARY_OPERATORS = setOf('+', '−', '×', '÷', '^')
    }

    fun onAction(action: CalculatorAction) {
        when (action) {
            is CalculatorAction.Digit -> handleDigit(action.digit)
            CalculatorAction.Decimal -> handleDecimal()
            is CalculatorAction.BinaryOperator -> handleBinaryOperator(action.symbol)
            is CalculatorAction.Function -> handleInsertToken(action.token)
            is CalculatorAction.Constant -> handleInsertToken(action.symbol)
            CalculatorAction.OpenParen -> handleInsertToken("(")
            CalculatorAction.CloseParen -> handleCloseParen()
            CalculatorAction.ToggleSign -> handleToggleSign()
            CalculatorAction.Percent -> handlePostfix("%")
            CalculatorAction.Square -> handlePostfix("²")
            CalculatorAction.Cube -> handlePostfix("³")
            CalculatorAction.Factorial -> handlePostfix("!")
            CalculatorAction.TenPower -> handleInsertToken("10^(")
            CalculatorAction.EPower -> handleInsertToken("e^(")
            CalculatorAction.TwoPower -> handleInsertToken("2^(")
            CalculatorAction.Reciprocal -> handleReciprocal()
            CalculatorAction.ExponentTen -> handleScientificExponent()
            CalculatorAction.Ans -> handleInsertToken("Ans")
            CalculatorAction.Backspace -> handleBackspace()
            CalculatorAction.ClearAll -> handleClearAll()
            CalculatorAction.Evaluate -> handleEvaluate()
            CalculatorAction.ToggleScientific -> {
                _uiState.update { it.copy(isScientificMode = !it.isScientificMode) }
            }
            is CalculatorAction.SetScientific -> {
                _uiState.update { it.copy(isScientificMode = action.enabled) }
            }
            CalculatorAction.ToggleSecond -> {
                _uiState.update { it.copy(isSecondFunction = !it.isSecondFunction) }
            }
            CalculatorAction.ToggleAngleMode -> {
                _uiState.update { state ->
                    val nextAngle = if (state.angleMode == AngleMode.DEG) AngleMode.RAD else AngleMode.DEG
                    val updatedPreview = MathEvaluator.evaluateLivePreview(
                        expression = state.expression,
                        angleMode = nextAngle,
                        lastAnswer = state.lastAnswer
                    )
                    state.copy(
                        angleMode = nextAngle,
                        livePreview = updatedPreview,
                        error = null
                    )
                }
            }
            CalculatorAction.ToggleTheme -> {
                _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
            }
            CalculatorAction.OpenHistory -> {
                _uiState.update { it.copy(isHistorySheetOpen = true) }
            }
            CalculatorAction.CloseHistory -> {
                _uiState.update { it.copy(isHistorySheetOpen = false) }
            }
            is CalculatorAction.SelectHistoryItem -> {
                _uiState.update { state ->
                    if (state.justEvaluated || state.expression.isEmpty()) {
                        val raw = action.item.rawResult
                        state.withExpression(raw, cursor = raw.length, justEvaluated = false)
                            .copy(isHistorySheetOpen = false)
                    } else {
                        val pos = state.clampedCursor()
                        val raw = action.item.rawResult
                        val next = state.expression.substring(0, pos) + raw + state.expression.substring(pos)
                        state.withExpression(next, cursor = pos + raw.length, justEvaluated = false)
                            .copy(isHistorySheetOpen = false)
                    }
                }
            }
            is CalculatorAction.EditHistoryFormula -> {
                _uiState.update { state ->
                    val raw = action.item.rawExpression
                    state.withExpression(raw, cursor = raw.length, justEvaluated = false)
                        .copy(
                            lastEvaluatedRawExpression = raw,
                            isHistorySheetOpen = false
                        )
                }
            }
            CalculatorAction.EditLastFormula -> {
                _uiState.update { state ->
                    val raw = state.lastEvaluatedRawExpression
                    if (raw.isEmpty()) return@update state
                    state.withExpression(raw, cursor = raw.length, justEvaluated = false)
                }
            }
            is CalculatorAction.SetCursorPosition -> {
                _uiState.update { state ->
                    if (state.expression.isEmpty()) return@update state
                    val snapped = ExpressionCursorHelper.snapToNearestStop(state.expression, action.position)
                    state.copy(
                        cursorPosition = snapped,
                        previousExpression = if (state.justEvaluated) "" else state.previousExpression,
                        justEvaluated = false,
                        error = null
                    )
                }
            }
            CalculatorAction.MoveCursorLeft -> {
                _uiState.update { state ->
                    if (state.expression.isEmpty()) return@update state
                    val current = if (state.justEvaluated) state.expression.length else state.clampedCursor()
                    val nextPos = ExpressionCursorHelper.moveLeft(state.expression, current)
                    state.copy(
                        cursorPosition = nextPos,
                        previousExpression = if (state.justEvaluated) "" else state.previousExpression,
                        justEvaluated = false,
                        error = null
                    )
                }
            }
            CalculatorAction.MoveCursorRight -> {
                _uiState.update { state ->
                    if (state.expression.isEmpty()) return@update state
                    val current = if (state.justEvaluated) state.expression.length else state.clampedCursor()
                    val nextPos = ExpressionCursorHelper.moveRight(state.expression, current)
                    state.copy(
                        cursorPosition = nextPos,
                        previousExpression = if (state.justEvaluated) "" else state.previousExpression,
                        justEvaluated = false,
                        error = null
                    )
                }
            }
            CalculatorAction.ClearHistory -> {
                _uiState.update { it.copy(history = emptyList()) }
            }
            CalculatorAction.VoiceListeningStarted -> {
                _uiState.update {
                    it.copy(
                        voice = VoiceUiState(
                            isListening = true,
                            audioLevel = 0.15f
                        )
                    )
                }
            }
            CalculatorAction.VoiceListeningStopped -> {
                _uiState.update {
                    it.copy(
                        voice = it.voice.copy(
                            isListening = false,
                            audioLevel = 0f,
                            partialTranscript = "",
                            partialFormulaPreview = ""
                        )
                    )
                }
            }
            is CalculatorAction.VoiceAudioLevelChanged -> {
                _uiState.update {
                    if (!it.voice.isListening) it
                    else it.copy(voice = it.voice.copy(audioLevel = action.level))
                }
            }
            is CalculatorAction.VoicePartialTranscript -> {
                val parsed = VoiceMathParser.parse(action.text, autoEvaluateDefault = false)
                val previewFormula = when (parsed) {
                    is VoiceParseResult.Formula -> MathEvaluator.formatExpressionForDisplay(parsed.expression)
                    else -> ""
                }
                _uiState.update {
                    it.copy(
                        voice = it.voice.copy(
                            partialTranscript = action.text,
                            partialFormulaPreview = previewFormula
                        )
                    )
                }
            }
            is CalculatorAction.VoiceFinalResults -> handleVoiceFinalResults(action.candidates)
            is CalculatorAction.SelectVoiceAlternative -> handleSelectVoiceAlternative(action.alternative)
            is CalculatorAction.VoiceError -> {
                _uiState.update {
                    it.copy(
                        voice = VoiceUiState(
                            isListening = false,
                            statusError = action.errorType
                        )
                    )
                }
            }
            CalculatorAction.DismissVoiceStatus -> {
                _uiState.update { it.copy(voice = VoiceUiState()) }
            }
            CalculatorAction.OpenBillScanner -> {
                _uiState.update {
                    it.copy(
                        billScanner = it.billScanner.copy(
                            isSheetOpen = true,
                            errorMessage = null
                        )
                    )
                }
            }
            CalculatorAction.CloseBillScanner -> {
                _uiState.update {
                    it.copy(
                        billScanner = it.billScanner.copy(isSheetOpen = false)
                    )
                }
            }
            is CalculatorAction.SelectBillScannerEngine -> handleSelectBillScannerEngine(action.engine)
            CalculatorAction.RetryBillScan -> {
                val bitmap = _uiState.value.billScanner.previewBitmap
                if (bitmap != null) {
                    handleAnalyzeBillBitmap(bitmap, _uiState.value.billScanner.selectedEngine)
                }
            }
            is CalculatorAction.AnalyzeBillBitmap -> {
                handleAnalyzeBillBitmap(action.bitmap, _uiState.value.billScanner.selectedEngine)
            }
            is CalculatorAction.BillScannerError -> {
                _uiState.update {
                    it.copy(
                        billScanner = it.billScanner.copy(
                            isSheetOpen = true,
                            isAnalyzing = false,
                            errorMessage = action.message
                        )
                    )
                }
            }
            is CalculatorAction.ToggleBillItem -> handleToggleBillItem(action.itemId)
            is CalculatorAction.AddBillItem -> handleAddBillItem(action.name, action.price)
            is CalculatorAction.RemoveBillItem -> handleRemoveBillItem(action.itemId)
            CalculatorAction.SendBillFormulaToCalculator -> handleSendBillFormulaToCalculator()
            CalculatorAction.SendBillTotalToCalculator -> handleSendBillTotalToCalculator()
        }
    }

    private fun handleDigit(digit: Char) {
        _uiState.update { state ->
            if (state.justEvaluated || state.error != null) {
                return@update state.withExpression(digit.toString(), cursor = 1, justEvaluated = false)
            }
            val base = state.expression
            val pos = state.clampedCursor()
            if (base == "0" && pos == 1) {
                return@update state.withExpression(digit.toString(), cursor = 1, justEvaluated = false)
            }
            val next = base.substring(0, pos) + digit + base.substring(pos)
            state.withExpression(next, cursor = pos + 1, justEvaluated = false)
        }
    }

    private fun handleDecimal() {
        _uiState.update { state ->
            if (state.justEvaluated || state.error != null) {
                return@update state.withExpression("0.", cursor = 2, justEvaluated = false)
            }
            val base = state.expression
            val pos = state.clampedCursor()
            val surroundingNumber = extractSurroundingNumberSegment(base, pos)
            if (surroundingNumber.contains('.') || surroundingNumber.contains('E')) {
                return@update state
            }
            val before = base.substring(0, pos)
            val after = base.substring(pos)
            val hasDigitBefore = before.isNotEmpty() && before.last().isDigit()
            val hasDigitAfter = after.isNotEmpty() && after.first().isDigit()
            val insertion = if (!hasDigitBefore && !hasDigitAfter) "0." else "."
            val next = before + insertion + after
            state.withExpression(next, cursor = pos + insertion.length, justEvaluated = false)
        }
    }

    private fun handleBinaryOperator(symbol: String) {
        _uiState.update { state ->
            val base = if (state.error != null) "" else state.expression
            val pos = if (state.error != null) 0 else if (state.justEvaluated) base.length else state.clampedCursor()
            val before = base.substring(0, pos)
            val after = base.substring(pos)

            if (before.isEmpty()) {
                return@update when {
                    symbol == "−" -> {
                        val next = "−$after"
                        state.withExpression(next, cursor = 1, justEvaluated = false)
                    }
                    after.isEmpty() && state.hasLastAnswer -> {
                        val next = "Ans$symbol"
                        state.withExpression(next, cursor = next.length, justEvaluated = false)
                    }
                    else -> state
                }
            }

            val lastChar = before.last()
            val (newBefore, newCursor) = when {
                // Allow sign right after scientific exponent 'E' (e.g. 2E-4 or 2E+6)
                lastChar == 'E' && (symbol == "−" || symbol == "+") -> {
                    "$before$symbol" to (pos + symbol.length)
                }
                // Allow unary minus right after ×, ÷, ^, or (
                symbol == "−" && (lastChar == '×' || lastChar == '÷' || lastChar == '^' || lastChar == '(') -> {
                    "$before$symbol" to (pos + symbol.length)
                }
                // Prevent operators directly after '(' or 'E' except allowed signs above
                lastChar == '(' || lastChar == 'E' -> return@update state
                // Replace trailing operator before cursor (or double operator like ×−)
                lastChar in BINARY_OPERATORS -> {
                    if (before.length >= 2 && before[before.length - 2] in BINARY_OPERATORS) {
                        if (symbol == "−") {
                            before to pos
                        } else {
                            val replaced = before.dropLast(2) + symbol
                            replaced to replaced.length
                        }
                    } else if (before.length == 1 && lastChar == '−') {
                        return@update state
                    } else {
                        val replaced = before.dropLast(1) + symbol
                        replaced to replaced.length
                    }
                }
                else -> "$before$symbol" to (pos + symbol.length)
            }
            state.withExpression(newBefore + after, cursor = newCursor, justEvaluated = false)
        }
    }

    private fun handleInsertToken(token: String) {
        _uiState.update { state ->
            if (state.justEvaluated || state.error != null) {
                return@update state.withExpression(token, cursor = token.length, justEvaluated = false)
            }
            val base = state.expression
            val pos = state.clampedCursor()
            val next = base.substring(0, pos) + token + base.substring(pos)
            state.withExpression(next, cursor = pos + token.length, justEvaluated = false)
        }
    }

    private fun handleCloseParen() {
        _uiState.update { state ->
            val base = if (state.error != null) "" else state.expression
            val pos = if (state.error != null) 0 else state.clampedCursor()
            val before = base.substring(0, pos)
            val after = base.substring(pos)
            val openCount = before.count { it == '(' }
            val closeCount = before.count { it == ')' }
            if (openCount <= closeCount || before.isEmpty() || before.last() == '(' || before.last() in BINARY_OPERATORS) {
                return@update state
            }
            val next = "$before)$after"
            state.withExpression(next, cursor = pos + 1, justEvaluated = false)
        }
    }

    private fun handleToggleSign() {
        _uiState.update { state ->
            val base = if (state.error != null) "" else state.expression
            val pos = if (state.error != null) 0 else if (state.justEvaluated) base.length else state.clampedCursor()
            if (base.isEmpty()) {
                return@update state.withExpression("−", cursor = 1, justEvaluated = false)
            }
            val before = base.substring(0, pos)
            val after = base.substring(pos)

            val newBefore = when {
                before.isEmpty() -> "−"
                before.startsWith("−") && isSingleNumber(before.drop(1)) -> before.drop(1)
                isSingleNumber(before) -> "−$before"
                before.endsWith("(−") -> before.dropLast(2)
                else -> {
                    var idx = before.length - 1
                    while (idx >= 0 && (before[idx].isDigit() || before[idx] == '.')) {
                        idx--
                    }
                    val prefix = before.substring(0, idx + 1)
                    val num = before.substring(idx + 1)
                    when {
                        num.isEmpty() -> "$before(−"
                        prefix.endsWith("(−") -> prefix.dropLast(2) + num
                        prefix.endsWith("−") && (prefix.length == 1 || prefix[prefix.length - 2] in BINARY_OPERATORS || prefix[prefix.length - 2] == '(') -> {
                            prefix.dropLast(1) + num
                        }
                        else -> "$prefix(−$num"
                    }
                }
            }
            state.withExpression(newBefore + after, cursor = newBefore.length, justEvaluated = false)
        }
    }

    private fun handlePostfix(symbol: String) {
        _uiState.update { state ->
            val base = if (state.error != null) "" else state.expression
            val pos = if (state.error != null) 0 else if (state.justEvaluated) base.length else state.clampedCursor()
            val before = base.substring(0, pos)
            val after = base.substring(pos)
            if (before.isEmpty()) return@update state
            val last = before.last()
            val canAttach = last.isDigit() || last == ')' || last == 'π' || last == 'e' ||
                last == 's' || last == '!' || last == '²' || last == '³' || last == '%'
            if (!canAttach) return@update state
            val next = before + symbol + after
            state.withExpression(next, cursor = pos + symbol.length, justEvaluated = false)
        }
    }

    private fun handleReciprocal() {
        _uiState.update { state ->
            val base = if (state.error != null) "" else state.expression
            if (base.isEmpty()) {
                return@update state.withExpression("1÷(", cursor = 3, justEvaluated = false)
            }
            if (state.justEvaluated) {
                val next = "1÷($base)"
                return@update state.withExpression(next, cursor = next.length, justEvaluated = false)
            }
            val pos = state.clampedCursor()
            val next = base.substring(0, pos) + "1÷(" + base.substring(pos)
            state.withExpression(next, cursor = pos + 3, justEvaluated = false)
        }
    }

    private fun handleScientificExponent() {
        _uiState.update { state ->
            val base = if (state.error != null) "" else state.expression
            val pos = if (state.error != null) 0 else if (state.justEvaluated) base.length else state.clampedCursor()
            val before = base.substring(0, pos)
            val after = base.substring(pos)
            if (before.isEmpty()) {
                val next = "1E$after"
                return@update state.withExpression(next, cursor = 2, justEvaluated = false)
            }
            val last = before.last()
            if (last.isDigit() && !extractSurroundingNumberSegment(base, pos).contains('E')) {
                val next = "${before}E$after"
                state.withExpression(next, cursor = pos + 1, justEvaluated = false)
            } else {
                state
            }
        }
    }

    private fun handleBackspace() {
        _uiState.update { state ->
            if (state.error != null) {
                return@update state.copy(error = null)
            }
            val base = state.expression
            if (base.isEmpty()) return@update state
            val pos = if (state.justEvaluated) base.length else state.clampedCursor()
            if (pos == 0) return@update state

            val deleteFrom = ExpressionCursorHelper.tokenStartBefore(base, pos)
            val next = base.substring(0, deleteFrom) + base.substring(pos)
            state.withExpression(next, cursor = deleteFrom, justEvaluated = false)
        }
    }

    private fun handleClearAll() {
        _uiState.update { state ->
            state.copy(
                expression = "",
                cursorPosition = 0,
                previousExpression = "",
                livePreview = null,
                error = null,
                justEvaluated = false,
                voice = VoiceUiState()
            )
        }
    }

    private fun handleEvaluate() {
        _uiState.update { state ->
            if (state.expression.isEmpty() || state.justEvaluated) return@update state

            when (val result = MathEvaluator.evaluate(state.expression, state.angleMode, state.lastAnswer)) {
                is EvalResult.Success -> {
                    val rawCleanResult = result.formatted.replace(",", "")
                    val displayExpr = MathEvaluator.formatExpressionForDisplay(state.expression)
                    val newHistoryItem = CalculationHistoryItem(
                        id = nextHistoryId++,
                        expression = displayExpr,
                        rawExpression = state.expression,
                        formattedResult = result.formatted,
                        rawResult = rawCleanResult,
                        angleMode = state.angleMode
                    )
                    val shouldRecordHistory = state.expression != rawCleanResult
                    val updatedHistory = if (shouldRecordHistory) {
                        (listOf(newHistoryItem) + state.history).take(50)
                    } else {
                        state.history
                    }
                    state.copy(
                        expression = rawCleanResult,
                        cursorPosition = rawCleanResult.length,
                        previousExpression = "$displayExpr =",
                        lastEvaluatedRawExpression = state.expression,
                        livePreview = null,
                        error = null,
                        lastAnswer = result.value,
                        hasLastAnswer = true,
                        justEvaluated = true,
                        history = updatedHistory
                    )
                }
                is EvalResult.Error -> {
                    state.copy(
                        error = result.type,
                        livePreview = null,
                        justEvaluated = false
                    )
                }
            }
        }
    }

    private fun handleVoiceFinalResults(candidates: List<String>) {
        val bundle = VoiceMathParser.parseCandidatesWithAlternatives(candidates, autoEvaluateDefault = true)
        when (val parsed = bundle.primaryResult) {
            VoiceParseResult.ClearAll -> {
                _uiState.update { it.copy(voice = VoiceUiState()) }
                handleClearAll()
            }
            VoiceParseResult.Backspace -> {
                _uiState.update { it.copy(voice = VoiceUiState()) }
                handleBackspace()
            }
            VoiceParseResult.Evaluate -> {
                _uiState.update { it.copy(voice = VoiceUiState()) }
                handleEvaluate()
            }
            is VoiceParseResult.Unrecognized -> {
                _uiState.update {
                    it.copy(
                        voice = VoiceUiState(
                            isListening = false,
                            unrecognizedTranscript = parsed.rawTranscript
                        )
                    )
                }
            }
            is VoiceParseResult.Formula -> {
                var shouldEval = false
                val heardVoiceState = VoiceUiState(
                    isListening = false,
                    lastHeardTranscript = bundle.matchedTranscript,
                    alternatives = bundle.alternatives
                )
                _uiState.update { state ->
                    val spokenExpr = parsed.expression
                    val nextExpr = when {
                        parsed.isChained && state.expression.isNotEmpty() -> {
                            state.expression + spokenExpr
                        }
                        !state.justEvaluated && state.expression.isNotEmpty() &&
                            state.cursorPosition < state.expression.length -> {
                            val pos = state.clampedCursor()
                            state.expression.substring(0, pos) + spokenExpr + state.expression.substring(pos)
                        }
                        !state.justEvaluated && state.expression.isNotEmpty() &&
                            (state.expression.last() in BINARY_OPERATORS || state.expression.last() == '(') -> {
                            state.expression + spokenExpr
                        }
                        else -> spokenExpr
                    }

                    val canEvaluateCleanly = parsed.autoEvaluate &&
                        MathEvaluator.evaluate(nextExpr, state.angleMode, state.lastAnswer) is EvalResult.Success
                    shouldEval = canEvaluateCleanly

                    state.withExpression(nextExpr, cursor = nextExpr.length, justEvaluated = false)
                        .copy(voice = heardVoiceState)
                }
                if (shouldEval) {
                    handleEvaluate()
                }
            }
        }
    }

    private fun handleSelectVoiceAlternative(alternative: com.example.calculator.voice.VoiceAlternative) {
        var shouldEval = false
        _uiState.update { state ->
            val raw = alternative.rawExpression
            val canEvaluateCleanly =
                MathEvaluator.evaluate(raw, state.angleMode, state.lastAnswer) is EvalResult.Success
            shouldEval = canEvaluateCleanly
            state.withExpression(raw, cursor = raw.length, justEvaluated = false)
                .copy(
                    voice = VoiceUiState(
                        isListening = false,
                        lastHeardTranscript = alternative.transcript
                    )
                )
        }
        if (shouldEval) {
            handleEvaluate()
        }
    }

    private fun handleSelectBillScannerEngine(engine: BillScannerEngine) {
        val currentBitmap = _uiState.value.billScanner.previewBitmap
        val previousEngine = _uiState.value.billScanner.selectedEngine
        _uiState.update {
            it.copy(
                billScanner = it.billScanner.copy(
                    selectedEngine = engine,
                    errorMessage = null
                )
            )
        }
        if (currentBitmap != null && (previousEngine != engine || _uiState.value.billScanner.scanResult == null)) {
            handleAnalyzeBillBitmap(currentBitmap, engine)
        }
    }

    private fun handleAnalyzeBillBitmap(bitmap: Bitmap, engine: BillScannerEngine) {
        billAnalysisJob?.cancel()
        _uiState.update {
            it.copy(
                billScanner = it.billScanner.copy(
                    isSheetOpen = true,
                    selectedEngine = engine,
                    previewBitmap = bitmap,
                    isAnalyzing = true,
                    errorMessage = null
                )
            )
        }
        billAnalysisJob = viewModelScope.launch {
            try {
                val result = billScannerRepository.analyzeBill(bitmap, engine)
                val maxId = result.items.maxOfOrNull { it.id } ?: 0L
                if (maxId >= nextBillItemId) {
                    nextBillItemId = maxId + 1L
                }
                _uiState.update {
                    it.copy(
                        billScanner = it.billScanner.copy(
                            isAnalyzing = false,
                            scanResult = result,
                            errorMessage = null
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Bill scan timed out on $engine", e)
                _uiState.update {
                    it.copy(
                        billScanner = it.billScanner.copy(
                            isAnalyzing = false,
                            errorMessage = "Gemini Flash-Lite timed out after 45s. You can retry or switch to Offline OCR below."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Bill scan failed on $engine", e)
                _uiState.update {
                    it.copy(
                        billScanner = it.billScanner.copy(
                            isAnalyzing = false,
                            errorMessage = e.localizedMessage ?: "Unable to analyze bill image."
                        )
                    )
                }
            }
        }
    }

    private fun handleToggleBillItem(itemId: Long) {
        _uiState.update { state ->
            val current = state.billScanner.scanResult ?: return@update state
            val updatedItems = current.items.map { item ->
                if (item.id == itemId) item.copy(included = !item.included) else item
            }
            state.copy(
                billScanner = state.billScanner.copy(
                    scanResult = current.copy(items = updatedItems)
                )
            )
        }
    }

    private fun handleAddBillItem(name: String, price: Double) {
        if (!price.isFinite() || price <= 0.0) return
        val cleanName = name.trim().ifEmpty { "Item" }
        _uiState.update { state ->
            val newItem = BillLineItem(
                id = nextBillItemId++,
                name = cleanName,
                price = round(price * 100.0) / 100.0,
                included = true
            )
            val current = state.billScanner.scanResult
            val updatedResult = if (current != null) {
                current.copy(items = current.items + newItem)
            } else {
                BillScanResult(
                    merchantName = "Bill Items",
                    currencySymbol = "",
                    items = listOf(newItem),
                    isPlaceholder = false
                )
            }
            state.copy(
                billScanner = state.billScanner.copy(
                    scanResult = updatedResult,
                    errorMessage = null
                )
            )
        }
    }

    private fun handleRemoveBillItem(itemId: Long) {
        _uiState.update { state ->
            val current = state.billScanner.scanResult ?: return@update state
            val updatedItems = current.items.filterNot { it.id == itemId }
            state.copy(
                billScanner = state.billScanner.copy(
                    scanResult = current.copy(items = updatedItems)
                )
            )
        }
    }

    private fun handleSendBillFormulaToCalculator() {
        _uiState.update { state ->
            val result = state.billScanner.scanResult ?: return@update state
            val formula = result.toSumFormula()
            state.withExpression(formula, cursor = formula.length, justEvaluated = false)
                .copy(billScanner = state.billScanner.copy(isSheetOpen = false))
        }
    }

    private fun handleSendBillTotalToCalculator() {
        _uiState.update { state ->
            val result = state.billScanner.scanResult ?: return@update state
            val rawTotal = formatPlainAmount(result.calculatedTotal)
            val nextState = if (state.justEvaluated || state.expression.isEmpty() || state.error != null) {
                state.withExpression(rawTotal, cursor = rawTotal.length, justEvaluated = false)
            } else {
                val pos = state.clampedCursor()
                val next = state.expression.substring(0, pos) + rawTotal + state.expression.substring(pos)
                state.withExpression(next, cursor = pos + rawTotal.length, justEvaluated = false)
            }
            nextState.copy(billScanner = nextState.billScanner.copy(isSheetOpen = false))
        }
    }

    private fun formatPlainAmount(value: Double): String {
        val rounded = round(value * 100.0) / 100.0
        return if (rounded == floor(rounded)) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
        }
    }

    private fun CalculatorUiState.clampedCursor(): Int =
        cursorPosition.coerceIn(0, expression.length)

    private fun CalculatorUiState.withExpression(
        newExpression: String,
        cursor: Int,
        justEvaluated: Boolean
    ): CalculatorUiState {
        val preview = MathEvaluator.evaluateLivePreview(
            expression = newExpression,
            angleMode = angleMode,
            lastAnswer = lastAnswer
        )
        return copy(
            expression = newExpression,
            cursorPosition = cursor.coerceIn(0, newExpression.length),
            previousExpression = "",
            livePreview = preview,
            error = null,
            justEvaluated = justEvaluated,
            voice = if (voice.isListening) voice else VoiceUiState()
        )
    }

    private fun extractSurroundingNumberSegment(expr: String, cursor: Int): String {
        var left = cursor.coerceIn(0, expr.length)
        while (left > 0 && (expr[left - 1].isDigit() || expr[left - 1] == '.' || expr[left - 1] == 'E')) {
            left--
        }
        var right = cursor.coerceIn(0, expr.length)
        while (right < expr.length && (expr[right].isDigit() || expr[right] == '.' || expr[right] == 'E')) {
            right++
        }
        return expr.substring(left, right)
    }

    private fun isSingleNumber(str: String): Boolean {
        return str.matches(Regex("^\\d+(\\.\\d+)?(E[+−-]?\\d+)?$"))
    }
}
