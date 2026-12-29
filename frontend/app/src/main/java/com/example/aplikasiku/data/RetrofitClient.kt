package com.example.aplikasiku.data

import android.content.Context
import com.example.aplikasiku.security.TokenManager
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * RetrofitClient.kt
 *
 * File ini bertugas merakit "mesin jaringan" (OkHttp + Retrofit) untuk komunikasi
 * antara aplikasi Android dengan backend Cloudflare Workers.
 *
 * Sengaja dibuat 2 OkHttpClient terpisah:
 * 1. `plainOkHttp` (`refreshOnlyApi`): client polos TANPA TokenAuthenticator, khusus dipakai
 *    untuk memanggil `/api/auth/refresh` supaya nggak memicu 401 muter-muter.
 * 2. `authenticatedApi`: client utama yang dipasangi `AuthInterceptor` & `TokenAuthenticator`.
 */
object RetrofitClient {

    // Konfigurasi parser JSON biar fleksibel dan aman dari field tambahan server
    val json = Json {
        ignoreUnknownKeys = true // kalau server nambah field baru, aplikasi nggak langsung crash
        coerceInputValues = true // kalau field dapat null dari JSON, otomatis pakai nilai default
        explicitNulls = false    // field null nggak ikut dikirim di body JSON (penting buat PATCH)
    }

    // Client polos khusus refresh token
    private val plainOkHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val refreshOnlyApi: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(ApiConfig.BASE_URL)
            .client(plainOkHttp)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ApiService::class.java)
    }

    // Singleton instance ApiService utama biar hemat memori dan koneksi HTTP tetap reuse
    @Volatile
    private var authenticatedApi: ApiService? = null

    fun getApi(context: Context): ApiService {
        return authenticatedApi ?: synchronized(this) {
            authenticatedApi ?: buildAuthenticatedApi(context.applicationContext).also {
                authenticatedApi = it
            }
        }
    }

    private fun buildAuthenticatedApi(appContext: Context): ApiService {
        val tokenManager = TokenManager.getInstance(appContext)
        val okHttp = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenManager))
            .authenticator(TokenAuthenticator(tokenManager) { refreshOnlyApi })
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(ApiConfig.BASE_URL)
            .client(okHttp)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ApiService::class.java)
    }
}
