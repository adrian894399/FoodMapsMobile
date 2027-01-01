package com.unla.foodmapgis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unla.foodmapgis.data.gis.HaversineCalculator
import com.unla.foodmapgis.data.model.UserRole
import com.unla.foodmapgis.ui.components.OfflineBanner
import com.unla.foodmapgis.ui.theme.FoodMapColors
import com.unla.foodmapgis.ui.viewmodel.MainViewModel

/**
 * Tab ke-4: Profil Saya (matching Google Stitch Profil + Riwayat Pesanan,
 * Kontrol Uji Offline TC-13, Pindah Peran Demo, dan Ringkasan 8 Fitur GIS).
 */
@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    onOpenManualPicker: () -> Unit,
    onOpenOrderTracking: (String) -> Unit,
    onSwitchRole: (UserRole) -> Unit,
    onLogout: () -> Unit
) {
    val user by viewModel.currentUser.collectAsState()
    val userLocation by viewModel.userLocation.collectAsState()
    val orders by viewModel.allOrders.collectAsState()
    val restaurants by viewModel.allRestaurants.collectAsState()
    val foods by viewModel.allFoods.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val simOffline by viewModel.simulateOffline.collectAsState()
    val isServerConnected by viewModel.isServerConnected.collectAsState()
    val serverUrl by viewModel.serverUrl.collectAsState()

    var showGisSummary by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }

    if (showServerDialog) {
        AdminServerConfigDialog(
            currentUrl = serverUrl,
            isConnected = isServerConnected,
            onDismiss = { showServerDialog = false },
            onSave = { newUrl ->
                viewModel.updateAdminServerUrl(newUrl)
                showServerDialog = false
            }
        )
    }

    val myOrders = orders.filter { user == null || it.userId == user?.userId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FoodMapColors.Background)
    ) {
        OfflineBanner(visible = !isOnline, pendingOrderCount = orders.count { it.isPendingSync })

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text("Profil Saya", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = FoodMapColors.TextPrimary)
        }
        HorizontalDivider(color = FoodMapColors.Outline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Kartu Identitas Pengguna (matching Stitch!)
            item {
                val initials = (user?.nama ?: "AF")
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercase() }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FoodMapColors.SurfaceCard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(FoodMapColors.Primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(initials, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Color.White)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(user?.nama ?: "Pengguna", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                Surface(shape = CircleShape, color = FoodMapColors.CampusGreenTint) {
                                    Text(
                                        text = user?.roleEnum()?.label ?: "Pelanggan",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = FoodMapColors.CampusGreenDark,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(user?.email ?: "-", fontSize = 13.sp, color = FoodMapColors.TextSecondary)
                            Text(user?.noTelepon ?: "-", fontSize = 12.sp, color = FoodMapColors.TextSecondary)
                        }
                    }
                }
            }

            // Menu Akun (matching Stitch!)
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FoodMapColors.SurfaceCard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        ProfileMenuRow(
                            icon = Icons.Outlined.LocationOn,
                            title = "Alamat Tersimpan",
                            subtitle = userLocation.label,
                            onClick = onOpenManualPicker
                        )
                        HorizontalDivider(color = FoodMapColors.Outline)
                        ProfileMenuRow(
                            icon = if (isServerConnected) Icons.Outlined.CloudDone else Icons.Outlined.Storage,
                            title = if (isServerConnected) "Server Web Admin Terhubung (Real-Time)" else "Koneksi Server Web Admin",
                            subtitle = if (isServerConnected) "$serverUrl · Sinkron otomatis" else "$serverUrl · Ketuk untuk atur IP / USB",
                            onClick = { showServerDialog = true }
                        )
                        HorizontalDivider(color = FoodMapColors.Outline)
                        ProfileMenuRow(
                            icon = Icons.Outlined.Storage,
                            title = if (viewModel.repository.isFirebaseEnabled) "Firebase Firestore Aktif" else "Cache Lokal & Spatial Store",
                            subtitle = "${restaurants.count { it.isVisibleToCustomer() }} restoran aktif · ${foods.count { it.isApproved() }} menu disetujui",
                            onClick = { viewModel.refreshAdminSync() }
                        )
                        HorizontalDivider(color = FoodMapColors.Outline)
                        ProfileMenuRow(
                            icon = Icons.Outlined.Map,
                            title = "Ringkasan 8 Fitur GIS Wajib",
                            subtitle = if (showGisSummary) "Ketuk untuk tutup" else "Lihat pemetaan 8 fitur praktikum GIS",
                            onClick = { showGisSummary = !showGisSummary }
                        )
                    }
                }
            }

            if (showGisSummary) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FoodMapColors.CampusGreenTint,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("8 Fitur GIS Terimplementasi:", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = FoodMapColors.CampusGreenDark)
                            val list = listOf(
                                "1. GPS — FusedLocationProviderClient + izin runtime",
                                "2. Geolocation — Titik biru posisi pengguna & titik manual",
                                "3. Digital Mapping — MapLibre SDK + OpenStreetMap (Gratis)",
                                "4. Spatial Database — 7 tabel/koleksi (lat, lng, delivery_locations)",
                                "5. Nearest Restaurant — Urut jarak terkecil di Beranda",
                                "6. Distance Calculation — Rumus Haversine (R = 6.371 km)",
                                "7. Route Mapping — Polyline rute OSRM / waypoint pengantaran",
                                "8. Spatial Visualization — Persebaran 10 marker restoran"
                            )
                            list.forEach {
                                Text(it, fontSize = 12.sp, color = FoodMapColors.TextPrimary)
                            }
                        }
                    }
                }
            }

            // Toggle Simulasi Offline (TC-13)
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FoodMapColors.SurfaceCard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Outlined.CloudOff, null, tint = FoodMapColors.WarningText, modifier = Modifier.size(22.dp))
                            Column {
                                Text("Simulasi Mode Offline (Uji TC-13)", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    "Uji banner offline, cache lokal & antrean pesanan tanpa mematikan Wi-Fi",
                                    fontSize = 12.sp,
                                    color = FoodMapColors.TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = simOffline,
                            onCheckedChange = viewModel::setSimulateOffline,
                            colors = SwitchDefaults.colors(checkedTrackColor = FoodMapColors.Primary)
                        )
                    }
                }
            }

            // Pindah Peran Demo (Pelanggan / Restoran / Kurir — memudahkan demo presentasi!)
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FoodMapColors.SurfaceCard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.SwapHoriz, null, tint = FoodMapColors.Primary, modifier = Modifier.size(20.dp))
                            Text("Ganti Tampilan Peran (Demo Bagian 5 PRD)", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UserRole.entries.forEach { role ->
                                val active = user?.roleEnum() == role
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewModel.switchDemoRole(role, onSwitchRole) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) FoodMapColors.Primary else FoodMapColors.Background,
                                    border = if (active) null else BorderStroke(1.dp, FoodMapColors.Outline)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = role.label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (active) Color.White else FoodMapColors.TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Riwayat Pesanan (klik untuk buka pelacakan!)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.ReceiptLong, null, tint = FoodMapColors.Primary, modifier = Modifier.size(20.dp))
                        Text("Riwayat Pesanan (${myOrders.size})", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }

                    if (myOrders.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FoodMapColors.SurfaceCard,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Belum ada pesanan. Coba pesan dari restoran terdekat untuk melihat pelacakan real-time.",
                                fontSize = 13.sp,
                                color = FoodMapColors.TextSecondary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        myOrders.take(5).forEach { ord ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = FoodMapColors.SurfaceCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenOrderTracking(ord.orderId) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("#${ord.orderId} · ${ord.restaurantNama}", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text(
                                            text = "${ord.statusEnum().label} · ${HaversineCalculator.formatRupiah(ord.total)}",
                                            fontSize = 12.sp,
                                            color = FoodMapColors.Primary
                                        )
                                    }
                                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = FoodMapColors.TextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // Tombol Keluar Outline Merah (matching Stitch!)
            item {
                OutlinedButton(
                    onClick = {
                        viewModel.logout()
                        onLogout()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, FoodMapColors.Error),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = FoodMapColors.Error)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Keluar", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(FoodMapColors.Background),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = FoodMapColors.TextPrimary, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, fontSize = 12.sp, color = FoodMapColors.TextSecondary)
            }
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = FoodMapColors.TextSecondary, modifier = Modifier.size(20.dp))
    }
}
