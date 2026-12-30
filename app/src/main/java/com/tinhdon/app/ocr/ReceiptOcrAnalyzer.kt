package com.tinhdon.app.ocr

import android.content.Context
import android.graphics.Rect
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tinhdon.app.logic.ReceiptTextParser
import com.tinhdon.app.model.ScannedAmount
import kotlin.math.abs
import kotlin.math.max

data class OcrScanResult(
    val amounts: List<ScannedAmount>,
    val rawLines: List<String>
)

object ReceiptOcrAnalyzer {

    fun analyzeImageUri(
        context: Context,
        imageUri: Uri,
        onSuccess: (OcrScanResult) -> Unit,
        onError: (String) -> Unit
    ) {
        val image = try {
            InputImage.fromFilePath(context, imageUri)
        } catch (e: Exception) {
            onError("Không đọc được ảnh: ${e.localizedMessage ?: "Lỗi tập tin"}")
            return
        }

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val mergedLines = mergeVisualRows(visionText)
                val parsed = ReceiptTextParser.parseLines(mergedLines)
                onSuccess(OcrScanResult(amounts = parsed, rawLines = mergedLines))
            }
            .addOnFailureListener { e ->
                onError("Không nhận diện được chữ trong ảnh: ${e.localizedMessage ?: "Vui lòng thử lại"}")
            }
            .addOnCompleteListener {
                recognizer.close()
            }
    }

    /**
     * Groups ML Kit text lines that sit on the same horizontal row on a receipt
     * (e.g. item name on the left + price on the right), sorted top-to-bottom and left-to-right.
     */
    private fun mergeVisualRows(visionText: Text): List<String> {
        data class PositionedLine(val text: String, val box: Rect)

        val positioned = mutableListOf<PositionedLine>()
        val fallbackLines = mutableListOf<String>()

        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val clean = line.text.trim()
                if (clean.isEmpty()) continue
                val box = line.boundingBox
                if (box != null) {
                    positioned.add(PositionedLine(clean, box))
                } else {
                    fallbackLines.add(clean)
                }
            }
        }

        if (positioned.isEmpty()) return fallbackLines

        // Sort top-to-bottom by vertical center
        val sorted = positioned.sortedBy { it.box.centerY() }
        val rows = mutableListOf<MutableList<PositionedLine>>()

        for (item in sorted) {
            val itemCenterY = item.box.centerY()
            val itemHeight = max(item.box.height(), 1)

            val matchingRow = rows.lastOrNull()?.let { lastRow ->
                val rowCenterY = lastRow.map { it.box.centerY() }.average()
                val rowAvgHeight = lastRow.map { max(it.box.height(), 1) }.average()
                val tolerance = max(itemHeight.toDouble(), rowAvgHeight) * 0.6
                if (abs(itemCenterY - rowCenterY) <= tolerance) lastRow else null
            }

            if (matchingRow != null) {
                matchingRow.add(item)
            } else {
                rows.add(mutableListOf(item))
            }
        }

        val merged = rows.map { row ->
            row.sortedBy { it.box.left }.joinToString("   ") { it.text }
        }
        return merged + fallbackLines
    }
}
