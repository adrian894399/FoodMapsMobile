package com.unla.foodmapgis.data.model

enum class UserRole(val key: String, val label: String) {
    PELANGGAN("pelanggan", "Pelanggan"),
    RESTORAN("restoran", "Restoran"),
    KURIR("kurir", "Kurir");

    companion object {
        fun fromKey(key: String?): UserRole =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: PELANGGAN
    }
}

enum class OrderStatus(val key: String, val label: String, val stepIndex: Int) {
    MENUNGGU("menunggu", "Menunggu konfirmasi", 0),
    DIPROSES("diproses", "Diproses", 1),
    DIANTAR("diantar", "Diantar", 2),
    SELESAI("selesai", "Selesai", 3);

    fun next(): OrderStatus? = when (this) {
        MENUNGGU -> DIPROSES
        DIPROSES -> DIANTAR
        DIANTAR -> SELESAI
        SELESAI -> null
    }

    companion object {
        fun fromKey(key: String?): OrderStatus =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: MENUNGGU
    }
}

/** Tabel 1: Users (user_id, nama, email, no_telepon, password_hash, role, restaurant_id) */
data class User(
    val userId: String = "",
    val nama: String = "",
    val email: String = "",
    val noTelepon: String = "",
    val passwordHash: String = "",
    val role: String = UserRole.PELANGGAN.key,
    val restaurantId: String? = null
) {
    fun roleEnum(): UserRole = UserRole.fromKey(role)
}

/** Tabel 2: Restaurants (restaurant_id, nama, alamat, kategori, latitude, longitude, foto + status moderasi Admin Web) */
data class Restaurant(
    val restaurantId: String = "",
    val nama: String = "",
    val alamat: String = "",
    val kategori: String = "Makanan berat",
    val spesialisasi: String = "",
    val latitude: Double = -6.9255,
    val longitude: Double = 107.6148,
    val foto: String = "",
    val rating: Double = 4.8,
    val jamBuka: String = "08.00–21.00",
    val hargaMulai: Int = 14000,
    val ownerUserId: String = "",
    val ownerNama: String = "",
    val approvalStatus: String = "approved", // approved | pending | rejected
    val isBlocked: Boolean = false,
    val blockReason: String = "",
    val updatedAt: Long = 0L
) {
    fun isVisibleToCustomer(): Boolean =
        approvalStatus.equals("approved", ignoreCase = true) && !isBlocked
}

/** Tabel 3: Foods (food_id, restaurant_id, nama_makanan, harga, foto, deskripsi + status persetujuan Admin Web) */
data class Food(
    val foodId: String = "",
    val restaurantId: String = "",
    val namaMakanan: String = "",
    val harga: Int = 0,
    val foto: String = "",
    val deskripsi: String = "",
    val kategoriMenu: String = "Makanan",
    val approvalStatus: String = "approved", // approved | pending | rejected
    val rejectionReason: String = "",
    val submittedAt: Long = 0L
) {
    fun isApproved(): Boolean = approvalStatus.equals("approved", ignoreCase = true)
}

/** Tabel 4: Orders (order_id, user_id, restaurant_id, courier_id, tanggal, total, status, alamat_lat, alamat_lng) */
data class Order(
    val orderId: String = "",
    val userId: String = "",
    val userName: String = "",
    val restaurantId: String = "",
    val restaurantNama: String = "",
    val courierId: String = "",
    val courierNama: String = "",
    val courierTelepon: String = "",
    val tanggal: Long = System.currentTimeMillis(),
    val subtotal: Int = 0,
    val ongkir: Int = 0,
    val total: Int = 0,
    val metodePembayaran: String = "Bayar di tempat (Tunai)",
    val status: String = OrderStatus.MENUNGGU.key,
    val alamatLabel: String = "Kampus UNLA, Jl. Karapitan No. 116",
    val alamatLat: Double = -6.9255,
    val alamatLng: Double = 107.6148,
    val isPendingSync: Boolean = false
) {
    fun statusEnum(): OrderStatus = OrderStatus.fromKey(status)
}

/** Tabel 5: Order_Details (detail_id, order_id, food_id, jumlah, harga) */
data class OrderDetail(
    val detailId: String = "",
    val orderId: String = "",
    val foodId: String = "",
    val namaMakanan: String = "",
    val jumlah: Int = 1,
    val harga: Int = 0
)

/** Tabel 6: Couriers (courier_id, nama, nomor_telepon) */
data class Courier(
    val courierId: String = "",
    val nama: String = "",
    val nomorTelepon: String = ""
)

/** Tabel 7: Delivery_Locations (delivery_id, order_id, latitude, longitude, timestamp) */
data class DeliveryLocation(
    val deliveryId: String = "",
    val orderId: String = "",
    val latitude: Double = -6.9255,
    val longitude: Double = 107.6148,
    val timestamp: Long = System.currentTimeMillis()
)

data class GeoPointData(
    val latitude: Double,
    val longitude: Double
)

data class RestaurantWithDistance(
    val restaurant: Restaurant,
    val distanceKm: Double
)

data class CartItem(
    val food: Food,
    val quantity: Int
) {
    val subtotal: Int get() = food.harga * quantity
}

data class UserLocationState(
    val latitude: Double = -6.92550,
    val longitude: Double = 107.61480,
    val label: String = "Kampus UNLA · Jl. Karapitan No. 116",
    val accuracyMeters: Float? = null,
    val isGpsActive: Boolean = false,
    val isManual: Boolean = false,
    val permissionDenied: Boolean = false
)

data class RouteResult(
    val points: List<GeoPointData>,
    val roadDistanceKm: Double,
    val straightDistanceKm: Double,
    val etaMinutes: Int,
    val isFromOsrm: Boolean
)
