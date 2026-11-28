package com.d2cfood.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.d2cfood.app.data.MapRepository
import com.d2cfood.app.data.MockShippingProvider
import com.d2cfood.app.data.OrderRepository
import com.d2cfood.app.data.StoreRepository
import com.d2cfood.app.domain.*
import kotlinx.coroutines.launch

@Composable
fun StoreOwnerDashboard(
    store: Store,
    categories: List<Category>,
    menu: List<MenuItem>,
    vouchers: List<Voucher>,
    orders: List<Order>,
    orderRepository: OrderRepository,
    storeRepository: StoreRepository,
    shippingProvider: MockShippingProvider,
    mapRepository: MapRepository,
) {
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("Đơn & Bếp (${orders.count { it.orderStatus == OrderStatus.PENDING_STORE || it.orderStatus == OrderStatus.PREPARING }})", "Vận hành", "Menu & Voucher")

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            tabs.forEachIndexed { idx, title ->
                Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(title) })
            }
        }
        Spacer(Modifier.height(8.dp))

        when (tab) {
            0 -> StoreOrdersAndKitchenTab(
                store = store,
                orders = orders,
                orderRepository = orderRepository,
                shippingProvider = shippingProvider,
                mapRepository = mapRepository,
            )
            1 -> StoreOperationTab(store = store, storeRepository = storeRepository)
            2 -> StoreMenuAndVoucherTab(
                store = store,
                categories = categories,
                menu = menu,
                vouchers = vouchers,
                storeRepository = storeRepository,
            )
        }
    }
}

@Composable
private fun StoreOrdersAndKitchenTab(
    store: Store,
    orders: List<Order>,
    orderRepository: OrderRepository,
    shippingProvider: MockShippingProvider,
    mapRepository: MapRepository,
) {
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf<OrderStatus?>(null) }
    var rejectTarget by remember { mutableStateOf<Order?>(null) }
    var rejectReason by remember { mutableStateOf("Hết nguyên liệu") }
    var kitchenOrder by remember { mutableStateOf<Order?>(null) }
    var trackingOrder by remember { mutableStateOf<Order?>(null) }

    val filtered = remember(orders, filter) {
        if (filter == null) orders else orders.filter { it.orderStatus == filter }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("Tất cả (${orders.size})") })
            OrderStatus.entries.forEach { st ->
                FilterChip(
                    selected = filter == st,
                    onClick = { filter = st },
                    label = { Text("${st.name} (${orders.count { it.orderStatus == st }})") },
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Text("Chưa có đơn hàng nào.", style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.id }) { order ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Đơn #${order.id.take(8)}", style = MaterialTheme.typography.titleMedium)
                                Text(order.orderStatus.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Text("Thanh toán: ${order.paymentMethod.name} (${order.paymentStatus.name}) • Tổng: ${order.total}đ")
                            Text("Giao tới: ${order.customerAddress}", style = MaterialTheme.typography.bodySmall)
                            if (order.deliveryNote.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "LƯU Ý GIAO HÀNG: ${order.deliveryNote}",
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            if (order.rejectReason.isNotBlank()) {
                                Text("Lý do từ chối: ${order.rejectReason}", color = MaterialTheme.colorScheme.error)
                            }
                            Spacer(Modifier.height(8.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { kitchenOrder = order }) {
                                    Text("Xem Bếp")
                                }
                                when (order.orderStatus) {
                                    OrderStatus.PENDING_STORE -> {
                                        Button(onClick = { scope.launch { orderRepository.acceptOrder(order.id) } }) {
                                            Text("Nhận đơn")
                                        }
                                        OutlinedButton(onClick = { rejectTarget = order }) {
                                            Text("Từ chối")
                                        }
                                    }
                                    OrderStatus.PREPARING -> {
                                        Button(onClick = { scope.launch { orderRepository.markOrderReady(order.id) } }) {
                                            Text("Xong (READY)")
                                        }
                                        OutlinedButton(onClick = { rejectTarget = order }) {
                                            Text("Hết món")
                                        }
                                    }
                                    OrderStatus.READY -> {
                                        if (order.shippingStatus in setOf(ShippingStatus.NOT_REQUESTED, ShippingStatus.FAILED)) {
                                            Button(onClick = {
                                                scope.launch { shippingProvider.callShipperAndSimulate(order.id, autoAdvance = true) }
                                            }) {
                                                Text("Gọi Shipper")
                                            }
                                        } else {
                                            OutlinedButton(onClick = { trackingOrder = order }) {
                                                Text("Theo dõi giao")
                                            }
                                            if (order.shippingStatus != ShippingStatus.DELIVERED) {
                                                TextButton(onClick = {
                                                    scope.launch { shippingProvider.advanceOneStep(order) }
                                                }) {
                                                    Text("Bước tiếp")
                                                }
                                            }
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                            if (order.orderStatus == OrderStatus.READY) {
                                Text(
                                    "Vận chuyển: ${ShippingLifecycle.label(order.shippingStatus)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    trackingOrder?.let { order ->
        val latest = orders.firstOrNull { it.id == order.id } ?: order
        OrderTrackingDialog(
            order = latest,
            store = store,
            mapRepository = mapRepository,
            onDismiss = { trackingOrder = null },
        )
    }

    kitchenOrder?.let { order ->
        val lines = orderRepository.orderLines(order.id).collectAsState(emptyList()).value
        AlertDialog(
            onDismissRequest = { kitchenOrder = null },
            title = { Text("Phiếu Bếp #${order.id.take(8)}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (order.deliveryNote.isNotBlank()) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(8.dp))
                                .padding(8.dp)
                        ) {
                            Text(
                                "GHI CHÚ CHUNG: ${order.deliveryNote}",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    lines.forEach { line ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text("${line.quantity}x ${line.itemName}", style = MaterialTheme.typography.titleSmall)
                            if (line.selectedOptions.isNotEmpty()) {
                                Text(
                                    "Tuỳ chọn: ${line.selectedOptions.joinToString { it.name }}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            if (line.note.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(6.dp))
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        "YÊU CẦU ĐẶC BIỆT: ${line.note}",
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {
                if (order.orderStatus == OrderStatus.PREPARING) {
                    Button(onClick = {
                        scope.launch { orderRepository.markOrderReady(order.id) }
                        kitchenOrder = null
                    }) { Text("Đánh dấu READY") }
                }
            },
            dismissButton = {
                TextButton(onClick = { kitchenOrder = null }) { Text("Đóng") }
            },
        )
    }

    rejectTarget?.let { order ->
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Từ chối đơn #${order.id.take(8)}") },
            text = {
                Column {
                    if (order.paymentMethod == PaymentMethod.PREPAID_MOCK && order.paymentStatus == PaymentStatus.PAID) {
                        Text("Đơn đã thanh toán trước — hệ thống sẽ tự động hoàn tiền (REFUNDED).", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                    }
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        label = { Text("Lý do từ chối") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = rejectReason.isNotBlank(),
                    onClick = {
                        scope.launch { orderRepository.rejectOrder(order.id, rejectReason.trim()) }
                        rejectTarget = null
                    },
                ) { Text("Xác nhận từ chối") }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) { Text("Huỷ") }
            },
        )
    }
}

@Composable
private fun StoreOperationTab(
    store: Store,
    storeRepository: StoreRepository,
) {
    val scope = rememberCoroutineScope()
    var status by remember(store.id, store.status) { mutableStateOf(store.status) }
    var busyUntil by remember(store.id, store.busyUntil) { mutableStateOf(store.busyUntil) }
    var weeklySchedule by remember(store.id, store.weeklySchedule) { mutableStateOf(store.weeklySchedule) }
    var customSchedules by remember(store.id, store.customSchedules) { mutableStateOf(store.customSchedules) }
    var savedNotice by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("Trạng thái hoạt động: $status", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = status == "OPEN", onClick = { status = "OPEN"; busyUntil = 0L }, label = { Text("Mở cửa") })
            FilterChip(selected = status == "BUSY", onClick = { status = "BUSY" }, label = { Text("Quán bận") })
            FilterChip(selected = status == "CLOSED", onClick = { status = "CLOSED"; busyUntil = 0L }, label = { Text("Đóng cửa") })
        }

        if (status == "BUSY") {
            Spacer(Modifier.height(6.dp))
            Text("Chọn thời gian tạm ngưng nhận đơn:", style = MaterialTheme.typography.bodySmall)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val durations = listOf("15 phút" to 15L, "30 phút" to 30L, "1 tiếng" to 60L, "1 ngày" to 1440L)
                durations.forEach { (label, mins) ->
                    AssistChip(
                        onClick = { busyUntil = System.currentTimeMillis() + mins * 60_000L },
                        label = { Text(label) },
                    )
                }
            }
            if (busyUntil > 0L) {
                val minsLeft = ((busyUntil - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1)
                Text("Tạm bận trong ~$minsLeft phút", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = weeklySchedule,
            onValueChange = { weeklySchedule = it },
            label = { Text("Lịch hoạt động thường ngày") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = customSchedules,
            onValueChange = { customSchedules = it },
            label = { Text("Lịch mở/đóng cửa tuỳ chỉnh (VD: Nghỉ lễ 30/4)") },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))

        Button(onClick = {
            scope.launch {
                storeRepository.updateStoreOperation(store.id, status, busyUntil, weeklySchedule, customSchedules)
                savedNotice = "Đã lưu trạng thái & lịch hoạt động"
            }
        }) {
            Text("Lưu cài đặt quán")
        }
        savedNotice?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun StoreMenuAndVoucherTab(
    store: Store,
    categories: List<Category>,
    menu: List<MenuItem>,
    vouchers: List<Voucher>,
    storeRepository: StoreRepository,
) {
    val scope = rememberCoroutineScope()
    var newCatName by remember { mutableStateOf("") }
    var newItemName by remember { mutableStateOf("") }
    var newItemPrice by remember { mutableStateOf("") }
    var newVoucherCode by remember { mutableStateOf("") }
    var newVoucherValue by remember { mutableStateOf("") }
    var newVoucherMin by remember { mutableStateOf("50000") }
    var newVoucherType by remember { mutableStateOf(VoucherType.FIXED) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("Nhóm món (${categories.size})", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newCatName,
                onValueChange = { newCatName = it },
                label = { Text("Tên nhóm mới") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Button(enabled = newCatName.isNotBlank(), onClick = {
                scope.launch {
                    storeRepository.addCategory(store.id, Category("", store.id, newCatName.trim(), categories.size + 1))
                    newCatName = ""
                }
            }) { Text("Thêm") }
        }

        Spacer(Modifier.height(12.dp))
        Text("Thực đơn (${menu.size})", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newItemName,
                onValueChange = { newItemName = it },
                label = { Text("Tên món") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            OutlinedTextField(
                value = newItemPrice,
                onValueChange = { newItemPrice = it },
                label = { Text("Giá") },
                singleLine = true,
                modifier = Modifier.width(100.dp),
            )
            Spacer(Modifier.width(6.dp))
            Button(
                enabled = newItemName.isNotBlank() && (newItemPrice.toLongOrNull() ?: 0) > 0,
                onClick = {
                    val price = newItemPrice.toLongOrNull() ?: 0L
                    scope.launch {
                        storeRepository.saveMenuItem(
                            store.id,
                            MenuItem("", store.id, newItemName.trim(), "", price, available = true, categoryId = categories.firstOrNull()?.id.orEmpty()),
                        )
                        newItemName = ""
                        newItemPrice = ""
                    }
                },
            ) { Text("Thêm") }
        }
        menu.forEach { item ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${item.name} — ${item.basePrice}đ")
                Switch(
                    checked = item.available,
                    onCheckedChange = { checked ->
                        scope.launch { storeRepository.saveMenuItem(store.id, item.copy(available = checked)) }
                    },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Mã khuyến mãi (${vouchers.size})", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = newVoucherType == VoucherType.FIXED, onClick = { newVoucherType = VoucherType.FIXED }, label = { Text("Giảm tiền (đ)") })
            FilterChip(selected = newVoucherType == VoucherType.PERCENT, onClick = { newVoucherType = VoucherType.PERCENT }, label = { Text("Giảm %") })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newVoucherCode,
                onValueChange = { newVoucherCode = it },
                label = { Text("Mã") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(4.dp))
            OutlinedTextField(
                value = newVoucherValue,
                onValueChange = { newVoucherValue = it },
                label = { Text("Giá trị") },
                singleLine = true,
                modifier = Modifier.width(90.dp),
            )
            Spacer(Modifier.width(4.dp))
            OutlinedTextField(
                value = newVoucherMin,
                onValueChange = { newVoucherMin = it },
                label = { Text("Đơn min") },
                singleLine = true,
                modifier = Modifier.width(95.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Button(
            enabled = newVoucherCode.isNotBlank() && (newVoucherValue.toLongOrNull() ?: 0) > 0,
            onClick = {
                scope.launch {
                    storeRepository.saveVoucher(
                        store.id,
                        Voucher(
                            id = "",
                            storeId = store.id,
                            code = newVoucherCode.trim().uppercase(),
                            type = newVoucherType,
                            value = newVoucherValue.toLongOrNull() ?: 0L,
                            minOrderAmount = newVoucherMin.toLongOrNull() ?: 0L,
                            maxUses = 100,
                            active = true,
                        ),
                    )
                    newVoucherCode = ""
                    newVoucherValue = ""
                }
            },
        ) { Text("Tạo Voucher") }

        vouchers.forEach { v ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                val desc = if (v.type == VoucherType.PERCENT) "${v.value}%" else "${v.value}đ"
                Text("${v.code} (-$desc, min ${v.minOrderAmount}đ, ${v.usedCount}/${v.maxUses})")
                Switch(
                    checked = v.active,
                    onCheckedChange = { checked ->
                        scope.launch { storeRepository.saveVoucher(store.id, v.copy(active = checked)) }
                    },
                )
            }
        }
    }
}
