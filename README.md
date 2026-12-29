# APLIKASIKU — Aplikasi Produktivitas, Keuangan & Pengingat Deadline (Android + Cloudflare Workers + Supabase)

**APLIKASIKU** adalah aplikasi produktivitas pribadi berbasis Android (**Kotlin + Jetpack Compose + Material 3**) untuk mengelola aktivitas harian, mencatat pemasukan dan pengeluaran dalam Rupiah (IDR), serta memantau deadline tugas dengan sistem pengingat notifikasi otomatis.

Backend dibangun secara serverless menggunakan **Cloudflare Workers** yang terhubung ke database PostgreSQL **Supabase** dengan arsitektur keamanan berlapis (*Defense in Depth*).

- **Backend Live API**: `https://api-aplikasiku.rafli-tugas.workers.dev/api`
- **Database**: Supabase PostgreSQL (RLS aktif di seluruh tabel)

---

## Arsitektur Sistem (3 Lapis Keamanan)

Aplikasi tidak pernah mengakses database Supabase secara langsung dari APK Android agar kunci rahasia tidak bocor walau APK di-decompile:

```text
Aplikasi Android (Kotlin + Jetpack Compose + MVVM)
   |  - URL API dibaca dari local.properties -> BuildConfig.API_BASE_URL
   |  - Token sesi disimpan di EncryptedSharedPreferences (AES-256 + Android Keystore)
   |  - Opsi Remember Me (persisten terenkripsi vs sesi memori sementara)
   |  - Header Authorization: Bearer <access_token> via AuthInterceptor
   |  - Auto-refresh token saat HTTP 401 via TokenAuthenticator
   |  - Wajib HTTPS (network_security_config.xml) & allowBackup="false"
   v
Backend Serverless Cloudflare Workers (backend/src/worker.js)
   |  - SUPABASE_SECRET_KEY & JWT_SECRET tersimpan sebagai Worker Encrypted Secrets
   |  - Hashing Password: PBKDF2-HMAC-SHA256 (100.000 iterasi + 16-byte Random Salt + timingSafeEqual)
   |  - Autentikasi JWT HS256 (Access Token 15 menit + Refresh Token 7 hari dengan rotasi)
   |  - Anti-IDOR: Setiap query CRUD memverifikasi kepemilikan pengguna_id
   v
Database PostgreSQL Supabase (backend/supabase/schema.sql)
   - 5 tabel berelasi: pengguna, sesi_refresh, catatan_harian, pemasukan, pengeluaran
   - Row Level Security (RLS) aktif di semua tabel
```

---

## Fitur Utama

1. **Halaman Login & Register (`AuthScreens.kt`)**
   - Login memakai email atau username + password dengan tombol tampil/sembunyikan password.
   - Fitur **Remember Me** agar pengguna tetap login saat aplikasi dibuka kembali.
   - Register (nama lengkap, email, username, password, konfirmasi password) lengkap dengan validasi format & pengecekan duplikasi akun.

2. **Beranda / Dashboard dengan Sidebar Kiri (`MainAppShell.kt` & `DashboardScreen.kt`)**
   - Layout sidebar di sebelah kiri (*ModalNavigationDrawer* pada smartphone & *PermanentNavigationDrawer* pada layar lebar) dengan menu: **Beranda**, **Catatan Harian**, **Catatan Pemasukan**, **Catatan Pengeluaran**, **Pengaturan**, dan **Logout**.
   - Header atas: logo & nama **APLIKASIKU**, sapaan berdasarkan nama profil, hari & tanggal saat ini, ikon notifikasi dengan badge deadline mendesak, serta foto profil di pojok kanan atas (menu **Lihat Profil**, **Edit Profil**, **Pengaturan**, **Logout**).
   - Ringkasan jumlah catatan harian, tugas selesai, belum selesai, total pemasukan bulan ini, total pengeluaran bulan ini, saldo/selisih, **grafik perbandingan pemasukan & pengeluaran**, serta **daftar deadline terdekat**.

3. **Catatan Harian & Notifikasi Deadline (`CatatanHarianScreen.kt` & `DeadlineNotificationHelper.kt`)**
   - Tambah, edit, hapus, cari, filter status, input tanggal pembuatan, serta deadline tanggal & jam.
   - Checkbox untuk menandai tugas selesai; status otomatis berubah menjadi **Belum Selesai**, **Selesai**, atau **Terlambat**.
   - Pengingat otomatis Android (`AlarmManager` + `NotificationChannel`): pengingat **< 24 jam**, notifikasi prioritas tinggi **< 1 jam**, dan otomatis berhenti bila tugas dicentang selesai.

4. **Catatan Pemasukan & Pengeluaran (`KeuanganScreen.kt`)**
   - Pencatatan nominal Rupiah (IDR), kategori (termasuk seluruh kategori pengeluaran: *Makanan dan Minuman, Transportasi, Pendidikan, Belanja, Hiburan, Kebutuhan Harian, Lainnya*), tanggal, jam, dan keterangan tambahan.
   - Ringkasan total **Harian**, **Mingguan**, dan **Bulanan** serta fitur Edit & Hapus.

5. **Pengaturan & Profil Pengguna (`PengaturanScreen.kt`)**
   - **A. Pengaturan Notifikasi**: aktif/nonaktif notifikasi, pengingat 24 jam, pengingat 1 jam, suara notifikasi, izin notifikasi perangkat (`POST_NOTIFICATIONS`), dan tombol uji notifikasi.
   - **B. Pengaturan Profil**: unggah foto profil dari **Galeri** atau **Kamera** (dikompres JPEG Base64 ke Supabase), ubah nama lengkap, username, email, dan ubah password.
   - **C. Pengaturan Tampilan**: pilihan **Light Mode** (biru-putih-abu) dan **Dark Mode** yang tersimpan di DataStore Preferences.

---

## Struktur Folder Proyek

```text
aplikasiku/
├── app/src/main/java/com/example/aplikasiku/
│   ├── MainActivity.kt                        # Entry point aplikasi
│   ├── security/TokenManager.kt               # Penyimpanan token AES-256 + Keystore & Remember Me
│   ├── data/
│   │   ├── ApiConfig.kt                       # Pembacaan API_BASE_URL dari BuildConfig
│   │   ├── Models.kt                          # Data class DTO (@Serializable)
│   │   ├── ApiService.kt                      # Daftar endpoint Retrofit
│   │   ├── AuthInterceptor.kt                 # Penyisip otomatis header Authorization Bearer
│   │   ├── TokenAuthenticator.kt              # Auto-refresh Access Token saat HTTP 401
│   │   ├── RetrofitClient.kt                  # Konfigurasi OkHttp + Retrofit
│   │   ├── AppSettingsDataStore.kt            # Simpan tema Light/Dark & preferensi notifikasi
│   │   └── AppRepository.kt                   # Jembatan ViewModel <-> API + error handling aman
│   ├── notification/DeadlineNotificationHelper.kt # AlarmManager, NotificationChannel & Receiver
│   ├── util/
│   │   ├── Formatters.kt                      # Format Rupiah, tanggal Indonesia, & status deadline
│   │   └── FotoHelper.kt                      # Kompresi JPEG & konversi Base64 foto profil
│   └── ui/
│       ├── AppViewModel.kt                    # State management MVVM (StateFlow)
│       ├── MainAppShell.kt                    # Kerangka Dashboard + Sidebar kiri + TopAppBar
│       ├── theme/                             # Color.kt, Theme.kt, Type.kt (Light & Dark Mode)
│       ├── components/CommonComponents.kt     # Logo, Avatar, Grafik Canvas, Picker, & Dialog
│       └── screens/                           # AuthScreens, Dashboard, CatatanHarian, Keuangan, Pengaturan
└── backend/
    ├── src/worker.js                          # Kode API Cloudflare Workers
    ├── wrangler.jsonc                         # Konfigurasi Cloudflare Workers
    └── supabase/schema.sql                    # Skema 5 tabel PostgreSQL + RLS
```

---

## Cara Menjalankan di Android Studio

1. Clone repository ini lalu buka folder proyek di **Android Studio**.
2. Pastikan file `local.properties` memiliki baris SDK dan URL backend:
   ```properties
   sdk.dir=C\:\\Users\\<NamaUser>\\AppData\\Local\\Android\\Sdk
   API_BASE_URL=https://api-aplikasiku.rafli-tugas.workers.dev/
   ```
3. Klik **Sync Project with Gradle Files**, lalu tekan **Run** pada Emulator atau smartphone Android (Android 11+ / `minSdk = 30`).
