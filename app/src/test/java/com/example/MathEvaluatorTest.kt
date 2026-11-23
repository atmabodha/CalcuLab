package com.example

import com.example.calculator.engine.AngleMode
import com.example.calculator.engine.EvalErrorType
import com.example.calculator.engine.EvalResult
import com.example.calculator.engine.MathEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MathEvaluatorTest {

    @Test
    fun standardArithmeticAndPrecedence() {
        assertSuccess("2+3×4", "14")
        assertSuccess("(2+3)×4", "20")
        assertSuccess("0.1+0.2", "0.3")
        assertSuccess("1000×2500", "2,500,000")
        assertSuccess("200+10%", "220")
        assertSuccess("200−10%", "180")
        assertSuccess("50%", "0.5")
    }

    @Test
    fun trigonometricDegAndRad() {
        assertSuccess("sin(30)", "0.5", AngleMode.DEG)
        assertSuccess("cos(60)", "0.5", AngleMode.DEG)
        assertSuccess("cos(90)", "0", AngleMode.DEG)
        assertSuccess("sin(180)", "0", AngleMode.DEG)
        assertSuccess("tan(45)", "1", AngleMode.DEG)
        assertSuccess("sin⁻¹(0.5)", "30", AngleMode.DEG)
        assertSuccess("cos⁻¹(0.5)", "60", AngleMode.DEG)
        assertSuccess("tan⁻¹(1)", "45", AngleMode.DEG)

        assertSuccess("sin(π÷2)", "1", AngleMode.RAD)
        assertSuccess("cos(π)", "−1", AngleMode.RAD)
    }

    @Test
    fun logExpPowersRootsAndFactorial() {
        assertSuccess("log(1000)", "3")
        assertSuccess("ln(e)", "1")
        assertSuccess("exp(0)", "1")
        assertSuccess("ln(exp(5))", "5")
        assertSuccess("√(144)", "12")
        assertSuccess("∛(27)", "3")
        assertSuccess("2^3^2", "512")
        assertSuccess("5!", "120")
        assertSuccess("abs(−42)", "42")
    }

    @Test
    fun implicitMultiplicationAndConstants() {
        assertSuccess("2(3+4)", "14")
        assertSuccess("(2+3)(4+1)", "25")
        assertSuccess("2sin(30)", "1", AngleMode.DEG)
        assertSuccess("2e+0", MathEvaluator.formatNumber(2.0 * Math.E))
        assertSuccess("2Ans+1", "21", lastAnswer = 10.0)
    }

    @Test
    fun errorHandling() {
        assertError("5÷0", EvalErrorType.DIVIDE_BY_ZERO)
        assertError("tan(90)", EvalErrorType.DOMAIN, AngleMode.DEG)
        assertError("ln(−5)", EvalErrorType.DOMAIN)
        assertError("√(−9)", EvalErrorType.DOMAIN)
        assertError("sin⁻¹(2)", EvalErrorType.DOMAIN)
        assertError("200!", EvalErrorType.OVERFLOW)
    }

    private fun assertSuccess(
        expr: String,
        expectedFormatted: String,
        angleMode: AngleMode = AngleMode.DEG,
        lastAnswer: Double = 0.0
    ) {
        val result = MathEvaluator.evaluate(expr, angleMode, lastAnswer)
        assertTrue("Expected success for '$expr', got $result", result is EvalResult.Success)
        assertEquals(expectedFormatted, (result as EvalResult.Success).formatted)
    }

    private fun assertError(
        expr: String,
        expectedError: EvalErrorType,
        angleMode: AngleMode = AngleMode.DEG
    ) {
        val result = MathEvaluator.evaluate(expr, angleMode)
        assertTrue("Expected error for '$expr', got $result", result is EvalResult.Error)
        assertEquals(expectedError, (result as EvalResult.Error).type)
    }
}
