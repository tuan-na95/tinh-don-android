package com.tinhdon.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tinhdon.app.logic.CalculatorState
import com.tinhdon.app.logic.NumberFormatters
import com.tinhdon.app.model.OrderEntry
import com.tinhdon.app.ui.theme.AmberAccent
import com.tinhdon.app.ui.theme.CoralDanger
import com.tinhdon.app.ui.theme.KeyOperatorLight
import com.tinhdon.app.ui.theme.TealPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    state: CalculatorState,
    savedOrdersCount: Int,
    snackbarHostState: SnackbarHostState,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onMultiply: () -> Unit,
    onBackspace: () -> Unit,
    onClearInput: () -> Unit,
    onCommitPlus: () -> Unit,
    onSubtract: () -> Unit,
    onRemoveEntry: (String) -> Unit,
    onUpdateEntry: (String, Double, String) -> Unit,
    onUndoLastEntry: () -> Unit,
    onClearOrder: () -> Unit,
    onSaveAndNewOrder: () -> Unit,
    onCopyOrder: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCamera: () -> Unit,
    onPickFromGallery: () -> Unit
) {
    val listState = rememberLazyListState()
    var editingEntry by remember { mutableStateOf<OrderEntry?>(null) }

    LaunchedEffect(state.entries.size) {
        if (state.entries.isNotEmpty()) {
            listState.animateScrollToItem(state.entries.size - 1)
        }
    }

    editingEntry?.let { entry ->
        EditEntryDialog(
            entry = entry,
            onDismiss = { editingEntry = null },
            onSave = { newAmount, newLabel ->
                onUpdateEntry(entry.id, newAmount, newLabel)
                editingEntry = null
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Tính Đơn",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp
                    )
                },
                actions = {
                    if (state.entries.isNotEmpty()) {
                        IconButton(onClick = onCopyOrder) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Sao chép đơn")
                        }
                    }
                    IconButton(onClick = onOpenHistory) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Lịch sử đơn ($savedOrdersCount)"
                        )
                    }
                    TextButton(
                        onClick = onSaveAndNewOrder,
                        enabled = state.entries.isNotEmpty() || state.inputBuffer.isNotEmpty(),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = Color.White,
                            disabledContentColor = Color.White.copy(alpha = 0.45f)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Lưu đơn", fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TealPrimary,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding()
        ) {
            // 1. Grand Total Banner
            TotalSummaryBanner(state = state)

            // 2. Scrollable Order Tape
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (state.entries.isEmpty()) {
                    EmptyOrderHint(
                        onOpenCamera = onOpenCamera,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            itemsIndexed(state.entries, key = { _, e -> e.id }) { idx, entry ->
                                OrderEntryRow(
                                    index = idx + 1,
                                    entry = entry,
                                    onEdit = { editingEntry = entry },
                                    onRemove = { onRemoveEntry(entry.id) }
                                )
                            }
                        }

                        // Compact tape utility strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onUndoLastEntry,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Hoàn tác", fontSize = 13.sp)
                            }

                            TextButton(
                                onClick = onClearOrder,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    tint = CoralDanger,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Xóa hết", color = CoralDanger, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // 3. Active Input Display + Camera / Gallery Quick Actions
            InputAndCameraBar(
                state = state,
                onOpenCamera = onOpenCamera,
                onPickFromGallery = onPickFromGallery
            )

            // 4. Big Ergonomic Order Keypad
            OrderKeypad(
                onDigit = onDigit,
                onDecimal = onDecimal,
                onMultiply = onMultiply,
                onBackspace = onBackspace,
                onClearInput = onClearInput,
                onCommitPlus = onCommitPlus,
                onSubtract = onSubtract
            )
        }
    }
}

@Composable
private fun TotalSummaryBanner(state: CalculatorState) {
    Surface(
        color = TealPrimary,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "TỔNG ĐƠN",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${state.entries.size} mục",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                val showPreview = state.inputBuffer.isNotEmpty() && state.pendingValue != null
                if (showPreview) {
                    Text(
                        text = "Tạm tính: ${NumberFormatters.formatAmount(state.liveTotal, includeUnit = true)}",
                        color = Color(0xFFFDE68A),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            val totalText = NumberFormatters.formatAmount(state.committedTotal, includeUnit = true)
            val fontSize = when {
                totalText.length > 15 -> 26.sp
                totalText.length > 12 -> 32.sp
                else -> 38.sp
            }

            Text(
                text = totalText,
                color = Color.White,
                fontSize = fontSize,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun EmptyOrderHint(
    onOpenCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Bấm số tiền rồi ấn + để cộng dồn đơn hàng",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Hoặc bấm \"Chụp tính\" để quét hóa đơn / ghi chú giá",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onOpenCamera) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Mở camera chụp ngay", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun OrderEntryRow(
    index: Int,
    entry: OrderEntry,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#$index",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(28.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                val titleText = when {
                    entry.label.isNotBlank() -> entry.label
                    entry.expression.contains('×') -> entry.expression
                    entry.amount < 0 -> "Giảm trừ"
                    else -> "Khoản #$index"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (entry.fromCamera) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "Từ ảnh",
                            tint = AmberAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (entry.label.isNotBlank() && entry.expression.contains('×')) {
                    Text(
                        text = entry.expression,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "${if (entry.amount >= 0) "+" else ""}${NumberFormatters.formatSignedAmount(entry.amount)} đ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (entry.amount < 0) CoralDanger else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 6.dp)
            )

            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Xóa khoản này",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun InputAndCameraBar(
    state: CalculatorState,
    onOpenCamera: () -> Unit,
    onPickFromGallery: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Prominent Camera Scan button
            Button(
                onClick = onOpenCamera,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberAccent,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "Chụp ảnh tính tiền",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Chụp tính",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            // Quick Gallery Pick button
            FilledTonalIconButton(
                onClick = onPickFromGallery,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = "Chọn ảnh từ thư viện",
                    modifier = Modifier.size(20.dp)
                )
            }

            // Live Input Display
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                val inputColor = when {
                    state.isNegative -> CoralDanger
                    state.inputBuffer.isEmpty() -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    else -> MaterialTheme.colorScheme.onSurface
                }

                Text(
                    text = state.displayInput,
                    fontSize = if (state.displayInput.length > 13) 20.sp else 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = inputColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End
                )

                if (state.inputBuffer.contains('×') && state.pendingValue != null) {
                    Text(
                        text = "= ${NumberFormatters.formatSignedAmount(state.pendingValue!!)} đ",
                        style = MaterialTheme.typography.labelMedium,
                        color = TealPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun OrderKeypad(
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onMultiply: () -> Unit,
    onBackspace: () -> Unit,
    onClearInput: () -> Unit,
    onCommitPlus: () -> Unit,
    onSubtract: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    fun tap(action: () -> Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        action()
    }

    val keySpacing = 8.dp
    val rowHeight = 56.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(keySpacing)
    ) {
        // Row 1: C, Backspace, ×, -
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight),
            horizontalArrangement = Arrangement.spacedBy(keySpacing)
        ) {
            KeypadButton(
                label = "C",
                containerColor = Color(0xFFFEE2E2),
                contentColor = CoralDanger,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { tap(onClearInput) }
            )
            KeypadIconButton(
                icon = Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = "Xóa 1 ký tự",
                containerColor = KeyOperatorLight,
                contentColor = Color(0xFF334155),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { tap(onBackspace) }
            )
            KeypadButton(
                label = "×",
                fontSize = 26.sp,
                containerColor = KeyOperatorLight,
                contentColor = Color(0xFF0F172A),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { tap(onMultiply) }
            )
            KeypadButton(
                label = "−",
                fontSize = 28.sp,
                containerColor = KeyOperatorLight,
                contentColor = CoralDanger,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { tap(onSubtract) }
            )
        }

        // Rows 2-5 split into Left (3 columns x 4 rows) + Right (1 column with tall + and tall =)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight * 4 + keySpacing * 3),
            horizontalArrangement = Arrangement.spacedBy(keySpacing)
        ) {
            // Left 3 columns: digits 7-9, 4-6, 1-3, 000/0/,
            Column(
                modifier = Modifier
                    .weight(3f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(keySpacing)
            ) {
                DigitRow(listOf("7", "8", "9"), Modifier.weight(1f)) { d -> tap { onDigit(d) } }
                DigitRow(listOf("4", "5", "6"), Modifier.weight(1f)) { d -> tap { onDigit(d) } }
                DigitRow(listOf("1", "2", "3"), Modifier.weight(1f)) { d -> tap { onDigit(d) } }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(keySpacing)
                ) {
                    KeypadButton(
                        label = "000",
                        fontSize = 20.sp,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { tap { onDigit("000") } }
                    )
                    KeypadButton(
                        label = "0",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { tap { onDigit("0") } }
                    )
                    KeypadButton(
                        label = ",",
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { tap(onDecimal) }
                    )
                }
            }

            // Right column: Big '+' (Add to order) and '=' (Commit)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(keySpacing)
            ) {
                KeypadButton(
                    label = "+",
                    subtitle = "Cộng",
                    fontSize = 32.sp,
                    containerColor = TealPrimary,
                    contentColor = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.3f),
                    onClick = { tap(onCommitPlus) }
                )
                KeypadButton(
                    label = "=",
                    subtitle = "Xong",
                    fontSize = 30.sp,
                    containerColor = Color(0xFF0F172A),
                    contentColor = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    onClick = { tap(onCommitPlus) }
                )
            }
        }
    }
}

@Composable
private fun DigitRow(
    digits: List<String>,
    modifier: Modifier = Modifier,
    onDigit: (String) -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (d in digits) {
            KeypadButton(
                label = d,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                onClick = { onDigit(d) }
            )
        }
    }
}

@Composable
private fun KeypadButton(
    label: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    fontSize: TextUnit = 24.sp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = contentColor.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun KeypadIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        shadowElevation = 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun EditEntryDialog(
    entry: OrderEntry,
    onDismiss: () -> Unit,
    onSave: (Double, String) -> Unit
) {
    val initialAmt = if (entry.amount % 1.0 == 0.0) {
        entry.amount.toLong().toString()
    } else {
        entry.amount.toString()
    }
    var amountText by remember { mutableStateOf(initialAmt) }
    var labelText by remember { mutableStateOf(entry.label) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sửa khoản tiền") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '-' || c == '.' || c == ',' } },
                    label = { Text("Số tiền (đ)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = labelText,
                    onValueChange = { labelText = it },
                    label = { Text("Ghi chú (tùy chọn)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = amountText.replace(".", "").replace(",", ".").toDoubleOrNull()
                    if (parsed != null && parsed != 0.0) {
                        onSave(parsed, labelText)
                    }
                }
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}
