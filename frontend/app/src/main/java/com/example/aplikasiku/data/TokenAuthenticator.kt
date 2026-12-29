package com.example.aplikasiku.data

import com.example.aplikasiku.security.TokenManager
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * TokenAuthenticator.kt
 *
 * File ini menangani kondisi saat Access Token (umur 15 menit) kedaluwarsa.
 * Begitu server balas HTTP 401 Unauthorized, OkHttp otomatis menjalankan fungsi `authenticate()`:
 * 1. Memastikan 401 bukan berasal dari endpoint login/register/refresh sendiri.
 * 2. Membatasi percobaan ulang maksimal 2x supaya tidak terjadi infinite loop.
 * 3. Mengunci proses dengan `synchronized(lock)` agar kalau ada beberapa request jalan bareng
 *    (misal muat profil, catatan, pemasukan, pengeluaran), cukup 1 kali saja hit `/api/auth/refresh`.
 * 4. Menukar Refresh Token -> simpan pasangan token baru -> ulangi request yang tadi gagal 401.
 * 5. Kalau Refresh Token ikut mati (> 7 hari / sudah dicabut), bersihkan sesi & kembali ke Login.
 */
class TokenAuthenticator(
    private val tokenManager: TokenManager,
    private val refreshApiProvider: () -> ApiService
) : Authenticator {

    // Kunci sinkronisasi biar proses refresh token tidak tabrakan antar thread paralel
    private val lock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        val path = response.request.url.encodedPath
        if (path.endsWith("/auth/login") ||
            path.endsWith("/auth/register") ||
            path.endsWith("/auth/refresh")
        ) {
            return null
        }

        // Cegah percobaan ulang tanpa henti
        if (hitungPercobaan(response) >= 2) {
            tokenManager.clearSession("Sesi kedaluwarsa, silakan login ulang.")
            return null
        }

        synchronized(lock) {
            val tokenSaatIni = tokenManager.getAccessToken()
            val tokenRequestGagal = response.request.header("Authorization")
                ?.removePrefix("Bearer ")
                ?.trim()

            // Kalau thread lain barusan selesai refresh duluan, tinggal langsung pakai token barunya
            if (!tokenSaatIni.isNullOrBlank() && tokenSaatIni != tokenRequestGagal) {
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $tokenSaatIni")
                    .build()
            }

            val refreshToken = tokenManager.getRefreshToken()
            if (refreshToken.isNullOrBlank()) {
                tokenManager.clearSession("Sesi login berakhir, silakan masuk kembali.")
                return null
            }

            return try {
                // Tukar Refresh Token secara sinkron di background thread OkHttp
                val refreshRes = refreshApiProvider()
                    .refreshSync(RefreshTokenRequest(refreshToken))
                    .execute()
                val sesiBaru = refreshRes.body()

                if (refreshRes.isSuccessful && sesiBaru != null) {
                    // Simpan token baru hasil rotasi sambil mempertahankan status Remember Me user
                    tokenManager.saveSession(
                        accessToken = sesiBaru.accessToken,
                        refreshToken = sesiBaru.refreshToken,
                        user = sesiBaru.user,
                        rememberMe = tokenManager.isRememberMe()
                    )
                    // Kirim ulang request asli dengan Access Token yang baru
                    response.request.newBuilder()
                        .header("Authorization", "Bearer ${sesiBaru.accessToken}")
                        .build()
                } else {
                    tokenManager.clearSession("Sesi telah berakhir. Silakan login kembali.")
                    null
                }
            } catch (_: Exception) {
                // Kalau gagal karena sinyal internet putus sementara, jangan langsung logout user
                null
            }
        }
    }

    // Hitung sudah berapa kali request ini diulang berturut-turut
    private fun hitungPercobaan(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
