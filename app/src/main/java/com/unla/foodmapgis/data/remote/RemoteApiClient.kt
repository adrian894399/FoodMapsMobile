package com.unla.foodmapgis.data.remote

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.unla.foodmapgis.data.model.Courier
import com.unla.foodmapgis.data.model.DeliveryLocation
import com.unla.foodmapgis.data.model.Food
import com.unla.foodmapgis.data.model.Order
import com.unla.foodmapgis.data.model.OrderDetail
import com.unla.foodmapgis.data.model.Restaurant
import com.unla.foodmapgis.data.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class ServerSnapshot(
    val restaurants: List<Restaurant> = emptyList(),
    val foods: List<Food> = emptyList(),
    val couriers: List<Courier> = emptyList(),
    val orders: List<Order> = emptyList(),
    val orderDetails: List<OrderDetail> = emptyList(),
    val deliveryLocations: List<DeliveryLocation> = emptyList(),
    val users: List<User> = emptyList(),
    val timestamp: Long = 0L
)

data class RealtimeSyncEvent(
    val type: String = "",
    val message: String = "",
    val entityId: String = "",
    val timestamp: Long = 0L,
    val snapshot: ServerSnapshot? = null
)

/**
 * Klien HTTP + Server-Sent Events (SSE) real-time ke Server Web Admin FoodMapGIS.
 * Mendukung auto-discover (USB adb reverse 127.0.0.1, Wi-Fi LAN laptop, & Emulator 10.0.2.2).
 */
class RemoteApiClient {

    companion object {
        const val DEFAULT_LAN_URL = "http://192.168.1.13:8080"
        const val USB_ADB_URL = "http://127.0.0.1:8080"
        const val EMULATOR_URL = "http://10.0.2.2:8080"

        val CANDIDATE_URLS = listOf(
            USB_ADB_URL,
            DEFAULT_LAN_URL,
            EMULATOR_URL
        )
    }

    private val gson = Gson()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .build()

    // Khusus SSE long-lived streaming (readTimeout = 0 agar koneksi real-time tidak putus)
    private val sseClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun normalizeUrl(raw: String): String {
        val clean = raw.trim().trimEnd('/')
        if (clean.isEmpty()) return DEFAULT_LAN_URL
        return if (clean.startsWith("http://") || clean.startsWith("https://")) clean else "http://$clean"
    }

    suspend fun pingHealth(baseUrl: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${normalizeUrl(baseUrl)}/api/health")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                resp.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }

    /** Coba alamat tersimpan dulu, lalu USB adb reverse, LAN Wi-Fi, dan Emulator */
    suspend fun discoverReachableUrl(preferredUrl: String): String? = withContext(Dispatchers.IO) {
        val ordered = buildList {
            if (preferredUrl.isNotBlank()) add(normalizeUrl(preferredUrl))
            CANDIDATE_URLS.forEach { if (it !in this) add(it) }
        }
        for (url in ordered) {
            if (pingHealth(url)) return@withContext url
        }
        null
    }

    suspend fun fetchSnapshot(baseUrl: String): ServerSnapshot? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("${normalizeUrl(baseUrl)}/api/snapshot")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val root = gson.fromJson(body, JsonObject::class.java)
                val snapJson = root.get("snapshot") ?: return@withContext null
                gson.fromJson(snapJson, ServerSnapshot::class.java)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Membuka aliran SSE real-time (`GET /api/events?client=android_mobile`) dan memanggil
     * `onEvent` setiap kali Admin Web (approve/tolak/blokir) atau Seller lain memperbarui data.
     */
    suspend fun streamRealtimeEvents(
        baseUrlProvider: () -> String,
        onConnectionChanged: (Boolean, String) -> Unit,
        onEvent: (RealtimeSyncEvent) -> Unit
    ) = withContext(Dispatchers.IO) {
        while (currentCoroutineContext().isActive) {
            val preferred = baseUrlProvider()
            val activeUrl = discoverReachableUrl(preferred)
            if (activeUrl == null) {
                onConnectionChanged(false, preferred)
                delay(3500L)
                continue
            }

            try {
                val req = Request.Builder()
                    .url("$activeUrl/api/events?client=android_mobile")
                    .header("Accept", "text/event-stream")
                    .get()
                    .build()

                sseClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        onConnectionChanged(false, activeUrl)
                        delay(3000L)
                        return@use
                    }
                    onConnectionChanged(true, activeUrl)
                    val source = resp.body?.byteStream() ?: return@use
                    val reader = BufferedReader(InputStreamReader(source, Charsets.UTF_8))
                    val dataBuf = StringBuilder()

                    while (currentCoroutineContext().isActive) {
                        val line = reader.readLine() ?: break
                        when {
                            line.startsWith("data:") -> {
                                dataBuf.append(line.removePrefix("data:").trim())
                            }
                            line.isBlank() -> {
                                if (dataBuf.isNotEmpty()) {
                                    val json = dataBuf.toString()
                                    dataBuf.setLength(0)
                                    try {
                                        val evt = gson.fromJson(json, RealtimeSyncEvent::class.java)
                                        if (evt != null) onEvent(evt)
                                    } catch (_: Exception) {
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Akan otomatis reconnect
            }
            onConnectionChanged(false, activeUrl)
            delay(2500L)
        }
    }

    suspend fun submitSellerFood(
        baseUrl: String,
        restaurantId: String,
        namaMakanan: String,
        harga: Int,
        kategoriMenu: String,
        deskripsi: String,
        foto: String
    ): Result<Food> = withContext(Dispatchers.IO) {
        postJson(
            url = "${normalizeUrl(baseUrl)}/api/seller/foods",
            payload = mapOf(
                "restaurantId" to restaurantId,
                "namaMakanan" to namaMakanan,
                "harga" to harga,
                "kategoriMenu" to kategoriMenu,
                "deskripsi" to deskripsi,
                "foto" to foto
            )
        ) { root ->
            val foodEl = root.get("food")
            gson.fromJson(foodEl, Food::class.java)
        }
    }

    suspend fun submitNewSellerRestaurant(
        baseUrl: String,
        ownerUserId: String,
        ownerNama: String,
        nama: String,
        alamat: String,
        kategori: String,
        spesialisasi: String,
        latitude: Double,
        longitude: Double,
        foto: String,
        jamBuka: String
    ): Result<String> = withContext(Dispatchers.IO) {
        postJson(
            url = "${normalizeUrl(baseUrl)}/api/seller/restaurants",
            payload = mapOf(
                "ownerUserId" to ownerUserId,
                "ownerNama" to ownerNama,
                "nama" to nama,
                "alamat" to alamat,
                "kategori" to kategori,
                "spesialisasi" to spesialisasi,
                "latitude" to latitude,
                "longitude" to longitude,
                "foto" to foto,
                "jamBuka" to jamBuka
            )
        ) { root ->
            root.get("restaurantId")?.asString ?: ""
        }
    }

    suspend fun updateSellerLocation(
        baseUrl: String,
        restaurantId: String,
        latitude: Double,
        longitude: Double,
        alamat: String? = null
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val payload = mutableMapOf<String, Any>(
                "latitude" to latitude,
                "longitude" to longitude
            )
            if (!alamat.isNullOrBlank()) payload["alamat"] = alamat

            val req = Request.Builder()
                .url("${normalizeUrl(baseUrl)}/api/seller/restaurants/$restaurantId/location")
                .put(gson.toJson(payload).toRequestBody(jsonMedia))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = parseErrorMessage(raw, "Gagal memperbarui lokasi toko (${resp.code})")
                    return@withContext Result.failure(IllegalStateException(err))
                }
                Result.success(true)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushOrder(
        baseUrl: String,
        order: Order,
        details: List<OrderDetail>
    ): Result<String> = withContext(Dispatchers.IO) {
        postJson(
            url = "${normalizeUrl(baseUrl)}/api/orders",
            payload = mapOf("order" to order, "details" to details)
        ) { root ->
            root.get("orderId")?.asString ?: order.orderId
        }
    }

    suspend fun pushOrderStatus(baseUrl: String, orderId: String, status: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder()
                    .url("${normalizeUrl(baseUrl)}/api/orders/$orderId/status")
                    .put(gson.toJson(mapOf("status" to status)).toRequestBody(jsonMedia))
                    .build()
                httpClient.newCall(req).execute().use { it.isSuccessful }
            } catch (_: Exception) {
                false
            }
        }

    suspend fun pushDeliveryLocation(baseUrl: String, entry: DeliveryLocation): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder()
                    .url("${normalizeUrl(baseUrl)}/api/orders/${entry.orderId}/location")
                    .post(gson.toJson(entry).toRequestBody(jsonMedia))
                    .build()
                httpClient.newCall(req).execute().use { it.isSuccessful }
            } catch (_: Exception) {
                false
            }
        }

    suspend fun registerRemote(
        baseUrl: String,
        nama: String,
        email: String,
        noTelepon: String,
        password: String,
        role: String,
        shopNama: String? = null,
        shopAlamat: String? = null,
        shopKategori: String? = null,
        latitude: Double? = null,
        longitude: Double? = null
    ): Result<User> = withContext(Dispatchers.IO) {
        val map = mutableMapOf<String, Any>(
            "nama" to nama,
            "email" to email,
            "noTelepon" to noTelepon,
            "password" to password,
            "role" to role
        )
        if (!shopNama.isNullOrBlank()) {
            map["shopNama"] = shopNama
            map["shopAlamat"] = shopAlamat ?: "Sekitar Kampus UNLA, Bandung"
            map["shopKategori"] = shopKategori ?: "Makanan berat"
            map["latitude"] = latitude ?: -6.9255
            map["longitude"] = longitude ?: 107.6148
        }
        postJson(url = "${normalizeUrl(baseUrl)}/api/auth/register", payload = map) { root ->
            gson.fromJson(root.get("user"), User::class.java)
        }
    }

    private fun <T> postJson(
        url: String,
        payload: Any,
        parser: (JsonObject) -> T
    ): Result<T> {
        return try {
            val req = Request.Builder()
                .url(url)
                .post(gson.toJson(payload).toRequestBody(jsonMedia))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = parseErrorMessage(raw, "Permintaan ditolak server (${resp.code})")
                    return Result.failure(IllegalStateException(err))
                }
                val root = gson.fromJson(raw, JsonObject::class.java)
                Result.success(parser(root))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseErrorMessage(raw: String, fallback: String): String {
        return try {
            gson.fromJson(raw, JsonObject::class.java)?.get("error")?.asString ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }
}
