package com.unla.foodmapgis

import com.unla.foodmapgis.data.gis.HaversineCalculator
import com.unla.foodmapgis.data.gis.OsrmRouteClient
import com.unla.foodmapgis.data.local.SecurityUtils
import com.unla.foodmapgis.data.seed.SeedData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pengujian unit otomatis untuk memverifikasi kriteria PRD:
 * - TC-07: Urutan daftar restoran terdekat (Nearest Restaurant)
 * - TC-08: Akurasi perhitungan jarak Haversine + format jarak & Rupiah
 * - Seed Data: Minimal 10 restoran berkoordinat & minimal 20 menu makanan
 * - FR-06: Password selalu di-hash SHA-256 (bukan plaintext)
 * - GIS #7: Pembuatan polyline rute pengantaran
 */
class GisAndOrderUnitTest {

    @Test
    fun tc08_haversineZeroDistanceForIdenticalCoordinates() {
        val d = HaversineCalculator.distanceKm(-6.9255, 107.6148, -6.9255, 107.6148)
        assertEquals(0.0, d, 0.0001)
    }

    @Test
    fun tc08_haversineMatchesReferenceBandungDistance() {
        // Kampus UNLA (-6.9255, 107.6148) ke Gedung Sate Bandung (-6.90248, 107.61881) ≈ 2.60 km
        val d = HaversineCalculator.distanceKm(-6.9255, 107.6148, -6.90248, 107.61881)
        assertTrue("Expected ~2.60 km but got $d km", d in 2.50..2.70)
    }

    @Test
    fun formatDistanceAndRupiahMatchDesignSpec() {
        assertEquals("250 m", HaversineCalculator.formatDistance(0.25))
        assertEquals("1,2 km", HaversineCalculator.formatDistance(1.2))
        assertEquals("Rp 15.000", HaversineCalculator.formatRupiah(15000))
        assertEquals("Rp 120.500", HaversineCalculator.formatRupiah(120500))
    }

    @Test
    fun tc07_nearestRestaurantsSortedAscending() {
        val sorted = HaversineCalculator.sortNearest(
            SeedData.restaurants(),
            SeedData.CAMPUS_LAT,
            SeedData.CAMPUS_LNG
        )
        assertTrue("Minimal 10 restoran wajib tersedia", sorted.size >= 10)
        for (i in 0 until sorted.size - 1) {
            assertTrue(
                "Daftar harus terurut menaik: ${sorted[i].distanceKm} <= ${sorted[i + 1].distanceKm}",
                sorted[i].distanceKm <= sorted[i + 1].distanceKm
            )
        }
    }

    @Test
    fun seedMeetsMinimumDataRequirements() {
        val restaurants = SeedData.restaurants()
        val foods = SeedData.foods()
        val couriers = SeedData.couriers()

        assertTrue("Minimal 10 restoran", restaurants.size >= 10)
        assertTrue("Minimal 20 menu makanan", foods.size >= 20)
        assertTrue("Minimal 1 kurir", couriers.isNotEmpty())
        restaurants.forEach { r ->
            assertTrue("Latitude valid Bandung", r.latitude in -7.1..-6.7)
            assertTrue("Longitude valid Bandung", r.longitude in 107.4..107.8)
        }
    }

    @Test
    fun fr06_passwordHashIsSha256AndNotPlaintext() {
        val plain = "rahasia123"
        val hash = SecurityUtils.sha256(plain)
        assertNotEquals(plain, hash)
        assertEquals(64, hash.length)
        assertEquals(hash, SecurityUtils.sha256(plain))
    }

    @Test
    fun routeFallbackProducesContinuousPolyline() {
        val route = OsrmRouteClient.buildSimulatedStreetRoute(
            -6.9251, 107.6164, -6.9255, 107.6148
        )
        assertEquals(12, route.size)
        assertEquals(-6.9251, route.first().latitude, 0.0001)
        assertEquals(-6.9255, route.last().latitude, 0.0001)
    }
}
