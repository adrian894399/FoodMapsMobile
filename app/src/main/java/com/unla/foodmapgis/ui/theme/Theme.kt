package com.unla.foodmapgis.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Palet warna resmi gabungan Design Spec PRD & Google Stitch (KantinKita):
 * - Primary: #1D9E75 (tombol utama, chip aktif)
 * - CampusGreenDark: #00513A & CampusGreenTint: #E7F4EB (badge & highlight Stitch)
 * - Map Accents: User GPS #378ADD, Restaurant #E24B4A, Courier #3B6D11
 * - Surface: #FFFFFF, SurfaceCard: #F5F5F2, TextPrimary: #1F1F1F, TextSecondary: #6B6B66
 */
object FoodMapColors {
    val Primary = Color(0xFF1D9E75)
    val OnPrimary = Color(0xFFFFFFFF)
    val CampusGreenDark = Color(0xFF00513A)
    val CampusGreenTint = Color(0xFFE7F4EB)

    val MapUserBlue = Color(0xFF378ADD)
    val MapRestaurantRed = Color(0xFFE24B4A)
    val MapCourierGreen = Color(0xFF3B6D11)

    val Background = Color(0xFFFFFFFF)
    val SurfaceCard = Color(0xFFF5F5F2)
    val TextPrimary = Color(0xFF1F1F1F)
    val TextSecondary = Color(0xFF6B6B66)
    val Outline = Color(0xFFE4E2DC)

    val Error = Color(0xFFBA1A1A)
    val ErrorSoft = Color(0xFFFDECEC)
    val WarningBg = Color(0xFFFEF3C7)
    val WarningText = Color(0xFF92400E)
}

private val LightColors = lightColorScheme(
    primary = FoodMapColors.Primary,
    onPrimary = FoodMapColors.OnPrimary,
    primaryContainer = FoodMapColors.CampusGreenTint,
    onPrimaryContainer = FoodMapColors.CampusGreenDark,
    secondary = FoodMapColors.CampusGreenDark,
    onSecondary = Color.White,
    background = FoodMapColors.Background,
    onBackground = FoodMapColors.TextPrimary,
    surface = FoodMapColors.Background,
    onSurface = FoodMapColors.TextPrimary,
    surfaceVariant = FoodMapColors.SurfaceCard,
    onSurfaceVariant = FoodMapColors.TextSecondary,
    outline = FoodMapColors.Outline,
    error = FoodMapColors.Error,
    onError = Color.White
)

// Dua bobot utama: Regular (Normal) & Medium sesuai Design Spec (20 / 16 / 14 / 12 sp)
private val FoodMapTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        color = FoodMapColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = FoodMapColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = FoodMapColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = FoodMapColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = FoodMapColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = FoodMapColors.TextSecondary
    )
)

@Composable
fun FoodMapTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = FoodMapTypography,
        content = content
    )
}
