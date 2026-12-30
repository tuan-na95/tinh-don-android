package com.tinhdon.app.logic

import com.tinhdon.app.model.OrderEntry
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object NumberFormatters {

    private val vnSymbols = DecimalFormatSymbols(Locale("vi", "VN")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    fun formatAmount(value: Double, includeUnit: Boolean = false): String {
        val cleanValue = if (abs(value) < 1e-9) 0.0 else value
        val rounded = cleanValue.roundToLong()
        val isWhole = abs(cleanValue - rounded.toDouble()) < 1e-6

        val formatted = if (isWhole) {
            DecimalFormat("#,##0", vnSymbols).format(rounded)
        } else {
            DecimalFormat("#,##0.##", vnSymbols).format(cleanValue)
        }
        return if (includeUnit) "$formatted đ" else formatted
    }

    fun formatSignedAmount(value: Double): String {
        return if (value < 0) {
            "-${formatAmount(abs(value))}"
        } else {
            formatAmount(value)
        }
    }

    /**
     * Formats a raw numeric token while the user is typing (e.g. "25000" -> "25.000", "12,5" -> "12,5").
     */
    fun formatRawNumberToken(raw: String): String {
        if (raw.isEmpty()) return ""
        val parts = raw.split(',', limit = 2)
        val intPart = parts[0].filter { it.isDigit() }
        val groupedInt = if (intPart.isEmpty()) {
            ""
        } else {
            intPart.reversed().chunked(3).joinToString(".").reversed()
        }
        return if (parts.size == 2) {
            "$groupedInt,${parts[1]}"
        } else {
            groupedInt
        }
    }

    fun formatInputBuffer(buffer: String, isNegative: Boolean): String {
        if (buffer.isEmpty()) {
            return if (isNegative) "-" else "0"
        }
        val prefix = if (isNegative) "- " else ""
        return if (buffer.contains('×')) {
            val parts = buffer.split('×', limit = 2)
            val left = formatRawNumberToken(parts[0])
            val right = formatRawNumberToken(parts.getOrElse(1) { "" })
            if (right.isEmpty()) "$prefix$left × " else "$prefix$left × $right"
        } else {
            "$prefix${formatRawNumberToken(buffer)}"
        }
    }

    fun formatTimestamp(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("HH:mm - dd/MM/yyyy", Locale("vi", "VN"))
        return sdf.format(Date(timestampMillis))
    }

    fun buildShareText(entries: List<OrderEntry>, total: Double): String {
        val sb = StringBuilder()
        sb.appendLine("TỔNG ĐƠN HÀNG")
        sb.appendLine("--------------------")
        entries.forEachIndexed { index, entry ->
            val labelPart = if (entry.label.isNotBlank()) " (${entry.label})" else ""
            val exprPart = if (entry.expression.contains('×')) " [${entry.expression}]" else ""
            sb.appendLine("${index + 1}. ${formatSignedAmount(entry.amount)} đ$exprPart$labelPart")
        }
        sb.appendLine("--------------------")
        sb.append("TỔNG CỘNG (${entries.size} mục): ${formatAmount(total, includeUnit = true)}")
        return sb.toString()
    }
}
