package com.d2cfood.app.data.demo

import com.d2cfood.app.data.AuthRepository
import com.d2cfood.app.data.CartRepository
import com.d2cfood.app.data.OrderRepository
import com.d2cfood.app.data.RatingRepository
import com.d2cfood.app.data.StoreRepository
import com.d2cfood.app.domain.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

class DemoAuthRepository : AuthRepository {
    private val profile = MutableStateFlow<UserProfile?>(null)

    override suspend fun signIn(email: String, password: String): Result<UserProfile> {
        val p = UserProfile("demo-owner", name = "Chủ quán demo", email = email, roles = setOf(Role.CUSTOMER, Role.STORE_OWNER))
        profile.value = p
        return Result.success(p)
    }

    override suspend fun register(email: String, password: String, name: String): Result<UserProfile> {
        val p = UserProfile("demo-customer", name = name, email = email, roles = setOf(Role.CUSTOMER))
        profile.value = p
        return Result.success(p)
    }

    override fun currentUser(): Flow<UserProfile?> = profile

    override suspend fun signOut() { profile.value = null }
}

class DemoStoreRepository : StoreRepository {
    private val storeId = "demo-owner-uid"

    private val storesState = MutableStateFlow(
        listOf(Store(storeId, storeId, "D2C Food Demo", "Hà Nội", "OPEN", 5000))
    )

    private val categoriesState = MutableStateFlow(
        listOf(
            Category("cat-main", storeId, "Món chính", 1),
            Category("cat-side", storeId, "Món thêm", 2),
            Category("cat-drink", storeId, "Thức uống", 3),
        )
    )

    private val menuState = MutableStateFlow(
        listOf(
            MenuItem("bun-cha-ca", storeId, "Bún chả cá", "Cá tươi, nước dùng thanh", 45000, "bun_cha_ca", true, "cat-main"),
            MenuItem("bun-rieu", storeId, "Bún riêu cua", "Riêu cua đồng, đậu hũ chiên", 48000, "bun_rieu", true, "cat-main"),
            MenuItem("cha-ca-them", storeId, "Chả cá thêm", "Phần chả cá chiên nóng", 15000, "cha_ca", true, "cat-side"),
            MenuItem("tra-dao", storeId, "Trà đào", "Trà đào cam sả", 25000, "tra_dao", true, "cat-drink"),
        )
    )

    private val groups = listOf(
        OptionGroup(
            "g-size", storeId, "bun-cha-ca", "Kích cỡ", MenuItemType.SINGLE_REQUIRED, 1, 1,
            listOf(Option("Tô thường", 0), Option("Tô lớn", 10000), Option("Trẻ em", -5000)),
        ),
        OptionGroup(
            "g-topping", storeId, "bun-cha-ca", "Topping", MenuItemType.MULTI_OPTIONAL, 0, 3,
            listOf(Option("Thêm chả", 8000), Option("Thêm giò", 10000), Option("Mắm tôm riêng", 0)),
        ),
        OptionGroup(
            "g-size-rieu", storeId, "bun-rieu", "Kích cỡ", MenuItemType.SINGLE_REQUIRED, 1, 1,
            listOf(Option("Tô thường", 0), Option("Tô lớn", 10000)),
        ),
        OptionGroup(
            "g-ice", storeId, "tra-dao", "Lượng đá", MenuItemType.SINGLE_REQUIRED, 1, 1,
            listOf(Option("Đá vừa", 0), Option("Ít đá", 0), Option("Không đá", 0)),
        ),
        OptionGroup(
            "g-drink-top", storeId, "tra-dao", "Thêm", MenuItemType.MULTI_OPTIONAL, 0, 2,
            listOf(Option("Thêm đào miếng", 7000), Option("Thạch dừa", 5000)),
        ),
    )

    private val vouchersState = MutableStateFlow(
        listOf(
            Voucher("v-10", storeId, "GIAM10", VoucherType.PERCENT, 10, minOrderAmount = 50000, maxUses = 100, usedCount = 3, active = true),
            Voucher("v-20k", storeId, "GIAM20K", VoucherType.FIXED, 20000, minOrderAmount = 100000, maxUses = 50, usedCount = 1, active = true),
        )
    )

    override fun stores(): Flow<List<Store>> = storesState

    override fun categories(storeId: String): Flow<List<Category>> =
        categoriesState.map { list -> list.filter { it.storeId == storeId }.sortedBy { it.sortOrder } }

    override fun menu(storeId: String): Flow<List<MenuItem>> =
        menuState.map { list -> list.filter { it.storeId == storeId } }

    override fun optionGroups(storeId: String, menuItemId: String): Flow<List<OptionGroup>> =
        flowOf(groups.filter { it.storeId == storeId && it.menuItemId == menuItemId })

    override fun vouchers(storeId: String): Flow<List<Voucher>> =
        vouchersState.map { list -> list.filter { it.storeId == storeId } }

    override suspend fun updateStoreOperation(
        storeId: String,
        status: String,
        busyUntil: Long,
        weeklySchedule: String,
        customSchedules: String,
    ): Result<Unit> {
        storesState.update { list ->
            list.map { s ->
                if (s.id == storeId) s.copy(status = status, busyUntil = busyUntil, weeklySchedule = weeklySchedule, customSchedules = customSchedules)
                else s
            }
        }
        return Result.success(Unit)
    }

    override suspend fun addCategory(storeId: String, category: Category): Result<Unit> {
        val id = category.id.ifBlank { "cat-${UUID.randomUUID().toString().take(6)}" }
        categoriesState.update { it + category.copy(id = id, storeId = storeId) }
        return Result.success(Unit)
    }

    override suspend fun saveMenuItem(storeId: String, item: MenuItem): Result<Unit> {
        val id = item.id.ifBlank { "item-${UUID.randomUUID().toString().take(6)}" }
        val saved = item.copy(id = id, storeId = storeId)
        menuState.update { list ->
            if (list.any { it.id == id }) list.map { if (it.id == id) saved else it } else list + saved
        }
        return Result.success(Unit)
    }

    override suspend fun saveVoucher(storeId: String, voucher: Voucher): Result<Unit> {
        val id = voucher.id.ifBlank { "v-${UUID.randomUUID().toString().take(6)}" }
        val saved = voucher.copy(id = id, storeId = storeId)
        vouchersState.update { list ->
            if (list.any { it.id == id }) list.map { if (it.id == id) saved else it } else list + saved
        }
        return Result.success(Unit)
    }
}

class DemoCartRepository : CartRepository {
    private val state = MutableStateFlow<List<CartItem>>(emptyList())

    override fun cart(userId: String): Flow<List<CartItem>> =
        state.map { list -> list.filter { it.userId == userId } }

    override suspend fun add(item: CartItem): Result<Unit> {
        state.update { list ->
            val sig = item.lineSignature()
            val existing = list.firstOrNull { it.userId == item.userId && it.lineSignature() == sig }
            if (existing != null) {
                list.map { c ->
                    if (c.id == existing.id) {
                        val newQty = c.quantity + item.quantity
                        c.copy(quantity = newQty, linePrice = c.unitPrice * newQty)
                    } else c
                }
            } else {
                list + item.copy(id = item.id.ifBlank { UUID.randomUUID().toString() })
            }
        }
        return Result.success(Unit)
    }

    override suspend fun updateQuantity(cartItemId: String, userId: String, quantity: Int): Result<Unit> {
        if (quantity <= 0) return remove(cartItemId, userId)
        state.update { list ->
            list.map { c ->
                if (c.id == cartItemId && c.userId == userId) {
                    c.copy(quantity = quantity, linePrice = c.unitPrice * quantity)
                } else c
            }
        }
        return Result.success(Unit)
    }

    override suspend fun remove(cartItemId: String, userId: String): Result<Unit> {
        state.update { it.filterNot { c -> c.id == cartItemId && c.userId == userId } }
        return Result.success(Unit)
    }

    override suspend fun clear(userId: String): Result<Unit> {
        state.update { it.filterNot { c -> c.userId == userId } }
        return Result.success(Unit)
    }
}

class DemoOrderRepository : OrderRepository {
    private val ordersState = MutableStateFlow<List<Order>>(emptyList())
    private val linesState = MutableStateFlow<Map<String, List<OrderLine>>>(emptyMap())

    override fun ordersForCustomer(userId: String): Flow<List<Order>> =
        ordersState.map { list -> list.filter { it.userId == userId }.sortedByDescending { it.createdAt } }

    override fun ordersForStore(storeId: String): Flow<List<Order>> =
        ordersState.map { list -> list.filter { it.storeId == storeId }.sortedByDescending { it.createdAt } }

    override fun orderLines(orderId: String): Flow<List<OrderLine>> =
        linesState.map { map -> map[orderId].orEmpty() }

    override suspend fun placeOrder(order: Order, lines: List<OrderLine>): Result<Order> {
        val now = System.currentTimeMillis()
        val id = order.id.ifBlank { "ORD-${UUID.randomUUID().toString().take(6).uppercase()}" }
        val paymentStatus = if (order.paymentMethod == PaymentMethod.PREPAID_MOCK) PaymentStatus.PAID else PaymentStatus.COD_PENDING
        val placed = order.copy(
            id = id,
            orderStatus = OrderStatus.PENDING_STORE,
            shippingStatus = ShippingStatus.NOT_REQUESTED,
            paymentStatus = paymentStatus,
            createdAt = now,
            updatedAt = now,
        )
        val storedLines = lines.mapIndexed { idx, l -> l.copy(id = l.id.ifBlank { "line_${idx + 1}" }, orderId = id) }
        linesState.update { it + (id to storedLines) }
        ordersState.update { it + placed }
        return Result.success(placed)
    }

    override suspend fun acceptOrder(orderId: String): Result<Unit> {
        val now = System.currentTimeMillis()
        ordersState.update { list ->
            list.map { o ->
                if (o.id == orderId && o.orderStatus == OrderStatus.PENDING_STORE) {
                    o.copy(orderStatus = OrderStatus.PREPARING, updatedAt = now)
                } else o
            }
        }
        return Result.success(Unit)
    }

    override suspend fun markOrderReady(orderId: String): Result<Unit> {
        val now = System.currentTimeMillis()
        ordersState.update { list ->
            list.map { o ->
                if (o.id == orderId && o.orderStatus == OrderStatus.PREPARING) {
                    o.copy(orderStatus = OrderStatus.READY, updatedAt = now)
                } else o
            }
        }
        return Result.success(Unit)
    }

    override suspend fun rejectOrder(orderId: String, reason: String): Result<Unit> {
        val now = System.currentTimeMillis()
        ordersState.update { list ->
            list.map { o ->
                if (o.id == orderId && o.orderStatus in setOf(OrderStatus.PENDING_STORE, OrderStatus.PREPARING)) {
                    val refunded = if (o.paymentMethod == PaymentMethod.PREPAID_MOCK && o.paymentStatus == PaymentStatus.PAID) {
                        PaymentStatus.REFUNDED
                    } else o.paymentStatus
                    o.copy(orderStatus = OrderStatus.REJECTED, rejectReason = reason, paymentStatus = refunded, updatedAt = now)
                } else o
            }
        }
        return Result.success(Unit)
    }

    override suspend fun requestShipper(orderId: String): Result<Unit> {
        val now = System.currentTimeMillis()
        ordersState.update { list ->
            list.map { o ->
                if (o.id == orderId && o.orderStatus == OrderStatus.READY &&
                    o.shippingStatus in setOf(ShippingStatus.NOT_REQUESTED, ShippingStatus.FAILED)
                ) {
                    o.copy(shippingStatus = ShippingStatus.SEARCHING_DRIVER, updatedAt = now)
                } else o
            }
        }
        return Result.success(Unit)
    }

    override suspend fun assignDriver(orderId: String, driver: DriverInfo): Result<Unit> {
        val now = System.currentTimeMillis()
        ordersState.update { list ->
            list.map { o ->
                if (o.id == orderId && o.shippingStatus == ShippingStatus.SEARCHING_DRIVER) {
                    o.copy(shippingStatus = ShippingStatus.DRIVER_ASSIGNED, driver = driver, updatedAt = now)
                } else o
            }
        }
        return Result.success(Unit)
    }

    override suspend fun updateShippingProgress(orderId: String, nextStatus: ShippingStatus): Result<Unit> {
        val now = System.currentTimeMillis()
        ordersState.update { list ->
            list.map { o ->
                if (o.id == orderId) {
                    val newOrderStatus = if (nextStatus == ShippingStatus.DELIVERED) OrderStatus.COMPLETED else o.orderStatus
                    o.copy(orderStatus = newOrderStatus, shippingStatus = nextStatus, updatedAt = now)
                } else o
            }
        }
        return Result.success(Unit)
    }

    override suspend fun failShipping(orderId: String): Result<Unit> {
        val now = System.currentTimeMillis()
        ordersState.update { list ->
            list.map { o ->
                if (o.id == orderId && o.shippingStatus == ShippingStatus.SEARCHING_DRIVER) {
                    o.copy(shippingStatus = ShippingStatus.FAILED, updatedAt = now)
                } else o
            }
        }
        return Result.success(Unit)
    }
}

class DemoRatingRepository : RatingRepository {
    private val ratings = MutableStateFlow<Map<String, Rating>>(emptyMap())

    override fun ratingForOrder(orderId: String): Flow<Rating?> =
        ratings.map { it[orderId] }

    override suspend fun submitRating(rating: Rating): Result<Unit> {
        val saved = rating.copy(
            stars = rating.stars.coerceIn(1, 5),
            createdAt = if (rating.createdAt > 0) rating.createdAt else System.currentTimeMillis(),
        )
        ratings.update { it + (saved.orderId to saved) }
        return Result.success(Unit)
    }
}
