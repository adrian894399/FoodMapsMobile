package com.unla.foodmapgis.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.unla.foodmapgis.R
import com.unla.foodmapgis.data.gis.HaversineCalculator
import com.unla.foodmapgis.data.model.RestaurantWithDistance
import com.unla.foodmapgis.ui.theme.FoodMapColors

/** Banner peringatan offline sesuai PRD Bagian 9.1 & TC-13 */
@Composable
fun OfflineBanner(
    visible: Boolean,
    pendingOrderCount: Int = 0
) {
    if (!visible) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(FoodMapColors.WarningBg)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.WifiOff,
            contentDescription = "Offline",
            tint = FoodMapColors.WarningText,
            modifier = Modifier.size(18.dp)
        )
        val msg = if (pendingOrderCount > 0) {
            "Tidak ada koneksi · Menampilkan cache ($pendingOrderCount pesanan menunggu kirim)"
        } else {
            "Tidak ada koneksi · Menampilkan data restoran dari cache lokal"
        }
        Text(
            text = msg,
            color = FoodMapColors.WarningText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 16.sp
        )
    }
}

/** Tombol utama 48dp lebar penuh (#1D9E75) sesuai Design Spec */
@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = FoodMapColors.Primary,
            contentColor = FoodMapColors.OnPrimary,
            disabledContainerColor = FoodMapColors.Outline,
            disabledContentColor = FoodMapColors.TextSecondary
        )
    ) {
        Text(text = text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SecondaryOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = FoodMapColors.Primary
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, tint),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = tint)
    ) {
        Text(text = text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

/** Foto makanan/restoran lokal bawaan (tampil instan & 100% bisa offline) dengan dukungan URL HTTP */
@Composable
fun FoodThumbnail(
    url: String,
    contentDescription: String,
    size: Dp = 80.dp,
    cornerRadius: Dp = 10.dp
) {
    val localResId = when (url) {
        "res:food_geprek" -> R.drawable.food_geprek
        "res:food_mie_bakso" -> R.drawable.food_mie_bakso
        "res:food_nasgor" -> R.drawable.food_nasgor
        "res:food_kopi" -> R.drawable.food_kopi
        "res:food_esteh" -> R.drawable.food_esteh
        "res:food_jajanan" -> R.drawable.food_jajanan
        else -> null
    }

    if (localResId != null) {
        Image(
            painter = painterResource(id = localResId),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
                .background(FoodMapColors.CampusGreenTint)
        )
        return
    }

    SubcomposeAsyncImage(
        model = url,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(FoodMapColors.CampusGreenTint),
        loading = {
            Box(
                modifier = Modifier
                    .size(size)
                    .background(FoodMapColors.CampusGreenTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Restaurant,
                    contentDescription = null,
                    tint = FoodMapColors.Primary,
                    modifier = Modifier.size(28.dp)
                )
            }
        },
        error = {
            Box(
                modifier = Modifier
                    .size(size)
                    .background(FoodMapColors.CampusGreenTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Restaurant,
                    contentDescription = null,
                    tint = FoodMapColors.Primary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    )
}

/** Kartu Restoran (matching Google Stitch KantinKita + PRD FR-11) */
@Composable
fun RestaurantCardItem(
    item: RestaurantWithDistance,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val r = item.restaurant
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = FoodMapColors.SurfaceCard
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FoodThumbnail(url = r.foto, contentDescription = r.nama, size = 76.dp, cornerRadius = 8.dp)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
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
                    Spacer(Modifier.width(6.dp))
                    RatingPill(rating = r.rating)
                }

                Text(
                    text = "${r.kategori} · ${r.spesialisasi}",
                    fontSize = 13.sp,
                    color = FoodMapColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NearMe,
                        contentDescription = null,
                        tint = FoodMapColors.Primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = HaversineCalculator.formatDistance(item.distanceKm),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = FoodMapColors.CampusGreenDark
                    )
                    Text(text = "·", fontSize = 12.sp, color = FoodMapColors.TextSecondary)
                    Text(
                        text = "Mulai ${HaversineCalculator.formatRupiah(r.hargaMulai)}",
                        fontSize = 12.sp,
                        color = FoodMapColors.TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun RatingPill(rating: Double) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(FoodMapColors.CampusGreenTint)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Star,
            contentDescription = null,
            tint = FoodMapColors.CampusGreenDark,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = "%.1f".format(rating),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = FoodMapColors.CampusGreenDark
        )
    }
}

/** Navigasi bawah 4 item sesuai Design Spec & Stitch: Beranda, Peta, Keranjang, Profil */
@Composable
fun FoodMapBottomBar(
    currentRoute: String,
    cartCount: Int,
    onNavigate: (String) -> Unit
) {
    Column {
        HorizontalDivider(color = FoodMapColors.Outline, thickness = 1.dp)
        NavigationBar(
            containerColor = FoodMapColors.Background,
            tonalElevation = 0.dp
        ) {
            val items = listOf(
                Triple("home", "Beranda", Icons.Outlined.Home),
                Triple("map", "Peta", Icons.Outlined.Map),
                Triple("cart", "Keranjang", Icons.Outlined.ShoppingBag),
                Triple("profile", "Profil", Icons.Outlined.Person)
            )
            items.forEach { (route, label, icon) ->
                val selected = currentRoute == route
                NavigationBarItem(
                    selected = selected,
                    onClick = { if (!selected) onNavigate(route) },
                    icon = {
                        if (route == "cart" && cartCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(
                                        containerColor = FoodMapColors.CampusGreenTint,
                                        contentColor = FoodMapColors.CampusGreenDark
                                    ) {
                                        Text("$cartCount", fontSize = 10.sp)
                                    }
                                }
                            ) {
                                Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
                            }
                        } else {
                            Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
                        }
                    },
                    label = {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = FoodMapColors.CampusGreenDark,
                        selectedTextColor = FoodMapColors.CampusGreenDark,
                        indicatorColor = FoodMapColors.CampusGreenTint,
                        unselectedIconColor = FoodMapColors.TextSecondary,
                        unselectedTextColor = FoodMapColors.TextSecondary
                    )
                )
            }
        }
    }
}
