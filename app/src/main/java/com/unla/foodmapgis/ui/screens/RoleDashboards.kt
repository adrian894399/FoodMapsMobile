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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unla.foodmapgis.data.gis.HaversineCalculator
import com.unla.foodmapgis.data.model.GeoPointData
import com.unla.foodmapgis.data.model.OrderStatus
import com.unla.foodmapgis.data.model.UserRole
import com.unla.foodmapgis.ui.components.OfflineBanner
import com.unla.foodmapgis.ui.components.OsmMapView
import com.unla.foodmapgis.ui.components.PrimaryActionButton
import com.unla.foodmapgis.ui.components.SecondaryOutlineButton
import com.unla.foodmapgis.ui.theme.FoodMapColors
import com.unla.foodmapgis.ui.viewmodel.MainViewModel

/**
 * Tampilan Peran Restoran (PRD Bagian 5):
 * Melihat pesanan masuk dan memperbarui status (Menunggu konfirmasi → Diproses → Diantar).
 */
@Composable
fun RestaurantDashboardScreen(
    viewModel: MainViewModel,
    onSwitchToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val user by viewModel.currentUser.collectAsState()
    val orders by viewModel.allOrders.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()

    val menungguCount = orders.count { it.statusEnum() == OrderStatus.MENUNGGU }
    val diprosesCount = orders.count { it.statusEnum() == OrderStatus.DIPROSES }
    val selesaiCount = orders.count { it.statusEnum() == OrderStatus.SELESAI }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FoodMapColors.Background)
    ) {
        OfflineBanner(visible = !isOnline, pendingOrderCount = orders.count { it.isPendingSync })

        RoleTopBar(
            title = user?.nama ?: "Dashboard Restoran",
            subtitle = "Peran: Restoran · Kelola Pesanan Masuk",
            onSwitchCustomer = {
                viewModel.switchDemoRole(UserRole.PELANGGAN) { onSwitchToCustomer() }
            },
            onLogout = {
                viewModel.logout()
                onLogout()
            }
        )
        HorizontalDivider(color = FoodMapColors.Outline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiBox("$menungguCount", "Menunggu", Modifier.weight(1f))
                    KpiBox("$diprosesCount", "Diproses", Modifier.weight(1f))
                    KpiBox("$selesaiCount", "Selesai", Modifier.weight(1f))
                }
            }

            item {
                Text("Daftar Pesanan Masuk", fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }

            if (orders.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FoodMapColors.SurfaceCard,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Belum ada pesanan masuk", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "Buat pesanan dari akun Pelanggan untuk menguji pembaruan status real-time (TC-12).",
                                fontSize = 12.sp,
                                color = FoodMapColors.TextSecondary
                            )
                            SecondaryOutlineButton(
                                text = "Beralih ke Akun Pelanggan",
                                onClick = {
                                    viewModel.switchDemoRole(UserRole.PELANGGAN) { onSwitchToCustomer() }
                                }
                            )
                        }
                    }
                }
            } else {
                items(orders, key = { it.orderId }) { order ->
                    val status = order.statusEnum()
                    val details = viewModel.getOrderDetails(order.orderId)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FoodMapColors.SurfaceCard,
                        border = if (status == OrderStatus.MENUNGGU) BorderStroke(1.2.dp, FoodMapColors.Primary) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("#${order.orderId} · ${order.userName}", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Surface(
                                    shape = CircleShape,
                                    color = if (status == OrderStatus.MENUNGGU) FoodMapColors.WarningBg else FoodMapColors.CampusGreenTint
                                ) {
                                    Text(
                                        text = status.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (status == OrderStatus.MENUNGGU) FoodMapColors.WarningText else FoodMapColors.CampusGreenDark,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Text(order.restaurantNama, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = FoodMapColors.Primary)
                            details.forEach { d ->
                                Text("• ${d.jumlah}× ${d.namaMakanan}", fontSize = 12.sp, color = FoodMapColors.TextSecondary)
                            }
                            Text(
                                text = "Total: ${HaversineCalculator.formatRupiah(order.total)} · ${order.alamatLabel}",
                                fontSize = 12.sp,
                                color = FoodMapColors.TextSecondary
                            )

                            when (status) {
                                OrderStatus.MENUNGGU -> PrimaryActionButton(
                                    text = "Terima & Ubah ke \"Diproses\"",
                                    onClick = { viewModel.updateOrderStatus(order.orderId, OrderStatus.DIPROSES) }
                                )
                                OrderStatus.DIPROSES -> SecondaryOutlineButton(
                                    text = "Serahkan ke Kurir (\"Diantar\")",
                                    onClick = { viewModel.updateOrderStatus(order.orderId, OrderStatus.DIANTAR) }
                                )
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tampilan Peran Kurir (PRD Bagian 5):
 * Melihat pesanan aktif, peta rute pengantaran, mengirim simulasi posisi tiap 2 detik
 * ke delivery_locations, dan menandai pesanan selesai.
 */
@Composable
fun CourierDashboardScreen(
    viewModel: MainViewModel,
    onSwitchToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val user by viewModel.currentUser.collectAsState()
    val orders by viewModel.allOrders.collectAsState()
    val route by viewModel.activeRoute.collectAsState()
    val courierPos by viewModel.courierPosition.collectAsState()
    val isSimRunning by viewModel.isCourierSimRunning.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()

    val activeOrder = orders.firstOrNull { it.statusEnum() != OrderStatus.SELESAI }

    LaunchedEffect(activeOrder?.orderId) {
        if (activeOrder != null) {
            viewModel.openOrderTracking(activeOrder.orderId, autoStartSimulation = false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FoodMapColors.Background)
    ) {
        OfflineBanner(visible = !isOnline, pendingOrderCount = orders.count { it.isPendingSync })

        RoleTopBar(
            title = user?.nama ?: "Dashboard Kurir",
            subtitle = "Peran: Kurir · Simulasi Pengantaran GIS",
            onSwitchCustomer = {
                viewModel.switchDemoRole(UserRole.PELANGGAN) { onSwitchToCustomer() }
            },
            onLogout = {
                viewModel.logout()
                onLogout()
            }
        )
        HorizontalDivider(color = FoodMapColors.Outline)

        if (activeOrder == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.TwoWheeler, null, tint = FoodMapColors.MapCourierGreen, modifier = Modifier.size(44.dp))
                    Text("Belum ada pengantaran aktif", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "Buat pesanan dari akun Pelanggan untuk mencoba simulasi pengiriman titik koordinat kurir.",
                        fontSize = 13.sp,
                        color = FoodMapColors.TextSecondary
                    )
                    PrimaryActionButton(
                        text = "Beralih ke Akun Pelanggan",
                        onClick = {
                            viewModel.switchDemoRole(UserRole.PELANGGAN) { onSwitchToCustomer() }
                        }
                    )
                }
            }
            return
        }

        val rest = viewModel.getRestaurantById(activeOrder.restaurantId)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    OsmMapView(
                        userLocation = GeoPointData(activeOrder.alamatLat, activeOrder.alamatLng),
                        restaurants = listOfNotNull(rest),
                        routePoints = route?.points ?: emptyList(),
                        courierLocation = courierPos,
                        isOnline = isOnline,
                        fitBoundsToRoute = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FoodMapColors.SurfaceCard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Antar #${activeOrder.orderId} · ${activeOrder.statusEnum().label}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text("Ambil: ${activeOrder.restaurantNama}", fontSize = 13.sp, color = FoodMapColors.TextSecondary)
                        Text("Tujuan: ${activeOrder.userName} · ${activeOrder.alamatLabel}", fontSize = 13.sp, color = FoodMapColors.TextSecondary)
                        if (courierPos != null) {
                            Text(
                                text = "Koordinat kurir saat ini: %.5f, %.5f".format(courierPos!!.latitude, courierPos!!.longitude),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = FoodMapColors.MapCourierGreen
                            )
                        }
                    }
                }
            }

            item {
                PrimaryActionButton(
                    text = if (isSimRunning) "Jeda Simulasi Pergerakan (2 dtk)" else "Mulai Simulasi Kirim Lokasi (2 dtk)",
                    onClick = {
                        if (isSimRunning) viewModel.stopCourierSimulation()
                        else viewModel.startCourierSimulation(activeOrder.orderId)
                    }
                )
            }

            item {
                SecondaryOutlineButton(
                    text = "Tandai Pesanan Selesai",
                    onClick = {
                        viewModel.stopCourierSimulation()
                        viewModel.updateOrderStatus(activeOrder.orderId, OrderStatus.SELESAI)
                    }
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun RoleTopBar(
    title: String,
    subtitle: String,
    onSwitchCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 12.sp, color = FoodMapColors.Primary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onSwitchCustomer),
                shape = RoundedCornerShape(10.dp),
                color = FoodMapColors.CampusGreenTint
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.SwapHoriz, "Ke Pelanggan", tint = FoodMapColors.CampusGreenDark, modifier = Modifier.size(20.dp))
                }
            }
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onLogout),
                shape = RoundedCornerShape(10.dp),
                color = FoodMapColors.SurfaceCard
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, "Keluar", tint = FoodMapColors.Error, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun KpiBox(value: String, label: String, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = FoodMapColors.SurfaceCard
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = FoodMapColors.Primary)
            Text(label, fontSize = 12.sp, color = FoodMapColors.TextSecondary)
        }
    }
}
