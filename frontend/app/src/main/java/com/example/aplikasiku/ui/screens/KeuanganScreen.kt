package com.example.aplikasiku.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.aplikasiku.data.KategoriKeuangan
import com.example.aplikasiku.data.TransaksiKeuangan
import com.example.aplikasiku.ui.components.showNativeDatePicker
import com.example.aplikasiku.ui.components.showNativeTimePicker
import com.example.aplikasiku.ui.theme.BluePrimary
import com.example.aplikasiku.ui.theme.EmeraldGreen
import com.example.aplikasiku.ui.theme.RoseRed
import com.example.aplikasiku.util.formatRupiah
import com.example.aplikasiku.util.formatTanggalPendek
import com.example.aplikasiku.util.jamSekarang
import com.example.aplikasiku.util.tanggalHariIniIso
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * KeuanganScreen.kt
 *
 * Satu halaman serbaguna yang dipakai untuk **Catatan Pemasukan** (`isPemasukan = true`)
 * maupun **Catatan Pengeluaran** (`isPemasukan = false`) agar kodenya rapi dan konsisten.
 *
 * Fitur di halaman ini:
 * - Ringkasan total **Harian**, **Mingguan** (Senin-Minggu berjalan), dan **Bulanan** dalam Rupiah (IDR)
 * - Filter berdasarkan kategori (termasuk seluruh kategori pengeluaran: Makanan dan Minuman,
 *   Transportasi, Pendidikan, Belanja, Hiburan, Kebutuhan Harian, Lainnya)
 * - Daftar riwayat transaksi lengkap (nama, nominal, kategori, tanggal, jam, keterangan)
 * - Form Tambah, Edit, dan Hapus transaksi dengan DatePicker & TimePicker native
 */
@Composable
fun KeuanganScreen(
    isPemasukan: Boolean,
    items: List<TransaksiKeuangan>,
    isSubmitting: Boolean,
    onTambah: (nama: String, nominal: Long, kategori: String, tanggal: String, jam: String, keterangan: String, onDone: () -> Unit) -> Unit,
    onUbah: (id: Long, nama: String, nominal: Long, kategori: String, tanggal: String, jam: String, keterangan: String, onDone: () -> Unit) -> Unit,
    onHapus: (Long) -> Unit
) {
    val judulHalaman = if (isPemasukan) "Catatan Pemasukan" else "Catatan Pengeluaran"
    val subJudul = if (isPemasukan) "Catat seluruh sumber pemasukan Anda" else "Pantau seluruh pengeluaran harian Anda"
    val labelTombol = if (isPemasukan) "Tambah Pemasukan" else "Tambah Pengeluaran"
    val daftarKategori = if (isPemasukan) KategoriKeuangan.PEMASUKAN else KategoriKeuangan.PENGELUARAN
    val accentColor = if (isPemasukan) EmeraldGreen else RoseRed

    // Hitung rentang tanggal hari ini, minggu ini (Senin..Minggu), dan bulan ini
    val today = remember { LocalDate.now() }
    val startOfWeek = remember(today) { today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    val endOfWeek = remember(today) { today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)) }

    val totalHarian = remember(items, today) {
        items.filter { parseLocalDate(it.tanggal) == today }.sumOf { it.nominal }
    }
    val totalMingguan = remember(items, startOfWeek, endOfWeek) {
        items.filter {
            val d = parseLocalDate(it.tanggal)
            d != null && !d.isBefore(startOfWeek) && !d.isAfter(endOfWeek)
        }.sumOf { it.nominal }
    }
    val totalBulanan = remember(items, today) {
        items.filter {
            val d = parseLocalDate(it.tanggal)
            d != null && d.year == today.year && d.monthValue == today.monthValue
        }.sumOf { it.nominal }
    }

    var selectedKategori by remember { mutableStateOf<String?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<TransaksiKeuangan?>(null) }
    var deletingItem by remember { mutableStateOf<TransaksiKeuangan?>(null) }

    val filtered = remember(items, selectedKategori) {
        if (selectedKategori == null) items else items.filter { it.kategori.equals(selectedKategori, ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + tombol Tambah
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(judulHalaman, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            subJudul,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            editingItem = null
                            showFormDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BluePrimary)
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tambah")
                    }
                }
            }

            // 3 Kartu Ringkasan: Harian, Mingguan, Bulanan
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PeriodeStatCard("Hari Ini", totalHarian, accentColor, Modifier.weight(1f))
                    PeriodeStatCard("Minggu Ini", totalMingguan, accentColor, Modifier.weight(1f))
                    PeriodeStatCard("Bulan Ini", totalBulanan, accentColor, Modifier.weight(1f))
                }
            }

            // Chip filter kategori (bisa di-scroll menyamping)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedKategori == null,
                        onClick = { selectedKategori = null },
                        label = { Text("Semua (${items.size})") }
                    )
                    daftarKategori.forEach { kat ->
                        FilterChip(
                            selected = selectedKategori == kat,
                            onClick = { selectedKategori = if (selectedKategori == kat) null else kat },
                            label = { Text(kat) }
                        )
                    }
                }
            }

            // Daftar riwayat transaksi
            if (filtered.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (isPemasukan) "Belum ada data pemasukan" else "Belum ada data pengeluaran",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Tekan \"$labelTombol\" untuk mulai mencatat transaksi.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { trx ->
                    TransaksiCardItem(
                        trx = trx,
                        isPemasukan = isPemasukan,
                        accentColor = accentColor,
                        onEdit = {
                            editingItem = trx
                            showFormDialog = true
                        },
                        onDelete = { deletingItem = trx }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingItem = null
                showFormDialog = true
            },
            containerColor = BluePrimary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = labelTombol)
        }
    }

    // Dialog Tambah / Edit Transaksi
    if (showFormDialog) {
        TransaksiFormDialog(
            isPemasukan = isPemasukan,
            daftarKategori = daftarKategori,
            initial = editingItem,
            isSubmitting = isSubmitting,
            onDismiss = { showFormDialog = false },
            onSave = { nama, nominal, kategori, tanggal, jam, keterangan ->
                val target = editingItem
                if (target == null) {
                    onTambah(nama, nominal, kategori, tanggal, jam, keterangan) { showFormDialog = false }
                } else {
                    onUbah(target.id, nama, nominal, kategori, tanggal, jam, keterangan) { showFormDialog = false }
                }
            }
        )
    }

    // Dialog Konfirmasi Hapus
    deletingItem?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            title = { Text("Hapus Transaksi?") },
            text = { Text("Data \"${target.nama}\" (${formatRupiah(target.nominal)}) akan dihapus permanen.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onHapus(target.id)
                        deletingItem = null
                    }
                ) {
                    Text("Hapus", color = RoseRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun PeriodeStatCard(
    label: String,
    nominal: Long,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = formatRupiah(nominal),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TransaksiCardItem(
    trx: TransaksiKeuangan,
    isPemasukan: Boolean,
    accentColor: Color,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPemasukan) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = accentColor
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trx.nama,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = trx.kategori,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "${formatTanggalPendek(trx.tanggal)} • ${trx.jam}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = (if (isPemasukan) "+" else "-") + formatRupiah(trx.nominal),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Edit, "Edit", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Delete, "Hapus", tint = RoseRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            if (trx.keterangan.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = trx.keterangan,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

// Form dialog Tambah / Edit Pemasukan & Pengeluaran
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransaksiFormDialog(
    isPemasukan: Boolean,
    daftarKategori: List<String>,
    initial: TransaksiKeuangan?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (nama: String, nominal: Long, kategori: String, tanggal: String, jam: String, keterangan: String) -> Unit
) {
    val context = LocalContext.current
    var nama by remember { mutableStateOf(initial?.nama ?: "") }
    var nominalText by remember { mutableStateOf(initial?.nominal?.toString() ?: "") }
    var kategori by remember { mutableStateOf(initial?.kategori ?: daftarKategori.first()) }
    var kategoriExpanded by remember { mutableStateOf(false) }
    var tanggal by remember { mutableStateOf(initial?.tanggal?.take(10) ?: tanggalHariIniIso()) }
    var jam by remember { mutableStateOf(initial?.jam ?: jamSekarang()) }
    var keterangan by remember { mutableStateOf(initial?.keterangan ?: "") }
    var errorForm by remember { mutableStateOf<String?>(null) }

    val nominalPreview = nominalText.toLongOrNull()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = when {
                        initial == null && isPemasukan -> "Tambah Pemasukan"
                        initial != null && isPemasukan -> "Edit Pemasukan"
                        initial == null -> "Tambah Pengeluaran"
                        else -> "Edit Pengeluaran"
                    },
                    style = MaterialTheme.typography.titleLarge
                )

                if (errorForm != null) {
                    Text(errorForm!!, color = RoseRed, style = MaterialTheme.typography.bodyMedium)
                }

                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it; errorForm = null },
                    label = { Text(if (isPemasukan) "Nama / Sumber Pemasukan" else "Nama / Keperluan Pengeluaran") },
                    placeholder = { Text(if (isPemasukan) "Contoh: Gaji Bulanan" else "Contoh: Makan Siang") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Hanya menerima angka digit, sekaligus menampilkan pratinjau format Rupiah di bawahnya
                OutlinedTextField(
                    value = nominalText,
                    onValueChange = { input ->
                        nominalText = input.filter { it.isDigit() }
                        errorForm = null
                    },
                    label = { Text("Nominal (IDR)") },
                    prefix = { Text("Rp ") },
                    supportingText = if (nominalPreview != null && nominalPreview > 0) {
                        { Text(formatRupiah(nominalPreview)) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                // Dropdown pilihan kategori
                ExposedDropdownMenuBox(
                    expanded = kategoriExpanded,
                    onExpandedChange = { kategoriExpanded = !kategoriExpanded }
                ) {
                    OutlinedTextField(
                        value = kategori,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kategori") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = kategoriExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = kategoriExpanded,
                        onDismissRequest = { kategoriExpanded = false }
                    ) {
                        daftarKategori.forEach { opsi ->
                            DropdownMenuItem(
                                text = { Text(opsi) },
                                onClick = {
                                    kategori = opsi
                                    kategoriExpanded = false
                                }
                            )
                        }
                    }
                }

                // Pemilih Tanggal & Jam transaksi
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showNativeDatePicker(context, tanggal) { tanggal = it } }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Tanggal", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(2.dp))
                            Text(formatTanggalPendek(tanggal), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(0.75f)
                            .clickable { showNativeTimePicker(context, jam) { jam = it } }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Jam", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(2.dp))
                            Text(jam, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }

                OutlinedTextField(
                    value = keterangan,
                    onValueChange = { keterangan = it },
                    label = { Text("Keterangan Tambahan (Opsional)") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Batal")
                    }
                    Button(
                        onClick = {
                            val nom = nominalText.toLongOrNull() ?: 0L
                            when {
                                nama.isBlank() -> errorForm = "Nama transaksi wajib diisi"
                                nom <= 0L -> errorForm = "Nominal harus lebih dari 0"
                                else -> onSave(nama, nom, kategori, tanggal, jam, keterangan)
                            }
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Text("Simpan")
                        }
                    }
                }
            }
        }
    }
}

private fun parseLocalDate(iso: String): LocalDate? {
    return try {
        LocalDate.parse(iso.take(10))
    } catch (_: Exception) {
        null
    }
}
