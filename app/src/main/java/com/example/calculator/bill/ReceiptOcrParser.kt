package com.example.calculator.bill

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * Pure Kotlin representation of a recognized OCR text line with its 2D bounding box.
 */
data class OcrLine(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val centerY: Float get() = (top + bottom) / 2f
    val height: Int get() = max(1, bottom - top)
}

/**
 * Layout-aware on-device receipt & invoice parser.
 * Reconstructs horizontal rows from 2D bounding boxes (handling tabular printing bills,
 * multi-column invoices, cash memos, and thermal receipts) and extracts prices, tax,
 * discount, round-off, printed total, and actual detected currency (never inventing "$").
 */
object ReceiptOcrParser {

    private data class RowCluster(
        val segments: MutableList<OcrLine>
    ) {
        val avgCenterY: Float
            get() = segments.map { it.centerY }.average().toFloat()

        val avgHeight: Float
            get() = segments.map { it.height }.average().toFloat()

        fun mergedText(): String = segments
            .sortedBy { it.left }
            .joinToString("  ") { it.text.trim() }
            .trim()
    }

    private data class AmountMatch(
        val value: Double,
        val startIndex: Int,
        val endIndex: Int,
        val rawToken: String,
        val hasDecimal: Boolean,
        val hasCurrencyPrefix: Boolean,
        val hasMoneySuffix: Boolean,
        val isNegative: Boolean
    )

    private val METADATA_LINE_PATTERNS = listOf(
        // Invoice / Bill / Cash Memo / Book / Challan / Serial / Receipt / Order numbers
        Regex(
            """\b(invoice|inv\.?|bill|b\.?|cash\s*memo|memo|receipt|rcpt\.?|order|voucher|slip|token|ref\.?|reference|txn|transaction|utr|auth|approval|book|challan|est\.?|estimate|doc\.?|folio|serial|s\.?|sl\.?|sr\.?)\s*(no\.?|num|number|#|id)\s*[:\-#.]?\s*[a-z0-9/\-]+""",
            RegexOption.IGNORE_CASE
        ),
        // Standalone "No. 452", "No: 452", "No 452", "#452"
        Regex("""(^|\s)(no\.?|#)\s*[:\-#.]?\s*\d[\w/\-]*""", RegexOption.IGNORE_CASE),
        // Header labels whose number may sit on the same or following line
        Regex(
            """\b(bill\s*no\.?|invoice\s*no\.?|inv\.?\s*no\.?|memo\s*no\.?|receipt\s*no\.?|book\s*no\.?|challan\s*no\.?|sl\.?\s*no\.?|sr\.?\s*no\.?|s\.?\s*no\.?|b\.?\s*no\.?|order\s*no\.?)\b""",
            RegexOption.IGNORE_CASE
        ),
        Regex("""\b(gstin|gst\s*no|tin|pan|cin|hsn|sac|fssai|reg\.?\s*no|dl\.?\s*no)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(phone|ph\.?|mob\.?|mobile|tel\.?|contact|fax|whatsapp|call|cell)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(date|time|dated|dt\.?)\s*[:\-]?\s*\d""", RegexOption.IGNORE_CASE),
        Regex("""\b(pin\s*code|pincode|zip\s*code|postal)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(page\s*\d+|copy\s*\d+)\b""", RegexOption.IGNORE_CASE),
        Regex("""^\s*(m/s\.?|name\s*:|customer\s*:|to\s*:|buyer\s*:|address\s*:|addr\.?\s*:|party\s*:)""", RegexOption.IGNORE_CASE),
        Regex("""\b(rupees\s*in\s*words|rs\.?\s*in\s*words|in\s*words|amount\s*in\s*words|e\.?\s*&\s*o\.?\s*e\.?|authorised\s*signatory|signature)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(www\.|https?://|@)\S+""", RegexOption.IGNORE_CASE),
        Regex("""\b(thank\s*you|thanks|visit\s*again|welcome|have\s*a\s*nice|goods\s*once\s*sold|subject\s*to)\b""", RegexOption.IGNORE_CASE)
    )

    private val PENDING_METADATA_LABEL_REGEX = Regex(
        """^\s*(bill\s*no\.?|invoice\s*no\.?|inv\.?\s*no\.?|memo\s*no\.?|receipt\s*no\.?|book\s*no\.?|challan\s*no\.?|sl\.?\s*no\.?|sr\.?\s*no\.?|s\.?\s*no\.?|b\.?\s*no\.?|no\.?|date|dt\.?)\s*[:\-#.]?\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val TABLE_HEADER_KEYWORDS = setOf(
        "sno", "s.no", "sl", "sl.no", "sr", "sr.no", "no", "item", "items", "particular",
        "particulars", "description", "desc", "details", "product", "service", "qty", "qnty",
        "quantity", "nos", "pcs", "units", "rate", "price", "mrp", "unit", "amt", "amount",
        "total", "hsn", "sac", "disc", "rs", "ps", "rupees", "paise"
    )

    private val PAYMENT_LINE_REGEX = Regex(
        """\b(cash|change|tendered|balance|bal\.?\s*due|paid|payment|upi|gpay|phonepe|paytm|card|visa|mastercard|rupay|amex|credit\s*card|debit\s*card|cheque|bank\s*transfer|neft|rtgs)\b""",
        RegexOption.IGNORE_CASE
    )

    private val GRAND_TOTAL_REGEX = Regex(
        """\b(grand\s*total|net\s*total|net\s*amount|net\s*payable|amount\s*payable|total\s*payable|bill\s*total|bill\s*amount|invoice\s*total|invoice\s*amount|final\s*total|final\s*amount|total\s*amount|total\s*due|amount\s*due|total\s*rs\.?|total)\b""",
        RegexOption.IGNORE_CASE
    )

    private val NON_MONEY_TOTAL_REGEX = Regex(
        """\btotal\s*(qty|qnty|quantity|items?|pcs|pieces|units?|copies|pages?|sheets?|nos\.?|lines?)\b""",
        RegexOption.IGNORE_CASE
    )

    private val SUBTOTAL_REGEX = Regex(
        """\b(sub\s*-?\s*total|taxable\s*(value|amount|amt)|gross\s*(total|amount|amt)|item\s*total|items\s*total|basic\s*amount)\b""",
        RegexOption.IGNORE_CASE
    )

    private val TAX_REGEX = Regex(
        """\b(cgst|sgst|igst|ugst|gst|vat|tax|service\s*tax|sales\s*tax|cess|levy|service\s*charge)\b""",
        RegexOption.IGNORE_CASE
    )

    private val TAX_INCLUDED_REGEX = Regex(
        """\b(incl\.?|inclusive|included)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DISCOUNT_REGEX = Regex(
        """\b(discount|disc\.?|promo|coupon|savings?|less|rebate|concession)\b""",
        RegexOption.IGNORE_CASE
    )

    private val ROUND_OFF_REGEX = Regex(
        """\b(round\s*-?\s*off|rounding|rounded)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DATE_OR_TIME_REGEX = Regex(
        """\b(\d{1,2}[/-]\d{1,2}[/-]\d{2,4}|\d{4}[/-]\d{1,2}[/-]\d{1,2}|\d{1,2}:\d{2}(?::\d{2})?\s*(?:am|pm)?)\b""",
        RegexOption.IGNORE_CASE
    )

    private val PHONE_NUMBER_REGEX = Regex("""(?<!\d)(?:\+?\d{1,3}[\s\-]?)?\d{7,12}(?!\d)""")

    // Matches optional sign, optional currency prefix, formatted number (international or Indian grouping),
    // and optional Indian handwritten money suffix ("/-", "/=", ".-", ".=") while rejecting percentages & fractions like "1/2".
    private val AMOUNT_TOKEN_REGEX = Regex(
        """(?<![A-Za-z0-9./])([-−+])?\s*(₹|Rs\.?|INR|€|EUR|£|GBP|¥|\$|USD|AED|SAR)?\s*(\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d+\.\d{1,2}|\d+,\d{2}|\d{1,6})(\s*/\s*[-=]+|\.-|\.=)?(?![A-Za-z0-9%]|\.\d|/\d)""",
        RegexOption.IGNORE_CASE
    )

    private val GENERIC_TITLE_REGEX = Regex(
        """^(tax\s*invoice|invoice|cash\s*memo|cash\s*bill|bill|receipt|estimate|quotation|proforma\s*invoice|original|duplicate|credit\s*bill)$""",
        RegexOption.IGNORE_CASE
    )

    fun parse(lines: List<OcrLine>): BillScanResult {
        val cleanedLines = lines
            .map { it.copy(text = it.text.trim()) }
            .filter { it.text.isNotEmpty() }

        if (cleanedLines.isEmpty()) {
            return BillScanResult(
                merchantName = "Scanned Bill",
                currencySymbol = "",
                items = emptyList(),
                rawOcrText = "",
                isPlaceholder = false
            )
        }

        val rows = reconstructRows(cleanedLines)
        val rawText = rows.joinToString("\n")
        val currencySymbol = detectCurrencySymbol(rawText)
        val merchantName = detectMerchantName(rows)

        // If a table header row (e.g., "Particulars | Qty | Rate | Amount") is present,
        // everything above it is bill header metadata (shop name, Bill No., Date, Phone, Address)
        // and must NEVER be treated as a line item or total.
        val tableHeaderIndex = rows.indexOfFirst { isTableHeaderRow(it) }
        val startIndex = if (tableHeaderIndex >= 0) tableHeaderIndex + 1 else 0

        val items = mutableListOf<BillLineItem>()
        var nextId = 1L
        var taxTotal = 0.0
        var discountTotal = 0.0
        var roundOffTotal = 0.0
        var printedTotal: Double? = null

        var pendingSummaryKind: SummaryKind? = null
        var pendingItemDescription: String? = null
        var skipNextBareMetadataNumber = false

        for (index in startIndex until rows.size) {
            val row = rows[index]
            if (isTableHeaderRow(row) || isSubHeaderCurrencyRow(row)) {
                pendingItemDescription = null
                pendingSummaryKind = null
                skipNextBareMetadataNumber = false
                continue
            }

            val amounts = extractAmounts(row)

            // If previous row was a bare metadata label (like "Bill No." or "No."), skip its bare value row
            if (skipNextBareMetadataNumber) {
                skipNextBareMetadataNumber = false
                if (amounts.size == 1 && isMostlyNumeric(row) && !amounts.first().hasMoneySuffix) {
                    continue
                }
            }

            if (PENDING_METADATA_LABEL_REGEX.matches(row)) {
                skipNextBareMetadataNumber = true
                pendingItemDescription = null
                pendingSummaryKind = null
                continue
            }

            // Handle a summary label whose value appeared on the very next row
            if (pendingSummaryKind != null && amounts.isNotEmpty() && isMostlyNumeric(row)) {
                val amt = pickRightmostNonZeroOrCombinePaise(amounts) ?: amounts.last()
                when (pendingSummaryKind) {
                    SummaryKind.GRAND_TOTAL -> printedTotal = amt.value
                    SummaryKind.TAX -> taxTotal += amt.value
                    SummaryKind.DISCOUNT -> discountTotal += amt.value
                    SummaryKind.ROUND_OFF -> roundOffTotal += if (amt.isNegative) -amt.value else amt.value
                    SummaryKind.SUBTOTAL -> Unit
                }
                pendingSummaryKind = null
                pendingItemDescription = null
                continue
            }
            pendingSummaryKind = null

            // Classify summary / tax / discount / subtotal / round-off rows first
            val summaryKind = classifySummaryRow(row)
            if (summaryKind != null) {
                pendingItemDescription = null
                if (summaryKind == SummaryKind.TAX && TAX_INCLUDED_REGEX.containsMatchIn(row)) {
                    continue
                }
                val bestAmt = pickSummaryAmount(row, amounts, summaryKind)
                if (bestAmt != null) {
                    when (summaryKind) {
                        SummaryKind.GRAND_TOTAL -> printedTotal = bestAmt.value
                        SummaryKind.TAX -> taxTotal += bestAmt.value
                        SummaryKind.DISCOUNT -> discountTotal += bestAmt.value
                        SummaryKind.ROUND_OFF -> {
                            val signed = if (bestAmt.isNegative || row.contains("(-)") || row.contains("less", ignoreCase = true)) {
                                -bestAmt.value
                            } else {
                                bestAmt.value
                            }
                            roundOffTotal += signed
                        }
                        SummaryKind.SUBTOTAL -> Unit
                    }
                } else if (amounts.isEmpty()) {
                    pendingSummaryKind = summaryKind
                }
                continue
            }

            // Skip metadata, bill numbers, contact info, customer lines, and payment/tender lines
            if (isNonItemLine(row)) {
                pendingItemDescription = null
                continue
            }

            if (amounts.isEmpty()) {
                // Save as potential description for a 2-line thermal receipt item (description above, qty x rate below)
                if (looksLikeItemDescription(row) && index > 0) {
                    pendingItemDescription = cleanItemName(row)
                } else {
                    pendingItemDescription = null
                }
                continue
            }

            // Pick the rightmost valid price candidate on the row (handling Rs. | Ps. trailing "00")
            val priceMatch = selectLineItemAmount(row, amounts)
            if (priceMatch == null) {
                if (looksLikeItemDescription(row) && index > 0) {
                    pendingItemDescription = cleanItemName(row)
                }
                continue
            }

            val rawLeftText = row.substring(0, priceMatch.startIndex).trim()
            val cleanedName = extractItemName(
                leftText = rawLeftText,
                fallbackPendingDescription = pendingItemDescription,
                itemIndex = items.size + 1
            )
            pendingItemDescription = null

            if (priceMatch.value <= 0.0 || priceMatch.value > 10_000_000.0) {
                continue
            }

            items.add(
                BillLineItem(
                    id = nextId++,
                    name = cleanedName,
                    price = roundToTwoDecimals(priceMatch.value),
                    included = true
                )
            )
        }

        // Fallback: if all prices were listed without a recognized total keyword,
        // check if the last item equals the sum of all previous items
        if (printedTotal == null && items.size >= 3) {
            val last = items.last()
            val precedingSum = items.dropLast(1).sumOf { it.price }
            if (abs(last.price - (precedingSum + taxTotal - discountTotal + roundOffTotal)) < 0.02) {
                printedTotal = last.price
                items.removeAt(items.lastIndex)
            }
        }

        return BillScanResult(
            merchantName = merchantName,
            currencySymbol = currencySymbol,
            items = items,
            tax = roundToTwoDecimals(taxTotal),
            discount = roundToTwoDecimals(discountTotal),
            roundOff = roundToTwoDecimals(roundOffTotal),
            printedTotal = printedTotal?.let { roundToTwoDecimals(it) },
            rawOcrText = rawText,
            isPlaceholder = false
        )
    }

    private enum class SummaryKind {
        GRAND_TOTAL,
        SUBTOTAL,
        TAX,
        DISCOUNT,
        ROUND_OFF
    }

    private fun reconstructRows(lines: List<OcrLine>): List<String> {
        val sorted = lines.sortedWith(compareBy<OcrLine> { it.centerY }.thenBy { it.left })
        val clusters = mutableListOf<RowCluster>()

        for (line in sorted) {
            val matchingCluster = clusters.minByOrNull { cluster ->
                abs(cluster.avgCenterY - line.centerY)
            }?.takeIf { cluster ->
                val tolerance = max(10f, min(cluster.avgHeight, line.height.toFloat()) * 0.65f)
                abs(cluster.avgCenterY - line.centerY) <= tolerance
            }

            if (matchingCluster != null) {
                matchingCluster.segments.add(line)
            } else {
                clusters.add(RowCluster(mutableListOf(line)))
            }
        }

        return clusters
            .sortedBy { it.avgCenterY }
            .map { it.mergedText() }
            .filter { it.isNotBlank() }
    }

    internal fun detectCurrencySymbol(text: String): String {
        return when {
            text.contains('₹') ||
                Regex("""\b(Rs\.?|INR)\s*[\d,]|\b(INR|Rupees)\b|\bRs\.?\s+Ps\.?\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "₹"
            text.contains('€') || Regex("""\bEUR\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "€"
            text.contains('£') || Regex("""\bGBP\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "£"
            text.contains('¥') || Regex("""\b(JPY|CNY)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "¥"
            Regex("""\bAED\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "AED "
            Regex("""\bSAR\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "SAR "
            Regex("""\$\s*\d|\bUSD\b""", RegexOption.IGNORE_CASE).containsMatchIn(text) -> "$"
            else -> ""
        }
    }

    private fun detectMerchantName(rows: List<String>): String {
        val headerCandidates = rows.take(5)
        for (row in headerCandidates) {
            val trimmed = row.trim()
            if (trimmed.length < 3 || trimmed.length > 48) continue
            if (GENERIC_TITLE_REGEX.matches(trimmed)) continue
            if (isTableHeaderRow(trimmed) || isNonItemLine(trimmed)) continue
            if (DATE_OR_TIME_REGEX.containsMatchIn(trimmed) || PHONE_NUMBER_REGEX.containsMatchIn(trimmed)) continue
            val letterCount = trimmed.count { it.isLetter() }
            val digitCount = trimmed.count { it.isDigit() }
            if (letterCount >= 3 && letterCount > digitCount * 2) {
                return trimmed
            }
        }
        return "Scanned Bill"
    }

    private fun classifySummaryRow(row: String): SummaryKind? {
        if (NON_MONEY_TOTAL_REGEX.containsMatchIn(row)) return null
        return when {
            ROUND_OFF_REGEX.containsMatchIn(row) -> SummaryKind.ROUND_OFF
            SUBTOTAL_REGEX.containsMatchIn(row) -> SummaryKind.SUBTOTAL
            DISCOUNT_REGEX.containsMatchIn(row) && !GRAND_TOTAL_REGEX.containsMatchIn(row) -> SummaryKind.DISCOUNT
            TAX_REGEX.containsMatchIn(row) && !GRAND_TOTAL_REGEX.containsMatchIn(row) -> SummaryKind.TAX
            GRAND_TOTAL_REGEX.containsMatchIn(row) -> SummaryKind.GRAND_TOTAL
            else -> null
        }
    }

    private fun pickSummaryAmount(row: String, amounts: List<AmountMatch>, kind: SummaryKind): AmountMatch? {
        if (amounts.isEmpty()) return null
        // For tax lines like "CGST @ 9%   24.30", skip the percentage rate and take the rightmost amount
        val nonRateAmounts = amounts.filterNot { match ->
            val afterIdx = match.endIndex
            afterIdx < row.length && row[afterIdx] == '%'
        }
        val pool = nonRateAmounts.ifEmpty { amounts }
        val combined = pickRightmostNonZeroOrCombinePaise(pool)
        if (combined != null) {
            if (kind == SummaryKind.ROUND_OFF && combined.value >= 10.0) return null
            return combined
        }
        val decimalPreferred = pool.lastOrNull { it.hasDecimal || it.hasCurrencyPrefix || it.hasMoneySuffix }
        if (decimalPreferred != null) return decimalPreferred
        val candidate = pool.last()
        if (kind == SummaryKind.ROUND_OFF && candidate.value >= 10.0) return null
        return candidate
    }

    private fun isTableHeaderRow(row: String): Boolean {
        val tokens = row.lowercase(Locale.US)
            .split(Regex("""[\s|/&]+"""))
            .map { it.trim('.', ':', '-', '#') }
            .filter { it.isNotEmpty() }
        if (tokens.size < 2) return false
        val headerHits = tokens.count { it in TABLE_HEADER_KEYWORDS }
        return headerHits >= 2 && extractAmounts(row).isEmpty()
    }

    private fun isSubHeaderCurrencyRow(row: String): Boolean {
        val normalized = row.lowercase(Locale.US).replace(Regex("""[.\s|/\-]+"""), " ").trim()
        return normalized == "rs ps" || normalized == "rs p" || normalized == "rupees paise" || normalized == "rs" || normalized == "ps"
    }

    private fun isNonItemLine(row: String): Boolean {
        if (NON_MONEY_TOTAL_REGEX.containsMatchIn(row)) return true
        if (PAYMENT_LINE_REGEX.containsMatchIn(row) && !GRAND_TOTAL_REGEX.containsMatchIn(row)) return true
        if (METADATA_LINE_PATTERNS.any { it.containsMatchIn(row) }) return true
        if (PHONE_NUMBER_REGEX.containsMatchIn(row)) return true
        return false
    }

    private fun extractAmounts(row: String): List<AmountMatch> {
        // Mask out dates and times so their digits aren't picked up as prices
        val masked = DATE_OR_TIME_REGEX.replace(row) { match ->
            " ".repeat(match.value.length)
        }

        val matches = mutableListOf<AmountMatch>()
        for (match in AMOUNT_TOKEN_REGEX.findAll(masked)) {
            val signGroup = match.groupValues[1]
            val currencyGroup = match.groupValues[2]
            val numberRaw = match.groupValues[3]
            val suffixGroup = match.groupValues[4]
            val endIndex = match.range.last + 1

            // Skip percentages like "18%" or "5.0%"
            if (endIndex < row.length && row[endIndex] == '%') continue

            val parsed = parseNumericToken(numberRaw) ?: continue
            val hasDecimal = numberRaw.contains('.') || Regex("""^\d+,\d{2}$""").matches(numberRaw)
            val isNegative = signGroup == "-" || signGroup == "−"
            matches.add(
                AmountMatch(
                    value = parsed,
                    startIndex = match.range.first,
                    endIndex = endIndex,
                    rawToken = match.value,
                    hasDecimal = hasDecimal,
                    hasCurrencyPrefix = currencyGroup.isNotEmpty(),
                    hasMoneySuffix = suffixGroup.isNotEmpty(),
                    isNegative = isNegative
                )
            )
        }
        return matches
    }

    private fun parseNumericToken(token: String): Double? {
        val normalized = when {
            Regex("""^\d+,\d{2}$""").matches(token) -> token.replace(',', '.')
            else -> token.replace(",", "")
        }
        return normalized.toDoubleOrNull()
    }

    private fun pickRightmostNonZeroOrCombinePaise(amounts: List<AmountMatch>): AmountMatch? {
        if (amounts.isEmpty()) return null
        val last = amounts.last()
        // Handle split Rs. | Ps. columns like "100  00" or "250  00"
        if (amounts.size >= 2 && last.value == 0.0 && !last.hasDecimal && !last.hasCurrencyPrefix) {
            val prev = amounts[amounts.size - 2]
            if (prev.value > 0.0 && !prev.hasDecimal) {
                return prev
            }
        }
        return if (last.value > 0.0) last else amounts.lastOrNull { it.value > 0.0 }
    }

    private fun selectLineItemAmount(row: String, amounts: List<AmountMatch>): AmountMatch? {
        val candidate = pickRightmostNonZeroOrCombinePaise(amounts) ?: return null
        val hasStrongMoneyHint = candidate.hasDecimal || candidate.hasCurrencyPrefix || candidate.hasMoneySuffix

        // Reject amounts that look like a standalone 4-digit year (e.g., 2024, 2025, 2026) with no decimals/currency
        if (!hasStrongMoneyHint &&
            candidate.value in 1990.0..2099.0 && amounts.size == 1 &&
            row.substring(0, candidate.startIndex).trim().length < 2
        ) {
            return null
        }
        // Reject amounts that look like a 6-digit postal/PIN code (e.g. "Bangalore 560001")
        if (!hasStrongMoneyHint &&
            candidate.rawToken.trim().length == 6 && candidate.value >= 100000.0
        ) {
            return null
        }
        // Reject a lone serial number at the start of a row with text after it (e.g., "1. A4 Printing")
        val trailingText = row.substring(candidate.endIndex).trim()
        if (trailingText.count { it.isLetter() } >= 3 && !hasStrongMoneyHint) {
            return null
        }
        return candidate
    }

    private fun extractItemName(
        leftText: String,
        fallbackPendingDescription: String?,
        itemIndex: Int
    ): String {
        val cleaned = cleanItemName(leftText)

        // If the left side is only quantity/rate math like "2 x 240.00", "10 @ 5.00", or empty,
        // use the pending description from the line immediately above if available.
        val isPureQtyRate = cleaned.isEmpty() || isQtyRateOnly(cleaned)
        if (isPureQtyRate && !fallbackPendingDescription.isNullOrBlank()) {
            return fallbackPendingDescription
        }

        return if (isPureQtyRate) "Item $itemIndex" else cleaned
    }

    private fun isQtyRateOnly(text: String): Boolean {
        val stripped = text.replace(
            Regex("""(?:₹|Rs\.?|INR|\$|€|£)?\s*\d+(?:,\d{2,3})*(?:\.\d{1,2})?|\b(?:x|qty|pcs|nos\.?|copies|pages?|sheets?|units?|ea|rate)\b|[xX×*@=/\-|.,()]+""", RegexOption.IGNORE_CASE),
            ""
        ).trim()
        return stripped.none { it.isLetter() }
    }

    private fun cleanItemName(raw: String): String {
        var text = raw.trim()
        // Strip leading serial number like "1.", "01)", "1  "
        text = text.replace(Regex("""^\d{1,2}[.)]\s+"""), "")
        text = text.replace(Regex("""^\d{1,2}\s{2,}(?=[A-Za-z])"""), "")

        // Strip trailing qty / rate / unit columns on tabular rows
        val trailingColRegex = Regex(
            """(?:\s{2,}|\s+)(?:(?:₹|Rs\.?|INR|\$|€|£)?\s*\d+(?:,\d{2,3})*(?:\.\d{1,2})?\s*(?:[xX×*@]|pcs|nos\.?|copies|pages?|sheets?|qty|ea)?\s*)+$""",
            RegexOption.IGNORE_CASE
        )
        val stripped = text.replace(trailingColRegex, "").trim()
        if (stripped.any { it.isLetter() } && !isQtyRateOnly(stripped)) {
            text = stripped
        }

        // Remove trailing punctuation / currency leftovers
        text = text.trimEnd(':', '-', '–', '—', '=', '|', '/', '@', '*', '₹', '$', '€', '£', ' ')
        text = text.replace(Regex("""\s{2,}"""), " ")
        return text.trim()
    }

    private fun looksLikeItemDescription(row: String): Boolean {
        val trimmed = row.trim()
        if (trimmed.length < 3 || trimmed.length > 60) return false
        if (GENERIC_TITLE_REGEX.matches(trimmed)) return false
        val letters = trimmed.count { it.isLetter() }
        return letters >= 3
    }

    private fun isMostlyNumeric(row: String): Boolean {
        val letters = row.count { it.isLetter() }
        val digits = row.count { it.isDigit() }
        return digits > 0 && letters <= 3
    }

    private fun roundToTwoDecimals(value: Double): Double = round(value * 100.0) / 100.0
}
