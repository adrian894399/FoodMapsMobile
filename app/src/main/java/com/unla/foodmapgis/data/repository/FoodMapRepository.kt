package com.unla.foodmapgis.data.repository

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.GeoPoint
import com.google.firebase.firestore.PersistentCacheSettings
import com.unla.foodmapgis.data.local.LocalStorage
import com.unla.foodmapgis.data.local.SecurityUtils
import com.unla.foodmapgis.data.model.CartItem
import com.unla.foodmapgis.data.model.Courier
import com.unla.foodmapgis.data.model.DeliveryLocation
import com.unla.foodmapgis.data.model.Food
import com.unla.foodmapgis.data.model.Order
import com.unla.foodmapgis.data.model.OrderDetail
import com.unla.foodmapgis.data.model.OrderStatus
import com.unla.foodmapgis.data.model.Restaurant
import com.unla.foodmapgis.data.model.User
import com.unla.foodmapgis.data.model.UserRole
import com.unla.foodmapgis.data.remote.RemoteApiClient
import com.unla.foodmapgis.data.remote.ServerSnapshot
import com.unla.foodmapgis.data.seed.SeedData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Repository terpadu 7 koleksi + Sinkronisasi Real-Time (SSE) dengan Web Admin FoodMapGIS.
 *
 * Mendukung 3 lapis secara otomatis:
 * 1. Real-Time Web Admin Backend (Node.js + SQLite + SSE /api/events) untuk persetujuan produk,
 *    blokir/buka blokir seller, dan pemantauan titik jualan GIS secara langsung.
 * 2. Cloud Firestore + Firebase Auth (otomatis aktif bila app/google-services.json tersedia).
 * 3. Local Persistent Cache & Offline Queue (tetap berjalan normal saat offline/server mati).
 */
class FoodMapRepository(context: Context) {

    private val local = LocalStorage(context)
    val apiClient = RemoteApiClient()

    private var realtimeJob: Job? = null
    private var realtimeScope: CoroutineScope? = null

    val isFirebaseEnabled: Boolean = try {
        FirebaseApp.getApps(context).isNotEmpty()
    } catch (_: Exception) {
        false
    }

    private val firestore: FirebaseFirestore? = if (isFirebaseEnabled) {
        try {
            FirebaseFirestore.getInstance().apply {
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
            }
        } catch (_: Exception) {
            null
        }
    } else null

    private val firebaseAuth: FirebaseAuth? = if (isFirebaseEnabled) {
        try {
            FirebaseAuth.getInstance()
        } catch (_: Exception) {
            null
        }
    } else null

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _restaurants = MutableStateFlow<List<Restaurant>>(emptyList())
    val restaurants: StateFlow<List<Restaurant>> = _restaurants.asStateFlow()

    private val _foods = MutableStateFlow<List<Food>>(emptyList())
    val foods: StateFlow<List<Food>> = _foods.asStateFlow()

    private val _couriers = MutableStateFlow<List<Courier>>(emptyList())
    val couriers: StateFlow<List<Courier>> = _couriers.asStateFlow()

    private val _orders = MutableStateFlow<List<Order>>(emptyList())
    val orders: StateFlow<List<Order>> = _orders.asStateFlow()

    private val _orderDetails = MutableStateFlow<List<OrderDetail>>(emptyList())
    val orderDetails: StateFlow<List<OrderDetail>> = _orderDetails.asStateFlow()

    private val _deliveryLocations = MutableStateFlow<List<DeliveryLocation>>(emptyList())
    val deliveryLocations: StateFlow<List<DeliveryLocation>> = _deliveryLocations.asStateFlow()

    private val _serverUrl = MutableStateFlow(local.loadServerUrl(RemoteApiClient.DEFAULT_LAN_URL))
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val _isServerConnected = MutableStateFlow(false)
    val isServerConnected: StateFlow<Boolean> = _isServerConnected.asStateFlow()

    private val _realtimeNotification = MutableStateFlow<String?>(null)
    val realtimeNotification: StateFlow<String?> = _realtimeNotification.asStateFlow()

    init {
        ensureSeededLocally()
        loadAllFromLocalCache()
    }

    private fun ensureSeededLocally() {
        val cachedRests = local.loadRestaurants()
        val cachedFoods = local.loadFoods()
        val needsPhotoMigration = cachedRests.any { !it.foto.startsWith("res:") } ||
            cachedFoods.any { !it.foto.startsWith("res:") }

        if (!local.isSeeded() || cachedRests.size < 10 || needsPhotoMigration) {
            val users = local.loadUsers().ifEmpty { SeedData.demoUsers() }
            local.saveUsers(users)
            local.saveRestaurants(SeedData.restaurants())
            local.saveFoods(SeedData.foods())
            local.saveCouriers(SeedData.couriers())
            local.markSeeded()
        }

        // Pastikan akun demo seller (usr_resto) terhubung ke res_01
        val users = local.loadUsers()
        if (users.any { it.userId == "usr_resto" && it.restaurantId.isNullOrBlank() }) {
            local.saveUsers(users.map { u ->
                if (u.userId == "usr_resto") u.copy(restaurantId = "res_01") else u
            })
        }
    }

    private fun loadAllFromLocalCache() {
        _restaurants.value = local.loadRestaurants()
        _foods.value = local.loadFoods()
        _couriers.value = local.loadCouriers()
        _orders.value = local.loadOrders().sortedByDescending { it.tanggal }
        _orderDetails.value = local.loadOrderDetails()
        _deliveryLocations.value = local.loadDeliveryLocations()

        val savedId = local.loadCurrentUserId()
        if (savedId != null) {
            _currentUser.value = local.loadUsers().firstOrNull { it.userId == savedId }
        }
    }

    // =========================================================================
    // REAL-TIME SYNC WITH WEB ADMIN SERVER (SSE + REST)
    // =========================================================================

    fun startRealtimeSync(scope: CoroutineScope) {
        realtimeScope = scope
        realtimeJob?.cancel()
        realtimeJob = scope.launch {
            apiClient.streamRealtimeEvents(
                baseUrlProvider = { _serverUrl.value },
                onConnectionChanged = { connected, activeUrl ->
                    _isServerConnected.value = connected
                    if (connected && activeUrl != _serverUrl.value) {
                        _serverUrl.value = activeUrl
                        local.saveServerUrl(activeUrl)
                    }
                },
                onEvent = { evt ->
                    evt.snapshot?.let { applyServerSnapshot(it) }
                    if (evt.type.isNotBlank() && evt.type != "connected" && evt.message.isNotBlank()) {
                        // Tampilkan notifikasi langsung saat Admin Web melakukan aksi moderasi
                        if (evt.type in setOf(
                                "food_approved", "food_rejected",
                                "seller_approved", "seller_blocked", "seller_unblocked",
                                "seller_location_updated"
                            )
                        ) {
                            _realtimeNotification.value = evt.message
                        }
                    }
                }
            )
        }
    }

    fun clearRealtimeNotification() {
        _realtimeNotification.value = null
    }

    suspend fun updateServerUrlAndReconnect(rawUrl: String): Boolean {
        val normalized = apiClient.normalizeUrl(rawUrl)
        _serverUrl.value = normalized
        local.saveServerUrl(normalized)
        val ok = apiClient.pingHealth(normalized)
        _isServerConnected.value = ok
        if (ok) {
            apiClient.fetchSnapshot(normalized)?.let { applyServerSnapshot(it) }
        }
        realtimeScope?.let { startRealtimeSync(it) }
        return ok
    }

    suspend fun refreshFromAdminServer(): Boolean {
        val reachable = apiClient.discoverReachableUrl(_serverUrl.value) ?: return false
        _serverUrl.value = reachable
        local.saveServerUrl(reachable)
        val snap = apiClient.fetchSnapshot(reachable) ?: return false
        _isServerConnected.value = true
        applyServerSnapshot(snap)
        return true
    }

    private fun applyServerSnapshot(snap: ServerSnapshot) {
        if (snap.restaurants.isNotEmpty()) {
            _restaurants.value = snap.restaurants
            local.saveRestaurants(snap.restaurants)
        }
        if (snap.foods.isNotEmpty()) {
            _foods.value = snap.foods
            local.saveFoods(snap.foods)
        }
        if (snap.couriers.isNotEmpty()) {
            _couriers.value = snap.couriers
            local.saveCouriers(snap.couriers)
        }

        // Pertahankan antrean pesanan lokal offline yang belum tersinkronisasi
        val localPending = _orders.value.filter { it.isPendingSync }
        val remoteIds = snap.orders.map { it.orderId }.toSet()
        val mergedOrders = (localPending.filterNot { it.orderId in remoteIds } + snap.orders)
            .sortedByDescending { it.tanggal }
        _orders.value = mergedOrders
        local.saveOrders(mergedOrders)

        if (snap.orderDetails.isNotEmpty()) {
            val localDetailIds = snap.orderDetails.map { it.detailId }.toSet()
            val mergedDetails = _orderDetails.value.filterNot { it.detailId in localDetailIds } + snap.orderDetails
            _orderDetails.value = mergedDetails
            local.saveOrderDetails(mergedDetails)
        }

        if (snap.deliveryLocations.isNotEmpty()) {
            _deliveryLocations.value = snap.deliveryLocations.takeLast(120)
            local.saveDeliveryLocations(_deliveryLocations.value)
        }
    }

    /** Sinkronisasi awal ke Cloud Firestore (hanya berjalan bila google-services.json tersedia). */
    suspend fun syncSeedToFirestoreIfAvailable() {
        val db = firestore ?: return
        try {
            val snap = db.collection("restaurants").limit(1).get().await()
            if (snap.isEmpty) {
                SeedData.restaurants().forEach { r ->
                    db.collection("restaurants").document(r.restaurantId).set(
                        mapOf(
                            "restaurant_id" to r.restaurantId,
                            "nama" to r.nama,
                            "alamat" to r.alamat,
                            "kategori" to r.kategori,
                            "spesialisasi" to r.spesialisasi,
                            "lokasi" to GeoPoint(r.latitude, r.longitude),
                            "foto" to r.foto,
                            "rating" to r.rating,
                            "jam_buka" to r.jamBuka,
                            "harga_mulai" to r.hargaMulai
                        )
                    ).await()
                }
            }
        } catch (_: Exception) {
        }
    }

    // =========================================================================
    // SELLER ACTIONS (Mobile Seller → Real-Time ke Web Admin)
    // =========================================================================

    suspend fun submitSellerFood(
        restaurantId: String,
        namaMakanan: String,
        harga: Int,
        kategoriMenu: String,
        deskripsi: String,
        foto: String
    ): Result<Food> {
        val rest = getRestaurantById(restaurantId)
            ?: return Result.failure(IllegalArgumentException("Restoran tidak ditemukan."))
        if (rest.isBlocked) {
            return Result.failure(
                IllegalStateException(
                    "Toko Anda diblokir Admin (${rest.blockReason.ifBlank { "Pelanggaran" }}). Tidak bisa mengajukan produk."
                )
            )
        }

        val remote = apiClient.submitSellerFood(
            baseUrl = _serverUrl.value,
            restaurantId = restaurantId,
            namaMakanan = namaMakanan,
            harga = harga,
            kategoriMenu = kategoriMenu,
            deskripsi = deskripsi,
            foto = foto
        )
        remote.onSuccess { created ->
            val updated = listOf(created) + _foods.value.filterNot { it.foodId == created.foodId }
            _foods.value = updated
            local.saveFoods(updated)
            return Result.success(created)
        }.onFailure { err ->
            // Jika server menolak (403 diblokir / 400 validasi), teruskan pesan error asli!
            if (err is IllegalStateException) return Result.failure(err)
        }

        // Fallback lokal bila server belum dinyalakan
        val localFood = Food(
            foodId = "fd_loc_${System.currentTimeMillis().toString().takeLast(5)}",
            restaurantId = restaurantId,
            namaMakanan = namaMakanan.trim(),
            harga = harga,
            foto = foto,
            deskripsi = deskripsi.trim(),
            kategoriMenu = kategoriMenu,
            approvalStatus = "pending",
            submittedAt = System.currentTimeMillis()
        )
        val updated = listOf(localFood) + _foods.value
        _foods.value = updated
        local.saveFoods(updated)
        return Result.success(localFood)
    }

    suspend fun submitNewSellerRestaurant(
        ownerUser: User,
        nama: String,
        alamat: String,
        kategori: String,
        spesialisasi: String,
        latitude: Double,
        longitude: Double,
        foto: String,
        jamBuka: String
    ): Result<Restaurant> {
        val remote = apiClient.submitNewSellerRestaurant(
            baseUrl = _serverUrl.value,
            ownerUserId = ownerUser.userId,
            ownerNama = ownerUser.nama,
            nama = nama,
            alamat = alamat,
            kategori = kategori,
            spesialisasi = spesialisasi,
            latitude = latitude,
            longitude = longitude,
            foto = foto,
            jamBuka = jamBuka
        )
        val newId = remote.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "res_${System.currentTimeMillis().toString().takeLast(6)}"

        val newRest = Restaurant(
            restaurantId = newId,
            nama = nama.trim(),
            alamat = alamat.trim(),
            kategori = kategori,
            spesialisasi = spesialisasi.trim(),
            latitude = latitude,
            longitude = longitude,
            foto = foto,
            rating = 4.8,
            jamBuka = jamBuka.ifBlank { "09.00–21.00" },
            hargaMulai = 15000,
            ownerUserId = ownerUser.userId,
            ownerNama = ownerUser.nama,
            approvalStatus = "pending",
            isBlocked = false,
            updatedAt = System.currentTimeMillis()
        )
        val updated = listOf(newRest) + _restaurants.value.filterNot { it.restaurantId == newId }
        _restaurants.value = updated
        local.saveRestaurants(updated)

        // Kaitkan seller ke toko barunya bila belum punya toko
        if (ownerUser.restaurantId.isNullOrBlank()) {
            cacheSignedInUser(ownerUser.copy(restaurantId = newId))
        }
        return Result.success(newRest)
    }

    suspend fun updateSellerLocation(
        restaurantId: String,
        latitude: Double,
        longitude: Double,
        alamat: String? = null
    ): Result<Boolean> {
        val updated = _restaurants.value.map { r ->
            if (r.restaurantId == restaurantId) {
                r.copy(
                    latitude = latitude,
                    longitude = longitude,
                    alamat = if (!alamat.isNullOrBlank()) alamat else r.alamat,
                    updatedAt = System.currentTimeMillis()
                )
            } else r
        }
        _restaurants.value = updated
        local.saveRestaurants(updated)

        val remote = apiClient.updateSellerLocation(_serverUrl.value, restaurantId, latitude, longitude, alamat)
        return if (remote.isSuccess) Result.success(true) else Result.success(false)
    }

    // =========================================================================
    // AUTH (FR-01 s.d. FR-06)
    // =========================================================================

    suspend fun login(email: String, password: String): Result<User> {
        val cleanEmail = email.trim().lowercase()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(IllegalArgumentException("Format email tidak valid."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Kata sandi minimal 6 karakter."))
        }

        val users = local.loadUsers()
        val found = users.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }
            ?: return Result.failure(IllegalArgumentException("Akun tidak ditemukan. Silakan daftar terlebih dahulu."))

        val hashed = SecurityUtils.sha256(password)
        if (found.passwordHash != hashed) {
            return Result.failure(IllegalArgumentException("Kata sandi salah. Periksa kembali kata sandi kamu."))
        }

        val normalizedUser = if (found.userId == "usr_resto" && found.restaurantId.isNullOrBlank()) {
            found.copy(restaurantId = "res_01")
        } else found

        cacheSignedInUser(normalizedUser)
        return Result.success(normalizedUser)
    }

    suspend fun register(
        nama: String,
        email: String,
        noTelepon: String,
        password: String,
        role: UserRole,
        shopNama: String? = null,
        shopAlamat: String? = null,
        shopKategori: String? = null,
        shopLat: Double? = null,
        shopLng: Double? = null
    ): Result<User> {
        val cleanNama = nama.trim()
        val cleanEmail = email.trim().lowercase()
        val cleanPhone = noTelepon.trim()

        if (cleanNama.length < 2) {
            return Result.failure(IllegalArgumentException("Nama lengkap wajib diisi."))
        }
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(IllegalArgumentException("Format email tidak valid."))
        }
        if (cleanPhone.length < 9) {
            return Result.failure(IllegalArgumentException("Nomor telepon tidak valid."))
        }
        if (password.length < 8) {
            return Result.failure(IllegalArgumentException("Kata sandi lemah (minimal 8 karakter)."))
        }

        val existing = local.loadUsers()
        if (existing.any { it.email.equals(cleanEmail, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("Email sudah terdaftar. Silakan masuk."))
        }

        var uid = "usr_${UUID.randomUUID().toString().take(8)}"
        var linkedRestId: String? = null
        val passwordHash = SecurityUtils.sha256(password)

        val remoteRes = apiClient.registerRemote(
            baseUrl = _serverUrl.value,
            nama = cleanNama,
            email = cleanEmail,
            noTelepon = cleanPhone,
            password = password,
            role = role.key,
            shopNama = shopNama,
            shopAlamat = shopAlamat,
            shopKategori = shopKategori,
            latitude = shopLat,
            longitude = shopLng
        )
        remoteRes.onSuccess { remoteUser ->
            uid = remoteUser.userId
            linkedRestId = remoteUser.restaurantId
        }

        val newUser = User(
            userId = uid,
            nama = cleanNama,
            email = cleanEmail,
            noTelepon = cleanPhone,
            passwordHash = passwordHash,
            role = role.key,
            restaurantId = linkedRestId
        )
        local.saveUsers(existing + newUser)
        cacheSignedInUser(newUser)

        // Jika seller mendaftar dengan toko baru saat offline dari server, simpan lokal juga
        if (role == UserRole.RESTORAN && !shopNama.isNullOrBlank() && linkedRestId == null) {
            submitNewSellerRestaurant(
                ownerUser = newUser,
                nama = shopNama,
                alamat = shopAlamat ?: "Sekitar Kampus UNLA, Bandung",
                kategori = shopKategori ?: "Makanan berat",
                spesialisasi = "Menu Kampus",
                latitude = shopLat ?: SeedData.CAMPUS_LAT,
                longitude = shopLng ?: SeedData.CAMPUS_LNG,
                foto = "res:food_geprek",
                jamBuka = "09.00–21.00"
            )
        }
        return Result.success(_currentUser.value ?: newUser)
    }

    fun switchDemoRole(role: UserRole) {
        val demo = local.loadUsers().firstOrNull { it.roleEnum() == role }
            ?: SeedData.demoUsers().first { it.roleEnum() == role }
        val normalized = if (demo.userId == "usr_resto" && demo.restaurantId.isNullOrBlank()) {
            demo.copy(restaurantId = "res_01")
        } else demo
        cacheSignedInUser(normalized)
    }

    fun logout() {
        try {
            firebaseAuth?.signOut()
        } catch (_: Exception) {
        }
        local.saveCurrentUserId(null)
        _currentUser.value = null
    }

    private fun cacheSignedInUser(user: User) {
        val users = local.loadUsers().filterNot { it.userId == user.userId } + user
        local.saveUsers(users)
        local.saveCurrentUserId(user.userId)
        _currentUser.value = user
    }

    // =========================================================================
    // ORDERS, ORDER DETAILS & DELIVERY LOCATIONS (FR-27 s.d. FR-35)
    // =========================================================================

    suspend fun createOrder(
        user: User,
        restaurant: Restaurant,
        items: List<CartItem>,
        ongkir: Int,
        metodePembayaran: String,
        alamatLabel: String,
        alamatLat: Double,
        alamatLng: Double,
        isOnline: Boolean
    ): Order {
        val courier = _couriers.value.firstOrNull() ?: SeedData.couriers().first()
        val orderNum = 100 + _orders.value.size + 1
        val orderId = "ORD-2026-$orderNum"
        val subtotal = items.sumOf { it.subtotal }
        val total = subtotal + ongkir

        val order = Order(
            orderId = orderId,
            userId = user.userId,
            userName = user.nama,
            restaurantId = restaurant.restaurantId,
            restaurantNama = restaurant.nama,
            courierId = courier.courierId,
            courierNama = courier.nama,
            courierTelepon = courier.nomorTelepon,
            tanggal = System.currentTimeMillis(),
            subtotal = subtotal,
            ongkir = ongkir,
            total = total,
            metodePembayaran = metodePembayaran,
            status = OrderStatus.MENUNGGU.key,
            alamatLabel = alamatLabel,
            alamatLat = alamatLat,
            alamatLng = alamatLng,
            isPendingSync = !isOnline
        )

        val details = items.mapIndexed { idx, cartItem ->
            OrderDetail(
                detailId = "${orderId}_D${idx + 1}",
                orderId = orderId,
                foodId = cartItem.food.foodId,
                namaMakanan = cartItem.food.namaMakanan,
                jumlah = cartItem.quantity,
                harga = cartItem.food.harga
            )
        }

        val updatedOrders = listOf(order) + _orders.value
        val updatedDetails = _orderDetails.value + details
        _orders.value = updatedOrders
        _orderDetails.value = updatedDetails
        local.saveOrders(updatedOrders)
        local.saveOrderDetails(updatedDetails)

        if (isOnline) {
            apiClient.pushOrder(_serverUrl.value, order, details)
            pushOrderToFirestore(order, details)
        }

        return order
    }

    suspend fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        val updated = _orders.value.map { o ->
            if (o.orderId == orderId) o.copy(status = newStatus.key) else o
        }
        _orders.value = updated
        local.saveOrders(updated)

        apiClient.pushOrderStatus(_serverUrl.value, orderId, newStatus.key)
        val db = firestore ?: return
        try {
            db.collection("orders").document(orderId).update("status", newStatus.key).await()
        } catch (_: Exception) {
        }
    }

    suspend fun recordDeliveryLocation(orderId: String, lat: Double, lng: Double): DeliveryLocation {
        val entry = DeliveryLocation(
            deliveryId = "dlv_${System.currentTimeMillis()}",
            orderId = orderId,
            latitude = lat,
            longitude = lng,
            timestamp = System.currentTimeMillis()
        )
        val updated = (_deliveryLocations.value + entry).takeLast(120)
        _deliveryLocations.value = updated
        local.saveDeliveryLocations(updated)

        apiClient.pushDeliveryLocation(_serverUrl.value, entry)
        return entry
    }

    suspend fun syncPendingOfflineOrders(): Int {
        val pending = _orders.value.filter { it.isPendingSync }
        if (pending.isEmpty()) return 0

        pending.forEach { order ->
            val details = _orderDetails.value.filter { it.orderId == order.orderId }
            apiClient.pushOrder(_serverUrl.value, order.copy(isPendingSync = false), details)
            pushOrderToFirestore(order.copy(isPendingSync = false), details)
        }

        val synced = _orders.value.map { o ->
            if (o.isPendingSync) o.copy(isPendingSync = false) else o
        }
        _orders.value = synced
        local.saveOrders(synced)
        return pending.size
    }

    fun getFoodsForRestaurant(restaurantId: String): List<Food> =
        _foods.value.filter { it.restaurantId == restaurantId && it.isApproved() }

    fun getAllFoodsForSeller(restaurantId: String): List<Food> =
        _foods.value.filter { it.restaurantId == restaurantId }

    fun getDetailsForOrder(orderId: String): List<OrderDetail> =
        _orderDetails.value.filter { it.orderId == orderId }

    fun getRestaurantById(restaurantId: String): Restaurant? =
        _restaurants.value.firstOrNull { it.restaurantId == restaurantId }

    private suspend fun pushOrderToFirestore(order: Order, details: List<OrderDetail>) {
        val db = firestore ?: return
        try {
            db.collection("orders").document(order.orderId).set(
                mapOf(
                    "order_id" to order.orderId,
                    "user_id" to order.userId,
                    "restaurant_id" to order.restaurantId,
                    "courier_id" to order.courierId,
                    "tanggal" to order.tanggal,
                    "total" to order.total,
                    "status" to order.status,
                    "alamat_lat" to order.alamatLat,
                    "alamat_lng" to order.alamatLng
                )
            ).await()
            details.forEach { d ->
                db.collection("order_details").document(d.detailId).set(
                    mapOf(
                        "detail_id" to d.detailId,
                        "order_id" to d.orderId,
                        "food_id" to d.foodId,
                        "jumlah" to d.jumlah,
                        "harga" to d.harga
                    )
                ).await()
            }
        } catch (_: Exception) {
        }
    }
}
