package com.d2cfood.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
        // Store header banner card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = D2CColors.SurfaceVariant),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(D2CColors.Surface),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Quay lại",
                        tint = D2CColors.OnSurface,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = store.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        StoreStatusPill(store.status)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = D2CColors.Primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = store.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = D2CColors.OnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (categories.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedCategoryId == null,
                    onClick = { selectedCategoryId = null },
                    label = { Text("Tất cả") },
                    leadingIcon = if (selectedCategoryId == null) {
                        { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                    } else null,
                )
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name) },
                        leadingIcon = if (selectedCategoryId == cat.id) {
                            { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp)) }
                        } else null,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        if (filteredMenu.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.RestaurantMenu,
                        contentDescription = null,
                        tint = D2CColors.OnSurfaceVariant,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Chưa có món trong nhóm này.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = D2CColors.OnSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(filteredMenu, key = { it.id }) { item ->
                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (item.available) 1f else 0.6f)
                            .clickable(enabled = item.available) { onSelectItem(item) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = D2CColors.Surface),
                        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(D2CColors.PrimaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fastfood,
                                    contentDescription = null,
                                    tint = D2CColors.Primary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = D2CColors.OnSurface,
                                )
                                if (item.description.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = D2CColors.OnSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = formatVnd(item.basePrice),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = D2CColors.Primary,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            if (item.available) {
                                FilledTonalButton(
                                    onClick = { onSelectItem(item) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = D2CColors.Primary,
                                        contentColor = D2CColors.OnPrimary,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Chọn", fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                StatusPill(
                                    text = "Hết món",
                                    bgColor = D2CColors.ErrorContainer,
                                    textColor = D2CColors.OnErrorContainer,
                                )
                            }
                        }
                    }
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
        shape = RoundedCornerShape(20.dp),
        containerColor = D2CColors.Surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(D2CColors.PrimaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Fastfood, null, tint = D2CColors.Primary)
                }
                Column {
                    Text(item.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Giá gốc: ${formatVnd(item.basePrice)}", style = MaterialTheme.typography.bodySmall, color = D2CColors.Primary)
                }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                groups.forEach { g ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = D2CColors.SurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(g.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(
                                    text = if (g.type == MenuItemType.SINGLE_REQUIRED) "Bắt buộc (chọn 1)" else "Tối đa ${g.maxSelect}",
                                    bgColor = if (g.type == MenuItemType.SINGLE_REQUIRED) D2CColors.PrimaryContainer else D2CColors.Surface,
                                    textColor = if (g.type == MenuItemType.SINGLE_REQUIRED) D2CColors.OnPrimaryContainer else D2CColors.OnSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            g.options.filter { it.available }.forEach { opt ->
                                val checked = (selections[g.id] ?: emptySet()).contains(opt)
                                val priceSuffix = when {
                                    opt.extraPrice > 0 -> " (+${formatVnd(opt.extraPrice)})"
                                    opt.extraPrice < 0 -> " (${formatVnd(opt.extraPrice)})"
                                    else -> ""
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (g.type == MenuItemType.SINGLE_REQUIRED) {
                                                selections[g.id] = setOf(opt)
                                            } else {
                                                val cur = selections[g.id] ?: emptySet()
                                                selections[g.id] = if (checked) cur - opt else if (cur.size < g.maxSelect) cur + opt else cur
                                            }
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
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
                                    Text("${opt.name}$priceSuffix", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Số lượng", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(D2CColors.SurfaceVariant)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        IconButton(onClick = { if (qty > 1) qty-- }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Remove, "Giảm", tint = D2CColors.Primary)
                        }
                        Text(
                            "  $qty  ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(onClick = { qty++ }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Add, "Tăng", tint = D2CColors.Primary)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú (VD: không hành, không cay)") },
                    shape = RoundedCornerShape(12.dp),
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
                shape = RoundedCornerShape(12.dp),
                onClick = { onAdd(selectedOpts, qty, note.trim()) },
            ) {
                Text("Thêm (${formatVnd(lineTotal)})", fontWeight = FontWeight.Bold)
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
        shape = RoundedCornerShape(20.dp),
        containerColor = D2CColors.Surface,
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.ShoppingBag, null, tint = D2CColors.Primary)
                    Text("Giỏ hàng (${items.size} dòng)", fontWeight = FontWeight.Bold)
                }
                if (items.isNotEmpty()) {
                    TextButton(onClick = onClear) {
                        Text("Xoá hết", color = D2CColors.Error)
                    }
                }
            }
        },
        text = {
            if (items.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.ShoppingCart, null, tint = D2CColors.OnSurfaceVariant, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Giỏ hàng đang trống.", color = D2CColors.OnSurfaceVariant)
                    }
                }
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    items.forEach { c ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = D2CColors.SurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(c.itemName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (c.selectedOptions.isNotEmpty()) {
                                        Text(
                                            c.selectedOptions.joinToString { it.name },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = D2CColors.OnSurfaceVariant,
                                        )
                                    }
                                    if (c.note.isNotBlank()) {
                                        Text(
                                            "Ghi chú: ${c.note}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = D2CColors.Primary,
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(formatVnd(c.linePrice), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = D2CColors.Primary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onUpdateQty(c.id, c.quantity - 1) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.Remove, "Giảm", Modifier.size(16.dp))
                                    }
                                    Text("${c.quantity}", fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { onUpdateQty(c.id, c.quantity + 1) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.Add, "Tăng", Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { onRemove(c.id) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, "Xoá", tint = D2CColors.Error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    SectionHeader("Mã giảm giá", Icons.Rounded.ConfirmationNumber)
                    if (vouchers.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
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
                                    leadingIcon = { Icon(Icons.Rounded.LocalOffer, null, Modifier.size(15.dp), tint = D2CColors.Primary) },
                                    label = {
                                        val desc = if (v.type == VoucherType.PERCENT) "-${v.value}%" else "-${formatVnd(v.value)}"
                                        Text("${v.code} ($desc)")
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = voucherCodeInput,
                            onValueChange = { voucherCodeInput = it },
                            label = { Text("Nhập mã voucher") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(6.dp))
                        Button(onClick = { applyCode(voucherCodeInput) }, shape = RoundedCornerShape(12.dp)) {
                            Text("Áp dụng")
                        }
                    }

                    val statusError = lookupError ?: (voucherResult as? VoucherValidationResult.Invalid)?.reason
                    if (statusError != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(statusError, color = D2CColors.Error, style = MaterialTheme.typography.bodySmall)
                    } else if (voucherResult is VoucherValidationResult.Valid) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "✓ Đã áp dụng ${voucherResult.voucher.code}: -${formatVnd(voucherResult.discountAmount)}",
                            color = D2CColors.Secondary,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = D2CColors.PrimaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Tạm tính")
                                Text(formatVnd(quote.subtotal), fontWeight = FontWeight.Medium)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Giảm giá")
                                Text("-${formatVnd(quote.discountAmount)}", color = D2CColors.Secondary, fontWeight = FontWeight.Medium)
                            }
                            Text(
                                "Phí giao hàng sẽ được tính ở bước Checkout",
                                style = MaterialTheme.typography.bodySmall,
                                color = D2CColors.OnSurfaceVariant,
                            )
                            HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Tạm tính sau giảm", fontWeight = FontWeight.Bold)
                                Text(formatVnd(quote.total), fontWeight = FontWeight.Bold, color = D2CColors.Primary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (items.isNotEmpty()) {
                Button(
                    shape = RoundedCornerShape(12.dp),
                    onClick = { onCheckout(if (voucherResult is VoucherValidationResult.Valid) appliedVoucher else null, discount) },
                ) {
                    Text("Đặt hàng", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
    )
}
