package com.example.aplikasiku.data

import com.example.aplikasiku.BuildConfig

/**
 * ApiConfig.kt
 *
 * Tempat mengambil alamat server backend Cloudflare Workers (`BASE_URL`).
 * Alamat ini dibaca otomatis dari file `local.properties` lewat `BuildConfig.API_BASE_URL`
 * supaya tidak hardcode langsung di kode Kotlin dan gampang diganti antara server lokal & live.
 */
object ApiConfig {
    val BASE_URL: String = BuildConfig.API_BASE_URL
}
