package com.unla.foodmapgis

import android.app.Application
import com.unla.foodmapgis.data.gis.LocationHelper
import com.unla.foodmapgis.data.gis.NetworkMonitor
import com.unla.foodmapgis.data.repository.FoodMapRepository
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil

class FoodMapApp : Application() {

    lateinit var repository: FoodMapRepository
        private set
    lateinit var locationHelper: LocationHelper
        private set
    lateinit var networkMonitor: NetworkMonitor
        private set

    override fun onCreate() {
        super.onCreate()

        // Inisialisasi MapLibre OpenGL SDK (100% gratis, tanpa API key Google)
        MapLibre.getInstance(this)

        // Pasang User-Agent sesuai kebijakan OpenStreetMap Tile Usage Policy
        val osmClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "KantinKita-FoodMapGIS-UNLA/1.0 (Android; Praktikum GIS)")
                    .build()
                chain.proceed(req)
            }
            .build()
        HttpRequestUtil.setOkHttpClient(osmClient)

        repository = FoodMapRepository(this)
        locationHelper = LocationHelper(this)
        networkMonitor = NetworkMonitor(this)
    }
}
