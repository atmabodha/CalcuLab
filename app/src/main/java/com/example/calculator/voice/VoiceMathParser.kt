package com.example.calculator.voice

import java.util.Locale

sealed interface VoiceParseResult {
    data class Formula(
        val expression: String,
        val isChained: Boolean,
        val autoEvaluate: Boolean
    ) : VoiceParseResult

    data object ClearAll : VoiceParseResult
    data object Backspace : VoiceParseResult
    data object Evaluate : VoiceParseResult
    data class Unrecognized(val rawTranscript: String) : VoiceParseResult
}

data class VoiceAlternative(
    val transcript: String,
    val rawExpression: String,
    val displayExpression: String
)

data class VoiceCandidateBundle(
    val matchedTranscript: String,
    val primaryResult: VoiceParseResult,
    val alternatives: List<VoiceAlternative> = emptyList()
)

/**
 * 100% offline spoken-math parser that converts natural-language speech transcripts
 * from local Speech-to-Text models into clean calculator expressions.
 */
object VoiceMathParser {

    private val ONES = mapOf(
        "zero" to 0L, "oh" to 0L,
        "one" to 1L, "two" to 2L, "three" to 3L, "four" to 4L, "five" to 5L,
        "six" to 6L, "seven" to 7L, "eight" to 8L, "nine" to 9L,
        "ten" to 10L, "eleven" to 11L, "twelve" to 12L, "thirteen" to 13L,
        "fourteen" to 14L, "fifteen" to 15L, "sixteen" to 16L,
        "seventeen" to 17L, "eighteen" to 18L, "nineteen" to 19L
    )

    private val TENS = mapOf(
        "twenty" to 20L, "thirty" to 30L, "forty" to 40L, "fifty" to 50L,
        "sixty" to 60L, "seventy" to 70L, "eighty" to 80L, "ninety" to 90L
    )

    private val SCALES = mapOf(
        "hundred" to 100L,
        "hundreds" to 100L,
        "thousand" to 1_000L,
        "thousands" to 1_000L,
        "million" to 1_000_000L,
        "millions" to 1_000_000L,
        "billion" to 1_000_000_000L,
        "billions" to 1_000_000_000L
    )

    private val FILLER_PREFIXES = listOf(
        "what is the ", "what is ", "what's the ", "what's ",
        "calculate the ", "calculate ", "compute the ", "compute ",
        "evaluate the ", "evaluate ", "find the ", "find ",
        "solve the ", "solve ", "hey calculator "
    )

    private val TRAILING_EVAL_PHRASES = listOf(
        "equals to", "equal to", "equals", "equal", "calculate", "compute", "evaluate"
    )

    // Ordered longest-first so multi-word phrases always match before single-word fallbacks
    private val PHRASE_REPLACEMENTS: List<Pair<Regex, String>> = listOf(
        // Inverse trigonometry
        Regex("\\b(inverse\\s+sine|arc\\s*sine|arc\\s*sin|asin)\\s*(of\\s+)?") to " __FUNC_ASIN__ ",
        Regex("\\b(inverse\\s+cosine|arc\\s*cosine|arc\\s*cos|acos)\\s*(of\\s+)?") to " __FUNC_ACOS__ ",
        Regex("\\b(inverse\\s+tangent|arc\\s*tangent|arc\\s*tan|atan)\\s*(of\\s+)?") to " __FUNC_ATAN__ ",

        // Standard trigonometry (includes common local STT homophones like "sign" / "co-sign")
        Regex("\\b(sine|sin|sign)\\s+(of\\s+)?") to " __FUNC_SIN__ ",
        Regex("\\b(cosine|co-sign|cosign|cos)\\s+(of\\s+)?") to " __FUNC_COS__ ",
        Regex("\\b(tangent|tan)\\s+(of\\s+)?") to " __FUNC_TAN__ ",

        // Logarithms & Exponentials
        Regex("\\b(natural\\s+logarithm|natural\\s+log|ln)\\s*(of\\s+)?") to " __FUNC_LN__ ",
        Regex("\\b(log\\s+base\\s+10|log\\s+base\\s+ten|logarithm|log)\\s*(of\\s+)?") to " __FUNC_LOG__ ",
        Regex("\\b(e\\s+to\\s+the\\s+power\\s+of|e\\s+to\\s+the|exponential|exp)\\s*(of\\s+)?") to " __FUNC_EXP__ ",
        Regex("\\b(ten|10)\\s+to\\s+the\\s+power\\s+of\\b") to " 10 ^ ",
        Regex("\\b(ten|10)\\s+to\\s+the\\b") to " 10 ^ ",

        // Roots & Absolute value
        Regex("\\b(square\\s+root|sqrt)\\s*(of\\s+)?") to " __FUNC_SQRT__ ",
        Regex("\\b(cube\\s+root|cubed\\s+root|cbrt)\\s*(of\\s+)?") to " __FUNC_CBRT__ ",
        Regex("\\b(absolute\\s+value|abs)\\s*(of\\s+)?") to " __FUNC_ABS__ ",

        // Parentheses
        Regex("\\b(open\\s+parenthesis|open\\s+parentheses|left\\s+parenthesis|open\\s+bracket|left\\s+bracket)\\b") to " ( ",
        Regex("\\b(close\\s+parenthesis|close\\s+parentheses|closed\\s+parenthesis|right\\s+parenthesis|close\\s+bracket|right\\s+bracket)\\b") to " ) ",

        // Powers & Postfix
        Regex("\\b(raised\\s+to\\s+the\\s+power\\s+of|to\\s+the\\s+power\\s+of|raised\\s+to\\s+the|to\\s+the\\s+power|raised\\s+to|power\\s+of|power)\\b") to " ^ ",
        Regex("\\bsquared\\b") to " ² ",
        Regex("\\bcubed\\b") to " ³ ",
        Regex("\\bfactorial\\b") to " ! ",

        // Percent
        Regex("\\b(percent|percentage)\\s+of\\b") to " % × ",
        Regex("\\b(percent|percentage)\\b") to " % ",
        Regex("%\\s+of\\b") to " % × ",

        // Basic arithmetic operators
        Regex("\\b(multiplied\\s+by|multiply\\s+by|multiply|times|into)\\b") to " × ",
        Regex("\\b(divided\\s+by|divide\\s+by|divide|over)\\b") to " ÷ ",
        Regex("\\b(added\\s+to|plus|add)\\b") to " + ",
        Regex("\\b(subtracted\\s+by|subtract|minus|less)\\b") to " __MINUS__ ",
        Regex("\\bnegative\\b") to " __NEG__ ",

        // Constants
        Regex("\\b(pi|pie)\\b") to " π ",
        Regex("\\b(euler's\\s+number|eulers\\s+number|euler)\\b") to " e ",
        Regex("\\b(previous\\s+answer|last\\s+answer|answer|ans)\\b") to " Ans ",

        // Decimal point word
        Regex("\\b(point|dot)\\b") to " . "
    )

    private val FUNC_MARKER_MAP = mapOf(
        "__FUNC_SIN__" to "sin(",
        "__FUNC_COS__" to "cos(",
        "__FUNC_TAN__" to "tan(",
        "__FUNC_ASIN__" to "sin⁻¹(",
        "__FUNC_ACOS__" to "cos⁻¹(",
        "__FUNC_ATAN__" to "tan⁻¹(",
        "__FUNC_LN__" to "ln(",
        "__FUNC_LOG__" to "log(",
        "__FUNC_EXP__" to "exp(",
        "__FUNC_SQRT__" to "√(",
        "__FUNC_CBRT__" to "∛(",
        "__FUNC_ABS__" to "abs("
    )

    /**
     * Parses a list of candidate transcripts returned by SpeechRecognizer, picking the
     * first candidate that produces a valid math command or formula.
     */
    fun parseBestCandidate(candidates: List<String>, autoEvaluateDefault: Boolean = true): VoiceParseResult {
        return parseCandidatesWithAlternatives(candidates, autoEvaluateDefault).primaryResult
    }

    /**
     * Parses all n-best STT candidates, returning the primary parsed result along with
     * distinct alternative formula interpretations so users can one-tap correct an
     * acoustic mishearing by the local speech model.
     */
    fun parseCandidatesWithAlternatives(
        candidates: List<String>,
        autoEvaluateDefault: Boolean = true
    ): VoiceCandidateBundle {
        val cleaned = candidates.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleaned.isEmpty()) {
            return VoiceCandidateBundle("", VoiceParseResult.Unrecognized(""))
        }

        var primaryTranscript = cleaned.first()
        var primaryResult: VoiceParseResult? = null
        val alternatives = mutableListOf<VoiceAlternative>()
        val seenExpressions = mutableSetOf<String>()

        for (candidate in cleaned) {
            val parsed = parse(candidate, autoEvaluateDefault)
            if (primaryResult == null && parsed !is VoiceParseResult.Unrecognized) {
                primaryTranscript = candidate
                primaryResult = parsed
                if (parsed is VoiceParseResult.Formula) {
                    seenExpressions.add(parsed.expression)
                }
            } else if (parsed is VoiceParseResult.Formula &&
                primaryResult is VoiceParseResult.Formula &&
                parsed.expression !in seenExpressions &&
                alternatives.size < 2
            ) {
                seenExpressions.add(parsed.expression)
                alternatives.add(
                    VoiceAlternative(
                        transcript = candidate,
                        rawExpression = parsed.expression,
                        displayExpression = com.example.calculator.engine.MathEvaluator.formatExpressionForDisplay(parsed.expression)
                    )
                )
            }
        }

        return VoiceCandidateBundle(
            matchedTranscript = primaryTranscript,
            primaryResult = primaryResult ?: VoiceParseResult.Unrecognized(cleaned.first()),
            alternatives = alternatives
        )
    }

    fun parse(transcript: String, autoEvaluateDefault: Boolean = true): VoiceParseResult {
        val raw = transcript.trim()
        if (raw.isEmpty()) return VoiceParseResult.Unrecognized(raw)

        var text = raw.lowercase(Locale.US)
            .replace(",", "")
            .replace("–", "-")
            .replace("—", "-")
            .replace("−", "-")
            .replace("×", " × ")
            .replace("÷", " ÷ ")
            .replace("*", " × ")
            .replace("/", " ÷ ")
            .replace("+", " + ")
            .replace("^", " ^ ")
            .replace("(", " ( ")
            .replace(")", " ) ")
            .replace("!", " ! ")
            .replace("%", " % ")
            .replace("√", " __FUNC_SQRT__ ")
            .replace("π", " π ")
            .trim()
            .replace(Regex("\\s+"), " ")

        // Standalone commands
        when (text) {
            "clear", "all clear", "clear all", "reset", "start over", "ac" -> return VoiceParseResult.ClearAll
            "backspace", "delete", "erase", "undo" -> return VoiceParseResult.Backspace
            "equals", "equal", "calculate", "compute", "evaluate" -> return VoiceParseResult.Evaluate
        }

        // Strip conversational prefixes ("what is", "calculate", etc.)
        for (prefix in FILLER_PREFIXES) {
            if (text.startsWith(prefix)) {
                text = text.removePrefix(prefix).trim()
                break
            }
        }

        // Detect and strip trailing "equals" / "calculate"
        var explicitEvaluate = false
        for (suffix in TRAILING_EVAL_PHRASES) {
            if (text.endsWith(" $suffix")) {
                text = text.removeSuffix(" $suffix").trim()
                explicitEvaluate = true
                break
            }
        }
        if (text.endsWith("=")) {
            text = text.removeSuffix("=").trim()
            explicitEvaluate = true
        }

        // Normalize ASCII minus surrounded by spaces vs attached negative sign
        text = text.replace(Regex("(?<=\\s)-(?=\\s)"), " __MINUS__ ")
        text = text.replace(Regex("^-\\s+"), "__MINUS__ ")
        text = text.replace(Regex("(?<=\\d)-(?=\\d)"), " __MINUS__ ")

        // Replace English math phrases with canonical tokens
        for ((regex, replacement) in PHRASE_REPLACEMENTS) {
            text = regex.replace(text, replacement)
        }

        // Split hyphenated compound number words like "forty-eight" or "twenty-six"
        text = text.replace(Regex("(?<=[a-z])-(?=[a-z])"), " ")

        // Expand shorthand scale suffixes emitted by STT (e.g. "1k 26" or "1 k 26" -> "1 thousand 26")
        text = text.replace(Regex("\\b(\\d+)\\s*k\\b"), "$1 thousand")

        // Merge space-grouped thousands like "1 000" -> "1000" (common in some locales/STT outputs)
        text = text.replace(Regex("\\b(\\d{1,3})\\s+000\\b"), "$1000")

        // Handle standalone letter 'x' used by STT for multiplication between values (e.g., "5 x 3")
        text = text.replace(Regex("(?<=\\S)\\s+x\\s+(?=\\S)"), " × ")

        // Handle trailing function names spoken right before a symbol/number without space or at end
        text = text.replace(Regex("\\b(sin|sine|sign)\\b"), " __FUNC_SIN__ ")
        text = text.replace(Regex("\\b(cos|cosine)\\b"), " __FUNC_COS__ ")
        text = text.replace(Regex("\\b(tan|tangent)\\b"), " __FUNC_TAN__ ")
        text = text.replace(Regex("\\b(ln)\\b"), " __FUNC_LN__ ")
        text = text.replace(Regex("\\b(log)\\b"), " __FUNC_LOG__ ")
        text = text.replace(Regex("\\b(exp)\\b"), " __FUNC_EXP__ ")

        val rawWords = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (rawWords.isEmpty()) return VoiceParseResult.Unrecognized(raw)

        // Convert number words to digits and filter into valid math tokens
        val mathTokens = buildMathTokens(rawWords)
        if (mathTokens.isEmpty()) return VoiceParseResult.Unrecognized(raw)

        val startsWithBinaryOp = mathTokens.first() in listOf("+", "×", "÷", "^", "__MINUS__")
        val expression = assembleWithAutoFunctionParens(mathTokens)

        // Ensure the resulting expression contains at least one meaningful operand/operator
        val hasMathContent = expression.any { it.isDigit() || it == 'π' || it == 'e' } ||
            expression.contains("Ans") ||
            startsWithBinaryOp

        if (!hasMathContent || expression.isBlank()) {
            return VoiceParseResult.Unrecognized(raw)
        }

        return VoiceParseResult.Formula(
            expression = expression,
            isChained = startsWithBinaryOp,
            autoEvaluate = explicitEvaluate || autoEvaluateDefault
        )
    }

    private fun buildMathTokens(words: List<String>): List<String> {
        val result = mutableListOf<String>()
        var i = 0

        while (i < words.size) {
            val w = words[i]

            // Skip harmless connecting words like "of", "the", "and" (when not needed)
            if (w == "of" || w == "the" || w == "a" || w == "an" || w == "by" || w == "to") {
                i++
                continue
            }

            // Try parsing a contiguous spoken or hybrid digit/word number (e.g., "one thousand forty eight", "1000 48", "1 thousand 48")
            if (isNumberWord(w) || isNonNegativeInteger(w)) {
                val (numberStr, nextIdx) = parseSpokenNumber(words, i)
                result.add(numberStr)
                i = nextIdx
                continue
            }

            // Already a decimal or negative numeric literal (e.g., "-5", "3.14", "-2.5")
            if (w.matches(Regex("^-?\\d+(\\.\\d+)?$"))) {
                if (w.startsWith("-")) {
                    result.add("__NEG__")
                    result.add(w.substring(1))
                } else {
                    result.add(w)
                }
                i++
                continue
            }

            // Recognized symbolic / function markers
            when {
                w in FUNC_MARKER_MAP -> result.add(w)
                w in setOf("+", "__MINUS__", "__NEG__", "×", "÷", "^", "(", ")", "%", "!", "²", "³", "π", "e", "Ans", ".") -> {
                    result.add(w)
                }
                // Handle "and" inside numbers already consumed; ignore stray filler words if rest is valid
                w == "and" -> Unit
                else -> {
                    // Reject unknown words (including stray 1-letter tokens like "t" or "s") so we
                    // never silently glue two unrelated numbers together and can try better STT candidates.
                    return emptyList()
                }
            }
            i++
        }

        // Merge decimal points with adjacent digits: ["3", ".", "14"] -> ["3.14"], [".", "5"] -> ["0.5"]
        val merged = mutableListOf<String>()
        var idx = 0
        while (idx < result.size) {
            val tok = result[idx]
            if (tok == ".") {
                val prevIsInt = merged.isNotEmpty() && merged.last().matches(Regex("^\\d+$"))
                val nextIsDigits = idx + 1 < result.size && result[idx + 1].matches(Regex("^\\d+$"))
                when {
                    prevIsInt && nextIsDigits -> {
                        val intPart = merged.removeAt(merged.lastIndex)
                        merged.add("$intPart.${result[idx + 1]}")
                        idx += 2
                    }
                    !prevIsInt && nextIsDigits -> {
                        merged.add("0.${result[idx + 1]}")
                        idx += 2
                    }
                    prevIsInt -> {
                        val intPart = merged.removeAt(merged.lastIndex)
                        merged.add("$intPart.")
                        idx++
                    }
                    else -> idx++
                }
            } else {
                merged.add(tok)
                idx++
            }
        }
        return merged
    }

    /**
     * Emits the final expression string, automatically closing spoken function arguments
     * cleanly (e.g. `sin 30 + cos 60` -> `sin(30)+cos(60)`, while respecting explicit
     * spoken parentheses like `sin ( 30 + 60 )` -> `sin(30+60)`).
     */
    private fun assembleWithAutoFunctionParens(tokens: List<String>): String {
        val sb = StringBuilder()
        var pendingAutoCloseCount = 0
        var explicitParenDepthAtAutoOpen = ArrayDeque<Int>()
        var currentExplicitDepth = 0

        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i]
            val mappedFunc = FUNC_MARKER_MAP[tok]

            when {
                mappedFunc != null -> {
                    sb.append(mappedFunc)
                    // If the user explicitly spoke "(" right after the function, consume it without auto-closing
                    if (i + 1 < tokens.size && tokens[i + 1] == "(") {
                        currentExplicitDepth++
                        i += 2
                        continue
                    } else {
                        pendingAutoCloseCount++
                        explicitParenDepthAtAutoOpen.addLast(currentExplicitDepth)
                    }
                }
                tok == "(" -> {
                    sb.append('(')
                    currentExplicitDepth++
                }
                tok == ")" -> {
                    // Close any auto-opened functions inside this paren group first
                    while (pendingAutoCloseCount > 0 &&
                        explicitParenDepthAtAutoOpen.lastOrNull() == currentExplicitDepth
                    ) {
                        sb.append(')')
                        pendingAutoCloseCount--
                        explicitParenDepthAtAutoOpen.removeLast()
                    }
                    if (currentExplicitDepth > 0) {
                        sb.append(')')
                        currentExplicitDepth--
                    }
                }
                tok == "__MINUS__" || tok == "+" || tok == "×" || tok == "÷" -> {
                    // Binary operators terminate an implicit function argument (e.g., "cos 60 + 5" -> "cos(60)+5")
                    while (pendingAutoCloseCount > 0 &&
                        explicitParenDepthAtAutoOpen.lastOrNull() == currentExplicitDepth &&
                        sb.isNotEmpty() && sb.last() != '('
                    ) {
                        sb.append(')')
                        pendingAutoCloseCount--
                        explicitParenDepthAtAutoOpen.removeLast()
                    }
                    sb.append(if (tok == "__MINUS__") "−" else tok)
                }
                tok == "__NEG__" -> {
                    sb.append('−')
                }
                else -> {
                    sb.append(tok)
                }
            }
            i++
        }

        // Close any remaining auto-opened function parentheses cleanly
        while (pendingAutoCloseCount > 0) {
            if (sb.isNotEmpty() && sb.last() != '(') {
                sb.append(')')
            }
            pendingAutoCloseCount--
        }

        return sb.toString()
    }

    private fun isNumberWord(word: String): Boolean =
        word in ONES || word in TENS || word in SCALES

    private fun isNonNegativeInteger(word: String): Boolean =
        word.matches(Regex("^\\d+$")) && word.length <= 15

    /**
     * Checks whether [next] fits cleanly into the trailing zero place-value slots of [acc].
     * Examples:
     * - 1000 + 48 -> true (1048)
     * - 200 + 35 -> true (235)
     * - 40 + 8 -> true (48)
     * - 10 + 5 -> false (English uses "fifteen", not "ten five")
     * - 12 + 34 -> false
     */
    private fun canMergePlaceValue(acc: Long, next: Long): Boolean {
        if (acc <= 0L || next <= 0L) return false
        var tail = 1L
        var temp = acc
        while (temp > 0L && temp % 10L == 0L) {
            tail *= 10L
            temp /= 10L
        }
        if (tail < 10L || next >= tail) return false
        if (tail == 10L && (acc % 100L) !in 20L..90L) return false
        return true
    }

    private fun parseSpokenNumber(words: List<String>, startIndex: Int): Pair<String, Int> {
        var i = startIndex
        var total = 0L
        var current = 0L
        var hasValue = false

        // Special case: spoken digit-by-digit after a decimal point (e.g. "point one four" or "point 0 5")
        val afterPoint = startIndex > 0 && words[startIndex - 1] == "."
        if (afterPoint) {
            val digits = StringBuilder()
            while (i < words.size) {
                val w = words[i]
                val oneVal = ONES[w]
                when {
                    oneVal != null && oneVal in 0..9 -> {
                        digits.append(oneVal)
                        i++
                    }
                    isNonNegativeInteger(w) -> {
                        digits.append(w)
                        i++
                    }
                    else -> break
                }
            }
            if (digits.isNotEmpty()) {
                return digits.toString() to i
            }
        }

        while (i < words.size) {
            val w = words[i]
            when {
                w == "and" -> {
                    if (i + 1 < words.size && (isNumberWord(words[i + 1]) || isNonNegativeInteger(words[i + 1]))) {
                        i++
                    } else {
                        break
                    }
                }
                w in ONES -> {
                    val v = ONES.getValue(w)
                    if (!hasValue) {
                        current = v
                        hasValue = true
                        i++
                    } else if (current == 0L && canMergePlaceValue(total, v)) {
                        current = v
                        i++
                    } else if (canMergePlaceValue(current, v)) {
                        current += v
                        i++
                    } else {
                        break
                    }
                }
                w in TENS -> {
                    val v = TENS.getValue(w)
                    if (!hasValue) {
                        current = v
                        hasValue = true
                        i++
                    } else if (current == 0L && canMergePlaceValue(total, v)) {
                        current = v
                        i++
                    } else if (canMergePlaceValue(current, v)) {
                        current += v
                        i++
                    } else {
                        break
                    }
                }
                w == "hundred" || w == "hundreds" -> {
                    if (!hasValue) {
                        current = 100L
                        hasValue = true
                        i++
                    } else if (current in 1L..99L) {
                        current *= 100L
                        i++
                    } else if (current == 0L && canMergePlaceValue(total, 100L)) {
                        current = 100L
                        i++
                    } else {
                        break
                    }
                }
                w in SCALES -> {
                    val scale = SCALES.getValue(w)
                    val chunk = if (current == 0L) 1L else current
                    total += chunk * scale
                    current = 0L
                    hasValue = true
                    i++
                }
                isNonNegativeInteger(w) -> {
                    val v = w.toLongOrNull() ?: break
                    if (!hasValue) {
                        // Preserve leading zeros if this is a standalone literal like "0"
                        if (w.length > 1 && w.startsWith("0")) {
                            return w to (i + 1)
                        }
                        current = v
                        hasValue = true
                        i++
                    } else if (current == 0L && canMergePlaceValue(total, v)) {
                        current = v
                        i++
                    } else if (canMergePlaceValue(current, v)) {
                        current += v
                        i++
                    } else {
                        break
                    }
                }
                else -> break
            }
        }
        return (total + current).toString() to i
    }
}
