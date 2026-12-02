package com.unla.foodmapgis.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.unla.foodmapgis.data.model.GeoPointData
import com.unla.foodmapgis.data.model.Restaurant
import com.unla.foodmapgis.ui.theme.FoodMapColors
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val OSM_STYLE_JSON = """
{
  "version": 8,
  "name": "FoodMap OpenStreetMap",
  "sources": {
    "osm-raster-tiles": {
      "type": "raster",
      "tiles": [
        "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
      ],
      "tileSize": 256,
      "attribution": "© OpenStreetMap contributors"
    }
  },
  "layers": [
    {
      "id": "osm-base-layer",
      "type": "raster",
      "source": "osm-raster-tiles",
      "minzoom": 0,
      "maxzoom": 19
    }
  ]
}
"""

private const val SRC_ROUTE = "foodmap-route-src"
private const val SRC_USER = "foodmap-user-src"
private const val SRC_RESTAURANTS = "foodmap-restaurants-src"
private const val SRC_COURIER = "foodmap-courier-src"

private const val LAYER_ROUTE = "foodmap-route-layer"
private const val LAYER_USER_HALO = "foodmap-user-halo-layer"
private const val LAYER_USER_DOT = "foodmap-user-dot-layer"
private const val LAYER_RESTAURANTS = "foodmap-restaurants-layer"
private const val LAYER_COURIER = "foodmap-courier-layer"

private const val IMG_PIN_RED = "pin-restaurant-red"
private const val IMG_PIN_SELECTED = "pin-restaurant-selected"
private const val IMG_PIN_COURIER = "pin-courier-green"

/**
 * Fitur GIS #3 (Digital Mapping), #7 (Route Mapping), & #8 (Spatial Visualization).
 * Menggunakan MapLibre Android SDK + OpenStreetMap Tiles (100% gratis, tanpa API key Google & tanpa kartu kredit).
 */
@Composable
fun OsmMapView(
    userLocation: GeoPointData,
    restaurants: List<Restaurant> = emptyList(),
    selectedRestaurantId: String? = null,
    routePoints: List<GeoPointData> = emptyList(),
    courierLocation: GeoPointData? = null,
    isOnline: Boolean = true,
    isPickerMode: Boolean = false,
    recenterTrigger: Int = 0,
    focusTarget: GeoPointData? = null,
    focusTrigger: Int = 0,
    fitBoundsPoints: List<GeoPointData> = emptyList(),
    fitBoundsTrigger: Int = 0,
    fitBoundsToRoute: Boolean = false,
    onRestaurantTap: (String) -> Unit = {},
    onMapTap: (Double, Double) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val latestOnRestTap by rememberUpdatedState(onRestaurantTap)
    val latestOnMapTap by rememberUpdatedState(onMapTap)
    val latestIsPicker by rememberUpdatedState(isPickerMode)

    val mapView = remember {
        MapView(context).apply { onCreate(null) }
    }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    // Perbarui GeoJSON sources secara reaktif saat marker/lokasi/rute/kurir berubah
    LaunchedEffect(
        styleReady,
        userLocation,
        restaurants,
        selectedRestaurantId,
        routePoints,
        courierLocation
    ) {
        val map = mapRef ?: return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        if (!styleReady || !style.isFullyLoaded) return@LaunchedEffect

        updateGeoJsonSources(
            style = style,
            userLocation = userLocation,
            restaurants = restaurants,
            selectedRestaurantId = selectedRestaurantId,
            routePoints = routePoints,
            courierLocation = courierLocation
        )
    }

    // Fokus ulang ke posisi pengguna saat tombol "Posisi saya" ditekan (FR-16)
    LaunchedEffect(recenterTrigger, styleReady) {
        if (recenterTrigger > 0 && styleReady) {
            mapRef?.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(LatLng(userLocation.latitude, userLocation.longitude))
                        .zoom(15.2)
                        .build()
                ),
                550
            )
        }
    }

    // Auto-zoom mulus ke pin restoran yang dipilih (saat ketuk pin atau geser kartu < / >)
    LaunchedEffect(focusTrigger, focusTarget, styleReady) {
        if (focusTrigger > 0 && styleReady && focusTarget != null) {
            mapRef?.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(LatLng(focusTarget.latitude, focusTarget.longitude))
                        .zoom(16.0)
                        .build()
                ),
                600
            )
        }
    }

    // Fokus kamera ke seluruh marker restoran (misal tombol "Area UNLA")
    LaunchedEffect(fitBoundsTrigger, styleReady) {
        if (fitBoundsTrigger > 0 && styleReady && fitBoundsPoints.size >= 2) {
            val map = mapRef ?: return@LaunchedEffect
            try {
                val builder = LatLngBounds.Builder()
                fitBoundsPoints.forEach { builder.include(LatLng(it.latitude, it.longitude)) }
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 95), 650)
            } catch (_: Exception) {
            }
        }
    }

    // Sesuaikan kamera agar memuat seluruh rute (restoran → kurir → pelanggan) pada halaman pelacakan
    LaunchedEffect(fitBoundsToRoute, routePoints, styleReady) {
        if (fitBoundsToRoute && styleReady && routePoints.size >= 2) {
            val map = mapRef ?: return@LaunchedEffect
            try {
                val builder = LatLngBounds.Builder()
                routePoints.forEach { builder.include(LatLng(it.latitude, it.longitude)) }
                builder.include(LatLng(userLocation.latitude, userLocation.longitude))
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 110), 600)
            } catch (_: Exception) {
            }
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = {
                mapView.getMapAsync { map ->
                    mapRef = map
                    map.uiSettings.isCompassEnabled = true
                    map.uiSettings.isRotateGesturesEnabled = false
                    map.uiSettings.isAttributionEnabled = false
                    map.uiSettings.isLogoEnabled = false

                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(userLocation.latitude, userLocation.longitude))
                        .zoom(14.8)
                        .build()

                    map.setStyle(Style.Builder().fromJson(OSM_STYLE_JSON)) { style ->
                        style.addImage(IMG_PIN_RED, createRestaurantPinBitmap("#E24B4A", isSelected = false))
                        style.addImage(IMG_PIN_SELECTED, createRestaurantPinBitmap("#1D9E75", isSelected = true))
                        style.addImage(IMG_PIN_COURIER, createCourierBitmap())

                        style.addSource(GeoJsonSource(SRC_ROUTE))
                        style.addSource(GeoJsonSource(SRC_USER))
                        style.addSource(GeoJsonSource(SRC_RESTAURANTS))
                        style.addSource(GeoJsonSource(SRC_COURIER))

                        // Layer 1: Polyline rute pengantaran (Route Mapping - GIS #7)
                        style.addLayer(
                            LineLayer(LAYER_ROUTE, SRC_ROUTE).withProperties(
                                PropertyFactory.lineColor("#1D9E75"),
                                PropertyFactory.lineWidth(5.5f),
                                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
                            )
                        )

                        // Layer 2: Titik GPS pengguna biru #378ADD + halo akurasi (FR-13)
                        style.addLayer(
                            CircleLayer(LAYER_USER_HALO, SRC_USER).withProperties(
                                PropertyFactory.circleRadius(18f),
                                PropertyFactory.circleColor("#378ADD"),
                                PropertyFactory.circleOpacity(0.22f)
                            )
                        )
                        style.addLayer(
                            CircleLayer(LAYER_USER_DOT, SRC_USER).withProperties(
                                PropertyFactory.circleRadius(7.5f),
                                PropertyFactory.circleColor("#378ADD"),
                                PropertyFactory.circleStrokeWidth(2.8f),
                                PropertyFactory.circleStrokeColor("#FFFFFF")
                            )
                        )

                        // Layer 3: Persebaran marker restoran merah #E24B4A dengan ikon garpu-sendok (FR-14 & GIS #8)
                        style.addLayer(
                            SymbolLayer(LAYER_RESTAURANTS, SRC_RESTAURANTS).withProperties(
                                PropertyFactory.iconImage(Expression.get("icon")),
                                PropertyFactory.iconSize(0.76f),
                                PropertyFactory.iconAllowOverlap(true),
                                PropertyFactory.iconIgnorePlacement(true),
                                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM)
                            )
                        )

                        // Layer 4: Posisi kurir hijau tua #3B6D11 berputar mengikuti arah jalan (FR-32)
                        style.addLayer(
                            SymbolLayer(LAYER_COURIER, SRC_COURIER).withProperties(
                                PropertyFactory.iconImage(IMG_PIN_COURIER),
                                PropertyFactory.iconSize(0.82f),
                                PropertyFactory.iconRotate(Expression.get("bearing")),
                                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                                PropertyFactory.iconAllowOverlap(true),
                                PropertyFactory.iconIgnorePlacement(true)
                            )
                        )

                        styleReady = true
                        updateGeoJsonSources(
                            style = style,
                            userLocation = userLocation,
                            restaurants = restaurants,
                            selectedRestaurantId = selectedRestaurantId,
                            routePoints = routePoints,
                            courierLocation = courierLocation
                        )
                    }

                    map.addOnMapClickListener { latLng ->
                        if (latestIsPicker) {
                            latestOnMapTap(latLng.latitude, latLng.longitude)
                            return@addOnMapClickListener true
                        }
                        val screenPt = map.projection.toScreenLocation(latLng)
                        val hitFeatures = map.queryRenderedFeatures(screenPt, LAYER_RESTAURANTS)
                        val firstId = hitFeatures.firstOrNull()?.getStringProperty("id")
                        if (!firstId.isNullOrBlank()) {
                            latestOnRestTap(firstId)
                            true
                        } else {
                            false
                        }
                    }
                }
                mapView
            },
            modifier = Modifier.fillMaxSize()
        )

        // Kredit OpenStreetMap + MapLibre (wajib sesuai lisensi ODbL OSM)
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.88f))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = "© OpenStreetMap · MapLibre",
                fontSize = 10.sp,
                color = FoodMapColors.TextSecondary
            )
        }

        // Info ramah saat offline agar peta tidak membingungkan pengguna (Bagian 9.1)
        if (!isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(FoodMapColors.WarningBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Offline: Tile peta OSM membutuhkan koneksi internet",
                    fontSize = 11.sp,
                    color = FoodMapColors.WarningText
                )
            }
        }
    }
}

private fun updateGeoJsonSources(
    style: Style,
    userLocation: GeoPointData,
    restaurants: List<Restaurant>,
    selectedRestaurantId: String?,
    routePoints: List<GeoPointData>,
    courierLocation: GeoPointData?
) {
    style.getSourceAs<GeoJsonSource>(SRC_USER)?.setGeoJson(
        Feature.fromGeometry(Point.fromLngLat(userLocation.longitude, userLocation.latitude))
    )

    val restFeatures = restaurants.map { r ->
        Feature.fromGeometry(Point.fromLngLat(r.longitude, r.latitude)).apply {
            addStringProperty("id", r.restaurantId)
            addStringProperty("name", r.nama)
            addStringProperty(
                "icon",
                if (r.restaurantId == selectedRestaurantId) IMG_PIN_SELECTED else IMG_PIN_RED
            )
        }
    }
    style.getSourceAs<GeoJsonSource>(SRC_RESTAURANTS)?.setGeoJson(
        FeatureCollection.fromFeatures(restFeatures)
    )

    if (routePoints.size >= 2) {
        val lineCoords = routePoints.map { Point.fromLngLat(it.longitude, it.latitude) }
        style.getSourceAs<GeoJsonSource>(SRC_ROUTE)?.setGeoJson(
            Feature.fromGeometry(LineString.fromLngLats(lineCoords))
        )
    } else {
        style.getSourceAs<GeoJsonSource>(SRC_ROUTE)?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    }

    if (courierLocation != null) {
        val bearing = computeCourierBearing(courierLocation, routePoints, userLocation)
        val courierFeature = Feature.fromGeometry(
            Point.fromLngLat(courierLocation.longitude, courierLocation.latitude)
        ).apply {
            addNumberProperty("bearing", bearing)
        }
        style.getSourceAs<GeoJsonSource>(SRC_COURIER)?.setGeoJson(courierFeature)
    } else {
        style.getSourceAs<GeoJsonSource>(SRC_COURIER)?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    }
}

/**
 * Menghitung arah gerak (bearing 0..360° searah jarum jam dari Utara)
 * agar kursor panah kurir selalu menghadap ke arah tujuan / titik rute berikutnya.
 */
private fun computeCourierBearing(
    courier: GeoPointData,
    routePoints: List<GeoPointData>,
    destination: GeoPointData
): Float {
    val target = if (routePoints.size >= 2) {
        val closestIdx = routePoints.indices.minByOrNull { idx ->
            val p = routePoints[idx]
            val dLat = p.latitude - courier.latitude
            val dLng = p.longitude - courier.longitude
            dLat * dLat + dLng * dLng
        } ?: 0
        // Cari titik berikutnya yang cukup berjarak agar arah stabil
        var nextPt: GeoPointData? = null
        for (i in (closestIdx + 1) until routePoints.size) {
            val cand = routePoints[i]
            val dLat = cand.latitude - courier.latitude
            val dLng = cand.longitude - courier.longitude
            if (dLat * dLat + dLng * dLng > 1e-10) {
                nextPt = cand
                break
            }
        }
        nextPt ?: destination
    } else {
        destination
    }

    val dLat = target.latitude - courier.latitude
    val dLng = target.longitude - courier.longitude
    if (dLat * dLat + dLng * dLng < 1e-12) return 0f

    val lat1 = Math.toRadians(courier.latitude)
    val lat2 = Math.toRadians(target.latitude)
    val deltaLng = Math.toRadians(target.longitude - courier.longitude)
    val y = sin(deltaLng) * cos(lat2)
    val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(deltaLng)
    val deg = Math.toDegrees(atan2(y, x))
    return ((deg + 360.0) % 360.0).toFloat()
}

/**
 * Pin restoran modern beresolusi tinggi: kepala bulat proporsional + ekor pin halus +
 * border putih tajam + ikon garpu & sendok putih di tengah.
 */
private fun createRestaurantPinBitmap(fillHex: String, isSelected: Boolean): Bitmap {
    val w = if (isSelected) 114 else 96
    val h = if (isSelected) 136 else 116
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val cx = w / 2f
    val outerR = if (isSelected) 41f else 34f
    val cy = outerR + 10f
    val tipY = h - 10f

    // 1. Bayangan halus di bawah ujung pin
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(56, 0, 0, 0)
        style = Paint.Style.FILL
    }
    canvas.drawOval(
        RectF(cx - outerR * 0.44f, tipY - 4f, cx + outerR * 0.44f, tipY + 6f),
        shadowPaint
    )

    // 2. Halo lembut jika restoran sedang dipilih
    if (isSelected) {
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor(fillHex)
            alpha = 46
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, outerR + 8f, haloPaint)
    }

    // Helper path pin teardrop bulat sejati (tangent mulus, tanpa sudut runcing aneh)
    fun buildTeardropPath(radius: Float, bottomY: Float): Path {
        val p = Path()
        val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        // Busur atas-samping dari sudut 35° ke 145° (290° penuh melingkar di atas)
        p.arcTo(oval, 145f, 250f, true)
        val rightX = cx + radius * cos(Math.toRadians(35.0)).toFloat()
        val rightY = cy + radius * sin(Math.toRadians(35.0)).toFloat()
        val leftX = cx + radius * cos(Math.toRadians(145.0)).toFloat()
        val leftY = cy + radius * sin(Math.toRadians(145.0)).toFloat()

        p.cubicTo(
            rightX - radius * 0.14f, rightY + (bottomY - rightY) * 0.42f,
            cx + radius * 0.16f, bottomY - (bottomY - rightY) * 0.20f,
            cx, bottomY
        )
        p.cubicTo(
            cx - radius * 0.16f, bottomY - (bottomY - leftY) * 0.20f,
            leftX + radius * 0.14f, leftY + (bottomY - leftY) * 0.42f,
            leftX, leftY
        )
        p.close()
        return p
    }

    // 3. Silhouette border putih luar (bersih tanpa artefak miter pada ujung pin)
    val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawPath(buildTeardropPath(outerR, tipY), whitePaint)

    // 4. Isi pin warna utama (#E24B4A merah / #1D9E75 hijau terpilih)
    val innerR = outerR - 5.5f
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor(fillHex)
        style = Paint.Style.FILL
    }
    canvas.drawPath(buildTeardropPath(innerR, tipY - 6f), fillPaint)

    // 5. Ikon Garpu & Sendok putih tajam di tengah lingkaran pin
    val iconScale = innerR / 28f
    val utensilStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * iconScale
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val utensilFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
    }

    // Garpu (kiri)
    val forkX = cx - 7.5f * iconScale
    val topY = cy - 12f * iconScale
    val midY = cy - 2f * iconScale
    val botY = cy + 12f * iconScale
    // 3 gigi garpu
    canvas.drawLine(forkX - 3.6f * iconScale, topY, forkX - 3.6f * iconScale, midY - 1f, utensilStroke)
    canvas.drawLine(forkX, topY, forkX, midY, utensilStroke)
    canvas.drawLine(forkX + 3.6f * iconScale, topY, forkX + 3.6f * iconScale, midY - 1f, utensilStroke)
    // Lengkungan dasar garpu + gagang
    canvas.drawArc(
        RectF(forkX - 3.6f * iconScale, midY - 4f * iconScale, forkX + 3.6f * iconScale, midY + 3f * iconScale),
        0f, 180f, false, utensilStroke
    )
    canvas.drawLine(forkX, midY + 3f * iconScale, forkX, botY, utensilStroke)

    // Sendok (kanan)
    val spoonX = cx + 7.5f * iconScale
    canvas.drawOval(
        RectF(
            spoonX - 4.3f * iconScale,
            topY - 0.5f * iconScale,
            spoonX + 4.3f * iconScale,
            midY + 2.5f * iconScale
        ),
        utensilFill
    )
    canvas.drawLine(spoonX, midY + 1.5f * iconScale, spoonX, botY, utensilStroke)

    return bmp
}

/**
 * Marker kurir navigasi hijau tua (#3B6D11) beresolusi tinggi dengan panah arah tajam
 * (menghadap Utara pada 0°, lalu diputar otomatis oleh MapLibre sesuai bearing rute).
 */
private fun createCourierBitmap(): Bitmap {
    val size = 96
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f

    // Bayangan halus melingkar
    val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(60, 0, 0, 0)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy + 4f, size * 0.40f, shadow)

    // Lingkaran putih luar + isi hijau tua kurir (#3B6D11)
    val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, size * 0.40f, white)

    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#3B6D11")
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, size * 0.34f, bg)

    // Panah navigasi modern (menghadap atas = 0° Utara)
    val arrow = Path().apply {
        moveTo(cx, cy - 18f)
        lineTo(cx + 14f, cy + 13f)
        lineTo(cx, cy + 6f)
        lineTo(cx - 14f, cy + 13f)
        close()
    }
    canvas.drawPath(arrow, white)

    return bmp
}
