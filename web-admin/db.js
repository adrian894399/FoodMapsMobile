const fs = require("node:fs");
const path = require("node:path");
const crypto = require("node:crypto");
const { DatabaseSync } = require("node:sqlite");

const DB_PATH = path.join(__dirname, "foodmap_gis.db");

function sha256(str) {
  return crypto.createHash("sha256").update(String(str), "utf8").digest("hex");
}

function initDb() {
  const db = new DatabaseSync(DB_PATH);
  db.exec("PRAGMA foreign_keys = ON;");
  db.exec("PRAGMA journal_mode = WAL;");

  db.exec(`
    CREATE TABLE IF NOT EXISTS admins (
      admin_id TEXT PRIMARY KEY,
      nama TEXT NOT NULL,
      email TEXT UNIQUE NOT NULL,
      password_hash TEXT NOT NULL,
      created_at INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS users (
      user_id TEXT PRIMARY KEY,
      nama TEXT NOT NULL,
      email TEXT UNIQUE NOT NULL,
      no_telepon TEXT NOT NULL,
      password_hash TEXT NOT NULL,
      role TEXT NOT NULL,
      restaurant_id TEXT,
      created_at INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS restaurants (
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

    CREATE TABLE IF NOT EXISTS foods (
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

    CREATE TABLE IF NOT EXISTS couriers (
      courier_id TEXT PRIMARY KEY,
      nama TEXT NOT NULL,
      nomor_telepon TEXT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS orders (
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

    CREATE TABLE IF NOT EXISTS order_details (
      detail_id TEXT PRIMARY KEY,
      order_id TEXT NOT NULL,
      food_id TEXT NOT NULL,
      nama_makanan TEXT NOT NULL,
      jumlah INTEGER NOT NULL,
      harga INTEGER NOT NULL,
      FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE
    );

    CREATE TABLE IF NOT EXISTS delivery_locations (
      delivery_id TEXT PRIMARY KEY,
      order_id TEXT NOT NULL,
      latitude REAL NOT NULL,
      longitude REAL NOT NULL,
      timestamp INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS activity_logs (
      log_id TEXT PRIMARY KEY,
      actor TEXT NOT NULL,
      action_type TEXT NOT NULL,
      message TEXT NOT NULL,
      entity_id TEXT DEFAULT '',
      created_at INTEGER NOT NULL
    );
  `);

  seedInitialData(db);
  return db;
}

function seedInitialData(db) {
  const now = Date.now();

  // 1. Seed default Admin account
  const adminCount = db.prepare("SELECT COUNT(*) AS c FROM admins").get().c;
  if (adminCount === 0) {
    db.prepare(
      "INSERT INTO admins (admin_id, nama, email, password_hash, created_at) VALUES (?, ?, ?, ?, ?)"
    ).run("adm_01", "Admin KantinKita UNLA", "admin@unla.ac.id", sha256("admin123456"), now);
  }

  // 2. Seed Users (identik dengan SeedData.kt di Android)
  const userCount = db.prepare("SELECT COUNT(*) AS c FROM users").get().c;
  if (userCount === 0) {
    const insUser = db.prepare(
      "INSERT INTO users (user_id, nama, email, no_telepon, password_hash, role, restaurant_id, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
    );
    insUser.run("usr_adrian", "Adrian Akbar Firdaus", "adrian@unla.ac.id", "0812-2345-6789", sha256("12345678"), "pelanggan", null, now);
    insUser.run("usr_resto", "Admin Warung Geprek Mas Budi", "resto@unla.ac.id", "0813-2200-1100", sha256("12345678"), "restoran", "res_01", now);
    insUser.run("usr_kurir", "Kang Rudi (Kurir Kampus)", "kurir@unla.ac.id", "0813-8899-1122", sha256("12345678"), "kurir", null, now);
  }

  // 3. Seed Couriers
  const courierCount = db.prepare("SELECT COUNT(*) AS c FROM couriers").get().c;
  if (courierCount === 0) {
    const insCur = db.prepare("INSERT INTO couriers (courier_id, nama, nomor_telepon) VALUES (?, ?, ?)");
    insCur.run("cur_01", "Kang Rudi", "0813-8899-1122");
    insCur.run("cur_02", "Kang Dedi", "0857-2100-4455");
  }

  // 4. Seed 10 Restoran UNLA (identik dengan SeedData.kt)
  const restCount = db.prepare("SELECT COUNT(*) AS c FROM restaurants").get().c;
  if (restCount === 0) {
    const insRest = db.prepare(`
      INSERT INTO restaurants (
        restaurant_id, owner_user_id, owner_nama, nama, alamat, kategori, spesialisasi,
        latitude, longitude, foto, rating, jam_buka, harga_mulai,
        approval_status, is_blocked, block_reason, updated_at
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `);
    const rests = [
      ["res_01", "usr_resto", "Mas Budi (Seller Demo)", "Warung Geprek Mas Budi", "Jl. Karapitan No. 120, Cikawao, Bandung", "Makanan berat", "Ayam Geprek · Sambal Bawang", -6.92510, 107.61640, "res:food_geprek", 4.8, "09.00–21.30", 15000, "approved", 0, ""],
      ["res_02", "usr_s02", "Bu Dewi Ampera", "Warung Nasi Ampera Karapitan", "Jl. Karapitan No. 98, Lengkong, Bandung", "Makanan berat", "Nasi Timbel · Masakan Sunda", -6.92455, 107.61340, "res:food_nasgor", 4.9, "08.00–21.00", 18000, "approved", 0, ""],
      ["res_03", "usr_s03", "Teh Siska", "Es Teh & Thai Tea Kampus", "Jl. Karapitan No. 112, Dekat Gerbang UNLA", "Minuman", "Es Teh Melati · Thai Tea", -6.92680, 107.61590, "res:food_esteh", 4.7, "08.30–20.30", 5000, "approved", 0, ""],
      ["res_04", "usr_s04", "Pak Slamet", "Mie Ayam Bakso Pak Slamet", "Jl. Cikawao No. 48, Lengkong, Bandung", "Makanan berat", "Mie Ayam · Bakso Urat", -6.92220, 107.61560, "res:food_mie_bakso", 4.9, "09.00–21.00", 14000, "approved", 0, ""],
      ["res_05", "usr_s05", "Mang Asep", "Batagor & Siomay Burangrang", "Jl. Burangrang No. 41, Lengkong, Bandung", "Jajanan", "Batagor Kuah · Siomay Ikan", -6.92670, 107.61940, "res:food_jajanan", 4.8, "10.00–21.00", 15000, "approved", 0, ""],
      ["res_06", "usr_s06", "Teh Nita", "Seblak Sultan Lengkong", "Jl. Lengkong Kecil No. 18, Bandung", "Jajanan", "Seblak Ceker · Baso Aci", -6.92340, 107.61040, "res:food_mie_bakso", 4.6, "11.00–22.00", 12000, "approved", 0, ""],
      ["res_07", "usr_s07", "Bang Jali", "Nasi Goreng Bang Jali", "Jl. Lengkong Besar No. 72, Bandung", "Makanan berat", "Nasi Goreng · Kwetiau", -6.92780, 107.60850, "res:food_nasgor", 4.7, "16.00–23.30", 16000, "approved", 0, ""],
      ["res_08", "usr_s08", "Kang Fajar", "Kopi Sudut Kampus", "Jl. Lodaya No. 65, Turangga, Bandung", "Minuman", "Es Kopi Susu · Matcha Latte", -6.93220, 107.62160, "res:food_kopi", 4.8, "08.00–22.00", 15000, "approved", 0, ""],
      ["res_09", "usr_s09", "Mak Syukur", "Sate Padang Mak Syukur", "Jl. Asia Afrika No. 88, Bandung", "Makanan berat", "Sate Daging · Ketupat Kuah", -6.92120, 107.60560, "res:food_geprek", 4.8, "15.00–22.30", 22000, "approved", 0, ""],
      ["res_10", "usr_s10", "Koh Hendra", "Martabak Manis Burangrang", "Jl. Burangrang No. 62, Bandung", "Jajanan", "Martabak Coklat Keju · Telor", -6.93100, 107.62580, "res:food_jajanan", 4.7, "15.30–23.00", 20000, "approved", 0, ""]
    ];
    for (const r of rests) {
      insRest.run(...r, now);
    }
  }

  // 5. Seed 26 Approved Foods + 1 Sample Pending Product Submission for immediate demo
  const foodCount = db.prepare("SELECT COUNT(*) AS c FROM foods").get().c;
  if (foodCount === 0) {
    const insFood = db.prepare(`
      INSERT INTO foods (
        food_id, restaurant_id, nama_makanan, harga, foto, deskripsi, kategori_menu,
        approval_status, rejection_reason, submitted_at
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `);
    const foods = [
      ["fd_01", "res_01", "Paket Ayam Geprek Ori", 15000, "res:food_geprek", "Sambal bawang pedas, lalapan segar & nasi hangat", "Makanan", "approved", ""],
      ["fd_02", "res_01", "Ayam Geprek Keju Lumer", 19000, "res:food_geprek", "Topping mozarella leleh, sambal bawang & nasi", "Makanan", "approved", ""],
      ["fd_03", "res_01", "Es Teh Manis Kampus", 5000, "res:food_esteh", "Teh melati segar dingin ukuran jumbo", "Minuman", "approved", ""],
      ["fd_04", "res_01", "Es Kopi Susu Gula Aren", 14000, "res:food_kopi", "Espresso robusta, susu segar & gula aren murni", "Minuman", "approved", ""],
      ["fd_05", "res_02", "Nasi Timbel Ayam Bakar", 22000, "res:food_geprek", "Nasi timbel wangi, ayam bakar madu, tahu, tempe & sambal", "Makanan", "approved", ""],
      ["fd_06", "res_02", "Soto Bandung Komplit", 18000, "res:food_mie_bakso", "Kuah bening daging sapi empuk, lobak & kacang kedelai", "Makanan", "approved", ""],
      ["fd_07", "res_02", "Es Jeruk Peras Segar", 8000, "res:food_esteh", "Perasan jeruk manis asli dengan es batu", "Minuman", "approved", ""],
      ["fd_08", "res_03", "Es Teh Solo Jumbo", 5000, "res:food_esteh", "Teh khas Solo wangi sepat manis dingin", "Minuman", "approved", ""],
      ["fd_09", "res_03", "Thai Tea Original", 10000, "res:food_kopi", "Daun teh Thailand autentik dengan susu kental manis", "Minuman", "approved", ""],
      ["fd_10", "res_03", "Lemon Tea Segar", 8000, "res:food_esteh", "Teh dingin dengan potongan lemon segar", "Minuman", "approved", ""],
      ["fd_11", "res_04", "Mie Ayam Bakso Urat", 18000, "res:food_mie_bakso", "Mie kenyal topping ayam kecap & 2 bakso urat besar", "Makanan", "approved", ""],
      ["fd_12", "res_04", "Mie Ayam Pangsit Goreng", 14000, "res:food_mie_bakso", "Mie ayam gurih dengan pangsit goreng renyah", "Makanan", "approved", ""],
      ["fd_13", "res_04", "Bakso Komplit Kuah Kaldu", 17000, "res:food_mie_bakso", "Bakso urat, bakso halus, tahu bakso & bihun", "Makanan", "approved", ""],
      ["fd_14", "res_05", "Batagor Kering Bumbu Kacang", 16000, "res:food_jajanan", "Batagor ikan tenggiri renyah siram bumbu kacang & jeruk limau", "Jajanan", "approved", ""],
      ["fd_15", "res_05", "Siomay Bandung Komplit", 15000, "res:food_jajanan", "Siomay ikan, tahu, kentang, kol & telur rebus", "Jajanan", "approved", ""],
      ["fd_16", "res_06", "Seblak Ceker Komplit", 15000, "res:food_mie_bakso", "Kerupuk, ceker empuk, sosis, bakso & kuah kencur pedas", "Jajanan", "approved", ""],
      ["fd_17", "res_06", "Baso Aci Tulang Rangu", 12000, "res:food_mie_bakso", "Baso aci kenyal, cuanki lidah, pilus cikur & jeruk limau", "Jajanan", "approved", ""],
      ["fd_18", "res_07", "Nasi Goreng Kampung Spesial", 16000, "res:food_nasgor", "Nasi goreng bumbu terasi, telur ceplok, ayam suwir & acar", "Makanan", "approved", ""],
      ["fd_19", "res_07", "Kwetiau Goreng Seafood", 19000, "res:food_nasgor", "Kwetiau lembut dengan udang, bakso ikan & sawi hijau", "Makanan", "approved", ""],
      ["fd_20", "res_07", "Teh Tarik Dingin", 9000, "res:food_kopi", "Teh tarik creamy manis pas teman makan malam", "Minuman", "approved", ""],
      ["fd_21", "res_08", "Es Kopi Susu Kampus", 16000, "res:food_kopi", "Signature espresso house blend, susu creamy & gula aren", "Minuman", "approved", ""],
      ["fd_22", "res_08", "Matcha Latte Iced", 18000, "res:food_esteh", "Matcha Uji Jepang dengan susu segar", "Minuman", "approved", ""],
      ["fd_23", "res_09", "Sate Padang Daging (10 Tusuk)", 25000, "res:food_geprek", "Sate daging sapi kuah rempah kental khas Padang & ketupat", "Makanan", "approved", ""],
      ["fd_24", "res_09", "Sate Lidah & Daging Campur", 22000, "res:food_geprek", "Campuran lidah & daging sapi dengan bawang goreng", "Makanan", "approved", ""],
      ["fd_25", "res_10", "Martabak Coklat Keju Susu", 22000, "res:food_jajanan", "Adonan lembut mentega wangi, meses coklat & keju parut", "Jajanan", "approved", ""],
      ["fd_26", "res_10", "Martabak Telor Bebek Spesial", 26000, "res:food_jajanan", "Kulit renyah isi daging cincang, daun bawang & acar", "Jajanan", "approved", ""],
      // Contoh pengajuan produk baru dari seller agar langsung terlihat di antrean Web Admin
      ["fd_27", "res_01", "Paket Geprek Sambal Matah Bali", 21000, "res:food_geprek", "Ayam geprek renyah dengan topping sambal matah segar & nasi pulen", "Makanan", "pending", ""]
    ];
    for (const f of foods) {
      insFood.run(...f, now);
    }
  }

  // 6. Initial Activity Log
  const logCount = db.prepare("SELECT COUNT(*) AS c FROM activity_logs").get().c;
  if (logCount === 0) {
    db.prepare(
      "INSERT INTO activity_logs (log_id, actor, action_type, message, entity_id, created_at) VALUES (?, ?, ?, ?, ?, ?)"
    ).run(
      "log_init",
      "Warung Geprek Mas Budi",
      "food_submitted",
      "Mengajukan produk baru: Paket Geprek Sambal Matah Bali (Rp 21.000) menunggu persetujuan Admin.",
      "fd_27",
      now
    );
  }
}

function logActivity(db, actor, actionType, message, entityId = "") {
  const id = `log_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`;
  db.prepare(
    "INSERT INTO activity_logs (log_id, actor, action_type, message, entity_id, created_at) VALUES (?, ?, ?, ?, ?, ?)"
  ).run(id, actor, actionType, message, entityId, Date.now());
}

function getFullSnapshot(db) {
  const restaurants = db.prepare("SELECT * FROM restaurants ORDER BY updated_at DESC, restaurant_id ASC").all().map((r) => ({
    restaurantId: r.restaurant_id,
    ownerUserId: r.owner_user_id || "",
    ownerNama: r.owner_nama || "",
    nama: r.nama,
    alamat: r.alamat,
    kategori: r.kategori,
    spesialisasi: r.spesialisasi || "",
    latitude: Number(r.latitude),
    longitude: Number(r.longitude),
    foto: r.foto || "res:food_geprek",
    rating: Number(r.rating),
    jamBuka: r.jam_buka || "08.00–21.00",
    hargaMulai: Number(r.harga_mulai),
    approvalStatus: r.approval_status || "approved",
    isBlocked: Boolean(r.is_blocked),
    blockReason: r.block_reason || "",
    updatedAt: Number(r.updated_at || 0)
  }));

  const foods = db.prepare("SELECT * FROM foods ORDER BY submitted_at DESC, food_id ASC").all().map((f) => ({
    foodId: f.food_id,
    restaurantId: f.restaurant_id,
    namaMakanan: f.nama_makanan,
    harga: Number(f.harga),
    foto: f.foto || "res:food_geprek",
    deskripsi: f.deskripsi || "",
    kategoriMenu: f.kategori_menu || "Makanan",
    approvalStatus: f.approval_status || "approved",
    rejectionReason: f.rejection_reason || "",
    submittedAt: Number(f.submitted_at || 0)
  }));

  const couriers = db.prepare("SELECT * FROM couriers ORDER BY courier_id ASC").all().map((c) => ({
    courierId: c.courier_id,
    nama: c.nama,
    nomorTelepon: c.nomor_telepon
  }));

  const orders = db.prepare("SELECT * FROM orders ORDER BY tanggal DESC").all().map((o) => ({
    orderId: o.order_id,
    userId: o.user_id,
    userName: o.user_name,
    restaurantId: o.restaurant_id,
    restaurantNama: o.restaurant_nama,
    courierId: o.courier_id,
    courierNama: o.courier_nama,
    courierTelepon: o.courier_telepon,
    tanggal: Number(o.tanggal),
    subtotal: Number(o.subtotal),
    ongkir: Number(o.ongkir),
    total: Number(o.total),
    metodePembayaran: o.metode_pembayaran,
    status: o.status,
    alamatLabel: o.alamat_label,
    alamatLat: Number(o.alamat_lat),
    alamatLng: Number(o.alamat_lng),
    isPendingSync: false
  }));

  const orderDetails = db.prepare("SELECT * FROM order_details").all().map((d) => ({
    detailId: d.detail_id,
    orderId: d.order_id,
    foodId: d.food_id,
    namaMakanan: d.nama_makanan,
    jumlah: Number(d.jumlah),
    harga: Number(d.harga)
  }));

  const deliveryLocations = db.prepare("SELECT * FROM delivery_locations ORDER BY timestamp ASC").all().map((dl) => ({
    deliveryId: dl.delivery_id,
    orderId: dl.order_id,
    latitude: Number(dl.latitude),
    longitude: Number(dl.longitude),
    timestamp: Number(dl.timestamp)
  }));

  const users = db.prepare("SELECT user_id, nama, email, no_telepon, role, restaurant_id FROM users").all().map((u) => ({
    userId: u.user_id,
    nama: u.nama,
    email: u.email,
    noTelepon: u.no_telepon,
    role: u.role,
    restaurantId: u.restaurant_id || null
  }));

  const activityLogs = db.prepare("SELECT * FROM activity_logs ORDER BY created_at DESC LIMIT 40").all().map((l) => ({
    logId: l.log_id,
    actor: l.actor,
    actionType: l.action_type,
    message: l.message,
    entityId: l.entity_id,
    createdAt: Number(l.created_at)
  }));

  return {
    restaurants,
    foods,
    couriers,
    orders,
    orderDetails,
    deliveryLocations,
    users,
    activityLogs,
    timestamp: Date.now()
  };
}

module.exports = {
  DB_PATH,
  sha256,
  initDb,
  logActivity,
  getFullSnapshot
};
