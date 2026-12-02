package com.unla.foodmapgis.data.gis

import com.google.gson.JsonParser
import com.unla.foodmapgis.data.model.GeoPointData
import com.unla.foodmapgis.data.model.RouteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Fitur GIS #7 (Route Mapping) & EX-04 (Estimasi waktu pengiriman berdasarkan rute jalan).
 * Mengambil rute jaringan jalan GRATIS via OSRM berbasis OpenStreetMap (tanpa API key Google),
 * dengan fallback otomatis ke polyline waypoint bertahap jika perangkat offline / timeout.
 */
object OsrmRouteClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    suspend fun fetchRoute(
        startLat: Double,
        startLng: Double,
        endLat: Double,
        endLng: Double,
        isOnline: Boolean
    ): RouteResult = withContext(Dispatchers.IO) {
        val straightKm = HaversineCalculator.distanceKm(startLat, startLng, endLat, endLng)

        if (isOnline) {
            try {
                val url =
                    "https://router.project-osrm.org/route/v1/driving/$startLng,$startLat;$endLng,$endLat?overview=full&geometries=geojson"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "KantinKita-FoodMapGIS-UNLA/1.0 (Android; Praktikum GIS)")
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string()
                    if (response.isSuccessful && !body.isNullOrBlank()) {
                        val root = JsonParser.parseString(body).asJsonObject
                        val routes = root.getAsJsonArray("routes")
                        if (routes != null && routes.size() > 0) {
                            val first = routes[0].asJsonObject
                            val distMeters = first.get("distance")?.asDouble ?: (straightKm * 1250.0)
                            val durSeconds = first.get("duration")?.asDouble ?: 360.0
                            val coords = first.getAsJsonObject("geometry")
                                ?.getAsJsonArray("coordinates")

                            val points = mutableListOf<GeoPointData>()
                            if (coords != null) {
                                for (el in coords) {
                                    val arr = el.asJsonArray
                                    if (arr.size() >= 2) {
                                        points.add(GeoPointData(arr[1].asDouble, arr[0].asDouble))
                                    }
                                }
                            }
                            if (points.size >= 2) {
                                val sampled = resamplePolyline(points, targetCount = 12)
                                val roadKm = distMeters / 1000.0
                                // Tambah 3 menit waktu persiapan/parkir kurir kampus
                                val etaMin = max(3, (durSeconds / 60.0).roundToInt() + 3)
                                return@withContext RouteResult(
                                    points = sampled,
                                    roadDistanceKm = roadKm,
                                    straightDistanceKm = straightKm,
                                    etaMinutes = etaMin,
                                    isFromOsrm = true
                                )
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Fallback aman ke rute waypoint simulasi tanpa crash
            }
        }

        val fallbackPoints = buildSimulatedStreetRoute(startLat, startLng, endLat, endLng)
        val estimatedRoadKm = max(straightKm * 1.28, 0.15)
        val etaMin = max(4, (estimatedRoadKm / 0.25).roundToInt() + 3)
        RouteResult(
            points = fallbackPoints,
            roadDistanceKm = estimatedRoadKm,
            straightDistanceKm = straightKm,
            etaMinutes = etaMin,
            isFromOsrm = false
        )
    }

    /**
     * Membuat polyline rute yang mengikuti belokan jalan (L-corner + interpolasi 12 titik)
     * untuk simulasi kurir saat OSRM offline/tidak tersedia.
     */
    fun buildSimulatedStreetRoute(
        startLat: Double,
        startLng: Double,
        endLat: Double,
        endLng: Double
    ): List<GeoPointData> {
        val midLat = startLat + (endLat - startLat) * 0.55
        val corner1 = GeoPointData(midLat, startLng)
        val corner2 = GeoPointData(midLat, endLng)
        val waypoints = listOf(
            GeoPointData(startLat, startLng),
            corner1,
            corner2,
            GeoPointData(endLat, endLng)
        )
        return resamplePolyline(waypoints, targetCount = 12)
    }

    private fun resamplePolyline(
        raw: List<GeoPointData>,
        targetCount: Int
    ): List<GeoPointData> {
        if (raw.size <= 2) return raw
        val result = mutableListOf<GeoPointData>()
        val totalSegs = raw.size - 1
        for (i in 0 until targetCount) {
            val t = i.toDouble() / (targetCount - 1).toDouble()
            val scaled = t * totalSegs
            val idx = scaled.toInt().coerceIn(0, totalSegs - 1)
            val localT = scaled - idx
            val a = raw[idx]
            val b = raw[idx + 1]
            result.add(
                GeoPointData(
                    latitude = a.latitude + (b.latitude - a.latitude) * localT,
                    longitude = a.longitude + (b.longitude - a.longitude) * localT
                )
            )
        }
        return result
    }
}
