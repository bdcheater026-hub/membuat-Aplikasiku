package com.example.aplikasiku.data

import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * ApiService.kt
 *
 * Interface Retrofit berisi daftar seluruh endpoint REST API yang ada di Cloudflare Workers.
 * Kita nggak perlu nulis `@Header("Authorization")` satu per satu di tiap fungsi karena
 * `AuthInterceptor.kt` sudah otomatis menempelkan `Authorization: Bearer <access_token>`.
 */
interface ApiService {

    // ---------------- AUTENTIKASI & PROFIL ----------------

    // Daftar akun baru -> password di-hash PBKDF2 di server, langsung balikin token sesi
    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse

    // Login pakai email atau username + password
    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    // Pakai `Call<AuthResponse>` (sinkron) karena dipanggil langsung oleh OkHttp TokenAuthenticator
    // pas server membalas HTTP 401 (Access Token habis)
    @POST("api/auth/refresh")
    fun refreshSync(@Body request: RefreshTokenRequest): Call<AuthResponse>

    // Logout: cabut Refresh Token di tabel `sesi_refresh` supaya tidak bisa dipakai lagi
    @POST("api/auth/logout")
    suspend fun logout(@Body request: LogoutRequest): SuksesResponse

    // Ambil data profil terbaru + foto profil Base64
    @GET("api/auth/profile")
    suspend fun ambilProfil(): UserProfile

    // Update nama, username, email, atau foto profil Base64
    @PATCH("api/auth/profile")
    suspend fun updateProfil(@Body request: UpdateProfilRequest): UserProfile

    // Ganti password dengan verifikasi password lama di server
    @POST("api/auth/change-password")
    suspend fun gantiPassword(@Body request: ChangePasswordRequest): AuthResponse

    // ---------------- CATATAN HARIAN ----------------

    @GET("api/catatan")
    suspend fun ambilCatatan(): List<CatatanHarian>

    @POST("api/catatan")
    suspend fun tambahCatatan(@Body request: BuatCatatanRequest): CatatanHarian

    @PATCH("api/catatan")
    suspend fun ubahCatatan(@Query("id") id: Long, @Body request: UbahCatatanRequest): CatatanHarian

    @DELETE("api/catatan")
    suspend fun hapusCatatan(@Query("id") id: Long): SuksesResponse

    // ---------------- CATATAN PEMASUKAN ----------------

    @GET("api/pemasukan")
    suspend fun ambilPemasukan(): List<TransaksiKeuangan>

    @POST("api/pemasukan")
    suspend fun tambahPemasukan(@Body request: BuatTransaksiRequest): TransaksiKeuangan

    @PATCH("api/pemasukan")
    suspend fun ubahPemasukan(@Query("id") id: Long, @Body request: UbahTransaksiRequest): TransaksiKeuangan

    @DELETE("api/pemasukan")
    suspend fun hapusPemasukan(@Query("id") id: Long): SuksesResponse

    // ---------------- CATATAN PENGELUARAN ----------------

    @GET("api/pengeluaran")
    suspend fun ambilPengeluaran(): List<TransaksiKeuangan>

    @POST("api/pengeluaran")
    suspend fun tambahPengeluaran(@Body request: BuatTransaksiRequest): TransaksiKeuangan

    @PATCH("api/pengeluaran")
    suspend fun ubahPengeluaran(@Query("id") id: Long, @Body request: UbahTransaksiRequest): TransaksiKeuangan

    @DELETE("api/pengeluaran")
    suspend fun hapusPengeluaran(@Query("id") id: Long): SuksesResponse
}
