package com.d2cfood.app.data.firebase

import com.d2cfood.app.data.AuthRepository
import com.d2cfood.app.data.CartRepository
import com.d2cfood.app.data.OrderRepository
import com.d2cfood.app.data.RatingRepository
import com.d2cfood.app.data.StoreRepository
import com.d2cfood.app.domain.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

/** Email/Password Auth. Profile creation is deliberately CUSTOMER-only; STORE_OWNER is Admin-seeded. */
class FirebaseAuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : AuthRepository {
    override suspend fun signIn(email: String, password: String): Result<UserProfile> = runCatching {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
        requireNotNull(readProfile(auth.currentUser!!.uid))
    }

    override suspend fun register(email: String, password: String, name: String): Result<UserProfile> = runCatching {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val firebaseUser = requireNotNull(result.user)
        if (name.isNotBlank()) {
            firebaseUser.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()).await()
        }
        val profile = UserProfile(firebaseUser.uid, name.trim(), email.trim(), roles = setOf(Role.CUSTOMER))
        // Matches firestore.rules: client can create only its own CUSTOMER bootstrap document.
        db.collection("users").document(firebaseUser.uid).set(
            mapOf("uid" to profile.uid, "name" to profile.name, "email" to profile.email, "phone" to profile.phone, "roles" to listOf("CUSTOMER"))
        ).await()
        profile
    }

    override fun currentUser(): Flow<UserProfile?> = callbackFlow {
        var registration: ListenerRegistration? = null
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            registration?.remove()
            val uid = firebaseAuth.currentUser?.uid
            registration = if (uid == null) {
                trySend(null); null
            } else {
                db.collection("users").document(uid).addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null || !snapshot.exists()) trySend(null)
                    else trySend(snapshot.toUserProfile())
                }
            }
        }
        auth.addAuthStateListener(listener)
        awaitClose { registration?.remove(); auth.removeAuthStateListener(listener) }
    }

    override suspend fun signOut() = auth.signOut()

    private suspend fun readProfile(uid: String): UserProfile? = db.collection("users").document(uid).get().await().toUserProfile()
}

private fun com.google.firebase.firestore.DocumentSnapshot.toUserProfile(): UserProfile? {
    if (!exists()) return null
    val roleNames = get("roles") as? List<*> ?: listOf("CUSTOMER")
    val roles = roleNames.mapNotNull { value -> runCatching { Role.valueOf(value.toString()) }.getOrNull() }.toSet()
    return UserProfile(id, getString("name").orEmpty(), getString("email").orEmpty(), getString("phone").orEmpty(), roles.ifEmpty { setOf(Role.CUSTOMER) })
}

/** Stable realtime read paths for Store/Menu/Categories/Vouchers; all writes remain behind owner-only rules. */
class FirestoreStoreRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : StoreRepository {
    override fun stores(): Flow<List<Store>> = callbackFlow {
        val registration = db.collection("stores").addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) trySend(emptyList())
            else trySend(snapshot.documents.mapNotNull { doc -> doc.toStore() })
        }
        awaitClose { registration.remove() }
    }

    override fun categories(storeId: String): Flow<List<Category>> {
        if (storeId.isBlank()) return flowOf(emptyList())
        return callbackFlow {
            val registration = db.collection("stores").document(storeId).collection("categories")
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) trySend(emptyList())
                    else trySend(
                        snapshot.documents.mapNotNull { doc ->
                            runCatching { doc.toObject(CategoryDto::class.java)?.toDomain(doc.id, storeId) }.getOrNull()
                        }.sortedBy { it.sortOrder }
                    )
                }
            awaitClose { registration.remove() }
        }
    }

    override fun menu(storeId: String): Flow<List<MenuItem>> {
        // An empty storeId (no store selected yet) must NOT build a document
        // reference — db.collection("stores").document("") throws IllegalArgumentException.
        if (storeId.isBlank()) return flowOf(emptyList())
        return callbackFlow {
            val registration = db.collection("stores").document(storeId).collection("menuItems")
                .whereEqualTo("available", true).addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) trySend(emptyList())
                    else trySend(snapshot.documents.mapNotNull { it.toMenuItem(storeId) })
                }
            awaitClose { registration.remove() }
        }
    }

    override fun optionGroups(storeId: String, menuItemId: String): Flow<List<OptionGroup>> {
        if (storeId.isBlank() || menuItemId.isBlank()) return flowOf(emptyList())
        return callbackFlow {
            val registration = db.collection("stores").document(storeId).collection("menuItems")
                .document(menuItemId).collection("optionGroups")
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) trySend(emptyList())
                    else trySend(snapshot.documents.mapNotNull { doc ->
                        runCatching { doc.toObject(OptionGroupDto::class.java)?.toDomain(doc.id) }.getOrNull()
                    })
                }
            awaitClose { registration.remove() }
        }
    }

    override fun vouchers(storeId: String): Flow<List<Voucher>> {
        if (storeId.isBlank()) return flowOf(emptyList())
        return callbackFlow {
            val registration = db.collection("stores").document(storeId).collection("vouchers")
                .whereEqualTo("active", true)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) trySend(emptyList())
                    else trySend(snapshot.documents.mapNotNull { doc ->
                        runCatching { doc.toObject(VoucherDto::class.java)?.toDomain(doc.id, storeId) }.getOrNull()
                    })
                }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun updateStoreOperation(
        storeId: String,
        status: String,
        busyUntil: Long,
        weeklySchedule: String,
        customSchedules: String,
    ): Result<Unit> = runCatching {
        db.collection("stores").document(storeId).update(
            mapOf(
                "status" to status,
                "busyUntil" to busyUntil,
                "weeklySchedule" to weeklySchedule,
                "customSchedules" to customSchedules,
                "updatedAt" to System.currentTimeMillis(),
            )
        ).await()
    }

    override suspend fun addCategory(storeId: String, category: Category): Result<Unit> = runCatching {
        val col = db.collection("stores").document(storeId).collection("categories")
        val ref = if (category.id.isBlank()) col.document() else col.document(category.id)
        ref.set(mapOf("storeId" to storeId, "name" to category.name, "sortOrder" to category.sortOrder)).await()
    }

    override suspend fun saveMenuItem(storeId: String, item: MenuItem): Result<Unit> = runCatching {
        val col = db.collection("stores").document(storeId).collection("menuItems")
        val ref = if (item.id.isBlank()) col.document() else col.document(item.id)
        ref.set(
            mapOf(
                "storeId" to storeId,
                "name" to item.name,
                "description" to item.description,
                "basePrice" to item.basePrice,
                "imageAsset" to item.imageAsset,
                "available" to item.available,
                "categoryId" to item.categoryId,
            )
        ).await()
    }

    override suspend fun saveVoucher(storeId: String, voucher: Voucher): Result<Unit> = runCatching {
        val col = db.collection("stores").document(storeId).collection("vouchers")
        if (voucher.id.isBlank()) {
            col.document().set(
                mapOf(
                    "code" to voucher.code,
                    "type" to voucher.type.name,
                    "value" to voucher.value,
                    "minOrderAmount" to voucher.minOrderAmount,
                    "validFrom" to voucher.validFrom,
                    "validTo" to voucher.validTo,
                    "maxUses" to voucher.maxUses,
                    "usedCount" to 0,
                    "active" to voucher.active,
                )
            ).await()
        } else {
            col.document(voucher.id).update(
                mapOf(
                    "code" to voucher.code,
                    "type" to voucher.type.name,
                    "value" to voucher.value,
                    "minOrderAmount" to voucher.minOrderAmount,
                    "validFrom" to voucher.validFrom,
                    "validTo" to voucher.validTo,
                    "maxUses" to voucher.maxUses,
                    "active" to voucher.active,
                )
            ).await()
        }
    }
}

private fun com.google.firebase.firestore.DocumentSnapshot.toStore(): Store? = runCatching {
    Store(
        id = id,
        ownerId = getString("ownerId")!!,
        name = getString("name").orEmpty(),
        address = getString("address").orEmpty(),
        status = getString("status") ?: "OPEN",
        fallbackPerKmFee = getLong("fallbackPerKmFee") ?: 5000,
        lat = getDouble("lat") ?: 21.0285,
        lng = getDouble("lng") ?: 105.8542,
        busyUntil = getLong("busyUntil") ?: 0L,
        weeklySchedule = getString("weeklySchedule") ?: "07:00 - 21:00",
        customSchedules = getString("customSchedules").orEmpty(),
    )
}.getOrNull()

private fun com.google.firebase.firestore.DocumentSnapshot.toMenuItem(storeId: String): MenuItem? = runCatching {
    MenuItem(
        id = id,
        storeId = storeId,
        name = getString("name").orEmpty(),
        description = getString("description").orEmpty(),
        basePrice = getLong("basePrice") ?: 0,
        imageAsset = getString("imageAsset").orEmpty(),
        available = getBoolean("available") ?: true,
        categoryId = getString("categoryId").orEmpty(),
    )
}.getOrNull()

/** Per-user cart (design §7.1 users/{uid}/cartItems). */
class FirestoreCartRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : CartRepository {
    private fun col(userId: String) = db.collection("users").document(userId).collection("cartItems")

    override fun cart(userId: String): Flow<List<CartItem>> = callbackFlow {
        if (userId.isBlank()) { trySend(emptyList()); awaitClose {}; return@callbackFlow }
        val registration = col(userId).addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) trySend(emptyList())
            else trySend(snapshot.documents.mapNotNull { doc ->
                runCatching { doc.toObject(CartItemDto::class.java)?.toDomain(doc.id) }.getOrNull()
            })
        }
        awaitClose { registration.remove() }
    }

    override suspend fun add(item: CartItem): Result<Unit> = runCatching {
        val docRef = if (item.id.isBlank()) col(item.userId).document() else col(item.userId).document(item.id)
        docRef.set(CartItemDto.from(item.copy(id = docRef.id))).await()
    }

    override suspend fun updateQuantity(cartItemId: String, userId: String, quantity: Int): Result<Unit> = runCatching {
        if (quantity <= 0) {
            col(userId).document(cartItemId).delete().await()
            return@runCatching
        }
        val snap = col(userId).document(cartItemId).get().await()
        val dto = snap.toObject(CartItemDto::class.java) ?: return@runCatching
        val unit = dto.basePrice + dto.selectedOptions.sumOf { it.extraPrice }
        col(userId).document(cartItemId).update(mapOf("quantity" to quantity, "linePrice" to unit * quantity)).await()
    }

    override suspend fun remove(cartItemId: String, userId: String): Result<Unit> = runCatching {
        col(userId).document(cartItemId).delete().await()
    }

    override suspend fun clear(userId: String): Result<Unit> = runCatching {
        col(userId).get().await().documents.forEach { it.reference.delete().await() }
    }
}

/**
 * Atomic Order + OrderLines + optional Voucher Redemption transaction matching firestore.rules (§7.3).
 */
class FirestoreOrderRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : OrderRepository {

    override fun ordersForCustomer(userId: String): Flow<List<Order>> = callbackFlow {
        if (userId.isBlank()) { trySend(emptyList()); awaitClose {}; return@callbackFlow }
        val registration = db.collection("orders")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) trySend(emptyList())
                else trySend(
                    snapshot.documents.mapNotNull { doc ->
                        runCatching { doc.toObject(OrderDto::class.java)?.toDomain(doc.id) }.getOrNull()
                    }.sortedByDescending { it.createdAt }
                )
            }
        awaitClose { registration.remove() }
    }

    override fun ordersForStore(storeId: String): Flow<List<Order>> = callbackFlow {
        if (storeId.isBlank()) { trySend(emptyList()); awaitClose {}; return@callbackFlow }
        val registration = db.collection("orders")
            .whereEqualTo("storeId", storeId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) trySend(emptyList())
                else trySend(
                    snapshot.documents.mapNotNull { doc ->
                        runCatching { doc.toObject(OrderDto::class.java)?.toDomain(doc.id) }.getOrNull()
                    }.sortedByDescending { it.createdAt }
                )
            }
        awaitClose { registration.remove() }
    }

    override fun orderLines(orderId: String): Flow<List<OrderLine>> = callbackFlow {
        if (orderId.isBlank()) { trySend(emptyList()); awaitClose {}; return@callbackFlow }
        val registration = db.collection("orders").document(orderId).collection("lines")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) trySend(emptyList())
                else trySend(snapshot.documents.mapNotNull { doc ->
                    runCatching { doc.toObject(OrderLineDto::class.java)?.toDomain(doc.id) }.getOrNull()
                })
            }
        awaitClose { registration.remove() }
    }

    override suspend fun placeOrder(order: Order, lines: List<OrderLine>): Result<Order> = runCatching {
        val now = System.currentTimeMillis()
        val orderRef = if (order.id.isBlank()) db.collection("orders").document() else db.collection("orders").document(order.id)
        val orderId = orderRef.id
        val paymentStatus = if (order.paymentMethod == PaymentMethod.PREPAID_MOCK) PaymentStatus.PAID else PaymentStatus.COD_PENDING

        val placed = order.copy(
            id = orderId,
            orderStatus = OrderStatus.PENDING_STORE,
            shippingStatus = ShippingStatus.NOT_REQUESTED,
            paymentStatus = paymentStatus,
            createdAt = now,
            updatedAt = now,
        )

        db.runTransaction { tx ->
            val vId = placed.voucherId
            if (!vId.isNullOrBlank()) {
                val voucherRef = db.collection("stores").document(placed.storeId)
                    .collection("vouchers").document(vId)
                val voucherSnap = tx.get(voucherRef)
                val voucherDto = voucherSnap.toObject(VoucherDto::class.java)
                    ?: throw IllegalStateException("Voucher không tồn tại")
                val domainVoucher = voucherDto.toDomain(vId, placed.storeId)
                val validation = VoucherValidator.validate(domainVoucher, placed.subtotal, now)
                if (validation is VoucherValidationResult.Invalid) {
                    throw IllegalStateException(validation.reason)
                }
                val redemptionRef = voucherRef.collection("redemptions").document(orderId)
                tx.set(
                    redemptionRef,
                    mapOf(
                        "userId" to placed.userId,
                        "voucherId" to vId,
                        "orderId" to orderId,
                        "storeId" to placed.storeId,
                        "createdAt" to now,
                    ),
                )
                tx.update(
                    voucherRef,
                    mapOf(
                        "usedCount" to voucherDto.usedCount + 1,
                        "lastRedemptionOrderId" to orderId,
                    ),
                )
            }

            val orderMap = mutableMapOf<String, Any>(
                "userId" to placed.userId,
                "storeId" to placed.storeId,
                "storeName" to placed.storeName,
                "customerAddress" to placed.customerAddress,
                "customerLat" to placed.customerLocation.lat,
                "customerLng" to placed.customerLocation.lng,
                "deliveryNote" to placed.deliveryNote,
                "orderStatus" to placed.orderStatus.name,
                "shippingStatus" to placed.shippingStatus.name,
                "paymentMethod" to placed.paymentMethod.name,
                "paymentStatus" to placed.paymentStatus.name,
                "subtotal" to placed.subtotal,
                "discountAmount" to placed.discountAmount,
                "shippingFee" to placed.shippingFee,
                "total" to placed.total,
                "rejectReason" to "",
                "createdAt" to now,
                "updatedAt" to now,
            )
            if (!vId.isNullOrBlank()) {
                orderMap["voucherId"] = vId
                placed.voucherCode?.let { orderMap["voucherCode"] = it }
            }
            tx.set(orderRef, orderMap)

            lines.forEachIndexed { idx, line ->
                val lineId = line.id.ifBlank { "line_${idx + 1}" }
                val lineRef = orderRef.collection("lines").document(lineId)
                tx.set(lineRef, OrderLineDto.from(line.copy(id = lineId, orderId = orderId)))
            }
            null
        }.await()

        placed
    }

    override suspend fun acceptOrder(orderId: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        db.collection("orders").document(orderId).update(
            mapOf("orderStatus" to OrderStatus.PREPARING.name, "updatedAt" to now)
        ).await()
    }

    override suspend fun markOrderReady(orderId: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        db.collection("orders").document(orderId).update(
            mapOf("orderStatus" to OrderStatus.READY.name, "updatedAt" to now)
        ).await()
    }

    override suspend fun rejectOrder(orderId: String, reason: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val ref = db.collection("orders").document(orderId)
        val snap = ref.get().await()
        val paymentMethod = snap.getString("paymentMethod") ?: PaymentMethod.COD.name
        val paymentStatus = snap.getString("paymentStatus") ?: PaymentStatus.COD_PENDING.name

        ref.update(
            mapOf(
                "orderStatus" to OrderStatus.REJECTED.name,
                "rejectReason" to reason,
                "updatedAt" to now,
            )
        ).await()

        // Refund rule (§7.3 P0-E): only PREPAID_MOCK + PAID orders can be refunded.
        if (paymentMethod == PaymentMethod.PREPAID_MOCK.name && paymentStatus == PaymentStatus.PAID.name) {
            ref.update(
                mapOf(
                    "paymentStatus" to PaymentStatus.REFUNDED.name,
                    "refundedAt" to now,
                    "updatedAt" to now,
                )
            ).await()
        }
    }

    override suspend fun requestShipper(orderId: String): Result<Unit> = runCatching {
        db.collection("orders").document(orderId).update(
            mapOf(
                "shippingStatus" to ShippingStatus.SEARCHING_DRIVER.name,
                "updatedAt" to System.currentTimeMillis(),
            )
        ).await()
    }

    override suspend fun assignDriver(orderId: String, driver: DriverInfo): Result<Unit> = runCatching {
        db.collection("orders").document(orderId).update(
            mapOf(
                "shippingStatus" to ShippingStatus.DRIVER_ASSIGNED.name,
                "driver" to mapOf(
                    "name" to driver.name,
                    "phone" to driver.phone,
                    "plateNumber" to driver.plateNumber,
                ),
                "updatedAt" to System.currentTimeMillis(),
            )
        ).await()
    }

    override suspend fun updateShippingProgress(orderId: String, nextStatus: ShippingStatus): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val updates = mutableMapOf<String, Any>(
            "shippingStatus" to nextStatus.name,
            "updatedAt" to now,
        )
        if (nextStatus == ShippingStatus.DELIVERED) {
            updates["orderStatus"] = OrderStatus.COMPLETED.name
        }
        db.collection("orders").document(orderId).update(updates).await()
    }

    override suspend fun failShipping(orderId: String): Result<Unit> = runCatching {
        db.collection("orders").document(orderId).update(
            mapOf(
                "shippingStatus" to ShippingStatus.FAILED.name,
                "updatedAt" to System.currentTimeMillis(),
            )
        ).await()
    }
}

class FirestoreRatingRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : RatingRepository {
    override fun ratingForOrder(orderId: String): Flow<Rating?> = callbackFlow {
        if (orderId.isBlank()) { trySend(null); awaitClose {}; return@callbackFlow }
        val reg = db.collection("ratings").document(orderId).addSnapshotListener { snap, err ->
            if (err != null || snap == null || !snap.exists()) trySend(null)
            else trySend(
                Rating(
                    orderId = snap.id,
                    userId = snap.getString("userId").orEmpty(),
                    storeId = snap.getString("storeId").orEmpty(),
                    stars = (snap.getLong("stars") ?: 5L).toInt(),
                    comment = snap.getString("comment").orEmpty(),
                    createdAt = snap.getLong("createdAt") ?: 0L,
                )
            )
        }
        awaitClose { reg.remove() }
    }

    override suspend fun submitRating(rating: Rating): Result<Unit> = runCatching {
        val now = if (rating.createdAt > 0) rating.createdAt else System.currentTimeMillis()
        db.collection("ratings").document(rating.orderId).set(
            mapOf(
                "orderId" to rating.orderId,
                "userId" to rating.userId,
                "storeId" to rating.storeId,
                "stars" to rating.stars.coerceIn(1, 5),
                "comment" to rating.comment,
                "createdAt" to now,
            )
        ).await()
    }
}
