package com.d2cfood.app.domain

import kotlin.math.*

enum class Role { CUSTOMER, STORE_OWNER }

enum class MenuItemType { SINGLE_REQUIRED, MULTI_OPTIONAL }

enum class VoucherType { PERCENT, FIXED }

enum class OrderStatus { PENDING_STORE, PREPARING, READY, COMPLETED, REJECTED }

enum class ShippingStatus {
    NOT_REQUESTED,
    SEARCHING_DRIVER,
    DRIVER_ASSIGNED,
    ARRIVED_AT_STORE,
    PICKED_UP,
    DELIVERING,
    DELIVERED,
    FAILED,
}

enum class PaymentMethod { COD, PREPAID_MOCK }

enum class PaymentStatus { COD_PENDING, PAID, REFUNDED }

data class GeoPoint(val lat: Double = 21.0285, val lng: Double = 105.8542)

data class Category(
    val id: String,
    val storeId: String,
    val name: String,
    val sortOrder: Int = 0,
)

data class Option(
    val name: String,
    val extraPrice: Long,
    val available: Boolean = true,
)

data class OptionGroup(
    val id: String,
    val storeId: String,
    val menuItemId: String,
    val name: String,
    val type: MenuItemType,
    val minSelect: Int = 1,
    val maxSelect: Int = 1,
    val options: List<Option> = emptyList(),
)

data class UserProfile(
    val uid: String,
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val roles: Set<Role> = setOf(Role.CUSTOMER),
)

data class Store(
    val id: String,
    val ownerId: String,
    val name: String,
    val address: String,
    val status: String = "OPEN",
    val fallbackPerKmFee: Long = 5000,
    val lat: Double = 21.0285,
    val lng: Double = 105.8542,
    val busyUntil: Long = 0L,
    val weeklySchedule: String = "07:00 - 21:00",
    val customSchedules: String = "",
) {
    val location: GeoPoint get() = GeoPoint(lat, lng)
}

data class MenuItem(
    val id: String,
    val storeId: String,
    val name: String,
    val description: String,
    val basePrice: Long,
    val imageAsset: String = "",
    val available: Boolean = true,
    val categoryId: String = "",
)

data class CartItem(
    val id: String,
    val userId: String,
    val storeId: String,
    val menuItemId: String,
    val itemName: String,
    val basePrice: Long,
    val quantity: Int,
    val selectedOptions: List<Option>,
    val note: String,
    val linePrice: Long,
) {
    val unitPrice: Long get() = basePrice + selectedOptions.sumOf { it.extraPrice }

    /** Signature used to distinguish lines: different options or notes must remain separate lines. */
    fun lineSignature(): String {
        val opts = selectedOptions.map { "${it.name}:${it.extraPrice}" }.sorted().joinToString("|")
        return "$storeId::$menuItemId::$opts::${note.trim()}"
    }
}

data class Voucher(
    val id: String,
    val storeId: String,
    val code: String,
    val type: VoucherType,
    val value: Long,
    val minOrderAmount: Long = 0,
    val validFrom: Long = 0,
    val validTo: Long = 0,
    val maxUses: Int = 1,
    val usedCount: Int = 0,
    val active: Boolean = true,
)

sealed interface VoucherValidationResult {
    data class Valid(val voucher: Voucher, val discountAmount: Long) : VoucherValidationResult
    data class Invalid(val reason: String) : VoucherValidationResult
}

object VoucherValidator {
    fun validate(voucher: Voucher, subtotal: Long, nowMillis: Long = System.currentTimeMillis()): VoucherValidationResult {
        if (!voucher.active) return VoucherValidationResult.Invalid("Mã giảm giá đang tạm ngưng")
        if (voucher.usedCount >= voucher.maxUses) return VoucherValidationResult.Invalid("Mã giảm giá đã hết lượt sử dụng")
        if (voucher.validFrom > 0 && nowMillis < voucher.validFrom) return VoucherValidationResult.Invalid("Mã giảm giá chưa đến thời gian áp dụng")
        if (voucher.validTo > 0 && nowMillis > voucher.validTo) return VoucherValidationResult.Invalid("Mã giảm giá đã hết hạn")
        if (subtotal < voucher.minOrderAmount) {
            return VoucherValidationResult.Invalid("Đơn tối thiểu ${voucher.minOrderAmount}đ để dùng mã này")
        }
        val rawDiscount = when (voucher.type) {
            VoucherType.PERCENT -> (subtotal * voucher.value.coerceIn(0, 100)) / 100
            VoucherType.FIXED -> voucher.value.coerceAtLeast(0)
        }
        val clampedDiscount = rawDiscount.coerceIn(0, subtotal)
        return VoucherValidationResult.Valid(voucher, clampedDiscount)
    }
}

data class OrderQuote(val subtotal: Long, val discountAmount: Long, val shippingFee: Long) {
    val total: Long get() = subtotal - discountAmount + shippingFee
}

object PricingCalculator {
    fun calculate(subtotal: Long, discount: Long, shipping: Long) =
        OrderQuote(subtotal, discount.coerceIn(0, subtotal), shipping.coerceAtLeast(0))
}

data class ShippingQuote(
    val provider: String,
    val distanceKm: Double,
    val fee: Long,
    val etaMinutes: Int,
)

object HaversineCalculator {
    private const val EARTH_RADIUS_KM = 6371.0

    fun distanceKm(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(h), sqrt(1 - h))
        return (EARTH_RADIUS_KM * c * 10.0).roundToInt() / 10.0
    }
}

object ShippingQuoteService {
    fun estimateQuote(
        store: Store,
        customerLocation: GeoPoint,
        manualDistanceKm: Double? = null,
        provider: String = "AhaMove (Mock)",
    ): ShippingQuote {
        val km = (manualDistanceKm ?: HaversineCalculator.distanceKm(store.location, customerLocation)).coerceAtLeast(0.5)
        val perKm = store.fallbackPerKmFee.coerceAtLeast(3000L)
        val baseFee = 10000L
        val fee = baseFee + (ceil(km).toLong() * perKm)
        val eta = (10 + km * 4).roundToInt().coerceAtLeast(12)
        return ShippingQuote(provider = provider, distanceKm = km, fee = fee, etaMinutes = eta)
    }
}

data class DriverInfo(
    val name: String = "",
    val phone: String = "",
    val plateNumber: String = "",
)

data class OrderLine(
    val id: String,
    val orderId: String,
    val menuItemId: String,
    val itemName: String,
    val basePrice: Long,
    val quantity: Int,
    val selectedOptions: List<Option>,
    val note: String,
    val linePrice: Long,
)

data class Order(
    val id: String,
    val userId: String,
    val storeId: String,
    val storeName: String = "",
    val customerAddress: String = "",
    val customerLocation: GeoPoint = GeoPoint(),
    val deliveryNote: String = "",
    val orderStatus: OrderStatus = OrderStatus.PENDING_STORE,
    val shippingStatus: ShippingStatus = ShippingStatus.NOT_REQUESTED,
    val paymentMethod: PaymentMethod = PaymentMethod.COD,
    val paymentStatus: PaymentStatus = PaymentStatus.COD_PENDING,
    val subtotal: Long = 0,
    val discountAmount: Long = 0,
    val shippingFee: Long = 0,
    val total: Long = 0,
    val voucherId: String? = null,
    val voucherCode: String? = null,
    val driver: DriverInfo? = null,
    val rejectReason: String = "",
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
)

data class Rating(
    val orderId: String,
    val userId: String,
    val storeId: String,
    val stars: Int,
    val comment: String = "",
    val createdAt: Long = 0,
)

object ShippingLifecycle {
    fun label(status: ShippingStatus): String = when (status) {
        ShippingStatus.NOT_REQUESTED -> "Chưa gọi tài xế"
        ShippingStatus.SEARCHING_DRIVER -> "Đang tìm tài xế..."
        ShippingStatus.DRIVER_ASSIGNED -> "Đã có tài xế nhận đơn"
        ShippingStatus.ARRIVED_AT_STORE -> "Tài xế đã đến quán"
        ShippingStatus.PICKED_UP -> "Tài xế đã lấy món"
        ShippingStatus.DELIVERING -> "Đang giao hàng"
        ShippingStatus.DELIVERED -> "Giao thành công"
        ShippingStatus.FAILED -> "Không tìm thấy tài xế"
    }

    /** Progress fraction from Store (0f) to Customer (1f) for map marker interpolation. */
    fun progressFraction(status: ShippingStatus): Float = when (status) {
        ShippingStatus.NOT_REQUESTED, ShippingStatus.SEARCHING_DRIVER, ShippingStatus.FAILED -> 0f
        ShippingStatus.DRIVER_ASSIGNED -> 0.05f
        ShippingStatus.ARRIVED_AT_STORE -> 0.15f
        ShippingStatus.PICKED_UP -> 0.30f
        ShippingStatus.DELIVERING -> 0.68f
        ShippingStatus.DELIVERED -> 1.0f
    }

    fun nextStatus(current: ShippingStatus): ShippingStatus? = when (current) {
        ShippingStatus.NOT_REQUESTED, ShippingStatus.FAILED -> ShippingStatus.SEARCHING_DRIVER
        ShippingStatus.SEARCHING_DRIVER -> ShippingStatus.DRIVER_ASSIGNED
        ShippingStatus.DRIVER_ASSIGNED -> ShippingStatus.ARRIVED_AT_STORE
        ShippingStatus.ARRIVED_AT_STORE -> ShippingStatus.PICKED_UP
        ShippingStatus.PICKED_UP -> ShippingStatus.DELIVERING
        ShippingStatus.DELIVERING -> ShippingStatus.DELIVERED
        ShippingStatus.DELIVERED -> null
    }
}
