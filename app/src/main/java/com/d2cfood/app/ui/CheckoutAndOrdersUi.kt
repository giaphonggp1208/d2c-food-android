package com.d2cfood.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.d2cfood.app.data.MapRepository
import com.d2cfood.app.data.RatingRepository
import com.d2cfood.app.domain.*
import kotlinx.coroutines.launch

private data class DemoPresetLocation(val label: String, val address: String, val point: GeoPoint)

private val demoLocations = listOf(
    DemoPresetLocation("Hồ Gươm", "75 Đinh Tiên Hoàng, Hoàn Kiếm", GeoPoint(21.0289, 105.8525)),
    DemoPresetLocation("Cầu Giấy", "144 Xuân Thủy, Cầu Giấy", GeoPoint(21.0368, 105.7824)),
    DemoPresetLocation("Hà Đông", "10 Trần Phú, Hà Đông", GeoPoint(20.9794, 105.7850)),
)

@Composable
fun CheckoutDialog(
    store: Store,
    items: List<CartItem>,
    appliedVoucher: Voucher?,
    discountAmount: Long,
    onDismiss: () -> Unit,
    onPlaceOrder: (
        address: String,
        location: GeoPoint,
        deliveryNote: String,
        paymentMethod: PaymentMethod,
        shippingQuote: ShippingQuote,
        quote: OrderQuote,
    ) -> Unit,
    busy: Boolean,
    error: String?,
) {
    var address by remember { mutableStateOf(demoLocations.first().address) }
    var customerLocation by remember { mutableStateOf(demoLocations.first().point) }
    var manualKmText by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf("AhaMove (Mock)") }
    var deliveryNote by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.COD) }

    val manualKm = manualKmText.toDoubleOrNull()?.takeIf { it > 0.0 }
    val shippingQuote = remember(store, customerLocation, manualKm, provider) {
        ShippingQuoteService.estimateQuote(
            store = store,
            customerLocation = customerLocation,
            manualDistanceKm = manualKm,
            provider = provider,
        )
    }
    val subtotal = items.sumOf { it.linePrice }
    val orderQuote = PricingCalculator.calculate(subtotal, discountAmount, shippingQuote.fee)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Xác nhận đặt hàng") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Quán: ${store.name}", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))

                Text("Chọn nhanh tọa độ demo:", style = MaterialTheme.typography.bodySmall)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    demoLocations.forEach { preset ->
                        AssistChip(
                            onClick = {
                                address = preset.address
                                customerLocation = preset.point
                                manualKmText = ""
                            },
                            label = { Text(preset.label) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Địa chỉ nhận hàng") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = manualKmText,
                    onValueChange = { manualKmText = it },
                    label = { Text("Nhập km thủ công (tuỳ chọn, để trống = Haversine)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))

                Text("Đối tác vận chuyển:", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("AhaMove (Mock)", "Lalamove (Mock)").forEach { p ->
                        FilterChip(
                            selected = provider == p,
                            onClick = { provider = p },
                            label = { Text(p) },
                        )
                    }
                }
                Text(
                    "Báo giá ${shippingQuote.provider}: ${shippingQuote.distanceKm} km • ~${shippingQuote.etaMinutes} phút • Phí ${shippingQuote.fee}đ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))

                Text("Phương thức thanh toán:", style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = paymentMethod == PaymentMethod.COD,
                        onClick = { paymentMethod = PaymentMethod.COD },
                    )
                    Text("COD (Tiền mặt)")
                    Spacer(Modifier.width(12.dp))
                    RadioButton(
                        selected = paymentMethod == PaymentMethod.PREPAID_MOCK,
                        onClick = { paymentMethod = PaymentMethod.PREPAID_MOCK },
                    )
                    Text("Trả trước (Mock)")
                }
                Spacer(Modifier.height(6.dp))

                OutlinedTextField(
                    value = deliveryNote,
                    onValueChange = { deliveryNote = it },
                    label = { Text("Ghi chú giao hàng") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                Text("Tạm tính (${items.sumOf { it.quantity }} món): ${orderQuote.subtotal}đ")
                if (appliedVoucher != null) {
                    Text("Voucher (${appliedVoucher.code}): -${orderQuote.discountAmount}đ")
                } else {
                    Text("Giảm giá: -${orderQuote.discountAmount}đ")
                }
                Text("Phí giao hàng: ${orderQuote.shippingFee}đ")
                Text("Tổng thanh toán: ${orderQuote.total}đ", style = MaterialTheme.typography.titleMedium)

                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && address.isNotBlank() && items.isNotEmpty(),
                onClick = {
                    onPlaceOrder(address.trim(), customerLocation, deliveryNote.trim(), paymentMethod, shippingQuote, orderQuote)
                },
            ) {
                Text(if (busy) "Đang tạo đơn…" else "Đặt hàng (${orderQuote.total}đ)")
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Quay lại") }
        },
    )
}

@Composable
fun CustomerOrdersDialog(
    orders: List<Order>,
    stores: List<Store>,
    mapRepository: MapRepository,
    ratingRepository: RatingRepository,
    onReorder: (Order) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var trackingOrder by remember { mutableStateOf<Order?>(null) }
    var ratingTarget by remember { mutableStateOf<Order?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đơn hàng của tôi (${orders.size})") },
        text = {
            if (orders.isEmpty()) {
                Text("Bạn chưa có đơn hàng nào.")
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    orders.forEach { order ->
                        val existingRating = ratingRepository.ratingForOrder(order.id).collectAsState(null).value
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Column(Modifier.padding(10.dp)) {
                                Text("Đơn #${order.id.take(8)} • ${order.storeName}", style = MaterialTheme.typography.titleSmall)
                                Text("Trạng thái bếp: ${order.orderStatus.name}")
                                Text("Vận chuyển: ${ShippingLifecycle.label(order.shippingStatus)}")
                                Text("Thanh toán: ${order.paymentMethod.name} (${order.paymentStatus.name})")
                                Text("Địa chỉ: ${order.customerAddress}", style = MaterialTheme.typography.bodySmall)
                                order.driver?.takeIf { it.name.isNotBlank() }?.let { d ->
                                    Text("Tài xế: ${d.name} • ${d.phone} (${d.plateNumber})", style = MaterialTheme.typography.bodySmall)
                                }
                                if (order.rejectReason.isNotBlank()) {
                                    Text("Lý do từ chối: ${order.rejectReason}", color = MaterialTheme.colorScheme.error)
                                }
                                Text("Tổng tiền: ${order.total}đ", style = MaterialTheme.typography.titleSmall)
                                existingRating?.let { r ->
                                    Text("Đánh giá của bạn: ${r.stars}★ ${if (r.comment.isNotBlank()) "— ${r.comment}" else ""}", style = MaterialTheme.typography.bodySmall)
                                }

                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { trackingOrder = order }) {
                                        Text("Theo dõi")
                                    }
                                    if (order.orderStatus == OrderStatus.COMPLETED) {
                                        if (existingRating == null) {
                                            OutlinedButton(onClick = { ratingTarget = order }) {
                                                Text("Đánh giá")
                                            }
                                        }
                                        Button(onClick = { onReorder(order) }) {
                                            Text("Đặt lại")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
    )

    trackingOrder?.let { order ->
        val latest = orders.firstOrNull { it.id == order.id } ?: order
        val store = stores.firstOrNull { it.id == latest.storeId }
        OrderTrackingDialog(
            order = latest,
            store = store,
            mapRepository = mapRepository,
            onDismiss = { trackingOrder = null },
        )
    }

    ratingTarget?.let { order ->
        RatingDialog(
            order = order,
            onDismiss = { ratingTarget = null },
            onSubmit = { stars, comment ->
                scope.launch {
                    ratingRepository.submitRating(
                        Rating(
                            orderId = order.id,
                            userId = order.userId,
                            storeId = order.storeId,
                            stars = stars,
                            comment = comment,
                        )
                    )
                }
                ratingTarget = null
            },
        )
    }
}
