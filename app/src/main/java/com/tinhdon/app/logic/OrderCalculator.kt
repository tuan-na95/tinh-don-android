package com.tinhdon.app.logic

import com.tinhdon.app.model.OrderEntry

/**
 * Pure state machine for ultra-simple order summing.
 * Supports:
 * - Fast digit entry + "000" shortcut (e.g., 25 + 000 -> 25.000)
 * - Quantity × Unit price (e.g., 3 × 25.000 -> 75.000)
 * - Positive (+) and discount/subtract (-) entries
 * - Live preview total including uncommitted input
 */
data class CalculatorState(
    val entries: List<OrderEntry> = emptyList(),
    val inputBuffer: String = "",
    val isNegative: Boolean = false
) {
    val committedTotal: Double
        get() = entries.sumOf { it.amount }

    val pendingValue: Double?
        get() = OrderCalculator.evaluateBuffer(inputBuffer, isNegative)

    val liveTotal: Double
        get() = committedTotal + (pendingValue ?: 0.0)

    val displayInput: String
        get() = NumberFormatters.formatInputBuffer(inputBuffer, isNegative)
}

object OrderCalculator {

    private const val MAX_NUMBER_DIGITS = 12

    fun evaluateBuffer(buffer: String, isNegative: Boolean): Double? {
        if (buffer.isBlank()) return null
        val sign = if (isNegative) -1.0 else 1.0

        return if (buffer.contains('×')) {
            val parts = buffer.split('×', limit = 2)
            val left = parseRawNumber(parts[0]) ?: return null
            val rightStr = parts.getOrElse(1) { "" }
            if (rightStr.isBlank()) {
                left * sign
            } else {
                val right = parseRawNumber(rightStr) ?: return null
                left * right * sign
            }
        } else {
            val value = parseRawNumber(buffer) ?: return null
            value * sign
        }
    }

    private fun parseRawNumber(raw: String): Double? {
        if (raw.isBlank()) return null
        val normalized = raw.replace(',', '.')
        return normalized.toDoubleOrNull()
    }

    private fun currentSegment(buffer: String): String {
        return if (buffer.contains('×')) {
            buffer.substringAfter('×')
        } else {
            buffer
        }
    }

    fun onDigit(state: CalculatorState, digit: String): CalculatorState {
        val segment = currentSegment(state.inputBuffer)
        val digitCount = segment.count { it.isDigit() }
        if (digitCount + digit.length > MAX_NUMBER_DIGITS) return state

        // Avoid redundant leading zeros like "000" when segment is empty or "0"
        if (segment.isEmpty() && (digit == "000" || digit == "00")) {
            return state
        }
        if (segment == "0" && digit == "0") {
            return state
        }
        if (segment == "0" && digit == "000") {
            return state
        }
        val newBuffer = if (segment == "0" && digit.length == 1 && digit != "0") {
            state.inputBuffer.dropLast(1) + digit
        } else {
            state.inputBuffer + digit
        }
        return state.copy(inputBuffer = newBuffer)
    }

    fun onDecimal(state: CalculatorState): CalculatorState {
        val segment = currentSegment(state.inputBuffer)
        if (segment.contains(',')) return state
        val addition = if (segment.isEmpty()) "0," else ","
        return state.copy(inputBuffer = state.inputBuffer + addition)
    }

    fun onMultiply(state: CalculatorState): CalculatorState {
        if (state.inputBuffer.isEmpty()) return state
        if (state.inputBuffer.contains('×')) {
            // Evaluate current multiplication first so user can continue naturally
            val value = evaluateBuffer(state.inputBuffer, isNegative = false) ?: return state
            val clean = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString().replace('.', ',')
            return state.copy(inputBuffer = "$clean×")
        }
        val cleaned = state.inputBuffer.trimEnd(',')
        return state.copy(inputBuffer = "$cleaned×")
    }

    fun onBackspace(state: CalculatorState): CalculatorState {
        return when {
            state.inputBuffer.isNotEmpty() -> state.copy(inputBuffer = state.inputBuffer.dropLast(1))
            state.isNegative -> state.copy(isNegative = false)
            else -> state
        }
    }

    fun onClearInput(state: CalculatorState): CalculatorState {
        return state.copy(inputBuffer = "", isNegative = false)
    }

    fun onClearAll(state: CalculatorState): CalculatorState {
        return CalculatorState()
    }

    /**
     * Pressing '+' or '=' commits the current input to the order list and prepares next positive entry.
     */
    fun onCommitPlus(state: CalculatorState): CalculatorState {
        if (state.inputBuffer.isBlank()) {
            return state.copy(isNegative = false)
        }
        return commitCurrentBuffer(state, nextIsNegative = false)
    }

    /**
     * Pressing '-':
     * - If inputBuffer is empty, toggles subtraction sign for the next entry.
     * - If inputBuffer has a number, commits it first and sets next entry to negative.
     */
    fun onSubtract(state: CalculatorState): CalculatorState {
        if (state.inputBuffer.isBlank()) {
            return state.copy(isNegative = !state.isNegative)
        }
        return commitCurrentBuffer(state, nextIsNegative = true)
    }

    private fun commitCurrentBuffer(state: CalculatorState, nextIsNegative: Boolean): CalculatorState {
        val cleanedBuffer = state.inputBuffer.trimEnd('×', ',')
        val amount = evaluateBuffer(cleanedBuffer, state.isNegative) ?: return state.copy(
            inputBuffer = "",
            isNegative = nextIsNegative
        )
        if (amount == 0.0) {
            return state.copy(inputBuffer = "", isNegative = nextIsNegative)
        }

        val expression = NumberFormatters.formatInputBuffer(cleanedBuffer, state.isNegative)
        val entry = OrderEntry(
            amount = amount,
            expression = expression
        )
        return state.copy(
            entries = state.entries + entry,
            inputBuffer = "",
            isNegative = nextIsNegative
        )
    }

    fun onRemoveEntry(state: CalculatorState, entryId: String): CalculatorState {
        return state.copy(entries = state.entries.filterNot { it.id == entryId })
    }

    fun onUndoLastEntry(state: CalculatorState): CalculatorState {
        if (state.entries.isEmpty()) return state
        return state.copy(entries = state.entries.dropLast(1))
    }

    fun onUpdateEntry(state: CalculatorState, entryId: String, newAmount: Double, newLabel: String): CalculatorState {
        val updated = state.entries.map { entry ->
            if (entry.id == entryId) {
                entry.copy(
                    amount = newAmount,
                    expression = NumberFormatters.formatSignedAmount(newAmount),
                    label = newLabel.trim()
                )
            } else {
                entry
            }
        }
        return state.copy(entries = updated)
    }

    fun onAddEntries(state: CalculatorState, newEntries: List<OrderEntry>, replaceExisting: Boolean = false): CalculatorState {
        val base = if (replaceExisting) emptyList() else state.entries
        return state.copy(entries = base + newEntries)
    }
}
