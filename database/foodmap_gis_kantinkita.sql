-- =============================================================================
-- Database Aplikasi: KantinKita FoodMapGIS (Android & Web Admin Real-Time)
-- Penyusun         : Adrian Akbar Firdaus (NIM 41155050240017)
-- Program Studi    : Teknik Informatika - Universitas Langlangbuana (UNLA)
-- Sumber Asli      : foodmap_gis.db (SQLite 3 - diekspor utuh tanpa diubah)
-- =============================================================================

BEGIN TRANSACTION;
CREATE TABLE activity_logs (
      log_id TEXT PRIMARY KEY,
      actor TEXT NOT NULL,
      action_type TEXT NOT NULL,
      message TEXT NOT NULL,
      entity_id TEXT DEFAULT '',
      created_at INTEGER NOT NULL
    );
INSERT INTO "activity_logs" VALUES('log_init','Warung Geprek Mas Budi','food_submitted','Mengajukan produk baru: Paket Geprek Sambal Matah Bali (Rp 21.000) menunggu persetujuan Admin.','fd_27',1797944232338);
INSERT INTO "activity_logs" VALUES('log_1797945088752_kwa5','Warung Geprek Mas Budi','food_submitted','Warung Geprek Mas Budi mengajukan produk baru: Geprek mentai (Rp 25.000).','fd_088751_15',1797945088752);
INSERT INTO "activity_logs" VALUES('log_1797945195716_tkbi','Warung Geprek Mas Budi','food_submitted','Warung Geprek Mas Budi mengajukan produk baru: kopi (Rp 10.000).','fd_195293_a6',1797945195716);
INSERT INTO "activity_logs" VALUES('log_1797945252469_fsfd','Warung Geprek Mas Budi','food_submitted','Warung Geprek Mas Budi mengajukan produk baru: bakso (Rp 20.000).','fd_252468_cp',1797945252470);
INSERT INTO "activity_logs" VALUES('log_1797945271777_l3bt','Admin KantinKita UNLA','food_approved','Admin menyetujui produk "bakso" dari Warung Geprek Mas Budi.','fd_252468_cp',1797945271777);
INSERT INTO "activity_logs" VALUES('log_1797945317341_w1b0','Warung Geprek Mas Budi','seller_location_updated','Warung Geprek Mas Budi memperbarui titik jualan ke (-7.05000, 107.73308).','res_01',1797945317341);
INSERT INTO "activity_logs" VALUES('log_1797945437834_jhth','Admin KantinKita UNLA','seller_blocked','Admin memblokir seller "Warung Geprek Mas Budi" (Alasan: Titik lokasi jualan tidak sesuai koordinat asli).','res_01',1797945437834);
INSERT INTO "activity_logs" VALUES('log_1797945701971_m57j','Admin Warung Geprek Mas Budi','seller_submitted','Admin Warung Geprek Mas Budi mengajukan titik jualan baru: warung seblak (-7.05000, 107.73307).','res_701934',1797945701971);
INSERT INTO "activity_logs" VALUES('log_1797945791032_by6e','Admin KantinKita UNLA','seller_approved','Admin menyetujui (Apply) seller "warung seblak". Toko kini aktif di aplikasi Mobile.','res_701934',1797945791032);
INSERT INTO "activity_logs" VALUES('log_1797945842792_lnqv','Admin KantinKita UNLA','seller_unblocked','Admin membuka blokir seller "Warung Geprek Mas Budi". Toko kembali tampil di Mobile.','res_01',1797945842792);
INSERT INTO "activity_logs" VALUES('log_1797945874214_c3ne','Warung Geprek Mas Budi','seller_location_updated','Warung Geprek Mas Budi memperbarui titik jualan ke (-6.91978, 107.58766).','res_01',1797945874214);
INSERT INTO "activity_logs" VALUES('log_1797945905531_09q7','Warung Geprek Mas Budi','seller_location_updated','Warung Geprek Mas Budi memperbarui titik jualan ke (-6.93615, 107.62447).','res_01',1797945905531);
INSERT INTO "activity_logs" VALUES('log_1797945961113_06qt','Adrian Akbar Firdaus','order_created','Pesanan baru #ORD-2026-101 oleh Adrian Akbar Firdaus di Warung Geprek Mas Budi (Rp 42.000).','ORD-2026-101',1797945961113);
INSERT INTO "activity_logs" VALUES('log_1797946031609_3x96','Admin KantinKita UNLA','food_approved','Admin menyetujui produk "kopi" dari Warung Geprek Mas Budi.','fd_195293_a6',1797946031609);
INSERT INTO "activity_logs" VALUES('log_1797946062010_l2my','Admin KantinKita UNLA','food_approved','Admin menyetujui produk "Geprek mentai" dari Warung Geprek Mas Budi.','fd_088751_15',1797946062010);
INSERT INTO "activity_logs" VALUES('log_1797946083428_plef','Admin KantinKita UNLA','food_approved','Admin menyetujui produk "Paket Geprek Sambal Matah Bali" dari Warung Geprek Mas Budi.','fd_27',1797946083429);
INSERT INTO "activity_logs" VALUES('log_1797946459834_55oq','warung seblak','food_submitted','warung seblak mengajukan produk baru: seblak ceker (Rp 18.000).','fd_459797_7c',1797946459834);
INSERT INTO "activity_logs" VALUES('log_1797946487445_v95e','warung seblak','food_submitted','warung seblak mengajukan produk baru: seblak tulang (Rp 20.000).','fd_487441_12',1797946487445);
INSERT INTO "activity_logs" VALUES('log_1797946497548_nrk6','Admin KantinKita UNLA','food_approved','Admin menyetujui produk "seblak tulang" dari warung seblak.','fd_487441_12',1797946497548);
INSERT INTO "activity_logs" VALUES('log_1797946498732_ov31','Admin KantinKita UNLA','food_approved','Admin menyetujui produk "seblak ceker" dari warung seblak.','fd_459797_7c',1797946498732);
INSERT INTO "activity_logs" VALUES('log_1797946576441_fiva','warung seblak','seller_location_updated','warung seblak memperbarui titik jualan ke (-6.93521, 107.62467).','res_701934',1797946576441);
INSERT INTO "activity_logs" VALUES('log_1797946612098_gj2d','warung seblak','seller_location_updated','warung seblak memperbarui titik jualan ke (-6.93557, 107.62523).','res_701934',1797946612098);
INSERT INTO "activity_logs" VALUES('log_1797946621100_xl5e','warung seblak','seller_location_updated','warung seblak memperbarui titik jualan ke (-6.93627, 107.62593).','res_701934',1797946621100);
INSERT INTO "activity_logs" VALUES('log_1797946884345_nyqa','warung seblak','food_submitted','warung seblak mengajukan produk baru: seblak pedas (Rp 18.000).','fd_884272_8f',1797946884345);
INSERT INTO "activity_logs" VALUES('log_1797946893608_ulqp','Admin KantinKita UNLA','food_approved','Admin menyetujui produk "seblak pedas" dari warung seblak.','fd_884272_8f',1797946893608);
CREATE TABLE admins (
      admin_id TEXT PRIMARY KEY,
      nama TEXT NOT NULL,
      email TEXT UNIQUE NOT NULL,
      password_hash TEXT NOT NULL,
      created_at INTEGER NOT NULL
    );
INSERT INTO "admins" VALUES('adm_01','Admin KantinKita UNLA','admin@unla.ac.id','ac0e7d037817094e9e0b4441f9bae3209d67b02fa484917065f71b16109a1a78',1797944232338);
CREATE TABLE couriers (
      courier_id TEXT PRIMARY KEY,
      nama TEXT NOT NULL,
      nomor_telepon TEXT NOT NULL
    );
INSERT INTO "couriers" VALUES('cur_01','Kang Rudi','0813-8899-1122');
INSERT INTO "couriers" VALUES('cur_02','Kang Dedi','0857-2100-4455');
CREATE TABLE delivery_locations (
      delivery_id TEXT PRIMARY KEY,
      order_id TEXT NOT NULL,
      latitude REAL NOT NULL,
      longitude REAL NOT NULL,
      timestamp INTEGER NOT NULL
    );
INSERT INTO "delivery_locations" VALUES('dlv_1797945965180','ORD-2026-101',-6.936099,107.624496,1797945965180);
INSERT INTO "delivery_locations" VALUES('dlv_1797945967229','ORD-2026-101',-6.948469,107.633924,1797945967229);
INSERT INTO "delivery_locations" VALUES('dlv_1797945969277','ORD-2026-101',-6.967054,107.637598,1797945969277);
INSERT INTO "delivery_locations" VALUES('dlv_1797945971330','ORD-2026-101',-6.981664,107.634013,1797945971330);
INSERT INTO "delivery_locations" VALUES('dlv_1797945973380','ORD-2026-101',-6.996821,107.630924,1797945973380);
INSERT INTO "delivery_locations" VALUES('dlv_1797945975441','ORD-2026-101',-7.007999,107.635542,1797945975441);
INSERT INTO "delivery_locations" VALUES('dlv_1797945977493','ORD-2026-101',-7.017254,107.652231,1797945977493);
INSERT INTO "delivery_locations" VALUES('dlv_1797945979551','ORD-2026-101',-7.023845,107.662102,1797945979551);
INSERT INTO "delivery_locations" VALUES('dlv_1797945981651','ORD-2026-101',-7.02185,107.679199,1797945981651);
INSERT INTO "delivery_locations" VALUES('dlv_1797945983723','ORD-2026-101',-7.028895,107.697098,1797945983723);
INSERT INTO "delivery_locations" VALUES('dlv_1797945985773','ORD-2026-101',-7.036316,107.716302,1797945985773);
INSERT INTO "delivery_locations" VALUES('dlv_1797945987818','ORD-2026-101',-7.050026,107.73307,1797945987818);
CREATE TABLE foods (
      food_id TEXT PRIMARY KEY,
      restaurant_id TEXT NOT NULL,
      nama_makanan TEXT NOT NULL,
      harga INTEGER NOT NULL,
      foto TEXT DEFAULT 'res:food_geprek',
      deskripsi TEXT DEFAULT '',
      kategori_menu TEXT DEFAULT 'Makanan',
      approval_status TEXT NOT NULL DEFAULT 'approved',
      rejection_reason TEXT DEFAULT '',
      submitted_at INTEGER NOT NULL,
      FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id) ON DELETE CASCADE
    );
INSERT INTO "foods" VALUES('fd_01','res_01','Paket Ayam Geprek Ori',15000,'res:food_geprek','Sambal bawang pedas, lalapan segar & nasi hangat','Makanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_02','res_01','Ayam Geprek Keju Lumer',19000,'res:food_geprek','Topping mozarella leleh, sambal bawang & nasi','Makanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_03','res_01','Es Teh Manis Kampus',5000,'res:food_esteh','Teh melati segar dingin ukuran jumbo','Minuman','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_04','res_01','Es Kopi Susu Gula Aren',14000,'res:food_kopi','Espresso robusta, susu segar & gula aren murni','Minuman','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_05','res_02','Nasi Timbel Ayam Bakar',22000,'res:food_geprek','Nasi timbel wangi, ayam bakar madu, tahu, tempe & sambal','Makanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_06','res_02','Soto Bandung Komplit',18000,'res:food_mie_bakso','Kuah bening daging sapi empuk, lobak & kacang kedelai','Makanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_07','res_02','Es Jeruk Peras Segar',8000,'res:food_esteh','Perasan jeruk manis asli dengan es batu','Minuman','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_08','res_03','Es Teh Solo Jumbo',5000,'res:food_esteh','Teh khas Solo wangi sepat manis dingin','Minuman','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_09','res_03','Thai Tea Original',10000,'res:food_kopi','Daun teh Thailand autentik dengan susu kental manis','Minuman','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_10','res_03','Lemon Tea Segar',8000,'res:food_esteh','Teh dingin dengan potongan lemon segar','Minuman','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_11','res_04','Mie Ayam Bakso Urat',18000,'res:food_mie_bakso','Mie kenyal topping ayam kecap & 2 bakso urat besar','Makanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_12','res_04','Mie Ayam Pangsit Goreng',14000,'res:food_mie_bakso','Mie ayam gurih dengan pangsit goreng renyah','Makanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_13','res_04','Bakso Komplit Kuah Kaldu',17000,'res:food_mie_bakso','Bakso urat, bakso halus, tahu bakso & bihun','Makanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_14','res_05','Batagor Kering Bumbu Kacang',16000,'res:food_jajanan','Batagor ikan tenggiri renyah siram bumbu kacang & jeruk limau','Jajanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_15','res_05','Siomay Bandung Komplit',15000,'res:food_jajanan','Siomay ikan, tahu, kentang, kol & telur rebus','Jajanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_16','res_06','Seblak Ceker Komplit',15000,'res:food_mie_bakso','Kerupuk, ceker empuk, sosis, bakso & kuah kencur pedas','Jajanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_17','res_06','Baso Aci Tulang Rangu',12000,'res:food_mie_bakso','Baso aci kenyal, cuanki lidah, pilus cikur & jeruk limau','Jajanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_18','res_07','Nasi Goreng Kampung Spesial',16000,'res:food_nasgor','Nasi goreng bumbu terasi, telur ceplok, ayam suwir & acar','Makanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_19','res_07','Kwetiau Goreng Seafood',19000,'res:food_nasgor','Kwetiau lembut dengan udang, bakso ikan & sawi hijau','Makanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_20','res_07','Teh Tarik Dingin',9000,'res:food_kopi','Teh tarik creamy manis pas teman makan malam','Minuman','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_21','res_08','Es Kopi Susu Kampus',16000,'res:food_kopi','Signature espresso house blend, susu creamy & gula aren','Minuman','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_22','res_08','Matcha Latte Iced',18000,'res:food_esteh','Matcha Uji Jepang dengan susu segar','Minuman','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_23','res_09','Sate Padang Daging (10 Tusuk)',25000,'res:food_geprek','Sate daging sapi kuah rempah kental khas Padang & ketupat','Makanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_24','res_09','Sate Lidah & Daging Campur',22000,'res:food_geprek','Campuran lidah & daging sapi dengan bawang goreng','Makanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_25','res_10','Martabak Coklat Keju Susu',22000,'res:food_jajanan','Adonan lembut mentega wangi, meses coklat & keju parut','Jajanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_26','res_10','Martabak Telor Bebek Spesial',26000,'res:food_jajanan','Kulit renyah isi daging cincang, daun bawang & acar','Jajanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_27','res_01','Paket Geprek Sambal Matah Bali',21000,'res:food_geprek','Ayam geprek renyah dengan topping sambal matah segar & nasi pulen','Makanan','approved','',1797944232338);
INSERT INTO "foods" VALUES('fd_088751_15','res_01','Geprek mentai',25000,'res:food_geprek','pedasss','Makanan','approved','',1797945088751);
INSERT INTO "foods" VALUES('fd_195293_a6','res_01','kopi',10000,'res:food_kopi','bisa nahan ngantuk','Minuman','approved','',1797945195293);
INSERT INTO "foods" VALUES('fd_252468_cp','res_01','bakso',20000,'res:food_mie_bakso','pedas','Makanan','approved','',1797945252468);
INSERT INTO "foods" VALUES('fd_459797_7c','res_701934','seblak ceker',18000,'res:food_mie_bakso','','Makanan','approved','',1797946459797);
INSERT INTO "foods" VALUES('fd_487441_12','res_701934','seblak tulang',20000,'res:food_mie_bakso','','Makanan','approved','',1797946487441);
INSERT INTO "foods" VALUES('fd_884272_8f','res_701934','seblak pedas',18000,'res:food_mie_bakso','','Makanan','approved','',1797946884272);
CREATE TABLE order_details (
      detail_id TEXT PRIMARY KEY,
      order_id TEXT NOT NULL,
      food_id TEXT NOT NULL,
      nama_makanan TEXT NOT NULL,
      jumlah INTEGER NOT NULL,
      harga INTEGER NOT NULL,
      FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE
    );
INSERT INTO "order_details" VALUES('ORD-2026-101_D1','ORD-2026-101','fd_252468_cp','bakso',1,20000);
INSERT INTO "order_details" VALUES('ORD-2026-101_D2','ORD-2026-101','fd_01','Paket Ayam Geprek Ori',1,15000);
CREATE TABLE orders (
      order_id TEXT PRIMARY KEY,
      user_id TEXT NOT NULL,
      user_name TEXT NOT NULL,
      restaurant_id TEXT NOT NULL,
      restaurant_nama TEXT NOT NULL,
      courier_id TEXT NOT NULL,
      courier_nama TEXT NOT NULL,
      courier_telepon TEXT NOT NULL,
      tanggal INTEGER NOT NULL,
      subtotal INTEGER NOT NULL,
      ongkir INTEGER NOT NULL,
      total INTEGER NOT NULL,
      metode_pembayaran TEXT NOT NULL,
      status TEXT NOT NULL,
      alamat_label TEXT NOT NULL,
      alamat_lat REAL NOT NULL,
      alamat_lng REAL NOT NULL
    );
INSERT INTO "orders" VALUES('ORD-2026-101','usr_adrian','Adrian Akbar Firdaus','res_01','Warung Geprek Mas Budi','cur_01','Kang Rudi','0813-8899-1122',1797945959857,35000,7000,42000,'Bayar di tempat (Tunai)','selesai','Lokasi GPS aktif (-7,05000, 107,73307)',-7.049999,107.7330731);
CREATE TABLE restaurants (
      restaurant_id TEXT PRIMARY KEY,
      owner_user_id TEXT DEFAULT '',
      owner_nama TEXT DEFAULT '',
      nama TEXT NOT NULL,
      alamat TEXT NOT NULL,
      kategori TEXT NOT NULL,
      spesialisasi TEXT DEFAULT '',
      latitude REAL NOT NULL,
      longitude REAL NOT NULL,
      foto TEXT DEFAULT 'res:food_geprek',
      rating REAL DEFAULT 4.8,
      jam_buka TEXT DEFAULT '08.00–21.00',
      harga_mulai INTEGER DEFAULT 15000,
      approval_status TEXT NOT NULL DEFAULT 'approved',
      is_blocked INTEGER NOT NULL DEFAULT 0,
      block_reason TEXT DEFAULT '',
      updated_at INTEGER NOT NULL
    );
INSERT INTO "restaurants" VALUES('res_01','usr_resto','Mas Budi (Seller Demo)','Warung Geprek Mas Budi','Jl. Karapitan No. 120, Cikawao, Bandung','Makanan berat','Ayam Geprek · Sambal Bawang',-6.936153022946641044e+00,1.076244701782928246e+02,'res:food_geprek',4.8,'09.00–21.30',15000,'approved',0,'',1797945905481);
INSERT INTO "restaurants" VALUES('res_02','usr_s02','Bu Dewi Ampera','Warung Nasi Ampera Karapitan','Jl. Karapitan No. 98, Lengkong, Bandung','Makanan berat','Nasi Timbel · Masakan Sunda',-6.92455,107.6134,'res:food_nasgor',4.9,'08.00–21.00',18000,'approved',0,'',1797944313161);
INSERT INTO "restaurants" VALUES('res_03','usr_s03','Teh Siska','Es Teh & Thai Tea Kampus','Jl. Karapitan No. 112, Dekat Gerbang UNLA','Minuman','Es Teh Melati · Thai Tea',-6.9268,107.6159,'res:food_esteh',4.7,'08.30–20.30',5000,'approved',0,'',1797944232338);
INSERT INTO "restaurants" VALUES('res_04','usr_s04','Pak Slamet','Mie Ayam Bakso Pak Slamet','Jl. Cikawao No. 48, Lengkong, Bandung','Makanan berat','Mie Ayam · Bakso Urat',-6.9222,107.6156,'res:food_mie_bakso',4.9,'09.00–21.00',14000,'approved',0,'',1797944232338);
INSERT INTO "restaurants" VALUES('res_05','usr_s05','Mang Asep','Batagor & Siomay Burangrang','Jl. Burangrang No. 41, Lengkong, Bandung','Jajanan','Batagor Kuah · Siomay Ikan',-6.9267,107.6194,'res:food_jajanan',4.8,'10.00–21.00',15000,'approved',0,'',1797944232338);
INSERT INTO "restaurants" VALUES('res_06','usr_s06','Teh Nita','Seblak Sultan Lengkong','Jl. Lengkong Kecil No. 18, Bandung','Jajanan','Seblak Ceker · Baso Aci',-6.9234,107.6104,'res:food_mie_bakso',4.6,'11.00–22.00',12000,'approved',0,'',1797944232338);
INSERT INTO "restaurants" VALUES('res_07','usr_s07','Bang Jali','Nasi Goreng Bang Jali','Jl. Lengkong Besar No. 72, Bandung','Makanan berat','Nasi Goreng · Kwetiau',-6.9278,107.6085,'res:food_nasgor',4.7,'16.00–23.30',16000,'approved',0,'',1797944232338);
INSERT INTO "restaurants" VALUES('res_08','usr_s08','Kang Fajar','Kopi Sudut Kampus','Jl. Lodaya No. 65, Turangga, Bandung','Minuman','Es Kopi Susu · Matcha Latte',-6.9322,107.6216,'res:food_kopi',4.8,'08.00–22.00',15000,'approved',0,'',1797944232338);
INSERT INTO "restaurants" VALUES('res_09','usr_s09','Mak Syukur','Sate Padang Mak Syukur','Jl. Asia Afrika No. 88, Bandung','Makanan berat','Sate Daging · Ketupat Kuah',-6.9212,107.6056,'res:food_geprek',4.8,'15.00–22.30',22000,'approved',0,'',1797944232338);
INSERT INTO "restaurants" VALUES('res_10','usr_s10','Koh Hendra','Martabak Manis Burangrang','Jl. Burangrang No. 62, Bandung','Jajanan','Martabak Coklat Keju · Telor',-6.931,107.6258,'res:food_jajanan',4.7,'15.30–23.00',20000,'approved',0,'',1797944232338);
INSERT INTO "restaurants" VALUES('res_701934','usr_resto','Admin Warung Geprek Mas Budi','warung seblak','Jl. Karapitan, Dekat UNLA, Bandung','Makanan berat','Menu Kampus Murah',-6.936270701439610776e+00,1.07625932718182753e+02,'res:food_geprek',4.8,'09.00–21.00',15000,'approved',0,'',1797946621099);
CREATE TABLE users (
      user_id TEXT PRIMARY KEY,
      nama TEXT NOT NULL,
      email TEXT UNIQUE NOT NULL,
      no_telepon TEXT NOT NULL,
      password_hash TEXT NOT NULL,
      role TEXT NOT NULL,
      restaurant_id TEXT,
      created_at INTEGER NOT NULL
    );
INSERT INTO "users" VALUES('usr_adrian','Adrian Akbar Firdaus','adrian@unla.ac.id','0812-2345-6789','ef797c8118f02dfb649607dd5d3f8c7623048c9c063d532cc95c5ed7a898a64f','pelanggan',NULL,1797944232338);
INSERT INTO "users" VALUES('usr_resto','Admin Warung Geprek Mas Budi','resto@unla.ac.id','0813-2200-1100','ef797c8118f02dfb649607dd5d3f8c7623048c9c063d532cc95c5ed7a898a64f','restoran','res_01',1797944232338);
INSERT INTO "users" VALUES('usr_kurir','Kang Rudi (Kurir Kampus)','kurir@unla.ac.id','0813-8899-1122','ef797c8118f02dfb649607dd5d3f8c7623048c9c063d532cc95c5ed7a898a64f','kurir',NULL,1797944232338);
COMMIT;
