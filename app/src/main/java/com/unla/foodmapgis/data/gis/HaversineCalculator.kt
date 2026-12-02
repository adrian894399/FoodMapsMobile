package com.unla.foodmapgis.data.gis

import com.unla.foodmapgis.data.model.Restaurant
import com.unla.foodmapgis.data.model.RestaurantWithDistance
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Fitur GIS #5 (Nearest Restaurant) & #6 (Distance Calculation).
 * Menggunakan rumus Haversine sesuai PRD Bagian 8.1:
 *   a = sin²(Δφ / 2) + cos(φ1) · cos(φ2) · sin²(Δλ / 2)
 *   d = 2 · R · arcsin(√a), dengan R = 6.371 km.
 * Catatan: Hasil Haversine adalah jarak garis lurus (great-circle), bukan jarak jaringan jalan.
 */
object HaversineCalculator {

    private const val EARTH_RADIUS_KM = 6371.0

    fun distanceKm(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)

        val sinDLat = sin(dLat / 2.0)
        val sinDLng = sin(dLng / 2.0)
        val a = (sinDLat * sinDLat) + cos(phi1) * cos(phi2) * (sinDLng * sinDLng)
        val clamped = a.coerceIn(0.0, 1.0)
        return 2.0 * EARTH_RADIUS_KM * asin(sqrt(clamped))
    }

    /**
     * Format jarak sesuai Design Spec:
     * - Di bawah 1 km → "250 m"
     * - 1 km atau lebih → "1,2 km" (koma Indonesia)
     */
    fun formatDistance(distanceKm: Double): String {
        val meters = (distanceKm * 1000.0).roundToInt()
        return if (meters < 1000) {
            "$meters m"
        } else {
            val symbols = DecimalFormatSymbols(Locale("id", "ID")).apply {
                decimalSeparator = ','
            }
            val df = DecimalFormat("0.0", symbols)
            "${df.format(distanceKm)} km"
        }
    }

    /**
     * Format mata uang Rupiah sesuai Design Spec: "Rp 15.000"
     */
    fun formatRupiah(amount: Int): String {
        val symbols = DecimalFormatSymbols(Locale("id", "ID")).apply {
            groupingSeparator = '.'
        }
        val df = DecimalFormat("#,###", symbols)
        return "Rp ${df.format(amount)}"
    }

    /**
     * Mengurutkan daftar restoran dari jarak terkecil (Nearest Restaurant - FR-10).
     */
    fun sortNearest(
        restaurants: List<Restaurant>,
        userLat: Double,
        userLng: Double
    ): List<RestaurantWithDistance> {
        return restaurants
            .map { r ->
                RestaurantWithDistance(
                    restaurant = r,
                    distanceKm = distanceKm(userLat, userLng, r.latitude, r.longitude)
                )
            }
            .sortedBy { it.distanceKm }
    }

    /**
     * Ongkir simulasi berdasarkan jarak (gratis di bawah 400 m untuk area kampus).
     */
    fun calculateDeliveryFee(distanceKm: Double): Int {
        return when {
            distanceKm < 0.4 -> 0
            distanceKm < 1.0 -> 3000
            distanceKm < 2.0 -> 5000
            else -> 7000
        }
    }
}
