BISMMILAH AEROX


# APLIKASIKU — Aplikasi Produktivitas, Keuangan & Pengingat Deadline

Proyek Android Studio ini memisahkan **Frontend (modul Android `:frontend`)** dan **Backend (`backend/`)** ke dalam dua folder sendiri yang rapi sehingga langsung bisa dibuka & dijalankan di Android Studio tanpa ribet, sekaligus sangat mudah dijelaskan saat presentasi ke dosen:

```text
aplikasiku/
├── frontend/             -> Modul Android (Kotlin + Jetpack Compose + Material 3)
├── backend/              -> Server API Serverless (Cloudflare Workers + Skema SQL Supabase)
├── gradle/               -> Wrapper & Version Catalog (libs.versions.toml)
├── build.gradle.kts      -> Konfigurasi plugin Gradle root
├── settings.gradle.kts   -> Mendaftarkan modul Android `:frontend`
└── README.md             -> Ringkasan arsitektur & panduan menjalankan proyek
```

- **Backend Live API**: `https://api-aplikasiku.rafli-tugas.workers.dev/api`
- **Detail Frontend**: lihat [frontend/README.md](frontend/README.md)
- **Detail Backend**: lihat [backend/README.md](backend/README.md)

---

## Alur Komunikasi Frontend ↔ Backend ↔ Database

```text
[ frontend/ — Modul Android di Android Studio (HP / Emulator) ]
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

## Ringkasan Pembagian Frontend vs Backend

| Bagian | Folder | Teknologi | Tanggung Jawab Utama |
| :--- | :--- | :--- | :--- |
| **Frontend** | `frontend/` | Kotlin, Jetpack Compose, Material 3, Retrofit, OkHttp, DataStore, EncryptedSharedPreferences | Tampilan UI (Login, Register, Dashboard + Sidebar, Catatan Harian, Pemasukan, Pengeluaran, Pengaturan), validasi form, grafik keuangan, penyimpanan token aman, & notifikasi deadline. |
| **Backend** | `backend/` | Cloudflare Workers (JavaScript ES Module), Web Crypto API, Supabase PostgreSQL | Autentikasi & hashing password PBKDF2, penerbitan/rotasi JWT, validasi Anti-IDOR, penyimpanan foto profil Base64, dan akses aman ke database Supabase ber-RLS. |

---

## Cara Menjalankan di Android Studio

1. Clone repository ini lalu buka langsung folder proyek **`aplikasiku/`** di **Android Studio**.
2. Pastikan file `local.properties` di root proyek berisi path Android SDK dan alamat backend:
   ```properties
   sdk.dir=C\:\\Users\\<NamaUser>\\AppData\\Local\\Android\\Sdk
   API_BASE_URL=https://api-aplikasiku.rafli-tugas.workers.dev/
   ```
3. Klik **Sync Project with Gradle Files**, lalu tekan tombol **Run** (`frontend`) pada Emulator atau smartphone Android.
4. Di panel kiri Android Studio (mode tampilan **Project**), Anda bisa langsung menunjukkan folder **`frontend/`** dan **`backend/`** secara terpisah ke dosen.

---

> Catatan test kolaborasi Git: branch `test-remote-readme` dibuat untuk menguji koneksi remote dan alur kerja Git.
