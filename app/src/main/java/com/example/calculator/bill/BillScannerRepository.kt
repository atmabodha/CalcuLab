package com.example.calculator.bill

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.round

private const val TAG = "GeminiBillScanner"
private const val MODEL_NAME = "gemini-3.8-flash"
private const val INFERENCE_TIMEOUT_MS = 60_000L
private const val MAX_IMAGE_DIMENSION = 1600

/**
 * Interface for analyzing receipt/bill images into itemized prices and totals.
 */
interface BillScannerRepository {
    suspend fun analyzeBill(bitmap: Bitmap): BillScanResult
}

/**
 * Firebase AI Logic (Gemini Vision) bill scanner using gemini-3.8-flash (free tier,
 * no billing or API key required). Reads both handwritten pen figures and printed
 * text on bills, cash memos, and receipts with structured JSON output.
 */
class GeminiBillScannerRepository : BillScannerRepository {

    private val billResponseSchema = Schema.obj(
        properties = mapOf(
            "merchantName" to Schema.string(
                description = "Shop, printer, or store name from the top of the bill, or 'Scanned Bill' if unclear."
            ),
            "currencySymbol" to Schema.string(
                description = "Currency symbol actually written or printed on the bill (use '₹' for Rs./Rs/INR/Rupees, '$' only if $ or USD is shown, '€' for EUR, '£' for GBP). Return empty string '' if no currency appears on the bill."
            ),
            "items" to Schema.array(
                description = "Every purchased line item with its final line price. Read handwritten pen figures carefully. Never include Bill No., Invoice No., Serial No., Date, Phone Number, quantities, or subtotals/totals as items.",
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(
                            description = "Concise item or service description read from the bill (handwritten or printed)."
                        ),
                        "price" to Schema.double(
                            description = "Final line total amount for this item as a positive number (e.g. 150/- becomes 150.0)."
                        )
                    )
                )
            ),
            "tax" to Schema.double(
                description = "Total separate tax added on top of items (e.g. sum of CGST + SGST + GST + VAT), or 0.0 if none or already included."
            ),
            "discount" to Schema.double(
                description = "Total discount subtracted from the bill as a positive number, or 0.0 if none."
            ),
            "roundOff" to Schema.double(
                description = "Signed rounding adjustment (positive or negative) if shown, otherwise 0.0."
            ),
            "printedTotal" to Schema.double(
                description = "The exact grand/net total written by hand or printed at the bottom of the bill (do NOT recalculate it; report what is written on the bill so the app can check it), or null if no total is written.",
                nullable = true
            ),
            "notes" to Schema.string(
                description = "Short plain-text summary of the handwritten or printed figures read from the bill.",
                nullable = true
            )
        ),
        optionalProperties = listOf("printedTotal", "notes")
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = billResponseSchema
                temperature = 0.1f
            }
        )
    }

    override suspend fun analyzeBill(bitmap: Bitmap): BillScanResult {
        val preparedBitmap = downscaleIfNeeded(bitmap)
        try {
            val response = withTimeout(INFERENCE_TIMEOUT_MS) {
                model.generateContent(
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
            return parseStructuredBillJson(jsonString)
        } finally {
            if (preparedBitmap !== bitmap && !preparedBitmap.isRecycled) {
                preparedBitmap.recycle()
            }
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

        Log.d(TAG, "Parsed ${items.size} items, printedTotal=$printedTotal, currency='$currencySymbol'")

        return BillScanResult(
            merchantName = merchantName,
            currencySymbol = currencySymbol,
            items = items,
            tax = roundToTwoDecimals(tax),
            discount = roundToTwoDecimals(discount),
            roundOff = roundToTwoDecimals(roundOff),
            printedTotal = printedTotal,
            rawOcrText = notes,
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

    private fun downscaleIfNeeded(bitmap: Bitmap): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= MAX_IMAGE_DIMENSION) return bitmap
        val scale = MAX_IMAGE_DIMENSION.toFloat() / maxSide.toFloat()
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun roundToTwoDecimals(value: Double): Double = round(value * 100.0) / 100.0

    companion object {
        private val BILL_EXTRACTION_PROMPT = """
            Analyze this bill, cash memo, or receipt image carefully—including ALL handwritten pen entries as well as printed text.

            Follow these strict rules:
            1. Extract every purchased item or service and its FINAL line amount (from the rightmost Amount / Rs. column). Interpret Indian handwritten suffixes like "150/-", "250/=", or "120.-" as clean numbers (150.0, 250.0, 120.0). If a row has separate Rs. and Ps. columns (e.g. 120 and 50), combine them (120.50).
            2. NEVER mistake a Bill No., Invoice No., Receipt No., Serial No. (S.No / Sl.No), Book No., Date, Phone Number, GSTIN, customer address, or item quantity/unit rate for an item price or for the grand total.
            3. Do NOT include subtotals, grand totals, cash tendered, or change returned inside the items list.
            4. For printedTotal, report the exact grand/net total written (by hand or printed) at the bottom of the bill WITHOUT fixing any math error on the bill—our calculator will verify whether the items add up to printedTotal.
            5. For currencySymbol, return "₹" if ₹, Rs., Rs, INR, or Rupees appears on the bill; return "$", "€", "£", etc. ONLY if that symbol/currency explicitly appears; otherwise return an empty string "". Never invent "$".
        """.trimIndent()
    }
}
