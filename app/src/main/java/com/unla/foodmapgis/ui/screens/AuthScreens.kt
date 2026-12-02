package com.unla.foodmapgis.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LunchDining
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unla.foodmapgis.data.model.UserRole
import com.unla.foodmapgis.ui.components.PrimaryActionButton
import com.unla.foodmapgis.ui.theme.FoodMapColors
import com.unla.foodmapgis.ui.viewmodel.MainViewModel

/** Halaman 1A: Login (matching Google Stitch Login + PRD FR-01, FR-04, FR-05, FR-06) */
@Composable
fun LoginScreen(
    viewModel: MainViewModel,
    onNavigateToRegister: () -> Unit,
    onLoginSuccess: (UserRole) -> Unit
) {
    val authError by viewModel.authError.collectAsState()
    val isLoading by viewModel.isAuthLoading.collectAsState()

    var email by remember { mutableStateOf("adrian@unla.ac.id") }
    var password by remember { mutableStateOf("12345678") }
    var passwordVisible by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FoodMapColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Brand Header (sesuai Stitch)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(FoodMapColors.Primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LunchDining,
                        contentDescription = "Logo KantinKita",
                        tint = FoodMapColors.OnPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = "KantinKita GIS",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    color = FoodMapColors.TextPrimary
                )
                Text(
                    text = "Masuk untuk pesan makanan terdekat di sekitar kampus UNLA",
                    fontSize = 14.sp,
                    color = FoodMapColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }

            // Form Login
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LabeledField(
                    label = "Email",
                    value = email,
                    onValueChange = {
                        email = it
                        viewModel.clearAuthError()
                    },
                    placeholder = "nama@unla.ac.id",
                    leadingIcon = {
                        Icon(Icons.Outlined.Mail, contentDescription = null, tint = FoodMapColors.TextSecondary, modifier = Modifier.size(20.dp))
                    },
                    keyboardType = KeyboardType.Email
                )

                LabeledField(
                    label = "Kata sandi",
                    value = password,
                    onValueChange = {
                        password = it
                        viewModel.clearAuthError()
                    },
                    placeholder = "Masukkan kata sandi",
                    leadingIcon = {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = FoodMapColors.TextSecondary, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (passwordVisible) "Sembunyikan" else "Tampilkan",
                                tint = FoodMapColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardType = KeyboardType.Password
                )

                if (!authError.isNullOrBlank()) {
                    Surface(
                        color = FoodMapColors.ErrorSoft,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = authError!!,
                            color = FoodMapColors.Error,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Satu tombol utama hijau pada layar
                PrimaryActionButton(
                    text = if (isLoading) "Memproses..." else "Masuk",
                    enabled = !isLoading,
                    onClick = { viewModel.login(email, password, onLoginSuccess) }
                )

                // Akses cepat akun demo (memudahkan presentasi 3 peran: Pelanggan, Restoran, Kurir)
                Surface(
                    color = FoodMapColors.SurfaceCard,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Isi cepat akun demo praktikum (sandi: 12345678)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = FoodMapColors.TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DemoFillPill("Pelanggan", Modifier.weight(1f)) {
                                email = "adrian@unla.ac.id"; password = "12345678"; viewModel.clearAuthError()
                            }
                            DemoFillPill("Restoran", Modifier.weight(1f)) {
                                email = "resto@unla.ac.id"; password = "12345678"; viewModel.clearAuthError()
                            }
                            DemoFillPill("Kurir", Modifier.weight(1f)) {
                                email = "kurir@unla.ac.id"; password = "12345678"; viewModel.clearAuthError()
                            }
                        }
                    }
                }
            }
        }

        // Footer Register Link
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Belum punya akun? ", fontSize = 14.sp, color = FoodMapColors.TextSecondary)
            Text(
                text = "Daftar",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = FoodMapColors.CampusGreenDark,
                modifier = Modifier.clickable {
                    viewModel.clearAuthError()
                    onNavigateToRegister()
                }
            )
        }
    }
}

/** Halaman 1B: Registrasi & Pilihan Peran (matching Google Stitch Registrasi + PRD FR-02 s.d. FR-06) */
@Composable
fun RegisterScreen(
    viewModel: MainViewModel,
    onNavigateToLogin: () -> Unit,
    onRegisterSuccess: (UserRole) -> Unit
) {
    val authError by viewModel.authError.collectAsState()
    val isLoading by viewModel.isAuthLoading.collectAsState()

    var nama by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var selectedRole by remember { mutableStateOf(UserRole.PELANGGAN) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FoodMapColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Compact Brand Header (sesuai Stitch)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(FoodMapColors.Primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LunchDining,
                        contentDescription = null,
                        tint = FoodMapColors.OnPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column {
                    Text("Buat Akun", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = FoodMapColors.TextPrimary)
                    Text("KantinKita GIS · Sekitar Kampus UNLA", fontSize = 13.sp, color = FoodMapColors.TextSecondary)
                }
            }

            LabeledField(
                label = "Nama lengkap",
                value = nama,
                onValueChange = { nama = it; viewModel.clearAuthError() },
                placeholder = "Contoh: Adrian Akbar Firdaus",
                leadingIcon = { Icon(Icons.Outlined.Person, null, tint = FoodMapColors.TextSecondary, modifier = Modifier.size(20.dp)) }
            )

            LabeledField(
                label = "Email",
                value = email,
                onValueChange = { email = it; viewModel.clearAuthError() },
                placeholder = "nama@mahasiswa.ac.id",
                leadingIcon = { Icon(Icons.Outlined.Mail, null, tint = FoodMapColors.TextSecondary, modifier = Modifier.size(20.dp)) },
                keyboardType = KeyboardType.Email
            )

            LabeledField(
                label = "Nomor telepon",
                value = phone,
                onValueChange = { phone = it; viewModel.clearAuthError() },
                placeholder = "0812-3456-7890",
                leadingIcon = { Icon(Icons.Outlined.Call, null, tint = FoodMapColors.TextSecondary, modifier = Modifier.size(20.dp)) },
                keyboardType = KeyboardType.Phone
            )

            LabeledField(
                label = "Kata sandi",
                value = password,
                onValueChange = { password = it; viewModel.clearAuthError() },
                placeholder = "Minimal 8 karakter",
                leadingIcon = { Icon(Icons.Outlined.Lock, null, tint = FoodMapColors.TextSecondary, modifier = Modifier.size(20.dp)) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = null,
                            tint = FoodMapColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardType = KeyboardType.Password
            )

            // Role Selector 3 Kolom (Pelanggan / Restoran / Kurir — matching Stitch!)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Daftar sebagai", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = FoodMapColors.TextPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val roles = listOf(
                        Triple(UserRole.PELANGGAN, "Pelanggan", Icons.Outlined.Person),
                        Triple(UserRole.RESTORAN, "Restoran", Icons.Outlined.Storefront),
                        Triple(UserRole.KURIR, "Kurir", Icons.Outlined.TwoWheeler)
                    )
                    roles.forEach { (role, label, icon) ->
                        val active = selectedRole == role
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedRole = role },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) FoodMapColors.CampusGreenTint else FoodMapColors.SurfaceCard,
                            border = BorderStroke(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) FoodMapColors.Primary else FoodMapColors.Outline
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (active) FoodMapColors.CampusGreenDark else FoodMapColors.TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (active) FoodMapColors.CampusGreenDark else FoodMapColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (!authError.isNullOrBlank()) {
                Surface(
                    color = FoodMapColors.ErrorSoft,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = authError!!,
                        color = FoodMapColors.Error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            PrimaryActionButton(
                text = if (isLoading) "Mendaftarkan..." else "Daftar",
                enabled = !isLoading,
                onClick = {
                    viewModel.register(nama, email, phone, password, selectedRole, onRegisterSuccess)
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sudah punya akun? ", fontSize = 14.sp, color = FoodMapColors.TextSecondary)
            Text(
                text = "Masuk",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = FoodMapColors.CampusGreenDark,
                modifier = Modifier.clickable {
                    viewModel.clearAuthError()
                    onNavigateToLogin()
                }
            )
        }
    }
}

@Composable
private fun DemoFillPill(label: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = FoodMapColors.Background,
        border = BorderStroke(1.dp, FoodMapColors.Outline)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = FoodMapColors.CampusGreenDark)
        }
    }
}

@Composable
private fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = FoodMapColors.TextPrimary)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = { Text(placeholder, fontSize = 14.sp, color = FoodMapColors.TextSecondary) },
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            visualTransformation = visualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = FoodMapColors.SurfaceCard,
                unfocusedContainerColor = FoodMapColors.SurfaceCard,
                focusedBorderColor = FoodMapColors.Primary,
                unfocusedBorderColor = FoodMapColors.Outline,
                focusedTextColor = FoodMapColors.TextPrimary,
                unfocusedTextColor = FoodMapColors.TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
