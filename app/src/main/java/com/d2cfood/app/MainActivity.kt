package com.d2cfood.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.d2cfood.app.data.AuthRepository
import com.d2cfood.app.data.CartRepository
import com.d2cfood.app.data.DefaultMapRepository
import com.d2cfood.app.data.MapRepository
import com.d2cfood.app.data.MockShippingProvider
import com.d2cfood.app.data.OrderRepository
import com.d2cfood.app.data.RatingRepository
import com.d2cfood.app.data.StoreRepository
import com.d2cfood.app.data.demo.DemoAuthRepository
import com.d2cfood.app.data.demo.DemoCartRepository
import com.d2cfood.app.data.demo.DemoOrderRepository
import com.d2cfood.app.data.demo.DemoRatingRepository
import com.d2cfood.app.data.demo.DemoStoreRepository
import com.d2cfood.app.data.firebase.FirebaseAuthRepository
import com.d2cfood.app.data.firebase.FirestoreCartRepository
import com.d2cfood.app.data.firebase.FirestoreOrderRepository
import com.d2cfood.app.data.firebase.FirestoreRatingRepository
import com.d2cfood.app.data.firebase.FirestoreStoreRepository
import com.d2cfood.app.domain.*
import com.d2cfood.app.ui.CartDialog
import com.d2cfood.app.ui.CheckoutDialog
import com.d2cfood.app.ui.CustomerOrdersDialog
import com.d2cfood.app.ui.ItemCustomizeDialog
import com.d2cfood.app.ui.NotificationHelper
import com.d2cfood.app.ui.StoreMenuSection
import com.d2cfood.app.ui.StoreOwnerDashboard
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val useFirebase: Boolean = hasFirebaseApp()

    private fun hasFirebaseApp(): Boolean = try {
        FirebaseApp.getApps(this).isNotEmpty()
    } catch (_: Throwable) {
        false
    }

    private val authRepository: AuthRepository =
        if (useFirebase) FirebaseAuthRepository() else DemoAuthRepository()
    private val storeRepository: StoreRepository =
        if (useFirebase) FirestoreStoreRepository() else DemoStoreRepository()
    private val cartRepository: CartRepository =
        if (useFirebase) FirestoreCartRepository() else DemoCartRepository()
    private val orderRepository: OrderRepository =
        if (useFirebase) FirestoreOrderRepository() else DemoOrderRepository()
    private val ratingRepository: RatingRepository =
        if (useFirebase) FirestoreRatingRepository() else DemoRatingRepository()
    private val mapRepository: MapRepository = DefaultMapRepository()
    private val shippingProvider: MockShippingProvider by lazy { MockShippingProvider(orderRepository) }
    private lateinit var notificationHelper: NotificationHelper

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Best-effort runtime permission on API 33+ */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notificationHelper = NotificationHelper(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            D2CFoodApp(
                authRepository = authRepository,
                storeRepository = storeRepository,
                cartRepository = cartRepository,
                orderRepository = orderRepository,
                ratingRepository = ratingRepository,
                mapRepository = mapRepository,
                shippingProvider = shippingProvider,
                notificationHelper = notificationHelper,
            )
        }
    }
}

@Composable
fun D2CFoodApp(
    authRepository: AuthRepository,
    storeRepository: StoreRepository,
    cartRepository: CartRepository,
    orderRepository: OrderRepository,
    ratingRepository: RatingRepository,
    mapRepository: MapRepository,
    shippingProvider: MockShippingProvider,
    notificationHelper: NotificationHelper,
) {
    val user = authRepository.currentUser().collectAsState(null).value
    val role = if (user != null && user.roles.contains(Role.STORE_OWNER)) Role.STORE_OWNER else Role.CUSTOMER
    val stores = storeRepository.stores().collectAsState(emptyList()).value
    var selectedStore by remember { mutableStateOf<Store?>(null) }

    val selectedStoreId = selectedStore?.id ?: ""
    val categories = storeRepository.categories(selectedStoreId).collectAsState(emptyList()).value
    val menu = storeRepository.menu(selectedStoreId).collectAsState(emptyList()).value
    val activeStoreIdForCart = selectedStoreId.ifBlank { stores.firstOrNull()?.id ?: "" }
    val vouchers = storeRepository.vouchers(activeStoreIdForCart).collectAsState(emptyList()).value

    val scope = rememberCoroutineScope()
    var showCart by remember { mutableStateOf(false) }
    var showOrders by remember { mutableStateOf(false) }
    var checkoutState by remember { mutableStateOf<Pair<Voucher?, Long>?>(null) }
    var checkoutBusy by remember { mutableStateOf(false) }
    var checkoutError by remember { mutableStateOf<String?>(null) }
    var customizeItem by remember { mutableStateOf<MenuItem?>(null) }

    val uid = user?.uid ?: ""
    val cartItems = if (uid.isNotBlank()) cartRepository.cart(uid).collectAsState(emptyList()).value else emptyList()
    val myOrders = if (uid.isNotBlank()) orderRepository.ordersForCustomer(uid).collectAsState(emptyList()).value else emptyList()

    var ownerMode by remember(role) { mutableStateOf(role == Role.STORE_OWNER) }
    val ownedStore = stores.firstOrNull { it.ownerId == uid } ?: stores.firstOrNull()
    val ownedStoreId = ownedStore?.id ?: ""
    val storeOrders = if (role == Role.STORE_OWNER && ownedStoreId.isNotBlank()) {
        orderRepository.ordersForStore(ownedStoreId).collectAsState(emptyList()).value
    } else emptyList()
    val ownerCategories = if (role == Role.STORE_OWNER && ownedStoreId.isNotBlank()) {
        storeRepository.categories(ownedStoreId).collectAsState(emptyList()).value
    } else emptyList()
    val ownerMenu = if (role == Role.STORE_OWNER && ownedStoreId.isNotBlank()) {
        storeRepository.menu(ownedStoreId).collectAsState(emptyList()).value
    } else emptyList()
    val ownerVouchers = if (role == Role.STORE_OWNER && ownedStoreId.isNotBlank()) {
        storeRepository.vouchers(ownedStoreId).collectAsState(emptyList()).value
    } else emptyList()

    // Watch customer order state transitions and fire local notifications.
    val lastCustomerStates = remember { mutableStateMapOf<String, Pair<OrderStatus, ShippingStatus>>() }
    LaunchedEffect(myOrders) {
        myOrders.forEach { o ->
            val prev = lastCustomerStates[o.id]
            val curr = o.orderStatus to o.shippingStatus
            if (prev != null && prev != curr) {
                val msg = when {
                    prev.first != o.orderStatus && o.orderStatus == OrderStatus.PREPARING ->
                        "Quán đang chuẩn bị món cho đơn #${o.id.take(8)}"
                    prev.first != o.orderStatus && o.orderStatus == OrderStatus.REJECTED ->
                        "Đơn #${o.id.take(8)} bị từ chối: ${o.rejectReason}"
                    prev.second != o.shippingStatus ->
                        "Đơn #${o.id.take(8)}: ${ShippingLifecycle.label(o.shippingStatus)}"
                    else -> null
                }
                msg?.let { notificationHelper.notifyCustomer("Cập nhật đơn hàng", it, o.id.hashCode()) }
            }
            lastCustomerStates[o.id] = curr
        }
    }

    // Watch incoming store orders for STORE_OWNER.
    val seenStoreOrderIds = remember { mutableSetOf<String>() }
    LaunchedEffect(storeOrders) {
        storeOrders.forEach { o ->
            if (seenStoreOrderIds.add(o.id) && o.orderStatus == OrderStatus.PENDING_STORE) {
                notificationHelper.notifyStore(
                    "Đơn hàng mới #${o.id.take(8)}",
                    "${o.customerAddress} • Tổng ${o.total}đ",
                    o.id.hashCode(),
                )
            }
        }
    }

    MaterialTheme {
        if (user == null) {
            LoginScreen(authRepository)
        } else {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Text("D2C Food", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(4.dp))
                Text("Chào ${user.name.ifBlank { user.email }} — role: ${role.name}")
                Row {
                    TextButton(onClick = { scope.launch { authRepository.signOut() } }) { Text("Đăng xuất") }
                    if (role == Role.STORE_OWNER) {
                        TextButton(onClick = { ownerMode = !ownerMode }) {
                            Text(if (ownerMode) "Sang Khách hàng" else "Sang Chủ quán")
                        }
                    }
                    if (!ownerMode) {
                        TextButton(onClick = { showCart = true }) {
                            val totalQty = cartItems.sumOf { it.quantity }
                            Text("Giỏ ($totalQty)")
                        }
                        TextButton(onClick = { showOrders = true }) {
                            Text("Đơn (${myOrders.size})")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))

                if (ownerMode && role == Role.STORE_OWNER && ownedStore != null) {
                    StoreOwnerDashboard(
                        store = ownedStore,
                        categories = ownerCategories,
                        menu = ownerMenu,
                        vouchers = ownerVouchers,
                        orders = storeOrders,
                        orderRepository = orderRepository,
                        storeRepository = storeRepository,
                        shippingProvider = shippingProvider,
                        mapRepository = mapRepository,
                    )
                } else {
                    Text("Chế độ Khách hàng: duyệt Store & Menu", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))

                    if (selectedStore == null) {
                        LazyColumn {
                            items(stores, key = { it.id }) { store ->
                                ListItem(
                                    headlineContent = { Text(store.name) },
                                    supportingContent = { Text("${store.address} • ${store.status}") },
                                    trailingContent = {
                                        TextButton(onClick = { selectedStore = store }) { Text("Xem menu") }
                                    },
                                )
                                HorizontalDivider()
                            }
                        }
                    } else {
                        StoreMenuSection(
                            store = selectedStore!!,
                            categories = categories,
                            menu = menu,
                            onBack = { selectedStore = null },
                            onSelectItem = { customizeItem = it },
                        )
                    }
                }
            }
        }

        customizeItem?.let { item ->
            val storeId = selectedStore?.id ?: item.storeId
            val groups = storeRepository.optionGroups(storeId, item.id).collectAsState(emptyList()).value
            ItemCustomizeDialog(
                item = item,
                groups = groups,
                onDismiss = { customizeItem = null },
                onAdd = { selectedOpts, qty, note ->
                    val unit = (item.basePrice + selectedOpts.sumOf { it.extraPrice }).coerceAtLeast(0)
                    val cartItem = CartItem(
                        id = "",
                        userId = uid,
                        storeId = storeId,
                        menuItemId = item.id,
                        itemName = item.name,
                        basePrice = item.basePrice,
                        quantity = qty,
                        selectedOptions = selectedOpts,
                        note = note,
                        linePrice = unit * qty,
                    )
                    scope.launch {
                        if (cartItems.any { it.storeId != storeId }) {
                            cartRepository.clear(uid)
                        }
                        cartRepository.add(cartItem)
                    }
                    customizeItem = null
                },
            )
        }

        if (showCart) {
            CartDialog(
                items = cartItems,
                vouchers = vouchers,
                onDismiss = { showCart = false },
                onUpdateQty = { id, q -> scope.launch { cartRepository.updateQuantity(id, uid, q) } },
                onRemove = { id -> scope.launch { cartRepository.remove(id, uid) } },
                onClear = { scope.launch { cartRepository.clear(uid) } },
                onCheckout = { voucher, discount ->
                    showCart = false
                    checkoutError = null
                    checkoutState = voucher to discount
                },
            )
        }

        checkoutState?.let { (appliedVoucher, discountAmount) ->
            val cartStoreId = cartItems.firstOrNull()?.storeId ?: ""
            val checkoutStore = stores.firstOrNull { it.id == cartStoreId }
                ?: selectedStore
                ?: Store(cartStoreId, cartStoreId, "Cửa hàng", "")
            CheckoutDialog(
                store = checkoutStore,
                items = cartItems,
                appliedVoucher = appliedVoucher,
                discountAmount = discountAmount,
                busy = checkoutBusy,
                error = checkoutError,
                onDismiss = { if (!checkoutBusy) checkoutState = null },
                onPlaceOrder = { address, location, deliveryNote, paymentMethod, _, orderQuote ->
                    checkoutBusy = true
                    checkoutError = null
                    scope.launch {
                        val order = Order(
                            id = "",
                            userId = uid,
                            storeId = checkoutStore.id,
                            storeName = checkoutStore.name,
                            customerAddress = address,
                            customerLocation = location,
                            deliveryNote = deliveryNote,
                            paymentMethod = paymentMethod,
                            subtotal = orderQuote.subtotal,
                            discountAmount = orderQuote.discountAmount,
                            shippingFee = orderQuote.shippingFee,
                            total = orderQuote.total,
                            voucherId = appliedVoucher?.id,
                            voucherCode = appliedVoucher?.code,
                        )
                        val lines = cartItems.map { c ->
                            OrderLine(
                                id = "",
                                orderId = "",
                                menuItemId = c.menuItemId,
                                itemName = c.itemName,
                                basePrice = c.basePrice,
                                quantity = c.quantity,
                                selectedOptions = c.selectedOptions,
                                note = c.note,
                                linePrice = c.linePrice,
                            )
                        }
                        val result = orderRepository.placeOrder(order, lines)
                        checkoutBusy = false
                        result.onSuccess {
                            cartRepository.clear(uid)
                            checkoutState = null
                            showOrders = true
                        }.onFailure { err ->
                            checkoutError = "Đặt hàng thất bại: ${err.message}"
                        }
                    }
                },
            )
        }

        if (showOrders) {
            CustomerOrdersDialog(
                orders = myOrders,
                stores = stores,
                mapRepository = mapRepository,
                ratingRepository = ratingRepository,
                onReorder = { oldOrder ->
                    scope.launch {
                        val oldLines = orderRepository.orderLines(oldOrder.id).first()
                        cartRepository.clear(uid)
                        oldLines.forEach { line ->
                            cartRepository.add(
                                CartItem(
                                    id = "",
                                    userId = uid,
                                    storeId = oldOrder.storeId,
                                    menuItemId = line.menuItemId,
                                    itemName = line.itemName,
                                    basePrice = line.basePrice,
                                    quantity = line.quantity,
                                    selectedOptions = line.selectedOptions,
                                    note = line.note,
                                    linePrice = line.linePrice,
                                )
                            )
                        }
                        showOrders = false
                        showCart = true
                    }
                },
                onDismiss = { showOrders = false },
            )
        }
    }
}

@Composable
fun LoginScreen(authRepository: AuthRepository) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Text("D2C Food", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Đăng nhập bằng Email/Password (Firebase Auth)\n" +
                "Đăng ký mới sẽ tạo hồ sơ CUSTOMER; STORE_OWNER do Admin cấp.",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Mật khẩu") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
        )
        Spacer(Modifier.height(16.dp))

        Button(
            enabled = !busy && email.isNotBlank() && password.isNotBlank(),
            onClick = {
                busy = true
                error = null
                scope.launch {
                    val result = authRepository.signIn(email, password)
                    result.exceptionOrNull()?.let { failure -> error = "Đăng nhập thất bại: ${failure.message}" }
                    busy = false
                }
            },
        ) { Text("Đăng nhập") }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên (chỉ khi đăng ký)") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            enabled = !busy && email.isNotBlank() && password.isNotBlank(),
            onClick = {
                busy = true
                error = null
                scope.launch {
                    val result = authRepository.register(email, password, name)
                    result.exceptionOrNull()?.let { failure -> error = "Đăng ký thất bại: ${failure.message}" }
                    busy = false
                }
            },
        ) { Text("Đăng ký") }

        if (busy) { Spacer(Modifier.height(8.dp)); Text("Đang xử lý…", style = MaterialTheme.typography.bodySmall) }
        error?.let { message -> Spacer(Modifier.height(8.dp)); Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}
