package com.example.calculator.bill

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

private const val TAG = "BillScannerRepo"
private const val GEMINI_FAST_MODEL = "gemini-3.5-flash-lite"
private const val INFERENCE_TIMEOUT_MS = 45_000L
private const val MAX_GEMINI_IMAGE_DIMENSION = 1024

/**
 * Interface for analyzing receipt/bill images into itemized prices and totals.
 */
interface BillScannerRepository {
    suspend fun analyzeBill(
        bitmap: Bitmap,
        engine: BillScannerEngine = BillScannerEngine.GEMINI_FLASH_LITE
    ): BillScanResult
}

/**
 * Supports two free-tier bill scanning engines:
 * 1. [BillScannerEngine.GEMINI_FLASH_LITE]: Ultra-fast Gemini 3.5 Flash-Lite via Firebase AI Logic
 *    (no billing or paid API key required) for handwritten and printed bills.
 * 2. [BillScannerEngine.OFFLINE_OCR]: Instant on-device ML Kit OCR with dual-pass ink contrast
 *    enhancement (works 100% offline with zero network timeouts).
 */
class HybridBillScannerRepository : BillScannerRepository {

    private val billResponseSchema = Schema.obj(
        properties = mapOf(
            "merchantName" to Schema.string(
                description = "Shop, printer, or store name from the bill, or 'Scanned Bill'."
            ),
            "currencySymbol" to Schema.string(
                description = "Currency symbol actually shown ('₹' for Rs./Rs/INR/Rupees, '$' only if $ or USD is shown, '€' for EUR, '£' for GBP), or '' if none."
            ),
            "items" to Schema.array(
                description = "Purchased line items with their final line amount (ignoring bill numbers, dates, phone numbers, quantities, and totals).",
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Item or service description."),
                        "price" to Schema.double(description = "Final line total price as a positive number.")
                    )
                )
            ),
            "tax" to Schema.double(description = "Separate tax added on top of items, or 0.0."),
            "discount" to Schema.double(description = "Discount subtracted from bill as a positive number, or 0.0."),
            "roundOff" to Schema.double(description = "Signed rounding adjustment, or 0.0."),
            "printedTotal" to Schema.double(
                description = "Exact grand/net total written or printed at the bottom of the bill without recalculating, or null if absent.",
                nullable = true
            ),
            "notes" to Schema.string(
                description = "Brief note of handwritten or printed figures read from the bill.",
                nullable = true
            )
        ),
        optionalProperties = listOf("printedTotal", "notes")
    )

    private val geminiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = GEMINI_FAST_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = billResponseSchema
                temperature = 0.1f
                maxOutputTokens = 1024
            }
        )
    }

    private val mlKitRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override suspend fun analyzeBill(
        bitmap: Bitmap,
        engine: BillScannerEngine
    ): BillScanResult {
        return when (engine) {
            BillScannerEngine.GEMINI_FLASH_LITE -> analyzeWithGeminiFlashLite(bitmap)
            BillScannerEngine.OFFLINE_OCR -> analyzeWithOfflineOcr(bitmap)
        }
    }

    private suspend fun analyzeWithGeminiFlashLite(bitmap: Bitmap): BillScanResult =
        withContext(Dispatchers.IO) {
            val preparedBitmap = downscaleIfNeeded(bitmap, MAX_GEMINI_IMAGE_DIMENSION)
            try {
                val response = withTimeout(INFERENCE_TIMEOUT_MS) {
                    geminiModel.generateContent(
                        content {
                            image(preparedBitmap)
                            text(BILL_EXTRACTION_PROMPT)
                        }
                    )
                }
                val jsonString = response.text
                if (jsonString.isNullOrBlank()) {
                    throw IllegalStateException("Gemini returned an empty response for this bill image.")
                }
                parseStructuredBillJson(jsonString)
            } finally {
                if (preparedBitmap !== bitmap && !preparedBitmap.isRecycled) {
                    preparedBitmap.recycle()
                }
            }
        }

    private suspend fun analyzeWithOfflineOcr(bitmap: Bitmap): BillScanResult {
        val originalLines = extractOcrLines(recognizeText(bitmap))
        val originalResult = withContext(Dispatchers.Default) {
            ReceiptOcrParser.parse(originalLines).copy(engineUsed = BillScannerEngine.OFFLINE_OCR)
        }

        if (originalResult.items.size >= 2 && originalResult.printedTotal != null && originalResult.isTotalMatching) {
            return originalResult
        }

        val enhancedBitmap = withContext(Dispatchers.Default) {
            createInkEnhancedBitmap(bitmap)
        }
        val enhancedLines = try {
            extractOcrLines(recognizeText(enhancedBitmap))
        } finally {
            if (enhancedBitmap !== bitmap && !enhancedBitmap.isRecycled) {
                enhancedBitmap.recycle()
            }
        }

        return withContext(Dispatchers.Default) {
            val enhancedResult = ReceiptOcrParser.parse(enhancedLines)
                .copy(engineUsed = BillScannerEngine.OFFLINE_OCR)
            val mergedLines = mergeNonOverlappingLines(originalLines, enhancedLines)
            val mergedResult = ReceiptOcrParser.parse(mergedLines)
                .copy(engineUsed = BillScannerEngine.OFFLINE_OCR)
            pickBestOcrResult(listOf(originalResult, enhancedResult, mergedResult))
        }
    }

    private fun parseStructuredBillJson(jsonString: String): BillScanResult {
        val json = JSONObject(jsonString)

        val merchantName = json.optString("merchantName", "Scanned Bill")
            .trim()
            .ifEmpty { "Scanned Bill" }

        val currencySymbol = normalizeCurrencySymbol(json.optString("currencySymbol", ""))

        val itemsArray = json.optJSONArray("items")
        val items = mutableListOf<BillLineItem>()
        if (itemsArray != null) {
            var nextId = 1L
            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim().ifEmpty { "Item ${i + 1}" }
                val rawPrice = obj.optDouble("price", Double.NaN)
                if (rawPrice.isFinite() && rawPrice > 0.0) {
                    items.add(
                        BillLineItem(
                            id = nextId++,
                            name = name,
                            price = roundToTwoDecimals(rawPrice),
                            included = true
                        )
                    )
                }
            }
        }

        val tax = json.optDouble("tax", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val discount = json.optDouble("discount", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val roundOff = json.optDouble("roundOff", 0.0).takeIf { it.isFinite() } ?: 0.0
        val printedTotal = if (json.has("printedTotal") && !json.isNull("printedTotal")) {
            json.optDouble("printedTotal", Double.NaN)
                .takeIf { it.isFinite() && it >= 0.0 }
                ?.let { roundToTwoDecimals(it) }
        } else {
            null
        }
        val notes = if (json.has("notes") && !json.isNull("notes")) {
            json.optString("notes", "").trim()
        } else {
            ""
        }

        Log.d(TAG, "Gemini Flash-Lite parsed ${items.size} items, printedTotal=$printedTotal")

        return BillScanResult(
            merchantName = merchantName,
            currencySymbol = currencySymbol,
            items = items,
            tax = roundToTwoDecimals(tax),
            discount = roundToTwoDecimals(discount),
            roundOff = roundToTwoDecimals(roundOff),
            printedTotal = printedTotal,
            rawOcrText = notes,
            engineUsed = BillScannerEngine.GEMINI_FLASH_LITE,
            isPlaceholder = false
        )
    }

    private fun normalizeCurrencySymbol(raw: String): String {
        val cleaned = raw.trim()
        return when {
            cleaned.isEmpty() || cleaned.equals("none", ignoreCase = true) || cleaned.equals("null", ignoreCase = true) -> ""
            cleaned.equals("rs", ignoreCase = true) ||
                cleaned.equals("rs.", ignoreCase = true) ||
                cleaned.equals("inr", ignoreCase = true) ||
                cleaned.equals("rupees", ignoreCase = true) ||
                cleaned == "₹" -> "₹"
            cleaned.equals("usd", ignoreCase = true) || cleaned == "$" -> "$"
            cleaned.equals("eur", ignoreCase = true) || cleaned == "€" -> "€"
            cleaned.equals("gbp", ignoreCase = true) || cleaned == "£" -> "£"
            cleaned.equals("jpy", ignoreCase = true) || cleaned.equals("cny", ignoreCase = true) || cleaned == "¥" -> "¥"
            cleaned.length <= 4 -> if (cleaned.all { it.isLetter() }) "$cleaned " else cleaned
            else -> ""
        }
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun extractOcrLines(visionText: Text): List<OcrLine> {
        return visionText.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val text = line.text.trim()
                if (text.isEmpty()) {
                    null
                } else {
                    val box = line.boundingBox
                    OcrLine(
                        text = text,
                        left = box?.left ?: 0,
                        top = box?.top ?: 0,
                        right = box?.right ?: 0,
                        bottom = box?.bottom ?: 0
                    )
                }
            }
        }
    }

    private fun createInkEnhancedBitmap(source: Bitmap): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val saturationMatrix = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 1.95f
        val translate = (-0.5f * contrast + 0.5f) * 255f + 18f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        saturationMatrix.postConcat(contrastMatrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(saturationMatrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    private fun mergeNonOverlappingLines(primary: List<OcrLine>, secondary: List<OcrLine>): List<OcrLine> {
        val merged = primary.toMutableList()
        for (candidate in secondary) {
            val overlapsExisting = primary.any { existing -> boxesOverlapSignificantly(existing, candidate) }
            if (!overlapsExisting) {
                merged.add(candidate)
            }
        }
        return merged
    }

    private fun boxesOverlapSignificantly(a: OcrLine, b: OcrLine): Boolean {
        val intersectLeft = max(a.left, b.left)
        val intersectTop = max(a.top, b.top)
        val intersectRight = min(a.right, b.right)
        val intersectBottom = min(a.bottom, b.bottom)
        if (intersectRight <= intersectLeft || intersectBottom <= intersectTop) return false

        val intersectArea = (intersectRight - intersectLeft).toLong() * (intersectBottom - intersectTop).toLong()
        val areaA = max(1L, (a.right - a.left).toLong() * (a.bottom - a.top).toLong())
        val areaB = max(1L, (b.right - b.left).toLong() * (b.bottom - b.top).toLong())
        val minArea = min(areaA, areaB)
        return intersectArea.toFloat() / minArea.toFloat() >= 0.35f
    }

    private fun pickBestOcrResult(candidates: List<BillScanResult>): BillScanResult {
        return candidates.maxBy { result ->
            var score = result.items.size * 10
            if (result.printedTotal != null) score += 6
            if (result.items.isNotEmpty() && result.printedTotal != null && result.isTotalMatching) score += 25
            if (result.currencySymbol.isNotEmpty()) score += 2
            score
        }
    }

    private suspend fun recognizeText(bitmap: Bitmap): Text {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        return suspendCancellableCoroutine { continuation ->
            mlKitRecognizer.process(inputImage)
                .addOnSuccessListener { result ->
                    if (continuation.isActive) {
                        continuation.resume(result)
                    }
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) {
                        continuation.resumeWithException(error)
                    }
                }
                .addOnCanceledListener {
                    if (continuation.isActive) {
                        continuation.cancel()
                    }
                }
        }
    }

    private fun roundToTwoDecimals(value: Double): Double = round(value * 100.0) / 100.0

    companion object {
        private val BILL_EXTRACTION_PROMPT = """
            Extract itemized prices and total from this bill or cash memo, reading both handwritten pen entries and printed text.
            Rules:
            - Take each item's FINAL line amount (rightmost Amount / Rs. column; parse 150/- or 250/= as 150.0 / 250.0; combine Rs. and Ps. columns).
            - NEVER treat Bill No., Invoice No., Serial No., Date, Phone Number, GSTIN, quantities, or unit rates as item prices or totals.
            - Exclude subtotals, totals, cash, and change from items.
            - Report printedTotal exactly as written on the bill without recalculating it.
            - Set currencySymbol to "₹" for ₹/Rs./INR/Rupees, or "$"/"€"/"£" only if explicitly shown; otherwise "".
        """.trimIndent()
    }
}
