package com.d2cfood.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.d2cfood.app.data.MapRepository
import com.d2cfood.app.domain.*

@Composable
fun OrderTrackingDialog(
    order: Order,
    store: Store?,
    mapRepository: MapRepository,
    onDismiss: () -> Unit,
) {
    val storeLoc = store?.location ?: GeoPoint(21.0285, 105.8542)
    val custLoc = order.customerLocation
    val progress = ShippingLifecycle.progressFraction(order.shippingStatus)
    val driverLoc = mapRepository.interpolateDriverPosition(storeLoc, custLoc, progress)
    val distanceKm = HaversineCalculator.distanceKm(storeLoc, custLoc)

    val steps = listOf(
        ShippingStatus.DRIVER_ASSIGNED to "Đã tìm thấy tài xế",
        ShippingStatus.ARRIVED_AT_STORE to "Đã đến quán",
        ShippingStatus.PICKED_UP to "Đã lấy món",
        ShippingStatus.DELIVERING to "Đang giao hàng",
        ShippingStatus.DELIVERED to "Hoàn thành",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Theo dõi đơn #${order.id.take(8)}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    ShippingLifecycle.label(order.shippingStatus),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text("Khoảng cách ước tính: $distanceKm km", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))

                // Map tracking canvas (MapRepository adapter; VIETMAP Tilemap SDK drop-in ready)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .background(Color(0xFFEFF4F0), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val start = Offset(size.width * 0.12f, size.height * 0.72f)
                        val end = Offset(size.width * 0.88f, size.height * 0.28f)
                        val driverPos = Offset(
                            x = start.x + (end.x - start.x) * progress,
                            y = start.y + (end.y - start.y) * progress,
                        )
                        // Route dashed line
                        drawLine(
                            color = Color(0xFF90A4AE),
                            start = start,
                            end = end,
                            strokeWidth = 6f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
                        )
                        // Completed segment
                        drawLine(
                            color = Color(0xFF2E7D32),
                            start = start,
                            end = driverPos,
                            strokeWidth = 8f,
                        )
                        // Store marker
                        drawCircle(color = Color(0xFFD84315), radius = 14f, center = start)
                        // Customer marker
                        drawCircle(color = Color(0xFF1565C0), radius = 14f, center = end)
                        // Driver marker
                        if (progress > 0f) {
                            drawCircle(color = Color(0xFF2E7D32), radius = 18f, center = driverPos)
                            drawCircle(color = Color.White, radius = 7f, center = driverPos)
                        }
                    }
                    Text("Quán", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.BottomStart))
                    Text("Khách", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.TopEnd))
                }
                Text(
                    "Tọa độ tài xế: ${"%.4f".format(driverLoc.lat)}, ${"%.4f".format(driverLoc.lng)}",
                    style = MaterialTheme.typography.bodySmall,
                )

                order.driver?.takeIf { it.name.isNotBlank() }?.let { d ->
                    Spacer(Modifier.height(8.dp))
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp)) {
                            Text("Thông tin tài xế", style = MaterialTheme.typography.titleSmall)
                            Text("Tên: ${d.name}")
                            Text("SĐT: ${d.phone}")
                            Text("Biển số: ${d.plateNumber}")
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Tiến độ giao hàng:", style = MaterialTheme.typography.titleSmall)
                steps.forEach { (st, label) ->
                    val reached = ShippingLifecycle.progressFraction(order.shippingStatus) >= ShippingLifecycle.progressFraction(st)
                    val mark = if (reached) "✓" else "○"
                    Text(
                        "$mark $label",
                        color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (order.shippingStatus == st) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
    )
}

@Composable
fun RatingDialog(
    order: Order,
    onDismiss: () -> Unit,
    onSubmit: (stars: Int, comment: String) -> Unit,
) {
    var stars by remember { mutableStateOf(5) }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đánh giá đơn #${order.id.take(8)}") },
        text = {
            Column {
                Text("Chấm điểm (1–5 sao):", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { s ->
                        FilterChip(
                            selected = stars == s,
                            onClick = { stars = s },
                            label = { Text("$s★") },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Nhận xét của bạn") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(stars, comment.trim()) }) {
                Text("Gửi đánh giá")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } },
    )
}
