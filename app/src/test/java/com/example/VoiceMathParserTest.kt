package com.example

import com.example.calculator.engine.AngleMode
import com.example.calculator.engine.EvalResult
import com.example.calculator.engine.MathEvaluator
import com.example.calculator.viewmodel.CalculatorAction
import com.example.calculator.viewmodel.CalculatorViewModel
import com.example.calculator.voice.VoiceMathParser
import com.example.calculator.voice.VoiceParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceMathParserTest {

    @Test
    fun parsesSpokenStandardArithmetic() {
        assertVoiceEvaluates("twenty five plus fifteen", "25+15", "40")
        assertVoiceEvaluates("one hundred twenty minus forty five", "120−45", "75")
        assertVoiceEvaluates("twelve times eight equals", "12×8", "96")
        assertVoiceEvaluates("what is 144 divided by 12", "144÷12", "12")
        assertVoiceEvaluates("twenty percent of two hundred", "20%×200", "40")
        assertVoiceEvaluates("three point one four plus one point eight six", "3.14+1.86", "5")
    }

    @Test
    fun parsesCompoundAndHybridSttNumbersCorrectly() {
        assertVoiceEvaluates("one thousand forty eight", "1048", "1,048")
        assertVoiceEvaluates("one thousand forty-eight", "1048", "1,048")
        assertVoiceEvaluates("one thousand and forty eight", "1048", "1,048")
        assertVoiceEvaluates("1000 48", "1048", "1,048")
        assertVoiceEvaluates("1,000 48", "1048", "1,048")
        assertVoiceEvaluates("one thousand 48", "1048", "1,048")
        assertVoiceEvaluates("1000 forty eight", "1048", "1,048")
        assertVoiceEvaluates("1 thousand 48", "1048", "1,048")
        assertVoiceEvaluates("one thousand forty eight plus 2", "1048+2", "1,050")
        assertVoiceEvaluates("one thousand twenty six", "1026", "1,026")
        assertVoiceEvaluates("one thousand twenty-six", "1026", "1,026")
        assertVoiceEvaluates("one thousand 26", "1026", "1,026")
        assertVoiceEvaluates("1000 26", "1026", "1,026")
        assertVoiceEvaluates("1,000 26", "1026", "1,026")
        assertVoiceEvaluates("1000 20 6", "1026", "1,026")
        assertVoiceEvaluates("1k 26", "1026", "1,026")
        assertVoiceEvaluates("1 k 26", "1026", "1,026")
        assertVoiceEvaluates("1 000 26", "1026", "1,026")
        assertVoiceEvaluates("2 hundred 35 times 2", "235×2", "470")
        assertVoiceEvaluates("two thousand five hundred six", "2506", "2,506")
    }

    @Test
    fun surfacesAlternativeSttCandidatesAndAllowsSwitching() {
        val vm = CalculatorViewModel()
        // Simulate local STT returning "126" first and "1026" as second n-best candidate
        vm.onAction(CalculatorAction.VoiceFinalResults(listOf("126", "1026")))
        assertEquals("126", vm.uiState.value.expression)
        assertEquals("126", vm.uiState.value.voice.lastHeardTranscript)
        assertEquals(1, vm.uiState.value.voice.alternatives.size)
        assertEquals("1,026", vm.uiState.value.voice.alternatives.first().displayExpression)

        // Tapping the alternative chip immediately switches to 1026
        vm.onAction(CalculatorAction.SelectVoiceAlternative(vm.uiState.value.voice.alternatives.first()))
        assertEquals("1026", vm.uiState.value.expression)
    }

    @Test
    fun parsesSpokenScientificExpressions() {
        assertVoiceEvaluates("cosine of 60 plus 5", "cos(60)+5", "5.5")
        assertVoiceEvaluates("sine 30 plus cosine 60", "sin(30)+cos(60)", "1")
        // Local STT often hears "sin" as "sign"
        assertVoiceEvaluates("sign 30 times 4", "sin(30)×4", "2")
        assertVoiceEvaluates("square root of 144 times 2", "√(144)×2", "24")
        assertVoiceEvaluates("log of 1000", "log(1000)", "3")
        assertVoiceEvaluates("natural log of euler", "ln(e)", "1")
        assertVoiceEvaluates("exponential of 0", "exp(0)", "1")
        assertVoiceEvaluates("two to the power of 8", "2^8", "256")
        assertVoiceEvaluates("five factorial", "5!", "120")
        assertVoiceEvaluates(
            "sine open parenthesis 30 plus 60 close parenthesis",
            "sin(30+60)",
            "1"
        )
    }

    @Test
    fun parsesCommandsAndChainingInViewModel() {
        val vm = CalculatorViewModel()

        // Spoken scientific calculation auto-evaluates cleanly
        vm.onAction(CalculatorAction.VoiceFinalResults(listOf("cosine of 60 plus 2")))
        assertEquals("2.5", vm.uiState.value.expression)
        assertEquals("cos(60)+2 =", vm.uiState.value.previousExpression)

        // Follow-up chained voice command ("times 4") builds on current result
        vm.onAction(CalculatorAction.VoiceFinalResults(listOf("times 4")))
        assertEquals("10", vm.uiState.value.expression)
        assertEquals("2.5×4 =", vm.uiState.value.previousExpression)

        // Voice clear command
        vm.onAction(CalculatorAction.VoiceFinalResults(listOf("all clear")))
        assertEquals("", vm.uiState.value.expression)
    }

    @Test
    fun parsesStandaloneCommands() {
        assertEquals(VoiceParseResult.ClearAll, VoiceMathParser.parse("clear"))
        assertEquals(VoiceParseResult.Backspace, VoiceMathParser.parse("delete"))
        assertEquals(VoiceParseResult.Evaluate, VoiceMathParser.parse("equals"))
    }

    private fun assertVoiceEvaluates(
        spoken: String,
        expectedFormula: String,
        expectedAnswer: String,
        angleMode: AngleMode = AngleMode.DEG
    ) {
        val parsed = VoiceMathParser.parse(spoken)
        assertTrue("Expected Formula for '$spoken', got $parsed", parsed is VoiceParseResult.Formula)
        val formula = (parsed as VoiceParseResult.Formula).expression
        assertEquals("Formula mismatch for '$spoken'", expectedFormula, formula)

        val eval = MathEvaluator.evaluate(formula, angleMode)
        assertTrue("Expected eval success for '$formula', got $eval", eval is EvalResult.Success)
        assertEquals("Result mismatch for '$spoken'", expectedAnswer, (eval as EvalResult.Success).formatted)
    }
}
