package com.example

import com.example.calculator.bill.OcrLine
import com.example.calculator.bill.ReceiptOcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptOcrParserTest {

    @Test
    fun parsesTabularPrintingBillWithoutCurrencySymbol() {
        // Simulates ML Kit putting left descriptions and right prices in separate columns/blocks
        val lines = listOf(
            OcrLine("SHREE PRINT & XEROX", 40, 20, 420, 52),
            OcrLine("Bill No: 4821", 40, 62, 200, 84),
            OcrLine("Date: 22/11/2026", 320, 62, 500, 84),
            OcrLine("Ph: 9876543210", 40, 92, 220, 114),
            OcrLine("Description", 40, 130, 200, 154),
            OcrLine("Qty", 250, 130, 300, 154),
            OcrLine("Rate", 330, 130, 390, 154),
            OcrLine("Amount", 430, 130, 520, 154),
            // Row 1
            OcrLine("1. A4 B&W Printing", 40, 170, 230, 196),
            OcrLine("50", 255, 172, 290, 196),
            OcrLine("2.00", 335, 172, 390, 196),
            OcrLine("100.00", 440, 171, 520, 197),
            // Row 2
            OcrLine("2. Color Print A4", 40, 210, 230, 236),
            OcrLine("10", 255, 212, 290, 236),
            OcrLine("10.00", 335, 212, 390, 236),
            OcrLine("100.00", 440, 211, 520, 237),
            // Row 3
            OcrLine("3. Spiral Binding", 40, 250, 230, 276),
            OcrLine("2", 260, 252, 285, 276),
            OcrLine("35.00", 335, 252, 390, 276),
            OcrLine("70.00", 445, 251, 520, 277),
            // Total row
            OcrLine("Total", 40, 305, 130, 332),
            OcrLine("270.00", 440, 305, 520, 332)
        )

        val result = ReceiptOcrParser.parse(lines)

        assertEquals("SHREE PRINT & XEROX", result.merchantName)
        assertEquals("", result.currencySymbol)
        assertFalse(result.isPlaceholder)
        assertEquals(3, result.items.size)
        assertEquals("A4 B&W Printing", result.items[0].name)
        assertEquals(100.0, result.items[0].price, 0.001)
        assertEquals("Color Print A4", result.items[1].name)
        assertEquals(100.0, result.items[1].price, 0.001)
        assertEquals("Spiral Binding", result.items[2].name)
        assertEquals(70.0, result.items[2].price, 0.001)
        assertEquals(270.0, result.calculatedTotal, 0.001)
        assertEquals(270.0, result.printedTotal ?: 0.0, 0.001)
        assertTrue(result.isTotalMatching)
        assertEquals("100+100+70", result.toSumFormula())
    }

    @Test
    fun parsesIndianGstPrintingInvoiceWithRupeeCurrencyAndTax() {
        val lines = listOf(
            OcrLine("TAX INVOICE", 180, 10, 340, 35),
            OcrLine("APEX DIGITAL PRINTS", 80, 45, 420, 75),
            OcrLine("GSTIN: 29ABCDE1234F1Z5", 40, 82, 340, 102),
            OcrLine("Brochure Printing 100 pcs", 40, 130, 330, 156),
            OcrLine("Rs. 1,200.00", 400, 130, 520, 156),
            OcrLine("Visiting Cards", 40, 170, 260, 196),
            OcrLine("Rs. 350.00", 410, 170, 520, 196),
            OcrLine("Subtotal", 40, 220, 180, 245),
            OcrLine("1,550.00", 410, 220, 520, 245),
            OcrLine("CGST 9%", 40, 255, 180, 280),
            OcrLine("139.50", 420, 255, 520, 280),
            OcrLine("SGST 9%", 40, 290, 180, 315),
            OcrLine("139.50", 420, 290, 520, 315),
            OcrLine("Grand Total", 40, 330, 200, 360),
            OcrLine("Rs. 1,829.00", 400, 330, 520, 360)
        )

        val result = ReceiptOcrParser.parse(lines)

        assertEquals("APEX DIGITAL PRINTS", result.merchantName)
        assertEquals("₹", result.currencySymbol)
        assertEquals(2, result.items.size)
        assertEquals(1550.0, result.itemsSubtotal, 0.001)
        assertEquals(279.0, result.tax, 0.001)
        assertEquals(1829.0, result.calculatedTotal, 0.001)
        assertEquals(1829.0, result.printedTotal ?: 0.0, 0.001)
        assertTrue(result.isTotalMatching)
    }

    @Test
    fun detectsMismatchWhenPrintedTotalIsWrong() {
        val lines = listOf(
            OcrLine("Quick Copy Center", 40, 20, 300, 50),
            OcrLine("Photocopy", 40, 90, 200, 115),
            OcrLine("45", 380, 90, 440, 115),
            OcrLine("Lamination", 40, 130, 200, 155),
            OcrLine("30", 380, 130, 440, 155),
            OcrLine("Total", 40, 180, 140, 205),
            OcrLine("95", 380, 180, 440, 205)
        )

        val result = ReceiptOcrParser.parse(lines)

        assertEquals("", result.currencySymbol)
        assertEquals(2, result.items.size)
        assertEquals(75.0, result.calculatedTotal, 0.001)
        assertEquals(95.0, result.printedTotal ?: 0.0, 0.001)
        assertFalse(result.isTotalMatching)
        assertEquals(-20.0, result.totalDifference ?: 0.0, 0.001)
    }

    @Test
    fun parsesTwoLineThermalReceiptItemsAndIgnoresCashChange() {
        val lines = listOf(
            OcrLine("STATIONERY MART", 60, 20, 320, 50),
            OcrLine("A4 Bond Paper Rim", 40, 80, 300, 105),
            OcrLine("2 x 240.00  480.00", 40, 112, 420, 136),
            OcrLine("Spiral Notebook", 40, 150, 260, 175),
            OcrLine("3 x 60.00  180.00", 40, 182, 420, 206),
            OcrLine("Net Total  660.00", 40, 230, 420, 258),
            OcrLine("Cash  1000.00", 40, 270, 420, 295),
            OcrLine("Change  340.00", 40, 302, 420, 326)
        )

        val result = ReceiptOcrParser.parse(lines)

        assertEquals(2, result.items.size)
        assertEquals("A4 Bond Paper Rim", result.items[0].name)
        assertEquals(480.0, result.items[0].price, 0.001)
        assertEquals("Spiral Notebook", result.items[1].name)
        assertEquals(180.0, result.items[1].price, 0.001)
        assertEquals(660.0, result.printedTotal ?: 0.0, 0.001)
        assertTrue(result.isTotalMatching)
    }

    @Test
    fun ignoresBillNumberAboveTableAndParsesHandwrittenSlashDashAmounts() {
        val lines = listOf(
            OcrLine("CASH MEMO", 180, 10, 320, 34),
            OcrLine("MODERN PRINT SHOP", 100, 40, 420, 68),
            OcrLine("No. 4821", 40, 80, 160, 104),
            OcrLine("Date: 22/11/2026", 310, 80, 500, 104),
            OcrLine("M/s. Sharma Office, 42 MG Road", 40, 114, 420, 138),
            OcrLine("Sl.No", 20, 155, 80, 178),
            OcrLine("Particulars", 100, 155, 250, 178),
            OcrLine("Qty", 270, 155, 320, 178),
            OcrLine("Rate", 340, 155, 400, 178),
            OcrLine("Amount", 430, 155, 520, 178),
            OcrLine("Rs.  Ps.", 430, 182, 520, 200),
            // Handwritten-style items with "/-" and "Rs. | Ps." split columns
            OcrLine("1. A4 Print", 40, 220, 220, 246),
            OcrLine("150/-", 435, 220, 515, 246),
            OcrLine("2. Spiral Binding", 40, 260, 240, 286),
            OcrLine("80/=", 440, 260, 510, 286),
            OcrLine("3. Color Cover", 40, 300, 220, 326),
            OcrLine("120", 435, 300, 480, 326),
            OcrLine("00", 490, 300, 520, 326),
            OcrLine("Total", 260, 355, 350, 382),
            OcrLine("350/-", 435, 355, 515, 382)
        )

        val result = ReceiptOcrParser.parse(lines)

        assertEquals("₹", result.currencySymbol)
        assertEquals(3, result.items.size)
        assertEquals("A4 Print", result.items[0].name)
        assertEquals(150.0, result.items[0].price, 0.001)
        assertEquals("Spiral Binding", result.items[1].name)
        assertEquals(80.0, result.items[1].price, 0.001)
        assertEquals("Color Cover", result.items[2].name)
        assertEquals(120.0, result.items[2].price, 0.001)
        assertEquals(350.0, result.calculatedTotal, 0.001)
        assertEquals(350.0, result.printedTotal ?: 0.0, 0.001)
        assertTrue(result.isTotalMatching)
    }

    @Test
    fun neverExtractsPrintedBillNumberAsTotalWhenHandwritingIsUnreadable() {
        val lines = listOf(
            OcrLine("SRI BALAJI PRINTERS", 80, 20, 420, 52),
            OcrLine("Bill No.", 40, 70, 140, 94),
            OcrLine("01458", 40, 102, 130, 126),
            OcrLine("Sl.No  Particulars  Qty  Rate  Amount", 30, 150, 510, 176),
            OcrLine("Total", 300, 380, 380, 405),
            OcrLine("E. & O.E.", 40, 430, 160, 452)
        )

        val result = ReceiptOcrParser.parse(lines)

        assertEquals(0, result.items.size)
        assertEquals(null, result.printedTotal)
        assertEquals(0.0, result.calculatedTotal, 0.001)
    }
}
