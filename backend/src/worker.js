// =====================================================================
// src/worker.js
// Backend API Serverless di Cloudflare Workers untuk aplikasi APLIKASIKU.
//
// Kenapa aplikasi Android nggak langsung nembak Supabase aja?
// 1. Kalau langsung dari Android, kunci rahasia (Secret Key) bisa bocor
//    saat APK di-decompile. Jadi Worker ini jadi "perantara aman" (API Gateway).
// 2. Semua proses sensitif seperti hash password (PBKDF2-HMAC-SHA256),
//    pembuatan & cek tanda tangan JWT (HS256), serta cek pemilik data
//    dikerjakan di server ini.
// =====================================================================

const ACCESS_TOKEN_TTL = 900;        // Umur Access Token: 15 menit (900 detik) -> singkat biar aman
const REFRESH_TOKEN_TTL = 7 * 86400; // Umur Refresh Token: 7 hari -> buat perpanjang sesi otomatis
const PBKDF2_ITERATIONS = 100000;    // 100.000 putaran hash biar tahan serangan brute-force
const MAX_BODY_BYTES = 600000;       // Batas maksimal ukuran body request (~600 KB)
const MAX_FOTO_CHARS = 450000;       // Batas maksimal panjang teks Base64 foto profil

const encoder = new TextEncoder();
const decoder = new TextDecoder();

// Header CORS biar API bisa dipanggil juga dari Postman atau web client
const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, PATCH, DELETE, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization",
};

// Helper buat ngirim respons JSON yang rapi beserta status HTTP-nya
function kirimJson(data, status = 200) {
  return new Response(JSON.stringify(data, null, 2), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...CORS_HEADERS,
    },
  });
}

// Helper standar buat balikin pesan error ke aplikasi Android
function kirimError(status, pesan, kode = undefined) {
  const body = kode ? { error: pesan, code: kode } : { error: pesan };
  return kirimJson(body, status);
}

// Cek string wajib isi: hapus spasi depan-belakang, balikin null kalau kosong
function teksWajib(nilai) {
  if (typeof nilai !== "string") return null;
  const hasil = nilai.trim();
  return hasil.length > 0 ? hasil : null;
}

// Ambil parameter `?id=...` dari URL dan pastikan bentuknya angka bulat positif
function ambilId(url) {
  const nilai = Number(url.searchParams.get("id"));
  return Number.isInteger(nilai) && nilai > 0 ? nilai : null;
}

// Validasi format tanggal wajib YYYY-MM-DD (contoh: 2026-12-29)
function validasiTanggal(nilai) {
  if (typeof nilai !== "string") return null;
  const bersih = nilai.trim();
  return /^\d{4}-\d{2}-\d{2}$/.test(bersih) ? bersih : null;
}

// Validasi format jam wajib 24 jam HH:mm (contoh: 08:30 atau 23:59)
function validasiJam(nilai) {
  if (typeof nilai !== "string") return null;
  const bersih = nilai.trim();
  return /^([01]\d|2[0-3]):[0-5]\d$/.test(bersih) ? bersih : null;
}

// Validasi timestamp deadline ISO-8601 (boleh null/kosong kalau tugas tanpa deadline)
function validasiIsoTimestamp(nilai) {
  if (nilai === null || nilai === "") return { valid: true, value: null };
  if (typeof nilai !== "string") return { valid: false, error: "Format deadline tidak valid" };
  const date = new Date(nilai.trim());
  if (Number.isNaN(date.getTime())) {
    return { valid: false, error: "Format waktu deadline tidak valid (gunakan ISO-8601)" };
  }
  return { valid: true, value: date.toISOString() };
}

// Validasi string foto profil Base64: pastikan bukan file raksasa dan format karakternya valid
function validasiFotoBase64(nilai) {
  if (nilai === null || nilai === "") return { valid: true, value: null };
  if (typeof nilai !== "string") return { valid: false, error: "foto_base64 harus berupa teks Base64" };
  const bersih = nilai.trim();
  if (bersih.length === 0) return { valid: true, value: null };
  if (bersih.length > MAX_FOTO_CHARS) {
    return { valid: false, error: "Ukuran foto terlalu besar (maksimal ~320 KB setelah kompresi)" };
  }
  const tanpaPrefix = bersih.replace(/^data:image\/[a-zA-Z0-9.+-]+;base64,/, "");
  if (!/^[A-Za-z0-9+/=\r\n]+$/.test(tanpaPrefix)) {
    return { valid: false, error: "Format Base64 foto tidak valid" };
  }
  return { valid: true, value: tanpaPrefix.replace(/[\r\n]/g, "") };
}

// Baca JSON dari body request sambil jaga batas ukuran biar server nggak di-spam payload gede
async function bacaBodyJson(request) {
  const panjang = Number(request.headers.get("content-length") || "0");
  if (panjang > MAX_BODY_BYTES) {
    throw new Error("Ukuran body request terlalu besar");
  }
  try {
    return await request.json();
  } catch {
    return {};
  }
}

// =====================================================================
// BAGIAN KRIPTOGRAFI: BASE64URL, PBKDF2 PASSWORD HASHING, & JWT HS256
// =====================================================================

// Ubah array byte jadi format Base64URL (standar yang dipakai JWT tanpa karakter +, /, =)
function bytesToBase64Url(bytes) {
  let binary = "";
  const arr = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  for (let i = 0; i < arr.length; i++) {
    binary += String.fromCharCode(arr[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

// Kebalikannya: ubah string Base64URL balik jadi Uint8Array
function base64UrlToBytes(b64url) {
  if (typeof b64url !== "string" || b64url.length === 0) {
    throw new Error("Format Base64URL kosong");
  }
  let b64 = b64url.replace(/-/g, "+").replace(/_/g, "/");
  const pad = b64.length % 4;
  if (pad > 0) b64 += "=".repeat(4 - pad);
  const binary = atob(b64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function jsonToBase64Url(obj) {
  return bytesToBase64Url(encoder.encode(JSON.stringify(obj)));
}

// Bikin hash SHA-256 hex (dipakai buat nyimpan sidik jari Refresh Token di tabel sesi_refresh)
async function sha256Hex(teks) {
  const digest = await crypto.subtle.digest("SHA-256", encoder.encode(teks));
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

/**
 * Meng-hash password dengan PBKDF2-HMAC-SHA256 + 16-byte Random Salt (100.000 iterasi).
 * Kenapa pakai random salt? Supaya walau dua mahasiswa punya password sama persis (misal "123456"),
 * hasil hash di database tetap beda total (anti serangan rainbow table).
 */
async function hashPassword(password) {
  const salt = crypto.getRandomValues(new Uint8Array(16));
  const keyMaterial = await crypto.subtle.importKey(
    "raw",
    encoder.encode(password),
    { name: "PBKDF2" },
    false,
    ["deriveBits"]
  );
  const derivedBits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt, iterations: PBKDF2_ITERATIONS, hash: "SHA-256" },
    keyMaterial,
    256
  );
  return `$pbkdf2-sha256$i=${PBKDF2_ITERATIONS}$${bytesToBase64Url(salt)}$${bytesToBase64Url(derivedBits)}`;
}

/**
 * Cek kecocokan password saat login atau ganti password.
 * Pakai `timingSafeEqual` biar waktu pengecekan selalu konstan (mencegah timing attack).
 */
async function verifikasiPassword(password, storedHash) {
  if (typeof storedHash !== "string" || !storedHash.startsWith("$pbkdf2-sha256$")) {
    return false;
  }
  const parts = storedHash.split("$");
  if (parts.length !== 5) return false;
  const iterMatch = /^i=(\d+)$/.exec(parts[2]);
  if (!iterMatch) return false;
  const iterations = Number(iterMatch[1]);
  if (!Number.isInteger(iterations) || iterations < 10000 || iterations > 500000) return false;

  const salt = base64UrlToBytes(parts[3]);
  const expectedHash = base64UrlToBytes(parts[4]);

  const keyMaterial = await crypto.subtle.importKey(
    "raw",
    encoder.encode(password),
    { name: "PBKDF2" },
    false,
    ["deriveBits"]
  );
  const derivedBits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt, iterations, hash: "SHA-256" },
    keyMaterial,
    expectedHash.length * 8
  );
  const actualHash = new Uint8Array(derivedBits);
  if (actualHash.length !== expectedHash.length) return false;
  return crypto.subtle.timingSafeEqual(actualHash, expectedHash);
}

/**
 * Membuat JWT standar RFC 7519 (Header.Payload.Signature) dengan tanda tangan HMAC-SHA256.
 * `iat` = kapan token diterbitkan, `exp` = kapan token kedaluwarsa.
 */
async function buatJwt(payload, secret, ttlDetik) {
  if (!secret) throw new Error("JWT_SECRET belum diatur di server");
  const sekarang = Math.floor(Date.now() / 1000);
  const header = { alg: "HS256", typ: "JWT" };
  const isiPayload = {
    ...payload,
    iat: sekarang,
    exp: sekarang + ttlDetik,
  };
  const headerEncoded = jsonToBase64Url(header);
  const payloadEncoded = jsonToBase64Url(isiPayload);
  const signingInput = `${headerEncoded}.${payloadEncoded}`;

  const cryptoKey = await crypto.subtle.importKey(
    "raw",
    encoder.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sigBuffer = await crypto.subtle.sign("HMAC", cryptoKey, encoder.encode(signingInput));
  return `${signingInput}.${bytesToBase64Url(sigBuffer)}`;
}

/**
 * Memverifikasi JWT yang dikirim HP Android:
 * 1. Pastikan formatnya 3 bagian dipisah titik
 * 2. Pastikan algoritma wajib HS256 (cegah serangan alg:none)
 * 3. Cek tanda tangan kriptografi HMAC pakai JWT_SECRET server
 * 4. Cek apakah waktu `exp` sudah lewat (kedaluwarsa)
 */
async function verifikasiJwt(token, secret) {
  if (!secret) throw new Error("JWT_SECRET belum diatur di server");
  const parts = typeof token === "string" ? token.split(".") : [];
  if (parts.length !== 3 || !parts[0] || !parts[1] || !parts[2]) {
    const err = new Error("Struktur token JWT tidak valid");
    err.code = "INVALID_TOKEN";
    throw err;
  }

  const [headerEncoded, payloadEncoded, signatureEncoded] = parts;
  let header;
  try {
    header = JSON.parse(decoder.decode(base64UrlToBytes(headerEncoded)));
  } catch {
    const err = new Error("Header JWT rusak");
    err.code = "INVALID_TOKEN";
    throw err;
  }

  if (!header || header.alg !== "HS256" || header.typ !== "JWT") {
    const err = new Error("Algoritma JWT tidak didukung");
    err.code = "INVALID_ALG";
    throw err;
  }

  const cryptoKey = await crypto.subtle.importKey(
    "raw",
    encoder.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["verify"]
  );
  const sigBytes = base64UrlToBytes(signatureEncoded);
  const signingInput = `${headerEncoded}.${payloadEncoded}`;
  const signatureValid = await crypto.subtle.verify(
    "HMAC",
    cryptoKey,
    sigBytes,
    encoder.encode(signingInput)
  );

  if (!signatureValid) {
    const err = new Error("Signature JWT tidak valid");
    err.code = "INVALID_SIGNATURE";
    throw err;
  }

  let payload;
  try {
    payload = JSON.parse(decoder.decode(base64UrlToBytes(payloadEncoded)));
  } catch {
    const err = new Error("Payload JWT tidak valid");
    err.code = "INVALID_TOKEN";
    throw err;
  }

  const sekarang = Math.floor(Date.now() / 1000);
  if (typeof payload.exp !== "number" || sekarang >= payload.exp) {
    const err = new Error("Token sudah kedaluwarsa");
    err.code = "TOKEN_EXPIRED";
    throw err;
  }

  return payload;
}

// =====================================================================
// PENGHUBUNG KE SUPABASE REST API (POSTGREST)
// =====================================================================

// Fungsi serbaguna buat kirim query GET/POST/PATCH/DELETE ke database Supabase
// menggunakan SUPABASE_SECRET_KEY yang tersimpan aman di Worker Secrets.
async function panggilSupabase(env, pathDanQuery, { method = "GET", body, kembalikanData = false } = {}) {
  if (!env.SUPABASE_URL || !env.SUPABASE_SECRET_KEY) {
    throw new Error("SUPABASE_URL atau SUPABASE_SECRET_KEY belum diatur");
  }

  const headers = {
    apikey: env.SUPABASE_SECRET_KEY,
    Authorization: `Bearer ${env.SUPABASE_SECRET_KEY}`,
  };
  if (body !== undefined) {
    headers["Content-Type"] = "application/json";
  }
  if (kembalikanData) {
    // Minta Supabase langsung balikin data baris yang baru di-insert/update
    headers["Prefer"] = "return=representation";
  }

  const res = await fetch(`${env.SUPABASE_URL}/rest/v1/${pathDanQuery}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  if (!res.ok) {
    let detail = `Supabase HTTP ${res.status}`;
    try {
      const errJson = await res.json();
      if (errJson && errJson.message) detail = errJson.message;
    } catch {}
    const err = new Error(detail);
    err.httpStatus = res.status;
    throw err;
  }

  if (res.status === 204) return null;
  const text = await res.text();
  return text ? JSON.parse(text) : null;
}

// Menerbitkan sepasang Access Token + Refresh Token baru dan mencatat hash Refresh Token ke database
async function terbitkanSesiToken(env, user) {
  // Foto profil nggak dimasukin ke payload JWT biar header Authorization tetap kecil & ringan
  const accessToken = await buatJwt(
    {
      sub: String(user.id),
      username: user.username,
      email: user.email,
      nama: user.nama,
      type: "access",
    },
    env.JWT_SECRET,
    ACCESS_TOKEN_TTL
  );

  const refreshToken = await buatJwt(
    {
      sub: String(user.id),
      jti: crypto.randomUUID(), // ID acak biar setiap Refresh Token selalu unik
      type: "refresh",
    },
    env.JWT_SECRET,
    REFRESH_TOKEN_TTL
  );

  const tokenHash = await sha256Hex(refreshToken);
  const expiresAt = new Date(Date.now() + REFRESH_TOKEN_TTL * 1000).toISOString();

  await panggilSupabase(env, "sesi_refresh", {
    method: "POST",
    body: {
      pengguna_id: user.id,
      token_hash: tokenHash,
      expires_at: expiresAt,
      revoked: false,
    },
  });

  return {
    access_token: accessToken,
    refresh_token: refreshToken,
    token_type: "Bearer",
    expires_in: ACCESS_TOKEN_TTL,
    refresh_expires_in: REFRESH_TOKEN_TTL,
    user: {
      id: user.id,
      username: user.username,
      email: user.email,
      nama: user.nama,
      foto_base64: user.foto_base64 ?? null,
    },
  };
}

// Middleware satpam: ngecek header `Authorization: Bearer <token>` di setiap endpoint terproteksi
async function cekAutentikasi(request, env) {
  const authHeader = request.headers.get("Authorization") || request.headers.get("authorization") || "";
  const match = /^Bearer\s+(.+)$/i.exec(authHeader.trim());
  if (!match) {
    return { ok: false, response: kirimError(401, "Token autentikasi tidak ditemukan", "MISSING_TOKEN") };
  }

  try {
    const payload = await verifikasiJwt(match[1].trim(), env.JWT_SECRET);
    if (payload.type !== "access") {
      return { ok: false, response: kirimError(401, "Tipe token bukan Access Token", "WRONG_TOKEN_TYPE") };
    }
    return {
      ok: true,
      user: {
        id: Number(payload.sub),
        username: payload.username,
        email: payload.email,
        nama: payload.nama,
        exp: payload.exp,
      },
    };
  } catch (err) {
    return {
      ok: false,
      response: kirimError(401, err.message || "Token tidak valid atau kedaluwarsa", err.code || "UNAUTHORIZED"),
    };
  }
}

// =====================================================================
// ROUTER UTAMA CLOUDFLARE WORKER (PINTU MASUK SEMUA REQUEST)
// =====================================================================
export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const method = request.method;
    const path = url.pathname.length > 1 ? url.pathname.replace(/\/+$/, "") : url.pathname;

    // Logging aman: cuma catat method & path, DILARANG mencetak password atau JWT ke log
    console.log(JSON.stringify({ message: "incoming_request", method, path }));

    if (method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    try {
      // ==================== 0. CEK STATUS API (PUBLIK) ====================
      if ((path === "/" || path === "/api") && method === "GET") {
        return kirimJson({
          status: "AKTIF",
          aplikasi: "Backend APLIKASIKU (Cloudflare Workers + Supabase)",
          keamanan: {
            password_hashing: "PBKDF2-HMAC-SHA256 (100.000 iterasi + 16-byte Random Salt + timingSafeEqual)",
            jwt_algorithm: "HS256 (RFC 7519)",
            access_token_ttl_detik: ACCESS_TOKEN_TTL,
            refresh_token_ttl_detik: REFRESH_TOKEN_TTL,
            supabase_rls: "Aktif di seluruh tabel",
          },
          daftar_endpoint: [
            "POST /api/auth/register",
            "POST /api/auth/login",
            "POST /api/auth/refresh",
            "POST /api/auth/logout",
            "GET, PATCH /api/auth/profile",
            "POST /api/auth/change-password",
            "GET, POST, PATCH, DELETE /api/catatan",
            "GET, POST, PATCH, DELETE /api/pemasukan",
            "GET, POST, PATCH, DELETE /api/pengeluaran",
          ],
        });
      }

      // ==================== 1. REGISTER AKUN BARU ====================
      if (path === "/api/auth/register" && method === "POST") {
        const body = await bacaBodyJson(request);
        const nama = teksWajib(body.nama);
        const usernameRaw = teksWajib(body.username);
        const emailRaw = teksWajib(body.email);
        const password = typeof body.password === "string" ? body.password : "";

        if (!nama || !usernameRaw || !emailRaw || !password) {
          return kirimError(400, "Nama lengkap, username, email, dan password wajib diisi");
        }

        const username = usernameRaw.toLowerCase();
        const email = emailRaw.toLowerCase();

        if (!/^[a-z0-9_.]{3,30}$/.test(username)) {
          return kirimError(400, "Username harus 3-30 karakter (huruf kecil, angka, titik, atau underscore)");
        }
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
          return kirimError(400, "Format email tidak valid");
        }
        if (password.length < 6) {
          return kirimError(400, "Password minimal 6 karakter");
        }

        // Cek ke Supabase apakah username atau email sudah pernah dipakai orang lain (anti duplikasi)
        const [cekUsername, cekEmail] = await Promise.all([
          panggilSupabase(env, `pengguna?username=eq.${encodeURIComponent(username)}&select=id`),
          panggilSupabase(env, `pengguna?email=eq.${encodeURIComponent(email)}&select=id`),
        ]);

        if (cekUsername.length > 0) {
          return kirimError(409, "Username sudah digunakan, silakan pilih username lain");
        }
        if (cekEmail.length > 0) {
          return kirimError(409, "Email sudah terdaftar, silakan langsung login");
        }

        // Hash password dulu sebelum disimpan ke database
        const passwordHash = await hashPassword(password);
        const hasil = await panggilSupabase(env, "pengguna?select=id,username,email,nama,foto_base64,created_at", {
          method: "POST",
          body: { username, email, nama, password_hash: passwordHash },
          kembalikanData: true,
        });

        // Langsung terbitkan token biar habis register user otomatis masuk ke Beranda
        const sesi = await terbitkanSesiToken(env, hasil[0]);
        return kirimJson(sesi, 201);
      }

      // ==================== 2. LOGIN (EMAIL ATAU USERNAME) ====================
      if (path === "/api/auth/login" && method === "POST") {
        const body = await bacaBodyJson(request);
        const identifierRaw = teksWajib(body.identifier || body.username || body.email);
        const password = typeof body.password === "string" ? body.password : "";

        if (!identifierRaw || !password) {
          return kirimError(400, "Email/username dan password wajib diisi");
        }

        const identifier = identifierRaw.toLowerCase();
        // Kalau ada tanda '@', cari di kolom email; kalau tidak, cari di kolom username
        const kolom = identifier.includes("@") ? "email" : "username";
        const daftarUser = await panggilSupabase(
          env,
          `pengguna?${kolom}=eq.${encodeURIComponent(identifier)}&select=id,username,email,nama,password_hash,foto_base64`
        );

        // Sengaja pakai pesan error umum biar penyerang nggak tahu akunnya terdaftar atau tidak
        if (!daftarUser || daftarUser.length === 0) {
          return kirimError(401, "Email/username atau password salah", "INVALID_CREDENTIALS");
        }

        const user = daftarUser[0];
        const cocok = await verifikasiPassword(password, user.password_hash);
        if (!cocok) {
          return kirimError(401, "Email/username atau password salah", "INVALID_CREDENTIALS");
        }

        const sesi = await terbitkanSesiToken(env, user);
        return kirimJson(sesi, 200);
      }

      // ==================== 3. REFRESH TOKEN (ROTASI OTOMATIS) ====================
      if (path === "/api/auth/refresh" && method === "POST") {
        const body = await bacaBodyJson(request);
        const refreshToken = teksWajib(body.refresh_token);
        if (!refreshToken) {
          return kirimError(400, "refresh_token wajib dikirim");
        }

        let payload;
        try {
          payload = await verifikasiJwt(refreshToken, env.JWT_SECRET);
        } catch {
          return kirimError(401, "Refresh token kedaluwarsa, silakan login ulang", "REFRESH_EXPIRED");
        }

        if (payload.type !== "refresh") {
          return kirimError(401, "Token bukan Refresh Token", "WRONG_TOKEN_TYPE");
        }

        // Cocokkan hash token ke tabel sesi_refresh, pastikan belum di-revoke dan belum expired
        const tokenHash = await sha256Hex(refreshToken);
        const sesiList = await panggilSupabase(
          env,
          `sesi_refresh?token_hash=eq.${tokenHash}&select=id,pengguna_id,expires_at,revoked`
        );

        if (!sesiList || sesiList.length === 0) {
          return kirimError(401, "Sesi refresh token tidak ditemukan", "REFRESH_NOT_FOUND");
        }

        const sesiLama = sesiList[0];
        if (sesiLama.revoked || new Date(sesiLama.expires_at).getTime() <= Date.now()) {
          return kirimError(401, "Sesi telah berakhir, silakan login kembali", "REFRESH_REVOKED");
        }

        // Token Rotation: matikan refresh token lama lalu terbitkan pasangan token baru
        await panggilSupabase(env, `sesi_refresh?id=eq.${sesiLama.id}`, {
          method: "PATCH",
          body: { revoked: true },
        });

        const userList = await panggilSupabase(
          env,
          `pengguna?id=eq.${sesiLama.pengguna_id}&select=id,username,email,nama,foto_base64`
        );
        if (!userList || userList.length === 0) {
          return kirimError(401, "Akun pengguna tidak ditemukan", "USER_NOT_FOUND");
        }

        const sesiBaru = await terbitkanSesiToken(env, userList[0]);
        return kirimJson(sesiBaru, 200);
      }

      // ==================== 4. LOGOUT (CABUT SESI DI DB) ====================
      if (path === "/api/auth/logout" && method === "POST") {
        const body = await bacaBodyJson(request);
        const refreshToken = teksWajib(body.refresh_token);
        if (refreshToken) {
          const tokenHash = await sha256Hex(refreshToken);
          await panggilSupabase(env, `sesi_refresh?token_hash=eq.${tokenHash}`, {
            method: "PATCH",
            body: { revoked: true },
          });
        }
        return kirimJson({ sukses: true, pesan: "Berhasil keluar dari akun" });
      }

      // ==================== BATAS WAJIB LOGIN (BEARER TOKEN) ====================
      // Semua endpoint di bawah baris ini WAJIB kirim Access Token yang valid!
      const auth = await cekAutentikasi(request, env);
      if (!auth.ok) return auth.response;
      const currentUser = auth.user;

      // ==================== 5. PROFIL PENGGUNA (GET & EDIT) ====================
      if (path === "/api/auth/profile") {
        if (method === "GET") {
          const rows = await panggilSupabase(
            env,
            `pengguna?id=eq.${currentUser.id}&select=id,username,email,nama,foto_base64,created_at`
          );
          const dbUser = rows?.[0];
          if (!dbUser) return kirimError(404, "Profil pengguna tidak ditemukan");
          return kirimJson({
            id: dbUser.id,
            username: dbUser.username,
            email: dbUser.email,
            nama: dbUser.nama,
            foto_base64: dbUser.foto_base64 ?? null,
            created_at: dbUser.created_at,
          });
        }

        if (method === "PATCH") {
          const body = await bacaBodyJson(request);
          const perubahan = { updated_at: new Date().toISOString() };
          let adaPerubahan = false;

          if (body.nama !== undefined && body.nama !== null) {
            const nama = teksWajib(body.nama);
            if (!nama) return kirimError(400, "Nama lengkap tidak boleh kosong");
            perubahan.nama = nama;
            adaPerubahan = true;
          }

          if (body.username !== undefined && body.username !== null) {
            const usernameRaw = teksWajib(body.username);
            if (!usernameRaw) return kirimError(400, "Username tidak boleh kosong");
            const username = usernameRaw.toLowerCase();
            if (!/^[a-z0-9_.]{3,30}$/.test(username)) {
              return kirimError(400, "Username harus 3-30 karakter (huruf kecil, angka, titik, atau underscore)");
            }
            // Cek biar username baru nggak tabrakan sama akun lain
            const dup = await panggilSupabase(
              env,
              `pengguna?username=eq.${encodeURIComponent(username)}&id=neq.${currentUser.id}&select=id`
            );
            if (dup.length > 0) return kirimError(409, "Username sudah digunakan oleh akun lain");
            perubahan.username = username;
            adaPerubahan = true;
          }

          if (body.email !== undefined && body.email !== null) {
            const emailRaw = teksWajib(body.email);
            if (!emailRaw) return kirimError(400, "Email tidak boleh kosong");
            const email = emailRaw.toLowerCase();
            if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
              return kirimError(400, "Format email tidak valid");
            }
            const dup = await panggilSupabase(
              env,
              `pengguna?email=eq.${encodeURIComponent(email)}&id=neq.${currentUser.id}&select=id`
            );
            if (dup.length > 0) return kirimError(409, "Email sudah digunakan oleh akun lain");
            perubahan.email = email;
            adaPerubahan = true;
          }

          if (body.foto_base64 !== undefined) {
            const cekFoto = validasiFotoBase64(body.foto_base64);
            if (!cekFoto.valid) return kirimError(400, cekFoto.error);
            perubahan.foto_base64 = cekFoto.value;
            adaPerubahan = true;
          }

          if (!adaPerubahan) return kirimError(400, "Tidak ada perubahan profil yang dikirim");

          const updated = await panggilSupabase(
            env,
            `pengguna?id=eq.${currentUser.id}&select=id,username,email,nama,foto_base64,created_at`,
            { method: "PATCH", body: perubahan, kembalikanData: true }
          );

          const u = updated[0];
          return kirimJson({
            id: u.id,
            username: u.username,
            email: u.email,
            nama: u.nama,
            foto_base64: u.foto_base64 ?? null,
            created_at: u.created_at,
          });
        }

        return kirimError(405, "Method tidak didukung");
      }

      // ==================== 6. UBAH PASSWORD AMAN ====================
      if (path === "/api/auth/change-password" && method === "POST") {
        const body = await bacaBodyJson(request);
        const passwordLama = typeof body.password_lama === "string" ? body.password_lama : "";
        const passwordBaru = typeof body.password_baru === "string" ? body.password_baru : "";

        if (!passwordLama || !passwordBaru) {
          return kirimError(400, "Password lama dan password baru wajib diisi");
        }
        if (passwordBaru.length < 6) {
          return kirimError(400, "Password baru minimal 6 karakter");
        }

        const rows = await panggilSupabase(
          env,
          `pengguna?id=eq.${currentUser.id}&select=id,username,email,nama,password_hash,foto_base64`
        );
        if (!rows || rows.length === 0) return kirimError(404, "Pengguna tidak ditemukan");

        const user = rows[0];
        // Wajib verifikasi password lama dulu sebelum boleh diganti
        const cocok = await verifikasiPassword(passwordLama, user.password_hash);
        if (!cocok) return kirimError(400, "Password lama tidak sesuai");

        // Hash ulang pakai salt baru, lalu cabut semua sesi lama biar perangkat lain ikut logout
        const hashBaru = await hashPassword(passwordBaru);
        await panggilSupabase(env, `pengguna?id=eq.${currentUser.id}`, {
          method: "PATCH",
          body: { password_hash: hashBaru, updated_at: new Date().toISOString() },
        });

        await panggilSupabase(env, `sesi_refresh?pengguna_id=eq.${currentUser.id}&revoked=eq.false`, {
          method: "PATCH",
          body: { revoked: true },
        });

        const sesiBaru = await terbitkanSesiToken(env, user);
        return kirimJson(sesiBaru, 200);
      }

      // ==================== 7. CRUD CATATAN HARIAN (ANTI-IDOR) ====================
      if (path === "/api/catatan") {
        const selectFields = "id,judul,deskripsi,tanggal_catatan,deadline,selesai,created_at,updated_at";

        if (method === "GET") {
          // Cuma ambil catatan milik user yang sedang login (`pengguna_id=eq.${currentUser.id}`)
          const data = await panggilSupabase(
            env,
            `catatan_harian?pengguna_id=eq.${currentUser.id}&select=${selectFields}&order=created_at.desc`
          );
          return kirimJson(data);
        }

        if (method === "POST") {
          const body = await bacaBodyJson(request);
          const judul = teksWajib(body.judul);
          if (!judul) return kirimError(400, "Judul catatan wajib diisi");

          const deskripsi = typeof body.deskripsi === "string" ? body.deskripsi.trim() : "";
          const tanggalCatatan = body.tanggal_catatan
            ? validasiTanggal(body.tanggal_catatan)
            : new Date().toISOString().slice(0, 10);
          if (!tanggalCatatan) return kirimError(400, "Format tanggal catatan harus YYYY-MM-DD");

          const cekDeadline = validasiIsoTimestamp(body.deadline ?? null);
          if (!cekDeadline.valid) return kirimError(400, cekDeadline.error);

          const hasil = await panggilSupabase(env, `catatan_harian?select=${selectFields}`, {
            method: "POST",
            body: {
              pengguna_id: currentUser.id,
              judul,
              deskripsi,
              tanggal_catatan: tanggalCatatan,
              deadline: cekDeadline.value,
              selesai: Boolean(body.selesai),
            },
            kembalikanData: true,
          });
          return kirimJson(hasil[0], 201);
        }

        if (method === "PATCH") {
          const id = ambilId(url);
          if (!id) return kirimError(400, "Parameter id wajib berupa angka");

          // Cek dulu: data ada atau tidak, dan apakah benar milik currentUser (Anti-IDOR)
          const target = await panggilSupabase(env, `catatan_harian?id=eq.${id}&select=id,pengguna_id`);
          if (!target || target.length === 0) return kirimError(404, "Catatan tidak ditemukan");
          if (target[0].pengguna_id !== currentUser.id) {
            return kirimError(403, "Akses ditolak: Anda bukan pemilik catatan ini", "FORBIDDEN_OWNER");
          }

          const body = await bacaBodyJson(request);
          const perubahan = { updated_at: new Date().toISOString() };
          let adaPerubahan = false;

          if (body.judul !== undefined) {
            const judul = teksWajib(body.judul);
            if (!judul) return kirimError(400, "Judul catatan tidak boleh kosong");
            perubahan.judul = judul;
            adaPerubahan = true;
          }
          if (body.deskripsi !== undefined) {
            perubahan.deskripsi = typeof body.deskripsi === "string" ? body.deskripsi.trim() : "";
            adaPerubahan = true;
          }
          if (body.tanggal_catatan !== undefined) {
            const tgl = validasiTanggal(body.tanggal_catatan);
            if (!tgl) return kirimError(400, "Format tanggal catatan harus YYYY-MM-DD");
            perubahan.tanggal_catatan = tgl;
            adaPerubahan = true;
          }
          if (body.deadline !== undefined) {
            const cekDeadline = validasiIsoTimestamp(body.deadline);
            if (!cekDeadline.valid) return kirimError(400, cekDeadline.error);
            perubahan.deadline = cekDeadline.value;
            adaPerubahan = true;
          }
          if (body.selesai !== undefined) {
            perubahan.selesai = Boolean(body.selesai);
            adaPerubahan = true;
          }

          if (!adaPerubahan) return kirimError(400, "Tidak ada perubahan yang dikirim");

          const updated = await panggilSupabase(env, `catatan_harian?id=eq.${id}&select=${selectFields}`, {
            method: "PATCH",
            body: perubahan,
            kembalikanData: true,
          });
          return kirimJson(updated[0], 200);
        }

        if (method === "DELETE") {
          const id = ambilId(url);
          if (!id) return kirimError(400, "Parameter id wajib berupa angka");

          const target = await panggilSupabase(env, `catatan_harian?id=eq.${id}&select=id,pengguna_id`);
          if (!target || target.length === 0) return kirimError(404, "Catatan tidak ditemukan");
          if (target[0].pengguna_id !== currentUser.id) {
            return kirimError(403, "Akses ditolak: Anda bukan pemilik catatan ini", "FORBIDDEN_OWNER");
          }

          await panggilSupabase(env, `catatan_harian?id=eq.${id}`, { method: "DELETE" });
          return kirimJson({ sukses: true });
        }

        return kirimError(405, "Method tidak didukung");
      }

      // ==================== 8. CRUD PEMASUKAN & PENGELUARAN ====================
      // Karena struktur kolom `pemasukan` dan `pengeluaran` sama persis, kita gabung
      // handler-nya supaya kodenya rapi (DRY / Don't Repeat Yourself).
      if (path === "/api/pemasukan" || path === "/api/pengeluaran") {
        const tabel = path === "/api/pemasukan" ? "pemasukan" : "pengeluaran";
        const label = path === "/api/pemasukan" ? "Pemasukan" : "Pengeluaran";
        const selectFields = "id,nama,nominal,kategori,tanggal,jam,keterangan,created_at,updated_at";

        if (method === "GET") {
          const data = await panggilSupabase(
            env,
            `${tabel}?pengguna_id=eq.${currentUser.id}&select=${selectFields}&order=tanggal.desc,jam.desc,id.desc`
          );
          return kirimJson(data);
        }

        if (method === "POST") {
          const body = await bacaBodyJson(request);
          const nama = teksWajib(body.nama);
          const nominal = Number(body.nominal);
          const kategori = teksWajib(body.kategori);
          const tanggal = validasiTanggal(body.tanggal);
          const jam = validasiJam(body.jam);
          const keterangan = typeof body.keterangan === "string" ? body.keterangan.trim() : "";

          if (!nama) return kirimError(400, `Nama ${label.toLowerCase()} wajib diisi`);
          if (!Number.isFinite(nominal) || nominal <= 0) {
            return kirimError(400, "Nominal harus berupa angka lebih dari 0");
          }
          if (!kategori) return kirimError(400, "Kategori wajib diisi");
          if (!tanggal) return kirimError(400, "Format tanggal harus YYYY-MM-DD");
          if (!jam) return kirimError(400, "Format jam harus HH:mm");

          const hasil = await panggilSupabase(env, `${tabel}?select=${selectFields}`, {
            method: "POST",
            body: {
              pengguna_id: currentUser.id,
              nama,
              nominal: Math.round(nominal),
              kategori,
              tanggal,
              jam,
              keterangan,
            },
            kembalikanData: true,
          });
          return kirimJson(hasil[0], 201);
        }

        if (method === "PATCH") {
          const id = ambilId(url);
          if (!id) return kirimError(400, "Parameter id wajib berupa angka");

          const target = await panggilSupabase(env, `${tabel}?id=eq.${id}&select=id,pengguna_id`);
          if (!target || target.length === 0) return kirimError(404, `${label} tidak ditemukan`);
          if (target[0].pengguna_id !== currentUser.id) {
            return kirimError(403, `Akses ditolak: Anda bukan pemilik data ${label.toLowerCase()} ini`, "FORBIDDEN_OWNER");
          }

          const body = await bacaBodyJson(request);
          const perubahan = { updated_at: new Date().toISOString() };
          let adaPerubahan = false;

          if (body.nama !== undefined) {
            const nama = teksWajib(body.nama);
            if (!nama) return kirimError(400, `Nama ${label.toLowerCase()} tidak boleh kosong`);
            perubahan.nama = nama;
            adaPerubahan = true;
          }
          if (body.nominal !== undefined) {
            const nominal = Number(body.nominal);
            if (!Number.isFinite(nominal) || nominal <= 0) {
              return kirimError(400, "Nominal harus berupa angka lebih dari 0");
            }
            perubahan.nominal = Math.round(nominal);
            adaPerubahan = true;
          }
          if (body.kategori !== undefined) {
            const kategori = teksWajib(body.kategori);
            if (!kategori) return kirimError(400, "Kategori tidak boleh kosong");
            perubahan.kategori = kategori;
            adaPerubahan = true;
          }
          if (body.tanggal !== undefined) {
            const tanggal = validasiTanggal(body.tanggal);
            if (!tanggal) return kirimError(400, "Format tanggal harus YYYY-MM-DD");
            perubahan.tanggal = tanggal;
            adaPerubahan = true;
          }
          if (body.jam !== undefined) {
            const jam = validasiJam(body.jam);
            if (!jam) return kirimError(400, "Format jam harus HH:mm");
            perubahan.jam = jam;
            adaPerubahan = true;
          }
          if (body.keterangan !== undefined) {
            perubahan.keterangan = typeof body.keterangan === "string" ? body.keterangan.trim() : "";
            adaPerubahan = true;
          }

          if (!adaPerubahan) return kirimError(400, "Tidak ada perubahan yang dikirim");

          const updated = await panggilSupabase(env, `${tabel}?id=eq.${id}&select=${selectFields}`, {
            method: "PATCH",
            body: perubahan,
            kembalikanData: true,
          });
          return kirimJson(updated[0], 200);
        }

        if (method === "DELETE") {
          const id = ambilId(url);
          if (!id) return kirimError(400, "Parameter id wajib berupa angka");

          const target = await panggilSupabase(env, `${tabel}?id=eq.${id}&select=id,pengguna_id`);
          if (!target || target.length === 0) return kirimError(404, `${label} tidak ditemukan`);
          if (target[0].pengguna_id !== currentUser.id) {
            return kirimError(403, `Akses ditolak: Anda bukan pemilik data ${label.toLowerCase()} ini`, "FORBIDDEN_OWNER");
          }

          await panggilSupabase(env, `${tabel}?id=eq.${id}`, { method: "DELETE" });
          return kirimJson({ sukses: true });
        }

        return kirimError(405, "Method tidak didukung");
      }

      return kirimError(404, "Endpoint tidak ditemukan");
    } catch (err) {
      console.error(JSON.stringify({ message: "worker_error", detail: err?.message || "unknown" }));
      return kirimError(err?.httpStatus || 500, err?.message || "Terjadi kesalahan pada server");
    }
  },
};
