# APLIKASIKU — Aplikasi Produktivitas, Keuangan & Pengingat Deadline

Repository ini dipisahkan secara rapi menjadi **2 folder utama** agar arsitektur **Frontend (Android)** dan **Backend (Cloudflare Workers + Supabase)** jelas, terpisah, dan mudah dijelaskan saat presentasi:

```text
membuat-Aplikasiku/
├── frontend/     -> Aplikasi Android (Kotlin + Jetpack Compose + Material 3)
├── backend/      -> Server API Serverless (Cloudflare Workers + Skema SQL Supabase)
└── README.md     -> Ringkasan arsitektur & panduan menjalankan proyek
```

- **Backend Live API**: `https://api-aplikasiku.rafli-tugas.workers.dev/api`
- **Panduan detail Frontend**: lihat [frontend/README.md](frontend/README.md)
- **Panduan detail Backend**: lihat [backend/README.md](backend/README.md)

---

## Alur Komunikasi Frontend ↔ Backend ↔ Database

```text
[ frontend/ — Aplikasi Android (HP / Emulator) ]
   |  - Tampilan Modern Biru-Putih-Abu (Light & Dark Mode)
   |  - Menyimpan JWT Token di EncryptedSharedPreferences (AES-256 + Keystore)
   |  - Auto-sisip Bearer Token (AuthInterceptor) & Auto-Refresh (TokenAuthenticator)
   |  - Notifikasi Deadline lokal (< 24 Jam & < 1 Jam) via AlarmManager
   |  - Komunikasi wajib HTTPS (network_security_config.xml)
   v  (REST API JSON via HTTPS)
[ backend/ — Cloudflare Workers (api-aplikasiku) ]
   |  - API Gateway aman: kunci Supabase & JWT disimpan di Worker Secrets (tidak ada di APK)
   |  - Hashing Password PBKDF2-HMAC-SHA256 (100.000 iterasi + Random Salt + timingSafeEqual)
   |  - Penerbitan & verifikasi JWT HS256 (Access Token 15m + Refresh Token 7h rotasi)
   |  - Validasi kepemilikan data (Anti-IDOR) di setiap endpoint CRUD
   v  (PostgREST + Secret Key di server)
[ Database PostgreSQL — Supabase ]
   - 5 tabel: pengguna, sesi_refresh, catatan_harian, pemasukan, pengeluaran
   - Row Level Security (RLS) aktif di seluruh tabel
```

---

## Ringkasan Pembagian Tugas

| Bagian | Folder | Teknologi | Tanggung Jawab Utama |
| :--- | :--- | :--- | :--- |
| **Frontend** | `frontend/` | Kotlin, Jetpack Compose, Material 3, Retrofit, OkHttp, DataStore, EncryptedSharedPreferences | Tampilan UI (Login, Register, Dashboard + Sidebar, Catatan Harian, Pemasukan, Pengeluaran, Pengaturan), validasi form, grafik keuangan, penyimpanan token aman, & notifikasi deadline. |
| **Backend** | `backend/` | Cloudflare Workers (JavaScript ES Module), Web Crypto API, Supabase PostgreSQL | Autentikasi & hashing password PBKDF2, penerbitan/rotasi JWT, validasi Anti-IDOR, penyimpanan foto profil Base64, dan akses aman ke database Supabase ber-RLS. |

---

## Cara Membuka Proyek di Android Studio

1. Buka **Android Studio** → klik **File → Open**.
2. Pilih folder **`frontend/`** (bukan folder root) supaya Gradle langsung mengenali proyek Android.
3. Pastikan file `frontend/local.properties` berisi path Android SDK dan alamat backend:
   ```properties
   sdk.dir=C\:\\Users\\<NamaUser>\\AppData\\Local\\Android\\Sdk
   API_BASE_URL=https://api-aplikasiku.rafli-tugas.workers.dev/
   ```
4. Klik **Sync Project with Gradle Files**, lalu tekan **Run** pada Emulator atau smartphone Android.
