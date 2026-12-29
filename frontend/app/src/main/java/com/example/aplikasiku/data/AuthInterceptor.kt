package com.example.aplikasiku.data

import com.example.aplikasiku.security.TokenManager
import okhttp3.Interceptor
import okhttp3.Response

/**
 * AuthInterceptor.kt
 *
 * Interceptor ini ibarat "satpam keluar" di OkHttp yang mencegat setiap request Retrofit
 * sebelum dikirim ke server Cloudflare Workers, lalu otomatis menyelipkan header:
 *   Authorization: Bearer <access_token>
 *
 * Endpoint publik seperti login, register, dan refresh dikecualikan karena memang belum butuh Access Token.
 */
class AuthInterceptor(
    private val tokenManager: TokenManager
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath

        val isPublicAuthEndpoint = path.endsWith("/auth/login") ||
            path.endsWith("/auth/register") ||
            path.endsWith("/auth/refresh")

        val builder = original.newBuilder()
        if (!isPublicAuthEndpoint) {
            val token = tokenManager.getAccessToken()
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
        }
        return chain.proceed(builder.build())
    }
}
