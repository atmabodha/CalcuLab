package com.example

import com.example.calculator.bill.BillLineItem
import com.example.calculator.bill.BillScanResult
import com.example.calculator.viewmodel.CalculatorAction
import com.example.calculator.viewmodel.CalculatorViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BillScannerViewModelTest {

    @Test
    fun billScanResult_computesSubtotalTotalAndMatchingStatus() {
        val result = BillScanResult(
            merchantName = "Cafe Test",
            currencySymbol = "$",
            items = listOf(
                BillLineItem(id = 1L, name = "Coffee", price = 4.75),
                BillLineItem(id = 2L, name = "Toast", price = 11.50),
                BillLineItem(id = 3L, name = "Skipped Item", price = 9.00, included = false)
            ),
            tax = 1.30,
            discount = 0.55,
            printedTotal = 17.00,
            isPlaceholder = false
        )

        assertEquals(16.25, result.itemsSubtotal, 0.001)
        assertEquals(17.00, result.calculatedTotal, 0.001)
        assertTrue(result.isTotalMatching)
        assertEquals("4.75+11.5+1.3−0.55", result.toSumFormula())
    }

    @Test
    fun billScanResult_detectsTotalMismatch() {
        val result = BillScanResult(
            merchantName = "Market",
            currencySymbol = "$",
            items = listOf(
                BillLineItem(id = 1L, name = "Apples", price = 5.00),
                BillLineItem(id = 2L, name = "Milk", price = 4.50)
            ),
            tax = 0.0,
            printedTotal = 11.00
        )

        assertEquals(9.50, result.calculatedTotal, 0.001)
        assertFalse(result.isTotalMatching)
        assertEquals(-1.50, result.totalDifference ?: 0.0, 0.001)
    }

    @Test
    fun viewModel_addToggleRemoveAndExportBillFormulaAndTotal() {
        val vm = CalculatorViewModel()
        vm.onAction(CalculatorAction.OpenBillScanner)
        assertTrue(vm.uiState.value.billScanner.isSheetOpen)

        vm.onAction(CalculatorAction.AddBillItem("Coffee", 4.50))
        vm.onAction(CalculatorAction.AddBillItem("Bagel", 3.25))
        vm.onAction(CalculatorAction.AddBillItem("Muffin", 2.25))

        val items = vm.uiState.value.billScanner.scanResult!!.items
        assertEquals(3, items.size)
        assertEquals(10.00, vm.uiState.value.billScanner.scanResult!!.calculatedTotal, 0.001)

        // Uncheck Bagel -> total drops to 6.75
        vm.onAction(CalculatorAction.ToggleBillItem(items[1].id))
        assertEquals(6.75, vm.uiState.value.billScanner.scanResult!!.calculatedTotal, 0.001)

        // Remove Muffin -> total drops to 4.50
        vm.onAction(CalculatorAction.RemoveBillItem(items[2].id))
        assertEquals(4.50, vm.uiState.value.billScanner.scanResult!!.calculatedTotal, 0.001)

        // Re-include Bagel -> 4.5 + 3.25 = 7.75
        vm.onAction(CalculatorAction.ToggleBillItem(items[1].id))
        vm.onAction(CalculatorAction.SendBillFormulaToCalculator)

        assertFalse(vm.uiState.value.billScanner.isSheetOpen)
        assertEquals("4.5+3.25", vm.uiState.value.expression)
        assertEquals("7.75", vm.uiState.value.livePreview)

        // Evaluate and then insert bill total into a fresh expression
        vm.onAction(CalculatorAction.Evaluate)
        assertEquals("7.75", vm.uiState.value.expression)

        vm.onAction(CalculatorAction.OpenBillScanner)
        vm.onAction(CalculatorAction.SendBillTotalToCalculator)
        assertFalse(vm.uiState.value.billScanner.isSheetOpen)
        assertEquals("7.75", vm.uiState.value.expression)
    }
}
