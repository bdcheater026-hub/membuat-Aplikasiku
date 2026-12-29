package com.example.aplikasiku.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream

/**
 * FotoHelper.kt
 *
 * Kumpulan fungsi bantu buat mengolah foto profil pengguna dari Kamera maupun Galeri HP:
 * 1. Mengecilkan resolusi foto (maksimal 480 px) dan kompres JPEG kualitas 70% supaya ukurannya
 *    ringan (~20-60 KB) saat dikirim ke Cloudflare Workers & disimpan ke kolom `foto_base64` Supabase.
 * 2. Mengubah balik teks Base64 dari Supabase menjadi `ImageBitmap` agar langsung bisa
 *    ditampilkan di komponen `Image(...)` Jetpack Compose.
 */
fun bitmapKeBase64Jpeg(bitmap: Bitmap, maxDimensi: Int = 480, kualitas: Int = 70): String {
    val lebar = bitmap.width
    val tinggi = bitmap.height
    val skala = minOf(
        1f,
        maxDimensi.toFloat() / maxOf(lebar, tinggi).coerceAtLeast(1)
    )

    val bitmapKecil = if (skala < 1f) {
        Bitmap.createScaledBitmap(
            bitmap,
            (lebar * skala).toInt().coerceAtLeast(1),
            (tinggi * skala).toInt().coerceAtLeast(1),
            true
        )
    } else {
        bitmap
    }

    val output = ByteArrayOutputStream()
    bitmapKecil.compress(Bitmap.CompressFormat.JPEG, kualitas, output)
    return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
}

// Dipakai saat user memilih foto profil dari Galeri HP (Photo Picker menghasilkan Uri)
fun uriKeBase64Jpeg(context: Context, uri: Uri): String? {
    return try {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        val bitmap = stream.use { BitmapFactory.decodeStream(it) } ?: return null
        bitmapKeBase64Jpeg(bitmap)
    } catch (_: Exception) {
        null
    }
}

// Decode teks Base64 dari Supabase menjadi ImageBitmap siap tampil di avatar profil
fun base64KeImageBitmap(base64: String?): ImageBitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        val bersih = base64.substringAfter("base64,", base64)
        val bytes = Base64.decode(bersih, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
