package com.unla.foodmapgis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unla.foodmapgis.data.model.OrderStatus
import com.unla.foodmapgis.ui.components.OfflineBanner
import com.unla.foodmapgis.ui.components.RestaurantCardItem
import com.unla.foodmapgis.ui.theme.FoodMapColors
import com.unla.foodmapgis.ui.viewmodel.MainViewModel

/**
 * Halaman 2: Beranda (matching Google Stitch Beranda + PRD FR-07 s.d. FR-11 & EX-03).
 * Menampilkan lokasi GPS, pencarian makanan, chip kategori, filter radius, dan daftar
 * "Terdekat dari kamu" yang otomatis terurut dari jarak Haversine terkecil.
 */
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onRequestGpsPermission: () -> Unit,
    onOpenManualLocationPicker: () -> Unit,
    onOpenRestaurant: (String) -> Unit,
    onOpenTracking: (String) -> Unit
) {
    val isOnline by viewModel.isOnline.collectAsState()
    val userLocation by viewModel.userLocation.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val maxRadiusKm by viewModel.maxRadiusKm.collectAsState()
    val restaurants by viewModel.filteredRestaurants.collectAsState()
    val allOrders by viewModel.allOrders.collectAsState()

    val pendingOfflineCount = allOrders.count { it.isPendingSync }
    val activeOrder = allOrders.firstOrNull { it.statusEnum() != OrderStatus.SELESAI }

    val categories = listOf("Semua", "Makanan berat", "Minuman", "Jajanan")
    val radiusOptions: List<Pair<String, Double?>> = listOf(
        "Semua jarak" to null,
        "≤ 1 km" to 1.0,
        "≤ 2 km" to 2.0,
        "≤ 5 km" to 5.0
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FoodMapColors.Background)
    ) {
        OfflineBanner(visible = !isOnline, pendingOrderCount = pendingOfflineCount)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Lokasi GPS (matching Stitch "Antar ke")
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenManualLocationPicker() }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(FoodMapColors.CampusGreenTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = "Lokasi GPS",
                                tint = FoodMapColors.CampusGreenDark,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    userLocation.isGpsActive -> "Antar ke · GPS aktif"
                                    userLocation.isManual -> "Antar ke · Titik manual"
                                    else -> "Antar ke (ketuk untuk ubah)"
                                },
                                fontSize = 12.sp,
                                color = if (userLocation.isGpsActive) FoodMapColors.MapUserBlue else FoodMapColors.TextSecondary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = userLocation.label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FoodMapColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = FoodMapColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Tombol refresh GPS cepat
                    Surface(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onRequestGpsPermission() },
                        shape = RoundedCornerShape(12.dp),
                        color = FoodMapColors.SurfaceCard
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.MyLocation,
                                contentDescription = "Perbarui GPS",
                                tint = FoodMapColors.MapUserBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Banner ramah jika izin GPS ditolak (TC-04)
            if (userLocation.permissionDenied) {
                item {
                    Surface(
                        color = FoodMapColors.WarningBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenManualLocationPicker() }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.LocationOff, null, tint = FoodMapColors.WarningText, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Izin GPS tidak aktif", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = FoodMapColors.WarningText)
                                Text(
                                    "Menampilkan jarak dari Kampus UNLA. Ketuk untuk pilih titik manual di peta.",
                                    fontSize = 12.sp,
                                    color = FoodMapColors.WarningText
                                )
                            }
                        }
                    }
                }
            }

            // Banner pesanan aktif agar langsung bisa melacak kurir
            if (activeOrder != null) {
                item {
                    Surface(
                        color = FoodMapColors.CampusGreenTint,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, FoodMapColors.Primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenTracking(activeOrder.orderId) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.LocalShipping, null, tint = FoodMapColors.CampusGreenDark, modifier = Modifier.size(22.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pesanan aktif: ${activeOrder.statusEnum().label}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FoodMapColors.CampusGreenDark
                                )
                                Text(
                                    text = "${activeOrder.restaurantNama} · Ketuk untuk lacak di peta",
                                    fontSize = 12.sp,
                                    color = FoodMapColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Headline (matching Stitch!)
            item {
                Text(
                    text = "Mau makan apa hari ini?",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    color = FoodMapColors.TextPrimary
                )
            }

            // Searchbar (FR-09)
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = viewModel::updateSearch,
                    singleLine = true,
                    placeholder = {
                        Text(
                            "Cari ayam geprek, bakso, kopi, atau warung...",
                            fontSize = 14.sp,
                            color = FoodMapColors.TextSecondary
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = FoodMapColors.TextSecondary, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateSearch("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Hapus", tint = FoodMapColors.TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = FoodMapColors.SurfaceCard,
                        unfocusedContainerColor = FoodMapColors.SurfaceCard,
                        focusedBorderColor = FoodMapColors.Primary,
                        unfocusedBorderColor = FoodMapColors.Outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Category Filter Chips (FR-08)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            val selected = selectedCategory == cat
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { viewModel.selectCategory(cat) },
                                shape = CircleShape,
                                color = if (selected) FoodMapColors.Primary else FoodMapColors.SurfaceCard,
                                border = if (selected) null else BorderStroke(1.dp, FoodMapColors.Outline)
                            ) {
                                Text(
                                    text = cat,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (selected) FoodMapColors.OnPrimary else FoodMapColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    // Filter radius jarak (EX-03: radius 1 s.d. 5 km)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        radiusOptions.forEach { (label, km) ->
                            val active = maxRadiusKm == km
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { viewModel.selectRadiusKm(km) },
                                shape = CircleShape,
                                color = if (active) FoodMapColors.CampusGreenTint else FoodMapColors.Background,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) FoodMapColors.Primary else FoodMapColors.Outline
                                )
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (active) FoodMapColors.CampusGreenDark else FoodMapColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Header Terdekat dari kamu (FR-10)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Terdekat dari kamu",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = FoodMapColors.TextPrimary
                    )
                    Text(
                        text = "${restaurants.size} tempat · Haversine",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = FoodMapColors.Primary
                    )
                }
            }

            if (restaurants.isEmpty()) {
                item {
                    Surface(
                        color = FoodMapColors.SurfaceCard,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Tidak ada restoran yang cocok", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "Coba ubah kata kunci, kategori, atau perbesar radius jarak.",
                                fontSize = 12.sp,
                                color = FoodMapColors.TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(restaurants, key = { it.restaurant.restaurantId }) { item ->
                    RestaurantCardItem(
                        item = item,
                        onClick = { onOpenRestaurant(item.restaurant.restaurantId) }
                    )
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}
