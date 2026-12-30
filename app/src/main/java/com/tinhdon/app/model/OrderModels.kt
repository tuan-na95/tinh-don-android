package com.tinhdon.app.model

import java.util.UUID

data class OrderEntry(
    val id: String = UUID.randomUUID().toString(),
    val amount: Double,
    val expression: String,
    val label: String = "",
    val fromCamera: Boolean = false
)

data class SavedOrder(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val entries: List<OrderEntry>,
    val total: Double
)

data class ScannedAmount(
    val id: String = UUID.randomUUID().toString(),
    val amount: Double,
    val rawMatch: String,
    val lineText: String,
    val isSummaryLine: Boolean = false,
    val selected: Boolean = !isSummaryLine
)
