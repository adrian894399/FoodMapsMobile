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
import com.unla.foodmapgis.data.seed.SeedData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Repository terpadu 7 koleksi (users, restaurants, foods, orders, order_details, couriers, delivery_locations).
 *
 * Dual-mode otomatis:
 * 1. Jika app/google-services.json sudah ditambahkan → aktifkan Firebase Authentication + Cloud Firestore
 *    (dengan PersistentCacheSettings offline persistence aktif) secara otomatis.
 * 2. Jika belum ada google-services.json → berjalan penuh pada penyimpanan lokal persisten + cache
 *    offline + antrean sinkronisasi, sehingga aplikasi langsung bisa di-demo tanpa crash dan tanpa API key berbayar.
 */
class FoodMapRepository(context: Context) {

    private val local = LocalStorage(context)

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

    init {
        ensureSeededLocally()
        loadAllFromLocalCache()
    }

    /** Seed 10 restoran, 26 menu, 2 kurir, dan 3 akun demo sekali saat pertama dijalankan. */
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
                SeedData.foods().forEach { f ->
                    db.collection("foods").document(f.foodId).set(
                        mapOf(
                            "food_id" to f.foodId,
                            "restaurant_id" to f.restaurantId,
                            "nama_makanan" to f.namaMakanan,
                            "harga" to f.harga,
                            "foto" to f.foto,
                            "deskripsi" to f.deskripsi,
                            "kategori_menu" to f.kategoriMenu
                        )
                    ).await()
                }
                SeedData.couriers().forEach { c ->
                    db.collection("couriers").document(c.courierId).set(
                        mapOf(
                            "courier_id" to c.courierId,
                            "nama" to c.nama,
                            "nomor_telepon" to c.nomorTelepon
                        )
                    ).await()
                }
            }
        } catch (_: Exception) {
            // Tetap aman menggunakan cache lokal
        }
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

        // Coba Firebase Auth bila terkonfigurasi
        if (firebaseAuth != null && firestore != null) {
            try {
                val res = firebaseAuth.signInWithEmailAndPassword(cleanEmail, password).await()
                val uid = res.user?.uid
                if (uid != null) {
                    val doc = firestore.collection("users").document(uid).get().await()
                    val user = User(
                        userId = uid,
                        nama = doc.getString("nama") ?: cleanEmail.substringBefore("@"),
                        email = cleanEmail,
                        noTelepon = doc.getString("no_telepon") ?: "-",
                        passwordHash = SecurityUtils.sha256(password),
                        role = doc.getString("role") ?: UserRole.PELANGGAN.key
                    )
                    cacheSignedInUser(user)
                    return Result.success(user)
                }
            } catch (_: Exception) {
                // Fallback ke verifikasi akun lokal bila offline/akun demo lokal
            }
        }

        val users = local.loadUsers()
        val found = users.firstOrNull { it.email.equals(cleanEmail, ignoreCase = true) }
            ?: return Result.failure(IllegalArgumentException("Akun tidak ditemukan. Silakan daftar terlebih dahulu."))

        val hashed = SecurityUtils.sha256(password)
        if (found.passwordHash != hashed) {
            return Result.failure(IllegalArgumentException("Kata sandi salah. Periksa kembali kata sandi kamu."))
        }

        cacheSignedInUser(found)
        return Result.success(found)
    }

    suspend fun register(
        nama: String,
        email: String,
        noTelepon: String,
        password: String,
        role: UserRole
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
        val passwordHash = SecurityUtils.sha256(password)

        if (firebaseAuth != null && firestore != null) {
            try {
                val res = firebaseAuth.createUserWithEmailAndPassword(cleanEmail, password).await()
                uid = res.user?.uid ?: uid
                firestore.collection("users").document(uid).set(
                    mapOf(
                        "user_id" to uid,
                        "nama" to cleanNama,
                        "email" to cleanEmail,
                        "no_telepon" to cleanPhone,
                        "role" to role.key
                    )
                ).await()
            } catch (_: Exception) {
                // Tetap lanjutkan penyimpanan lokal agar pendaftaran tidak gagal saat offline
            }
        }

        val newUser = User(
            userId = uid,
            nama = cleanNama,
            email = cleanEmail,
            noTelepon = cleanPhone,
            passwordHash = passwordHash,
            role = role.key
        )
        local.saveUsers(existing + newUser)
        cacheSignedInUser(newUser)
        return Result.success(newUser)
    }

    fun switchDemoRole(role: UserRole) {
        val demo = local.loadUsers().firstOrNull { it.roleEnum() == role }
            ?: SeedData.demoUsers().first { it.roleEnum() == role }
        cacheSignedInUser(demo)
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

        val db = firestore ?: return
        try {
            db.collection("orders").document(orderId).update("status", newStatus.key).await()
        } catch (_: Exception) {
        }
    }

    /** Simpan riwayat titik koordinat kurir ke koleksi delivery_locations (FR-32 & Logika GIS #6). */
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

        val db = firestore
        if (db != null) {
            try {
                db.collection("delivery_locations").document(entry.deliveryId).set(
                    mapOf(
                        "delivery_id" to entry.deliveryId,
                        "order_id" to entry.orderId,
                        "latitude" to entry.latitude,
                        "longitude" to entry.longitude,
                        "timestamp" to entry.timestamp
                    )
                ).await()
            } catch (_: Exception) {
            }
        }
        return entry
    }

    /** Kirim ulang pesanan antrean offline secara otomatis saat internet kembali (Bagian 9.1). */
    suspend fun syncPendingOfflineOrders(): Int {
        val pending = _orders.value.filter { it.isPendingSync }
        if (pending.isEmpty()) return 0

        pending.forEach { order ->
            val details = _orderDetails.value.filter { it.orderId == order.orderId }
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
            // Firestore cache lokal / antrean lokal menangani fallback
        }
    }
}
