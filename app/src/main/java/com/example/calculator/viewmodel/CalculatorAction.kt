package com.example.calculator.viewmodel

import android.graphics.Bitmap
import com.example.calculator.bill.BillScannerEngine
import com.example.calculator.voice.VoiceAlternative
import com.example.calculator.voice.VoiceErrorType

sealed interface CalculatorAction {
    data class Digit(val digit: Char) : CalculatorAction
    data object Decimal : CalculatorAction
    data class BinaryOperator(val symbol: String) : CalculatorAction // "+", "−", "×", "÷", "^"
    data class Function(val token: String) : CalculatorAction // "sin(", "cos(", "tan(", "sin⁻¹(", "cos⁻¹(", "tan⁻¹(", "ln(", "log(", "exp(", "√(", "∛(", "abs("
    data class Constant(val symbol: String) : CalculatorAction // "π", "e"
    data object OpenParen : CalculatorAction
    data object CloseParen : CalculatorAction
    data object ToggleSign : CalculatorAction
    data object Percent : CalculatorAction
    data object Square : CalculatorAction
    data object Cube : CalculatorAction
    data object TenPower : CalculatorAction
    data object EPower : CalculatorAction
    data object TwoPower : CalculatorAction
    data object Factorial : CalculatorAction
    data object Reciprocal : CalculatorAction
    data object ExponentTen : CalculatorAction // Scientific notation E
    data object Ans : CalculatorAction
    data object Backspace : CalculatorAction
    data object ClearAll : CalculatorAction
    data object Evaluate : CalculatorAction
    data object ToggleScientific : CalculatorAction
    data class SetScientific(val enabled: Boolean) : CalculatorAction
    data object ToggleSecond : CalculatorAction
    data object ToggleAngleMode : CalculatorAction
    data object ToggleTheme : CalculatorAction
    data object OpenHistory : CalculatorAction
    data object CloseHistory : CalculatorAction
    data class SelectHistoryItem(val item: CalculationHistoryItem) : CalculatorAction
    data class EditHistoryFormula(val item: CalculationHistoryItem) : CalculatorAction
    data object EditLastFormula : CalculatorAction
    data class SetCursorPosition(val position: Int) : CalculatorAction
    data object MoveCursorLeft : CalculatorAction
    data object MoveCursorRight : CalculatorAction
    data object ClearHistory : CalculatorAction
    data object VoiceListeningStarted : CalculatorAction
    data object VoiceListeningStopped : CalculatorAction
    data class VoiceAudioLevelChanged(val level: Float) : CalculatorAction
    data class VoicePartialTranscript(val text: String) : CalculatorAction
    data class VoiceFinalResults(val candidates: List<String>) : CalculatorAction
    data class SelectVoiceAlternative(val alternative: VoiceAlternative) : CalculatorAction
    data class VoiceError(val errorType: VoiceErrorType) : CalculatorAction
    data object DismissVoiceStatus : CalculatorAction
    data object OpenBillScanner : CalculatorAction
    data object CloseBillScanner : CalculatorAction
    data class SelectBillScannerEngine(val engine: BillScannerEngine) : CalculatorAction
    data object RetryBillScan : CalculatorAction
    data class AnalyzeBillBitmap(val bitmap: Bitmap) : CalculatorAction
    data class BillScannerError(val message: String) : CalculatorAction
    data class ToggleBillItem(val itemId: Long) : CalculatorAction
    data class AddBillItem(val name: String, val price: Double) : CalculatorAction
    data class RemoveBillItem(val itemId: Long) : CalculatorAction
    data object SendBillFormulaToCalculator : CalculatorAction
    data object SendBillTotalToCalculator : CalculatorAction
}
