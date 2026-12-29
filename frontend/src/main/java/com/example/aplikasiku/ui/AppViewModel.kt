package com.example.aplikasiku.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aplikasiku.data.AppRepository
import com.example.aplikasiku.data.AppSettings
import com.example.aplikasiku.data.AppSettingsDataStore
import com.example.aplikasiku.data.BuatCatatanRequest
import com.example.aplikasiku.data.BuatTransaksiRequest
import com.example.aplikasiku.data.CatatanHarian
import com.example.aplikasiku.data.TransaksiKeuangan
import com.example.aplikasiku.data.UbahCatatanRequest
import com.example.aplikasiku.data.UbahTransaksiRequest
import com.example.aplikasiku.data.UserProfile
import com.example.aplikasiku.notification.DeadlineNotificationHelper
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * AppViewModel.kt
 *
 * Otak utama pengelolaan state (pola MVVM + Unidirectional Data Flow) di aplikasi APLIKASIKU.
 * Seluruh layar Compose cukup mengamati satu `StateFlow<AppUiState>` dari sini, lalu memanggil
 * fungsi aksi (login, register, CRUD catatan/pemasukan/pengeluaran, edit profil, pengaturan).
 *
 * Keuntungan desain ini:
 * - Data langsung sinkron antar layar (misal tambah pengeluaran di halaman Pengeluaran ->
 *   ringkasan saldo & grafik di Beranda otomatis ikut terupdate).
 * - Dilengkapi timer internal 30 detik (`nowMillis`) supaya status tugas yang melewati deadline
 *   otomatis berubah jadi "Terlambat" secara live tanpa harus restart aplikasi.
 */

// Daftar halaman utama yang muncul di Sidebar kiri
enum class MenuNavigasi(val judul: String) {
    BERANDA("Beranda"),
    CATATAN_HARIAN("Catatan Harian"),
    PEMASUKAN("Catatan Pemasukan"),
    PENGELUARAN("Catatan Pengeluaran"),
    PENGATURAN("Pengaturan")
}

// Mode halaman awal sebelum login
enum class AuthMode {
    LOGIN,
    REGISTER
}

// Kumpulan seluruh state UI aplikasi dalam satu data class immutable
data class AppUiState(
    val isLoggedIn: Boolean = false,
    val authMode: AuthMode = AuthMode.LOGIN,
    val currentUser: UserProfile? = null,
    val activeMenu: MenuNavigasi = MenuNavigasi.BERANDA,
    val settings: AppSettings = AppSettings(),
    val catatanList: List<CatatanHarian> = emptyList(),
    val pemasukanList: List<TransaksiKeuangan> = emptyList(),
    val pengeluaranList: List<TransaksiKeuangan> = emptyList(),
    val isAuthLoading: Boolean = false,
    val isLoadingData: Boolean = false,
    val isSubmitting: Boolean = false,
    val authError: String? = null,
    val snackbarMessage: String? = null,
    val isSnackbarError: Boolean = false,
    val nowMillis: Long = System.currentTimeMillis(),
    val focusProfileSection: Boolean = false
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = AppRepository(appContext)
    private val settingsStore = AppSettingsDataStore(appContext)

    // Saat app baru dibuka, langsung cek TokenManager: kalau Remember Me aktif & token masih ada,
    // user langsung masuk ke Dashboard tanpa login ulang.
    private val _uiState = MutableStateFlow(
        AppUiState(
            isLoggedIn = repository.isLoggedIn(),
            currentUser = repository.getCachedUser()
        )
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    init {
        // Siapkan channel notifikasi Android sejak awal
        DeadlineNotificationHelper.createChannels(appContext)

        // Pantau perubahan pengaturan (Dark Mode, toggle notifikasi 24j/1j, suara) dari DataStore
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
                if (_uiState.value.isLoggedIn) {
                    DeadlineNotificationHelper.syncReminders(
                        appContext,
                        _uiState.value.catatanList,
                        settings
                    )
                }
            }
        }

        // Pantau kalau Refresh Token ternyata sudah kedaluwarsa -> otomatis balik ke halaman Login
        viewModelScope.launch {
            repository.sessionExpiredEvents.collect { pesan ->
                _uiState.update {
                    it.copy(
                        isLoggedIn = false,
                        currentUser = null,
                        catatanList = emptyList(),
                        pemasukanList = emptyList(),
                        pengeluaranList = emptyList(),
                        authMode = AuthMode.LOGIN,
                        authError = pesan
                    )
                }
            }
        }

        // Ticker waktu tiap 30 detik agar status "Terlambat" dan countdown deadline selalu akurat
        viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                _uiState.update { it.copy(nowMillis = System.currentTimeMillis()) }
            }
        }

        // Kalau sebelumnya sudah login (Remember Me), langsung tarik data terbaru dari server
        if (_uiState.value.isLoggedIn) {
            muatSemuaData()
        }
    }

    // ==================== NAVIGASI & SNACKBAR ====================

    fun setAuthMode(mode: AuthMode) {
        _uiState.update { it.copy(authMode = mode, authError = null) }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null, isSnackbarError = false) }
    }

    // Pindah menu sidebar; kalau klik "Edit Profil" dari pojok kanan atas, otomatis scroll ke bagian Profil
    fun pilihMenu(menu: MenuNavigasi, focusProfile: Boolean = false) {
        _uiState.update {
            it.copy(
                activeMenu = menu,
                focusProfileSection = focusProfile && menu == MenuNavigasi.PENGATURAN
            )
        }
    }

    fun resetFocusProfile() {
        _uiState.update { it.copy(focusProfileSection = false) }
    }

    fun tampilkanPesan(pesan: String, isError: Boolean = false) {
        _uiState.update { it.copy(snackbarMessage = pesan, isSnackbarError = isError) }
    }

    fun setNotificationPromptShown(shown: Boolean) {
        viewModelScope.launch { settingsStore.setNotificationPromptShown(shown) }
    }

    // ==================== LOGIN, REGISTER & LOGOUT ====================

    fun login(identifier: String, password: String, rememberMe: Boolean) {
        if (identifier.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(authError = "Email/username dan password wajib diisi.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authError = null) }
            val result = repository.login(identifier, password, rememberMe)
            result.fold(
                onSuccess = { user ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            isLoggedIn = true,
                            currentUser = user,
                            activeMenu = MenuNavigasi.BERANDA,
                            authError = null
                        )
                    }
                    muatSemuaData()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            authError = err.message ?: "Login gagal, periksa email/username dan password."
                        )
                    }
                }
            )
        }
    }

    // Validasi form register di sisi HP dulu (hemat kuota & cepat), lalu kirim ke server untuk cek duplikasi
    fun register(
        nama: String,
        email: String,
        username: String,
        password: String,
        konfirmasiPassword: String
    ) {
        val namaTrim = nama.trim()
        val emailTrim = email.trim()
        val usernameTrim = username.trim().lowercase()

        when {
            namaTrim.isEmpty() -> {
                _uiState.update { it.copy(authError = "Nama lengkap wajib diisi.") }
                return
            }
            !Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(emailTrim) -> {
                _uiState.update { it.copy(authError = "Format email tidak valid.") }
                return
            }
            !Regex("^[a-z0-9_.]{3,30}$").matches(usernameTrim) -> {
                _uiState.update { it.copy(authError = "Username harus 3-30 karakter (huruf, angka, titik, atau underscore).") }
                return
            }
            password.length < 6 -> {
                _uiState.update { it.copy(authError = "Password minimal 6 karakter.") }
                return
            }
            password != konfirmasiPassword -> {
                _uiState.update { it.copy(authError = "Konfirmasi password tidak cocok.") }
                return
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authError = null) }
            val result = repository.register(namaTrim, usernameTrim, emailTrim, password)
            result.fold(
                onSuccess = { user ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            isLoggedIn = true,
                            currentUser = user,
                            activeMenu = MenuNavigasi.BERANDA,
                            authError = null
                        )
                    }
                    tampilkanPesan("Registrasi berhasil! Selamat datang, ${user.nama}.")
                    muatSemuaData()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            authError = err.message ?: "Registrasi gagal."
                        )
                    }
                }
            )
        }
    }

    // Logout: matikan semua alarm deadline lokal -> cabut token di server -> bersihkan state layar
    fun logout() {
        viewModelScope.launch {
            _uiState.value.catatanList.forEach {
                DeadlineNotificationHelper.cancelRemindersForNote(appContext, it.id)
            }
            repository.logout()
            _uiState.update {
                it.copy(
                    isLoggedIn = false,
                    currentUser = null,
                    catatanList = emptyList(),
                    pemasukanList = emptyList(),
                    pengeluaranList = emptyList(),
                    activeMenu = MenuNavigasi.BERANDA,
                    authMode = AuthMode.LOGIN,
                    authError = null
                )
            }
        }
    }

    // ==================== SINKRONISASI DATA PARALEL ====================

    // Ambil profil, catatan, pemasukan, dan pengeluaran secara paralel (async) supaya loading lebih cepat
    fun muatSemuaData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingData = true) }
            val profilDef = async { repository.muatProfil() }
            val catatanDef = async { repository.ambilCatatan() }
            val pemasukanDef = async { repository.ambilPemasukan() }
            val pengeluaranDef = async { repository.ambilPengeluaran() }

            val profilRes = profilDef.await()
            val catatanRes = catatanDef.await()
            val pemasukanRes = pemasukanDef.await()
            val pengeluaranRes = pengeluaranDef.await()

            val catatanBaru = catatanRes.getOrNull() ?: _uiState.value.catatanList
            _uiState.update { state ->
                state.copy(
                    isLoadingData = false,
                    currentUser = profilRes.getOrNull() ?: state.currentUser,
                    catatanList = catatanBaru,
                    pemasukanList = pemasukanRes.getOrNull() ?: state.pemasukanList,
                    pengeluaranList = pengeluaranRes.getOrNull() ?: state.pengeluaranList,
                    nowMillis = System.currentTimeMillis()
                )
            }

            val firstError = listOfNotNull(
                profilRes.exceptionOrNull(),
                catatanRes.exceptionOrNull(),
                pemasukanRes.exceptionOrNull(),
                pengeluaranRes.exceptionOrNull()
            ).firstOrNull()
            if (firstError != null && _uiState.value.isLoggedIn) {
                tampilkanPesan(firstError.message ?: "Sebagian data gagal dimuat", isError = true)
            }

            // Jadwalkan ulang alarm notifikasi sesuai data catatan terbaru dari Supabase
            DeadlineNotificationHelper.syncReminders(appContext, catatanBaru, _uiState.value.settings)
        }
    }

    // ==================== AKSI CATATAN HARIAN ====================

    fun tambahCatatan(
        judul: String,
        deskripsi: String,
        tanggalCatatan: String,
        deadlineIso: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val res = repository.tambahCatatan(
                BuatCatatanRequest(
                    judul = judul.trim(),
                    deskripsi = deskripsi.trim(),
                    tanggalCatatan = tanggalCatatan,
                    deadline = deadlineIso,
                    selesai = false
                )
            )
            res.fold(
                onSuccess = { baru ->
                    val updatedList = listOf(baru) + _uiState.value.catatanList
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            catatanList = updatedList,
                            nowMillis = System.currentTimeMillis()
                        )
                    }
                    DeadlineNotificationHelper.syncReminders(appContext, updatedList, _uiState.value.settings)
                    tampilkanPesan("Catatan harian berhasil ditambahkan")
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false) }
                    tampilkanPesan(err.message ?: "Gagal menyimpan catatan", isError = true)
                }
            )
        }
    }

    fun ubahCatatan(
        id: Long,
        judul: String,
        deskripsi: String,
        tanggalCatatan: String,
        deadlineIso: String?,
        selesai: Boolean,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val res = repository.ubahCatatan(
                id,
                UbahCatatanRequest(
                    judul = judul.trim(),
                    deskripsi = deskripsi.trim(),
                    tanggalCatatan = tanggalCatatan,
                    deadline = deadlineIso ?: "",
                    selesai = selesai
                )
            )
            res.fold(
                onSuccess = { updated ->
                    val updatedList = _uiState.value.catatanList.map { if (it.id == id) updated else it }
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            catatanList = updatedList,
                            nowMillis = System.currentTimeMillis()
                        )
                    }
                    if (updated.selesai) {
                        DeadlineNotificationHelper.cancelRemindersForNote(appContext, id)
                    } else {
                        DeadlineNotificationHelper.syncReminders(appContext, updatedList, _uiState.value.settings)
                    }
                    tampilkanPesan("Catatan harian diperbarui")
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false) }
                    tampilkanPesan(err.message ?: "Gagal mengubah catatan", isError = true)
                }
            )
        }
    }

    // Centang tugas selesai -> hentikan pengingat deadline untuk tugas tersebut
    fun toggleSelesaiCatatan(catatan: CatatanHarian) {
        val statusBaru = !catatan.selesai
        viewModelScope.launch {
            val res = repository.ubahCatatan(catatan.id, UbahCatatanRequest(selesai = statusBaru))
            res.fold(
                onSuccess = { updated ->
                    val updatedList = _uiState.value.catatanList.map { if (it.id == catatan.id) updated else it }
                    _uiState.update {
                        it.copy(
                            catatanList = updatedList,
                            nowMillis = System.currentTimeMillis()
                        )
                    }
                    if (statusBaru) {
                        DeadlineNotificationHelper.cancelRemindersForNote(appContext, catatan.id)
                        tampilkanPesan("Tugas ditandai selesai & pengingat dihentikan")
                    } else {
                        DeadlineNotificationHelper.syncReminders(appContext, updatedList, _uiState.value.settings)
                        tampilkanPesan("Tugas dikembalikan ke Belum Selesai")
                    }
                },
                onFailure = { err ->
                    tampilkanPesan(err.message ?: "Gagal memperbarui status tugas", isError = true)
                }
            )
        }
    }

    fun hapusCatatan(id: Long) {
        viewModelScope.launch {
            val res = repository.hapusCatatan(id)
            res.fold(
                onSuccess = {
                    DeadlineNotificationHelper.cancelRemindersForNote(appContext, id)
                    _uiState.update { state ->
                        state.copy(catatanList = state.catatanList.filterNot { it.id == id })
                    }
                    tampilkanPesan("Catatan berhasil dihapus")
                },
                onFailure = { err ->
                    tampilkanPesan(err.message ?: "Gagal menghapus catatan", isError = true)
                }
            )
        }
    }

    // ==================== AKSI PEMASUKAN ====================

    fun tambahPemasukan(
        nama: String,
        nominal: Long,
        kategori: String,
        tanggal: String,
        jam: String,
        keterangan: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val res = repository.tambahPemasukan(
                BuatTransaksiRequest(nama.trim(), nominal, kategori, tanggal, jam, keterangan.trim())
            )
            res.fold(
                onSuccess = { baru ->
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            pemasukanList = (listOf(baru) + state.pemasukanList)
                                .sortedWith(compareByDescending<TransaksiKeuangan> { it.tanggal }.thenByDescending { it.jam })
                        )
                    }
                    tampilkanPesan("Pemasukan berhasil dicatat")
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false) }
                    tampilkanPesan(err.message ?: "Gagal menyimpan pemasukan", isError = true)
                }
            )
        }
    }

    fun ubahPemasukan(
        id: Long,
        nama: String,
        nominal: Long,
        kategori: String,
        tanggal: String,
        jam: String,
        keterangan: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val res = repository.ubahPemasukan(
                id,
                UbahTransaksiRequest(nama.trim(), nominal, kategori, tanggal, jam, keterangan.trim())
            )
            res.fold(
                onSuccess = { updated ->
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            pemasukanList = state.pemasukanList.map { if (it.id == id) updated else it }
                                .sortedWith(compareByDescending<TransaksiKeuangan> { it.tanggal }.thenByDescending { it.jam })
                        )
                    }
                    tampilkanPesan("Pemasukan berhasil diperbarui")
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false) }
                    tampilkanPesan(err.message ?: "Gagal memperbarui pemasukan", isError = true)
                }
            )
        }
    }

    fun hapusPemasukan(id: Long) {
        viewModelScope.launch {
            val res = repository.hapusPemasukan(id)
            res.fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(pemasukanList = state.pemasukanList.filterNot { it.id == id })
                    }
                    tampilkanPesan("Pemasukan berhasil dihapus")
                },
                onFailure = { err ->
                    tampilkanPesan(err.message ?: "Gagal menghapus pemasukan", isError = true)
                }
            )
        }
    }

    // ==================== AKSI PENGELUARAN ====================

    fun tambahPengeluaran(
        nama: String,
        nominal: Long,
        kategori: String,
        tanggal: String,
        jam: String,
        keterangan: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val res = repository.tambahPengeluaran(
                BuatTransaksiRequest(nama.trim(), nominal, kategori, tanggal, jam, keterangan.trim())
            )
            res.fold(
                onSuccess = { baru ->
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            pengeluaranList = (listOf(baru) + state.pengeluaranList)
                                .sortedWith(compareByDescending<TransaksiKeuangan> { it.tanggal }.thenByDescending { it.jam })
                        )
                    }
                    tampilkanPesan("Pengeluaran berhasil dicatat")
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false) }
                    tampilkanPesan(err.message ?: "Gagal menyimpan pengeluaran", isError = true)
                }
            )
        }
    }

    fun ubahPengeluaran(
        id: Long,
        nama: String,
        nominal: Long,
        kategori: String,
        tanggal: String,
        jam: String,
        keterangan: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val res = repository.ubahPengeluaran(
                id,
                UbahTransaksiRequest(nama.trim(), nominal, kategori, tanggal, jam, keterangan.trim())
            )
            res.fold(
                onSuccess = { updated ->
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            pengeluaranList = state.pengeluaranList.map { if (it.id == id) updated else it }
                                .sortedWith(compareByDescending<TransaksiKeuangan> { it.tanggal }.thenByDescending { it.jam })
                        )
                    }
                    tampilkanPesan("Pengeluaran berhasil diperbarui")
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false) }
                    tampilkanPesan(err.message ?: "Gagal memperbarui pengeluaran", isError = true)
                }
            )
        }
    }

    fun hapusPengeluaran(id: Long) {
        viewModelScope.launch {
            val res = repository.hapusPengeluaran(id)
            res.fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(pengeluaranList = state.pengeluaranList.filterNot { it.id == id })
                    }
                    tampilkanPesan("Pengeluaran berhasil dihapus")
                },
                onFailure = { err ->
                    tampilkanPesan(err.message ?: "Gagal menghapus pengeluaran", isError = true)
                }
            )
        }
    }

    // ==================== PROFIL & PENGATURAN ====================

    fun simpanProfil(nama: String, username: String, email: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val res = repository.updateProfil(nama = nama, username = username, email = email)
            res.fold(
                onSuccess = { profil ->
                    _uiState.update { it.copy(isSubmitting = false, currentUser = profil) }
                    tampilkanPesan("Perubahan profil berhasil disimpan")
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false) }
                    tampilkanPesan(err.message ?: "Gagal menyimpan profil", isError = true)
                }
            )
        }
    }

    fun simpanFotoProfil(fotoBase64: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val res = repository.updateProfil(fotoBase64 = fotoBase64)
            res.fold(
                onSuccess = { profil ->
                    _uiState.update { it.copy(isSubmitting = false, currentUser = profil) }
                    val msg = if (fotoBase64.isEmpty()) "Foto profil dihapus" else "Foto profil berhasil diperbarui"
                    tampilkanPesan(msg)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false) }
                    tampilkanPesan(err.message ?: "Gagal memperbarui foto profil", isError = true)
                }
            )
        }
    }

    fun gantiPassword(
        passwordLama: String,
        passwordBaru: String,
        konfirmasiBaru: String,
        onSuccess: () -> Unit
    ) {
        when {
            passwordLama.isBlank() || passwordBaru.isBlank() -> {
                tampilkanPesan("Password lama dan password baru wajib diisi", isError = true)
                return
            }
            passwordBaru.length < 6 -> {
                tampilkanPesan("Password baru minimal 6 karakter", isError = true)
                return
            }
            passwordBaru != konfirmasiBaru -> {
                tampilkanPesan("Konfirmasi password baru tidak cocok", isError = true)
                return
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val res = repository.gantiPassword(passwordLama, passwordBaru)
            res.fold(
                onSuccess = { user ->
                    _uiState.update { it.copy(isSubmitting = false, currentUser = user) }
                    tampilkanPesan("Password berhasil diubah dengan aman")
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isSubmitting = false) }
                    tampilkanPesan(err.message ?: "Gagal mengubah password", isError = true)
                }
            )
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDarkMode(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setNotificationsEnabled(enabled) }
    }

    fun setReminder24hEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setReminder24hEnabled(enabled) }
    }

    fun setReminder1hEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setReminder1hEnabled(enabled) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setSoundEnabled(enabled) }
    }

    // Tombol uji notifikasi di Pengaturan buat ngetes langsung di HP saat demo ke dosen
    fun kirimTesNotifikasi() {
        val settings = _uiState.value.settings
        if (!DeadlineNotificationHelper.hasNotificationPermission(appContext)) {
            tampilkanPesan("Izin notifikasi belum aktif di perangkat Anda", isError = true)
            return
        }
        DeadlineNotificationHelper.showNotification(
            context = appContext,
            noteId = 99999L,
            judul = "Contoh Pengingat APLIKASIKU",
            deadlineText = "Hari ini",
            isUrgent1h = true,
            soundEnabled = settings.soundEnabled
        )
        tampilkanPesan("Notifikasi uji coba dikirim!")
    }
}
