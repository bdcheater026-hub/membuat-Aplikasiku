package com.example.aplikasiku.util

import com.example.aplikasiku.data.CatatanHarian
import com.example.aplikasiku.data.StatusTugas
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Formatters.kt
 *
 * Kumpulan fungsi bantu (utility) supaya format mata uang Rupiah (IDR), tanggal bahasa Indonesia,
 * sapaan waktu, serta perhitungan status & sisa waktu deadline konsisten di semua layar.
 */
private val LOCALE_ID = Locale.forLanguageTag("id-ID")

// Mengubah angka Long (misal 1500000) menjadi format Rupiah rapi ("Rp 1.500.000")
fun formatRupiah(nominal: Long): String {
    val formatter = NumberFormat.getNumberInstance(LOCALE_ID)
    val prefix = if (nominal < 0) "-Rp " else "Rp "
    return prefix + formatter.format(kotlin.math.abs(nominal))
}

// Versi singkat Rupiah (misal "Rp 1,5Jt" atau "Rp 250Rb") biar pas tampil di label grafik
fun formatRupiahRingkas(nominal: Long): String {
    val abs = kotlin.math.abs(nominal)
    val sign = if (nominal < 0) "-" else ""
    return when {
        abs >= 1_000_000_000 -> "${sign}Rp ${String.format(LOCALE_ID, "%.1fM", abs / 1_000_000_000.0)}"
        abs >= 1_000_000 -> "${sign}Rp ${String.format(LOCALE_ID, "%.1fJt", abs / 1_000_000.0)}"
        abs >= 1_000 -> "${sign}Rp ${abs / 1_000}Rb"
        else -> "${sign}Rp $abs"
    }
}

// Sapaan otomatis di header Dashboard mengikuti jam HP user
fun sapaanWaktu(): String {
    val jam = LocalTime.now().hour
    return when (jam) {
        in 4..10 -> "Selamat Pagi"
        in 11..14 -> "Selamat Siang"
        in 15..18 -> "Selamat Sore"
        else -> "Selamat Malam"
    }
}

// Format hari dan tanggal hari ini dalam bahasa Indonesia, contoh: "Selasa, 29 Desember 2026"
fun formatHariTanggalSekarang(): String {
    val fmt = DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", LOCALE_ID)
    return LocalDate.now().format(fmt)
}

fun tanggalHariIniIso(): String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)

fun jamSekarang(): String = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

// Ubah tanggal ISO "2026-12-29" menjadi tampilan ramah baca "29 Des 2026"
fun formatTanggalPendek(isoDate: String): String {
    return try {
        val date = LocalDate.parse(isoDate.take(10))
        date.format(DateTimeFormatter.ofPattern("dd MMM yyyy", LOCALE_ID))
    } catch (_: Exception) {
        isoDate
    }
}

// Parsing timestamp ISO-8601 dari database Supabase menjadi objek Instant Java Time
fun parseDeadlineInstant(deadlineIso: String?): Instant? {
    if (deadlineIso.isNullOrBlank()) return null
    return try {
        Instant.parse(deadlineIso)
    } catch (_: Exception) {
        try {
            java.time.OffsetDateTime.parse(deadlineIso).toInstant()
        } catch (_: Exception) {
            null
        }
    }
}

// Gabungkan pilihan DatePicker (YYYY-MM-DD) & TimePicker (HH:mm) jadi ISO-8601 UTC untuk dikirim ke server
fun buatDeadlineIso(tanggalIso: String, jamHHmm: String): String? {
    return try {
        val date = LocalDate.parse(tanggalIso)
        val time = LocalTime.parse(jamHHmm, DateTimeFormatter.ofPattern("HH:mm"))
        LocalDateTime.of(date, time).atZone(ZoneId.systemDefault()).toInstant().toString()
    } catch (_: Exception) {
        null
    }
}

// Pecah balik ISO deadline ke pasangan (tanggal, jam) zona waktu lokal HP buat isi form Edit Catatan
fun extractTanggalJamDeadline(deadlineIso: String?): Pair<String, String> {
    val inst = parseDeadlineInstant(deadlineIso) ?: return tanggalHariIniIso() to "23:59"
    val zdt = inst.atZone(ZoneId.systemDefault())
    val tgl = zdt.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
    val jam = zdt.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
    return tgl to jam
}

fun formatDeadlineTampilan(deadlineIso: String?): String {
    val inst = parseDeadlineInstant(deadlineIso) ?: return "Tanpa deadline"
    val zdt = inst.atZone(ZoneId.systemDefault())
    return zdt.format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", LOCALE_ID))
}

/**
 * Penentuan status tugas secara otomatis:
 * 1. Jika sudah dicentang selesai -> SELESAI
 * 2. Jika belum selesai & waktu sekarang sudah lewat deadline -> TERLAMBAT
 * 3. Selain itu -> BELUM_SELESAI
 */
fun hitungStatusTugas(catatan: CatatanHarian, nowMillis: Long = System.currentTimeMillis()): StatusTugas {
    if (catatan.selesai) return StatusTugas.SELESAI
    val deadlineInst = parseDeadlineInstant(catatan.deadline)
    if (deadlineInst != null && deadlineInst.toEpochMilli() < nowMillis) {
        return StatusTugas.TERLAMBAT
    }
    return StatusTugas.BELUM_SELESAI
}

// Hitung teks hitung mundur deadline, contoh: "2 jam 15 mnt lagi" atau "Terlambat 30 menit"
fun sisaWaktuDeadlineTeks(deadlineIso: String?, nowMillis: Long = System.currentTimeMillis()): String {
    val inst = parseDeadlineInstant(deadlineIso) ?: return "Tanpa deadline"
    val diffMs = inst.toEpochMilli() - nowMillis
    val absDuration = Duration.ofMillis(kotlin.math.abs(diffMs))
    val hari = absDuration.toDays()
    val jam = absDuration.toHours() % 24
    val menit = absDuration.toMinutes() % 60

    val teksDurasi = when {
        hari > 0 -> "${hari}h ${jam}j"
        jam > 0 -> "${jam} jam ${menit} mnt"
        menit > 0 -> "$menit menit"
        else -> "< 1 menit"
    }
    return if (diffMs < 0) "Terlambat $teksDurasi" else "$teksDurasi lagi"
}

// True kalau tugas belum selesai dan sisa waktunya <= 1 jam (prioritas tinggi)
fun isDeadlineMendesak1Jam(catatan: CatatanHarian, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (catatan.selesai) return false
    val inst = parseDeadlineInstant(catatan.deadline) ?: return false
    val diff = inst.toEpochMilli() - nowMillis
    return diff in 1..3_600_000L
}

// True kalau tugas belum selesai dan sisa waktunya <= 24 jam
fun isDeadlineDekat24Jam(catatan: CatatanHarian, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (catatan.selesai) return false
    val inst = parseDeadlineInstant(catatan.deadline) ?: return false
    val diff = inst.toEpochMilli() - nowMillis
    return diff in 1..86_400_000L
}
