package com.example.aplikasiku.data

import android.content.Context
import android.util.Log
import com.example.aplikasiku.BuildConfig
import com.example.aplikasiku.security.TokenManager
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

/**
 * AppRepository.kt
 *
 * Lapisan Repository (pola MVVM) yang jadi jembatan tunggal antara `AppViewModel`
 * dengan API Cloudflare Workers (`ApiService`) dan penyimpanan token (`TokenManager`).
 *
 * Keunggulan pakai Repository:
 * - ViewModel jadi bersih, nggak perlu tahu detail Retrofit / HTTP error code.
 * - Semua error jaringan (offline, timeout, HTTP 400/401/403/409) dibungkus rapi oleh `eksekusiAman`
 *   menjadi `Result<T>` dengan pesan bahasa Indonesia yang mudah dipahami user.
 * - Menerapkan Privacy by Design: log hanya aktif saat `BuildConfig.DEBUG` dan tidak pernah
 *   mencetak password, email, maupun isi token JWT ke Logcat (No Logcat Leak).
 */
class AppRepository(context: Context) {

    private val appContext = context.applicationContext
    private val tokenManager = TokenManager.getInstance(appContext)
    private val api = RetrofitClient.getApi(appContext)

    // Event saat Refresh Token ikut kedaluwarsa -> didengar ViewModel untuk balik ke Login
    val sessionExpiredEvents = tokenManager.sessionExpiredEvents

    fun isLoggedIn(): Boolean = tokenManager.isLoggedIn()
    fun getCachedUser(): UserProfile? = tokenManager.getSavedUser()

    // ==================== AUTENTIKASI & PROFIL ====================

    // Daftar akun baru -> setelah sukses langsung simpan sesi agar otomatis masuk ke Beranda
    suspend fun register(
        nama: String,
        username: String,
        email: String,
        password: String
    ): Result<UserProfile> = eksekusiAman {
        val res = api.register(
            RegisterRequest(
                nama = nama.trim(),
                username = username.trim(),
                email = email.trim(),
                password = password
            )
        )
        tokenManager.saveSession(
            accessToken = res.accessToken,
            refreshToken = res.refreshToken,
            user = res.user,
            rememberMe = true
        )
        logAman("Registrasi berhasil userId=${res.user.id}")
        res.user
    }

    // Login pakai email atau username + password, sambil meneruskan pilihan Remember Me
    suspend fun login(
        identifier: String,
        password: String,
        rememberMe: Boolean
    ): Result<UserProfile> = eksekusiAman {
        val res = api.login(
            LoginRequest(
                identifier = identifier.trim(),
                password = password
            )
        )
        tokenManager.saveSession(
            accessToken = res.accessToken,
            refreshToken = res.refreshToken,
            user = res.user,
            rememberMe = rememberMe
        )
        logAman("Login berhasil userId=${res.user.id} rememberMe=$rememberMe")
        res.user
    }

    // Ambil data profil terbaru dari server (termasuk foto profil Base64)
    suspend fun muatProfil(): Result<UserProfile> = eksekusiAman {
        val profil = api.ambilProfil()
        tokenManager.updateCachedUser(profil)
        profil
    }

    // Perbarui nama, username, email, atau foto profil ke tabel `pengguna` Supabase
    suspend fun updateProfil(
        nama: String? = null,
        username: String? = null,
        email: String? = null,
        fotoBase64: String? = null
    ): Result<UserProfile> = eksekusiAman {
        val profil = api.updateProfil(
            UpdateProfilRequest(
                nama = nama?.trim(),
                username = username?.trim(),
                email = email?.trim(),
                fotoBase64 = fotoBase64
            )
        )
        tokenManager.updateCachedUser(profil)
        logAman("Profil diperbarui userId=${profil.id}")
        profil
    }

    // Ubah password di server lalu simpan pasangan token baru agar HP ini tetap login
    suspend fun gantiPassword(passwordLama: String, passwordBaru: String): Result<UserProfile> = eksekusiAman {
        val res = api.gantiPassword(
            ChangePasswordRequest(
                passwordLama = passwordLama,
                passwordBaru = passwordBaru
            )
        )
        tokenManager.saveSession(
            accessToken = res.accessToken,
            refreshToken = res.refreshToken,
            user = res.user,
            rememberMe = tokenManager.isRememberMe()
        )
        logAman("Password berhasil diubah userId=${res.user.id}")
        res.user
    }

    // Logout aman: cabut Refresh Token di server dulu, lalu wajib hapus sesi lokal di blok finally
    suspend fun logout() {
        val refresh = tokenManager.getRefreshToken()
        try {
            if (!refresh.isNullOrBlank()) {
                api.logout(LogoutRequest(refresh))
            }
        } catch (_: Exception) {
            // Biarpun internet sedang mati, sesi di HP tetap harus dibersihkan
        } finally {
            tokenManager.clearSession()
            logAman("Logout selesai")
        }
    }

    // ==================== CRUD CATATAN HARIAN ====================

    suspend fun ambilCatatan(): Result<List<CatatanHarian>> = eksekusiAman { api.ambilCatatan() }

    suspend fun tambahCatatan(request: BuatCatatanRequest): Result<CatatanHarian> = eksekusiAman {
        api.tambahCatatan(request)
    }

    suspend fun ubahCatatan(id: Long, request: UbahCatatanRequest): Result<CatatanHarian> = eksekusiAman {
        api.ubahCatatan(id, request)
    }

    suspend fun hapusCatatan(id: Long): Result<Unit> = eksekusiAman { api.hapusCatatan(id) }

    // ==================== CRUD PEMASUKAN ====================

    suspend fun ambilPemasukan(): Result<List<TransaksiKeuangan>> = eksekusiAman { api.ambilPemasukan() }

    suspend fun tambahPemasukan(request: BuatTransaksiRequest): Result<TransaksiKeuangan> = eksekusiAman {
        api.tambahPemasukan(request)
    }

    suspend fun ubahPemasukan(id: Long, request: UbahTransaksiRequest): Result<TransaksiKeuangan> = eksekusiAman {
        api.ubahPemasukan(id, request)
    }

    suspend fun hapusPemasukan(id: Long): Result<Unit> = eksekusiAman { api.hapusPemasukan(id) }

    // ==================== CRUD PENGELUARAN ====================

    suspend fun ambilPengeluaran(): Result<List<TransaksiKeuangan>> = eksekusiAman { api.ambilPengeluaran() }

    suspend fun tambahPengeluaran(request: BuatTransaksiRequest): Result<TransaksiKeuangan> = eksekusiAman {
        api.tambahPengeluaran(request)
    }

    suspend fun ubahPengeluaran(id: Long, request: UbahTransaksiRequest): Result<TransaksiKeuangan> = eksekusiAman {
        api.ubahPengeluaran(id, request)
    }

    suspend fun hapusPengeluaran(id: Long): Result<Unit> = eksekusiAman { api.hapusPengeluaran(id) }

    // Logging aman khusus mode DEBUG (tanpa mencetak data sensitif)
    private fun logAman(pesan: String) {
        if (BuildConfig.DEBUG) {
            Log.d("APLIKASIKU_SAFE", pesan)
        }
    }

    // Pembungkus standar buat semua request API supaya error HTTP / jaringan tidak bikin aplikasi crash
    private suspend inline fun <T> eksekusiAman(blok: () -> T): Result<T> = try {
        Result.success(blok())
    } catch (e: CancellationException) {
        throw e // CancellationException coroutine wajib dilempar ulang
    } catch (e: IOException) {
        Result.failure(Exception("Tidak ada koneksi internet atau server tidak terjangkau."))
    } catch (e: HttpException) {
        // Ambil teks field `"error"` dari JSON balasan Cloudflare Workers
        val pesanServer = try {
            e.response()?.errorBody()?.string()?.let {
                RetrofitClient.json.decodeFromString<ErrorResponse>(it).error
            }
        } catch (_: Exception) {
            null
        }
        val teks = pesanServer?.takeIf { it.isNotBlank() } ?: "Kesalahan server (HTTP ${e.code()})"
        Result.failure(Exception(teks))
    } catch (e: Exception) {
        Result.failure(Exception(e.message ?: "Terjadi kesalahan tidak terduga"))
    }
}
