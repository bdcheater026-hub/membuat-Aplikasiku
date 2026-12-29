package com.example.aplikasiku.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Models.kt
 *
 * Kumpulan data class (DTO / Data Transfer Object) untuk mengubah JSON dari backend
 * Cloudflare Workers menjadi objek Kotlin secara otomatis pakai `kotlinx.serialization`.
 * Anotasi `@SerialName` dipakai untuk mencocokkan penamaan snake_case dari database
 * PostgreSQL (contoh: `foto_base64`) dengan gaya camelCase Kotlin (`fotoBase64`).
 */

// ==================== MODEL USER & AUTENTIKASI ====================

@Serializable
data class UserProfile(
    val id: Long,
    val username: String,
    val email: String,
    val nama: String,
    @SerialName("foto_base64")
    val fotoBase64: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null
)

@Serializable
data class RegisterRequest(
    val nama: String,
    val username: String,
    val email: String,
    val password: String
)

@Serializable
data class LoginRequest(
    val identifier: String, // bisa diisi email atau username
    val password: String
)

@Serializable
data class RefreshTokenRequest(
    @SerialName("refresh_token")
    val refreshToken: String
)

@Serializable
data class LogoutRequest(
    @SerialName("refresh_token")
    val refreshToken: String
)

// Respon standar dari server setelah login, register, refresh token, atau ganti password
@Serializable
data class AuthResponse(
    @SerialName("access_token")
    val accessToken: String,
    @SerialName("refresh_token")
    val refreshToken: String,
    @SerialName("token_type")
    val tokenType: String = "Bearer",
    @SerialName("expires_in")
    val expiresIn: Long = 900L,
    val user: UserProfile
)

// Body PATCH profil: field yang null tidak akan dikirim sehingga bisa edit sebagian saja
@Serializable
data class UpdateProfilRequest(
    val nama: String? = null,
    val username: String? = null,
    val email: String? = null,
    @SerialName("foto_base64")
    val fotoBase64: String? = null
)

@Serializable
data class ChangePasswordRequest(
    @SerialName("password_lama")
    val passwordLama: String,
    @SerialName("password_baru")
    val passwordBaru: String
)

@Serializable
data class SuksesResponse(
    val sukses: Boolean = true,
    val pesan: String? = null
)

// Dipakai untuk membaca pesan error ramah pengguna dari JSON balasan server (400/401/403/409)
@Serializable
data class ErrorResponse(
    val error: String = "Terjadi kesalahan",
    val code: String? = null
)

// ==================== MODEL CATATAN HARIAN & DEADLINE ====================

// Tiga status tugas yang otomatis dihitung dari checkbox `selesai` dan waktu `deadline`
enum class StatusTugas(val label: String) {
    BELUM_SELESAI("Belum Selesai"),
    SELESAI("Selesai"),
    TERLAMBAT("Terlambat")
}

@Serializable
data class CatatanHarian(
    val id: Long,
    val judul: String,
    val deskripsi: String = "",
    @SerialName("tanggal_catatan")
    val tanggalCatatan: String,
    val deadline: String? = null,
    val selesai: Boolean = false,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class BuatCatatanRequest(
    val judul: String,
    val deskripsi: String = "",
    @SerialName("tanggal_catatan")
    val tanggalCatatan: String,
    val deadline: String? = null,
    val selesai: Boolean = false
)

@Serializable
data class UbahCatatanRequest(
    val judul: String? = null,
    val deskripsi: String? = null,
    @SerialName("tanggal_catatan")
    val tanggalCatatan: String? = null,
    val deadline: String? = null,
    val selesai: Boolean? = null
)

// ==================== MODEL PEMASUKAN & PENGELUARAN ====================

// Satu model bersama karena struktur Pemasukan dan Pengeluaran sama persis
@Serializable
data class TransaksiKeuangan(
    val id: Long,
    val nama: String,
    val nominal: Long,
    val kategori: String,
    val tanggal: String,
    val jam: String,
    val keterangan: String = "",
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class BuatTransaksiRequest(
    val nama: String,
    val nominal: Long,
    val kategori: String,
    val tanggal: String,
    val jam: String,
    val keterangan: String = ""
)

@Serializable
data class UbahTransaksiRequest(
    val nama: String? = null,
    val nominal: Long? = null,
    val kategori: String? = null,
    val tanggal: String? = null,
    val jam: String? = null,
    val keterangan: String? = null
)

// Daftar pilihan kategori bawaan yang tampil di dropdown dan filter chip
object KategoriKeuangan {
    val PEMASUKAN = listOf(
        "Gaji",
        "Bonus",
        "Bisnis",
        "Freelance",
        "Investasi",
        "Hadiah",
        "Lainnya"
    )

    val PENGELUARAN = listOf(
        "Makanan dan Minuman",
        "Transportasi",
        "Pendidikan",
        "Belanja",
        "Hiburan",
        "Kebutuhan Harian",
        "Lainnya"
    )
}
