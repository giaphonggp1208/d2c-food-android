package com.d2cfood.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.d2cfood.app.domain.*

@Composable
fun StoreMenuSection(
    store: Store,
    categories: List<Category>,
    menu: List<MenuItem>,
    onBack: () -> Unit,
    onSelectItem: (MenuItem) -> Unit,
) {
    var selectedCategoryId by remember(store.id) { mutableStateOf<String?>(null) }
    val filteredMenu = remember(menu, selectedCategoryId) {
        if (selectedCategoryId == null) menu
        else menu.filter { it.categoryId == selectedCategoryId }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(store.name, style = MaterialTheme.typography.titleLarge)
                Text("${store.address} • ${store.status}", style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onBack) { Text("← Cửa hàng") }
        }

        if (categories.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedCategoryId == null,
                    onClick = { selectedCategoryId = null },
                    label = { Text("Tất cả") },
                )
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name) },
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        if (filteredMenu.isEmpty()) {
            Text("Chưa có món trong nhóm này.", style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyColumn {
                items(filteredMenu, key = { it.id }) { item ->
                    ListItem(
                        headlineContent = { Text(item.name) },
                        supportingContent = { Text(item.description) },
                        trailingContent = {
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${item.basePrice}đ")
                                Spacer(Modifier.height(4.dp))
                                Button(onClick = { onSelectItem(item) }) { Text("Chọn") }
                            }
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun ItemCustomizeDialog(
    item: MenuItem,
    groups: List<OptionGroup>,
    onDismiss: () -> Unit,
    onAdd: (List<Option>, Int, String) -> Unit,
) {
    val selections = remember(item.id) { mutableStateMapOf<String, Set<Option>>() }
    LaunchedEffect(groups) {
        groups.forEach { g ->
            if (!selections.containsKey(g.id)) {
                selections[g.id] = if (g.type == MenuItemType.SINGLE_REQUIRED) {
                    g.options.firstOrNull { it.available }?.let { setOf(it) } ?: emptySet()
                } else {
                    emptySet()
                }
            }
        }
    }
    var qty by remember(item.id) { mutableStateOf(1) }
    var note by remember(item.id) { mutableStateOf("") }

    val selectedOpts = groups.flatMap { g -> (selections[g.id] ?: emptySet()).toList() }
    val unitPrice = item.basePrice + selectedOpts.sumOf { it.extraPrice }
    val lineTotal = unitPrice * qty

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Giá gốc: ${item.basePrice}đ", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))

                groups.forEach { g ->
                    val requiredLabel = if (g.type == MenuItemType.SINGLE_REQUIRED) " *Bắt buộc (chọn 1)" else " (Tối đa ${g.maxSelect})"
                    Text("${g.name}$requiredLabel", style = MaterialTheme.typography.titleSmall)
                    g.options.filter { it.available }.forEach { opt ->
                        val checked = (selections[g.id] ?: emptySet()).contains(opt)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (g.type == MenuItemType.SINGLE_REQUIRED) {
                                RadioButton(
                                    selected = checked,
                                    onClick = { selections[g.id] = setOf(opt) },
                                )
                            } else {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        val cur = selections[g.id] ?: emptySet()
                                        selections[g.id] = if (isChecked) {
                                            if (cur.size < g.maxSelect) cur + opt else cur
                                        } else {
                                            cur - opt
                                        }
                                    },
                                )
                            }
                            val priceSuffix = when {
                                opt.extraPrice > 0 -> " (+${opt.extraPrice}đ)"
                                opt.extraPrice < 0 -> " (${opt.extraPrice}đ)"
                                else -> ""
                            }
                            Text("${opt.name}$priceSuffix")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Số lượng:")
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { if (qty > 1) qty-- }) { Text("-") }
                    Text("  $qty  ", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { qty++ }) { Text("+") }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú (VD: không hành, không cay)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            val allRequired = groups
                .filter { it.type == MenuItemType.SINGLE_REQUIRED }
                .all { (selections[it.id] ?: emptySet()).size >= it.minSelect.coerceAtLeast(1) }
            Button(
                enabled = allRequired,
                onClick = { onAdd(selectedOpts, qty, note.trim()) },
            ) {
                Text("Thêm (${lineTotal}đ)")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } },
    )
}

@Composable
fun CartDialog(
    items: List<CartItem>,
    vouchers: List<Voucher>,
    onDismiss: () -> Unit,
    onUpdateQty: (String, Int) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    onCheckout: (Voucher?, Long) -> Unit,
) {
    var voucherCodeInput by remember { mutableStateOf("") }
    var appliedVoucher by remember { mutableStateOf<Voucher?>(null) }

    val subtotal = items.sumOf { it.linePrice }
    val voucherResult = appliedVoucher?.let { VoucherValidator.validate(it, subtotal) }
    val discount = (voucherResult as? VoucherValidationResult.Valid)?.discountAmount ?: 0L
    val quote = PricingCalculator.calculate(subtotal = subtotal, discount = discount, shipping = 0L)

    var lookupError by remember { mutableStateOf<String?>(null) }

    fun applyCode(code: String) {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) {
            appliedVoucher = null
            lookupError = null
            return
        }
        val found = vouchers.firstOrNull { it.code.equals(trimmed, ignoreCase = true) }
        if (found == null) {
            appliedVoucher = null
            lookupError = "Không tìm thấy mã \"$trimmed\""
        } else {
            appliedVoucher = found
            lookupError = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Giỏ hàng (${items.size} dòng)")
                if (items.isNotEmpty()) {
                    TextButton(onClick = onClear) { Text("Xoá hết") }
                }
            }
        },
        text = {
            if (items.isEmpty()) {
                Text("Giỏ hàng đang trống.")
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    items.forEach { c ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(c.itemName, style = MaterialTheme.typography.titleSmall)
                                if (c.selectedOptions.isNotEmpty()) {
                                    Text(
                                        c.selectedOptions.joinToString { it.name },
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                if (c.note.isNotBlank()) {
                                    Text(
                                        "Ghi chú: ${c.note}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text("${c.linePrice}đ", style = MaterialTheme.typography.bodyMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { onUpdateQty(c.id, c.quantity - 1) }) { Text("-") }
                                Text("${c.quantity}")
                                TextButton(onClick = { onUpdateQty(c.id, c.quantity + 1) }) { Text("+") }
                                TextButton(onClick = { onRemove(c.id) }) { Text("X") }
                            }
                        }
                        HorizontalDivider()
                        Spacer(Modifier.height(6.dp))
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("Mã giảm giá", style = MaterialTheme.typography.titleSmall)
                    if (vouchers.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            vouchers.forEach { v ->
                                AssistChip(
                                    onClick = {
                                        voucherCodeInput = v.code
                                        applyCode(v.code)
                                    },
                                    label = {
                                        val desc = if (v.type == VoucherType.PERCENT) "-${v.value}%" else "-${v.value}đ"
                                        Text("${v.code} ($desc)")
                                    },
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = voucherCodeInput,
                            onValueChange = { voucherCodeInput = it },
                            label = { Text("Nhập mã voucher") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(6.dp))
                        Button(onClick = { applyCode(voucherCodeInput) }) { Text("Áp dụng") }
                    }

                    val statusError = lookupError ?: (voucherResult as? VoucherValidationResult.Invalid)?.reason
                    if (statusError != null) {
                        Text(statusError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    } else if (voucherResult is VoucherValidationResult.Valid) {
                        Text(
                            "Đã áp dụng ${voucherResult.voucher.code}: -${voucherResult.discountAmount}đ",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Tạm tính: ${quote.subtotal}đ")
                    Text("Giảm giá: -${quote.discountAmount}đ")
                    Text("Phí giao hàng: tính ở bước Checkout", style = MaterialTheme.typography.bodySmall)
                    Text("Tạm tính sau giảm: ${quote.total}đ", style = MaterialTheme.typography.titleMedium)
                }
            }
        },
        confirmButton = {
            if (items.isNotEmpty()) {
                Button(onClick = {
                    val validVoucher = (voucherResult as? VoucherValidationResult.Valid)?.voucher
                    onCheckout(validVoucher, discount)
                }) {
                    Text("Đặt hàng")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
    )
}
