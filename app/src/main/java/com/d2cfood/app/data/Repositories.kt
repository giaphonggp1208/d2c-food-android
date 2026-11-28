package com.d2cfood.app.data

import com.d2cfood.app.domain.CartItem
import com.d2cfood.app.domain.Category
import com.d2cfood.app.domain.DriverInfo
import com.d2cfood.app.domain.GeoPoint
import com.d2cfood.app.domain.MenuItem
import com.d2cfood.app.domain.OptionGroup
import com.d2cfood.app.domain.Order
import com.d2cfood.app.domain.OrderLine
import com.d2cfood.app.domain.Rating
import com.d2cfood.app.domain.ShippingStatus
import com.d2cfood.app.domain.Store
import com.d2cfood.app.domain.UserProfile
import com.d2cfood.app.domain.Voucher
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun signIn(email: String, password: String): Result<UserProfile>
    suspend fun register(email: String, password: String, name: String): Result<UserProfile>
    fun currentUser(): Flow<UserProfile?>
    suspend fun signOut()
}

interface StoreRepository {
    fun stores(): Flow<List<Store>>
    fun categories(storeId: String): Flow<List<Category>>
    fun menu(storeId: String): Flow<List<MenuItem>>
    fun optionGroups(storeId: String, menuItemId: String): Flow<List<OptionGroup>>
    fun vouchers(storeId: String): Flow<List<Voucher>>
    suspend fun updateStoreOperation(
        storeId: String,
        status: String,
        busyUntil: Long,
        weeklySchedule: String,
        customSchedules: String,
    ): Result<Unit>
    suspend fun addCategory(storeId: String, category: Category): Result<Unit>
    suspend fun saveMenuItem(storeId: String, item: MenuItem): Result<Unit>
    suspend fun saveVoucher(storeId: String, voucher: Voucher): Result<Unit>
}

interface CartRepository {
    fun cart(userId: String): Flow<List<CartItem>>
    suspend fun add(item: CartItem): Result<Unit>
    suspend fun updateQuantity(cartItemId: String, userId: String, quantity: Int): Result<Unit>
    suspend fun remove(cartItemId: String, userId: String): Result<Unit>
    suspend fun clear(userId: String): Result<Unit>
}

interface OrderRepository {
    fun ordersForCustomer(userId: String): Flow<List<Order>>
    fun ordersForStore(storeId: String): Flow<List<Order>>
    fun orderLines(orderId: String): Flow<List<OrderLine>>
    suspend fun placeOrder(order: Order, lines: List<OrderLine>): Result<Order>
    suspend fun acceptOrder(orderId: String): Result<Unit>
    suspend fun markOrderReady(orderId: String): Result<Unit>
    suspend fun rejectOrder(orderId: String, reason: String): Result<Unit>
    suspend fun requestShipper(orderId: String): Result<Unit>
    suspend fun assignDriver(orderId: String, driver: DriverInfo): Result<Unit>
    suspend fun updateShippingProgress(orderId: String, nextStatus: ShippingStatus): Result<Unit>
    suspend fun failShipping(orderId: String): Result<Unit>
}

interface RatingRepository {
    fun ratingForOrder(orderId: String): Flow<Rating?>
    suspend fun submitRating(rating: Rating): Result<Unit>
}

interface MapRepository {
    fun interpolateDriverPosition(store: GeoPoint, customer: GeoPoint, progress: Float): GeoPoint
}
