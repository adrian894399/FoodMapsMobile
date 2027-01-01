package com.unla.foodmapgis.data.local

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.unla.foodmapgis.data.model.Courier
import com.unla.foodmapgis.data.model.DeliveryLocation
import com.unla.foodmapgis.data.model.Food
import com.unla.foodmapgis.data.model.Order
import com.unla.foodmapgis.data.model.OrderDetail
import com.unla.foodmapgis.data.model.Restaurant
import com.unla.foodmapgis.data.model.User
import java.security.MessageDigest

object SecurityUtils {
    /** FR-06: Kata sandi selalu disimpan dalam bentuk hash SHA-256, tidak pernah teks biasa. */
    fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Cache lokal & antrean pesanan offline (PRD Bagian 9.1 & TC-13).
 * Menyimpan restoran, menu, akun, pesanan, riwayat posisi kurir, dan antrean sinkronisasi offline.
 */
class LocalStorage(context: Context) {

    private val prefs = context.getSharedPreferences("foodmap_gis_store_v1", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun saveUsers(list: List<User>) = putJson(KEY_USERS, list)
    fun loadUsers(): List<User> = getJson(KEY_USERS, object : TypeToken<List<User>>() {}) ?: emptyList()

    fun saveCurrentUserId(userId: String?) {
        prefs.edit().putString(KEY_CURRENT_USER_ID, userId).apply()
    }

    fun loadCurrentUserId(): String? = prefs.getString(KEY_CURRENT_USER_ID, null)

    fun saveRestaurants(list: List<Restaurant>) = putJson(KEY_RESTAURANTS, list)
    fun loadRestaurants(): List<Restaurant> =
        getJson(KEY_RESTAURANTS, object : TypeToken<List<Restaurant>>() {}) ?: emptyList()

    fun saveFoods(list: List<Food>) = putJson(KEY_FOODS, list)
    fun loadFoods(): List<Food> =
        getJson(KEY_FOODS, object : TypeToken<List<Food>>() {}) ?: emptyList()

    fun saveCouriers(list: List<Courier>) = putJson(KEY_COURIERS, list)
    fun loadCouriers(): List<Courier> =
        getJson(KEY_COURIERS, object : TypeToken<List<Courier>>() {}) ?: emptyList()

    fun saveOrders(list: List<Order>) = putJson(KEY_ORDERS, list)
    fun loadOrders(): List<Order> =
        getJson(KEY_ORDERS, object : TypeToken<List<Order>>() {}) ?: emptyList()

    fun saveOrderDetails(list: List<OrderDetail>) = putJson(KEY_ORDER_DETAILS, list)
    fun loadOrderDetails(): List<OrderDetail> =
        getJson(KEY_ORDER_DETAILS, object : TypeToken<List<OrderDetail>>() {}) ?: emptyList()

    fun saveDeliveryLocations(list: List<DeliveryLocation>) = putJson(KEY_DELIVERY_LOCS, list)
    fun loadDeliveryLocations(): List<DeliveryLocation> =
        getJson(KEY_DELIVERY_LOCS, object : TypeToken<List<DeliveryLocation>>() {}) ?: emptyList()

    fun isSeeded(): Boolean = prefs.getBoolean(KEY_SEEDED, false)
    fun markSeeded() = prefs.edit().putBoolean(KEY_SEEDED, true).apply()

    fun saveServerUrl(url: String) {
        prefs.edit().putString(KEY_SERVER_URL, url.trim()).apply()
    }

    fun loadServerUrl(defaultUrl: String): String =
        prefs.getString(KEY_SERVER_URL, null)?.takeIf { it.isNotBlank() } ?: defaultUrl

    private fun <T> putJson(key: String, value: T) {
        prefs.edit().putString(key, gson.toJson(value)).apply()
    }

    private fun <T> getJson(key: String, token: TypeToken<T>): T? {
        val raw = prefs.getString(key, null) ?: return null
        return try {
            gson.fromJson(raw, token.type)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val KEY_USERS = "users"
        private const val KEY_CURRENT_USER_ID = "current_user_id"
        private const val KEY_RESTAURANTS = "restaurants"
        private const val KEY_FOODS = "foods"
        private const val KEY_COURIERS = "couriers"
        private const val KEY_ORDERS = "orders"
        private const val KEY_ORDER_DETAILS = "order_details"
        private const val KEY_DELIVERY_LOCS = "delivery_locations"
        private const val KEY_SEEDED = "is_seeded"
        private const val KEY_SERVER_URL = "admin_server_url"
    }
}
