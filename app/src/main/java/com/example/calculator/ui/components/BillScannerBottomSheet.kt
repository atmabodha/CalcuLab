package com.example.calculator.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.calculator.bill.BillLineItem
import com.example.calculator.bill.BillScanResult
import com.example.calculator.bill.BillScannerEngine
import com.example.calculator.viewmodel.BillScannerUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCalculatorColors
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillScannerBottomSheet(
    billState: BillScannerUiState,
    onDismiss: () -> Unit,
    onSelectEngine: (BillScannerEngine) -> Unit,
    onRetryScan: () -> Unit,
    onTakePhoto: () -> Unit,
    onUploadPhoto: () -> Unit,
    onToggleItem: (Long) -> Unit,
    onAddItem: (String, Double) -> Unit,
    onRemoveItem: (Long) -> Unit,
    onSendFormulaToCalculator: () -> Unit,
    onSendTotalToCalculator: () -> Unit
) {
    val colors = LocalCalculatorColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newItemName by remember { mutableStateOf("") }
    var newItemPrice by remember { mutableStateOf("") }
    var showRawOcrText by remember(billState.scanResult?.rawOcrText) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.chromeSurface,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("bill_scanner_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.scientificActiveBg,
                    border = BorderStroke(1.dp, colors.accentScientific.copy(alpha = 0.4f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = colors.accentScientific,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.bill_sheet_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        val isOffline = billState.selectedEngine == BillScannerEngine.OFFLINE_OCR
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = colors.scientificActiveBg,
                            border = BorderStroke(1.dp, colors.accentScientific.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isOffline) Icons.Rounded.DocumentScanner else Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = colors.accentScientific,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (isOffline) R.string.bill_offline_badge else R.string.bill_ocr_badge
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = colors.accentScientific
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.bill_sheet_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }

            // Dual Action Row: Take Photo / Upload Bill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onTakePhoto,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("bill_take_photo_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentPrimary,
                        contentColor = colors.equalsKeyText
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.bill_take_photo),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onUploadPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("bill_upload_photo_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.accentScientific.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.scientificActiveBg,
                        contentColor = colors.accentScientific
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.bill_upload_photo),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Scanner Engine Toggle: Fast AI (Gemini 3.5 Flash-Lite) vs Offline OCR
            ScannerEngineSelector(
                selectedEngine = billState.selectedEngine,
                onSelectEngine = onSelectEngine
            )

            // Error notice if permission denied, timeout, or scan failed
            billState.errorMessage?.let { errorMsg ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bill_error_banner"),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.controlKeyBg,
                    border = BorderStroke(1.dp, colors.controlKeyBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = colors.errorText,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.errorText
                            )
                        }
                        if (billState.previewBitmap != null && !billState.isAnalyzing) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onRetryScan,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("bill_retry_scan_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, colors.errorText.copy(alpha = 0.5f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = colors.errorText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.bill_retry_button),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.errorText
                                    )
                                }
                                if (billState.selectedEngine != BillScannerEngine.OFFLINE_OCR) {
                                    Button(
                                        onClick = { onSelectEngine(BillScannerEngine.OFFLINE_OCR) },
                                        modifier = Modifier
                                            .weight(1.25f)
                                            .height(48.dp)
                                            .testTag("bill_switch_offline_button"),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.accentScientific,
                                            contentColor = colors.equalsKeyText
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DocumentScanner,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.bill_try_offline_button),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Captured / Uploaded Photo Thumbnail Preview
            billState.previewBitmap?.let { bitmap ->
                val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bill_photo_preview"),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.displayBottom,
                    border = BorderStroke(1.dp, colors.displayBorder)
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = stringResource(R.string.bill_preview_cd),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 180.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }

            // Analyzing Spinner
            if (billState.isAnalyzing) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bill_analyzing_indicator"),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.digitKeyBg,
                    border = BorderStroke(1.dp, colors.displayBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = colors.accentPrimary,
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = stringResource(
                                if (billState.selectedEngine == BillScannerEngine.OFFLINE_OCR) {
                                    R.string.bill_analyzing_offline
                                } else {
                                    R.string.bill_analyzing
                                }
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary
                        )
                    }
                }
            }

            // Empty Prompt State before first scan
            val result = billState.scanResult
            if (result == null && !billState.isAnalyzing && billState.previewBitmap == null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bill_empty_state"),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.digitKeyBg,
                    border = BorderStroke(1.dp, colors.displayBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.chromeSurface,
                            border = BorderStroke(1.dp, colors.displayBorder),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    tint = colors.accentPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.bill_empty_prompt),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Scan Result Breakdown & Verification
            if (result != null && !billState.isAnalyzing) {
                if (result.isPlaceholder) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bill_placeholder_notice"),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.operatorKeyBg,
                        border = BorderStroke(1.dp, colors.accentPrimary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.bill_placeholder_notice),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary
                            )
                        }
                    }
                }

                // Total Verification Card
                if (result.items.isNotEmpty() || result.printedTotal != null) {
                    BillTotalSummaryCard(result = result)
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bill_no_prices_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.operatorKeyBg,
                        border = BorderStroke(1.dp, colors.accentPrimary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.bill_no_prices_found),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                        }
                    }
                }

                // Itemized Prices Section
                if (result.items.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.bill_items_header),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        result.items.forEach { item ->
                            BillLineItemRow(
                                item = item,
                                currencySymbol = result.currencySymbol,
                                onToggle = { onToggleItem(item.id) },
                                onRemove = { onRemoveItem(item.id) }
                            )
                        }
                    }
                }

                // Quick Add Item Row
                val defaultItemName = stringResource(R.string.bill_default_item_name)
                AddBillItemRow(
                    name = newItemName,
                    priceText = newItemPrice,
                    onNameChange = { newItemName = it },
                    onPriceChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            newItemPrice = input
                        }
                    },
                    onAdd = {
                        val parsed = newItemPrice.toDoubleOrNull()
                        if (parsed != null && parsed > 0.0) {
                            onAddItem(newItemName.ifBlank { defaultItemName }, parsed)
                            newItemName = ""
                            newItemPrice = ""
                        }
                    }
                )

                // Optional collapsible raw OCR text for transparency
                if (result.rawOcrText.isNotBlank()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TextButton(
                            onClick = { showRawOcrText = !showRawOcrText },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("bill_toggle_ocr_text_button")
                        ) {
                            Icon(
                                imageVector = if (showRawOcrText) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(
                                    if (showRawOcrText) R.string.bill_hide_scanned_text
                                    else R.string.bill_view_scanned_text
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                        if (showRawOcrText) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bill_raw_ocr_text"),
                                shape = RoundedCornerShape(12.dp),
                                color = colors.displayBottom,
                                border = BorderStroke(1.dp, colors.displayBorder)
                            ) {
                                Text(
                                    text = result.rawOcrText,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp
                                    ),
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                if (result.items.isNotEmpty() || result.calculatedTotal > 0.0) {
                    HorizontalDivider(color = colors.displayBorder)

                    // Export Actions to Calculator
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onSendFormulaToCalculator,
                            modifier = Modifier
                                .weight(1.35f)
                                .height(50.dp)
                                .testTag("bill_send_formula_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentPrimary,
                                contentColor = colors.equalsKeyText
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Calculate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.bill_send_formula),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onSendTotalToCalculator,
                            modifier = Modifier
                                .weight(0.85f)
                                .height(50.dp)
                                .testTag("bill_send_total_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.displayBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = colors.digitKeyBg,
                                contentColor = colors.textPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.bill_send_total),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BillTotalSummaryCard(result: BillScanResult) {
    val colors = LocalCalculatorColors.current
    val currency = result.currencySymbol
    val diff = result.totalDifference

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bill_total_summary_card"),
        shape = RoundedCornerShape(18.dp),
        color = colors.displayTop,
        border = BorderStroke(1.dp, colors.displayBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = result.merchantName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (result.printedTotal != null) {
                    val isMatch = result.isTotalMatching
                    val badgeBg = if (isMatch) colors.scientificActiveBg else colors.controlKeyBg
                    val badgeFg = if (isMatch) colors.accentScientific else colors.errorText
                    val diffFormatted = formatCurrency(currency, abs(diff ?: 0.0))
                    val badgeText = if (isMatch) {
                        stringResource(R.string.bill_total_matches)
                    } else {
                        stringResource(R.string.bill_total_mismatch, diffFormatted)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = badgeBg,
                        border = BorderStroke(1.dp, badgeFg.copy(alpha = 0.4f)),
                        modifier = Modifier.testTag("bill_match_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isMatch) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeFg
                            )
                        }
                    }
                }
            }

            // Primary Calculated Total
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = stringResource(R.string.bill_calculated_total),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Text(
                    text = formatCurrency(currency, result.calculatedTotal),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.accentPrimary,
                    modifier = Modifier.testTag("bill_calculated_total_value")
                )
            }

            HorizontalDivider(color = colors.displayBorder)

            SummaryBreakdownRow(
                label = stringResource(R.string.bill_subtotal_label),
                value = formatCurrency(currency, result.itemsSubtotal)
            )
            if (result.tax > 0.0) {
                SummaryBreakdownRow(
                    label = stringResource(R.string.bill_tax_label),
                    value = "+${formatCurrency(currency, result.tax)}"
                )
            }
            if (result.discount > 0.0) {
                SummaryBreakdownRow(
                    label = stringResource(R.string.bill_discount_label),
                    value = "−${formatCurrency(currency, result.discount)}"
                )
            }
            if (abs(result.roundOff) >= 0.005) {
                val sign = if (result.roundOff > 0) "+" else "−"
                SummaryBreakdownRow(
                    label = stringResource(R.string.bill_round_off_label),
                    value = "$sign${formatCurrency(currency, abs(result.roundOff))}"
                )
            }
            result.printedTotal?.let { printed ->
                SummaryBreakdownRow(
                    label = stringResource(R.string.bill_printed_total),
                    value = formatCurrency(currency, printed)
                )
            }
        }
    }
}

@Composable
private fun SummaryBreakdownRow(label: String, value: String) {
    val colors = LocalCalculatorColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = colors.textPrimary
        )
    }
}

@Composable
private fun BillLineItemRow(
    item: BillLineItem,
    currencySymbol: String,
    onToggle: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = LocalCalculatorColors.current
    val textColor = if (item.included) colors.textPrimary else colors.textSecondary.copy(alpha = 0.6f)
    val decoration = if (item.included) TextDecoration.None else TextDecoration.LineThrough

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bill_item_row_${item.id}"),
        shape = RoundedCornerShape(14.dp),
        color = colors.digitKeyBg,
        border = BorderStroke(1.dp, colors.digitKeyBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.included,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.accentScientific,
                    uncheckedColor = colors.textSecondary,
                    checkmarkColor = colors.equalsKeyText
                ),
                modifier = Modifier.testTag("bill_item_checkbox_${item.id}")
            )
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyLarge.copy(textDecoration = decoration),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            Text(
                text = formatCurrency(currencySymbol, item.price),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    fontFeatureSettings = "tnum",
                    textDecoration = decoration
                ),
                color = if (item.included) colors.textPrimary else colors.textSecondary
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("bill_remove_item_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.bill_remove_item_cd),
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AddBillItemRow(
    name: String,
    priceText: String,
    onNameChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onAdd: () -> Unit
) {
    val colors = LocalCalculatorColors.current
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accentPrimary,
        unfocusedBorderColor = colors.displayBorder,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedContainerColor = colors.digitKeyBg,
        unfocusedContainerColor = colors.digitKeyBg,
        cursorColor = colors.accentPrimary
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.bill_add_item_name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .weight(1.25f)
                .testTag("bill_add_name_input")
        )

        OutlinedTextField(
            value = priceText,
            onValueChange = onPriceChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.bill_add_item_price),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier
                .weight(0.85f)
                .testTag("bill_add_price_input")
        )

        val canAdd = (priceText.toDoubleOrNull() ?: 0.0) > 0.0
        IconButton(
            onClick = onAdd,
            enabled = canAdd,
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (canAdd) colors.accentScientific else colors.digitKeyBg)
                .testTag("bill_add_item_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.bill_add_item_button),
                tint = if (canAdd) colors.equalsKeyText else colors.textSecondary
            )
        }
    }
}

@Composable
private fun ScannerEngineSelector(
    selectedEngine: BillScannerEngine,
    onSelectEngine: (BillScannerEngine) -> Unit
) {
    val colors = LocalCalculatorColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(12.dp),
        color = colors.displayBottom,
        border = BorderStroke(1.dp, colors.displayBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EngineOptionChip(
                label = stringResource(R.string.bill_engine_gemini_lite),
                icon = Icons.Rounded.Bolt,
                selected = selectedEngine == BillScannerEngine.GEMINI_FLASH_LITE,
                testTag = "bill_engine_gemini_lite",
                onClick = { onSelectEngine(BillScannerEngine.GEMINI_FLASH_LITE) },
                modifier = Modifier.weight(1f)
            )
            EngineOptionChip(
                label = stringResource(R.string.bill_engine_offline_ocr),
                icon = Icons.Rounded.DocumentScanner,
                selected = selectedEngine == BillScannerEngine.OFFLINE_OCR,
                testTag = "bill_engine_offline_ocr",
                onClick = { onSelectEngine(BillScannerEngine.OFFLINE_OCR) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun EngineOptionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCalculatorColors.current
    val shape = RoundedCornerShape(9.dp)
    Surface(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = shape,
        color = if (selected) colors.digitKeyBg else androidx.compose.ui.graphics.Color.Transparent,
        border = if (selected) BorderStroke(1.dp, colors.accentScientific.copy(alpha = 0.45f)) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.accentScientific else colors.textSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.textPrimary else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatCurrency(symbol: String, amount: Double): String {
    val formattedNumber = String.format(Locale.US, "%,.2f", amount)
    return if (symbol.isEmpty()) formattedNumber else "$symbol$formattedNumber"
}
