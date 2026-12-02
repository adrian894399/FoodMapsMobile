# KantinKita GIS — Aplikasi Pemesanan Makanan Berbasis Lokasi (GIS & Android)

> **Tugas Praktikum Mata Kuliah Geographic Information System (GIS)**  
> **Disusun oleh:** Adrian Akbar Firdaus (NIM `41155050240017`)  
> **Program Studi:** Teknik Informatika, Universitas Langlangbuana · Kelas A1 · Semester Ganjil 2026

---

## 1. Latar Belakang

Mahasiswa dan warga di sekitar kampus **Universitas Langlangbuana (UNLA), Jl. Karapitan No. 116, Bandung** sering mengalami kesulitan untuk mengetahui warung atau restoran apa saja yang dekat dengan posisi mereka, berapa jarak pastinya, dan apakah makanan sedang diantar ke lokasi tujuan. Informasi tempat makan biasanya tersebar dan tidak terhubung dengan peta digital.

**KantinKita GIS** dibangun sebagai aplikasi Android native (Kotlin + Jetpack Compose) yang menerapkan konsep **Geographic Information System (GIS)** secara langsung untuk menyelesaikan masalah tersebut:

| Masalah | Solusi dalam Aplikasi |
| --- | --- |
| Sulit mengetahui restoran terdekat | Pencarian restoran terdekat berbasis GPS & rumus **Haversine** |
| Jarak dan lokasi restoran tidak jelas | Visualisasi seluruh restoran sebagai marker pada peta digital gratis (**MapLibre + OpenStreetMap**) |
| Status pesanan tidak transparan | Pelacakan pesanan real-time, rute pengantaran (polyline), dan posisi kurir bergerak |
| Data penjual sekitar kampus belum terpetakan | Basis data spasial berisi **10 restoran berkoordinat** dan **26 menu makanan** di sekitar UNLA |

### Ringkasan 8 Fitur GIS Wajib & Teknologi Gratis
Aplikasi ini dirancang **100% gratis tanpa API Key Google Maps dan tanpa kartu kredit**:

1. **GPS** — Mengambil koordinat pengguna lewat `FusedLocationProviderClient` dengan izin lokasi runtime.
2. **Geolocation** — Menampilkan titik biru posisi pengguna (`#378ADD`) pada peta + opsi **Pilih Titik Manual** bila GPS ditolak/kurang akurat.
3. **Digital Mapping** — Menggunakan **MapLibre Android SDK (OpenGL)** dengan tile **OpenStreetMap**.
4. **Spatial Database** — 7 tabel/koleksi (`users`, `restaurants`, `foods`, `orders`, `order_details`, `couriers`, `delivery_locations`) dengan dukungan dual-mode **Firebase Cloud Firestore** (offline persistence) dan cache lokal.
5. **Nearest Restaurant** — Mengurutkan 10 restoran dari jarak terdekat pada halaman **Beranda**.
6. **Distance Calculation** — Rumus **Haversine** ($R = 6.371\text{ km}$) dengan tampilan jarak `"250 m"` atau `"1,2 km"`.
7. **Route Mapping** — Menggambar rute jalan sebagai polyline (OSRM berbasis OSM + fallback waypoint lokal) dengan perbandingan jarak jalan vs garis lurus Haversine.
8. **Spatial Visualization** — Menampilkan seluruh persebaran 10 restoran sekitar Kampus UNLA sekaligus sebagai marker merah (`#E24B4A`) di halaman **Peta**.

---

## 2. Cara Masuk ke Aplikasi

### A. Login Menggunakan Akun Demo Siap Pakai
Saat aplikasi dibuka, kamu bisa langsung masuk menggunakan salah satu akun demo berikut (atau cukup ketuk tombol cepat **Pelanggan / Restoran / Kurir** di bawah tombol *Masuk*):

| Peran | Email | Kata Sandi | Fungsi Utama |
| --- | --- | --- | --- |
| **Pelanggan** | `adrian@unla.ac.id` | `12345678` | Cari restoran terdekat, buka Peta GIS, lihat menu, pesan, dan lacak kurir |
| **Restoran** | `resto@unla.ac.id` | `12345678` | Melihat pesanan masuk dan memperbarui status (`Diproses` → `Diantar`) |
| **Kurir** | `kurir@unla.ac.id` | `12345678` | Melihat rute pengantaran, menjalankan simulasi gerak kurir tiap 2 detik, dan menandai `Selesai` |

### B. Registrasi Akun Baru
1. Pada halaman **Login**, ketuk tautan **`Daftar`** di bagian bawah.
2. Isi **Nama lengkap**, **Email**, **Nomor telepon**, dan **Kata sandi** (minimal 8 karakter; disimpan aman dalam bentuk hash SHA-256).
3. Pilih peran (**Pelanggan**, **Restoran**, atau **Kurir**), lalu ketuk **`Daftar`**.
4. Setelah masuk, izinkan akses **Lokasi (GPS)** agar aplikasi langsung membaca posisimu *(jika ditolak, aplikasi tetap berjalan dan menyediakan fitur **Pilih Titik Manual** serta tombol cepat **Simulasi di Kampus UNLA** pada halaman Peta)*.

### C. Alur Pemesanan Singkat
1. **Beranda:** Cari makanan atau filter kategori (`Semua`, `Makanan berat`, `Minuman`, `Jajanan`) & radius jarak, lalu pilih restoran dari daftar **Terdekat dari kamu**.
2. **Peta GIS:** Lihat persebaran 10 restoran di sekitar UNLA, geser cepat dengan tombol **`< 1 / 10 >`** atau ketuk marker merah untuk *auto-zoom*, lalu ketuk **`Lihat Menu`**.
3. **Menu & Keranjang:** Tambah menu ke keranjang (1 pesanan untuk 1 restoran), cek alamat pengiriman GPS / ubah titik di peta, pilih pembayaran simulasi (**Tunai** atau **Transfer Simulasi**), lalu ketuk **`Pesan Sekarang`**.
4. **Pelacakan Pesanan:** Pantau pergerakan kurir tiap 2 detik sepanjang rute polyline serta perubahan status otomatis (`Menunggu konfirmasi` → `Diproses` → `Diantar` → `Selesai`).
5. **Uji Mode Offline (`TC-13`):** Buka tab **Profil** lalu aktifkan sakelar **`Simulasi Mode Offline`** untuk melihat banner peringatan offline, data restoran cache lokal, dan antrean pesanan offline.

---

## 3. Cara Menginstal & Menjalankan Aplikasi

### Opsi A — Install Langsung via File APK (Di HP Android)
1. Unduh file **`app-debug.apk`** (dari hasil build `app/build/outputs/apk/debug/app-debug.apk` atau tab *Releases* GitHub).
2. Kirim file APK ke HP Android (minimal **Android 7.0 / API 24**).
3. Ketuk file APK tersebut lalu pilih **Instal**. *(Jika diminta izin keamanan, aktifkan **Izinkan instalasi dari sumber ini / Unknown sources**.)*
4. Buka aplikasi **KantinKita GIS** dari menu HP dan login menggunakan akun demo pada Bagian 2.

### Opsi B — Clone & Jalankan dari Source Code di Android Studio
#### Prasyarat
- **Android Studio** (versi terbaru / Ladybug, Meerkat, atau Rabbit dengan AGP 9.x)
- **JDK 17**
- **Android SDK** (minimal API 24 untuk target perangkat)

#### Langkah-langkah
1. **Clone repositori:**
   ```bash
   git clone https://github.com/adrian894399/FoodMapsMobile.git
   cd FoodMapsMobile
   ```
2. **Buka di Android Studio:**
   - Pilih **File → Open...**, lalu pilih folder `FoodMapGIS` dan klik **Trust Project**.
   - Tunggu proses **Gradle Sync** selesai sampai muncul **`BUILD SUCCESSFUL`**.
3. **Jalankan di Emulator atau HP Android:**
   - **Emulator:** Pilih AVD pada dropdown perangkat di toolbar atas, lalu klik **`▶` Run** (`Shift + F10`). Untuk menguji GPS area kampus, buka menu **`...` (Extended Controls) → Location** dan masukkan koordinat UNLA: Latitude `-6.92550`, Longitude `107.61480`.
   - **HP Android via Kabel USB:**
     1. Aktifkan **Opsi Pengembang (*Developer Options*)** → aktifkan **Debugging USB (*USB Debugging*)**.
     2. *(Khusus HP Xiaomi / Redmi / POCO)* Aktifkan juga **Instal melalui USB (*Install via USB*)** di dalam Opsi Pengembang.
     3. Colok kabel USB ke laptop, pilih perangkat HP di Android Studio, lalu klik **`▶` Run**.
4. **Build APK via Terminal (Opsional):**
   ```bash
   ./gradlew assembleDebug
   ./gradlew testDebugUnitTest
   ```
   File APK hasil build akan tersimpan di `app/build/outputs/apk/debug/app-debug.apk`.

#### Menghubungkan Firebase (Opsional — Gratis Spark Plan)
Aplikasi sudah dapat berjalan penuh tanpa konfigurasi tambahan menggunakan penyimpanan lokal persisten. Jika ingin menyambungkan ke proyek **Firebase Authentication & Cloud Firestore** sendiri:
1. Buat proyek gratis di [Firebase Console](https://console.firebase.google.com) dan tambahkan aplikasi Android dengan package name `com.unla.foodmapgis`.
2. Aktifkan **Authentication (Email/Password)** dan **Cloud Firestore**.
3. Unduh file `google-services.json`, letakkan di `app/google-services.json` *(jangan di-commit ke repositori publik)*, lalu jalankan ulang build.

---

## 4. Hasil Screenshot Aplikasi

> *(Bagian ini disiapkan kosong — silakan unggah gambar screenshot ke folder `screenshots/` lalu isi link gambarnya di tabel di bawah ini.)*

### A. Autentikasi (Login & Registrasi)
| Halaman Login | Halaman Registrasi |
| :---: | :---: |
| <!-- ![Login](screenshots/01_login.jpg) --> *(isi screenshot di sini)* | <!-- ![Registrasi](screenshots/02_registrasi.jpg) --> *(isi screenshot di sini)* |

### B. Beranda & Peta GIS (MapLibre + OpenStreetMap)
| Halaman Beranda (Terdekat Haversine) | Halaman Peta GIS (10 Marker Restoran) |
| :---: | :---: |
| <!-- ![Beranda](screenshots/03_beranda.jpg) --> *(isi screenshot di sini)* | <!-- ![Peta GIS](screenshots/04_peta_gis.jpg) --> *(isi screenshot di sini)* |

### C. Menu Makanan & Keranjang Pemesanan
| Halaman Menu Makanan | Halaman Keranjang & Pemesanan |
| :---: | :---: |
| <!-- ![Menu Makanan](screenshots/05_menu.jpg) --> *(isi screenshot di sini)* | <!-- ![Keranjang](screenshots/06_keranjang.jpg) --> *(isi screenshot di sini)* |

### D. Pelacakan Pesanan & Profil / Mode Offline
| Halaman Pelacakan Pesanan (Rute & Kurir) | Halaman Profil & Uji Mode Offline |
| :---: | :---: |
| <!-- ![Pelacakan](screenshots/07_pelacakan.jpg) --> *(isi screenshot di sini)* | <!-- ![Profil](screenshots/08_profil.jpg) --> *(isi screenshot di sini)* |

### E. Dashboard Peran Restoran & Kurir
| Dashboard Restoran | Dashboard Kurir (Simulasi GPS) |
| :---: | :---: |
| <!-- ![Dashboard Restoran](screenshots/09_restoran.jpg) --> *(isi screenshot di sini)* | <!-- ![Dashboard Kurir](screenshots/10_kurir.jpg) --> *(isi screenshot di sini)* |
