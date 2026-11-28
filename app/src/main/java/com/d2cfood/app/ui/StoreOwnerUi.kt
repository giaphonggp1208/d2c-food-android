package com.d2cfood.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    val activeCount = orders.count { it.orderStatus == OrderStatus.PENDING_STORE || it.orderStatus == OrderStatus.PREPARING }
    val tabs = listOf(
        "Đơn & Bếp ($activeCount)" to Icons.Rounded.ReceiptLong,
        "Vận hành" to Icons.Rounded.Storefront,
        "Menu & Voucher" to Icons.Rounded.RestaurantMenu,
    )

    Column(Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = tab,
            containerColor = D2CColors.SurfaceVariant,
            contentColor = D2CColors.Primary,
            modifier = Modifier.clip(RoundedCornerShape(14.dp)),
        ) {
            tabs.forEachIndexed { idx, (title, icon) ->
                Tab(
                    selected = tab == idx,
                    onClick = { tab = idx },
                    text = { Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) },
                    icon = { Icon(icon, null, Modifier.size(18.dp)) },
                )
            }
        }
        Spacer(Modifier.height(10.dp))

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

    val totalRevenue = orders.filter { it.orderStatus == OrderStatus.COMPLETED }.sumOf { it.total }
    val completedCount = orders.count { it.orderStatus == OrderStatus.COMPLETED }
    val rejectedCount = orders.count { it.orderStatus == OrderStatus.REJECTED }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("Đơn", orders.size.toString(), Modifier.weight(1f))
            StatCard("Hoàn thành", completedCount.toString(), Modifier.weight(1f))
            StatCard("Doanh thu", formatVnd(totalRevenue), Modifier.weight(1f))
            StatCard("Từ chối", rejectedCount.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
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
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.ReceiptLong, null, tint = D2CColors.OnSurfaceVariant, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Chưa có đơn hàng nào.", style = MaterialTheme.typography.bodyMedium, color = D2CColors.OnSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(filtered, key = { it.id }) { order ->
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = D2CColors.Surface),
                        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Đơn #${order.id.take(8)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OrderStatusPill(order.orderStatus)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Thanh toán: ${order.paymentMethod.name} (${order.paymentStatus.name}) • Tổng: ${formatVnd(order.total)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = D2CColors.Primary,
                            )
                            Text("Giao tới: ${order.customerAddress}", style = MaterialTheme.typography.bodySmall, color = D2CColors.OnSurfaceVariant)
                            if (order.deliveryNote.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(D2CColors.ErrorContainer, RoundedCornerShape(8.dp))
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        "LƯU Ý GIAO HÀNG: ${order.deliveryNote}",
                                        color = D2CColors.OnErrorContainer,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                            if (order.rejectReason.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Lý do từ chối: ${order.rejectReason}", color = D2CColors.Error, style = MaterialTheme.typography.bodySmall)
                            }
                            Spacer(Modifier.height(10.dp))

                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(onClick = { kitchenOrder = order }, shape = RoundedCornerShape(10.dp)) {
                                    Icon(Icons.Rounded.Kitchen, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Xem Bếp")
                                }
                                when (order.orderStatus) {
                                    OrderStatus.PENDING_STORE -> {
                                        Button(
                                            onClick = { scope.launch { orderRepository.acceptOrder(order.id) } },
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Text("Nhận đơn")
                                        }
                                        OutlinedButton(
                                            onClick = { rejectTarget = order },
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Text("Từ chối", color = D2CColors.Error)
                                        }
                                    }
                                    OrderStatus.PREPARING -> {
                                        Button(
                                            onClick = { scope.launch { orderRepository.markOrderReady(order.id) } },
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Text("Xong (READY)")
                                        }
                                        OutlinedButton(
                                            onClick = { rejectTarget = order },
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Text("Hết món", color = D2CColors.Error)
                                        }
                                    }
                                    OrderStatus.READY -> {
                                        if (order.shippingStatus in setOf(ShippingStatus.NOT_REQUESTED, ShippingStatus.FAILED)) {
                                            Button(
                                                onClick = {
                                                    scope.launch { shippingProvider.callShipperAndSimulate(order.id, autoAdvance = true) }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                            ) {
                                                Icon(Icons.Rounded.LocalShipping, null, Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Gọi Shipper")
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { trackingOrder = order },
                                                shape = RoundedCornerShape(10.dp),
                                            ) {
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
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Vận chuyển: ${ShippingLifecycle.label(order.shippingStatus)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = D2CColors.Primary,
                                    fontWeight = FontWeight.Medium,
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
            shape = RoundedCornerShape(20.dp),
            containerColor = D2CColors.Surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Kitchen, null, tint = D2CColors.Primary)
                    Text("Phiếu Bếp #${order.id.take(8)}", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (order.deliveryNote.isNotBlank()) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(D2CColors.ErrorContainer, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                "GHI CHÚ CHUNG: ${order.deliveryNote}",
                                color = D2CColors.OnErrorContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    lines.forEach { line ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = D2CColors.SurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text("${line.quantity}x ${line.itemName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (line.selectedOptions.isNotEmpty()) {
                                    Text(
                                        "Tuỳ chọn: ${line.selectedOptions.joinToString { it.name }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = D2CColors.OnSurfaceVariant,
                                    )
                                }
                                if (line.note.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .background(D2CColors.ErrorContainer, RoundedCornerShape(6.dp))
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            "YÊU CẦU ĐẶC BIỆT: ${line.note}",
                                            color = D2CColors.OnErrorContainer,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (order.orderStatus == OrderStatus.PREPARING) {
                    Button(
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            scope.launch { orderRepository.markOrderReady(order.id) }
                            kitchenOrder = null
                        },
                    ) { Text("Đánh dấu READY") }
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
            shape = RoundedCornerShape(20.dp),
            containerColor = D2CColors.Surface,
            title = { Text("Từ chối đơn #${order.id.take(8)}", fontWeight = FontWeight.Bold) },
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
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = rejectReason.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = D2CColors.Error),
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

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = D2CColors.Surface),
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SectionHeader("Trạng thái hoạt động", Icons.Rounded.Storefront)
                    StoreStatusPill(status)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = status == "OPEN", onClick = { status = "OPEN"; busyUntil = 0L }, label = { Text("Mở cửa") })
                    FilterChip(selected = status == "BUSY", onClick = { status = "BUSY" }, label = { Text("Quán bận") })
                    FilterChip(selected = status == "CLOSED", onClick = { status = "CLOSED"; busyUntil = 0L }, label = { Text("Đóng cửa") })
                }

                if (status == "BUSY") {
                    Spacer(Modifier.height(8.dp))
                    Text("Chọn thời gian tạm ngưng nhận đơn:", style = MaterialTheme.typography.bodySmall, color = D2CColors.OnSurfaceVariant)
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
                        Text("Tạm bận trong ~$minsLeft phút", style = MaterialTheme.typography.bodySmall, color = D2CColors.Primary)
                    }
                }
            }
        }

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = D2CColors.Surface),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Lịch mở cửa", Icons.Rounded.Schedule)
                OutlinedTextField(
                    value = weeklySchedule,
                    onValueChange = { weeklySchedule = it },
                    label = { Text("Lịch hoạt động thường ngày") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = customSchedules,
                    onValueChange = { customSchedules = it },
                    label = { Text("Lịch mở/đóng cửa tuỳ chỉnh (VD: Nghỉ lễ 30/4)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    shape = RoundedCornerShape(12.dp),
                    onClick = {
                        scope.launch {
                            storeRepository.updateStoreOperation(store.id, status, busyUntil, weeklySchedule, customSchedules)
                            savedNotice = "✓ Đã lưu trạng thái & lịch hoạt động"
                        }
                    },
                ) {
                    Text("Lưu cài đặt quán", fontWeight = FontWeight.Bold)
                }
                savedNotice?.let {
                    Text(it, color = D2CColors.Secondary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                }
            }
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

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = D2CColors.Surface),
        ) {
            Column(Modifier.padding(14.dp)) {
                SectionHeader("Nhóm món (${categories.size})", Icons.Rounded.Category)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newCatName,
                        onValueChange = { newCatName = it },
                        label = { Text("Tên nhóm mới") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = newCatName.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            scope.launch {
                                storeRepository.addCategory(store.id, Category("", store.id, newCatName.trim(), categories.size + 1))
                                newCatName = ""
                            }
                        },
                    ) { Text("Thêm") }
                }
            }
        }

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = D2CColors.Surface),
        ) {
            Column(Modifier.padding(14.dp)) {
                SectionHeader("Thực đơn (${menu.size})", Icons.Rounded.RestaurantMenu)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newItemName,
                        onValueChange = { newItemName = it },
                        label = { Text("Tên món") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    OutlinedTextField(
                        value = newItemPrice,
                        onValueChange = { newItemPrice = it },
                        label = { Text("Giá") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.width(96.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Button(
                        enabled = newItemName.isNotBlank() && (newItemPrice.toLongOrNull() ?: 0) > 0,
                        shape = RoundedCornerShape(12.dp),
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
                Spacer(Modifier.height(8.dp))
                menu.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.SemiBold)
                            Text(formatVnd(item.basePrice), style = MaterialTheme.typography.bodySmall, color = D2CColors.Primary)
                        }
                        Switch(
                            checked = item.available,
                            onCheckedChange = { checked ->
                                scope.launch { storeRepository.saveMenuItem(store.id, item.copy(available = checked)) }
                            },
                        )
                    }
                    HorizontalDivider(color = D2CColors.Outline.copy(alpha = 0.5f))
                }
            }
        }

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = D2CColors.Surface),
        ) {
            Column(Modifier.padding(14.dp)) {
                SectionHeader("Mã khuyến mãi (${vouchers.size})", Icons.Rounded.ConfirmationNumber)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = newVoucherType == VoucherType.FIXED, onClick = { newVoucherType = VoucherType.FIXED }, label = { Text("Giảm tiền (đ)") })
                    FilterChip(selected = newVoucherType == VoucherType.PERCENT, onClick = { newVoucherType = VoucherType.PERCENT }, label = { Text("Giảm %") })
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newVoucherCode,
                        onValueChange = { newVoucherCode = it },
                        label = { Text("Mã") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(4.dp))
                    OutlinedTextField(
                        value = newVoucherValue,
                        onValueChange = { newVoucherValue = it },
                        label = { Text("Giá trị") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.width(88.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    OutlinedTextField(
                        value = newVoucherMin,
                        onValueChange = { newVoucherMin = it },
                        label = { Text("Đơn min") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.width(92.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = newVoucherCode.isNotBlank() && (newVoucherValue.toLongOrNull() ?: 0) > 0,
                    shape = RoundedCornerShape(12.dp),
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
                Spacer(Modifier.height(8.dp))

                vouchers.forEach { v ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val desc = if (v.type == VoucherType.PERCENT) "${v.value}%" else formatVnd(v.value)
                        Column(Modifier.weight(1f)) {
                            Text(v.code, fontWeight = FontWeight.Bold, color = D2CColors.Primary)
                            Text("Giảm $desc • Đơn min ${formatVnd(v.minOrderAmount)} • ${v.usedCount}/${v.maxUses}", style = MaterialTheme.typography.bodySmall, color = D2CColors.OnSurfaceVariant)
                        }
                        Switch(
                            checked = v.active,
                            onCheckedChange = { checked ->
                                scope.launch { storeRepository.saveVoucher(store.id, v.copy(active = checked)) }
                            },
                        )
                    }
                    HorizontalDivider(color = D2CColors.Outline.copy(alpha = 0.5f))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}


@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = D2CColors.Surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = D2CColors.OnSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = D2CColors.OnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
