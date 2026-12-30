package com.tinhdon.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tinhdon.app.logic.NumberFormatters
import com.tinhdon.app.ui.AppScreen
import com.tinhdon.app.ui.CalculatorScreen
import com.tinhdon.app.ui.CameraScanScreen
import com.tinhdon.app.ui.HistoryBottomSheet
import com.tinhdon.app.ui.OrderViewModel
import com.tinhdon.app.ui.ScanReviewScreen
import com.tinhdon.app.ui.theme.TinhDonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            TinhDonTheme {
                val vm: OrderViewModel = viewModel()
                val uiState by vm.uiState.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                val context = LocalContext.current

                val galleryLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri ->
                    if (uri != null) {
                        vm.processImageForOcr(uri)
                    }
                }

                LaunchedEffect(uiState.toastMessage) {
                    val msg = uiState.toastMessage ?: return@LaunchedEffect
                    snackbarHostState.showSnackbar(
                        message = msg,
                        duration = SnackbarDuration.Short
                    )
                    vm.consumeMessage()
                }

                BackHandler(enabled = uiState.screen != AppScreen.Calculator) {
                    vm.closeCameraOrReview()
                }

                when (uiState.screen) {
                    AppScreen.Calculator -> {
                        CalculatorScreen(
                            state = uiState.calculator,
                            savedOrdersCount = uiState.savedOrders.size,
                            snackbarHostState = snackbarHostState,
                            onDigit = vm::onDigit,
                            onDecimal = vm::onDecimal,
                            onMultiply = vm::onMultiply,
                            onBackspace = vm::onBackspace,
                            onClearInput = vm::onClearInput,
                            onCommitPlus = vm::onCommitPlus,
                            onSubtract = vm::onSubtract,
                            onRemoveEntry = vm::onRemoveEntry,
                            onUpdateEntry = vm::onUpdateEntry,
                            onUndoLastEntry = vm::onUndoLastEntry,
                            onClearOrder = vm::onClearOrder,
                            onSaveAndNewOrder = vm::onSaveAndStartNewOrder,
                            onCopyOrder = {
                                val text = NumberFormatters.buildShareText(
                                    uiState.calculator.entries,
                                    uiState.calculator.committedTotal
                                )
                                copyToClipboard(context, text)
                                vm.showMessage("Đã sao chép tổng đơn hàng")
                            },
                            onOpenHistory = { vm.setHistoryVisible(true) },
                            onOpenCamera = vm::openCamera,
                            onPickFromGallery = { galleryLauncher.launch("image/*") }
                        )
                    }

                    AppScreen.Camera -> {
                        CameraScanScreen(
                            onImageCaptured = vm::processImageForOcr,
                            onPickFromGallery = { galleryLauncher.launch("image/*") },
                            onClose = vm::closeCameraOrReview
                        )
                    }

                    AppScreen.ScanReview -> {
                        ScanReviewScreen(
                            scanState = uiState.scan,
                            hasExistingOrderEntries = uiState.calculator.entries.isNotEmpty(),
                            onToggleItem = vm::toggleScannedItem,
                            onSelectAll = vm::selectAllScanned,
                            onEditItemAmount = vm::updateScannedAmount,
                            onAddToOrder = { vm.applyScannedAmounts(replaceExisting = false) },
                            onReplaceOrder = { vm.applyScannedAmounts(replaceExisting = true) },
                            onRetakePhoto = vm::openCamera,
                            onPickFromGallery = { galleryLauncher.launch("image/*") },
                            onBack = vm::closeCameraOrReview
                        )
                    }
                }

                if (uiState.showHistorySheet) {
                    HistoryBottomSheet(
                        savedOrders = uiState.savedOrders,
                        onDismiss = { vm.setHistoryVisible(false) },
                        onRestoreOrder = vm::restoreSavedOrder,
                        onCopyOrder = { order ->
                            val text = NumberFormatters.buildShareText(order.entries, order.total)
                            copyToClipboard(context, text)
                            vm.showMessage("Đã sao chép đơn từ lịch sử")
                        },
                        onDeleteOrder = vm::deleteSavedOrder,
                        onClearAllHistory = vm::clearHistory
                    )
                }
            }
        }
    }

    private fun copyToClipboard(context: Context, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Tổng đơn hàng", text))
    }
}
