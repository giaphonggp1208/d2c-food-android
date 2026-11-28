package com.d2cfood.app.data.firebase

import com.d2cfood.app.domain.*

/**
 * Firestore access pattern (design §7.1): fixed Store ID = owner UID.
 *
 *   users/{uid}                              — profile, roles (client only ever creates CUSTOMER)
 *   stores/{ownerUid}                        — store doc, ownerId immutable after create
 *   stores/{ownerUid}/categories/{id}        — menu groups
 *   stores/{ownerUid}/menuItems/{id}         — items (imageAsset = bundled asset name, D9)
 *   stores/{ownerUid}/menuItems/{id}/optionGroups/{id} — customization
 *   stores/{ownerUid}/vouchers/{id}          — voucher + usedCount/lastRedemptionOrderId
 *   users/{uid}/cartItems/{id}              — per-user cart snapshot
 *   orders/{orderId} (+ /lines/{lineId})     — order, money fields locked after create
 *   ratings/{orderId}                        — one per order, owner-only, create-only
 *
 * Mapping to domain models is intentionally thin: denormalised, flat fields (RK7) so Security
 * Rules stay shallow. Money is stored as Long (VND, integer) — never Double.
 */

data class UserDto(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val roles: List<Role> = listOf(Role.CUSTOMER),
) {
    fun toDomain() = UserProfile(uid, name, email, phone, roles.toSet())
}

data class StoreDto(
    val ownerId: String = "",
    val name: String = "",
    val address: String = "",
    val status: String = StoreStatus.OPEN.name,
    val fallbackPerKmFee: Long = 0,
) {
    fun toDomain(id: String) =
        Store(id = id, ownerId = ownerId, name = name, address = address, status = status, fallbackPerKmFee = fallbackPerKmFee)
}

enum class StoreStatus { OPEN, BUSY, CLOSED }

data class CategoryDto(
    val storeId: String = "",
    val name: String = "",
    val sortOrder: Int = 0,
) {
    fun toDomain(id: String, fallbackStoreId: String) =
        Category(id = id, storeId = storeId.ifBlank { fallbackStoreId }, name = name, sortOrder = sortOrder)
}

data class MenuItemDto(
    val storeId: String = "",
    val name: String = "",
    val description: String = "",
    val imageAsset: String = "",
    val basePrice: Long = 0,
    val available: Boolean = true,
    val categoryId: String = "",
) {
    fun toDomain(id: String) = MenuItem(id, storeId, name, description, basePrice, imageAsset, available, categoryId)
}

data class OptionDto(
    val name: String = "",
    val extraPrice: Long = 0,
    val available: Boolean = true,
) {
    fun toDomain() = Option(name, extraPrice, available)
    companion object {
        fun from(o: Option) = OptionDto(o.name, o.extraPrice, o.available)
    }
}

data class OptionGroupDto(
    val storeId: String = "",
    val menuItemId: String = "",
    val name: String = "",
    val type: String = "SINGLE_REQUIRED",
    val minSelect: Int = 1,
    val maxSelect: Int = 1,
    val options: List<OptionDto> = emptyList(),
) {
    fun toDomain(id: String) = OptionGroup(
        id = id,
        storeId = storeId,
        menuItemId = menuItemId,
        name = name,
        type = runCatching { MenuItemType.valueOf(type) }.getOrDefault(MenuItemType.SINGLE_REQUIRED),
        minSelect = minSelect,
        maxSelect = maxSelect,
        options = options.map { it.toDomain() },
    )
    companion object {
        fun from(g: OptionGroup) = OptionGroupDto(
            storeId = g.storeId,
            menuItemId = g.menuItemId,
            name = g.name,
            type = g.type.name,
            minSelect = g.minSelect,
            maxSelect = g.maxSelect,
            options = g.options.map { OptionDto.from(it) },
        )
    }
}

data class VoucherDto(
    val code: String = "",
    val type: String = VoucherType.FIXED.name,
    val value: Long = 0,
    val minOrderAmount: Long = 0,
    val validFrom: Long = 0,
    val validTo: Long = 0,
    val maxUses: Int = 1,
    val usedCount: Int = 0,
    val active: Boolean = true,
) {
    fun toDomain(id: String, storeId: String) = Voucher(
        id = id,
        storeId = storeId,
        code = code,
        type = runCatching { VoucherType.valueOf(type) }.getOrDefault(VoucherType.FIXED),
        value = value,
        minOrderAmount = minOrderAmount,
        validFrom = validFrom,
        validTo = validTo,
        maxUses = maxUses,
        usedCount = usedCount,
        active = active,
    )
}

data class CartItemDto(
    val userId: String = "",
    val storeId: String = "",
    val menuItemId: String = "",
    val itemName: String = "",
    val basePrice: Long = 0,
    val quantity: Int = 1,
    val selectedOptions: List<OptionDto> = emptyList(),
    val note: String = "",
    val linePrice: Long = 0,
) {
    fun toDomain(id: String) = CartItem(
        id = id,
        userId = userId,
        storeId = storeId,
        menuItemId = menuItemId,
        itemName = itemName,
        basePrice = basePrice,
        quantity = quantity,
        selectedOptions = selectedOptions.map { it.toDomain() },
        note = note,
        linePrice = linePrice,
    )
    companion object {
        fun from(c: CartItem) = CartItemDto(
            userId = c.userId,
            storeId = c.storeId,
            menuItemId = c.menuItemId,
            itemName = c.itemName,
            basePrice = c.basePrice,
            quantity = c.quantity,
            selectedOptions = c.selectedOptions.map { OptionDto.from(it) },
            note = c.note,
            linePrice = c.linePrice,
        )
    }
}

data class DriverDto(
    val name: String = "",
    val phone: String = "",
    val plateNumber: String = "",
) {
    fun toDomain() = DriverInfo(name, phone, plateNumber)
    companion object {
        fun from(d: DriverInfo) = DriverDto(d.name, d.phone, d.plateNumber)
    }
}

data class OrderLineDto(
    val orderId: String = "",
    val menuItemId: String = "",
    val itemName: String = "",
    val basePrice: Long = 0,
    val quantity: Int = 1,
    val selectedOptions: List<OptionDto> = emptyList(),
    val note: String = "",
    val linePrice: Long = 0,
) {
    fun toDomain(id: String) = OrderLine(
        id = id,
        orderId = orderId,
        menuItemId = menuItemId,
        itemName = itemName,
        basePrice = basePrice,
        quantity = quantity,
        selectedOptions = selectedOptions.map { it.toDomain() },
        note = note,
        linePrice = linePrice,
    )
    companion object {
        fun from(l: OrderLine) = OrderLineDto(
            orderId = l.orderId,
            menuItemId = l.menuItemId,
            itemName = l.itemName,
            basePrice = l.basePrice,
            quantity = l.quantity,
            selectedOptions = l.selectedOptions.map { OptionDto.from(it) },
            note = l.note,
            linePrice = l.linePrice,
        )
    }
}

data class OrderDto(
    val userId: String = "",
    val storeId: String = "",
    val storeName: String = "",
    val customerAddress: String = "",
    val customerLat: Double = 21.0285,
    val customerLng: Double = 105.8542,
    val deliveryNote: String = "",
    val orderStatus: String = OrderStatus.PENDING_STORE.name,
    val shippingStatus: String = ShippingStatus.NOT_REQUESTED.name,
    val paymentMethod: String = PaymentMethod.COD.name,
    val paymentStatus: String = PaymentStatus.COD_PENDING.name,
    val subtotal: Long = 0,
    val discountAmount: Long = 0,
    val shippingFee: Long = 0,
    val total: Long = 0,
    val voucherId: String? = null,
    val voucherCode: String? = null,
    val driver: DriverDto? = null,
    val rejectReason: String = "",
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
) {
    fun toDomain(id: String) = Order(
        id = id,
        userId = userId,
        storeId = storeId,
        storeName = storeName,
        customerAddress = customerAddress,
        customerLocation = GeoPoint(customerLat, customerLng),
        deliveryNote = deliveryNote,
        orderStatus = runCatching { OrderStatus.valueOf(orderStatus) }.getOrDefault(OrderStatus.PENDING_STORE),
        shippingStatus = runCatching { ShippingStatus.valueOf(shippingStatus) }.getOrDefault(ShippingStatus.NOT_REQUESTED),
        paymentMethod = runCatching { PaymentMethod.valueOf(paymentMethod) }.getOrDefault(PaymentMethod.COD),
        paymentStatus = runCatching { PaymentStatus.valueOf(paymentStatus) }.getOrDefault(PaymentStatus.COD_PENDING),
        subtotal = subtotal,
        discountAmount = discountAmount,
        shippingFee = shippingFee,
        total = total,
        voucherId = voucherId,
        voucherCode = voucherCode,
        driver = driver?.toDomain(),
        rejectReason = rejectReason,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
