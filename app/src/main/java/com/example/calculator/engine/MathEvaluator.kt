package com.example.calculator.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.E
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class AngleMode {
    DEG,
    RAD
}

enum class EvalErrorType {
    DIVIDE_BY_ZERO,
    DOMAIN,
    OVERFLOW,
    SYNTAX
}

sealed interface EvalResult {
    data class Success(val value: Double, val formatted: String) : EvalResult
    data class Error(val type: EvalErrorType) : EvalResult
}

private class EvalException(val errorType: EvalErrorType) : RuntimeException()

/**
 * Recursive-descent mathematical expression evaluator supporting both standard
 * arithmetic and scientific functions (trig, inverse trig, log, ln, exp, roots,
 * powers, factorials, constants, implicit multiplication, and smart percentages).
 */
object MathEvaluator {

    private const val ZERO_SNAP_EPSILON = 1e-12
    private const val MAX_FACTORIAL = 170

    private sealed interface Token {
        data class Number(val value: Double) : Token
        data class Constant(val name: String) : Token
        data class Function(val name: String) : Token
        data class Operator(val symbol: Char) : Token // +, -, *, /, ^
        data object Percent : Token
        data object Factorial : Token
        data object Square : Token
        data object Cube : Token
        data object LeftParen : Token
        data object RightParen : Token
    }

    fun evaluate(
        expression: String,
        angleMode: AngleMode = AngleMode.DEG,
        lastAnswer: Double = 0.0
    ): EvalResult {
        val cleaned = expression.trim()
        if (cleaned.isEmpty()) return EvalResult.Error(EvalErrorType.SYNTAX)

        return try {
            val rawTokens = tokenize(cleaned)
            if (rawTokens.isEmpty()) return EvalResult.Error(EvalErrorType.SYNTAX)

            val tokens = insertImplicitMultiplication(autoCloseParentheses(rawTokens))
            val parser = Parser(tokens, angleMode, lastAnswer)
            val result = parser.parseExpression()
            if (!parser.isAtEnd()) {
                return EvalResult.Error(EvalErrorType.SYNTAX)
            }
            if (result.isNaN()) {
                return EvalResult.Error(EvalErrorType.DOMAIN)
            }
            if (result.isInfinite()) {
                return EvalResult.Error(EvalErrorType.OVERFLOW)
            }
            val snapped = if (abs(result) < 1e-15 && result != 0.0) 0.0 else result
            EvalResult.Success(snapped, formatNumber(snapped))
        } catch (e: EvalException) {
            EvalResult.Error(e.errorType)
        } catch (_: Exception) {
            EvalResult.Error(EvalErrorType.SYNTAX)
        }
    }

    /**
     * Evaluates the expression for live preview while typing. Returns null if the
     * expression is incomplete, invalid, or just a plain single number.
     */
    fun evaluateLivePreview(
        expression: String,
        angleMode: AngleMode = AngleMode.DEG,
        lastAnswer: Double = 0.0
    ): String? {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) return null

        // Do not preview if input is just a plain literal number (with optional leading minus)
        if (trimmed.matches(Regex("^[−-]?\\d+(\\.\\d*)?$"))) return null

        // Trim trailing dangling binary operators for smoother live preview while typing
        val sanitized = trimmed.trimEnd('+', '−', '-', '×', '*', '÷', '/', '^', '(')
        if (sanitized.isEmpty() || sanitized.matches(Regex("^[−-]?\\d+(\\.\\d*)?$"))) return null

        return when (val res = evaluate(sanitized, angleMode, lastAnswer)) {
            is EvalResult.Success -> res.formatted
            is EvalResult.Error -> null
        }
    }

    /**
     * Formats a computed Double into a clean human-readable string:
     * - Strips floating-point noise (e.g. 0.1 + 0.2 -> 0.3)
     * - Inserts thousands commas for readability
     * - Uses clean scientific notation for very large or tiny magnitudes
     */
    fun formatNumber(value: Double): String {
        if (value.isNaN()) return "Error"
        if (value.isInfinite()) return "Overflow"
        if (value == 0.0 || abs(value) == 0.0) return "0"

        val absVal = abs(value)
        // Round to 12 significant digits via BigDecimal to eliminate IEEE-754 representation artifacts
        val rounded = try {
            BigDecimal.valueOf(value)
                .round(MathContext(12, RoundingMode.HALF_UP))
                .stripTrailingZeros()
        } catch (_: Exception) {
            return value.toString()
        }

        if (rounded.compareTo(BigDecimal.ZERO) == 0) return "0"

        val useSci = absVal >= 1e12 || (absVal > 0.0 && absVal < 1e-7)
        if (useSci) {
            val sci = rounded.toString()
            return if (sci.contains('E') || sci.contains('e')) {
                sci.uppercase().replace("E+", "E")
            } else {
                val formatted = String.format(java.util.Locale.US, "%.8E", value)
                val parts = formatted.split("E")
                val mantissa = parts[0].trimEnd('0').trimEnd('.')
                val exp = parts[1].toInt()
                "${mantissa}E$exp"
            }
        }

        val plain = rounded.toPlainString()
        return addThousandsCommas(plain)
    }

    /**
     * Formats a raw expression string for display with subtle grouping commas inside
     * numeric literals and clean spacing around binary operators.
     */
    fun formatExpressionForDisplay(raw: String): String {
        if (raw.isEmpty()) return "0"
        val sb = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch.isDigit() || (ch == '.' && (i + 1 < raw.length && raw[i + 1].isDigit()))) {
                val start = i
                while (i < raw.length && (raw[i].isDigit() || raw[i] == '.')) {
                    i++
                }
                val numSegment = raw.substring(start, i)
                sb.append(addThousandsCommasToInput(numSegment))
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun addThousandsCommas(plainNumber: String): String {
        val isNegative = plainNumber.startsWith("-")
        val unsigned = if (isNegative) plainNumber.substring(1) else plainNumber
        val parts = unsigned.split(".")
        val intPart = parts[0]
        val groupedInt = groupDigits(intPart)
        val prefix = if (isNegative) "−" else ""
        return if (parts.size > 1) "$prefix$groupedInt.${parts[1]}" else "$prefix$groupedInt"
    }

    private fun addThousandsCommasToInput(segment: String): String {
        if (segment.startsWith(".")) return segment
        val dotIndex = segment.indexOf('.')
        return if (dotIndex == -1) {
            groupDigits(segment)
        } else {
            val intPart = segment.substring(0, dotIndex)
            val fracPart = segment.substring(dotIndex)
            "${groupDigits(intPart)}$fracPart"
        }
    }

    private fun groupDigits(digits: String): String {
        if (digits.length <= 3) return digits
        val sb = StringBuilder()
        val rem = digits.length % 3
        for (idx in digits.indices) {
            if (idx > 0 && (idx - rem) % 3 == 0) {
                sb.append(',')
            }
            sb.append(digits[idx])
        }
        return sb.toString()
    }

    private fun tokenize(input: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        val n = input.length

        while (i < n) {
            val c = input[i]
            when {
                c.isWhitespace() || c == ',' -> i++

                c.isDigit() || c == '.' -> {
                    val start = i
                    var dotCount = 0
                    while (i < n && (input[i].isDigit() || input[i] == '.')) {
                        if (input[i] == '.') {
                            dotCount++
                            if (dotCount > 1) throw EvalException(EvalErrorType.SYNTAX)
                        }
                        i++
                    }
                    // Optional scientific notation exponent like 1.5E-4 or 2E10 (uppercase E only so lowercase 'e' stays Euler's constant)
                    if (i < n && input[i] == 'E' &&
                        (i + 1 < n && (input[i + 1].isDigit() ||
                            ((input[i + 1] == '+' || input[i + 1] == '-' || input[i + 1] == '−') &&
                                i + 2 < n && input[i + 2].isDigit())))
                    ) {
                        i++ // consume E
                        if (input[i] == '+' || input[i] == '-' || input[i] == '−') {
                            i++
                        }
                        while (i < n && input[i].isDigit()) {
                            i++
                        }
                    }
                    val numStr = input.substring(start, i).replace('−', '-')
                    val parsed = numStr.toDoubleOrNull()
                        ?: throw EvalException(EvalErrorType.SYNTAX)
                    tokens.add(Token.Number(parsed))
                }

                c == '+' -> {
                    tokens.add(Token.Operator('+'))
                    i++
                }
                c == '-' || c == '−' -> {
                    tokens.add(Token.Operator('-'))
                    i++
                }
                c == '×' || c == '*' -> {
                    tokens.add(Token.Operator('*'))
                    i++
                }
                c == '÷' || c == '/' -> {
                    tokens.add(Token.Operator('/'))
                    i++
                }
                c == '^' -> {
                    tokens.add(Token.Operator('^'))
                    i++
                }
                c == '(' -> {
                    tokens.add(Token.LeftParen)
                    i++
                }
                c == ')' -> {
                    tokens.add(Token.RightParen)
                    i++
                }
                c == '%' -> {
                    tokens.add(Token.Percent)
                    i++
                }
                c == '!' -> {
                    tokens.add(Token.Factorial)
                    i++
                }
                c == '²' -> {
                    tokens.add(Token.Square)
                    i++
                }
                c == '³' -> {
                    tokens.add(Token.Cube)
                    i++
                }
                c == 'π' -> {
                    tokens.add(Token.Constant("pi"))
                    i++
                }
                c == '√' -> {
                    tokens.add(Token.Function("sqrt"))
                    i++
                }
                c == '∛' -> {
                    tokens.add(Token.Function("cbrt"))
                    i++
                }
                c.isLetter() -> {
                    val start = i
                    while (i < n && (input[i].isLetter() || input[i] == '⁻' || input[i] == '¹')) {
                        i++
                    }
                    val word = input.substring(start, i)
                    when (word.lowercase()) {
                        "pi" -> tokens.add(Token.Constant("pi"))
                        "e" -> tokens.add(Token.Constant("e"))
                        "ans" -> tokens.add(Token.Constant("ans"))
                        "sin", "cos", "tan",
                        "asin", "acos", "atan",
                        "ln", "log", "exp", "sqrt", "cbrt", "abs" -> {
                            tokens.add(Token.Function(word.lowercase()))
                        }
                        "sin⁻¹" -> tokens.add(Token.Function("asin"))
                        "cos⁻¹" -> tokens.add(Token.Function("acos"))
                        "tan⁻¹" -> tokens.add(Token.Function("atan"))
                        else -> throw EvalException(EvalErrorType.SYNTAX)
                    }
                }
                else -> throw EvalException(EvalErrorType.SYNTAX)
            }
        }
        return tokens
    }

    private fun autoCloseParentheses(tokens: List<Token>): List<Token> {
        var openCount = 0
        for (token in tokens) {
            when (token) {
                Token.LeftParen -> openCount++
                Token.RightParen -> if (openCount > 0) openCount--
                else -> Unit
            }
        }
        if (openCount <= 0) return tokens
        val result = tokens.toMutableList()
        repeat(openCount) { result.add(Token.RightParen) }
        return result
    }

    private fun insertImplicitMultiplication(tokens: List<Token>): List<Token> {
        if (tokens.size < 2) return tokens
        val result = mutableListOf<Token>()
        for (i in tokens.indices) {
            val current = tokens[i]
            if (i > 0) {
                val prev = tokens[i - 1]
                val prevEndsValue = prev is Token.Number ||
                    prev is Token.Constant ||
                    prev is Token.RightParen ||
                    prev is Token.Factorial ||
                    prev is Token.Square ||
                    prev is Token.Cube ||
                    prev is Token.Percent

                val currentStartsValue = current is Token.LeftParen ||
                    current is Token.Constant ||
                    current is Token.Function ||
                    (current is Token.Number && prev !is Token.Number)

                if (prevEndsValue && currentStartsValue) {
                    result.add(Token.Operator('*'))
                }
            }
            result.add(current)
        }
        return result
    }

    private class Parser(
        private val tokens: List<Token>,
        private val angleMode: AngleMode,
        private val lastAnswer: Double
    ) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= tokens.size

        private fun peek(): Token? = tokens.getOrNull(pos)

        private fun consume(): Token = tokens[pos++]

        // Addition & Subtraction (with smart percentage semantics: a + b% = a + a*(b/100))
        fun parseExpression(): Double {
            var left = parseTerm()
            while (true) {
                val next = peek()
                if (next is Token.Operator && (next.symbol == '+' || next.symbol == '-')) {
                    consume()
                    val termStartPos = pos
                    val right = parseTerm()
                    val isStandalonePercentTerm =
                        pos > termStartPos && tokens[pos - 1] is Token.Percent
                    val adjustedRight = if (isStandalonePercentTerm) {
                        left * right
                    } else {
                        right
                    }
                    left = if (next.symbol == '+') left + adjustedRight else left - adjustedRight
                } else {
                    break
                }
            }
            return left
        }

        // Multiplication & Division
        private fun parseTerm(): Double {
            var left = parseUnary()
            while (true) {
                val next = peek()
                if (next is Token.Operator && (next.symbol == '*' || next.symbol == '/')) {
                    consume()
                    val right = parseUnary()
                    left = if (next.symbol == '*') {
                        left * right
                    } else {
                        if (abs(right) == 0.0) throw EvalException(EvalErrorType.DIVIDE_BY_ZERO)
                        left / right
                    }
                } else {
                    break
                }
            }
            return left
        }

        // Unary + / - (binds looser than exponentiation so -2^2 = -4, matching standard math)
        private fun parseUnary(): Double {
            val next = peek()
            if (next is Token.Operator && (next.symbol == '+' || next.symbol == '-')) {
                consume()
                val operand = parseUnary()
                return if (next.symbol == '-') -operand else operand
            }
            return parsePower()
        }

        // Exponentiation (right-associative: 2^3^2 = 2^(3^2) = 512)
        private fun parsePower(): Double {
            val base = parsePostfix()
            val next = peek()
            if (next is Token.Operator && next.symbol == '^') {
                consume()
                val exponent = parseUnary()
                if (base < 0.0 && exponent != floor(exponent)) {
                    throw EvalException(EvalErrorType.DOMAIN)
                }
                if (base == 0.0 && exponent < 0.0) {
                    throw EvalException(EvalErrorType.DIVIDE_BY_ZERO)
                }
                val res = base.pow(exponent)
                if (res.isNaN()) throw EvalException(EvalErrorType.DOMAIN)
                if (res.isInfinite()) throw EvalException(EvalErrorType.OVERFLOW)
                return res
            }
            return base
        }

        // Postfix operators: !, %, ², ³
        private fun parsePostfix(): Double {
            var value = parsePrimary()
            while (true) {
                when (peek()) {
                    Token.Percent -> {
                        consume()
                        value /= 100.0
                    }
                    Token.Factorial -> {
                        consume()
                        value = computeFactorial(value)
                    }
                    Token.Square -> {
                        consume()
                        value = value * value
                        if (value.isInfinite()) throw EvalException(EvalErrorType.OVERFLOW)
                    }
                    Token.Cube -> {
                        consume()
                        value = value * value * value
                        if (value.isInfinite()) throw EvalException(EvalErrorType.OVERFLOW)
                    }
                    else -> break
                }
            }
            return value
        }

        private fun parsePrimary(): Double {
            val token = peek() ?: throw EvalException(EvalErrorType.SYNTAX)
            return when (token) {
                is Token.Number -> {
                    consume()
                    token.value
                }
                is Token.Constant -> {
                    consume()
                    when (token.name) {
                        "pi" -> PI
                        "e" -> E
                        "ans" -> lastAnswer
                        else -> throw EvalException(EvalErrorType.SYNTAX)
                    }
                }
                is Token.Function -> {
                    consume()
                    val arg = if (peek() == Token.LeftParen) {
                        consume()
                        val inner = parseExpression()
                        if (peek() != Token.RightParen) {
                            throw EvalException(EvalErrorType.SYNTAX)
                        }
                        consume()
                        inner
                    } else {
                        parseUnary()
                    }
                    applyFunction(token.name, arg)
                }
                Token.LeftParen -> {
                    consume()
                    val inner = parseExpression()
                    if (peek() != Token.RightParen) {
                        throw EvalException(EvalErrorType.SYNTAX)
                    }
                    consume()
                    inner
                }
                else -> throw EvalException(EvalErrorType.SYNTAX)
            }
        }

        private fun applyFunction(name: String, arg: Double): Double {
            val result = when (name) {
                "sin" -> {
                    if (angleMode == AngleMode.DEG) {
                        val mod = ((arg % 360.0) + 360.0) % 360.0
                        if (abs(mod) < ZERO_SNAP_EPSILON ||
                            abs(mod - 180.0) < ZERO_SNAP_EPSILON ||
                            abs(mod - 360.0) < ZERO_SNAP_EPSILON
                        ) {
                            0.0
                        } else {
                            sin(Math.toRadians(arg))
                        }
                    } else {
                        snapNearZero(sin(arg))
                    }
                }
                "cos" -> {
                    if (angleMode == AngleMode.DEG) {
                        val mod = ((arg % 360.0) + 360.0) % 360.0
                        if (abs(mod - 90.0) < ZERO_SNAP_EPSILON ||
                            abs(mod - 270.0) < ZERO_SNAP_EPSILON
                        ) {
                            0.0
                        } else {
                            cos(Math.toRadians(arg))
                        }
                    } else {
                        snapNearZero(cos(arg))
                    }
                }
                "tan" -> {
                    if (angleMode == AngleMode.DEG) {
                        val mod = ((arg % 180.0) + 180.0) % 180.0
                        if (abs(mod - 90.0) < ZERO_SNAP_EPSILON) {
                            throw EvalException(EvalErrorType.DOMAIN)
                        }
                        if (abs(mod) < ZERO_SNAP_EPSILON || abs(mod - 180.0) < ZERO_SNAP_EPSILON) {
                            0.0
                        } else {
                            tan(Math.toRadians(arg))
                        }
                    } else {
                        val cosVal = cos(arg)
                        if (abs(cosVal) < 1e-15) throw EvalException(EvalErrorType.DOMAIN)
                        snapNearZero(tan(arg))
                    }
                }
                "asin" -> {
                    if (arg < -1.0 || arg > 1.0) throw EvalException(EvalErrorType.DOMAIN)
                    val rad = asin(arg)
                    if (angleMode == AngleMode.DEG) Math.toDegrees(rad) else rad
                }
                "acos" -> {
                    if (arg < -1.0 || arg > 1.0) throw EvalException(EvalErrorType.DOMAIN)
                    val rad = acos(arg)
                    if (angleMode == AngleMode.DEG) Math.toDegrees(rad) else rad
                }
                "atan" -> {
                    val rad = atan(arg)
                    if (angleMode == AngleMode.DEG) Math.toDegrees(rad) else rad
                }
                "ln" -> {
                    if (arg <= 0.0) throw EvalException(EvalErrorType.DOMAIN)
                    ln(arg)
                }
                "log" -> {
                    if (arg <= 0.0) throw EvalException(EvalErrorType.DOMAIN)
                    log10(arg)
                }
                "exp" -> {
                    val res = exp(arg)
                    if (res.isInfinite()) throw EvalException(EvalErrorType.OVERFLOW)
                    res
                }
                "sqrt" -> {
                    if (arg < 0.0) throw EvalException(EvalErrorType.DOMAIN)
                    sqrt(arg)
                }
                "cbrt" -> cbrt(arg)
                "abs" -> abs(arg)
                else -> throw EvalException(EvalErrorType.SYNTAX)
            }
            if (result.isNaN()) throw EvalException(EvalErrorType.DOMAIN)
            if (result.isInfinite()) throw EvalException(EvalErrorType.OVERFLOW)
            return result
        }

        private fun computeFactorial(value: Double): Double {
            if (value < 0.0 || value != floor(value)) {
                throw EvalException(EvalErrorType.DOMAIN)
            }
            if (value > MAX_FACTORIAL) {
                throw EvalException(EvalErrorType.OVERFLOW)
            }
            var acc = 1.0
            val limit = value.toInt()
            for (k in 2..limit) {
                acc *= k
                if (acc.isInfinite()) throw EvalException(EvalErrorType.OVERFLOW)
            }
            return acc
        }

        private fun snapNearZero(v: Double): Double =
            if (abs(v) < ZERO_SNAP_EPSILON) 0.0 else v
    }
}
