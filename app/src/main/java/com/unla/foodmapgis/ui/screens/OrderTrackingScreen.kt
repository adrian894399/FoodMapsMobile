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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Route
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unla.foodmapgis.data.gis.HaversineCalculator
import com.unla.foodmapgis.data.model.GeoPointData
import com.unla.foodmapgis.data.model.OrderStatus
import com.unla.foodmapgis.ui.components.OfflineBanner
import com.unla.foodmapgis.ui.components.OsmMapView
import com.unla.foodmapgis.ui.components.PrimaryActionButton
import com.unla.foodmapgis.ui.components.SecondaryOutlineButton
import com.unla.foodmapgis.ui.theme.FoodMapColors
import com.unla.foodmapgis.ui.viewmodel.MainViewModel

/**
 * Halaman 6: Pelacakan Pesanan (matching Google Stitch Pelacakan Pesanan + PRD FR-30 s.d. FR-36).
 * Menampilkan peta MapLibre OSM dengan marker restoran (#E24B4A), pelanggan (#378ADD),
 * kurir bergerak (#3B6D11), rute polyline (#1D9E75), estimasi jarak/waktu tiba, dan stepper 4 status real-time.
 */
@Composable
fun OrderTrackingScreen(
    orderId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val isOnline by viewModel.isOnline.collectAsState()
    val orders by viewModel.allOrders.collectAsState()
    val route by viewModel.activeRoute.collectAsState()
    val courierPos by viewModel.courierPosition.collectAsState()
    val isSimRunning by viewModel.isCourierSimRunning.collectAsState()
    val deliveryLogs by viewModel.allDeliveryLocations.collectAsState()

    LaunchedEffect(orderId) {
        viewModel.openOrderTracking(orderId, autoStartSimulation = false)
    }

    val order = orders.firstOrNull { it.orderId == orderId }
    if (order == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Pesanan tidak ditemukan")
        }
        return
    }

    val restaurant = viewModel.getRestaurantById(order.restaurantId)
    val details = viewModel.getOrderDetails(orderId)
    val currentStatus = order.statusEnum()
    val orderLogs = deliveryLogs.filter { it.orderId == orderId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FoodMapColors.Background)
    ) {
        OfflineBanner(visible = !isOnline, pendingOrderCount = orders.count { it.isPendingSync })

        // Top Header (matching Stitch!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onBack),
                    shape = RoundedCornerShape(12.dp),
                    color = FoodMapColors.SurfaceCard
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Kembali", modifier = Modifier.size(20.dp))
                    }
                }
                Column {
                    Text("Lacak Pesanan", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text("#${order.orderId}", fontSize = 12.sp, color = FoodMapColors.TextSecondary)
                }
            }

            Surface(
                shape = CircleShape,
                color = if (order.isPendingSync) FoodMapColors.WarningBg else FoodMapColors.CampusGreenTint
            ) {
                Text(
                    text = if (order.isPendingSync) "Antrean Offline" else currentStatus.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (order.isPendingSync) FoodMapColors.WarningText else FoodMapColors.CampusGreenDark,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
        HorizontalDivider(color = FoodMapColors.Outline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Peta Pelacakan Real-Time MapLibre OSM (FR-30, FR-31, FR-32, FR-33)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(276.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    OsmMapView(
                        userLocation = GeoPointData(order.alamatLat, order.alamatLng),
                        restaurants = listOfNotNull(restaurant),
                        selectedRestaurantId = null,
                        routePoints = route?.points ?: emptyList(),
                        courierLocation = courierPos,
                        isOnline = isOnline,
                        fitBoundsToRoute = true,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Legenda 3 marker GIS
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.93f),
                        border = BorderStroke(1.dp, FoodMapColors.Outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackLegendDot(FoodMapColors.MapRestaurantRed, "Resto")
                            TrackLegendDot(FoodMapColors.MapCourierGreen, "Kurir")
                            TrackLegendDot(FoodMapColors.MapUserBlue, "Kamu")
                        }
                    }
                }
            }

            // Info Estimasi Jarak Jalan vs Haversine (FR-36 & EX-04)
            if (route != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FoodMapColors.CampusGreenTint,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Route, null, tint = FoodMapColors.CampusGreenDark, modifier = Modifier.size(20.dp))
                            Column {
                                Text(
                                    text = "Tiba ~${route!!.etaMinutes} menit · Jarak rute ${HaversineCalculator.formatDistance(route!!.roadDistanceKm)}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FoodMapColors.CampusGreenDark
                                )
                                val srcLabel = if (route!!.isFromOsrm) "OSRM OSM" else "Simulasi rute"
                                Text(
                                    text = "Garis lurus Haversine: ${HaversineCalculator.formatDistance(route!!.straightDistanceKm)} ($srcLabel · ${orderLogs.size} log posisi)",
                                    fontSize = 11.sp,
                                    color = FoodMapColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Kartu Kurir + Stepper Status 4 Tahap (matching Stitch!)
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = FoodMapColors.SurfaceCard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Info Kurir
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(FoodMapColors.MapCourierGreen),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.TwoWheeler, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                }
                                Column {
                                    Text(order.courierNama.ifBlank { "Kang Rudi" }, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                    val coordText = if (courierPos != null) {
                                        "GPS: %.5f, %.5f".format(courierPos!!.latitude, courierPos!!.longitude)
                                    } else {
                                        order.courierTelepon
                                    }
                                    Text(coordText, fontSize = 12.sp, color = FoodMapColors.TextSecondary)
                                }
                            }

                            // Tombol kontrol simulasi gerak kurir tiap 2 detik
                            if (currentStatus != OrderStatus.SELESAI) {
                                Surface(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (isSimRunning) viewModel.stopCourierSimulation()
                                            else viewModel.startCourierSimulation(orderId)
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = FoodMapColors.Background,
                                    border = BorderStroke(1.dp, FoodMapColors.Outline)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isSimRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                            contentDescription = "Simulasi kurir",
                                            tint = FoodMapColors.Primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = FoodMapColors.Outline)

                        // Stepper Status 4 Tahap Real-Time (FR-34 & FR-35)
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OrderStatus.entries.forEach { step ->
                                val isDone = step.stepIndex < currentStatus.stepIndex ||
                                    (currentStatus == OrderStatus.SELESAI && step == OrderStatus.SELESAI)
                                val isActive = step == currentStatus && currentStatus != OrderStatus.SELESAI

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isActive -> FoodMapColors.Primary
                                                    isDone -> FoodMapColors.CampusGreenTint
                                                    else -> FoodMapColors.Background
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                isDone -> Icons.Outlined.Check
                                                isActive -> Icons.Outlined.DeliveryDining
                                                else -> Icons.Outlined.RadioButtonUnchecked
                                            },
                                            contentDescription = null,
                                            tint = when {
                                                isActive -> Color.White
                                                isDone -> FoodMapColors.CampusGreenDark
                                                else -> FoodMapColors.TextSecondary
                                            },
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    Text(
                                        text = step.label,
                                        fontSize = 14.sp,
                                        fontWeight = if (isActive || isDone) FontWeight.Medium else FontWeight.Normal,
                                        color = when {
                                            isActive -> FoodMapColors.CampusGreenDark
                                            isDone -> FoodMapColors.TextPrimary
                                            else -> FoodMapColors.TextSecondary
                                        }
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = FoodMapColors.Outline)

                        // Ringkasan Pesanan
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Restoran", fontSize = 13.sp, color = FoodMapColors.TextSecondary)
                                Text(
                                    text = order.restaurantNama,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            details.forEach { d ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${d.jumlah}× ${d.namaMakanan}", fontSize = 12.sp, color = FoodMapColors.TextSecondary)
                                    Text(HaversineCalculator.formatRupiah(d.harga * d.jumlah), fontSize = 12.sp)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total (${order.metodePembayaran})", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    text = HaversineCalculator.formatRupiah(order.total),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FoodMapColors.Primary
                                )
                            }
                        }
                    }
                }
            }

            // Aksi bawah: Konfirmasi selesai atau ulangi simulasi
            item {
                if (currentStatus != OrderStatus.SELESAI) {
                    PrimaryActionButton(
                        text = "Konfirmasi Pesanan Diterima",
                        onClick = {
                            viewModel.stopCourierSimulation()
                            viewModel.updateOrderStatus(orderId, OrderStatus.SELESAI)
                        }
                    )
                } else {
                    SecondaryOutlineButton(
                        text = "Kembali ke Beranda",
                        onClick = onBack
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun TrackLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, fontSize = 11.sp, color = FoodMapColors.TextPrimary)
    }
}
