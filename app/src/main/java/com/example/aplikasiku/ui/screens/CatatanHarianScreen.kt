package com.example.aplikasiku.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.aplikasiku.data.CatatanHarian
import com.example.aplikasiku.data.StatusTugas
import com.example.aplikasiku.ui.components.StatusTugasBadge
import com.example.aplikasiku.ui.components.UrgentBadge
import com.example.aplikasiku.ui.components.showNativeDatePicker
import com.example.aplikasiku.ui.components.showNativeTimePicker
import com.example.aplikasiku.ui.theme.BluePrimary
import com.example.aplikasiku.ui.theme.RoseRed
import com.example.aplikasiku.util.buatDeadlineIso
import com.example.aplikasiku.util.extractTanggalJamDeadline
import com.example.aplikasiku.util.formatDeadlineTampilan
import com.example.aplikasiku.util.formatTanggalPendek
import com.example.aplikasiku.util.hitungStatusTugas
import com.example.aplikasiku.util.isDeadlineDekat24Jam
import com.example.aplikasiku.util.isDeadlineMendesak1Jam
import com.example.aplikasiku.util.sisaWaktuDeadlineTeks
import com.example.aplikasiku.util.tanggalHariIniIso

/**
 * CatatanHarianScreen.kt
 *
 * Halaman pengelolaan Catatan Harian & Tugas beserta Deadline.
 * Fitur lengkap yang tersedia:
 * - Pencarian judul/deskripsi & filter status (Semua, Belum Selesai, Selesai, Terlambat)
 * - Tambah, Edit, dan Hapus catatan harian
 * - Input tanggal pembuatan (DatePicker) & deadline lengkap (DatePicker + TimePicker)
 * - Checkbox untuk mencentang tugas selesai (otomatis mematikan alarm notifikasi deadline)
 * - Badge peringatan otomatis jika deadline < 24 jam, < 1 jam (prioritas tinggi), atau Terlambat
 */
@Composable
fun CatatanHarianScreen(
    catatanList: List<CatatanHarian>,
    isSubmitting: Boolean,
    nowMillis: Long,
    onTambah: (judul: String, deskripsi: String, tanggalCatatan: String, deadlineIso: String?, onDone: () -> Unit) -> Unit,
    onUbah: (id: Long, judul: String, deskripsi: String, tanggalCatatan: String, deadlineIso: String?, selesai: Boolean, onDone: () -> Unit) -> Unit,
    onToggleSelesai: (CatatanHarian) -> Unit,
    onHapus: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf<StatusTugas?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingCatatan by remember { mutableStateOf<CatatanHarian?>(null) }
    var deletingCatatan by remember { mutableStateOf<CatatanHarian?>(null) }

    // Filter daftar catatan berdasarkan kata kunci pencarian & chip status yang dipilih
    val filtered = remember(catatanList, searchQuery, filterStatus, nowMillis) {
        catatanList.filter { item ->
            val matchQuery = searchQuery.isBlank() ||
                item.judul.contains(searchQuery, ignoreCase = true) ||
                item.deskripsi.contains(searchQuery, ignoreCase = true)
            val status = hitungStatusTugas(item, nowMillis)
            val matchStatus = filterStatus == null || status == filterStatus
            matchQuery && matchStatus
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header halaman + tombol Tambah Catatan
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Catatan Harian", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Kelola aktivitas, tugas, dan pengingat deadline",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            editingCatatan = null
                            showFormDialog = true
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tambah")
                    }
                }
            }

            // Kolom pencarian
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari judul atau detail catatan...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Chip filter status: Semua / Belum Selesai / Selesai / Terlambat
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterStatus == null,
                        onClick = { filterStatus = null },
                        label = { Text("Semua (${catatanList.size})") }
                    )
                    StatusTugas.entries.forEach { st ->
                        val count = catatanList.count { hitungStatusTugas(it, nowMillis) == st }
                        FilterChip(
                            selected = filterStatus == st,
                            onClick = { filterStatus = if (filterStatus == st) null else st },
                            label = { Text("${st.label} ($count)") }
                        )
                    }
                }
            }

            // Tampilkan empty state kalau belum ada catatan, atau daftar kartu catatan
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
                                Icons.AutoMirrored.Rounded.EventNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text("Belum ada catatan", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Tekan tombol Tambah Catatan untuk membuat aktivitas atau tugas baru.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { catatan ->
                    CatatanCardItem(
                        catatan = catatan,
                        nowMillis = nowMillis,
                        onToggleSelesai = { onToggleSelesai(catatan) },
                        onEdit = {
                            editingCatatan = catatan
                            showFormDialog = true
                        },
                        onDelete = { deletingCatatan = catatan }
                    )
                }
            }
        }

        // Floating Action Button tambah cepat di pojok kanan bawah
        FloatingActionButton(
            onClick = {
                editingCatatan = null
                showFormDialog = true
            },
            containerColor = BluePrimary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Tambah Catatan")
        }
    }

    // Dialog Tambah / Edit Catatan
    if (showFormDialog) {
        CatatanFormDialog(
            initial = editingCatatan,
            isSubmitting = isSubmitting,
            onDismiss = { showFormDialog = false },
            onSave = { judul, deskripsi, tglCatatan, deadlineIso ->
                val target = editingCatatan
                if (target == null) {
                    onTambah(judul, deskripsi, tglCatatan, deadlineIso) { showFormDialog = false }
                } else {
                    onUbah(target.id, judul, deskripsi, tglCatatan, deadlineIso, target.selesai) {
                        showFormDialog = false
                    }
                }
            }
        )
    }

    // Dialog konfirmasi sebelum hapus catatan
    deletingCatatan?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingCatatan = null },
            title = { Text("Hapus Catatan?") },
            text = { Text("Catatan \"${target.judul}\" akan dihapus secara permanen.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onHapus(target.id)
                        deletingCatatan = null
                    }
                ) {
                    Text("Hapus", color = RoseRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCatatan = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

// Kartu satu item catatan harian: judul, deskripsi, tanggal dibuat, deadline, status, checkbox, edit & hapus
@Composable
private fun CatatanCardItem(
    catatan: CatatanHarian,
    nowMillis: Long,
    onToggleSelesai: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val status = hitungStatusTugas(catatan, nowMillis)
    val urgent1h = isDeadlineMendesak1Jam(catatan, nowMillis)
    val near24h = isDeadlineDekat24Jam(catatan, nowMillis)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Checkbox(
                    checked = catatan.selesai,
                    onCheckedChange = { onToggleSelesai() }
                )
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = catatan.judul,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (catatan.selesai) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (catatan.selesai) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                    if (catatan.deskripsi.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = catatan.deskripsi,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusTugasBadge(status)
                        if (urgent1h) {
                            UrgentBadge("Prioritas < 1 Jam", isCritical = true)
                        } else if (near24h) {
                            UrgentBadge("< 24 Jam", isCritical = false)
                        }
                    }
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Catatan", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus Catatan", tint = RoseRed, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Footer kartu: tanggal dibuat di kiri, info deadline & sisa waktu di kanan
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Dibuat: ${formatTanggalPendek(catatan.tanggalCatatan)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = if (status == StatusTugas.TERLAMBAT || urgent1h) RoseRed else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (!catatan.deadline.isNullOrBlank()) {
                                "${formatDeadlineTampilan(catatan.deadline)}${if (!catatan.selesai) " (${sisaWaktuDeadlineTeks(catatan.deadline, nowMillis)})" else ""}"
                            } else {
                                "Tanpa deadline"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (status == StatusTugas.TERLAMBAT || urgent1h) RoseRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// Form dialog Tambah / Edit Catatan Harian lengkap dengan DatePicker & TimePicker deadline
@Composable
private fun CatatanFormDialog(
    initial: CatatanHarian?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (judul: String, deskripsi: String, tanggalCatatan: String, deadlineIso: String?) -> Unit
) {
    val context = LocalContext.current
    val initialDl = remember(initial) { extractTanggalJamDeadline(initial?.deadline) }

    var judul by remember { mutableStateOf(initial?.judul ?: "") }
    var deskripsi by remember { mutableStateOf(initial?.deskripsi ?: "") }
    var tanggalCatatan by remember { mutableStateOf(initial?.tanggalCatatan?.take(10) ?: tanggalHariIniIso()) }
    var pakaiDeadline by remember { mutableStateOf(initial == null || !initial.deadline.isNullOrBlank()) }
    var tanggalDeadline by remember { mutableStateOf(initialDl.first) }
    var jamDeadline by remember { mutableStateOf(initialDl.second) }
    var errorForm by remember { mutableStateOf<String?>(null) }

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
                    text = if (initial == null) "Tambah Catatan Harian" else "Edit Catatan Harian",
                    style = MaterialTheme.typography.titleLarge
                )

                if (errorForm != null) {
                    Text(text = errorForm!!, color = RoseRed, style = MaterialTheme.typography.bodyMedium)
                }

                OutlinedTextField(
                    value = judul,
                    onValueChange = { judul = it; errorForm = null },
                    label = { Text("Judul Catatan") },
                    placeholder = { Text("Contoh: Selesaikan laporan bulanan") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = deskripsi,
                    onValueChange = { deskripsi = it },
                    label = { Text("Deskripsi / Detail Kegiatan") },
                    placeholder = { Text("Tambahkan catatan detail kegiatan...") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Pemilih Tanggal Pembuatan Catatan
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showNativeDatePicker(context, tanggalCatatan) { tanggalCatatan = it }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Tanggal Catatan", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatTanggalPendek(tanggalCatatan), style = MaterialTheme.typography.titleMedium)
                        }
                        Icon(Icons.Rounded.CalendarMonth, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }

                // Switch aktif/nonaktifkan deadline
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Atur Deadline", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Pengingat otomatis 24 jam & 1 jam sebelumnya",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = pakaiDeadline, onCheckedChange = { pakaiDeadline = it })
                }

                if (pakaiDeadline) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showNativeDatePicker(context, tanggalDeadline) { tanggalDeadline = it } }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Tanggal Deadline", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(2.dp))
                                Text(formatTanggalPendek(tanggalDeadline), style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .weight(0.75f)
                                .clickable { showNativeTimePicker(context, jamDeadline) { jamDeadline = it } }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Jam", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(2.dp))
                                Text(jamDeadline, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Batal")
                    }
                    Button(
                        onClick = {
                            if (judul.isBlank()) {
                                errorForm = "Judul catatan wajib diisi"
                                return@Button
                            }
                            val dlIso = if (pakaiDeadline) buatDeadlineIso(tanggalDeadline, jamDeadline) else null
                            onSave(judul, deskripsi, tanggalCatatan, dlIso)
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
