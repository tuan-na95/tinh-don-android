package com.tinhdon.app.logic

import com.tinhdon.app.model.ScannedAmount
import java.text.Normalizer
import kotlin.math.abs

/**
 * Intelligent Vietnamese receipt / invoice / handwritten order OCR price parser.
 * Extracts prices and expressions like:
 * - "45k", "45.5k", "120K" -> 45.000, 45.500, 120.000
 * - "45.000", "45,000đ", "1.250.000 VND" -> 45.000, 45.000, 1.250.000
 * - "2 x 35.000", "3x45k", "2 x 35.000 = 70.000" -> 70.000, 135.000, 70.000
 * - Filters out dates, times, Vietnamese phone numbers, percentages, and invoice IDs
 * - Detects summary lines ("Tổng cộng", "Thành tiền", "Total", etc.) and marks them unchecked by default
 *   to prevent double-counting when summing itemized orders.
 */
object ReceiptTextParser {

    private val summaryKeywords = listOf(
        "tong cong",
        "tong tien",
        "tong don",
        "tong thanh toan",
        "thanh toan",
        "tam tinh",
        "subtotal",
        "grand total",
        "total",
        "tien khach dua",
        "khach dua",
        "tien thua",
        "tien thoi",
        "tien mat",
        "chuyen khoan",
        "cong tien",
        "tong:"
    )

    // Patterns to strip before extracting prices so they never get misread as money
    private val dateRegex = Regex("""\b\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}\b""")
    private val timeRegex = Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\b""")
    private val phoneRegex = Regex("""(?:\+?84|0)(?:[\s.\-]?\d){8,10}\b""")
    private val percentRegex = Regex("""\b\d+(?:[.,]\d+)?\s*%""")
    private val orderCodeRegex = Regex("""(?:#|HD|DH|MA|NO\.?|SO)\s*\d{3,}""", RegexOption.IGNORE_CASE)
    private val leadingIndexRegex = Regex("""^\s*\d{1,2}\s*[.)]\s+""")

    // Multiplication expression like "2 x 35.000", "3x45k", "1.5 * 40.000"
    private val multiplyRegex = Regex(
        """(?<!\d)(\d{1,3}(?:[.,]\d{1,2})?)\s*[xX×*]\s*(\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d{1,2})?\s*[kK]|\d{4,7})(?:\s*(?:đ|d|vnd|vnđ))?(?!\d)""",
        RegexOption.IGNORE_CASE
    )

    // Vietnamese shorthand "45k", "45.5k", "45,5K"
    private val kAmountRegex = Regex(
        """(?<!\d)(\d{1,5}(?:[.,]\d{1,2})?)\s*[kK](?![a-zA-Z0-9])"""
    )

    // Grouped currency amounts like "45.000", "1.250.000", "45,000đ", "120.000 VND"
    private val groupedAmountRegex = Regex(
        """(?<!\d)(\d{1,3}(?:[.,]\d{3})+)(?:\s*(?:đ|d|vnd|vnđ))?(?!\d)""",
        RegexOption.IGNORE_CASE
    )

    // Explicit currency suffix without grouping like "45000đ", "120000 VND", "50000d"
    private val suffixedAmountRegex = Regex(
        """(?<!\d)(\d{3,8})\s*(?:đ|vnđ|vnd|d\b)""",
        RegexOption.IGNORE_CASE
    )

    // Plain 4-to-7 digit integers (common on handwritten notes or unformatted receipts, e.g. 25000, 150000)
    private val plainLargeIntRegex = Regex("""(?<!\d)(\d{4,7})(?!\d)""")

    // Standalone small number line (e.g., handwritten column "25", "30", "45" meaning shorthand or units)
    private val standaloneNumberLineRegex = Regex("""^\s*[-+]?\s*(\d{1,6}(?:[.,]\d{1,2})?)\s*$""")

    fun parseLines(lines: List<String>): List<ScannedAmount> {
        val rawResults = mutableListOf<ScannedAmount>()

        for (originalLine in lines) {
            val trimmed = originalLine.trim()
            if (trimmed.isEmpty()) continue

            val isSummary = isSummaryLine(trimmed)
            val extracted = extractAmountsFromLine(trimmed)

            for ((amount, rawMatch) in extracted) {
                if (amount > 0.0) {
                    rawResults.add(
                        ScannedAmount(
                            amount = amount,
                            rawMatch = rawMatch,
                            lineText = trimmed,
                            isSummaryLine = isSummary,
                            selected = !isSummary
                        )
                    )
                }
            }
        }

        // If every single detected amount came from a summary line (e.g., user photographed only the total),
        // auto-select them so the user doesn't have to check manually.
        val hasRegularItem = rawResults.any { !it.isSummaryLine }
        return if (!hasRegularItem && rawResults.isNotEmpty()) {
            rawResults.map { it.copy(selected = true) }
        } else {
            rawResults
        }
    }

    fun parseRawText(fullText: String): List<ScannedAmount> {
        return parseLines(fullText.lines())
    }

    internal fun isSummaryLine(line: String): Boolean {
        val normalized = stripVietnameseAccents(line).lowercase()
        if (summaryKeywords.any { normalized.contains(it) }) {
            return true
        }
        // Standalone "tong" or "thanh tien" at the beginning or followed by separator
        if (Regex("""\b(tong|thanh tien|cong)\b""").containsMatchIn(normalized)) {
            // Avoid flagging product names like "cơm tấm tổng hợp" or "trà đào cộng thêm"
            if (!normalized.contains("tong hop") && !normalized.contains("cong them")) {
                return true
            }
        }
        return false
    }

    private fun extractAmountsFromLine(originalLine: String): List<Pair<Double, String>> {
        // Handle explicit "=" expression on a line, e.g., "2 x 35.000 = 70.000" -> take RHS
        if (originalLine.contains('=')) {
            val rhs = originalLine.substringAfterLast('=').trim()
            val rhsAmounts = extractAmountsFromCleanText(sanitizeLine(rhs))
            if (rhsAmounts.isNotEmpty()) {
                return rhsAmounts
            }
        }

        // Handle explicit "+" list on a line, e.g., "25k + 30k + 45k" or "20.000 + 35.000"
        if (originalLine.contains('+')) {
            val segments = originalLine.split('+')
            val collected = mutableListOf<Pair<Double, String>>()
            for (seg in segments) {
                collected.addAll(extractAmountsFromCleanText(sanitizeLine(seg)))
            }
            if (collected.isNotEmpty()) {
                return collected
            }
        }

        val cleaned = sanitizeLine(originalLine)
        if (cleaned.isBlank()) return emptyList()

        val found = extractAmountsFromCleanText(cleaned)
        if (found.size <= 1) return found

        // Receipt row heuristic:
        // On printed receipts, a line often shows: "Trà sữa   2   35.000   70.000" (qty, unit price, line total).
        // If the line has text (a product name) and multiple currency values where the last one is a multiple
        // of an earlier one (or is the largest/rightmost total), keep only the rightmost line total.
        val hasLetters = cleaned.any { it.isLetter() && it !in listOf('k', 'K', 'd', 'D', 'đ', 'Đ', 'x', 'X') }
        if (hasLetters && found.size >= 2) {
            val lastVal = found.last().first
            val earlierVal = found[found.size - 2].first
            if (earlierVal > 0 && lastVal >= earlierVal) {
                val ratio = lastVal / earlierVal
                val nearestInt = Math.round(ratio).toDouble()
                if (nearestInt >= 1.0 && abs(ratio - nearestInt) < 0.01) {
                    return listOf(found.last())
                }
            }
            // If line has product name + 2 grouped prices (e.g. unit price & subtotal), prefer rightmost
            return listOf(found.last())
        }

        return found
    }

    private fun sanitizeLine(line: String): String {
        var s = line.trim()
        // Common OCR typos in digits adjacent to money separators: O->0 when surrounded by digits
        s = s.replace(Regex("""(?<=\d)[oO](?=\d)"""), "0")
        s = leadingIndexRegex.replace(s, "")
        s = dateRegex.replace(s, " ")
        s = timeRegex.replace(s, " ")
        s = phoneRegex.replace(s, " ")
        s = percentRegex.replace(s, " ")
        s = orderCodeRegex.replace(s, " ")
        return s.trim()
    }

    private fun extractAmountsFromCleanText(cleaned: String): List<Pair<Double, String>> {
        if (cleaned.isBlank()) return emptyList()

        // Track character ranges already matched so higher-priority patterns aren't double-matched
        val occupied = BooleanArray(cleaned.length)
        val matches = mutableListOf<Triple<Int, Double, String>>() // (startIndex, amount, rawMatch)

        fun claim(range: IntRange, amount: Double, raw: String) {
            if (range.first < 0 || range.last >= occupied.size) return
            if ((range.first..range.last).any { occupied[it] }) return
            for (i in range) occupied[i] = true
            matches.add(Triple(range.first, amount, raw.trim()))
        }

        // 1. Multiplication expressions (e.g., "2 x 35.000", "3x45k")
        for (m in multiplyRegex.findAll(cleaned)) {
            val qtyStr = m.groupValues[1].replace(',', '.')
            val priceStr = m.groupValues[2]
            val qty = qtyStr.toDoubleOrNull() ?: continue
            val unitPrice = parsePriceToken(priceStr) ?: continue
            if (qty > 0 && unitPrice > 0) {
                claim(m.range, qty * unitPrice, m.value)
            }
        }

        // 2. "k" / "K" shorthand (e.g., "45k", "45.5k")
        for (m in kAmountRegex.findAll(cleaned)) {
            val num = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: continue
            if (num > 0) {
                claim(m.range, num * 1000.0, m.value)
            }
        }

        // 3. Grouped currency amounts (e.g., "45.000", "1,250,000đ")
        for (m in groupedAmountRegex.findAll(cleaned)) {
            val digits = m.groupValues[1].replace(".", "").replace(",", "")
            val value = digits.toDoubleOrNull() ?: continue
            if (value >= 100.0) {
                claim(m.range, value, m.value)
            }
        }

        // 4. Explicit currency suffix (e.g., "45000đ", "120000 VND")
        for (m in suffixedAmountRegex.findAll(cleaned)) {
            val value = m.groupValues[1].toDoubleOrNull() ?: continue
            if (value >= 100.0) {
                claim(m.range, value, m.value)
            }
        }

        // 5. Plain 4-to-7 digit numbers (e.g., "25000", "150000") - skip years 1990..2035
        for (m in plainLargeIntRegex.findAll(cleaned)) {
            val rawDigits = m.groupValues[1]
            if (rawDigits.startsWith("0")) continue
            val value = rawDigits.toDoubleOrNull() ?: continue
            if (value in 1990.0..2035.0) continue
            claim(m.range, value, m.value)
        }

        // 6. If nothing matched yet, check if the entire line is a standalone number (e.g. simple list "25", "150")
        if (matches.isEmpty()) {
            val standalone = standaloneNumberLineRegex.matchEntire(cleaned)
            if (standalone != null) {
                val raw = standalone.groupValues[1]
                val value = raw.replace(',', '.').toDoubleOrNull()
                if (value != null && value > 0.0 && value !in 1990.0..2035.0) {
                    matches.add(Triple(0, value, raw))
                }
            }
        }

        return matches
            .sortedBy { it.first }
            .map { Pair(it.second, it.third) }
    }

    private fun parsePriceToken(token: String): Double? {
        val trimmed = token.trim()
        if (trimmed.endsWith("k", ignoreCase = true)) {
            val num = trimmed.dropLast(1).trim().replace(',', '.').toDoubleOrNull() ?: return null
            return num * 1000.0
        }
        // Check if grouped thousand separators like 35.000 or 1,250,000
        if (Regex("""^\d{1,3}(?:[.,]\d{3})+$""").matches(trimmed)) {
            return trimmed.replace(".", "").replace(",", "").toDoubleOrNull()
        }
        return trimmed.replace(',', '.').toDoubleOrNull()
    }

    internal fun stripVietnameseAccents(input: String): String {
        val replaced = input.replace('đ', 'd').replace('Đ', 'D')
        val normalized = Normalizer.normalize(replaced, Normalizer.Form.NFD)
        return normalized.replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
    }
}
