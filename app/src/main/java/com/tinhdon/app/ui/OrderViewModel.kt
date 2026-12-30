package com.tinhdon.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.tinhdon.app.data.OrderHistoryStore
import com.tinhdon.app.logic.CalculatorState
import com.tinhdon.app.logic.NumberFormatters
import com.tinhdon.app.logic.OrderCalculator
import com.tinhdon.app.model.OrderEntry
import com.tinhdon.app.model.SavedOrder
import com.tinhdon.app.model.ScannedAmount
import com.tinhdon.app.ocr.ReceiptOcrAnalyzer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface AppScreen {
    data object Calculator : AppScreen
    data object Camera : AppScreen
    data object ScanReview : AppScreen
}

data class ScanUiState(
    val imageUri: Uri? = null,
    val isScanning: Boolean = false,
    val scannedAmounts: List<ScannedAmount> = emptyList(),
    val rawLines: List<String> = emptyList(),
    val errorMessage: String? = null
) {
    val selectedAmounts: List<ScannedAmount>
        get() = scannedAmounts.filter { it.selected }

    val selectedTotal: Double
        get() = selectedAmounts.sumOf { it.amount }
}

data class MainUiState(
    val screen: AppScreen = AppScreen.Calculator,
    val calculator: CalculatorState = CalculatorState(),
    val scan: ScanUiState = ScanUiState(),
    val savedOrders: List<SavedOrder> = emptyList(),
    val showHistorySheet: Boolean = false,
    val toastMessage: String? = null
)

class OrderViewModel(application: Application) : AndroidViewModel(application) {

    private val store = OrderHistoryStore(application)

    private val _uiState = MutableStateFlow(
        MainUiState(
            calculator = CalculatorState(entries = store.loadCurrentEntries()),
            savedOrders = store.loadSavedOrders()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private fun updateCalculator(transform: (CalculatorState) -> CalculatorState) {
        _uiState.update { state ->
            val updatedCalc = transform(state.calculator)
            if (updatedCalc.entries != state.calculator.entries) {
                store.saveCurrentEntries(updatedCalc.entries)
            }
            state.copy(calculator = updatedCalc)
        }
    }

    fun onDigit(digit: String) = updateCalculator { OrderCalculator.onDigit(it, digit) }
    fun onDecimal() = updateCalculator { OrderCalculator.onDecimal(it) }
    fun onMultiply() = updateCalculator { OrderCalculator.onMultiply(it) }
    fun onBackspace() = updateCalculator { OrderCalculator.onBackspace(it) }
    fun onClearInput() = updateCalculator { OrderCalculator.onClearInput(it) }
    fun onCommitPlus() = updateCalculator { OrderCalculator.onCommitPlus(it) }
    fun onSubtract() = updateCalculator { OrderCalculator.onSubtract(it) }
    fun onRemoveEntry(entryId: String) = updateCalculator { OrderCalculator.onRemoveEntry(it, entryId) }
    fun onUndoLastEntry() = updateCalculator { OrderCalculator.onUndoLastEntry(it) }

    fun onUpdateEntry(entryId: String, newAmount: Double, newLabel: String) {
        updateCalculator { OrderCalculator.onUpdateEntry(it, entryId, newAmount, newLabel) }
    }

    fun onClearOrder() {
        updateCalculator { OrderCalculator.onClearAll(it) }
        showMessage("Đã xóa đơn hiện tại")
    }

    fun onSaveAndStartNewOrder() {
        // Commit any pending typed number first so nothing is lost
        val committed = OrderCalculator.onCommitPlus(_uiState.value.calculator)
        if (committed.entries.isEmpty()) {
            showMessage("Đơn hàng chưa có khoản nào")
            return
        }
        val order = SavedOrder(
            entries = committed.entries,
            total = committed.committedTotal
        )
        val updatedHistory = store.saveOrder(order)
        store.saveCurrentEntries(emptyList())
        _uiState.update {
            it.copy(
                calculator = CalculatorState(),
                savedOrders = updatedHistory,
                toastMessage = "Đã lưu đơn ${NumberFormatters.formatAmount(order.total, includeUnit = true)}"
            )
        }
    }

    fun openCamera() {
        _uiState.update { it.copy(screen = AppScreen.Camera) }
    }

    fun closeCameraOrReview() {
        _uiState.update {
            it.copy(
                screen = AppScreen.Calculator,
                scan = ScanUiState()
            )
        }
    }

    fun processImageForOcr(imageUri: Uri) {
        _uiState.update {
            it.copy(
                screen = AppScreen.ScanReview,
                scan = ScanUiState(imageUri = imageUri, isScanning = true)
            )
        }

        ReceiptOcrAnalyzer.analyzeImageUri(
            context = getApplication(),
            imageUri = imageUri,
            onSuccess = { result ->
                _uiState.update {
                    it.copy(
                        scan = it.scan.copy(
                            isScanning = false,
                            scannedAmounts = result.amounts,
                            rawLines = result.rawLines,
                            errorMessage = if (result.amounts.isEmpty()) {
                                "Không tìm thấy số tiền nào trong ảnh. Hãy chụp rõ hơn hoặc chọn ảnh khác."
                            } else {
                                null
                            }
                        )
                    )
                }
            },
            onError = { error ->
                _uiState.update {
                    it.copy(
                        scan = it.scan.copy(
                            isScanning = false,
                            errorMessage = error
                        )
                    )
                }
            }
        )
    }

    fun toggleScannedItem(id: String) {
        _uiState.update { state ->
            val updated = state.scan.scannedAmounts.map { item ->
                if (item.id == id) item.copy(selected = !item.selected) else item
            }
            state.copy(scan = state.scan.copy(scannedAmounts = updated))
        }
    }

    fun selectAllScanned(selectAll: Boolean) {
        _uiState.update { state ->
            val updated = state.scan.scannedAmounts.map { it.copy(selected = selectAll) }
            state.copy(scan = state.scan.copy(scannedAmounts = updated))
        }
    }

    fun updateScannedAmount(id: String, newAmount: Double) {
        _uiState.update { state ->
            val updated = state.scan.scannedAmounts.map { item ->
                if (item.id == id) item.copy(amount = newAmount, selected = true) else item
            }
            state.copy(scan = state.scan.copy(scannedAmounts = updated))
        }
    }

    fun applyScannedAmounts(replaceExisting: Boolean) {
        val selected = _uiState.value.scan.selectedAmounts
        if (selected.isEmpty()) {
            showMessage("Hãy chọn ít nhất 1 khoản tiền")
            return
        }

        val newEntries = selected.map { scanned ->
            val compactLabel = buildCompactLabel(scanned.lineText, scanned.rawMatch)
            OrderEntry(
                amount = scanned.amount,
                expression = NumberFormatters.formatAmount(scanned.amount),
                label = compactLabel,
                fromCamera = true
            )
        }

        val updatedCalc = OrderCalculator.onAddEntries(
            state = _uiState.value.calculator,
            newEntries = newEntries,
            replaceExisting = replaceExisting
        )
        store.saveCurrentEntries(updatedCalc.entries)

        val addedTotal = selected.sumOf { it.amount }
        _uiState.update {
            it.copy(
                screen = AppScreen.Calculator,
                calculator = updatedCalc,
                scan = ScanUiState(),
                toastMessage = "Đã thêm ${newEntries.size} khoản (${NumberFormatters.formatAmount(addedTotal, includeUnit = true)})"
            )
        }
    }

    fun setHistoryVisible(visible: Boolean) {
        _uiState.update { it.copy(showHistorySheet = visible) }
    }

    fun restoreSavedOrder(order: SavedOrder) {
        store.saveCurrentEntries(order.entries)
        _uiState.update {
            it.copy(
                calculator = CalculatorState(entries = order.entries),
                showHistorySheet = false,
                toastMessage = "Đã mở lại đơn ${NumberFormatters.formatAmount(order.total, includeUnit = true)}"
            )
        }
    }

    fun deleteSavedOrder(orderId: String) {
        val updated = store.deleteSavedOrder(orderId)
        _uiState.update { it.copy(savedOrders = updated) }
    }

    fun clearHistory() {
        store.clearHistory()
        _uiState.update { it.copy(savedOrders = emptyList(), toastMessage = "Đã xóa lịch sử đơn") }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun buildCompactLabel(lineText: String, rawMatch: String): String {
        val withoutMatch = lineText.replace(rawMatch, "").trim(' ', '-', ':', '.', ',', '=', '×', 'x')
        return if (withoutMatch.isBlank()) {
            "Từ ảnh"
        } else {
            withoutMatch.take(28)
        }
    }
}
