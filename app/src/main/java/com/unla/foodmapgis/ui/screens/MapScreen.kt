package com.unla.foodmapgis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unla.foodmapgis.data.gis.HaversineCalculator
import com.unla.foodmapgis.data.model.GeoPointData
import com.unla.foodmapgis.data.seed.SeedData
import com.unla.foodmapgis.ui.components.FoodThumbnail
import com.unla.foodmapgis.ui.components.OfflineBanner
import com.unla.foodmapgis.ui.components.OsmMapView
import com.unla.foodmapgis.ui.components.PrimaryActionButton
import com.unla.foodmapgis.ui.components.RatingPill
import com.unla.foodmapgis.ui.theme.FoodMapColors
import com.unla.foodmapgis.ui.viewmodel.MainViewModel

/**
 * Halaman 3: Peta GIS (FR-12 s.d. FR-17, GIS #3 Digital Mapping & #8 Spatial Visualization).
 * Dilengkapi:
 * - Peta MapLibre + OpenStreetMap gratis (titik biru GPS #378ADD + 10 marker merah restoran #E24B4A)
 * - Tombol cepat "Area UNLA" & "Simulasi di UNLA" untuk langsung fokus ke 10 restoran sekitar kampus
 * - Navigasi geser restoran (< 1 / 10 >) + daftar cepat dengan auto-zoom ke pin terpilih
 * - Mode Pilih Titik Manual (TC-04 & FR-26)
 */
@Composable
fun MapScreen(
    viewModel: MainViewModel,
    startInPickerMode: Boolean = false,
    onRequestGpsPermission: () -> Unit,
    onOpenRestaurant: (String) -> Unit,
    onPickerDone: () -> Unit = {}
) {
    val isOnline by viewModel.isOnline.collectAsState()
    val userLocation by viewModel.userLocation.collectAsState()
    val filteredRestaurants by viewModel.filteredRestaurants.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val selectedId by viewModel.selectedMapRestaurantId.collectAsState()
    val allOrders by viewModel.allOrders.collectAsState()

    var recenterTrigger by remember { mutableIntStateOf(0) }
    var focusTarget by remember { mutableStateOf<GeoPointData?>(null) }
    var focusTrigger by remember { mutableIntStateOf(0) }
    var fitBoundsTrigger by remember { mutableIntStateOf(0) }
    var isPickerMode by remember { mutableStateOf(startInPickerMode) }

    val selectedIndex = remember(filteredRestaurants, selectedId) {
        val idx = filteredRestaurants.indexOfFirst { it.restaurant.restaurantId == selectedId }
        if (idx >= 0) idx else 0
    }
    val selectedItem = filteredRestaurants.getOrNull(selectedIndex)

    // Saat pertama membuka Peta (bukan picker mode), otomatis tampilkan seluruh area 10 restoran UNLA
    LaunchedEffect(filteredRestaurants.isNotEmpty(), startInPickerMode) {
        if (!startInPickerMode && filteredRestaurants.size >= 2 && fitBoundsTrigger == 0) {
            fitBoundsTrigger = 1
        }
    }

    fun selectAndZoomTo(index: Int) {
        val item = filteredRestaurants.getOrNull(index) ?: return
        viewModel.selectMapRestaurant(item.restaurant.restaurantId)
        focusTarget = GeoPointData(item.restaurant.latitude, item.restaurant.longitude)
        focusTrigger += 1
    }

    val categories = listOf("Semua", "Makanan berat", "Minuman", "Jajanan")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FoodMapColors.Background)
    ) {
        OfflineBanner(visible = !isOnline, pendingOrderCount = allOrders.count { it.isPendingSync })

        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPickerMode) "Pilih Lokasi Manual di Peta" else "Peta Sekitar Kampus",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = FoodMapColors.TextPrimary
                    )
                    Text(
                        text = if (isPickerMode) {
                            "Ketuk titik mana saja pada peta OSM untuk set lokasi kirim"
                        } else {
                            "${filteredRestaurants.size} restoran · MapLibre + OpenStreetMap"
                        },
                        fontSize = 12.sp,
                        color = FoodMapColors.TextSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Toggle mode Pilih Titik Manual (TC-04 / FR-26)
                    Surface(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { isPickerMode = !isPickerMode },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isPickerMode) FoodMapColors.Primary else FoodMapColors.SurfaceCard
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.EditLocationAlt,
                                contentDescription = "Pilih titik manual",
                                tint = if (isPickerMode) Color.White else FoodMapColors.TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Tombol Posisi Saya (FR-16)
                    Surface(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onRequestGpsPermission()
                                recenterTrigger += 1
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = FoodMapColors.SurfaceCard
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.MyLocation,
                                contentDescription = "Posisi saya",
                                tint = FoodMapColors.MapUserBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (!isPickerMode) {
                // Filter kategori
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val active = selectedCategory == cat
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.selectCategory(cat)
                                    fitBoundsTrigger += 1
                                },
                            shape = CircleShape,
                            color = if (active) FoodMapColors.Primary else FoodMapColors.SurfaceCard,
                            border = if (active) null else BorderStroke(1.dp, FoodMapColors.Outline)
                        ) {
                            Text(
                                text = cat,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (active) Color.White else FoodMapColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Tombol cepat Area UNLA & Simulasi Lokasi di Kampus UNLA
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { fitBoundsTrigger += 1 },
                        shape = RoundedCornerShape(10.dp),
                        color = FoodMapColors.CampusGreenTint,
                        border = BorderStroke(1.dp, FoodMapColors.Primary)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Outlined.LocationCity, null, tint = FoodMapColors.CampusGreenDark, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Area UNLA (${filteredRestaurants.size} Resto)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = FoodMapColors.CampusGreenDark
                            )
                        }
                    }

                    val isAtCampusDemo = userLocation.isManual &&
                        kotlin.math.abs(userLocation.latitude - SeedData.CAMPUS_LAT) < 0.0005
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                viewModel.setCampusDemoLocation()
                                focusTarget = GeoPointData(SeedData.CAMPUS_LAT, SeedData.CAMPUS_LNG)
                                focusTrigger += 1
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isAtCampusDemo) FoodMapColors.MapUserBlue else FoodMapColors.SurfaceCard,
                        border = if (isAtCampusDemo) null else BorderStroke(1.dp, FoodMapColors.Outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.School,
                                contentDescription = null,
                                tint = if (isAtCampusDemo) Color.White else FoodMapColors.MapUserBlue,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isAtCampusDemo) "Posisi: Kampus UNLA" else "Simulasi di Kampus UNLA",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isAtCampusDemo) Color.White else FoodMapColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // MapLibre OpenStreetMap Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(14.dp))
        ) {
            OsmMapView(
                userLocation = GeoPointData(userLocation.latitude, userLocation.longitude),
                restaurants = filteredRestaurants.map { it.restaurant },
                selectedRestaurantId = selectedItem?.restaurant?.restaurantId,
                isOnline = isOnline,
                isPickerMode = isPickerMode,
                recenterTrigger = recenterTrigger,
                focusTarget = focusTarget,
                focusTrigger = focusTrigger,
                fitBoundsPoints = filteredRestaurants.map { GeoPointData(it.restaurant.latitude, it.restaurant.longitude) },
                fitBoundsTrigger = fitBoundsTrigger,
                onRestaurantTap = { restId ->
                    val idx = filteredRestaurants.indexOfFirst { it.restaurant.restaurantId == restId }
                    if (idx >= 0) selectAndZoomTo(idx)
                },
                onMapTap = { lat, lng ->
                    viewModel.setManualLocation(lat, lng)
                },
                modifier = Modifier.fillMaxSize()
            )

            // Legenda GIS sudut kanan atas
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                shape = RoundedCornerShape(10.dp),
                color = Color.White.copy(alpha = 0.93f),
                border = BorderStroke(1.dp, FoodMapColors.Outline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LegendDot(FoodMapColors.MapUserBlue, "Kamu")
                    LegendDot(FoodMapColors.MapRestaurantRed, "Resto")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Kartu Bawah: Konfirmasi Titik Manual ATAU Preview Restoran + Navigasi Geser 1 / 10
        if (isPickerMode) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = FoodMapColors.SurfaceCard
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Koordinat Terpilih: %.5f, %.5f".format(userLocation.latitude, userLocation.longitude),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = FoodMapColors.MapUserBlue
                    )
                    Text(
                        text = userLocation.label,
                        fontSize = 13.sp,
                        color = FoodMapColors.TextSecondary
                    )
                    PrimaryActionButton(
                        text = "Gunakan Lokasi Ini",
                        onClick = {
                            isPickerMode = false
                            onPickerDone()
                        }
                    )
                }
            }
        } else if (selectedItem != null) {
            val r = selectedItem.restaurant
            val total = filteredRestaurants.size

            // Strip cepat daftar semua restoran yang bisa digeser horizontal & langsung auto-zoom
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                filteredRestaurants.forEachIndexed { idx, entry ->
                    val isCurrent = idx == selectedIndex
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { selectAndZoomTo(idx) },
                        shape = CircleShape,
                        color = if (isCurrent) FoodMapColors.CampusGreenTint else FoodMapColors.SurfaceCard,
                        border = BorderStroke(
                            1.dp,
                            if (isCurrent) FoodMapColors.Primary else FoodMapColors.Outline
                        )
                    ) {
                        Text(
                            text = "${idx + 1}. ${entry.restaurant.nama.substringBefore(" ")} · ${HaversineCalculator.formatDistance(entry.distanceKm)}",
                            fontSize = 11.sp,
                            fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Normal,
                            color = if (isCurrent) FoodMapColors.CampusGreenDark else FoodMapColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(14.dp),
                color = FoodMapColors.SurfaceCard
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header navigasi geser < 1 / 10 >
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val prev = if (selectedIndex <= 0) total - 1 else selectedIndex - 1
                                    selectAndZoomTo(prev)
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = FoodMapColors.Background,
                            border = BorderStroke(1.dp, FoodMapColors.Outline)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Sebelumnya", modifier = Modifier.size(18.dp))
                            }
                        }

                        Text(
                            text = "Restoran ${selectedIndex + 1} / $total · ${r.kategori}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = FoodMapColors.CampusGreenDark
                        )

                        Surface(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val next = (selectedIndex + 1) % total
                                    selectAndZoomTo(next)
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = FoodMapColors.Background,
                            border = BorderStroke(1.dp, FoodMapColors.Outline)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Berikutnya", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FoodThumbnail(url = r.foto, contentDescription = r.nama, size = 68.dp, cornerRadius = 8.dp)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = r.nama,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FoodMapColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                RatingPill(r.rating)
                            }
                            Text(
                                text = r.alamat,
                                fontSize = 12.sp,
                                color = FoodMapColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.NearMe, null, tint = FoodMapColors.Primary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "${HaversineCalculator.formatDistance(selectedItem.distanceKm)} (Haversine)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FoodMapColors.CampusGreenDark
                                )
                                Text("·", fontSize = 12.sp, color = FoodMapColors.TextSecondary)
                                Text(
                                    text = "%.4f, %.4f".format(r.latitude, r.longitude),
                                    fontSize = 11.sp,
                                    color = FoodMapColors.TextSecondary
                                )
                            }
                        }
                    }

                    // Satu tombol utama hijau pada layar: "Lihat Menu" (FR-17)
                    PrimaryActionButton(
                        text = "Lihat Menu",
                        onClick = { onOpenRestaurant(r.restaurantId) }
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, fontSize = 11.sp, color = FoodMapColors.TextPrimary)
    }
}
