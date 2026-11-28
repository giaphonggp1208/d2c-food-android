package com.d2cfood.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
        shape = RoundedCornerShape(20.dp),
        containerColor = D2CColors.Surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.ReceiptLong, null, tint = D2CColors.Primary)
                Text("Xác nhận đặt hàng", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = D2CColors.SurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Storefront, null, tint = D2CColors.Primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Quán: ${store.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))

                Text("Chọn nhanh tọa độ demo:", style = MaterialTheme.typography.labelMedium, color = D2CColors.OnSurfaceVariant)
                Spacer(Modifier.height(4.dp))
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
                            leadingIcon = { Icon(Icons.Rounded.LocationOn, null, Modifier.size(15.dp), tint = D2CColors.Primary) },
                            label = { Text(preset.label) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Địa chỉ nhận hàng") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = manualKmText,
                    onValueChange = { manualKmText = it },
                    label = { Text("Nhập km thủ công (trống = Haversine)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))

                SectionHeader("Đối tác vận chuyển", Icons.Rounded.LocalShipping)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("AhaMove (Mock)", "Lalamove (Mock)").forEach { p ->
                        FilterChip(
                            selected = provider == p,
                            onClick = { provider = p },
                            label = { Text(p) },
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = D2CColors.BlueBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Báo giá ${shippingQuote.provider}: ${shippingQuote.distanceKm} km • ~${shippingQuote.etaMinutes} phút • Phí ${formatVnd(shippingQuote.fee)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = D2CColors.BlueText,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))

                SectionHeader("Phương thức thanh toán", Icons.Rounded.Payments)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { paymentMethod = PaymentMethod.COD },
                    ) {
                        RadioButton(
                            selected = paymentMethod == PaymentMethod.COD,
                            onClick = { paymentMethod = PaymentMethod.COD },
                        )
                        Text("COD (Tiền mặt)", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.width(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { paymentMethod = PaymentMethod.PREPAID_MOCK },
                    ) {
                        RadioButton(
                            selected = paymentMethod == PaymentMethod.PREPAID_MOCK,
                            onClick = { paymentMethod = PaymentMethod.PREPAID_MOCK },
                        )
                        Text("Trả trước (Mock)", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(6.dp))

                OutlinedTextField(
                    value = deliveryNote,
                    onValueChange = { deliveryNote = it },
                    label = { Text("Ghi chú giao hàng") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = D2CColors.PrimaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tạm tính (${items.sumOf { it.quantity }} món)")
                            Text(formatVnd(orderQuote.subtotal))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (appliedVoucher != null) "Voucher (${appliedVoucher.code})" else "Giảm giá")
                            Text("-${formatVnd(orderQuote.discountAmount)}", color = D2CColors.Secondary)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Phí giao hàng")
                            Text(formatVnd(orderQuote.shippingFee))
                        }
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tổng thanh toán", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(formatVnd(orderQuote.total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = D2CColors.Primary)
                        }
                    }
                }

                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error, color = D2CColors.Error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && address.isNotBlank() && items.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                onClick = {
                    onPlaceOrder(address.trim(), customerLocation, deliveryNote.trim(), paymentMethod, shippingQuote, orderQuote)
                },
            ) {
                Text(if (busy) "Đang tạo đơn…" else "Đặt hàng (${formatVnd(orderQuote.total)})", fontWeight = FontWeight.Bold)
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
        shape = RoundedCornerShape(20.dp),
        containerColor = D2CColors.Surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.ReceiptLong, null, tint = D2CColors.Primary)
                Text("Đơn hàng của tôi (${orders.size})", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            if (orders.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.ReceiptLong, null, tint = D2CColors.OnSurfaceVariant, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Bạn chưa có đơn hàng nào.", color = D2CColors.OnSurfaceVariant)
                    }
                }
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    orders.forEach { order ->
                        val existingRating = ratingRepository.ratingForOrder(order.id).collectAsState(null).value
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.elevatedCardColors(containerColor = D2CColors.SurfaceVariant),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("#${order.id.take(8)} • ${order.storeName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    OrderStatusPill(order.orderStatus)
                                }
                                Text("Vận chuyển: ${ShippingLifecycle.label(order.shippingStatus)}", style = MaterialTheme.typography.bodySmall, color = D2CColors.Primary, fontWeight = FontWeight.Medium)
                                Text("Thanh toán: ${order.paymentMethod.name} (${order.paymentStatus.name})", style = MaterialTheme.typography.bodySmall, color = D2CColors.OnSurfaceVariant)
                                Text("Địa chỉ: ${order.customerAddress}", style = MaterialTheme.typography.bodySmall, color = D2CColors.OnSurfaceVariant)
                                order.driver?.takeIf { it.name.isNotBlank() }?.let { d ->
                                    Text("Tài xế: ${d.name} • ${d.phone} (${d.plateNumber})", style = MaterialTheme.typography.bodySmall)
                                }
                                if (order.rejectReason.isNotBlank()) {
                                    Text("Lý do từ chối: ${order.rejectReason}", color = D2CColors.Error, style = MaterialTheme.typography.bodySmall)
                                }
                                Text("Tổng tiền: ${formatVnd(order.total)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = D2CColors.Primary)
                                existingRating?.let { r ->
                                    Text(
                                        "★ Đánh giá của bạn: ${r.stars}★ ${if (r.comment.isNotBlank()) "— ${r.comment}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = D2CColors.AmberText,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }

                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { trackingOrder = order }, shape = RoundedCornerShape(10.dp)) {
                                        Icon(Icons.Rounded.Map, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Theo dõi")
                                    }
                                    if (order.orderStatus == OrderStatus.COMPLETED) {
                                        if (existingRating == null) {
                                            OutlinedButton(onClick = { ratingTarget = order }, shape = RoundedCornerShape(10.dp)) {
                                                Icon(Icons.Rounded.Star, null, Modifier.size(16.dp), tint = D2CColors.GoldStar)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Đánh giá")
                                            }
                                        }
                                        Button(onClick = { onReorder(order) }, shape = RoundedCornerShape(10.dp)) {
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
