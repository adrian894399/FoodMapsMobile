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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.unla.foodmapgis.ui.components.FoodThumbnail
import com.unla.foodmapgis.ui.components.OfflineBanner
import com.unla.foodmapgis.ui.components.PrimaryActionButton
import com.unla.foodmapgis.ui.theme.FoodMapColors
import com.unla.foodmapgis.ui.viewmodel.MainViewModel

/**
 * Halaman 5: Keranjang dan Pemesanan (matching Google Stitch Keranjang + PRD FR-23 s.d. FR-29).
 * Menampilkan item keranjang (1 restoran per pesanan), stepper ubah jumlah/hapus,
 * alamat pengiriman otomatis GPS + "Ubah di peta", pembayaran simulasi, total, dan tombol "Pesan".
 */
@Composable
fun CartScreen(
    viewModel: MainViewModel,
    onAddMoreMenu: (String) -> Unit,
    onChangeLocationOnMap: () -> Unit,
    onBrowseHome: () -> Unit,
    onOrderPlaced: (String) -> Unit
) {
    val isOnline by viewModel.isOnline.collectAsState()
    val cartItems by viewModel.cartItems.collectAsState()
    val cartRestId by viewModel.cartRestaurantId.collectAsState()
    val userLocation by viewModel.userLocation.collectAsState()
    val paymentMethod by viewModel.paymentMethod.collectAsState()
    val allOrders by viewModel.allOrders.collectAsState()
    val allRestaurants by viewModel.allRestaurants.collectAsState()

    val restaurant = cartRestId?.let { id -> allRestaurants.firstOrNull { it.restaurantId == id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FoodMapColors.Background)
    ) {
        OfflineBanner(visible = !isOnline, pendingOrderCount = allOrders.count { it.isPendingSync })

        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Keranjang", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = FoodMapColors.TextPrimary)
                if (restaurant != null) {
                    val distKm = HaversineCalculator.distanceKm(
                        userLocation.latitude, userLocation.longitude, restaurant.latitude, restaurant.longitude
                    )
                    Text(
                        text = "${restaurant.nama} · ${HaversineCalculator.formatDistance(distKm)}",
                        fontSize = 12.sp,
                        color = FoodMapColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (restaurant != null) {
                Text(
                    text = "Tambah menu",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = FoodMapColors.CampusGreenDark,
                    modifier = Modifier.clickable { onAddMoreMenu(restaurant.restaurantId) }
                )
            }
        }
        HorizontalDivider(color = FoodMapColors.Outline)

        if (cartItems.isEmpty() || restaurant == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(FoodMapColors.SurfaceCard),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.ShoppingBag, null, tint = FoodMapColors.TextSecondary, modifier = Modifier.size(30.dp))
                    }
                    Text("Keranjang masih kosong", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "Pilih restoran terdekat dari Beranda atau Peta GIS untuk mulai memesan makanan.",
                        fontSize = 13.sp,
                        color = FoodMapColors.TextSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    PrimaryActionButton(text = "Cari Makanan Terdekat", onClick = onBrowseHome)
                }
            }
            return
        }

        val distanceKm = HaversineCalculator.distanceKm(
            userLocation.latitude, userLocation.longitude, restaurant.latitude, restaurant.longitude
        )
        val subtotal = cartItems.sumOf { it.subtotal }
        val ongkir = HaversineCalculator.calculateDeliveryFee(distanceKm)
        val total = subtotal + ongkir

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Pesanan dari ${restaurant.nama}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = FoodMapColors.TextPrimary
                )
            }

            // Daftar item keranjang (FR-23, FR-24)
            items(cartItems, key = { it.food.foodId }) { item ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FoodMapColors.SurfaceCard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FoodThumbnail(url = item.food.foto, contentDescription = item.food.namaMakanan, size = 60.dp, cornerRadius = 8.dp)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.food.namaMakanan,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus",
                                    tint = FoodMapColors.Error,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { viewModel.removeCartItem(item.food.foodId) }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = HaversineCalculator.formatRupiah(item.subtotal),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FoodMapColors.Primary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { viewModel.decrementFromCart(item.food.foodId) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = FoodMapColors.Background,
                                        border = BorderStroke(1.dp, FoodMapColors.Outline)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Outlined.Remove, null, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text("${item.quantity}", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Surface(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { viewModel.addToCart(restaurant, item.food) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = FoodMapColors.Primary
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Outlined.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Alamat Pengiriman (GPS otomatis + Ubah di peta — FR-26)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Alamat pengiriman", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = "Ubah di peta",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = FoodMapColors.CampusGreenDark,
                            modifier = Modifier.clickable { onChangeLocationOnMap() }
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FoodMapColors.SurfaceCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onChangeLocationOnMap() }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(FoodMapColors.CampusGreenTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.LocationOn, null, tint = FoodMapColors.CampusGreenDark, modifier = Modifier.size(26.dp))
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Outlined.MyLocation, null, tint = FoodMapColors.MapUserBlue, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = if (userLocation.isManual) "Titik manual peta" else "Lokasi GPS aktif",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = FoodMapColors.MapUserBlue
                                    )
                                }
                                Text(userLocation.label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    text = "Koordinat: %.5f, %.5f".format(userLocation.latitude, userLocation.longitude),
                                    fontSize = 12.sp,
                                    color = FoodMapColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Metode Pembayaran Simulasi (FR-28)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Metode pembayaran (simulasi)", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    val options = listOf(
                        "Bayar di tempat (Tunai)" to "Tunai saat pesanan tiba di lokasi",
                        "Transfer Bank (Simulasi)" to "Konfirmasi otomatis tanpa payment gateway"
                    )
                    options.forEach { (title, sub) ->
                        val selected = paymentMethod == title
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.selectPaymentMethod(title) },
                            shape = RoundedCornerShape(12.dp),
                            color = FoodMapColors.SurfaceCard,
                            border = if (selected) BorderStroke(1.5.dp, FoodMapColors.Primary) else null
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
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
                                            .background(FoodMapColors.CampusGreenTint),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Outlined.Payments, null, tint = FoodMapColors.CampusGreenDark, modifier = Modifier.size(20.dp))
                                    }
                                    Column {
                                        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text(sub, fontSize = 12.sp, color = FoodMapColors.TextSecondary)
                                    }
                                }
                                if (selected) {
                                    Icon(Icons.Outlined.CheckCircle, null, tint = FoodMapColors.Primary, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Ringkasan Pembayaran + Tombol Utama "Pesan" (FR-25, FR-27)
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = FoodMapColors.SurfaceCard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryRow("Subtotal (${cartItems.sumOf { it.quantity }} item)", HaversineCalculator.formatRupiah(subtotal))
                        SummaryRow(
                            "Ongkir (${HaversineCalculator.formatDistance(distanceKm)})",
                            if (ongkir == 0) "Gratis" else HaversineCalculator.formatRupiah(ongkir),
                            highlightRight = ongkir == 0
                        )
                        HorizontalDivider(color = FoodMapColors.Outline)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = HaversineCalculator.formatRupiah(total),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = FoodMapColors.Primary
                            )
                        }

                        Spacer(Modifier.height(4.dp))

                        if (!restaurant.isVisibleToCustomer()) {
                            Surface(
                                color = FoodMapColors.ErrorSoft,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Restoran ini sedang diblokir oleh Admin (${restaurant.blockReason.ifBlank { "tidak aktif" }}). Hapus keranjang untuk memilih restoran lain.",
                                    fontSize = 12.sp,
                                    color = FoodMapColors.Error,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        PrimaryActionButton(
                            text = if (!restaurant.isVisibleToCustomer()) {
                                "Restoran Sedang Diblokir Admin"
                            } else if (isOnline) {
                                "Pesan Sekarang"
                            } else {
                                "Simpan ke Antrean Offline"
                            },
                            enabled = restaurant.isVisibleToCustomer(),
                            onClick = {
                                viewModel.placeOrder { order ->
                                    onOrderPlaced(order.orderId)
                                }
                            }
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SummaryRow(left: String, right: String, highlightRight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(left, fontSize = 14.sp, color = FoodMapColors.TextSecondary)
        Text(
            text = right,
            fontSize = 14.sp,
            fontWeight = if (highlightRight) FontWeight.Medium else FontWeight.Normal,
            color = if (highlightRight) FoodMapColors.CampusGreenDark else FoodMapColors.TextPrimary
        )
    }
}
