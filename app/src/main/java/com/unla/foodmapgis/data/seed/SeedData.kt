package com.unla.foodmapgis.data.seed

import com.unla.foodmapgis.data.local.SecurityUtils
import com.unla.foodmapgis.data.model.Courier
import com.unla.foodmapgis.data.model.Food
import com.unla.foodmapgis.data.model.Restaurant
import com.unla.foodmapgis.data.model.User
import com.unla.foodmapgis.data.model.UserRole

/**
 * Data awal (Seed) sesuai PRD Bagian 13:
 * - Wilayah studi: Sekitar Universitas Langlangbuana (UNLA), Jl. Karapitan No. 116, Bandung (-6.9255, 107.6148)
 * - 10 Restoran/penjual makanan lengkap dengan koordinat geografis asli kawasan Karapitan/Cikawao/Lengkong/Burangrang
 * - 26 Menu makanan dengan nama, harga, deskripsi, dan foto
 * - 2 Data kurir + 3 akun demo (Pelanggan, Restoran, Kurir) dengan kata sandi di-hash SHA-256
 */
object SeedData {

    const val CAMPUS_LAT = -6.92550
    const val CAMPUS_LNG = 107.61480
    const val CAMPUS_LABEL = "Kampus UNLA · Jl. Karapitan No. 116"

    private const val IMG_GEPREK = "res:food_geprek"
    private const val IMG_GEPREK_KEJU = "res:food_jajanan"
    private const val IMG_MIE = "res:food_mie_bakso"
    private const val IMG_NASGOR = "res:food_nasgor"
    private const val IMG_KOPI = "res:food_kopi"
    private const val IMG_ESTEH = "res:food_esteh"

    fun demoUsers(): List<User> = listOf(
        User(
            userId = "usr_adrian",
            nama = "Adrian Akbar Firdaus",
            email = "adrian@unla.ac.id",
            noTelepon = "0812-2345-6789",
            passwordHash = SecurityUtils.sha256("12345678"),
            role = UserRole.PELANGGAN.key
        ),
        User(
            userId = "usr_resto",
            nama = "Admin Warung Geprek Mas Budi",
            email = "resto@unla.ac.id",
            noTelepon = "0813-2200-1100",
            passwordHash = SecurityUtils.sha256("12345678"),
            role = UserRole.RESTORAN.key,
            restaurantId = "res_01"
        ),
        User(
            userId = "usr_kurir",
            nama = "Kang Rudi (Kurir Kampus)",
            email = "kurir@unla.ac.id",
            noTelepon = "0813-8899-1122",
            passwordHash = SecurityUtils.sha256("12345678"),
            role = UserRole.KURIR.key
        )
    )

    fun couriers(): List<Courier> = listOf(
        Courier("cur_01", "Kang Rudi", "0813-8899-1122"),
        Courier("cur_02", "Kang Dedi", "0857-2100-4455")
    )

    /** 10 Restoran di sekitar Kampus Universitas Langlangbuana (UNLA) Bandung */
    fun restaurants(): List<Restaurant> = listOf(
        Restaurant(
            restaurantId = "res_01",
            nama = "Warung Geprek Mas Budi",
            alamat = "Jl. Karapitan No. 120, Cikawao, Bandung",
            kategori = "Makanan berat",
            spesialisasi = "Ayam Geprek · Sambal Bawang",
            latitude = -6.92510,
            longitude = 107.61640,
            foto = IMG_GEPREK,
            rating = 4.8,
            jamBuka = "09.00–21.30",
            hargaMulai = 15000
        ),
        Restaurant(
            restaurantId = "res_02",
            nama = "Warung Nasi Ampera Karapitan",
            alamat = "Jl. Karapitan No. 98, Lengkong, Bandung",
            kategori = "Makanan berat",
            spesialisasi = "Nasi Timbel · Masakan Sunda",
            latitude = -6.92455,
            longitude = 107.61340,
            foto = IMG_NASGOR,
            rating = 4.9,
            jamBuka = "08.00–21.00",
            hargaMulai = 18000
        ),
        Restaurant(
            restaurantId = "res_03",
            nama = "Es Teh & Thai Tea Kampus",
            alamat = "Jl. Karapitan No. 112, Dekat Gerbang UNLA",
            kategori = "Minuman",
            spesialisasi = "Es Teh Melati · Thai Tea",
            latitude = -6.92680,
            longitude = 107.61590,
            foto = IMG_ESTEH,
            rating = 4.7,
            jamBuka = "08.30–20.30",
            hargaMulai = 5000
        ),
        Restaurant(
            restaurantId = "res_04",
            nama = "Mie Ayam Bakso Pak Slamet",
            alamat = "Jl. Cikawao No. 48, Lengkong, Bandung",
            kategori = "Makanan berat",
            spesialisasi = "Mie Ayam · Bakso Urat",
            latitude = -6.92220,
            longitude = 107.61560,
            foto = IMG_MIE,
            rating = 4.9,
            jamBuka = "09.00–21.00",
            hargaMulai = 14000
        ),
        Restaurant(
            restaurantId = "res_05",
            nama = "Batagor & Siomay Burangrang",
            alamat = "Jl. Burangrang No. 41, Lengkong, Bandung",
            kategori = "Jajanan",
            spesialisasi = "Batagor Kuah · Siomay Ikan",
            latitude = -6.92670,
            longitude = 107.61940,
            foto = IMG_GEPREK_KEJU,
            rating = 4.8,
            jamBuka = "10.00–21.00",
            hargaMulai = 15000
        ),
        Restaurant(
            restaurantId = "res_06",
            nama = "Seblak Sultan Lengkong",
            alamat = "Jl. Lengkong Kecil No. 18, Bandung",
            kategori = "Jajanan",
            spesialisasi = "Seblak Ceker · Baso Aci",
            latitude = -6.92340,
            longitude = 107.61040,
            foto = IMG_MIE,
            rating = 4.6,
            jamBuka = "11.00–22.00",
            hargaMulai = 12000
        ),
        Restaurant(
            restaurantId = "res_07",
            nama = "Nasi Goreng Bang Jali",
            alamat = "Jl. Lengkong Besar No. 72, Bandung",
            kategori = "Makanan berat",
            spesialisasi = "Nasi Goreng · Kwetiau",
            latitude = -6.92780,
            longitude = 107.60850,
            foto = IMG_NASGOR,
            rating = 4.7,
            jamBuka = "16.00–23.30",
            hargaMulai = 16000
        ),
        Restaurant(
            restaurantId = "res_08",
            nama = "Kopi Sudut Kampus",
            alamat = "Jl. Lodaya No. 65, Turangga, Bandung",
            kategori = "Minuman",
            spesialisasi = "Es Kopi Susu · Matcha Latte",
            latitude = -6.93220,
            longitude = 107.62160,
            foto = IMG_KOPI,
            rating = 4.8,
            jamBuka = "08.00–22.00",
            hargaMulai = 15000
        ),
        Restaurant(
            restaurantId = "res_09",
            nama = "Sate Padang Mak Syukur",
            alamat = "Jl. Asia Afrika No. 88, Bandung",
            kategori = "Makanan berat",
            spesialisasi = "Sate Daging · Ketupat Kuah",
            latitude = -6.92120,
            longitude = 107.60560,
            foto = IMG_GEPREK,
            rating = 4.8,
            jamBuka = "15.00–22.30",
            hargaMulai = 22000
        ),
        Restaurant(
            restaurantId = "res_10",
            nama = "Martabak Manis Burangrang",
            alamat = "Jl. Burangrang No. 62, Bandung",
            kategori = "Jajanan",
            spesialisasi = "Martabak Coklat Keju · Telor",
            latitude = -6.93100,
            longitude = 107.62580,
            foto = IMG_GEPREK_KEJU,
            rating = 4.7,
            jamBuka = "15.30–23.00",
            hargaMulai = 20000
        )
    )

    /** 26 Menu makanan tersebar di 10 restoran (memenuhi target minimal 20 menu) */
    fun foods(): List<Food> = listOf(
        // res_01: Warung Geprek Mas Budi (4 menu — cocok dengan desain Stitch)
        Food("fd_01", "res_01", "Paket Ayam Geprek Ori", 15000, IMG_GEPREK, "Sambal bawang pedas, lalapan segar & nasi hangat", "Makanan"),
        Food("fd_02", "res_01", "Ayam Geprek Keju Lumer", 19000, IMG_GEPREK_KEJU, "Topping mozarella leleh, sambal bawang & nasi", "Makanan"),
        Food("fd_03", "res_01", "Es Teh Manis Kampus", 5000, IMG_ESTEH, "Teh melati segar dingin ukuran jumbo", "Minuman"),
        Food("fd_04", "res_01", "Es Kopi Susu Gula Aren", 14000, IMG_KOPI, "Espresso robusta, susu segar & gula aren murni", "Minuman"),

        // res_02: Warung Nasi Ampera Karapitan (3 menu)
        Food("fd_05", "res_02", "Nasi Timbel Ayam Bakar", 22000, IMG_GEPREK, "Nasi timbel wangi, ayam bakar madu, tahu, tempe & sambal", "Makanan"),
        Food("fd_06", "res_02", "Soto Bandung Komplit", 18000, IMG_MIE, "Kuah bening daging sapi empuk, lobak & kacang kedelai", "Makanan"),
        Food("fd_07", "res_02", "Es Jeruk Peras Segar", 8000, IMG_ESTEH, "Perasan jeruk manis asli dengan es batu", "Minuman"),

        // res_03: Es Teh & Thai Tea Kampus (3 menu)
        Food("fd_08", "res_03", "Es Teh Solo Jumbo", 5000, IMG_ESTEH, "Teh khas Solo wangi sepat manis dingin", "Minuman"),
        Food("fd_09", "res_03", "Thai Tea Original", 10000, IMG_KOPI, "Daun teh Thailand autentik dengan susu kental manis", "Minuman"),
        Food("fd_10", "res_03", "Lemon Tea Segar", 8000, IMG_ESTEH, "Teh dingin dengan potongan lemon segar", "Minuman"),

        // res_04: Mie Ayam Bakso Pak Slamet (3 menu)
        Food("fd_11", "res_04", "Mie Ayam Bakso Urat", 18000, IMG_MIE, "Mie kenyal topping ayam kecap & 2 bakso urat besar", "Makanan"),
        Food("fd_12", "res_04", "Mie Ayam Pangsit Goreng", 14000, IMG_MIE, "Mie ayam gurih dengan pangsit goreng renyah", "Makanan"),
        Food("fd_13", "res_04", "Bakso Komplit Kuah Kaldu", 17000, IMG_MIE, "Bakso urat, bakso halus, tahu bakso & bihun", "Makanan"),

        // res_05: Batagor & Siomay Burangrang (2 menu)
        Food("fd_14", "res_05", "Batagor Kering Bumbu Kacang", 16000, IMG_GEPREK_KEJU, "Batagor ikan tenggiri renyah siram bumbu kacang & jeruk limau", "Jajanan"),
        Food("fd_15", "res_05", "Siomay Bandung Komplit", 15000, IMG_GEPREK_KEJU, "Siomay ikan, tahu, kentang, kol & telur rebus", "Jajanan"),

        // res_06: Seblak Sultan Lengkong (2 menu)
        Food("fd_16", "res_06", "Seblak Ceker Komplit", 15000, IMG_MIE, "Kerupuk, ceker empuk, sosis, bakso & kuah kencur pedas", "Jajanan"),
        Food("fd_17", "res_06", "Baso Aci Tulang Rangu", 12000, IMG_MIE, "Baso aci kenyal, cuanki lidah, pilus cikur & jeruk limau", "Jajanan"),

        // res_07: Nasi Goreng Bang Jali (3 menu)
        Food("fd_18", "res_07", "Nasi Goreng Kampung Spesial", 16000, IMG_NASGOR, "Nasi goreng bumbu terasi, telur ceplok, ayam suwir & acar", "Makanan"),
        Food("fd_19", "res_07", "Kwetiau Goreng Seafood", 19000, IMG_NASGOR, "Kwetiau lembut dengan udang, bakso ikan & sawi hijau", "Makanan"),
        Food("fd_20", "res_07", "Teh Tarik Dingin", 9000, IMG_KOPI, "Teh tarik creamy manis pas teman makan malam", "Minuman"),

        // res_08: Kopi Sudut Kampus (2 menu)
        Food("fd_21", "res_08", "Es Kopi Susu Kampus", 16000, IMG_KOPI, "Signature espresso house blend, susu creamy & gula aren", "Minuman"),
        Food("fd_22", "res_08", "Matcha Latte Iced", 18000, IMG_ESTEH, "Matcha Uji Jepang dengan susu segar", "Minuman"),

        // res_09: Sate Padang Mak Syukur (2 menu)
        Food("fd_23", "res_09", "Sate Padang Daging (10 Tusuk)", 25000, IMG_GEPREK, "Sate daging sapi kuah rempah kental khas Padang & ketupat", "Makanan"),
        Food("fd_24", "res_09", "Sate Lidah & Daging Campur", 22000, IMG_GEPREK, "Campuran lidah & daging sapi dengan bawang goreng", "Makanan"),

        // res_10: Martabak Manis Burangrang (2 menu)
        Food("fd_25", "res_10", "Martabak Coklat Keju Susu", 22000, IMG_GEPREK_KEJU, "Adonan lembut mentega wangi, meses coklat & keju parut", "Jajanan"),
        Food("fd_26", "res_10", "Martabak Telor Bebek Spesial", 26000, IMG_GEPREK_KEJU, "Kulit renyah isi daging cincang, daun bawang & acar", "Jajanan")
    )
}
