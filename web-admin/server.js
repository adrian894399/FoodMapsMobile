const http = require("node:http");
const fs = require("node:fs");
const path = require("node:path");
const os = require("node:os");
const crypto = require("node:crypto");
const { initDb, sha256, logActivity, getFullSnapshot } = require("./db");

const PORT = Number(process.env.PORT || 8080);
const PUBLIC_DIR = path.join(__dirname, "public");
const db = initDb();

// Active admin tokens (in-memory session)
const adminSessions = new Map();
// Active SSE real-time clients (both Web Admin & Mobile Android!)
const sseClients = new Set();

const MIME_TYPES = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".png": "image/png",
  ".jpg": "image/jpeg",
  ".jpeg": "image/jpeg",
  ".svg": "image/svg+xml",
  ".ico": "image/x-icon"
};

function getLanIps() {
  const nets = os.networkInterfaces();
  const ips = [];
  for (const name of Object.keys(nets)) {
    if (/loopback|vethernet|wsl|docker|virtual/i.test(name)) continue;
    for (const net of nets[name] || []) {
      if (net.family === "IPv4" && !net.internal && !net.address.startsWith("169.")) {
        ips.push(net.address);
      }
    }
  }
  return ips.length ? ips : ["127.0.0.1"];
}

function sendJson(res, statusCode, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(statusCode, {
    "Content-Type": "application/json; charset=utf-8",
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, POST, PUT, DELETE, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization",
    "Cache-Control": "no-store"
  });
  res.end(body);
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    let raw = "";
    req.on("data", (chunk) => {
      raw += chunk;
      if (raw.length > 2 * 1024 * 1024) {
        reject(new Error("Payload terlalu besar"));
      }
    });
    req.on("end", () => {
      if (!raw.trim()) return resolve({});
      try {
        resolve(JSON.parse(raw));
      } catch {
        reject(new Error("Format JSON tidak valid"));
      }
    });
    req.on("error", reject);
  });
}

function requireAdmin(req, res) {
  const auth = req.headers.authorization || "";
  const token = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
  if (!token || !adminSessions.has(token)) {
    sendJson(res, 401, { ok: false, error: "Sesi Admin tidak valid. Silakan login kembali." });
    return null;
  }
  return adminSessions.get(token);
}

function broadcastRealtime(eventType, message, entityId = "") {
  const snapshot = getFullSnapshot(db);
  const payload = JSON.stringify({
    type: eventType,
    message,
    entityId,
    timestamp: Date.now(),
    snapshot
  });
  const frame = `event: sync\ndata: ${payload}\n\n`;
  for (const client of sseClients) {
    try {
      client.res.write(frame);
    } catch {
      sseClients.delete(client);
    }
  }
}

// Keepalive SSE heartbeat every 20s
setInterval(() => {
  for (const client of sseClients) {
    try {
      client.res.write(`: ping ${Date.now()}\n\n`);
    } catch {
      sseClients.delete(client);
    }
  }
}, 20000);

function serveStatic(req, res, pathname) {
  let rel = pathname === "/" ? "/index.html" : pathname;
  rel = path.normalize(rel).replace(/^(\.\.[/\\])+/, "");
  const fullPath = path.join(PUBLIC_DIR, rel);
  if (!fullPath.startsWith(PUBLIC_DIR) || !fs.existsSync(fullPath) || fs.statSync(fullPath).isDirectory()) {
    const indexHtml = path.join(PUBLIC_DIR, "index.html");
    if (fs.existsSync(indexHtml)) {
      res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
      fs.createReadStream(indexHtml).pipe(res);
      return;
    }
    res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" });
    res.end("Not found");
    return;
  }
  const ext = path.extname(fullPath).toLowerCase();
  res.writeHead(200, {
    "Content-Type": MIME_TYPES[ext] || "application/octet-stream",
    "Cache-Control": ext === ".jpg" || ext === ".png" ? "public, max-age=3600" : "no-cache"
  });
  fs.createReadStream(fullPath).pipe(res);
}

const server = http.createServer(async (req, res) => {
  if (req.method === "OPTIONS") {
    res.writeHead(204, {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, PUT, DELETE, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type, Authorization"
    });
    res.end();
    return;
  }

  const parsed = new URL(req.url, `http://${req.headers.host || "localhost"}`);
  const pathname = parsed.pathname;

  try {
    // =========================================================================
    // HEALTH & REAL-TIME SSE STREAM (Web Admin + Mobile Android)
    // =========================================================================
    if (req.method === "GET" && pathname === "/api/health") {
      const ips = getLanIps();
      return sendJson(res, 200, {
        ok: true,
        service: "KantinKita FoodMapGIS Real-Time Server",
        port: PORT,
        lanIp: ips[0],
        lanIps: ips,
        connectedClients: sseClients.size,
        timestamp: Date.now()
      });
    }

    if (req.method === "GET" && pathname === "/api/events") {
      const clientType = parsed.searchParams.get("client") || "unknown";
      res.writeHead(200, {
        "Content-Type": "text/event-stream; charset=utf-8",
        "Cache-Control": "no-cache, no-transform",
        "Connection": "keep-alive",
        "Access-Control-Allow-Origin": "*",
        "X-Accel-Buffering": "no"
      });
      const clientObj = { res, clientType, connectedAt: Date.now() };
      sseClients.add(clientObj);

      // Immediately push initial snapshot on connect
      const initial = JSON.stringify({
        type: "connected",
        message: "Terhubung real-time ke server KantinKita GIS",
        connectedClients: sseClients.size,
        snapshot: getFullSnapshot(db)
      });
      res.write(`event: sync\ndata: ${initial}\n\n`);

      req.on("close", () => {
        sseClients.delete(clientObj);
      });
      return;
    }

    if (req.method === "GET" && pathname === "/api/snapshot") {
      const ips = getLanIps();
      return sendJson(res, 200, {
        ok: true,
        serverInfo: {
          lanIp: ips[0],
          lanIps: ips,
          port: PORT,
          connectedClients: sseClients.size
        },
        snapshot: getFullSnapshot(db)
      });
    }

    // =========================================================================
    // ADMIN AUTHENTICATION
    // =========================================================================
    if (req.method === "POST" && pathname === "/api/admin/login") {
      const { email, password } = await readJsonBody(req);
      const cleanEmail = String(email || "").trim().toLowerCase();
      const admin = db.prepare("SELECT * FROM admins WHERE lower(email) = ?").get(cleanEmail);
      if (!admin || admin.password_hash !== sha256(password || "")) {
        return sendJson(res, 401, { ok: false, error: "Email atau kata sandi Admin salah." });
      }
      const token = crypto.randomBytes(24).toString("hex");
      const session = { adminId: admin.admin_id, nama: admin.nama, email: admin.email };
      adminSessions.set(token, session);
      return sendJson(res, 200, { ok: true, token, admin: session });
    }

    if (req.method === "POST" && pathname === "/api/admin/logout") {
      const auth = req.headers.authorization || "";
      const token = auth.startsWith("Bearer ") ? auth.slice(7).trim() : "";
      if (token) adminSessions.delete(token);
      return sendJson(res, 200, { ok: true });
    }

    if (req.method === "GET" && pathname === "/api/admin/me") {
      const admin = requireAdmin(req, res);
      if (!admin) return;
      return sendJson(res, 200, { ok: true, admin });
    }

    // =========================================================================
    // MOBILE AUTH (Users: Pelanggan / Restoran / Kurir)
    // =========================================================================
    if (req.method === "POST" && pathname === "/api/auth/login") {
      const { email, password } = await readJsonBody(req);
      const cleanEmail = String(email || "").trim().toLowerCase();
      const u = db.prepare("SELECT * FROM users WHERE lower(email) = ?").get(cleanEmail);
      if (!u) return sendJson(res, 404, { ok: false, error: "Akun tidak ditemukan." });
      if (u.password_hash !== sha256(password || "")) {
        return sendJson(res, 401, { ok: false, error: "Kata sandi salah." });
      }
      return sendJson(res, 200, {
        ok: true,
        user: {
          userId: u.user_id,
          nama: u.nama,
          email: u.email,
          noTelepon: u.no_telepon,
          passwordHash: u.password_hash,
          role: u.role,
          restaurantId: u.restaurant_id || null
        }
      });
    }

    if (req.method === "POST" && pathname === "/api/auth/register") {
      const body = await readJsonBody(req);
      const nama = String(body.nama || "").trim();
      const email = String(body.email || "").trim().toLowerCase();
      const noTelepon = String(body.noTelepon || "").trim();
      const password = String(body.password || "");
      const role = String(body.role || "pelanggan").toLowerCase();

      if (nama.length < 2 || !email.includes("@") || password.length < 6) {
        return sendJson(res, 400, { ok: false, error: "Data pendaftaran tidak lengkap." });
      }
      const existing = db.prepare("SELECT user_id FROM users WHERE lower(email) = ?").get(email);
      if (existing) {
        return sendJson(res, 409, { ok: false, error: "Email sudah terdaftar." });
      }

      const uid = `usr_${crypto.randomBytes(4).toString("hex")}`;
      const pwdHash = sha256(password);
      let restId = null;

      if (role === "restoran" && body.shopNama) {
        restId = `res_${Date.now().toString().slice(-6)}`;
        const lat = Number(body.latitude ?? -6.9255);
        const lng = Number(body.longitude ?? 107.6148);
        db.prepare(`
          INSERT INTO restaurants (
            restaurant_id, owner_user_id, owner_nama, nama, alamat, kategori, spesialisasi,
            latitude, longitude, foto, rating, jam_buka, harga_mulai,
            approval_status, is_blocked, block_reason, updated_at
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'pending', 0, '', ?)
        `).run(
          restId,
          uid,
          nama,
          String(body.shopNama).trim(),
          String(body.shopAlamat || "Sekitar Kampus UNLA, Bandung").trim(),
          String(body.shopKategori || "Makanan berat"),
          String(body.shopSpesialisasi || "Menu Kampus"),
          lat,
          lng,
          String(body.shopFoto || "res:food_geprek"),
          4.8,
          String(body.shopJamBuka || "09.00–21.00"),
          15000,
          Date.now()
        );
        logActivity(db, nama, "seller_submitted", `Seller baru mengajukan toko: ${body.shopNama} (menunggu persetujuan Admin).`, restId);
      }

      db.prepare(
        "INSERT INTO users (user_id, nama, email, no_telepon, password_hash, role, restaurant_id, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
      ).run(uid, nama, email, noTelepon, pwdHash, role, restId, Date.now());

      if (restId) {
        broadcastRealtime("seller_submitted", `Pengajuan toko baru dari ${nama}: ${body.shopNama}`, restId);
      }

      return sendJson(res, 201, {
        ok: true,
        user: { userId: uid, nama, email, noTelepon, passwordHash: pwdHash, role, restaurantId: restId }
      });
    }

    // =========================================================================
    // SELLER ENDPOINTS (Mobile Seller → Real-Time to Web Admin)
    // =========================================================================
    if (req.method === "POST" && pathname === "/api/seller/foods") {
      const body = await readJsonBody(req);
      const restaurantId = String(body.restaurantId || "").trim();
      const namaMakanan = String(body.namaMakanan || "").trim();
      const harga = Number(body.harga || 0);
      const kategoriMenu = String(body.kategoriMenu || "Makanan").trim();
      const deskripsi = String(body.deskripsi || "").trim();
      const foto = String(body.foto || "res:food_geprek").trim();

      if (!restaurantId || namaMakanan.length < 2 || harga < 1000) {
        return sendJson(res, 400, { ok: false, error: "Nama produk & harga minimal Rp 1.000 wajib diisi." });
      }
      const rest = db.prepare("SELECT * FROM restaurants WHERE restaurant_id = ?").get(restaurantId);
      if (!rest) {
        return sendJson(res, 404, { ok: false, error: "Restoran tidak ditemukan." });
      }
      if (rest.is_blocked) {
        return sendJson(res, 403, {
          ok: false,
          error: `Toko "${rest.nama}" sedang diblokir Admin (${rest.block_reason || "Pelanggaran kebijakan"}). Tidak bisa mengajukan produk baru.`
        });
      }

      const foodId = `fd_${Date.now().toString().slice(-6)}_${Math.random().toString(36).slice(2, 4)}`;
      const now = Date.now();
      db.prepare(`
        INSERT INTO foods (
          food_id, restaurant_id, nama_makanan, harga, foto, deskripsi, kategori_menu,
          approval_status, rejection_reason, submitted_at
        ) VALUES (?, ?, ?, ?, ?, ?, ?, 'pending', '', ?)
      `).run(foodId, restaurantId, namaMakanan, harga, foto, deskripsi, kategoriMenu, now);

      const msg = `${rest.nama} mengajukan produk baru: ${namaMakanan} (Rp ${harga.toLocaleString("id-ID")}).`;
      logActivity(db, rest.nama, "food_submitted", msg, foodId);
      broadcastRealtime("food_submitted", msg, foodId);

      return sendJson(res, 201, {
        ok: true,
        food: {
          foodId,
          restaurantId,
          namaMakanan,
          harga,
          foto,
          deskripsi,
          kategoriMenu,
          approvalStatus: "pending",
          rejectionReason: "",
          submittedAt: now
        }
      });
    }

    if (req.method === "POST" && pathname === "/api/seller/restaurants") {
      const body = await readJsonBody(req);
      const nama = String(body.nama || "").trim();
      const alamat = String(body.alamat || "").trim();
      const kategori = String(body.kategori || "Makanan berat").trim();
      const spesialisasi = String(body.spesialisasi || "").trim();
      const ownerUserId = String(body.ownerUserId || "usr_resto");
      const ownerNama = String(body.ownerNama || "Seller KantinKita").trim();
      const latitude = Number(body.latitude);
      const longitude = Number(body.longitude);
      const foto = String(body.foto || "res:food_geprek");
      const jamBuka = String(body.jamBuka || "09.00–21.00");

      if (nama.length < 3 || alamat.length < 4 || Number.isNaN(latitude) || Number.isNaN(longitude)) {
        return sendJson(res, 400, { ok: false, error: "Nama toko, alamat, dan koordinat titik jualan wajib valid." });
      }

      const restaurantId = `res_${Date.now().toString().slice(-6)}`;
      const now = Date.now();
      db.prepare(`
        INSERT INTO restaurants (
          restaurant_id, owner_user_id, owner_nama, nama, alamat, kategori, spesialisasi,
          latitude, longitude, foto, rating, jam_buka, harga_mulai,
          approval_status, is_blocked, block_reason, updated_at
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 4.8, ?, 15000, 'pending', 0, '', ?)
      `).run(restaurantId, ownerUserId, ownerNama, nama, alamat, kategori, spesialisasi, latitude, longitude, foto, jamBuka, now);

      const msg = `${ownerNama} mengajukan titik jualan baru: ${nama} (${latitude.toFixed(5)}, ${longitude.toFixed(5)}).`;
      logActivity(db, ownerNama, "seller_submitted", msg, restaurantId);
      broadcastRealtime("seller_submitted", msg, restaurantId);

      return sendJson(res, 201, { ok: true, restaurantId });
    }

    // Update Seller GPS / Map Location (real-time pin move on Web Admin map!)
    const locMatch = pathname.match(/^\/api\/seller\/restaurants\/([^/]+)\/location$/);
    if (req.method === "PUT" && locMatch) {
      const restId = decodeURIComponent(locMatch[1]);
      const body = await readJsonBody(req);
      const lat = Number(body.latitude);
      const lng = Number(body.longitude);
      const alamat = body.alamat ? String(body.alamat).trim() : null;

      if (Number.isNaN(lat) || Number.isNaN(lng)) {
        return sendJson(res, 400, { ok: false, error: "Koordinat latitude/longitude tidak valid." });
      }
      const rest = db.prepare("SELECT * FROM restaurants WHERE restaurant_id = ?").get(restId);
      if (!rest) return sendJson(res, 404, { ok: false, error: "Restoran tidak ditemukan." });

      const newAlamat = alamat && alamat.length > 2 ? alamat : rest.alamat;
      db.prepare(
        "UPDATE restaurants SET latitude = ?, longitude = ?, alamat = ?, updated_at = ? WHERE restaurant_id = ?"
      ).run(lat, lng, newAlamat, Date.now(), restId);

      const msg = `${rest.nama} memperbarui titik jualan ke (${lat.toFixed(5)}, ${lng.toFixed(5)}).`;
      logActivity(db, rest.nama, "seller_location_updated", msg, restId);
      broadcastRealtime("seller_location_updated", msg, restId);

      return sendJson(res, 200, { ok: true, restaurantId: restId, latitude: lat, longitude: lng, alamat: newAlamat });
    }

    // =========================================================================
    // ADMIN APPROVAL & BLOCKING ENDPOINTS (Web Admin → Real-Time to Mobile)
    // =========================================================================
    const foodApproveMatch = pathname.match(/^\/api\/admin\/foods\/([^/]+)\/approve$/);
    if (req.method === "POST" && foodApproveMatch) {
      const admin = requireAdmin(req, res);
      if (!admin) return;
      const foodId = decodeURIComponent(foodApproveMatch[1]);
      const food = db.prepare("SELECT * FROM foods WHERE food_id = ?").get(foodId);
      if (!food) return sendJson(res, 404, { ok: false, error: "Produk tidak ditemukan." });
      const rest = db.prepare("SELECT * FROM restaurants WHERE restaurant_id = ?").get(food.restaurant_id);

      db.prepare("UPDATE foods SET approval_status = 'approved', rejection_reason = '' WHERE food_id = ?").run(foodId);
      // Automatically ensure parent seller is also approved if pending (optional convenience)
      if (rest && rest.approval_status === "pending" && !rest.is_blocked) {
        db.prepare("UPDATE restaurants SET approval_status = 'approved', updated_at = ? WHERE restaurant_id = ?").run(Date.now(), rest.restaurant_id);
      }

      const msg = `Admin menyetujui produk "${food.nama_makanan}" dari ${rest ? rest.nama : food.restaurant_id}.`;
      logActivity(db, admin.nama, "food_approved", msg, foodId);
      broadcastRealtime("food_approved", msg, foodId);
      return sendJson(res, 200, { ok: true, foodId, approvalStatus: "approved" });
    }

    const foodRejectMatch = pathname.match(/^\/api\/admin\/foods\/([^/]+)\/reject$/);
    if (req.method === "POST" && foodRejectMatch) {
      const admin = requireAdmin(req, res);
      if (!admin) return;
      const foodId = decodeURIComponent(foodRejectMatch[1]);
      const body = await readJsonBody(req);
      const reason = String(body.reason || "Produk belum memenuhi ketentuan katalog.").trim();
      const food = db.prepare("SELECT * FROM foods WHERE food_id = ?").get(foodId);
      if (!food) return sendJson(res, 404, { ok: false, error: "Produk tidak ditemukan." });

      db.prepare("UPDATE foods SET approval_status = 'rejected', rejection_reason = ? WHERE food_id = ?").run(reason, foodId);
      const msg = `Admin menolak produk "${food.nama_makanan}" (${reason}).`;
      logActivity(db, admin.nama, "food_rejected", msg, foodId);
      broadcastRealtime("food_rejected", msg, foodId);
      return sendJson(res, 200, { ok: true, foodId, approvalStatus: "rejected", reason });
    }

    const sellerApproveMatch = pathname.match(/^\/api\/admin\/sellers\/([^/]+)\/approve$/);
    if (req.method === "POST" && sellerApproveMatch) {
      const admin = requireAdmin(req, res);
      if (!admin) return;
      const restId = decodeURIComponent(sellerApproveMatch[1]);
      const rest = db.prepare("SELECT * FROM restaurants WHERE restaurant_id = ?").get(restId);
      if (!rest) return sendJson(res, 404, { ok: false, error: "Seller tidak ditemukan." });

      db.prepare(
        "UPDATE restaurants SET approval_status = 'approved', is_blocked = 0, block_reason = '', updated_at = ? WHERE restaurant_id = ?"
      ).run(Date.now(), restId);

      const msg = `Admin menyetujui (Apply) seller "${rest.nama}". Toko kini aktif di aplikasi Mobile.`;
      logActivity(db, admin.nama, "seller_approved", msg, restId);
      broadcastRealtime("seller_approved", msg, restId);
      return sendJson(res, 200, { ok: true, restaurantId: restId, approvalStatus: "approved" });
    }

    const sellerBlockMatch = pathname.match(/^\/api\/admin\/sellers\/([^/]+)\/block$/);
    if (req.method === "POST" && sellerBlockMatch) {
      const admin = requireAdmin(req, res);
      if (!admin) return;
      const restId = decodeURIComponent(sellerBlockMatch[1]);
      const body = await readJsonBody(req);
      const reason = String(body.reason || "Pelanggaran ketentuan / laporan bermasalah.").trim();
      const rest = db.prepare("SELECT * FROM restaurants WHERE restaurant_id = ?").get(restId);
      if (!rest) return sendJson(res, 404, { ok: false, error: "Seller tidak ditemukan." });

      db.prepare(
        "UPDATE restaurants SET is_blocked = 1, block_reason = ?, updated_at = ? WHERE restaurant_id = ?"
      ).run(reason, Date.now(), restId);

      const msg = `Admin memblokir seller "${rest.nama}" (Alasan: ${reason}).`;
      logActivity(db, admin.nama, "seller_blocked", msg, restId);
      broadcastRealtime("seller_blocked", msg, restId);
      return sendJson(res, 200, { ok: true, restaurantId: restId, isBlocked: true, blockReason: reason });
    }

    const sellerUnblockMatch = pathname.match(/^\/api\/admin\/sellers\/([^/]+)\/unblock$/);
    if (req.method === "POST" && sellerUnblockMatch) {
      const admin = requireAdmin(req, res);
      if (!admin) return;
      const restId = decodeURIComponent(sellerUnblockMatch[1]);
      const rest = db.prepare("SELECT * FROM restaurants WHERE restaurant_id = ?").get(restId);
      if (!rest) return sendJson(res, 404, { ok: false, error: "Seller tidak ditemukan." });

      db.prepare(
        "UPDATE restaurants SET is_blocked = 0, block_reason = '', approval_status = 'approved', updated_at = ? WHERE restaurant_id = ?"
      ).run(Date.now(), restId);

      const msg = `Admin membuka blokir seller "${rest.nama}". Toko kembali tampil di Mobile.`;
      logActivity(db, admin.nama, "seller_unblocked", msg, restId);
      broadcastRealtime("seller_unblocked", msg, restId);
      return sendJson(res, 200, { ok: true, restaurantId: restId, isBlocked: false });
    }

    // =========================================================================
    // ORDERS & COURIER SYNC (Mobile ↔ Web Admin)
    // =========================================================================
    if (req.method === "POST" && pathname === "/api/orders") {
      const body = await readJsonBody(req);
      const order = body.order;
      const details = Array.isArray(body.details) ? body.details : [];
      if (!order || !order.orderId || !order.restaurantId) {
        return sendJson(res, 400, { ok: false, error: "Data pesanan tidak lengkap." });
      }
      const rest = db.prepare("SELECT * FROM restaurants WHERE restaurant_id = ?").get(order.restaurantId);
      if (rest && (rest.is_blocked || rest.approval_status !== "approved")) {
        return sendJson(res, 403, { ok: false, error: `Restoran "${rest.nama}" sedang diblokir atau belum aktif.` });
      }

      db.prepare(`
        INSERT OR REPLACE INTO orders (
          order_id, user_id, user_name, restaurant_id, restaurant_nama,
          courier_id, courier_nama, courier_telepon, tanggal,
          subtotal, ongkir, total, metode_pembayaran, status,
          alamat_label, alamat_lat, alamat_lng
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      `).run(
        order.orderId, order.userId, order.userName, order.restaurantId, order.restaurantNama,
        order.courierId, order.courierNama, order.courierTelepon, Number(order.tanggal || Date.now()),
        Number(order.subtotal || 0), Number(order.ongkir || 0), Number(order.total || 0),
        order.metodePembayaran || "Bayar di tempat (Tunai)", order.status || "menunggu",
        order.alamatLabel || "", Number(order.alamatLat || -6.9255), Number(order.alamatLng || 107.6148)
      );

      const insDet = db.prepare(`
        INSERT OR REPLACE INTO order_details (detail_id, order_id, food_id, nama_makanan, jumlah, harga)
        VALUES (?, ?, ?, ?, ?, ?)
      `);
      for (const d of details) {
        insDet.run(d.detailId, order.orderId, d.foodId, d.namaMakanan, Number(d.jumlah), Number(d.harga));
      }

      const msg = `Pesanan baru #${order.orderId} oleh ${order.userName} di ${order.restaurantNama} (Rp ${Number(order.total).toLocaleString("id-ID")}).`;
      logActivity(db, order.userName, "order_created", msg, order.orderId);
      broadcastRealtime("order_created", msg, order.orderId);
      return sendJson(res, 201, { ok: true, orderId: order.orderId });
    }

    const orderStatusMatch = pathname.match(/^\/api\/orders\/([^/]+)\/status$/);
    if (req.method === "PUT" && orderStatusMatch) {
      const orderId = decodeURIComponent(orderStatusMatch[1]);
      const { status } = await readJsonBody(req);
      db.prepare("UPDATE orders SET status = ? WHERE order_id = ?").run(String(status || "menunggu"), orderId);
      broadcastRealtime("order_status_updated", `Status pesanan #${orderId} berubah menjadi ${status}.`, orderId);
      return sendJson(res, 200, { ok: true, orderId, status });
    }

    const orderLocMatch = pathname.match(/^\/api\/orders\/([^/]+)\/location$/);
    if (req.method === "POST" && orderLocMatch) {
      const orderId = decodeURIComponent(orderLocMatch[1]);
      const body = await readJsonBody(req);
      const deliveryId = body.deliveryId || `dlv_${Date.now()}`;
      db.prepare(
        "INSERT OR REPLACE INTO delivery_locations (delivery_id, order_id, latitude, longitude, timestamp) VALUES (?, ?, ?, ?, ?)"
      ).run(deliveryId, orderId, Number(body.latitude), Number(body.longitude), Number(body.timestamp || Date.now()));
      broadcastRealtime("delivery_location_updated", `Posisi kurir #${orderId} diperbarui.`, orderId);
      return sendJson(res, 201, { ok: true, deliveryId });
    }

    // Static Web Admin Frontend
    return serveStatic(req, res, pathname);
  } catch (err) {
    console.error("[API ERROR]", err);
    return sendJson(res, 500, { ok: false, error: err.message || "Terjadi kesalahan pada server." });
  }
});

server.listen(PORT, "0.0.0.0", () => {
  const ips = getLanIps();
  console.log("=================================================================");
  console.log("  KantinKita FoodMapGIS — Real-Time Web Admin & Backend Server");
  console.log("=================================================================");
  console.log(`  Web Admin (Laptop)   : http://localhost:${PORT}`);
  console.log(`  LAN IP (HP via WiFi) : http://${ips[0]}:${PORT}`);
  console.log(`  USB Kabel (ADB)      : http://127.0.0.1:${PORT}  (adb reverse tcp:${PORT} tcp:${PORT})`);
  console.log(`  Emulator Android     : http://10.0.2.2:${PORT}`);
  console.log("-----------------------------------------------------------------");
  console.log("  Login Admin Default  : admin@unla.ac.id / admin123456");
  console.log("  Database SQLite      : foodmap_gis.db");
  console.log("=================================================================");
});
