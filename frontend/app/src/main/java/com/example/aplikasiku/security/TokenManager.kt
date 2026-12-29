package com.example.aplikasiku.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.aplikasiku.data.UserProfile
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * TokenManager.kt
 *
 * File ini ibarat "brankas rahasia" di HP Android buat nyimpan Access Token, Refresh Token,
 * dan info profil singkat setelah user berhasil login atau register.
 *
 * Kenapa kita nggak pakai SharedPreferences biasa?
 * - SharedPreferences biasa nyimpan data sebagai file XML polos (plaintext), jadi kalau HP
 *   di-root atau dicek lewat Device Explorer bisa langsung kebaca.
 * - Dengan EncryptedSharedPreferences:
 *   1. Kunci utama (MasterKey) dikunci di Android Keystore System (chip keamanan perangkat).
 *   2. Nama key dienkripsi pakai AES256_SIV, dan isi value-nya dienkripsi pakai AES256_GCM.
 *
 * Cara kerja fitur Remember Me di sini:
 * - Kalau user centang "Remember Me", token disimpan ke brankas terenkripsi di disk,
 *   jadi pas aplikasi ditutup dan dibuka lagi user langsung masuk ke Beranda.
 * - Kalau user TIDAK centang "Remember Me", token cuma ditaruh di memori RAM selama aplikasi
 *   jalan. Begitu aplikasi ditutup total, sesi otomatis habis dan balik ke Login.
 * - Yang paling penting: password user SAMA SEKALI TIDAK disimpan di HP.
 */
class TokenManager private constructor(context: Context) {

    // Pakai applicationContext supaya nggak bikin memory leak saat dipakai di banyak layar
    private val appContext = context.applicationContext

    // Bikin kunci utama (MasterKey) AES256_GCM di Android Keystore
    private val masterKey: MasterKey = MasterKey.Builder(appContext)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    // File penyimpanan terenkripsi (kalau dibuka di Device Explorer isinya huruf acak)
    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        appContext,
        PREFS_FILE_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    // Penyimpanan sementara di RAM (dipakai waktu Remember Me = false, sekaligus cache cepat)
    @Volatile private var memAccessToken: String? = null
    @Volatile private var memRefreshToken: String? = null
    @Volatile private var memUser: UserProfile? = null
    @Volatile private var memRememberMe: Boolean = prefs.getBoolean(KEY_REMEMBER_ME, false)

    // Saluran event internal: kalau sesi kedaluwarsa total, ViewModel langsung lempar user ke Login
    private val _sessionExpiredEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val sessionExpiredEvents: SharedFlow<String> = _sessionExpiredEvents.asSharedFlow()

    // Simpan sesi setelah login / register / refresh token
    fun saveSession(
        accessToken: String,
        refreshToken: String,
        user: UserProfile,
        rememberMe: Boolean = memRememberMe
    ) {
        memAccessToken = accessToken
        memRefreshToken = refreshToken
        memUser = user
        memRememberMe = rememberMe

        if (rememberMe) {
            prefs.edit()
                .putBoolean(KEY_REMEMBER_ME, true)
                .putString(KEY_ACCESS_TOKEN, accessToken)
                .putString(KEY_REFRESH_TOKEN, refreshToken)
                .putLong(KEY_USER_ID, user.id)
                .putString(KEY_USERNAME, user.username)
                .putString(KEY_EMAIL, user.email)
                .putString(KEY_NAMA, user.nama)
                .apply()
        } else {
            // Kalau Remember Me tidak dicentang, pastikan penyimpanan disk bersih
            prefs.edit().clear().apply()
        }
    }

    // Perbarui cache profil (misal habis edit nama/username/email di halaman Pengaturan)
    fun updateCachedUser(user: UserProfile) {
        memUser = user
        if (memRememberMe) {
            prefs.edit()
                .putLong(KEY_USER_ID, user.id)
                .putString(KEY_USERNAME, user.username)
                .putString(KEY_EMAIL, user.email)
                .putString(KEY_NAMA, user.nama)
                .apply()
        }
    }

    fun isRememberMe(): Boolean = memRememberMe

    // Ambil Access Token buat disisipkan otomatis ke Header Authorization oleh AuthInterceptor
    fun getAccessToken(): String? {
        return memAccessToken ?: if (prefs.getBoolean(KEY_REMEMBER_ME, false)) {
            prefs.getString(KEY_ACCESS_TOKEN, null)?.also { memAccessToken = it }
        } else {
            null
        }
    }

    // Ambil Refresh Token (hanya dipakai TokenAuthenticator saat Access Token expired 401)
    fun getRefreshToken(): String? {
        return memRefreshToken ?: if (prefs.getBoolean(KEY_REMEMBER_ME, false)) {
            prefs.getString(KEY_REFRESH_TOKEN, null)?.also { memRefreshToken = it }
        } else {
            null
        }
    }

    // Cek cepat apakah user sedang dalam kondisi login
    fun isLoggedIn(): Boolean = !getAccessToken().isNullOrBlank()

    // Ambil data profil cadangan yang tersimpan lokal sambil nunggu sinkronisasi dari server
    fun getSavedUser(): UserProfile? {
        memUser?.let { return it }
        if (!prefs.getBoolean(KEY_REMEMBER_ME, false)) return null
        val id = prefs.getLong(KEY_USER_ID, -1L)
        val username = prefs.getString(KEY_USERNAME, null)
        val email = prefs.getString(KEY_EMAIL, null)
        val nama = prefs.getString(KEY_NAMA, null)
        if (id <= 0L || username.isNullOrBlank() || email.isNullOrBlank() || nama.isNullOrBlank()) {
            return null
        }
        return UserProfile(
            id = id,
            username = username,
            email = email,
            nama = nama
        ).also { memUser = it }
    }

    // Hapus seluruh sesi (memori + disk terenkripsi) saat user logout atau token benar-benar habis
    fun clearSession(alasanExpired: String? = null) {
        memAccessToken = null
        memRefreshToken = null
        memUser = null
        memRememberMe = false
        prefs.edit().clear().apply()
        if (!alasanExpired.isNullOrBlank()) {
            _sessionExpiredEvents.tryEmit(alasanExpired)
        }
    }

    companion object {
        const val PREFS_FILE_NAME = "secure_aplikasiku_auth_prefs"
        private const val KEY_REMEMBER_ME = "remember_me"
        private const val KEY_ACCESS_TOKEN = "jwt_access_token"
        private const val KEY_REFRESH_TOKEN = "jwt_refresh_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USERNAME = "user_username"
        private const val KEY_EMAIL = "user_email"
        private const val KEY_NAMA = "user_nama"

        // Pola Singleton biar seluruh komponen (Interceptor, Authenticator, Repository)
        // selalu pakai 1 objek TokenManager yang sama dan sinkron
        @Volatile
        private var INSTANCE: TokenManager? = null

        fun getInstance(context: Context): TokenManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TokenManager(context).also { INSTANCE = it }
            }
        }
    }
}
