package com.tinhdon.app.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderCalculatorTest {

    @Test
    fun sumMultipleOrdersWith000Shortcut() {
        var state = CalculatorState()
        // Type 25 + 000 + '+'
        state = OrderCalculator.onDigit(state, "2")
        state = OrderCalculator.onDigit(state, "5")
        state = OrderCalculator.onDigit(state, "000")
        state = OrderCalculator.onCommitPlus(state)

        // Type 40 + 000 + '+'
        state = OrderCalculator.onDigit(state, "4")
        state = OrderCalculator.onDigit(state, "0")
        state = OrderCalculator.onDigit(state, "000")
        state = OrderCalculator.onCommitPlus(state)

        assertEquals(2, state.entries.size)
        assertEquals(65_000.0, state.committedTotal, 0.001)
    }

    @Test
    fun multiplyQuantityByUnitPriceAndSubtractDiscount() {
        var state = CalculatorState()
        // 3 × 35.000 = 105.000
        state = OrderCalculator.onDigit(state, "3")
        state = OrderCalculator.onMultiply(state)
        state = OrderCalculator.onDigit(state, "3")
        state = OrderCalculator.onDigit(state, "5")
        state = OrderCalculator.onDigit(state, "000")
        assertEquals(105_000.0, state.liveTotal, 0.001)

        // Press '-' directly like a normal calculator: commits 105.000 and sets negative for discount
        state = OrderCalculator.onSubtract(state)
        assertEquals(105_000.0, state.committedTotal, 0.001)
        assertTrue(state.isNegative)

        // Discount 15.000
        state = OrderCalculator.onDigit(state, "1")
        state = OrderCalculator.onDigit(state, "5")
        state = OrderCalculator.onDigit(state, "000")
        state = OrderCalculator.onCommitPlus(state)

        assertEquals(2, state.entries.size)
        assertEquals(90_000.0, state.committedTotal, 0.001)
        assertFalse(state.isNegative)
    }

    @Test
    fun decimalQuantityMultiplication() {
        var state = CalculatorState()
        // 1,5 × 40.000 = 60.000
        state = OrderCalculator.onDigit(state, "1")
        state = OrderCalculator.onDecimal(state)
        state = OrderCalculator.onDigit(state, "5")
        state = OrderCalculator.onMultiply(state)
        state = OrderCalculator.onDigit(state, "4")
        state = OrderCalculator.onDigit(state, "0")
        state = OrderCalculator.onDigit(state, "000")
        state = OrderCalculator.onCommitPlus(state)

        assertEquals(60_000.0, state.committedTotal, 0.001)
    }

    @Test
    fun undoAndRemoveEntryUpdateTotal() {
        var state = CalculatorState()
        state = OrderCalculator.onDigit(state, "50000")
        state = OrderCalculator.onCommitPlus(state)
        state = OrderCalculator.onDigit(state, "30000")
        state = OrderCalculator.onCommitPlus(state)
        state = OrderCalculator.onDigit(state, "20000")
        state = OrderCalculator.onCommitPlus(state)

        assertEquals(100_000.0, state.committedTotal, 0.001)

        state = OrderCalculator.onUndoLastEntry(state)
        assertEquals(80_000.0, state.committedTotal, 0.001)

        val firstId = state.entries.first().id
        state = OrderCalculator.onRemoveEntry(state, firstId)
        assertEquals(30_000.0, state.committedTotal, 0.001)
    }

    @Test
    fun formattingMatchesVietnameseStyle() {
        assertEquals("125.000", NumberFormatters.formatAmount(125_000.0))
        assertEquals("125.000 đ", NumberFormatters.formatAmount(125_000.0, includeUnit = true))
        assertEquals("-10.000", NumberFormatters.formatSignedAmount(-10_000.0))
        assertEquals("3 × 25.000", NumberFormatters.formatInputBuffer("3×25000", isNegative = false))
    }
}
