package com.example.aplikasiku.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aplikasiku.data.CatatanHarian
import com.example.aplikasiku.data.StatusTugas
import com.example.aplikasiku.data.TransaksiKeuangan
import com.example.aplikasiku.data.UserProfile
import com.example.aplikasiku.ui.MenuNavigasi
import com.example.aplikasiku.ui.components.ChartBarPoint
import com.example.aplikasiku.ui.components.KeuanganBarChart
import com.example.aplikasiku.ui.components.StatusTugasBadge
import com.example.aplikasiku.ui.components.UrgentBadge
import com.example.aplikasiku.ui.theme.AmberOrange
import com.example.aplikasiku.ui.theme.BlueDeep
import com.example.aplikasiku.ui.theme.BluePrimary
import com.example.aplikasiku.ui.theme.EmeraldGreen
import com.example.aplikasiku.ui.theme.RoseRed
import com.example.aplikasiku.util.formatDeadlineTampilan
import com.example.aplikasiku.util.formatHariTanggalSekarang
import com.example.aplikasiku.util.formatRupiah
import com.example.aplikasiku.util.hitungStatusTugas
import com.example.aplikasiku.util.isDeadlineDekat24Jam
import com.example.aplikasiku.util.isDeadlineMendesak1Jam
import com.example.aplikasiku.util.parseDeadlineInstant
import com.example.aplikasiku.util.sapaanWaktu
import com.example.aplikasiku.util.sisaWaktuDeadlineTeks
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * DashboardScreen.kt
 *
 * Halaman Beranda / Dashboard utama APLIKASIKU.
 * Semua angka ringkasan dihitung otomatis dari state data Supabase secara reaktif:
 * 1. Banner sapaan user + hari & tanggal hari ini + saldo (selisih pemasukan & pengeluaran bulan ini)
 * 2. Ringkasan produktivitas: Total Catatan Harian, Tugas Selesai, Tugas Belum Selesai
 * 3. Ringkasan keuangan bulan ini: Total Pemasukan & Total Pengeluaran
 * 4. Grafik batang perbandingan Pemasukan vs Pengeluaran (bisa pindah tampilan 6 Bulan / 7 Hari)
 * 5. Daftar 5 Deadline Terdekat yang belum selesai lengkap dengan checkbox cepat
 */
@Composable
fun DashboardScreen(
    user: UserProfile?,
    catatanList: List<CatatanHarian>,
    pemasukanList: List<TransaksiKeuangan>,
    pengeluaranList: List<TransaksiKeuangan>,
    isLoading: Boolean,
    nowMillis: Long,
    onRefresh: () -> Unit,
    onToggleSelesai: (CatatanHarian) -> Unit,
    onNavigate: (MenuNavigasi) -> Unit
) {
    val today = remember { LocalDate.now() }
    val currentYm = remember(today) { YearMonth.from(today) }
    var chartModeBulanan by remember { mutableStateOf(true) }

    // Hitung statistik catatan harian
    val totalCatatan = catatanList.size
    val tugasSelesai = remember(catatanList) { catatanList.count { it.selesai } }
    val tugasBelumSelesai = remember(catatanList) { catatanList.count { !it.selesai } }

    // Hitung pemasukan, pengeluaran, dan saldo (selisih) khusus bulan berjalan
    val totalPemasukanBulanIni = remember(pemasukanList, currentYm) {
        pemasukanList.filter { isInYearMonth(it.tanggal, currentYm) }.sumOf { it.nominal }
    }
    val totalPengeluaranBulanIni = remember(pengeluaranList, currentYm) {
        pengeluaranList.filter { isInYearMonth(it.tanggal, currentYm) }.sumOf { it.nominal }
    }
    val saldoBulanIni = totalPemasukanBulanIni - totalPengeluaranBulanIni

    // Siapkan titik data grafik (6 bulan terakhir atau 7 hari terakhir)
    val chartPoints = remember(pemasukanList, pengeluaranList, chartModeBulanan, today) {
        if (chartModeBulanan) {
            val fmt = DateTimeFormatter.ofPattern("MMM", Locale.forLanguageTag("id-ID"))
            (5 downTo 0).map { offset ->
                val ym = currentYm.minusMonths(offset.toLong())
                ChartBarPoint(
                    label = ym.atDay(1).format(fmt),
                    pemasukan = pemasukanList.filter { isInYearMonth(it.tanggal, ym) }.sumOf { it.nominal },
                    pengeluaran = pengeluaranList.filter { isInYearMonth(it.tanggal, ym) }.sumOf { it.nominal }
                )
            }
        } else {
            val fmt = DateTimeFormatter.ofPattern("dd/MM", Locale.forLanguageTag("id-ID"))
            (6 downTo 0).map { offset ->
                val day = today.minusDays(offset.toLong())
                val iso = day.toString()
                ChartBarPoint(
                    label = day.format(fmt),
                    pemasukan = pemasukanList.filter { it.tanggal.startsWith(iso) }.sumOf { it.nominal },
                    pengeluaran = pengeluaranList.filter { it.tanggal.startsWith(iso) }.sumOf { it.nominal }
                )
            }
        }
    }

    // Ambil 5 tugas belum selesai yang deadline-nya paling dekat (atau sudah terlambat)
    val deadlineTerdekat = remember(catatanList, nowMillis) {
        catatanList
            .filter { !it.selesai && parseDeadlineInstant(it.deadline) != null }
            .sortedBy { parseDeadlineInstant(it.deadline)?.toEpochMilli() ?: Long.MAX_VALUE }
            .take(5)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isLoading) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }

        // 1. Banner Sapaan + Hari & Tanggal + Kartu Saldo Bulan Ini
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(colors = listOf(BlueDeep, BluePrimary)))
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${sapaanWaktu()}, ${user?.nama?.substringBefore(" ") ?: "Pengguna"}",
                                color = Color.White,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = formatHariTanggalSekarang(),
                                    color = Color.White.copy(alpha = 0.88f),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang data", tint = Color.White)
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Saldo Bulan Ini (Selisih)",
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = formatRupiah(saldoBulanIni),
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // 2. Ringkasan Tugas (Total Catatan, Tugas Selesai, Tugas Belum Selesai)
        item {
            Text(
                text = "Ringkasan Produktivitas",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniStatCard(
                    title = "Total Catatan",
                    value = "$totalCatatan",
                    icon = Icons.Rounded.Description,
                    accent = BluePrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(MenuNavigasi.CATATAN_HARIAN) }
                )
                MiniStatCard(
                    title = "Selesai",
                    value = "$tugasSelesai",
                    icon = Icons.Rounded.CheckCircle,
                    accent = EmeraldGreen,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(MenuNavigasi.CATATAN_HARIAN) }
                )
                MiniStatCard(
                    title = "Belum Selesai",
                    value = "$tugasBelumSelesai",
                    icon = Icons.Rounded.PendingActions,
                    accent = AmberOrange,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(MenuNavigasi.CATATAN_HARIAN) }
                )
            }
        }

        // 3. Ringkasan Pemasukan & Pengeluaran Bulan Ini
        item {
            Text(
                text = "Keuangan Bulan Ini",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FinanceSummaryCard(
                    title = "Pemasukan",
                    amount = formatRupiah(totalPemasukanBulanIni),
                    icon = Icons.Rounded.ArrowDownward,
                    accent = EmeraldGreen,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(MenuNavigasi.PEMASUKAN) }
                )
                FinanceSummaryCard(
                    title = "Pengeluaran",
                    amount = formatRupiah(totalPengeluaranBulanIni),
                    icon = Icons.Rounded.ArrowUpward,
                    accent = RoseRed,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(MenuNavigasi.PENGELUARAN) }
                )
            }
        }

        // 4. Grafik Perkembangan Pemasukan & Pengeluaran
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Grafik Keuangan", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (chartModeBulanan) "Perbandingan 6 bulan terakhir" else "Perbandingan 7 hari terakhir",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = chartModeBulanan,
                                onClick = { chartModeBulanan = true },
                                label = { Text("Bulan", fontSize = 12.sp) }
                            )
                            FilterChip(
                                selected = !chartModeBulanan,
                                onClick = { chartModeBulanan = false },
                                label = { Text("7 Hari", fontSize = 12.sp) }
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    KeuanganBarChart(points = chartPoints)
                }
            }
        }

        // 5. Daftar Deadline Terdekat (bisa langsung dicentang selesai dari Beranda)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Deadline Terdekat", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = { onNavigate(MenuNavigasi.CATATAN_HARIAN) }) {
                            Text("Lihat Semua")
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    if (deadlineTerdekat.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Belum ada deadline mendesak. Tambahkan catatan harian untuk memulai!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            deadlineTerdekat.forEach { catatan ->
                                val status = hitungStatusTugas(catatan, nowMillis)
                                val urgent1h = isDeadlineMendesak1Jam(catatan, nowMillis)
                                val near24h = isDeadlineDekat24Jam(catatan, nowMillis)

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = catatan.selesai,
                                            onCheckedChange = { onToggleSelesai(catatan) }
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = catatan.judul,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = formatDeadlineTampilan(catatan.deadline),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                StatusTugasBadge(status)
                                                if (urgent1h) {
                                                    UrgentBadge("< 1 Jam", isCritical = true)
                                                } else if (near24h) {
                                                    UrgentBadge(sisaWaktuDeadlineTeks(catatan.deadline, nowMillis), isCritical = false)
                                                } else if (status == StatusTugas.TERLAMBAT) {
                                                    UrgentBadge(sisaWaktuDeadlineTeks(catatan.deadline, nowMillis), isCritical = true)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MiniStatCard(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FinanceSummaryCard(
    title: String,
    amount: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// Helper cek apakah tanggal transaksi (YYYY-MM-DD) berada pada bulan & tahun tertentu
private fun isInYearMonth(isoDate: String, ym: YearMonth): Boolean {
    return try {
        val d = LocalDate.parse(isoDate.take(10))
        d.year == ym.year && d.monthValue == ym.monthValue
    } catch (_: Exception) {
        false
    }
}
