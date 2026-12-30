package com.tinhdon.app.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptTextParserTest {

    @Test
    fun parsesVietnamesePrintedReceiptAndUnchecksSummaryTotal() {
        val receipt = """
            QUÁN CÀ PHÊ SÀI GÒN
            Ngày: 29/12/2026 14:35
            SĐT: 0912345678
            HD004512
            1. Cà phê sữa đá   2   29.000   58.000
            2. Trà đào cam sả   1   45.000   45.000
            3. Bánh mì chảo   35.000đ
            Tổng cộng: 138.000đ
            Khách đưa: 200.000đ
            Tiền thừa: 62.000đ
        """.trimIndent()

        val results = ReceiptTextParser.parseRawText(receipt)
        val selected = results.filter { it.selected }

        // Should select the 3 line items: 58.000, 45.000, 35.000 = 138.000
        assertEquals(3, selected.size)
        assertEquals(138_000.0, selected.sumOf { it.amount }, 0.001)

        // Summary lines should still be detected, marked as summary, and unchecked by default
        val summaries = results.filter { it.isSummaryLine }
        assertEquals(3, summaries.size)
        assertTrue(summaries.none { it.selected })
    }

    @Test
    fun parsesZaloOrderWithKShorthandAndMultipliers() {
        val zaloNote = """
            Đơn chị Lan 0987.654.321
            2 x 45k áo thun
            3x35k quần short
            ship 25.5k
            phụ kiện 15k + 20k
        """.trimIndent()

        val results = ReceiptTextParser.parseRawText(zaloNote)
        val amounts = results.map { it.amount }

        // 90.000 + 105.000 + 25.500 + 15.000 + 20.000 = 255.500
        assertEquals(listOf(90_000.0, 105_000.0, 25_500.0, 15_000.0, 20_000.0), amounts)
        assertEquals(255_500.0, results.sumOf { it.amount }, 0.001)
    }

    @Test
    fun handlesEqualsExpressionWithoutDoubleCounting() {
        val text = """
            2 x 35.000 = 70.000
            3 x 20k = 60.000đ
        """.trimIndent()

        val results = ReceiptTextParser.parseRawText(text)
        assertEquals(listOf(70_000.0, 60_000.0), results.map { it.amount })
    }

    @Test
    fun autoSelectsSummaryWhenOnlySummaryLinesPresent() {
        val croppedTotalOnly = """
            Tổng thanh toán: 450.000 VND
        """.trimIndent()

        val results = ReceiptTextParser.parseRawText(croppedTotalOnly)
        assertEquals(1, results.size)
        assertTrue(results.first().isSummaryLine)
        assertTrue(results.first().selected)
        assertEquals(450_000.0, results.first().amount, 0.001)
    }

    @Test
    fun ignoresDatesTimesPhonesPercentagesAndYears() {
        val noise = """
            Ngày 29/12/2026
            Giờ 08:45:12
            Hotline 0909 123 456
            VAT 10%
            Năm 2026
            Tiền hàng 120000
        """.trimIndent()

        val results = ReceiptTextParser.parseRawText(noise)
        assertEquals(1, results.size)
        assertEquals(120_000.0, results.first().amount, 0.001)
        assertFalse(results.first().isSummaryLine)
    }
}
