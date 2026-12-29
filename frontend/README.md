# Frontend — Modul Android APLIKASIKU (`:frontend`)

Folder ini adalah modul aplikasi Android (`include(":frontend")` di `settings.gradle.kts`) yang berisi seluruh kode **Frontend** aplikasi **APLIKASIKU** menggunakan **Kotlin**, **Jetpack Compose (Material 3)**, dan pola arsitektur **MVVM**.

---

## Struktur Folder Frontend

```text
frontend/
├── build.gradle.kts                                   # Konfigurasi SDK, R8 Release, & dependensi library
└── src/main/
    ├── AndroidManifest.xml                            # Izin INTERNET, POST_NOTIFICATIONS, CAMERA, & Receiver
    ├── keepRules/rules.keep                           # Aturan R8 untuk menjaga DTO @Serializable
    ├── res/xml/network_security_config.xml            # Wajib HTTPS pada trafik produksi
    └── java/com/example/aplikasiku/
        ├── MainActivity.kt                            # Entry point aplikasi
        ├── security/
        │   └── TokenManager.kt                        # Brankas JWT AES-256 + Keystore & fitur Remember Me
        ├── data/
        │   ├── ApiConfig.kt                           # Pembacaan API_BASE_URL dari BuildConfig
        │   ├── Models.kt                              # DTO JSON (@Serializable) & daftar kategori
        │   ├── ApiService.kt                          # Daftar endpoint Retrofit
        │   ├── AuthInterceptor.kt                     # Otomatis pasang header Authorization: Bearer
        │   ├── TokenAuthenticator.kt                  # Auto-refresh Access Token saat 401 Unauthorized
        │   ├── RetrofitClient.kt                      # Builder OkHttpClient & Retrofit
        │   ├── AppSettingsDataStore.kt                # Simpan tema Light/Dark & preferensi notifikasi
        │   └── AppRepository.kt                       # Penghubung ViewModel <-> API + error handling aman
        ├── notification/
        │   └── DeadlineNotificationHelper.kt          # AlarmManager, NotificationChannel 24j/1j & Receiver
        ├── util/
        │   ├── Formatters.kt                          # Format Rupiah (IDR), tanggal Indonesia & status tugas
        │   └── FotoHelper.kt                          # Kompresi JPEG & konversi Base64 foto profil
        └── ui/
            ├── AppViewModel.kt                        # State management MVVM (StateFlow)
            ├── MainAppShell.kt                        # Dashboard Layout + Sidebar Kiri + TopAppBar
            ├── theme/                                 # Color.kt, Theme.kt, Type.kt (Light & Dark Mode)
            ├── components/CommonComponents.kt         # Logo, Avatar, Grafik Canvas, Date/TimePicker, Dialog
            └── screens/
                ├── AuthScreens.kt                     # Halaman Login & Register
                ├── DashboardScreen.kt                 # Halaman Beranda (Ringkasan, Grafik, Deadline)
                ├── CatatanHarianScreen.kt             # Halaman Catatan Harian + Status & Deadline
                ├── KeuanganScreen.kt                  # Halaman Catatan Pemasukan & Pengeluaran
                └── PengaturanScreen.kt                # Halaman Pengaturan (Notifikasi, Profil, Tampilan)
```

## Cara Menjalankan
Buka langsung folder utama proyek (`aplikasiku/`) di **Android Studio**, klik **Sync Project with Gradle Files**, lalu tekan **Run** pada modul `frontend`.
