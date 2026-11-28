package com.d2cfood.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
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
import com.d2cfood.app.ui.*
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

    private val mapRepository: MapRepository = DefaultMapRepository()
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
            var forceDemoMode by remember { mutableStateOf(!useFirebase) }

            val authRepository: AuthRepository = remember(forceDemoMode) {
                if (!forceDemoMode) FirebaseAuthRepository() else DemoAuthRepository()
            }
            val storeRepository: StoreRepository = remember(forceDemoMode) {
                if (!forceDemoMode) FirestoreStoreRepository() else DemoStoreRepository()
            }
            val cartRepository: CartRepository = remember(forceDemoMode) {
                if (!forceDemoMode) FirestoreCartRepository() else DemoCartRepository()
            }
            val orderRepository: OrderRepository = remember(forceDemoMode) {
                if (!forceDemoMode) FirestoreOrderRepository() else DemoOrderRepository()
            }
            val ratingRepository: RatingRepository = remember(forceDemoMode) {
                if (!forceDemoMode) FirestoreRatingRepository() else DemoRatingRepository()
            }
            val shippingProvider = remember(orderRepository) { MockShippingProvider(orderRepository) }

            D2CFoodTheme {
                D2CFoodApp(
                    authRepository = authRepository,
                    storeRepository = storeRepository,
                    cartRepository = cartRepository,
                    orderRepository = orderRepository,
                    ratingRepository = ratingRepository,
                    mapRepository = mapRepository,
                    shippingProvider = shippingProvider,
                    notificationHelper = notificationHelper,
                    isDemoMode = forceDemoMode,
                    onEnableDemoMode = { forceDemoMode = true },
                )
            }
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
    isDemoMode: Boolean = false,
    onEnableDemoMode: () -> Unit = {},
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
                    "${o.customerAddress} • Tổng ${formatVnd(o.total)}",
                    o.id.hashCode(),
                )
            }
        }
    }

    if (user == null) {
        LoginScreen(
            authRepository = authRepository,
            isDemoMode = isDemoMode,
            onEnableDemoMode = onEnableDemoMode,
        )
    } else {
        Scaffold(
            containerColor = D2CColors.Background,
            topBar = {
                Surface(
                    color = D2CColors.Surface,
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(D2CColors.Primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Restaurant, null, tint = D2CColors.OnPrimary)
                                }
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            "D2C Food",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = D2CColors.OnSurface,
                                        )
                                        if (isDemoMode) {
                                            StatusPill("DEMO", D2CColors.AmberBg, D2CColors.AmberText)
                                        }
                                    }
                                    Text(
                                        "${user.name.ifBlank { user.email }} • ${if (ownerMode) "Chủ quán" else "Khách hàng"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = D2CColors.OnSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (role == Role.STORE_OWNER) {
                                    FilledTonalButton(
                                        onClick = { ownerMode = !ownerMode },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Icon(Icons.Rounded.SwapHoriz, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (ownerMode) "Khách" else "Chủ quán",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                IconButton(onClick = { scope.launch { authRepository.signOut() } }) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, "Đăng xuất", tint = D2CColors.OnSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!ownerMode) {
                    val totalQty = cartItems.sumOf { it.quantity }
                    val cartSubtotal = cartItems.sumOf { it.linePrice }
                    Surface(
                        color = D2CColors.Surface,
                        shadowElevation = 8.dp,
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { showOrders = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Rounded.ReceiptLong, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Đơn (${myOrders.size})", fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = { showCart = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1.4f).height(48.dp),
                            ) {
                                Icon(Icons.Rounded.ShoppingBag, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                val label = if (totalQty > 0) "Giỏ ($totalQty) • ${formatVnd(cartSubtotal)}" else "Giỏ hàng (0)"
                                Text(label, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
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
                    if (selectedStore == null) {
                        Column(Modifier.fillMaxSize()) {
                            SectionHeader("Khám phá quán ngon", Icons.Rounded.Storefront)
                            Spacer(Modifier.height(10.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(stores, key = { it.id }) { store ->
                                    ElevatedCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedStore = store },
                                        shape = RoundedCornerShape(18.dp),
                                        colors = CardDefaults.elevatedCardColors(containerColor = D2CColors.Surface),
                                        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(64.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(D2CColors.PrimaryContainer),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Storefront,
                                                    null,
                                                    tint = D2CColors.Primary,
                                                    modifier = Modifier.size(32.dp),
                                                )
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    Text(
                                                        store.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    StoreStatusPill(store.status)
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Rounded.LocationOn, null, tint = D2CColors.Primary, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        store.address,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = D2CColors.OnSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                if (store.weeklySchedule.isNotBlank()) {
                                                    Spacer(Modifier.height(2.dp))
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Rounded.Schedule, null, tint = D2CColors.OnSurfaceVariant, modifier = Modifier.size(14.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            store.weeklySchedule,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = D2CColors.OnSurfaceVariant,
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            FilledTonalButton(
                                                onClick = { selectedStore = store },
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Text("Menu", fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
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

@Composable
fun LoginScreen(
    authRepository: AuthRepository,
    isDemoMode: Boolean = false,
    onEnableDemoMode: () -> Unit = {},
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = D2CColors.Background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(D2CColors.Primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restaurant,
                    contentDescription = null,
                    tint = D2CColors.OnPrimary,
                    modifier = Modifier.size(40.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "D2C Food",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = D2CColors.OnSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Đặt món trực tiếp từ quán • Giao nhanh tận nơi",
                style = MaterialTheme.typography.bodyMedium,
                color = D2CColors.OnSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))

            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = D2CColors.Surface),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("Đăng nhập", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        leadingIcon = { Icon(Icons.Rounded.Email, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Mật khẩu") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Hiện/ẩn mật khẩu",
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))

                    Button(
                        enabled = !busy && email.isNotBlank() && password.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        onClick = {
                            busy = true
                            error = null
                            scope.launch {
                                val result = authRepository.signIn(email, password)
                                result.exceptionOrNull()?.let { failure -> error = "Đăng nhập thất bại: ${failure.message}" }
                                busy = false
                            }
                        },
                    ) {
                        Text("Đăng nhập", fontWeight = FontWeight.Bold)
                    }

                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = D2CColors.Outline.copy(alpha = 0.6f))
                    Spacer(Modifier.height(14.dp))

                    Text("Chưa có tài khoản? Đăng ký (Khách hàng)", style = MaterialTheme.typography.labelLarge, color = D2CColors.OnSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Tên của bạn") },
                        leadingIcon = { Icon(Icons.Rounded.Person, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        enabled = !busy && email.isNotBlank() && password.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        onClick = {
                            busy = true
                            error = null
                            scope.launch {
                                val result = authRepository.register(email, password, name)
                                result.exceptionOrNull()?.let { failure -> error = "Đăng ký thất bại: ${failure.message}" }
                                busy = false
                            }
                        },
                    ) {
                        Text("Đăng ký tài khoản mới", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (!isDemoMode) {
                Spacer(Modifier.height(14.dp))
                FilledTonalButton(
                    onClick = onEnableDemoMode,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Dùng thử chế độ Demo (Không cần Firebase)", fontWeight = FontWeight.SemiBold)
                }
            } else {
                Spacer(Modifier.height(12.dp))
                StatusPill("Đang ở chế độ Demo — nhập email/mật khẩu bất kỳ", D2CColors.AmberBg, D2CColors.AmberText)
            }

            if (busy) {
                Spacer(Modifier.height(12.dp))
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
            error?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(message, color = D2CColors.Error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
