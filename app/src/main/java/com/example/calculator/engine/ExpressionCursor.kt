package com.example.calculator.engine

data class FormattedExpressionMapping(
    val displayText: String,
    private val rawToDisplay: IntArray,
    private val displayToRaw: IntArray
) {
    fun rawToDisplayOffset(rawOffset: Int): Int {
        if (rawToDisplay.isEmpty()) return 0
        val clamped = rawOffset.coerceIn(0, rawToDisplay.lastIndex)
        return rawToDisplay[clamped]
    }

    fun displayToRawOffset(displayOffset: Int): Int {
        if (displayToRaw.isEmpty()) return 0
        val clamped = displayOffset.coerceIn(0, displayToRaw.lastIndex)
        return displayToRaw[clamped]
    }
}

/**
 * Handles atomic scientific token boundaries (so the cursor never splits tokens
 * like "sin(", "cos⁻¹(", "exp(", "Ans") and provides exact bidirectional offset
 * mapping between raw expressions and comma-formatted display text.
 */
object ExpressionCursorHelper {

    val ATOMIC_TOKENS = listOf(
        "sin⁻¹(", "cos⁻¹(", "tan⁻¹(",
        "sin(", "cos(", "tan(",
        "exp(", "log(", "ln(",
        "abs(", "√(", "∛(",
        "10^(", "e^(", "2^(",
        "Ans"
    )

    fun computeValidStops(raw: String): List<Int> {
        val stops = mutableListOf(0)
        var i = 0
        while (i < raw.length) {
            val matched = ATOMIC_TOKENS.firstOrNull { raw.startsWith(it, startIndex = i) }
            i += matched?.length ?: 1
            stops.add(i)
        }
        return stops
    }

    fun snapToNearestStop(raw: String, rawOffset: Int): Int {
        val clamped = rawOffset.coerceIn(0, raw.length)
        val stops = computeValidStops(raw)
        var best = stops.first()
        var bestDist = kotlin.math.abs(best - clamped)
        for (stop in stops) {
            val dist = kotlin.math.abs(stop - clamped)
            if (dist < bestDist) {
                best = stop
                bestDist = dist
            }
        }
        return best
    }

    fun moveLeft(raw: String, currentPos: Int): Int {
        val clamped = currentPos.coerceIn(0, raw.length)
        val stops = computeValidStops(raw)
        return stops.lastOrNull { it < clamped } ?: 0
    }

    fun moveRight(raw: String, currentPos: Int): Int {
        val clamped = currentPos.coerceIn(0, raw.length)
        val stops = computeValidStops(raw)
        return stops.firstOrNull { it > clamped } ?: raw.length
    }

    fun tokenStartBefore(raw: String, currentPos: Int): Int {
        val clamped = currentPos.coerceIn(0, raw.length)
        if (clamped == 0) return 0
        return moveLeft(raw, clamped)
    }

    fun formatWithCursorMapping(raw: String): FormattedExpressionMapping {
        if (raw.isEmpty()) {
            return FormattedExpressionMapping(
                displayText = "0",
                rawToDisplay = intArrayOf(0),
                displayToRaw = intArrayOf(0, 0)
            )
        }

        val displayBuilder = StringBuilder()
        val rawToDisplay = IntArray(raw.length + 1)
        val displayToRawList = mutableListOf<Int>()

        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch.isDigit() || (ch == '.' && (i + 1 < raw.length && raw[i + 1].isDigit()))) {
                val start = i
                while (i < raw.length && (raw[i].isDigit() || raw[i] == '.')) {
                    i++
                }
                val segment = raw.substring(start, i)
                val dotIdx = segment.indexOf('.')
                val intLen = if (dotIdx == -1) segment.length else dotIdx
                val rem = intLen % 3

                for (segIdx in segment.indices) {
                    val rawIdx = start + segIdx
                    rawToDisplay[rawIdx] = displayBuilder.length
                    if (segIdx > 0 && segIdx < intLen && intLen > 3 && (segIdx - rem) % 3 == 0) {
                        displayToRawList.add(rawIdx)
                        displayBuilder.append(',')
                    }
                    displayToRawList.add(rawIdx)
                    displayBuilder.append(segment[segIdx])
                }
            } else {
                rawToDisplay[i] = displayBuilder.length
                displayToRawList.add(i)
                displayBuilder.append(ch)
                i++
            }
        }

        rawToDisplay[raw.length] = displayBuilder.length
        displayToRawList.add(raw.length)

        return FormattedExpressionMapping(
            displayText = displayBuilder.toString(),
            rawToDisplay = rawToDisplay,
            displayToRaw = displayToRawList.toIntArray()
        )
    }
}
