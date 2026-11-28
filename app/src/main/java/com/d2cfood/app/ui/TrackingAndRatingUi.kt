package com.d2cfood.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
        shape = RoundedCornerShape(20.dp),
        containerColor = D2CColors.Surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.LocalShipping, null, tint = D2CColors.Primary)
                Text("Theo dõi đơn #${order.id.take(8)}", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        ShippingLifecycle.label(order.shippingStatus),
                        style = MaterialTheme.typography.titleMedium,
                        color = D2CColors.Primary,
                        fontWeight = FontWeight.Bold,
                    )
                    StatusPill(
                        text = "$distanceKm km",
                        bgColor = D2CColors.BlueBg,
                        textColor = D2CColors.BlueText,
                    )
                }
                Spacer(Modifier.height(10.dp))

                // Map tracking canvas (MapRepository adapter; VIETMAP Tilemap SDK drop-in ready)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFEAF2EC))
                        .padding(12.dp)
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        // Subtle map street grid
                        val gridColor = Color(0xFFD5E4D8)
                        for (i in 1..4) {
                            val y = size.height * (i / 5f)
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
                            val x = size.width * (i / 5f)
                            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2f)
                        }

                        val start = Offset(size.width * 0.14f, size.height * 0.72f)
                        val end = Offset(size.width * 0.86f, size.height * 0.26f)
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
                            color = Color(0xFF2D9F5D),
                            start = start,
                            end = driverPos,
                            strokeWidth = 8f,
                        )
                        // Store marker
                        drawCircle(color = Color(0xFFE85D04), radius = 16f, center = start)
                        drawCircle(color = Color.White, radius = 6f, center = start)
                        // Customer marker
                        drawCircle(color = Color(0xFF1565C0), radius = 16f, center = end)
                        drawCircle(color = Color.White, radius = 6f, center = end)
                        // Driver marker
                        if (progress > 0f) {
                            drawCircle(color = Color(0x332D9F5D), radius = 28f, center = driverPos)
                            drawCircle(color = Color(0xFF2D9F5D), radius = 16f, center = driverPos)
                            drawCircle(color = Color.White, radius = 6f, center = driverPos)
                        }
                    }
                    StatusPill(
                        text = "Quán",
                        bgColor = D2CColors.Primary,
                        textColor = D2CColors.OnPrimary,
                        modifier = Modifier.align(Alignment.BottomStart),
                    )
                    StatusPill(
                        text = "Khách",
                        bgColor = Color(0xFF1565C0),
                        textColor = Color.White,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Tọa độ tài xế: ${"%.4f".format(driverLoc.lat)}, ${"%.4f".format(driverLoc.lng)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = D2CColors.OnSurfaceVariant,
                )

                order.driver?.takeIf { it.name.isNotBlank() }?.let { d ->
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = D2CColors.SurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(40.dp).clip(CircleShape).background(D2CColors.SecondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.TwoWheeler, null, tint = D2CColors.Secondary)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(d.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${d.phone} • ${d.plateNumber}", style = MaterialTheme.typography.bodySmall, color = D2CColors.OnSurfaceVariant)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                SectionHeader("Tiến độ giao hàng", Icons.Rounded.Timeline)
                Spacer(Modifier.height(6.dp))
                steps.forEach { (st, label) ->
                    val reached = ShippingLifecycle.progressFraction(order.shippingStatus) >= ShippingLifecycle.progressFraction(st)
                    val current = order.shippingStatus == st
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (reached) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (reached) D2CColors.Secondary else D2CColors.Outline,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = label,
                            color = if (reached) D2CColors.OnSurface else D2CColors.OnSurfaceVariant,
                            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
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
        shape = RoundedCornerShape(20.dp),
        containerColor = D2CColors.Surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Star, null, tint = D2CColors.GoldStar)
                Text("Đánh giá đơn #${order.id.take(8)}", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column {
                Text("Chấm điểm trải nghiệm của bạn:", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    (1..5).forEach { s ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(onClick = { stars = s }) {
                                Icon(
                                    imageVector = if (s <= stars) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "$s sao",
                                    tint = if (s <= stars) D2CColors.GoldStar else D2CColors.OnSurfaceVariant,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            Text("$s★", style = MaterialTheme.typography.labelSmall, color = D2CColors.OnSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Nhận xét của bạn") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                shape = RoundedCornerShape(12.dp),
                onClick = { onSubmit(stars, comment.trim()) },
            ) {
                Text("Gửi đánh giá", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } },
    )
}
