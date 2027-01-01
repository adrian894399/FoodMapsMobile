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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unla.foodmapgis.data.gis.HaversineCalculator
import com.unla.foodmapgis.data.model.Food
import com.unla.foodmapgis.data.model.GeoPointData
import com.unla.foodmapgis.data.model.OrderStatus
import com.unla.foodmapgis.data.model.Restaurant
import com.unla.foodmapgis.data.model.UserRole
import com.unla.foodmapgis.data.remote.RemoteApiClient
import com.unla.foodmapgis.data.seed.SeedData
import com.unla.foodmapgis.ui.components.FoodThumbnail
import com.unla.foodmapgis.ui.components.OfflineBanner
import com.unla.foodmapgis.ui.components.OsmMapView
import com.unla.foodmapgis.ui.components.PrimaryActionButton
import com.unla.foodmapgis.ui.components.SecondaryOutlineButton
import com.unla.foodmapgis.ui.theme.FoodMapColors
import com.unla.foodmapgis.ui.viewmodel.MainViewModel

/**
 * Tampilan Peran Restoran / Seller (Terintegrasi Real-Time dengan Web Admin):
 * - Tab Produk: Lihat status produk (Disetujui / Menunggu Admin / Ditolak) & Ajukan Produk Baru
 * - Tab Pesanan: Kelola pesanan masuk (Menunggu → Diproses → Diantar)
 * - Tab Lokasi & Toko: Pantau status toko (Aktif / Pending / Diblokir Admin), ubah titik GPS jualan
 *   secara real-time ke Peta Web Admin, ajukan toko baru, & konfigurasi koneksi Server Admin.
 */
@Composable
fun RestaurantDashboardScreen(
    viewModel: MainViewModel,
    onSwitchToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val user by viewModel.currentUser.collectAsState()
    val allRestaurants by viewModel.allRestaurants.collectAsState()
    val allFoods by viewModel.allFoods.collectAsState()
    val orders by viewModel.allOrders.collectAsState()
    val userLocation by viewModel.userLocation.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val isServerConnected by viewModel.isServerConnected.collectAsState()
    val serverUrl by viewModel.serverUrl.collectAsState()
    val selectedSellerRestId by viewModel.selectedSellerRestaurantId.collectAsState()

    val ownedRestaurants: List<Restaurant> = remember(user, allRestaurants) {
        viewModel.getOwnedRestaurantsForCurrentSeller()
    }
    val managedRest: Restaurant? = remember(user, allRestaurants, selectedSellerRestId) {
        viewModel.getManagedRestaurantForCurrentSeller()
    }
    val sellerFoods: List<Food> = remember(managedRest?.restaurantId, allFoods) {
        val rid = managedRest?.restaurantId ?: return@remember emptyList()
        allFoods.filter { it.restaurantId == rid }
    }

    val isBlocked = managedRest?.isBlocked == true
    val isPendingShop = managedRest?.approvalStatus == "pending" && !isBlocked

    val approvedFoodCount = sellerFoods.count { it.approvalStatus == "approved" }
    val pendingFoodCount = sellerFoods.count { it.approvalStatus == "pending" }
    val menungguOrderCount = orders.count { it.statusEnum() == OrderStatus.MENUNGGU }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Produk, 1 = Pesanan, 2 = Lokasi & Toko
    var showAddProductDialog by remember { mutableStateOf(false) }
    var showAddShopDialog by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }

    // Dialog Ajukan Produk Baru → langsung terkirim real-time ke Web Admin!
    if (showAddProductDialog && managedRest != null) {
        SubmitProductDialog(
            restaurantName = managedRest.nama,
            onDismiss = { showAddProductDialog = false },
            onSubmit = { nama, harga, kategori, deskripsi, foto ->
                viewModel.submitSellerProduct(
                    restaurantId = managedRest.restaurantId,
                    namaMakanan = nama,
                    harga = harga,
                    kategoriMenu = kategori,
                    deskripsi = deskripsi,
                    foto = foto
                ) { ok, _ ->
                    if (ok) showAddProductDialog = false
                }
            }
        )
    }

    // Dialog Ajukan Toko / Titik Jualan Baru → masuk antrean Apply Seller di Web Admin!
    if (showAddShopDialog) {
        SubmitNewShopDialog(
            initialLat = userLocation.latitude,
            initialLng = userLocation.longitude,
            onDismiss = { showAddShopDialog = false },
            onSubmit = { nama, alamat, kategori, spesialisasi, lat, lng, jam ->
                viewModel.submitNewSellerShop(
                    nama = nama,
                    alamat = alamat,
                    kategori = kategori,
                    spesialisasi = spesialisasi,
                    latitude = lat,
                    longitude = lng,
                    foto = when (kategori) {
                        "Minuman" -> "res:food_kopi"
                        "Jajanan" -> "res:food_jajanan"
                        else -> "res:food_geprek"
                    },
                    jamBuka = jam
                ) { ok ->
                    if (ok) showAddShopDialog = false
                }
            }
        )
    }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FoodMapColors.Background)
    ) {
        OfflineBanner(visible = !isOnline, pendingOrderCount = orders.count { it.isPendingSync })

        RoleTopBar(
            title = managedRest?.nama ?: user?.nama ?: "Dashboard Seller",
            subtitle = if (isServerConnected) {
                "Seller · Terhubung Real-Time ke Web Admin"
            } else {
                "Seller · Mode Lokal (Ketuk Lokasi & Toko untuk atur server)"
            },
            onSwitchCustomer = {
                viewModel.switchDemoRole(UserRole.PELANGGAN) { onSwitchToCustomer() }
            },
            onLogout = {
                viewModel.logout()
                onLogout()
            }
        )

        // Pemilih Toko jika Seller mengelola lebih dari 1 toko (mis. Warung Geprek + warung seblak)
        if (ownedRestaurants.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pilih Toko:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = FoodMapColors.TextSecondary
                )
                ownedRestaurants.forEach { r ->
                    val isSelected = r.restaurantId == managedRest?.restaurantId
                    val tag = when {
                        r.isBlocked -> " · Diblokir"
                        r.approvalStatus == "pending" -> " · Pending"
                        else -> ""
                    }
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { viewModel.selectSellerRestaurant(r.restaurantId) },
                        shape = CircleShape,
                        color = if (isSelected) FoodMapColors.CampusGreenTint else FoodMapColors.SurfaceCard,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (r.isBlocked) FoodMapColors.Error else if (isSelected) FoodMapColors.Primary else FoodMapColors.Outline
                        )
                    ) {
                        Text(
                            text = "${r.nama}$tag",
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (r.isBlocked) FoodMapColors.Error else if (isSelected) FoodMapColors.CampusGreenDark else FoodMapColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Banner Status Real-Time dari Web Admin (Diblokir / Pending / Aktif)
        if (isBlocked) {
            Surface(
                color = FoodMapColors.ErrorSoft,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, FoodMapColors.Error)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.Block, null, tint = FoodMapColors.Error, modifier = Modifier.size(22.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Toko Anda Diblokir oleh Admin",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FoodMapColors.Error
                        )
                        Text(
                            text = "Alasan: ${managedRest?.blockReason?.ifBlank { "Pelanggaran ketentuan" }}",
                            fontSize = 12.sp,
                            color = FoodMapColors.Error
                        )
                        Text(
                            text = "Toko disembunyikan dari aplikasi Pelanggan & pengajuan produk dinonaktifkan hingga Admin membuka blokir.",
                            fontSize = 11.sp,
                            color = FoodMapColors.TextSecondary
                        )
                    }
                }
            }
        } else if (isPendingShop) {
            Surface(
                color = FoodMapColors.WarningBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.HourglassTop, null, tint = FoodMapColors.WarningText, modifier = Modifier.size(20.dp))
                    Column {
                        Text("Menunggu Persetujuan Admin Web", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = FoodMapColors.WarningText)
                        Text("Toko akan tampil di HP Pelanggan begitu Admin klik Apply di Web.", fontSize = 11.sp, color = FoodMapColors.WarningText)
                    }
                }
            }
        }

        // 3 Tab Navigasi Seller: Produk | Pesanan | Lokasi & Toko
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf(
                0 to "Produk (${sellerFoods.size})",
                1 to "Pesanan ($menungguOrderCount)",
                2 to "Lokasi & Toko"
            )
            tabs.forEach { (idx, label) ->
                val selected = activeTab == idx
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { activeTab = idx },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) FoodMapColors.Primary else FoodMapColors.SurfaceCard,
                    border = if (selected) null else BorderStroke(1.dp, FoodMapColors.Outline)
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (selected) Color.White else FoodMapColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = FoodMapColors.Outline)

        when (activeTab) {
            // ================= TAB 0: PRODUK & PENGAJUAN KE ADMIN =================
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiBox("$approvedFoodCount", "Produk Aktif", Modifier.weight(1f))
                            KpiBox("$pendingFoodCount", "Menunggu Admin", Modifier.weight(1f))
                            KpiBox(
                                value = if (isBlocked) "Blokir" else if (isPendingShop) "Pending" else "Aktif",
                                label = "Status Toko",
                                modifier = Modifier.weight(1f),
                                valueColor = if (isBlocked) FoodMapColors.Error else FoodMapColors.Primary
                            )
                        }
                    }

                    item {
                        PrimaryActionButton(
                            text = if (isBlocked) "Pengajuan Produk Diblokir Admin" else "+ Ajukan Produk Baru ke Admin",
                            enabled = !isBlocked && managedRest != null,
                            onClick = { showAddProductDialog = true }
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Daftar Produk Toko", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (isServerConnected) "● Sinkron Real-Time" else "○ Mode Lokal",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isServerConnected) FoodMapColors.Primary else FoodMapColors.TextSecondary,
                                modifier = Modifier.clickable { showServerDialog = true }
                            )
                        }
                    }

                    items(sellerFoods, key = { it.foodId }) { food ->
                        SellerFoodItemCard(food)
                    }

                    item { Spacer(Modifier.height(12.dp)) }
                }
            }

            // ================= TAB 1: PESANAN MASUK =================
            1 -> {
                val menungguCount = orders.count { it.statusEnum() == OrderStatus.MENUNGGU }
                val diprosesCount = orders.count { it.statusEnum() == OrderStatus.DIPROSES }
                val selesaiCount = orders.count { it.statusEnum() == OrderStatus.SELESAI }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                        "Buat pesanan dari akun Pelanggan untuk menguji pembaruan status real-time.",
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

                                    if (!isBlocked) {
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

            // ================= TAB 2: LOKASI TITIK JUALAN & SERVER ADMIN =================
            2 -> {
                var focusTrigger by remember { mutableIntStateOf(0) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (managedRest != null) {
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
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Outlined.Storefront, null, tint = FoodMapColors.Primary, modifier = Modifier.size(20.dp))
                                        Text(managedRest.nama, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                    }
                                    Text(managedRest.alamat, fontSize = 12.sp, color = FoodMapColors.TextSecondary)
                                    Text(
                                        text = "Titik Jualan GIS: %.5f, %.5f".format(managedRest.latitude, managedRest.longitude),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = FoodMapColors.CampusGreenDark
                                    )
                                    Text(
                                        text = "Ketuk titik mana saja pada peta di bawah untuk memindahkan pin jualan secara real-time di Web Admin.",
                                        fontSize = 11.sp,
                                        color = FoodMapColors.TextSecondary
                                    )
                                }
                            }
                        }

                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(250.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            ) {
                                OsmMapView(
                                    userLocation = GeoPointData(managedRest.latitude, managedRest.longitude),
                                    restaurants = listOf(managedRest),
                                    selectedRestaurantId = managedRest.restaurantId,
                                    isOnline = isOnline,
                                    isPickerMode = true,
                                    focusTarget = GeoPointData(managedRest.latitude, managedRest.longitude),
                                    focusTrigger = focusTrigger,
                                    onMapTap = { lat, lng ->
                                        viewModel.updateSellerShopLocation(managedRest.restaurantId, lat, lng)
                                        focusTrigger += 1
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        item {
                            PrimaryActionButton(
                                text = "Gunakan Posisi GPS HP Sebagai Titik Jualan",
                                onClick = {
                                    viewModel.updateSellerShopLocation(
                                        restaurantId = managedRest.restaurantId,
                                        latitude = userLocation.latitude,
                                        longitude = userLocation.longitude
                                    )
                                    focusTrigger += 1
                                }
                            )
                        }
                    }

                    item {
                        SecondaryOutlineButton(
                            text = "+ Ajukan Toko / Titik Jualan Baru (Apply Admin)",
                            onClick = { showAddShopDialog = true }
                        )
                    }

                    // Kartu Status & Pengaturan Koneksi Server Web Admin
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FoodMapColors.SurfaceCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showServerDialog = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (isServerConnected) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                    contentDescription = null,
                                    tint = if (isServerConnected) FoodMapColors.Primary else FoodMapColors.WarningText,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isServerConnected) "Terhubung Real-Time ke Web Admin" else "Server Web Admin Belum Terhubung",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "$serverUrl · Ketuk untuk ubah alamat IP / USB",
                                        fontSize = 11.sp,
                                        color = FoodMapColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SellerFoodItemCard(food: Food) {
    val (statusLabel, bgColor, txtColor) = when (food.approvalStatus) {
        "approved" -> Triple("Disetujui", FoodMapColors.CampusGreenTint, FoodMapColors.CampusGreenDark)
        "rejected" -> Triple("Ditolak Admin", FoodMapColors.ErrorSoft, FoodMapColors.Error)
        else -> Triple("Menunggu Admin", FoodMapColors.WarningBg, FoodMapColors.WarningText)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = FoodMapColors.SurfaceCard,
        border = if (food.approvalStatus == "pending") BorderStroke(1.dp, FoodMapColors.WarningText.copy(alpha = 0.4f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FoodThumbnail(url = food.foto, contentDescription = food.namaMakanan, size = 64.dp, cornerRadius = 8.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = food.namaMakanan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(shape = CircleShape, color = bgColor) {
                        Text(
                            text = statusLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = txtColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${HaversineCalculator.formatRupiah(food.harga)} · ${food.kategoriMenu}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = FoodMapColors.Primary
                )
                if (food.deskripsi.isNotBlank()) {
                    Text(
                        text = food.deskripsi,
                        fontSize = 11.sp,
                        color = FoodMapColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (food.approvalStatus == "rejected" && food.rejectionReason.isNotBlank()) {
                    Text(
                        text = "Alasan ditolak: ${food.rejectionReason}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = FoodMapColors.Error
                    )
                }
            }
        }
    }
}

@Composable
private fun SubmitProductDialog(
    restaurantName: String,
    onDismiss: () -> Unit,
    onSubmit: (nama: String, harga: Int, kategori: String, deskripsi: String, foto: String) -> Unit
) {
    var nama by remember { mutableStateOf("") }
    var hargaText by remember { mutableStateOf("18000") }
    var deskripsi by remember { mutableStateOf("") }
    var kategori by remember { mutableStateOf("Makanan") }
    var foto by remember { mutableStateOf("res:food_geprek") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val kategoriList = listOf("Makanan", "Minuman", "Jajanan")
    val fotoOptions = listOf(
        "res:food_geprek" to "Ayam Geprek",
        "res:food_nasgor" to "Nasi Goreng",
        "res:food_mie_bakso" to "Mie & Bakso",
        "res:food_jajanan" to "Jajanan",
        "res:food_kopi" to "Kopi",
        "res:food_esteh" to "Es Teh"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Ajukan Produk Baru", fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text("Toko: $restaurantName · Butuh persetujuan Admin Web", fontSize = 12.sp, color = FoodMapColors.TextSecondary)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it; errorMsg = null },
                    label = { Text("Nama Produk / Menu") },
                    placeholder = { Text("Contoh: Geprek Mozarella Level 5") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hargaText,
                    onValueChange = { hargaText = it.filter { c -> c.isDigit() }; errorMsg = null },
                    label = { Text("Harga (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = deskripsi,
                    onValueChange = { deskripsi = it },
                    label = { Text("Deskripsi Singkat") },
                    placeholder = { Text("Bahan, porsi, atau tingkat kepedasan...") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Kategori Menu", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    kategoriList.forEach { cat ->
                        val active = kategori == cat
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { kategori = cat },
                            shape = CircleShape,
                            color = if (active) FoodMapColors.Primary else FoodMapColors.SurfaceCard,
                            border = if (active) null else BorderStroke(1.dp, FoodMapColors.Outline)
                        ) {
                            Text(
                                text = cat,
                                fontSize = 11.sp,
                                color = if (active) Color.White else FoodMapColors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Text("Foto Produk", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    fotoOptions.forEach { (resKey, label) ->
                        val active = foto == resKey
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { foto = resKey },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) FoodMapColors.CampusGreenTint else FoodMapColors.SurfaceCard,
                            border = BorderStroke(1.dp, if (active) FoodMapColors.Primary else FoodMapColors.Outline)
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                color = if (active) FoodMapColors.CampusGreenDark else FoodMapColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, fontSize = 12.sp, color = FoodMapColors.Error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val harga = hargaText.toIntOrNull() ?: 0
                if (nama.trim().length < 2) {
                    errorMsg = "Nama produk wajib diisi."
                    return@TextButton
                }
                if (harga < 1000) {
                    errorMsg = "Harga minimal Rp 1.000."
                    return@TextButton
                }
                onSubmit(nama.trim(), harga, kategori, deskripsi.trim(), foto)
            }) {
                Text("Kirim ke Admin", color = FoodMapColors.Primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = FoodMapColors.TextSecondary)
            }
        }
    )
}

@Composable
private fun SubmitNewShopDialog(
    initialLat: Double,
    initialLng: Double,
    onDismiss: () -> Unit,
    onSubmit: (nama: String, alamat: String, kategori: String, spesialisasi: String, lat: Double, lng: Double, jam: String) -> Unit
) {
    var nama by remember { mutableStateOf("") }
    var alamat by remember { mutableStateOf("Jl. Karapitan, Dekat UNLA, Bandung") }
    var spesialisasi by remember { mutableStateOf("Menu Kampus Murah") }
    var kategori by remember { mutableStateOf("Makanan berat") }
    var latText by remember { mutableStateOf("%.5f".format(initialLat)) }
    var lngText by remember { mutableStateOf("%.5f".format(initialLng)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val cats = listOf("Makanan berat", "Minuman", "Jajanan")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Ajukan Toko / Seller Baru", fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text("Akan muncul di Peta Admin Web untuk di-Apply", fontSize = 12.sp, color = FoodMapColors.TextSecondary)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it; errorMsg = null },
                    label = { Text("Nama Warung / Toko") },
                    placeholder = { Text("Contoh: Warung Seblak Teh Rani") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = alamat,
                    onValueChange = { alamat = it },
                    label = { Text("Alamat Lengkap") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = spesialisasi,
                    onValueChange = { spesialisasi = it },
                    label = { Text("Menu Andalan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.forEach { cat ->
                        val active = kategori == cat
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { kategori = cat },
                            shape = CircleShape,
                            color = if (active) FoodMapColors.Primary else FoodMapColors.SurfaceCard,
                            border = if (active) null else BorderStroke(1.dp, FoodMapColors.Outline)
                        ) {
                            Text(
                                text = cat,
                                fontSize = 11.sp,
                                color = if (active) Color.White else FoodMapColors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("Latitude") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it },
                        label = { Text("Longitude") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, fontSize = 12.sp, color = FoodMapColors.Error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val lat = latText.replace(",", ".").toDoubleOrNull() ?: SeedData.CAMPUS_LAT
                val lng = lngText.replace(",", ".").toDoubleOrNull() ?: SeedData.CAMPUS_LNG
                if (nama.trim().length < 3) {
                    errorMsg = "Nama toko minimal 3 karakter."
                    return@TextButton
                }
                onSubmit(nama.trim(), alamat.trim(), kategori, spesialisasi.trim(), lat, lng, "09.00–21.00")
            }) {
                Text("Ajukan ke Admin", color = FoodMapColors.Primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = FoodMapColors.TextSecondary)
            }
        }
    )
}

@Composable
fun AdminServerConfigDialog(
    currentUrl: String,
    isConnected: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var url by remember { mutableStateOf(currentUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Koneksi Server Web Admin", fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = if (isConnected) "Status: Terhubung Real-Time" else "Status: Belum Terhubung",
                    fontSize = 12.sp,
                    color = if (isConnected) FoodMapColors.Primary else FoodMapColors.WarningText
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL Server Admin") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Pilih Preset Cepat:", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                val presets = listOf(
                    "Kabel USB (adb reverse)" to RemoteApiClient.USB_ADB_URL,
                    "Wi-Fi Laptop (LAN)" to RemoteApiClient.DEFAULT_LAN_URL,
                    "Android Emulator" to RemoteApiClient.EMULATOR_URL
                )
                presets.forEach { (label, presetUrl) ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { url = presetUrl },
                        shape = RoundedCornerShape(8.dp),
                        color = if (url == presetUrl) FoodMapColors.CampusGreenTint else FoodMapColors.SurfaceCard,
                        border = BorderStroke(1.dp, if (url == presetUrl) FoodMapColors.Primary else FoodMapColors.Outline)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Text(presetUrl, fontSize = 11.sp, color = FoodMapColors.TextSecondary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(url) }) {
                Text("Hubungkan", color = FoodMapColors.Primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = FoodMapColors.TextSecondary)
            }
        }
    )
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
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 12.sp, color = FoodMapColors.Primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
private fun KpiBox(
    value: String,
    label: String,
    modifier: Modifier,
    valueColor: Color = FoodMapColors.Primary
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = FoodMapColors.SurfaceCard
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = valueColor)
            Text(label, fontSize = 11.sp, color = FoodMapColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
