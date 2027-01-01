package com.unla.foodmapgis.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.unla.foodmapgis.FoodMapApp
import com.unla.foodmapgis.data.gis.HaversineCalculator
import com.unla.foodmapgis.data.gis.OsrmRouteClient
import com.unla.foodmapgis.data.model.CartItem
import com.unla.foodmapgis.data.model.DeliveryLocation
import com.unla.foodmapgis.data.model.Food
import com.unla.foodmapgis.data.model.GeoPointData
import com.unla.foodmapgis.data.model.Order
import com.unla.foodmapgis.data.model.OrderDetail
import com.unla.foodmapgis.data.model.OrderStatus
import com.unla.foodmapgis.data.model.Restaurant
import com.unla.foodmapgis.data.model.RestaurantWithDistance
import com.unla.foodmapgis.data.model.RouteResult
import com.unla.foodmapgis.data.model.User
import com.unla.foodmapgis.data.model.UserLocationState
import com.unla.foodmapgis.data.model.UserRole
import com.unla.foodmapgis.data.seed.SeedData
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PendingCartSwitch(
    val newRestaurant: Restaurant,
    val food: Food
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FoodMapApp
    val repository = app.repository
    private val locationHelper = app.locationHelper
    private val networkMonitor = app.networkMonitor

    val currentUser: StateFlow<User?> = repository.currentUser
    val allRestaurants: StateFlow<List<Restaurant>> = repository.restaurants
    val allFoods: StateFlow<List<Food>> = repository.foods
    val allOrders: StateFlow<List<Order>> = repository.orders
    val allDeliveryLocations: StateFlow<List<DeliveryLocation>> = repository.deliveryLocations
    val serverUrl: StateFlow<String> = repository.serverUrl
    val isServerConnected: StateFlow<Boolean> = repository.isServerConnected

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.Eagerly, networkMonitor.isCurrentlyOnline())
    val simulateOffline: StateFlow<Boolean> = networkMonitor.simulateOffline

    private val _userLocation = MutableStateFlow(UserLocationState())
    val userLocation: StateFlow<UserLocationState> = _userLocation.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("Semua")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    // EX-03: Filter radius opsional (null = semua jarak, atau 1.0, 3.0, 5.0 km)
    private val _maxRadiusKm = MutableStateFlow<Double?>(null)
    val maxRadiusKm: StateFlow<Double?> = _maxRadiusKm.asStateFlow()

    private val _selectedMapRestaurantId = MutableStateFlow<String?>(null)
    val selectedMapRestaurantId: StateFlow<String?> = _selectedMapRestaurantId.asStateFlow()

    private val _selectedSellerRestaurantId = MutableStateFlow<String?>(null)
    val selectedSellerRestaurantId: StateFlow<String?> = _selectedSellerRestaurantId.asStateFlow()

    private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

    // Keranjang — aturan FR-29: satu pesanan hanya dari satu restoran
    private val _cartRestaurantId = MutableStateFlow<String?>(null)
    val cartRestaurantId: StateFlow<String?> = _cartRestaurantId.asStateFlow()

    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    private val _pendingCartSwitch = MutableStateFlow<PendingCartSwitch?>(null)
    val pendingCartSwitch: StateFlow<PendingCartSwitch?> = _pendingCartSwitch.asStateFlow()

    private val _paymentMethod = MutableStateFlow("Bayar di tempat (Tunai)")
    val paymentMethod: StateFlow<String> = _paymentMethod.asStateFlow()

    // Pelacakan Pesanan & Simulasi Kurir (FR-30 s.d. FR-36)
    private val _trackedOrderId = MutableStateFlow<String?>(null)
    val trackedOrderId: StateFlow<String?> = _trackedOrderId.asStateFlow()

    private val _activeRoute = MutableStateFlow<RouteResult?>(null)
    val activeRoute: StateFlow<RouteResult?> = _activeRoute.asStateFlow()

    private val _courierPosition = MutableStateFlow<GeoPointData?>(null)
    val courierPosition: StateFlow<GeoPointData?> = _courierPosition.asStateFlow()

    private val _isCourierSimRunning = MutableStateFlow(false)
    val isCourierSimRunning: StateFlow<Boolean> = _isCourierSimRunning.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _isAuthLoading = MutableStateFlow(false)
    val isAuthLoading: StateFlow<Boolean> = _isAuthLoading.asStateFlow()

    private var courierSimJob: Job? = null

    /** Daftar restoran AKTIF (approved & tidak diblokir Admin) terurut dari jarak Haversine terkecil */
    val nearestRestaurants: StateFlow<List<RestaurantWithDistance>> = combine(
        allRestaurants,
        _userLocation
    ) { rests, loc ->
        val visible = rests.filter { it.isVisibleToCustomer() }
        HaversineCalculator.sortNearest(visible, loc.latitude, loc.longitude)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Daftar restoran yang sudah difilter kata kunci, kategori, dan radius */
    val filteredRestaurants: StateFlow<List<RestaurantWithDistance>> = combine(
        nearestRestaurants,
        allFoods,
        _searchQuery,
        _selectedCategory,
        _maxRadiusKm
    ) { sorted, foods, query, cat, radius ->
        val q = query.trim().lowercase()
        val approvedFoods = foods.filter { it.isApproved() }
        sorted.filter { item ->
            val r = item.restaurant
            val matchCat = cat == "Semua" || r.kategori.equals(cat, ignoreCase = true)
            val matchRadius = radius == null || item.distanceKm <= radius
            val matchQuery = q.isEmpty() ||
                r.nama.lowercase().contains(q) ||
                r.spesialisasi.lowercase().contains(q) ||
                r.kategori.lowercase().contains(q) ||
                approvedFoods.any { f -> f.restaurantId == r.restaurantId && f.namaMakanan.lowercase().contains(q) }
            matchCat && matchRadius && matchQuery
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        // Aktifkan aliran real-time SSE dengan Web Admin Server!
        repository.startRealtimeSync(viewModelScope)

        viewModelScope.launch {
            repository.syncSeedToFirestoreIfAvailable()
        }
        viewModelScope.launch {
            repository.realtimeNotification.collect { msg ->
                if (!msg.isNullOrBlank()) {
                    showToast(msg)
                    repository.clearRealtimeNotification()
                }
            }
        }
        // Sinkronisasi otomatis antrean pesanan offline saat koneksi internet kembali (Bagian 9.1)
        viewModelScope.launch {
            isOnline.collect { online ->
                if (online) {
                    val syncedCount = repository.syncPendingOfflineOrders()
                    if (syncedCount > 0) {
                        showToast("$syncedCount pesanan offline berhasil dikirim ke server.")
                    }
                }
            }
        }
    }

    // =========================================================================
    // AUTH
    // =========================================================================

    fun clearAuthError() {
        _authError.value = null
    }

    fun login(email: String, password: String, onSuccess: (UserRole) -> Unit) {
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            val result = repository.login(email, password)
            _isAuthLoading.value = false
            result.onSuccess { user ->
                onSuccess(user.roleEnum())
            }.onFailure { err ->
                _authError.value = err.message ?: "Gagal masuk."
            }
        }
    }

    fun register(
        nama: String,
        email: String,
        noTelepon: String,
        password: String,
        role: UserRole,
        onSuccess: (UserRole) -> Unit
    ) {
        viewModelScope.launch {
            _isAuthLoading.value = true
            _authError.value = null
            val result = repository.register(nama, email, noTelepon, password, role)
            _isAuthLoading.value = false
            result.onSuccess { user ->
                showToast("Akun ${user.nama} berhasil dibuat!")
                onSuccess(user.roleEnum())
            }.onFailure { err ->
                _authError.value = err.message ?: "Registrasi gagal."
            }
        }
    }

    fun switchDemoRole(role: UserRole, onSwitched: (UserRole) -> Unit) {
        repository.switchDemoRole(role)
        showToast("Beralih ke akun demo: ${role.label}")
        onSwitched(role)
    }

    fun logout() {
        courierSimJob?.cancel()
        _isCourierSimRunning.value = false
        clearCart()
        repository.logout()
    }

    // =========================================================================
    // GPS & GEOLOCATION (GIS #1 & #2, TC-03 & TC-04)
    // =========================================================================

    fun refreshGpsLocation() {
        viewModelScope.launch {
            if (!locationHelper.hasLocationPermission()) {
                _userLocation.value = _userLocation.value.copy(
                    isGpsActive = false,
                    permissionDenied = true
                )
                return@launch
            }
            val loc = locationHelper.getCurrentLocation()
            if (loc != null) {
                // Jika emulator mengirim koordinat default Mountain View (AS), tawarkan jarak tetap realistis
                // atau gunakan koordinat GPS nyata perangkat; jika berada jauh > 50 km dari Bandung,
                // tetap pakai koordinat kampus UNLA jika user belum mengatur mock GPS Bandung.
                val distFromCampus = HaversineCalculator.distanceKm(
                    loc.latitude, loc.longitude, SeedData.CAMPUS_LAT, SeedData.CAMPUS_LNG
                )
                if (distFromCampus > 50.0) {
                    _userLocation.value = UserLocationState(
                        latitude = SeedData.CAMPUS_LAT,
                        longitude = SeedData.CAMPUS_LNG,
                        label = "${SeedData.CAMPUS_LABEL} (GPS Emulator disesuaikan)",
                        accuracyMeters = loc.accuracy,
                        isGpsActive = true,
                        isManual = false,
                        permissionDenied = false
                    )
                } else {
                    _userLocation.value = UserLocationState(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        label = "Lokasi GPS aktif (%.5f, %.5f)".format(loc.latitude, loc.longitude),
                        accuracyMeters = loc.accuracy,
                        isGpsActive = true,
                        isManual = false,
                        permissionDenied = false
                    )
                }
            } else {
                _userLocation.value = _userLocation.value.copy(
                    isGpsActive = false,
                    label = "${SeedData.CAMPUS_LABEL} (Default)"
                )
            }
        }
    }

    fun onLocationPermissionDenied() {
        _userLocation.value = _userLocation.value.copy(
            isGpsActive = false,
            permissionDenied = true
        )
        showToast("Izin GPS ditolak. Kamu tetap bisa memilih lokasi manual di peta.")
    }

    fun setManualLocation(lat: Double, lng: Double, customLabel: String? = null) {
        _userLocation.value = UserLocationState(
            latitude = lat,
            longitude = lng,
            label = customLabel ?: "Titik Manual (%.5f, %.5f)".format(lat, lng),
            accuracyMeters = null,
            isGpsActive = false,
            isManual = true,
            permissionDenied = false
        )
        showToast("Lokasi pengiriman diperbarui dari peta.")
    }

    /** Mode cepat simulasi posisi di Gerbang Kampus UNLA (memudahkan demo dari luar area kampus) */
    fun setCampusDemoLocation() {
        _userLocation.value = UserLocationState(
            latitude = SeedData.CAMPUS_LAT,
            longitude = SeedData.CAMPUS_LNG,
            label = "${SeedData.CAMPUS_LABEL} (Simulasi)",
            accuracyMeters = 5f,
            isGpsActive = false,
            isManual = true,
            permissionDenied = false
        )
        showToast("Lokasi diatur ke Kampus UNLA · Jl. Karapitan No. 116")
    }

    // =========================================================================
    // SEARCH, FILTER & MAP SELECTION
    // =========================================================================

    fun updateSearch(q: String) {
        _searchQuery.value = q
    }

    fun selectCategory(cat: String) {
        _selectedCategory.value = cat
    }

    fun selectRadiusKm(radius: Double?) {
        _maxRadiusKm.value = radius
    }

    fun selectMapRestaurant(restaurantId: String?) {
        _selectedMapRestaurantId.value = restaurantId
    }

    fun toggleFavorite(restaurantId: String) {
        val current = _favoriteIds.value
        _favoriteIds.value = if (restaurantId in current) current - restaurantId else current + restaurantId
    }

    fun setSimulateOffline(enabled: Boolean) {
        networkMonitor.setSimulateOffline(enabled)
        showToast(if (enabled) "Simulasi mode offline diaktifkan (TC-13)." else "Koneksi internet dipulihkan.")
    }

    // =========================================================================
    // CART & ORDERING (FR-23 s.d. FR-29)
    // =========================================================================

    fun addToCart(restaurant: Restaurant, food: Food) {
        val currentRestId = _cartRestaurantId.value
        if (currentRestId != null && currentRestId != restaurant.restaurantId && _cartItems.value.isNotEmpty()) {
            _pendingCartSwitch.value = PendingCartSwitch(restaurant, food)
            return
        }
        _cartRestaurantId.value = restaurant.restaurantId
        val list = _cartItems.value.toMutableList()
        val idx = list.indexOfFirst { it.food.foodId == food.foodId }
        if (idx >= 0) {
            list[idx] = list[idx].copy(quantity = list[idx].quantity + 1)
        } else {
            list.add(CartItem(food, 1))
        }
        _cartItems.value = list
    }

    fun confirmSwitchCartRestaurant() {
        val pending = _pendingCartSwitch.value ?: return
        _pendingCartSwitch.value = null
        _cartRestaurantId.value = pending.newRestaurant.restaurantId
        _cartItems.value = listOf(CartItem(pending.food, 1))
        showToast("Keranjang diganti ke ${pending.newRestaurant.nama}")
    }

    fun dismissSwitchCartRestaurant() {
        _pendingCartSwitch.value = null
    }

    fun decrementFromCart(foodId: String) {
        val list = _cartItems.value.toMutableList()
        val idx = list.indexOfFirst { it.food.foodId == foodId }
        if (idx >= 0) {
            val next = list[idx].quantity - 1
            if (next <= 0) list.removeAt(idx) else list[idx] = list[idx].copy(quantity = next)
            _cartItems.value = list
            if (list.isEmpty()) _cartRestaurantId.value = null
        }
    }

    fun removeCartItem(foodId: String) {
        val updated = _cartItems.value.filterNot { it.food.foodId == foodId }
        _cartItems.value = updated
        if (updated.isEmpty()) _cartRestaurantId.value = null
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        _cartRestaurantId.value = null
    }

    fun selectPaymentMethod(method: String) {
        _paymentMethod.value = method
    }

    fun getFoodQtyInCart(foodId: String): Int =
        _cartItems.value.firstOrNull { it.food.foodId == foodId }?.quantity ?: 0

    fun placeOrder(onOrderCreated: (Order) -> Unit) {
        val user = currentUser.value ?: return
        val restId = _cartRestaurantId.value ?: return
        val rest = repository.getRestaurantById(restId) ?: return
        if (!rest.isVisibleToCustomer()) {
            showToast("Maaf, ${rest.nama} sedang diblokir atau belum aktif dari Admin.")
            return
        }
        val items = _cartItems.value
        if (items.isEmpty()) return

        val loc = _userLocation.value
        val distKm = HaversineCalculator.distanceKm(loc.latitude, loc.longitude, rest.latitude, rest.longitude)
        val ongkir = HaversineCalculator.calculateDeliveryFee(distKm)
        val online = isOnline.value

        viewModelScope.launch {
            val order = repository.createOrder(
                user = user,
                restaurant = rest,
                items = items,
                ongkir = ongkir,
                metodePembayaran = _paymentMethod.value,
                alamatLabel = loc.label,
                alamatLat = loc.latitude,
                alamatLng = loc.longitude,
                isOnline = online
            )
            clearCart()
            if (!online) {
                showToast("Offline: Pesanan ${order.orderId} disimpan di antrean lokal & akan terkirim otomatis.")
            } else {
                showToast("Pesanan ${order.orderId} berhasil dibuat!")
            }
            openOrderTracking(order.orderId, autoStartSimulation = true)
            onOrderCreated(order)
        }
    }

    // =========================================================================
    // PELACAKAN PESANAN & SIMULASI KURIR (FR-30 s.d. FR-36, Logika GIS #5 & #6)
    // =========================================================================

    fun openOrderTracking(orderId: String, autoStartSimulation: Boolean = false) {
        _trackedOrderId.value = orderId
        val order = allOrders.value.firstOrNull { it.orderId == orderId } ?: return
        val rest = repository.getRestaurantById(order.restaurantId) ?: return

        viewModelScope.launch {
            val route = OsrmRouteClient.fetchRoute(
                startLat = rest.latitude,
                startLng = rest.longitude,
                endLat = order.alamatLat,
                endLng = order.alamatLng,
                isOnline = isOnline.value
            )
            _activeRoute.value = route

            val latestLoc = allDeliveryLocations.value.lastOrNull { it.orderId == orderId }
            _courierPosition.value = if (latestLoc != null) {
                GeoPointData(latestLoc.latitude, latestLoc.longitude)
            } else if (order.statusEnum() == OrderStatus.SELESAI) {
                GeoPointData(order.alamatLat, order.alamatLng)
            } else {
                route.points.firstOrNull()
            }

            if (autoStartSimulation && order.statusEnum() != OrderStatus.SELESAI) {
                startCourierSimulation(orderId)
            }
        }
    }

    /**
     * Simulasi pergerakan kurir sepanjang titik polyline rute tiap 2 detik,
     * menyimpan posisi ke koleksi `delivery_locations`, serta memperbarui status real-time!
     */
    fun startCourierSimulation(orderId: String) {
        courierSimJob?.cancel()
        val order = allOrders.value.firstOrNull { it.orderId == orderId } ?: return
        val rest = repository.getRestaurantById(order.restaurantId) ?: return

        courierSimJob = viewModelScope.launch {
            _isCourierSimRunning.value = true
            val route = _activeRoute.value ?: OsrmRouteClient.fetchRoute(
                rest.latitude, rest.longitude, order.alamatLat, order.alamatLng, isOnline.value
            ).also { _activeRoute.value = it }

            val points = route.points.ifEmpty {
                OsrmRouteClient.buildSimulatedStreetRoute(
                    rest.latitude, rest.longitude, order.alamatLat, order.alamatLng
                )
            }

            // Tahap 1 → Diproses setelah 2 detik
            if (currentOrderStatus(orderId) == OrderStatus.MENUNGGU) {
                delay(2000L)
                repository.updateOrderStatus(orderId, OrderStatus.DIPROSES)
            }

            // Tahap 2 → Diantar setelah 2 detik
            if (currentOrderStatus(orderId) == OrderStatus.DIPROSES) {
                delay(2000L)
                repository.updateOrderStatus(orderId, OrderStatus.DIANTAR)
            }

            // Tahap 3 → Gerakkan marker kurir sepanjang titik rute tiap 2 detik (Logika GIS #6)
            for (pt in points) {
                if (currentOrderStatus(orderId) == OrderStatus.SELESAI) break
                _courierPosition.value = pt
                repository.recordDeliveryLocation(orderId, pt.latitude, pt.longitude)
                delay(2000L)
            }

            // Tahap 4 → Pesanan Selesai
            if (currentOrderStatus(orderId) != OrderStatus.SELESAI) {
                repository.updateOrderStatus(orderId, OrderStatus.SELESAI)
                showToast("Pesanan $orderId telah tiba! Status: Selesai.")
            }
            _isCourierSimRunning.value = false
        }
    }

    fun stopCourierSimulation() {
        courierSimJob?.cancel()
        _isCourierSimRunning.value = false
    }

    fun updateOrderStatus(orderId: String, status: OrderStatus) {
        viewModelScope.launch {
            repository.updateOrderStatus(orderId, status)
            if (status == OrderStatus.DIANTAR && _trackedOrderId.value == orderId) {
                startCourierSimulation(orderId)
            }
            showToast("Status $orderId diubah ke ${status.label}")
        }
    }

    private fun currentOrderStatus(orderId: String): OrderStatus =
        allOrders.value.firstOrNull { it.orderId == orderId }?.statusEnum() ?: OrderStatus.MENUNGGU

    fun getOrderDetails(orderId: String): List<OrderDetail> = repository.getDetailsForOrder(orderId)
    fun getFoodsForRestaurant(restaurantId: String): List<Food> = repository.getFoodsForRestaurant(restaurantId)
    fun getAllFoodsForSeller(restaurantId: String): List<Food> = repository.getAllFoodsForSeller(restaurantId)
    fun getRestaurantById(restaurantId: String): Restaurant? = repository.getRestaurantById(restaurantId)

    // =========================================================================
    // SELLER ↔ WEB ADMIN REAL-TIME ACTIONS (Produk, Toko Baru, Titik GIS)
    // =========================================================================

    fun selectSellerRestaurant(restaurantId: String) {
        _selectedSellerRestaurantId.value = restaurantId
    }

    fun getOwnedRestaurantsForCurrentSeller(): List<Restaurant> {
        val u = currentUser.value
        val rests = allRestaurants.value
        if (u == null) return rests.take(1)
        val owned = rests.filter {
            it.ownerUserId == u.userId || (!u.restaurantId.isNullOrBlank() && it.restaurantId == u.restaurantId)
        }
        return owned.ifEmpty {
            listOfNotNull(rests.firstOrNull { it.restaurantId == "res_01" } ?: rests.firstOrNull())
        }
    }

    fun getManagedRestaurantForCurrentSeller(): Restaurant? {
        val owned = getOwnedRestaurantsForCurrentSeller()
        val picked = _selectedSellerRestaurantId.value
        if (!picked.isNullOrBlank()) {
            owned.firstOrNull { it.restaurantId == picked }?.let { return it }
        }
        return owned.firstOrNull()
    }

    fun submitSellerProduct(
        restaurantId: String,
        namaMakanan: String,
        harga: Int,
        kategoriMenu: String,
        deskripsi: String,
        foto: String,
        onDone: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.submitSellerFood(
                restaurantId = restaurantId,
                namaMakanan = namaMakanan,
                harga = harga,
                kategoriMenu = kategoriMenu,
                deskripsi = deskripsi,
                foto = foto
            )
            res.onSuccess { food ->
                val msg = if (isServerConnected.value) {
                    "Produk \"${food.namaMakanan}\" diajukan ke Admin Web (menunggu persetujuan)."
                } else {
                    "Produk \"${food.namaMakanan}\" disimpan lokal (pending). Sambungkan ke Server Admin untuk kirim real-time."
                }
                showToast(msg)
                onDone(true, msg)
            }.onFailure { err ->
                val msg = err.message ?: "Gagal mengajukan produk."
                showToast(msg)
                onDone(false, msg)
            }
        }
    }

    fun submitNewSellerShop(
        nama: String,
        alamat: String,
        kategori: String,
        spesialisasi: String,
        latitude: Double,
        longitude: Double,
        foto: String,
        jamBuka: String,
        onDone: (Boolean) -> Unit
    ) {
        val owner = currentUser.value ?: return
        viewModelScope.launch {
            val res = repository.submitNewSellerRestaurant(
                ownerUser = owner,
                nama = nama,
                alamat = alamat,
                kategori = kategori,
                spesialisasi = spesialisasi,
                latitude = latitude,
                longitude = longitude,
                foto = foto,
                jamBuka = jamBuka
            )
            res.onSuccess { rest ->
                _selectedSellerRestaurantId.value = rest.restaurantId
                showToast("Pengajuan toko \"${rest.nama}\" dikirim ke Admin Web! Kamu bisa langsung ajukan menunya.")
                onDone(true)
            }.onFailure { err ->
                showToast(err.message ?: "Gagal mengajukan toko baru.")
                onDone(false)
            }
        }
    }

    fun updateSellerShopLocation(
        restaurantId: String,
        latitude: Double,
        longitude: Double,
        alamat: String? = null
    ) {
        viewModelScope.launch {
            val res = repository.updateSellerLocation(restaurantId, latitude, longitude, alamat)
            val synced = res.getOrNull() == true
            showToast(
                if (synced) "Titik jualan diperbarui & terkirim real-time ke Peta Admin Web!"
                else "Titik jualan diperbarui lokal."
            )
        }
    }

    fun updateAdminServerUrl(url: String) {
        viewModelScope.launch {
            val ok = repository.updateServerUrlAndReconnect(url)
            showToast(
                if (ok) "Terhubung real-time ke Server Admin ($url)!"
                else "Server Admin tidak merespons di $url. Pastikan START_ADMIN_WEB.bat aktif."
            )
        }
    }

    fun refreshAdminSync() {
        viewModelScope.launch {
            val ok = repository.refreshFromAdminServer()
            showToast(
                if (ok) "Data tersinkronisasi dengan Server Admin Web."
                else "Mode lokal aktif (Server Admin Web belum terhubung)."
            )
        }
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }
}
