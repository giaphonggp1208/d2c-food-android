package com.d2cfood.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.d2cfood.app.domain.OrderStatus
import java.text.NumberFormat
import java.util.Locale

object D2CColors {
    val Primary = Color(0xFFE85D04)
    val OnPrimary = Color(0xFFFFFFFF)
    val PrimaryContainer = Color(0xFFFFE5D0)
    val OnPrimaryContainer = Color(0xFF4A1A00)

    val Secondary = Color(0xFF2D9F5D)
    val OnSecondary = Color(0xFFFFFFFF)
    val SecondaryContainer = Color(0xFFD7F5E3)
    val OnSecondaryContainer = Color(0xFF0B3B1E)

    val Tertiary = Color(0xFFF4A261)
    val Background = Color(0xFFFFFBF7)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceVariant = Color(0xFFFFF3E8)
    val OnSurface = Color(0xFF1E1916)
    val OnSurfaceVariant = Color(0xFF6B5E57)
    val Outline = Color(0xFFE5D8CE)

    val Error = Color(0xFFC62828)
    val ErrorContainer = Color(0xFFFFEBEE)
    val OnErrorContainer = Color(0xFF680003)

    val AmberBg = Color(0xFFFFF4D6)
    val AmberText = Color(0xFF8A5300)
    val BlueBg = Color(0xFFE3F2FD)
    val BlueText = Color(0xFF0D47A1)
    val GoldStar = Color(0xFFFFB300)
}

private val D2CLightColorScheme = lightColorScheme(
    primary = D2CColors.Primary,
    onPrimary = D2CColors.OnPrimary,
    primaryContainer = D2CColors.PrimaryContainer,
    onPrimaryContainer = D2CColors.OnPrimaryContainer,
    secondary = D2CColors.Secondary,
    onSecondary = D2CColors.OnSecondary,
    secondaryContainer = D2CColors.SecondaryContainer,
    onSecondaryContainer = D2CColors.OnSecondaryContainer,
    tertiary = D2CColors.Tertiary,
    background = D2CColors.Background,
    onBackground = D2CColors.OnSurface,
    surface = D2CColors.Surface,
    onSurface = D2CColors.OnSurface,
    surfaceVariant = D2CColors.SurfaceVariant,
    onSurfaceVariant = D2CColors.OnSurfaceVariant,
    outline = D2CColors.Outline,
    error = D2CColors.Error,
    errorContainer = D2CColors.ErrorContainer,
    onErrorContainer = D2CColors.OnErrorContainer,
)

@Composable
fun D2CFoodTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = D2CLightColorScheme,
        content = content,
    )
}

fun formatVnd(amount: Long): String {
    val nf = NumberFormat.getInstance(Locale("vi", "VN"))
    return "${nf.format(amount)}đ"
}

@Composable
fun StatusPill(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun StoreStatusPill(status: String) {
    val (label, bg, fg) = when (status.uppercase()) {
        "OPEN" -> Triple("Đang mở", D2CColors.SecondaryContainer, D2CColors.OnSecondaryContainer)
        "BUSY" -> Triple("Quán bận", D2CColors.AmberBg, D2CColors.AmberText)
        else -> Triple("Đóng cửa", D2CColors.ErrorContainer, D2CColors.OnErrorContainer)
    }
    StatusPill(text = label, bgColor = bg, textColor = fg)
}

@Composable
fun OrderStatusPill(status: OrderStatus) {
    val (label, bg, fg) = when (status) {
        OrderStatus.PENDING_STORE -> Triple("Chờ quán nhận", D2CColors.AmberBg, D2CColors.AmberText)
        OrderStatus.PREPARING -> Triple("Đang chuẩn bị", D2CColors.PrimaryContainer, D2CColors.OnPrimaryContainer)
        OrderStatus.READY -> Triple("Sẵn sàng giao", D2CColors.BlueBg, D2CColors.BlueText)
        OrderStatus.COMPLETED -> Triple("Hoàn thành", D2CColors.SecondaryContainer, D2CColors.OnSecondaryContainer)
        OrderStatus.REJECTED -> Triple("Đã từ chối", D2CColors.ErrorContainer, D2CColors.OnErrorContainer)
    }
    StatusPill(text = label, bgColor = bg, textColor = fg)
}

@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = D2CColors.Primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = D2CColors.OnSurface,
        )
    }
}
