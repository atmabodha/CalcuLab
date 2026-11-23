package com.example

import com.example.calculator.engine.ExpressionCursorHelper
import com.example.calculator.viewmodel.CalculatorAction
import com.example.calculator.viewmodel.CalculatorViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorViewModelTest {

    @Test
    fun typingNewFormulaClearsPreviousExpressionFromScreen() {
        val vm = CalculatorViewModel()
        vm.onAction(CalculatorAction.Function("cos("))
        vm.onAction(CalculatorAction.Digit('6'))
        vm.onAction(CalculatorAction.Digit('0'))
        vm.onAction(CalculatorAction.CloseParen)
        vm.onAction(CalculatorAction.BinaryOperator("+"))
        vm.onAction(CalculatorAction.Digit('5'))
        vm.onAction(CalculatorAction.Evaluate)

        assertEquals("5.5", vm.uiState.value.expression)
        assertEquals("cos(60)+5 =", vm.uiState.value.previousExpression)
        assertEquals("cos(60)+5", vm.uiState.value.lastEvaluatedRawExpression)
        assertTrue(vm.uiState.value.justEvaluated)

        vm.onAction(CalculatorAction.Digit('9'))
        assertEquals("9", vm.uiState.value.expression)
        assertEquals(1, vm.uiState.value.cursorPosition)
        assertEquals("", vm.uiState.value.previousExpression)
        assertFalse(vm.uiState.value.justEvaluated)
        assertEquals("cos(60)+5", vm.uiState.value.lastEvaluatedRawExpression)
    }

    @Test
    fun editLastFormulaRestoresJustEvaluatedExpressionForEditing() {
        val vm = CalculatorViewModel()
        vm.onAction(CalculatorAction.Function("sin("))
        vm.onAction(CalculatorAction.Digit('3'))
        vm.onAction(CalculatorAction.Digit('0'))
        vm.onAction(CalculatorAction.CloseParen)
        vm.onAction(CalculatorAction.BinaryOperator("×"))
        vm.onAction(CalculatorAction.Digit('4'))
        vm.onAction(CalculatorAction.Evaluate)

        assertEquals("2", vm.uiState.value.expression)
        assertEquals("sin(30)×4 =", vm.uiState.value.previousExpression)

        vm.onAction(CalculatorAction.EditLastFormula)
        assertEquals("sin(30)×4", vm.uiState.value.expression)
        assertEquals(9, vm.uiState.value.cursorPosition)
        assertEquals("", vm.uiState.value.previousExpression)
        assertEquals("2", vm.uiState.value.livePreview)
        assertFalse(vm.uiState.value.justEvaluated)

        vm.onAction(CalculatorAction.Backspace)
        vm.onAction(CalculatorAction.Digit('8'))
        vm.onAction(CalculatorAction.Evaluate)
        assertEquals("4", vm.uiState.value.expression)
        assertEquals("sin(30)×8 =", vm.uiState.value.previousExpression)
    }

    @Test
    fun insertAndDeleteInMiddleOfFormulaWithCursor() {
        val vm = CalculatorViewModel()
        // Build "2+5×3"
        vm.onAction(CalculatorAction.Digit('2'))
        vm.onAction(CalculatorAction.BinaryOperator("+"))
        vm.onAction(CalculatorAction.Digit('5'))
        vm.onAction(CalculatorAction.BinaryOperator("×"))
        vm.onAction(CalculatorAction.Digit('3'))
        assertEquals("2+5×3", vm.uiState.value.expression)
        assertEquals(5, vm.uiState.value.cursorPosition)

        // Move cursor left twice -> between '5' and '×' (pos 3)
        vm.onAction(CalculatorAction.MoveCursorLeft)
        vm.onAction(CalculatorAction.MoveCursorLeft)
        assertEquals(3, vm.uiState.value.cursorPosition)

        // Insert '0' so "2+5×3" becomes "2+50×3"
        vm.onAction(CalculatorAction.Digit('0'))
        assertEquals("2+50×3", vm.uiState.value.expression)
        assertEquals(4, vm.uiState.value.cursorPosition)
        assertEquals("152", vm.uiState.value.livePreview)

        // Delete '0' and '5' in the middle -> "2+×3", then insert '4' -> "2+4×3"
        vm.onAction(CalculatorAction.Backspace)
        vm.onAction(CalculatorAction.Backspace)
        assertEquals("2+×3", vm.uiState.value.expression)
        assertEquals(2, vm.uiState.value.cursorPosition)

        vm.onAction(CalculatorAction.Digit('4'))
        assertEquals("2+4×3", vm.uiState.value.expression)
        assertEquals(3, vm.uiState.value.cursorPosition)
        assertEquals("14", vm.uiState.value.livePreview)

        // Evaluate works even while cursor is in the middle
        vm.onAction(CalculatorAction.Evaluate)
        assertEquals("14", vm.uiState.value.expression)
        assertEquals("2+4×3 =", vm.uiState.value.previousExpression)
    }

    @Test
    fun cursorStepsOverAtomicScientificTokensAndReplacesMidFormula() {
        val vm = CalculatorViewModel()
        // Build "sin(60)+2"
        vm.onAction(CalculatorAction.Function("sin("))
        vm.onAction(CalculatorAction.Digit('6'))
        vm.onAction(CalculatorAction.Digit('0'))
        vm.onAction(CalculatorAction.CloseParen)
        vm.onAction(CalculatorAction.BinaryOperator("+"))
        vm.onAction(CalculatorAction.Digit('2'))

        // Place cursor right after "sin(" (position 4) — tapping inside "sin(" snaps to 0 or 4
        vm.onAction(CalculatorAction.SetCursorPosition(3))
        assertEquals(4, vm.uiState.value.cursorPosition)

        // Backspace deletes entire "sin(" atomic token in one tap
        vm.onAction(CalculatorAction.Backspace)
        assertEquals("60)+2", vm.uiState.value.expression)
        assertEquals(0, vm.uiState.value.cursorPosition)

        // Insert "cos(" right at the front -> "cos(60)+2"
        vm.onAction(CalculatorAction.Function("cos("))
        assertEquals("cos(60)+2", vm.uiState.value.expression)
        assertEquals(4, vm.uiState.value.cursorPosition)
        assertEquals("2.5", vm.uiState.value.livePreview)

        // MoveCursorLeft from 4 jumps straight to 0 across "cos("
        vm.onAction(CalculatorAction.MoveCursorLeft)
        assertEquals(0, vm.uiState.value.cursorPosition)

        // MoveCursorRight from 0 jumps straight to 4 across "cos("
        vm.onAction(CalculatorAction.MoveCursorRight)
        assertEquals(4, vm.uiState.value.cursorPosition)
    }

    @Test
    fun commaFormattedDisplayOffsetMappingMatchesRawCursor() {
        val mapping = ExpressionCursorHelper.formatWithCursorMapping("1234+5678")
        assertEquals("1,234+5,678", mapping.displayText)
        assertEquals(0, mapping.rawToDisplayOffset(0))
        assertEquals(1, mapping.rawToDisplayOffset(1))
        assertEquals(3, mapping.rawToDisplayOffset(2)) // after "1,2"
        assertEquals(5, mapping.rawToDisplayOffset(4)) // after "1,234"
        assertEquals(11, mapping.rawToDisplayOffset(9)) // end

        // Reverse mapping: tapping right after "1,2" (display index 3) maps to raw index 2
        assertEquals(2, mapping.displayToRawOffset(3))
        assertEquals(9, mapping.displayToRawOffset(11))
    }

    @Test
    fun editHistoryFormulaLoadsExactRawFormula() {
        val vm = CalculatorViewModel()
        vm.onAction(CalculatorAction.Function("log("))
        vm.onAction(CalculatorAction.Digit('1'))
        vm.onAction(CalculatorAction.Digit('0'))
        vm.onAction(CalculatorAction.Digit('0'))
        vm.onAction(CalculatorAction.CloseParen)
        vm.onAction(CalculatorAction.Evaluate)

        val item = vm.uiState.value.history.first()
        vm.onAction(CalculatorAction.ClearAll)
        vm.onAction(CalculatorAction.EditHistoryFormula(item))

        assertEquals("log(100)", vm.uiState.value.expression)
        assertEquals(8, vm.uiState.value.cursorPosition)
        assertEquals("", vm.uiState.value.previousExpression)
        assertEquals("2", vm.uiState.value.livePreview)
    }
}
