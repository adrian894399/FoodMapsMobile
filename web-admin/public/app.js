const STATE = {
  token: localStorage.getItem("kk_admin_token") || "",
  admin: JSON.parse(localStorage.getItem("kk_admin_user") || "null"),
  snapshot: {
    restaurants: [],
    foods: [],
    orders: [],
    orderDetails: [],
    deliveryLocations: [],
    activityLogs: []
  },
  serverInfo: { lanIp: "192.168.1.13", port: 8080, connectedClients: 1 },
  activeTab: "dashboard",
  mapFilter: "all",
  mapSearch: "",
  productFilter: "pending",
  productSearch: "",
  sellerFilter: "all",
  sellerSearch: "",
  selectedSellerId: null
};

const CAMPUS_LAT = -6.9255;
const CAMPUS_LNG = 107.6148;

let eventSource = null;
let leafletMap = null;
let markersLayer = null;
let markerMap = new Map();
let modalCallback = null;

// ================= HELPERS =================
function formatRp(n) {
  return "Rp " + Number(n || 0).toLocaleString("id-ID");
}

function formatTime(ts) {
  if (!ts) return "-";
  return new Date(ts).toLocaleString("id-ID", {
    day: "2-digit",
    month: "short",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit"
  });
}

function photoUrl(foto) {
  if (!foto) return "/img/food_geprek.jpg";
  if (foto.startsWith("http")) return foto;
  const key = foto.replace(/^res:/, "");
  return `/img/${key}.jpg`;
}

function esc(str) {
  return String(str || "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

function sellerStatusInfo(r) {
  if (r.isBlocked) return { key: "blocked", label: "Diblokir", chip: "chip-red", pin: "pin-blocked" };
  if (r.approvalStatus === "pending") return { key: "pending", label: "Menunggu Apply", chip: "chip-amber", pin: "pin-pending" };
  if (r.approvalStatus === "rejected") return { key: "rejected", label: "Ditolak", chip: "chip-red", pin: "pin-blocked" };
  return { key: "approved", label: "Aktif", chip: "chip-green", pin: "pin-approved" };
}

function showToast(msg, variant = "green") {
  const stack = document.getElementById("toast-stack");
  const el = document.createElement("div");
  el.className = `toast ${variant === "amber" ? "toast-amber" : variant === "red" ? "toast-red" : ""}`;
  el.textContent = msg;
  stack.appendChild(el);
  setTimeout(() => {
    el.style.opacity = "0";
    setTimeout(() => el.remove(), 250);
  }, 4200);
}

async function apiFetch(url, options = {}) {
  const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
  if (STATE.token) headers["Authorization"] = `Bearer ${STATE.token}`;
  const res = await fetch(url, { ...options, headers });
  const data = await res.json().catch(() => ({}));
  if (res.status === 401 && url !== "/api/admin/login") {
    doLogout();
    throw new Error(data.error || "Sesi Admin berakhir.");
  }
  if (!res.ok) throw new Error(data.error || `HTTP ${res.status}`);
  return data;
}

// ================= AUTH =================
async function checkExistingSession() {
  if (!STATE.token) {
    showLogin();
    return;
  }
  try {
    const res = await apiFetch("/api/admin/me");
    STATE.admin = res.admin;
    showApp();
  } catch {
    showLogin();
  }
}

function showLogin() {
  document.getElementById("login-view").classList.remove("hidden");
  document.getElementById("app-view").classList.add("hidden");
  if (eventSource) {
    eventSource.close();
    eventSource = null;
  }
}

function showApp() {
  document.getElementById("login-view").classList.add("hidden");
  document.getElementById("app-view").classList.remove("hidden");
  if (STATE.admin) {
    document.getElementById("admin-name").textContent = STATE.admin.nama;
    document.getElementById("admin-email").textContent = STATE.admin.email;
  }
  loadSnapshot();
  connectRealtime();
}

function doLogout() {
  if (STATE.token) {
    fetch("/api/admin/logout", {
      method: "POST",
      headers: { Authorization: `Bearer ${STATE.token}` }
    }).catch(() => {});
  }
  STATE.token = "";
  STATE.admin = null;
  localStorage.removeItem("kk_admin_token");
  localStorage.removeItem("kk_admin_user");
  showLogin();
}

// ================= REAL-TIME SSE =================
function setSseUi(connected, detail) {
  const box = document.getElementById("sse-indicator");
  const txt = document.getElementById("sse-text");
  const meta = document.getElementById("sse-meta");
  box.classList.toggle("offline", !connected);
  txt.textContent = connected ? "Real-Time Aktif" : "Menghubungkan Ulang...";
  meta.textContent = detail;
}

function connectRealtime() {
  if (eventSource) eventSource.close();
  eventSource = new EventSource("/api/events?client=web_admin");

  eventSource.addEventListener("sync", (evt) => {
    try {
      const data = JSON.parse(evt.data);
      if (data.snapshot) {
        STATE.snapshot = data.snapshot;
        renderAll();
      }
      setSseUi(true, `Sinkron otomatis · ${new Date().toLocaleTimeString("id-ID")}`);

      if (data.type && data.type !== "connected") {
        const variant =
          data.type.includes("block") || data.type.includes("reject")
            ? "red"
            : data.type.includes("submitted")
            ? "amber"
            : "green";
        showToast(data.message || "Data diperbarui secara real-time", variant);
      }
    } catch (e) {
      console.error("SSE parse error:", e);
    }
  });

  eventSource.onerror = () => {
    setSseUi(false, "Mencoba sambung ke server...");
  };
}

async function loadSnapshot() {
  try {
    const res = await apiFetch("/api/snapshot");
    STATE.snapshot = res.snapshot;
    if (res.serverInfo) STATE.serverInfo = res.serverInfo;
    renderAll();
  } catch (e) {
    showToast("Gagal memuat data: " + e.message, "red");
  }
}

// ================= NAVIGATION =================
const TAB_META = {
  dashboard: ["Dashboard Pemantauan Real-Time", "Ringkasan seller, antrean persetujuan produk, dan aktivitas sistem"],
  map: ["Peta GIS Titik Jualan Seller", "Pantau sebaran lokasi seluruh seller sekitar Kampus UNLA secara real-time"],
  products: ["Pengajuan Produk Seller", "Setujui (Apply) atau tolak produk baru yang diajukan seller dari aplikasi Mobile"],
  sellers: ["Kelola & Blokir Seller", "Approve seller baru, blokir seller bermasalah, atau aktifkan kembali secara real-time"],
  orders: ["Pesanan Real-Time", "Daftar transaksi pesanan yang masuk dari aplikasi Mobile Android"]
};

window.switchTab = function switchTab(tab) {
  STATE.activeTab = tab;
  document.querySelectorAll(".nav-item").forEach((b) => b.classList.toggle("active", b.dataset.tab === tab));
  document.querySelectorAll(".tab-panel").forEach((p) => p.classList.toggle("active", p.id === `tab-${tab}`));
  const [title, sub] = TAB_META[tab] || TAB_META.dashboard;
  document.getElementById("page-title").textContent = title;
  document.getElementById("page-subtitle").textContent = sub;

  if (tab === "map") {
    initMapIfNeeded();
    setTimeout(() => {
      if (leafletMap) {
        leafletMap.invalidateSize();
        renderMapMarkers();
      }
    }, 120);
  }
};

// ================= RENDER ALL =================
function renderAll() {
  const rests = STATE.snapshot.restaurants || [];
  const foods = STATE.snapshot.foods || [];
  const orders = STATE.snapshot.orders || [];

  const activeSellers = rests.filter((r) => !r.isBlocked && r.approvalStatus === "approved");
  const pendingSellers = rests.filter((r) => !r.isBlocked && r.approvalStatus === "pending");
  const blockedSellers = rests.filter((r) => r.isBlocked);
  const pendingFoods = foods.filter((f) => f.approvalStatus === "pending");
  const activeFoods = foods.filter((f) => f.approvalStatus === "approved");

  // KPIs
  document.getElementById("kpi-active-sellers").textContent = activeSellers.length;
  document.getElementById("kpi-pending-total").textContent = pendingFoods.length + pendingSellers.length;
  document.getElementById("kpi-pending-detail").textContent = `${pendingFoods.length} produk · ${pendingSellers.length} seller baru`;
  document.getElementById("kpi-blocked-sellers").textContent = blockedSellers.length;
  document.getElementById("kpi-active-foods").textContent = activeFoods.length;
  document.getElementById("kpi-orders-detail").textContent = `${orders.length} pesanan tercatat`;

  // Sidebar Badges
  document.getElementById("badge-map").textContent = rests.length;
  document.getElementById("badge-orders").textContent = orders.length;

  const bProd = document.getElementById("badge-products");
  bProd.textContent = pendingFoods.length;
  bProd.classList.toggle("hidden", pendingFoods.length === 0);

  const bSel = document.getElementById("badge-sellers");
  const alertSellers = pendingSellers.length + blockedSellers.length;
  bSel.textContent = alertSellers;
  bSel.classList.toggle("hidden", alertSellers === 0);

  renderDashboard(pendingSellers, pendingFoods);
  renderProducts();
  renderSellers();
  renderOrders();
  if (leafletMap) renderMapMarkers();
  renderMapSidebar();
}

function renderDashboard(pendingSellers, pendingFoods) {
  const restMap = new Map(STATE.snapshot.restaurants.map((r) => [r.restaurantId, r]));
  const container = document.getElementById("dash-pending-list");

  const items = [];
  for (const s of pendingSellers) {
    items.push(`
      <div class="pending-row">
        <img class="thumb-sm" src="${photoUrl(s.foto)}" alt="${esc(s.nama)}" />
        <div class="pending-info">
          <div class="pending-title">🏪 Seller Baru: ${esc(s.nama)}</div>
          <div class="pending-sub">${esc(s.ownerNama || "Seller")} · ${esc(s.alamat)} (${s.latitude.toFixed(4)}, ${s.longitude.toFixed(4)})</div>
        </div>
        <div class="pending-actions">
          <button class="btn btn-primary btn-xs" onclick="approveSeller('${esc(s.restaurantId)}')">✓ Apply</button>
          <button class="btn btn-outline-danger btn-xs" onclick="openBlockSellerModal('${esc(s.restaurantId)}')">Blokir</button>
        </div>
      </div>
    `);
  }

  for (const f of pendingFoods) {
    const r = restMap.get(f.restaurantId);
    items.push(`
      <div class="pending-row">
        <img class="thumb-sm" src="${photoUrl(f.foto)}" alt="${esc(f.namaMakanan)}" />
        <div class="pending-info">
          <div class="pending-title">🍔 ${esc(f.namaMakanan)} · <span class="text-green">${formatRp(f.harga)}</span></div>
          <div class="pending-sub">${esc(r ? r.nama : f.restaurantId)} · ${esc(f.kategoriMenu)} · ${formatTime(f.submittedAt)}</div>
        </div>
        <div class="pending-actions">
          <button class="btn btn-primary btn-xs" onclick="approveFood('${esc(f.foodId)}')">✓ Setujui</button>
          <button class="btn btn-outline-danger btn-xs" onclick="openRejectFoodModal('${esc(f.foodId)}')">Tolak</button>
        </div>
      </div>
    `);
  }

  container.innerHTML = items.length
    ? items.join("")
    : `<div class="empty-box">Semua pengajuan produk &amp; seller sudah ditangani. Ajukan produk baru dari aplikasi HP Seller untuk menguji alur real-time!</div>`;

  // Activity Log
  const logEl = document.getElementById("dash-activity-log");
  const logs = (STATE.snapshot.activityLogs || []).slice(0, 12);
  logEl.innerHTML = logs.length
    ? logs
        .map((l) => {
          const cls =
            l.actionType.includes("block") || l.actionType.includes("reject")
              ? "act-danger"
              : l.actionType.includes("submitted")
              ? "act-warn"
              : "";
          return `
            <div class="activity-item ${cls}">
              <div class="activity-top">
                <strong>${esc(l.actor)}</strong>
                <span>${formatTime(l.createdAt)}</span>
              </div>
              <div class="activity-msg">${esc(l.message)}</div>
            </div>
          `;
        })
        .join("")
    : `<div class="empty-box">Belum ada aktivitas.</div>`;
}

// ================= GIS MAP (LEAFLET + OPENSTREETMAP) =================
function initMapIfNeeded() {
  if (leafletMap) return;
  leafletMap = L.map("gis-map", { zoomControl: true }).setView([CAMPUS_LAT, CAMPUS_LNG], 15);
  L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxZoom: 19,
    attribution: "&copy; OpenStreetMap contributors"
  }).addTo(leafletMap);
  markersLayer = L.layerGroup().addTo(leafletMap);
  renderMapMarkers();
}

function getFilteredMapSellers() {
  const q = STATE.mapSearch.trim().toLowerCase();
  return (STATE.snapshot.restaurants || []).filter((r) => {
    const info = sellerStatusInfo(r);
    const matchFilter = STATE.mapFilter === "all" || info.key === STATE.mapFilter;
    const matchSearch =
      !q ||
      r.nama.toLowerCase().includes(q) ||
      r.alamat.toLowerCase().includes(q) ||
      (r.ownerNama || "").toLowerCase().includes(q);
    return matchFilter && matchSearch;
  });
}

function renderMapSidebar() {
  const list = document.getElementById("map-seller-list");
  if (!list) return;
  const sellers = getFilteredMapSellers();
  const foods = STATE.snapshot.foods || [];

  list.innerHTML = sellers.length
    ? sellers
        .map((r) => {
          const st = sellerStatusInfo(r);
          const pendingCnt = foods.filter((f) => f.restaurantId === r.restaurantId && f.approvalStatus === "pending").length;
          const activeCnt = foods.filter((f) => f.restaurantId === r.restaurantId && f.approvalStatus === "approved").length;
          const isSel = STATE.selectedSellerId === r.restaurantId;
          return `
            <div class="map-seller-card ${isSel ? "selected" : ""} ${r.isBlocked ? "is-blocked" : st.key === "pending" ? "is-pending" : ""}"
                 onclick="focusSellerOnMap('${esc(r.restaurantId)}')">
              <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;margin-bottom:4px;">
                <strong style="font-size:13px;">${esc(r.nama)}</strong>
                <span class="chip ${st.chip}">${st.label}</span>
              </div>
              <div style="font-size:11.5px;color:#6b6b66;margin-bottom:4px;">${esc(r.alamat)}</div>
              <div style="display:flex;justify-content:space-between;align-items:center;font-size:11px;">
                <span class="coord-pill">${r.latitude.toFixed(5)}, ${r.longitude.toFixed(5)}</span>
                <span>${activeCnt} aktif${pendingCnt ? ` · <b style="color:#d97706">${pendingCnt} pending</b>` : ""}</span>
              </div>
            </div>
          `;
        })
        .join("")
    : `<div class="empty-box">Tidak ada seller pada filter ini.</div>`;
}

function renderMapMarkers() {
  if (!leafletMap || !markersLayer) return;
  markersLayer.clearLayers();
  markerMap.clear();

  // Pin Kampus UNLA (referensi pusat)
  const campusIcon = L.divIcon({
    className: "",
    html: `<div class="seller-pin pin-campus"><span>🎓</span></div>`,
    iconSize: [30, 30],
    iconAnchor: [15, 15]
  });
  L.marker([CAMPUS_LAT, CAMPUS_LNG], { icon: campusIcon })
    .addTo(markersLayer)
    .bindPopup(`<div class="popup-box"><div class="popup-title">Universitas Langlangbuana (UNLA)</div><div class="popup-meta">Jl. Karapitan No. 116, Bandung</div><div class="popup-coords">-6.92550, 107.61480</div></div>`);

  const sellers = getFilteredMapSellers();
  const foods = STATE.snapshot.foods || [];

  for (const r of sellers) {
    const st = sellerStatusInfo(r);
    const activeCnt = foods.filter((f) => f.restaurantId === r.restaurantId && f.approvalStatus === "approved").length;
    const pendingCnt = foods.filter((f) => f.restaurantId === r.restaurantId && f.approvalStatus === "pending").length;

    const icon = L.divIcon({
      className: "",
      html: `<div class="seller-pin ${st.pin}"><span>${r.isBlocked ? "✕" : "🍴"}</span></div>`,
      iconSize: [30, 30],
      iconAnchor: [15, 30],
      popupAnchor: [0, -28]
    });

    const actionHtml = r.isBlocked
      ? `<button class="btn btn-primary btn-xs" onclick="unblockSeller('${esc(r.restaurantId)}')">✓ Buka Blokir</button>`
      : st.key === "pending"
      ? `<button class="btn btn-primary btn-xs" onclick="approveSeller('${esc(r.restaurantId)}')">✓ Apply Seller</button>
         <button class="btn btn-danger btn-xs" onclick="openBlockSellerModal('${esc(r.restaurantId)}')">Blokir</button>`
      : `<button class="btn btn-danger btn-xs" onclick="openBlockSellerModal('${esc(r.restaurantId)}')">🚫 Blokir Seller</button>`;

    const blockNote = r.isBlocked
      ? `<div style="font-size:11.5px;color:#991b1b;background:#fee2e2;padding:5px 7px;border-radius:6px;margin-top:5px;"><b>Alasan blokir:</b> ${esc(r.blockReason || "-")}</div>`
      : "";

    const popup = `
      <div class="popup-box">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;margin-bottom:4px;">
          <div class="popup-title">${esc(r.nama)}</div>
          <span class="chip ${st.chip}">${st.label}</span>
        </div>
        <div class="popup-meta">Pemilik: <b>${esc(r.ownerNama || "-")}</b> · ${esc(r.kategori)}</div>
        <div class="popup-meta">${esc(r.alamat)}</div>
        <div class="popup-coords">GPS: ${r.latitude.toFixed(5)}, ${r.longitude.toFixed(5)}</div>
        <div class="popup-meta">Menu: <b>${activeCnt} aktif</b>${pendingCnt ? `, <b style="color:#d97706">${pendingCnt} menunggu approval</b>` : ""}</div>
        ${blockNote}
        <div class="popup-btns">${actionHtml}</div>
      </div>
    `;

    const m = L.marker([r.latitude, r.longitude], { icon }).addTo(markersLayer).bindPopup(popup);
    m.on("click", () => {
      STATE.selectedSellerId = r.restaurantId;
      renderMapSidebar();
    });
    markerMap.set(r.restaurantId, m);
  }
}

window.focusSellerOnMap = function focusSellerOnMap(restaurantId) {
  STATE.selectedSellerId = restaurantId;
  if (STATE.activeTab !== "map") {
    switchTab("map");
  }
  setTimeout(() => {
    const r = (STATE.snapshot.restaurants || []).find((x) => x.restaurantId === restaurantId);
    if (!r || !leafletMap) return;
    leafletMap.flyTo([r.latitude, r.longitude], 17, { duration: 0.7 });
    const m = markerMap.get(restaurantId);
    if (m) setTimeout(() => m.openPopup(), 350);
    renderMapSidebar();
  }, 150);
};

// ================= PRODUCTS TAB =================
function renderProducts() {
  const container = document.getElementById("products-container");
  const restMap = new Map(STATE.snapshot.restaurants.map((r) => [r.restaurantId, r]));
  const q = STATE.productSearch.trim().toLowerCase();

  const list = (STATE.snapshot.foods || []).filter((f) => {
    const r = restMap.get(f.restaurantId);
    const matchStatus = STATE.productFilter === "all" || f.approvalStatus === STATE.productFilter;
    const matchQ =
      !q ||
      f.namaMakanan.toLowerCase().includes(q) ||
      (r && r.nama.toLowerCase().includes(q)) ||
      f.kategoriMenu.toLowerCase().includes(q);
    return matchStatus && matchQ;
  });

  if (!list.length) {
    container.innerHTML = `<div class="empty-box" style="grid-column:1/-1;">Tidak ada produk pada filter <strong>${STATE.productFilter}</strong>.</div>`;
    return;
  }

  container.innerHTML = list
    .map((f) => {
      const r = restMap.get(f.restaurantId);
      const chip =
        f.approvalStatus === "approved"
          ? `<span class="chip chip-green">Disetujui</span>`
          : f.approvalStatus === "rejected"
          ? `<span class="chip chip-red">Ditolak</span>`
          : `<span class="chip chip-amber">Menunggu Persetujuan</span>`;

      const rejectNote =
        f.approvalStatus === "rejected" && f.rejectionReason
          ? `<div style="font-size:12px;color:#991b1b;background:#fee2e2;padding:6px 8px;border-radius:8px;">Alasan ditolak: ${esc(f.rejectionReason)}</div>`
          : "";

      const actions =
        f.approvalStatus === "pending"
          ? `
            <button class="btn btn-primary btn-sm" style="flex:1" onclick="approveFood('${esc(f.foodId)}')">✓ Setujui (Apply)</button>
            <button class="btn btn-outline-danger btn-sm" onclick="openRejectFoodModal('${esc(f.foodId)}')">Tolak</button>
          `
          : f.approvalStatus === "rejected"
          ? `<button class="btn btn-primary btn-sm" style="flex:1" onclick="approveFood('${esc(f.foodId)}')">✓ Setujui Sekarang</button>`
          : `<button class="btn btn-secondary btn-xs" onclick="focusSellerOnMap('${esc(f.restaurantId)}')">🗺️ Lihat Lokasi Seller</button>`;

      return `
        <div class="product-card status-${f.approvalStatus}">
          <div class="product-top">
            <img class="product-thumb" src="${photoUrl(f.foto)}" alt="${esc(f.namaMakanan)}" />
            <div style="flex:1;min-width:0;">
              <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:6px;">
                <strong style="font-size:14px;">${esc(f.namaMakanan)}</strong>
                ${chip}
              </div>
              <div class="muted" style="font-size:12px;margin-top:2px;">🏪 ${esc(r ? r.nama : f.restaurantId)} · ${esc(f.kategoriMenu)}</div>
              <div class="product-price">${formatRp(f.harga)}</div>
            </div>
          </div>
          <div style="font-size:12.5px;color:#52524e;">${esc(f.deskripsi || "Tidak ada deskripsi.")}</div>
          ${rejectNote}
          <div style="font-size:11px;color:#888;">Diajukan: ${formatTime(f.submittedAt)}</div>
          <div class="product-actions">${actions}</div>
        </div>
      `;
    })
    .join("");
}

// ================= SELLERS TAB =================
function renderSellers() {
  const wrap = document.getElementById("sellers-container");
  const foods = STATE.snapshot.foods || [];
  const q = STATE.sellerSearch.trim().toLowerCase();

  const list = (STATE.snapshot.restaurants || []).filter((r) => {
    const st = sellerStatusInfo(r);
    const matchFilter = STATE.sellerFilter === "all" || st.key === STATE.sellerFilter;
    const matchQ =
      !q ||
      r.nama.toLowerCase().includes(q) ||
      r.alamat.toLowerCase().includes(q) ||
      (r.ownerNama || "").toLowerCase().includes(q);
    return matchFilter && matchQ;
  });

  if (!list.length) {
    wrap.innerHTML = `<div class="empty-box" style="margin:14px;">Tidak ada seller yang sesuai filter.</div>`;
    return;
  }

  wrap.innerHTML = `
    <table>
      <thead>
        <tr>
          <th>Seller / Restoran</th>
          <th>Titik Jualan (GIS)</th>
          <th>Menu</th>
          <th>Status</th>
          <th>Aksi Admin</th>
        </tr>
      </thead>
      <tbody>
        ${list
          .map((r) => {
            const st = sellerStatusInfo(r);
            const approvedFoods = foods.filter((f) => f.restaurantId === r.restaurantId && f.approvalStatus === "approved").length;
            const pendingFoods = foods.filter((f) => f.restaurantId === r.restaurantId && f.approvalStatus === "pending").length;
            const rowCls = r.isBlocked ? "row-blocked" : st.key === "pending" ? "row-pending" : "";

            let btns = `<button class="btn btn-secondary btn-xs" onclick="focusSellerOnMap('${esc(r.restaurantId)}')">🗺️ Peta</button>`;
            if (r.isBlocked) {
              btns += `<button class="btn btn-primary btn-xs" onclick="unblockSeller('${esc(r.restaurantId)}')">✓ Buka Blokir</button>`;
            } else if (st.key === "pending") {
              btns += `<button class="btn btn-primary btn-xs" onclick="approveSeller('${esc(r.restaurantId)}')">✓ Apply Seller</button>`;
              btns += `<button class="btn btn-outline-danger btn-xs" onclick="openBlockSellerModal('${esc(r.restaurantId)}')">🚫 Blokir</button>`;
            } else {
              btns += `<button class="btn btn-outline-danger btn-xs" onclick="openBlockSellerModal('${esc(r.restaurantId)}')">🚫 Blokir Seller</button>`;
            }

            return `
              <tr class="${rowCls}">
                <td>
                  <div class="seller-cell">
                    <img class="thumb-sm" src="${photoUrl(r.foto)}" alt="${esc(r.nama)}" />
                    <div>
                      <div style="font-weight:600;">${esc(r.nama)}</div>
                      <div class="muted" style="font-size:12px;">${esc(r.ownerNama || "Seller")} · ${esc(r.kategori)}</div>
                    </div>
                  </div>
                </td>
                <td>
                  <div style="font-size:12.5px;margin-bottom:4px;">${esc(r.alamat)}</div>
                  <span class="coord-pill">${r.latitude.toFixed(5)}, ${r.longitude.toFixed(5)}</span>
                </td>
                <td>
                  <div><strong>${approvedFoods}</strong> aktif</div>
                  ${pendingFoods ? `<div style="font-size:11.5px;color:#d97706;font-weight:600;">${pendingFoods} pending</div>` : ""}
                </td>
                <td>
                  <span class="chip ${st.chip}">${st.label}</span>
                  ${r.isBlocked && r.blockReason ? `<div style="font-size:11.5px;color:#991b1b;margin-top:4px;max-width:200px;">${esc(r.blockReason)}</div>` : ""}
                </td>
                <td><div class="action-group">${btns}</div></td>
              </tr>
            `;
          })
          .join("")}
      </tbody>
    </table>
  `;
}

// ================= ORDERS TAB =================
function renderOrders() {
  const el = document.getElementById("orders-container");
  const orders = STATE.snapshot.orders || [];
  const details = STATE.snapshot.orderDetails || [];

  if (!orders.length) {
    el.innerHTML = `<div class="empty-box">Belum ada pesanan dari aplikasi Mobile. Buat pesanan dari akun Pelanggan di HP untuk melihat sinkronisasi real-time!</div>`;
    return;
  }

  el.innerHTML = `
    <table>
      <thead>
        <tr>
          <th>ID Pesanan</th>
          <th>Pelanggan</th>
          <th>Restoran &amp; Item</th>
          <th>Total</th>
          <th>Status</th>
        </tr>
      </thead>
      <tbody>
        ${orders
          .map((o) => {
            const items = details
              .filter((d) => d.orderId === o.orderId)
              .map((d) => `${d.jumlah}× ${d.namaMakanan}`)
              .join(", ");
            const chip =
              o.status === "selesai"
                ? "chip-green"
                : o.status === "diantar"
                ? "chip-blue"
                : "chip-amber";
            return `
              <tr>
                <td><strong>#${esc(o.orderId)}</strong><div class="muted" style="font-size:11px;">${formatTime(o.tanggal)}</div></td>
                <td><div>${esc(o.userName)}</div><div class="muted" style="font-size:11.5px;">${esc(o.alamatLabel)}</div></td>
                <td><div style="font-weight:600;">${esc(o.restaurantNama)}</div><div class="muted" style="font-size:12px;">${esc(items || "-")}</div></td>
                <td><strong>${formatRp(o.total)}</strong><div class="muted" style="font-size:11px;">${esc(o.metodePembayaran)}</div></td>
                <td><span class="chip ${chip}">${esc(o.status)}</span></td>
              </tr>
            `;
          })
          .join("")}
      </tbody>
    </table>
  `;
}

// ================= ADMIN ACTIONS =================
window.approveFood = async function approveFood(foodId) {
  try {
    await apiFetch(`/api/admin/foods/${encodeURIComponent(foodId)}/approve`, { method: "POST" });
  } catch (e) {
    showToast(e.message, "red");
  }
};

window.approveSeller = async function approveSeller(restaurantId) {
  try {
    await apiFetch(`/api/admin/sellers/${encodeURIComponent(restaurantId)}/approve`, { method: "POST" });
  } catch (e) {
    showToast(e.message, "red");
  }
};

window.unblockSeller = async function unblockSeller(restaurantId) {
  try {
    await apiFetch(`/api/admin/sellers/${encodeURIComponent(restaurantId)}/unblock`, { method: "POST" });
  } catch (e) {
    showToast(e.message, "red");
  }
};

function openReasonModal({ title, desc, confirmLabel, presets, onConfirm }) {
  document.getElementById("modal-title").textContent = title;
  document.getElementById("modal-desc").textContent = desc;
  document.getElementById("modal-confirm").textContent = confirmLabel;
  const textarea = document.getElementById("modal-reason");
  textarea.value = presets[0] || "";

  const presetWrap = document.getElementById("modal-presets");
  presetWrap.innerHTML = presets
    .map((p) => `<button type="button" class="preset-btn">${esc(p)}</button>`)
    .join("");
  presetWrap.querySelectorAll(".preset-btn").forEach((btn, idx) => {
    btn.addEventListener("click", () => {
      textarea.value = presets[idx];
    });
  });

  modalCallback = async () => {
    const reason = textarea.value.trim();
    if (!reason) {
      textarea.focus();
      return;
    }
    await onConfirm(reason);
    closeModal();
  };
  document.getElementById("reason-modal").classList.remove("hidden");
}

function closeModal() {
  document.getElementById("reason-modal").classList.add("hidden");
  modalCallback = null;
}

window.openBlockSellerModal = function openBlockSellerModal(restaurantId) {
  const r = (STATE.snapshot.restaurants || []).find((x) => x.restaurantId === restaurantId);
  openReasonModal({
    title: `Blokir Seller: ${r ? r.nama : restaurantId}`,
    desc: "Seller yang diblokir akan langsung disembunyikan secara real-time dari aplikasi HP Pelanggan dan tidak dapat menerima pesanan atau mengajukan produk baru.",
    confirmLabel: "🚫 Blokir Seller Sekarang",
    presets: [
      "Laporan masalah kebersihan & kualitas makanan",
      "Titik lokasi jualan tidak sesuai koordinat asli",
      "Pelanggaran ketentuan harga & layanan pelanggan"
    ],
    onConfirm: async (reason) => {
      try {
        await apiFetch(`/api/admin/sellers/${encodeURIComponent(restaurantId)}/block`, {
          method: "POST",
          body: JSON.stringify({ reason })
        });
      } catch (e) {
        showToast(e.message, "red");
      }
    }
  });
};

window.openRejectFoodModal = function openRejectFoodModal(foodId) {
  const f = (STATE.snapshot.foods || []).find((x) => x.foodId === foodId);
  openReasonModal({
    title: `Tolak Produk: ${f ? f.namaMakanan : foodId}`,
    desc: "Alasan penolakan akan langsung tampil secara real-time pada dashboard Seller di aplikasi HP.",
    confirmLabel: "Tolak Produk",
    presets: [
      "Deskripsi atau harga produk kurang sesuai",
      "Menu duplikat dengan produk yang sudah ada",
      "Kategori produk tidak sesuai ketentuan kantin"
    ],
    onConfirm: async (reason) => {
      try {
        await apiFetch(`/api/admin/foods/${encodeURIComponent(foodId)}/reject`, {
          method: "POST",
          body: JSON.stringify({ reason })
        });
      } catch (e) {
        showToast(e.message, "red");
      }
    }
  });
};

// ================= EVENT BINDINGS =================
document.getElementById("login-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const errEl = document.getElementById("login-error");
  errEl.classList.add("hidden");
  const email = document.getElementById("login-email").value.trim();
  const password = document.getElementById("login-password").value;
  try {
    const res = await apiFetch("/api/admin/login", {
      method: "POST",
      body: JSON.stringify({ email, password })
    });
    STATE.token = res.token;
    STATE.admin = res.admin;
    localStorage.setItem("kk_admin_token", res.token);
    localStorage.setItem("kk_admin_user", JSON.stringify(res.admin));
    showApp();
  } catch (err) {
    errEl.textContent = err.message;
    errEl.classList.remove("hidden");
  }
});

document.getElementById("logout-btn").addEventListener("click", doLogout);
document.getElementById("btn-refresh").addEventListener("click", loadSnapshot);
document.getElementById("btn-quick-map").addEventListener("click", () => switchTab("map"));
document.getElementById("modal-cancel").addEventListener("click", closeModal);
document.getElementById("modal-confirm").addEventListener("click", () => modalCallback && modalCallback());

document.querySelectorAll(".nav-item").forEach((btn) => {
  btn.addEventListener("click", () => switchTab(btn.dataset.tab));
});

document.getElementById("btn-fit-unla").addEventListener("click", () => {
  if (!leafletMap) return;
  const pts = (STATE.snapshot.restaurants || []).map((r) => [r.latitude, r.longitude]);
  if (pts.length >= 2) {
    leafletMap.fitBounds(pts, { padding: [40, 40] });
  } else {
    leafletMap.setView([CAMPUS_LAT, CAMPUS_LNG], 15);
  }
});

function wireFilterChips(containerId, stateKey, renderFn) {
  document.getElementById(containerId).querySelectorAll(".filter-chip").forEach((chip) => {
    chip.addEventListener("click", () => {
      document.getElementById(containerId).querySelectorAll(".filter-chip").forEach((c) => c.classList.remove("active"));
      chip.classList.add("active");
      STATE[stateKey] = chip.dataset.filter;
      renderFn();
    });
  });
}

wireFilterChips("map-filter-chips", "mapFilter", () => {
  renderMapSidebar();
  renderMapMarkers();
});
wireFilterChips("product-filter-chips", "productFilter", renderProducts);
wireFilterChips("seller-filter-chips", "sellerFilter", renderSellers);

document.getElementById("map-search").addEventListener("input", (e) => {
  STATE.mapSearch = e.target.value;
  renderMapSidebar();
  renderMapMarkers();
});
document.getElementById("product-search").addEventListener("input", (e) => {
  STATE.productSearch = e.target.value;
  renderProducts();
});
document.getElementById("seller-search").addEventListener("input", (e) => {
  STATE.sellerSearch = e.target.value;
  renderSellers();
});

// Boot
checkExistingSession();
