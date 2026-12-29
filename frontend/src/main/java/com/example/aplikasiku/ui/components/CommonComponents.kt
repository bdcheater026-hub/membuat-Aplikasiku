package com.example.aplikasiku.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.aplikasiku.data.CatatanHarian
import com.example.aplikasiku.data.StatusTugas
import com.example.aplikasiku.data.UserProfile
import com.example.aplikasiku.ui.theme.AmberDark
import com.example.aplikasiku.ui.theme.AmberOrange
import com.example.aplikasiku.ui.theme.AmberSoft
import com.example.aplikasiku.ui.theme.BlueDeep
import com.example.aplikasiku.ui.theme.BlueLight
import com.example.aplikasiku.ui.theme.BluePrimary
import com.example.aplikasiku.ui.theme.EmeraldDark
import com.example.aplikasiku.ui.theme.EmeraldGreen
import com.example.aplikasiku.ui.theme.EmeraldSoft
import com.example.aplikasiku.ui.theme.RoseDark
import com.example.aplikasiku.ui.theme.RoseRed
import com.example.aplikasiku.ui.theme.RoseSoft
import com.example.aplikasiku.util.base64KeImageBitmap
import com.example.aplikasiku.util.formatDeadlineTampilan
import com.example.aplikasiku.util.formatRupiahRingkas
import com.example.aplikasiku.util.hitungStatusTugas
import com.example.aplikasiku.util.isDeadlineMendesak1Jam
import com.example.aplikasiku.util.sisaWaktuDeadlineTeks
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

/**
 * CommonComponents.kt
 *
 * Kumpulan komponen UI reusable (bisa dipakai ulang di banyak halaman):
 * - `AppLogoMark`        : ikon logo biru gradasi APLIKASIKU
 * - `UserAvatar`         : foto profil bulat (otomatis fallback ke inisial nama kalau belum ada foto)
 * - `StatusTugasBadge`   : label pill warna untuk Selesai / Belum Selesai / Terlambat
 * - `KeuanganBarChart`   : grafik batang sederhana berbasis Compose Canvas (tanpa library pihak ketiga)
 * - `showNativeDatePicker` & `showNativeTimePicker`: pemilih tanggal & jam bawaan Android
 * - `ProfileDetailDialog` & `NotificationsDialog`  : popup profil & daftar pengingat deadline
 */

@Composable
fun AppLogoMark(
    size: Dp = 36.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(colors = listOf(BluePrimary, BlueDeep))),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.TaskAlt,
            contentDescription = "Logo APLIKASIKU",
            tint = Color.White,
            modifier = Modifier.size(size * 0.6f)
        )
    }
}

@Composable
fun UserAvatar(
    nama: String,
    fotoBase64: String?,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    // Decode foto Base64 di-cache pakai `remember` biar nggak decode ulang tiap recomposition
    val bitmap = remember(fotoBase64) { base64KeImageBitmap(fotoBase64) }
    val inisial = remember(nama) {
        nama.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "U" }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(colors = listOf(BlueLight, BlueDeep)))
            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Foto Profil",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = inisial,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp
            )
        }
    }
}

@Composable
fun StatusTugasBadge(status: StatusTugas) {
    val (bg, fg) = when (status) {
        StatusTugas.SELESAI -> EmeraldSoft to EmeraldDark
        StatusTugas.TERLAMBAT -> RoseSoft to RoseDark
        StatusTugas.BELUM_SELESAI -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(color = bg, shape = RoundedCornerShape(999.dp)) {
        Text(
            text = status.label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun UrgentBadge(text: String, isCritical: Boolean) {
    Surface(
        color = if (isCritical) RoseSoft else AmberSoft,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            color = if (isCritical) RoseDark else AmberDark,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

// Model titik data untuk 1 kelompok batang grafik (label periode + nominal pemasukan & pengeluaran)
data class ChartBarPoint(
    val label: String,
    val pemasukan: Long,
    val pengeluaran: Long
)

// Grafik batang sederhana menggunakan Canvas bawaan Jetpack Compose (ringan & responsif)
@Composable
fun KeuanganBarChart(
    points: List<ChartBarPoint>,
    modifier: Modifier = Modifier
) {
    val maxVal = remember(points) {
        points.maxOfOrNull { maxOf(it.pemasukan, it.pengeluaran) }?.coerceAtLeast(1L) ?: 1L
    }
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        // Legenda warna biru (Pemasukan) dan merah (Pengeluaran)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(BluePrimary))
                Spacer(Modifier.width(6.dp))
                Text("Pemasukan", style = MaterialTheme.typography.labelMedium, color = labelColor)
                Spacer(Modifier.width(14.dp))
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(RoseRed))
                Spacer(Modifier.width(6.dp))
                Text("Pengeluaran", style = MaterialTheme.typography.labelMedium, color = labelColor)
            }
            Text(
                text = "Maks: ${formatRupiahRingkas(maxVal)}",
                style = MaterialTheme.typography.labelMedium,
                color = labelColor
            )
        }

        Spacer(Modifier.height(14.dp))

        // Menggambar garis grid horizontal dan pasangan batang bulat untuk tiap bulan/hari
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val w = size.width
            val h = size.height
            val lines = 3
            for (i in 0..lines) {
                val y = h * i / lines
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (points.isEmpty()) return@Canvas
            val groupWidth = w / points.size
            val barWidth = (groupWidth * 0.28f).coerceIn(8.dp.toPx(), 20.dp.toPx())
            val gap = 4.dp.toPx()

            points.forEachIndexed { index, pt ->
                val centerX = groupWidth * index + groupWidth / 2f
                val hIn = (pt.pemasukan.toFloat() / maxVal.toFloat()) * (h - 8.dp.toPx())
                val hOut = (pt.pengeluaran.toFloat() / maxVal.toFloat()) * (h - 8.dp.toPx())

                if (hIn > 0f) {
                    val barH = hIn.coerceAtLeast(4.dp.toPx())
                    drawRoundRect(
                        color = BluePrimary,
                        topLeft = Offset(centerX - barWidth - gap / 2f, h - barH),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
                if (hOut > 0f) {
                    val barH = hOut.coerceAtLeast(4.dp.toPx())
                    drawRoundRect(
                        color = RoseRed,
                        topLeft = Offset(centerX + gap / 2f, h - barH),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Label sumbu X (nama bulan / tanggal)
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

// Helper pemanggil DatePicker bawaan Android (hasil diformat YYYY-MM-DD)
fun showNativeDatePicker(
    context: Context,
    initialIsoDate: String,
    onSelected: (String) -> Unit
) {
    val date = try {
        LocalDate.parse(initialIsoDate.take(10))
    } catch (_: Exception) {
        LocalDate.now()
    }
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val formatted = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
            onSelected(formatted)
        },
        date.year,
        date.monthValue - 1,
        date.dayOfMonth
    ).show()
}

// Helper pemanggil TimePicker 24-jam bawaan Android (hasil diformat HH:mm)
fun showNativeTimePicker(
    context: Context,
    initialHHmm: String,
    onSelected: (String) -> Unit
) {
    val time = try {
        val parts = initialHHmm.split(":")
        LocalTime.of(parts[0].toInt(), parts[1].toInt())
    } catch (_: Exception) {
        LocalTime.now()
    }
    TimePickerDialog(
        context,
        { _, hourOfDay, minute ->
            val formatted = String.format(Locale.US, "%02d:%02d", hourOfDay, minute)
            onSelected(formatted)
        },
        time.hour,
        time.minute,
        true
    ).show()
}

// Dialog kartu detail profil saat user klik "Lihat Profil" di pojok kanan atas
@Composable
fun ProfileDetailDialog(
    user: UserProfile,
    totalCatatan: Int,
    tugasSelesai: Int,
    onDismiss: () -> Unit,
    onEditProfil: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Profil Pengguna", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                    }
                }
                Spacer(Modifier.height(12.dp))
                UserAvatar(nama = user.nama, fotoBase64 = user.fotoBase64, size = 84.dp)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = user.nama,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "@${user.username}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(16.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Email, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(user.email, style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Username: ${user.username}", style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = EmeraldGreen, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("$tugasSelesai dari $totalCatatan tugas selesai", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Tutup")
                    }
                    Button(onClick = onEditProfil, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit Profil")
                    }
                }
            }
        }
    }
}

// Dialog panel notifikasi saat user klik ikon lonceng di header Dashboard
@Composable
fun NotificationsDialog(
    alertNotes: List<CatatanHarian>,
    nowMillis: Long,
    notificationsEnabled: Boolean,
    onDismiss: () -> Unit,
    onToggleSelesai: (CatatanHarian) -> Unit,
    onOpenSettings: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Pengingat Deadline", style = MaterialTheme.typography.titleLarge)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                    }
                }

                if (!notificationsEnabled) {
                    Surface(
                        color = AmberSoft,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = "Notifikasi sedang dinonaktifkan di Pengaturan.",
                            color = AmberDark,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                if (alertNotes.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldGreen,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Semua Aman!", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tidak ada deadline mendesak (< 24 jam) atau tugas terlambat.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        alertNotes.take(6).forEach { note ->
                            val status = hitungStatusTugas(note, nowMillis)
                            val isUrgent1h = isDeadlineMendesak1Jam(note, nowMillis)
                            val isLate = status == StatusTugas.TERLAMBAT

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isLate || isUrgent1h) Icons.Rounded.Warning else Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = if (isLate || isUrgent1h) RoseRed else AmberOrange,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = note.judul,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${formatDeadlineTampilan(note.deadline)} • ${sisaWaktuDeadlineTeks(note.deadline, nowMillis)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isLate || isUrgent1h) RoseRed else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Checkbox(
                                        checked = note.selesai,
                                        onCheckedChange = { onToggleSelesai(note) }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(onClick = onOpenSettings) {
                        Text("Atur Notifikasi")
                    }
                    Button(onClick = onDismiss) {
                        Text("Tutup")
                    }
                }
            }
        }
    }
}
