package com.example.calculator.bill

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

enum class BillScannerEngine {
    GEMINI_FLASH_LITE,
    OFFLINE_OCR
}

@Immutable
data class BillLineItem(
    val id: Long,
    val name: String,
    val price: Double,
    val included: Boolean = true
)

@Immutable
data class BillScanResult(
    val merchantName: String,
    val currencySymbol: String = "",
    val items: List<BillLineItem>,
    val tax: Double = 0.0,
    val discount: Double = 0.0,
    val roundOff: Double = 0.0,
    val printedTotal: Double? = null,
    val rawOcrText: String = "",
    val engineUsed: BillScannerEngine = BillScannerEngine.GEMINI_FLASH_LITE,
    val isPlaceholder: Boolean = false
) {
    val itemsSubtotal: Double
        get() = items.filter { it.included }.sumOf { it.price }

    val calculatedTotal: Double
        get() = (itemsSubtotal + tax - discount + roundOff).coerceAtLeast(0.0)

    val totalDifference: Double?
        get() = printedTotal?.let { calculatedTotal - it }

    val isTotalMatching: Boolean
        get() = totalDifference?.let { abs(it) < 0.015 } ?: true

    fun toSumFormula(): String {
        val activePrices = items.filter { it.included && it.price > 0.0 }.map { formatPlainPrice(it.price) }
        val parts = mutableListOf<String>()
        parts.addAll(activePrices)
        if (tax > 0.0) {
            parts.add(formatPlainPrice(tax))
        }
        var formula = if (parts.isEmpty()) "0" else parts.joinToString("+")
        if (discount > 0.0) {
            formula = "$formula−${formatPlainPrice(discount)}"
        }
        if (roundOff > 0.004) {
            formula = "$formula+${formatPlainPrice(roundOff)}"
        } else if (roundOff < -0.004) {
            formula = "$formula−${formatPlainPrice(abs(roundOff))}"
        }
        return formula
    }

    private fun formatPlainPrice(value: Double): String {
        val rounded = round(value * 100.0) / 100.0
        return if (rounded == floor(rounded)) {
            rounded.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
        }
    }
}
