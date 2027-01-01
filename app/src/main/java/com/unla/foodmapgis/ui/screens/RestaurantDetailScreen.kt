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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unla.foodmapgis.data.gis.HaversineCalculator
import com.unla.foodmapgis.data.model.Food
import com.unla.foodmapgis.ui.components.FoodThumbnail
import com.unla.foodmapgis.ui.components.RatingPill
import com.unla.foodmapgis.ui.theme.FoodMapColors
import com.unla.foodmapgis.ui.viewmodel.MainViewModel

/**
 * Halaman 4: Menu Makanan (matching Google Stitch Detail Restoran + PRD FR-18 s.d. FR-22).
 * Menampilkan header restoran (foto, nama, alamat, jarak), daftar menu lengkap harga Rp,
 * tombol tambah/kurang ke keranjang, dan tombol bawah "Lihat keranjang (n)" jika keranjang terisi.
 */
@Composable
fun RestaurantDetailScreen(
    restaurantId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenCart: () -> Unit
) {
    val allRestaurants by viewModel.allRestaurants.collectAsState()
    val allFoods by viewModel.allFoods.collectAsState()
    val restaurant = allRestaurants.firstOrNull { it.restaurantId == restaurantId }
    val userLocation by viewModel.userLocation.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val cartItems by viewModel.cartItems.collectAsState()
    val pendingSwitch by viewModel.pendingCartSwitch.collectAsState()

    if (restaurant == null || !restaurant.isVisibleToCustomer()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(FoodMapColors.Background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (restaurant?.isBlocked == true) "Toko ini sedang diblokir oleh Admin" else "Restoran tidak tersedia",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = FoodMapColors.Error
                )
                if (restaurant?.isBlocked == true && restaurant.blockReason.isNotBlank()) {
                    Text(
                        text = "Alasan: ${restaurant.blockReason}",
                        fontSize = 13.sp,
                        color = FoodMapColors.TextSecondary
                    )
                }
                TextButton(onClick = onBack) {
                    Text("Kembali ke Beranda", color = FoodMapColors.Primary, fontWeight = FontWeight.Medium)
                }
            }
        }
        return
    }

    // Reaktif secara real-time: begitu Admin Web klik Approve produk, menu langsung muncul di sini!
    val allMenus = remember(restaurantId, allFoods) {
        allFoods.filter { it.restaurantId == restaurantId && it.isApproved() }
    }
    val menuCategories = remember(allMenus) {
        listOf("Semua Menu") + allMenus.map { it.kategoriMenu }.distinct()
    }
    var selectedMenuCat by remember { mutableStateOf("Semua Menu") }
    val visibleMenus = allMenus.filter { selectedMenuCat == "Semua Menu" || it.kategoriMenu == selectedMenuCat }

    val distanceKm = HaversineCalculator.distanceKm(
        userLocation.latitude, userLocation.longitude, restaurant.latitude, restaurant.longitude
    )
    val ongkir = HaversineCalculator.calculateDeliveryFee(distanceKm)
    val isFav = restaurantId in favoriteIds

    val totalQty = cartItems.sumOf { it.quantity }
    val totalPrice = cartItems.sumOf { it.subtotal }

    // Dialog aturan FR-29: satu pesanan hanya untuk satu restoran
    if (pendingSwitch != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissSwitchCartRestaurant,
            title = { Text("Ganti restoran di keranjang?", fontWeight = FontWeight.Medium) },
            text = {
                Text(
                    "Satu pesanan hanya bisa berisi makanan dari satu restoran. Ganti keranjang dengan menu dari ${pendingSwitch!!.newRestaurant.nama}?"
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmSwitchCartRestaurant) {
                    Text("Ganti", color = FoodMapColors.Primary, fontWeight = FontWeight.Medium)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissSwitchCartRestaurant) {
                    Text("Batal", color = FoodMapColors.TextSecondary)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FoodMapColors.Background)
    ) {
        // Contextual Top Bar (matching Stitch)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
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

            Text(
                text = restaurant.nama,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = FoodMapColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            )

            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { viewModel.toggleFavorite(restaurantId) },
                shape = RoundedCornerShape(12.dp),
                color = if (isFav) FoodMapColors.CampusGreenTint else FoodMapColors.SurfaceCard
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isFav) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorit",
                        tint = if (isFav) FoodMapColors.CampusGreenDark else FoodMapColors.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = FoodMapColors.Outline)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Restaurant Hero Card (FR-22 & Stitch)
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FoodMapColors.SurfaceCard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FoodThumbnail(url = restaurant.foto, contentDescription = restaurant.nama, size = 76.dp, cornerRadius = 10.dp)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = restaurant.nama,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FoodMapColors.TextPrimary
                                )
                                Text(
                                    text = restaurant.alamat,
                                    fontSize = 12.sp,
                                    color = FoodMapColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RatingPill(restaurant.rating)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.Outlined.NearMe, null, tint = FoodMapColors.Primary, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = HaversineCalculator.formatDistance(distanceKm),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = FoodMapColors.CampusGreenDark
                                        )
                                    }
                                    Text("· ${restaurant.jamBuka}", fontSize = 12.sp, color = FoodMapColors.TextSecondary)
                                }
                            }
                        }

                        HorizontalDivider(color = FoodMapColors.Outline)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.DeliveryDining, null, tint = FoodMapColors.CampusGreenDark, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Diantar ke lokasi GPS kamu",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FoodMapColors.CampusGreenDark
                                )
                            }
                            Text(
                                text = if (ongkir == 0) "Gratis Ongkir" else "Ongkir ${HaversineCalculator.formatRupiah(ongkir)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = FoodMapColors.TextSecondary
                            )
                        }
                    }
                }
            }

            // Menu Category Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    menuCategories.forEach { cat ->
                        val active = selectedMenuCat == cat
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { selectedMenuCat = cat },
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
            }

            // Section Title
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Menu Pilihan", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = FoodMapColors.TextPrimary)
                    Text("${visibleMenus.size} menu", fontSize = 12.sp, color = FoodMapColors.TextSecondary)
                }
            }

            if (visibleMenus.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FoodMapColors.SurfaceCard,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Belum ada menu yang tampil", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = "Seller dapat mengajukan menu baru lewat akun Restoran → tab Produk, lalu disetujui oleh Admin Web.",
                                fontSize = 12.sp,
                                color = FoodMapColors.TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(visibleMenus, key = { it.foodId }) { food ->
                    val qty = cartItems.firstOrNull { it.food.foodId == food.foodId }?.quantity ?: 0
                    FoodMenuCard(
                        food = food,
                        quantity = qty,
                        onIncrement = { viewModel.addToCart(restaurant, food) },
                        onDecrement = { viewModel.decrementFromCart(food.foodId) }
                    )
                }
            }

            item { Spacer(Modifier.height(8.dp)) }
        }

        // Sticky Bottom CTA "Lihat keranjang (n)" muncul bila keranjang berisi
        if (totalQty > 0) {
            Column {
                HorizontalDivider(color = FoodMapColors.Outline)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FoodMapColors.Background)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = onOpenCart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FoodMapColors.Primary,
                            contentColor = FoodMapColors.OnPrimary
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Lihat keranjang ($totalQty item)", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(HaversineCalculator.formatRupiah(totalPrice), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodMenuCard(
    food: Food,
    quantity: Int,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit
) {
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
            FoodThumbnail(url = food.foto, contentDescription = food.namaMakanan, size = 76.dp, cornerRadius = 8.dp)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = food.namaMakanan,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = FoodMapColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = food.deskripsi,
                    fontSize = 12.sp,
                    color = FoodMapColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = HaversineCalculator.formatRupiah(food.harga),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = FoodMapColors.Primary
                    )

                    if (quantity == 0) {
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onIncrement),
                            shape = RoundedCornerShape(10.dp),
                            color = FoodMapColors.Primary
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Add, "Tambah", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onDecrement),
                                shape = RoundedCornerShape(8.dp),
                                color = FoodMapColors.Background,
                                border = BorderStroke(1.dp, FoodMapColors.Outline)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Remove, "Kurangi", modifier = Modifier.size(16.dp))
                                }
                            }
                            Text("$quantity", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Surface(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onIncrement),
                                shape = RoundedCornerShape(8.dp),
                                color = FoodMapColors.Primary
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Add, "Tambah", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
