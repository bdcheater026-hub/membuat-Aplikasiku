package com.example.aplikasiku.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.aplikasiku.data.AppSettings
import com.example.aplikasiku.data.UserProfile
import com.example.aplikasiku.notification.DeadlineNotificationHelper
import com.example.aplikasiku.ui.components.UserAvatar
import com.example.aplikasiku.ui.theme.BluePrimary
import com.example.aplikasiku.ui.theme.EmeraldDark
import com.example.aplikasiku.ui.theme.EmeraldSoft
import com.example.aplikasiku.ui.theme.RoseDark
import com.example.aplikasiku.ui.theme.RoseSoft
import com.example.aplikasiku.util.bitmapKeBase64Jpeg
import com.example.aplikasiku.util.uriKeBase64Jpeg

/**
 * PengaturanScreen.kt
 *
 * Halaman Pengaturan yang dibagi rapi menjadi 3 bagian utama:
 * - Bagian A (Pengaturan Notifikasi): master switch notifikasi, pengingat 24 jam, pengingat 1 jam,
 *   suara notifikasi, cek/minta izin notifikasi HP (POST_NOTIFICATIONS), dan tombol uji notifikasi.
 * - Bagian B (Pengaturan Profil): ganti foto profil dari Galeri (Photo Picker) atau Kamera
 *   (izin Just-in-Time), ubah nama/username/email, serta ubah password dengan verifikasi password lama.
 * - Bagian C (Pengaturan Tampilan): pilihan Light Mode & Dark Mode yang langsung tersimpan di DataStore.
 */
@Composable
fun PengaturanScreen(
    user: UserProfile?,
    settings: AppSettings,
    isSubmitting: Boolean,
    focusProfileSection: Boolean,
    onResetFocusProfile: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleReminder24h: (Boolean) -> Unit,
    onToggleReminder1h: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onTestNotification: () -> Unit,
    onShowFeedback: (String, Boolean) -> Unit,
    onSaveProfile: (nama: String, username: String, email: String) -> Unit,
    onSavePhoto: (fotoBase64: String) -> Unit,
    onChangePassword: (lama: String, baru: String, konfirmasi: String, onDone: () -> Unit) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val listState = rememberLazyListState()

    var hasNotifPerm by remember {
        mutableStateOf(DeadlineNotificationHelper.hasNotificationPermission(context))
    }
    var showNotifPermDialog by remember { mutableStateOf(false) }

    // Perbarui status izin notifikasi secara otomatis setiap kali user kembali dari Setelan HP
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPerm = DeadlineNotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Launcher izin notifikasi runtime resmi untuk Android 13+ (POST_NOTIFICATIONS)
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val aktif = granted || DeadlineNotificationHelper.hasNotificationPermission(context)
        hasNotifPerm = aktif
        if (aktif) {
            onToggleNotifications(true)
            onShowFeedback("Izin notifikasi berhasil diberikan!", false)
        } else {
            onToggleNotifications(false)
            onShowFeedback(
                "Izin notifikasi ditolak. Silakan aktifkan melalui tombol Izin HP jika ingin pengingat deadline.",
                true
            )
        }
    }

    // Launcher pilih foto dari Galeri menggunakan Android Photo Picker (aman tanpa butuh izin storage luas)
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val base64 = uriKeBase64Jpeg(context, uri)
            if (base64 != null) {
                onSavePhoto(base64)
            }
        }
    }

    // Launcher jepret foto profil langsung dari Kamera HP
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            onSavePhoto(bitmapKeBase64Jpeg(bitmap))
        }
    }

    // Izin kamera diminta Just-in-Time tepat saat tombol "Kamera" diklik
    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraLauncher.launch(null)
        }
    }

    var nama by remember(user?.nama) { mutableStateOf(user?.nama ?: "") }
    var username by remember(user?.username) { mutableStateOf(user?.username ?: "") }
    var email by remember(user?.email) { mutableStateOf(user?.email ?: "") }

    var passLama by remember { mutableStateOf("") }
    var passBaru by remember { mutableStateOf("") }
    var passKonf by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }

    // Kalau user masuk dari dropdown "Edit Profil" di pojok kanan atas, otomatis scroll ke Bagian B
    LaunchedEffect(focusProfileSection) {
        if (focusProfileSection) {
            listState.animateScrollToItem(2)
            onResetFocusProfile()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text("Pengaturan", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Kelola notifikasi deadline, profil akun, dan tema tampilan",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ==================== A. PENGATURAN NOTIFIKASI ====================
        item {
            SettingsSectionCard(
                title = "A. Pengaturan Notifikasi",
                icon = Icons.Rounded.Notifications
            ) {
                SettingsSwitchRow(
                    title = "Aktifkan Notifikasi",
                    subtitle = "Nyalakan atau matikan seluruh pengingat deadline",
                    checked = settings.notificationsEnabled && hasNotifPerm,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable) {
                            if (DeadlineNotificationHelper.hasNotificationPermission(context)) {
                                hasNotifPerm = true
                                onToggleNotifications(true)
                            } else {
                                // Minta izin notifikasi dulu sebelum mengaktifkan switch
                                showNotifPermDialog = true
                            }
                        } else {
                            onToggleNotifications(false)
                        }
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SettingsSwitchRow(
                    title = "Pengingat Deadline 24 Jam",
                    subtitle = "Beri notifikasi bila deadline kurang dari 24 jam",
                    checked = settings.reminder24hEnabled,
                    enabled = settings.notificationsEnabled,
                    onCheckedChange = onToggleReminder24h
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SettingsSwitchRow(
                    title = "Pengingat Deadline 1 Jam (Prioritas Tinggi)",
                    subtitle = "Notifikasi khusus mendesak 1 jam sebelum deadline",
                    checked = settings.reminder1hEnabled,
                    enabled = settings.notificationsEnabled,
                    onCheckedChange = onToggleReminder1h
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SettingsSwitchRow(
                    title = "Suara Notifikasi",
                    subtitle = "Bunyikan nada dering notifikasi perangkat",
                    checked = settings.soundEnabled,
                    enabled = settings.notificationsEnabled,
                    onCheckedChange = onToggleSound
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Izin Notifikasi Smartphone", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            color = if (hasNotifPerm) EmeraldSoft else RoseSoft,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (hasNotifPerm) "Diizinkan" else "Belum Diizinkan",
                                color = if (hasNotifPerm) EmeraldDark else RoseDark,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!hasNotifPerm) {
                            Button(
                                onClick = { showNotifPermDialog = true },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Minta Izin")
                            }
                        }
                        OutlinedButton(
                            onClick = { DeadlineNotificationHelper.openNotificationSettings(context) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Izin HP")
                        }
                        OutlinedButton(
                            onClick = {
                                if (DeadlineNotificationHelper.hasNotificationPermission(context)) {
                                    onTestNotification()
                                } else {
                                    showNotifPermDialog = true
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Tes")
                        }
                    }
                }
            }
        }

        // ==================== B. PENGATURAN PROFIL ====================
        item {
            SettingsSectionCard(
                title = "B. Pengaturan Profil",
                icon = Icons.Rounded.Person
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        nama = user?.nama ?: "U",
                        fotoBase64 = user?.fotoBase64,
                        size = 72.dp
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Foto Profil", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Galeri")
                            }
                            OutlinedButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) cameraLauncher.launch(null)
                                    else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.CameraAlt, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Kamera")
                            }
                            if (!user?.fotoBase64.isNullOrBlank()) {
                                IconButton(
                                    onClick = { onSavePhoto("") },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, "Hapus foto", tint = RoseDark)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it },
                    label = { Text("Nama Lengkap") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { onSaveProfile(nama, username, email) },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Text("Simpan Perubahan Profil", fontWeight = FontWeight.SemiBold)
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 18.dp))

                // Sub-bagian Ubah Password (diverifikasi ulang pakai PBKDF2 di server)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ubah Password", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = passLama,
                    onValueChange = { passLama = it },
                    label = { Text("Password Lama") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(if (showPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = passBaru,
                    onValueChange = { passBaru = it },
                    label = { Text("Password Baru (min. 6 karakter)") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = passKonf,
                    onValueChange = { passKonf = it },
                    label = { Text("Konfirmasi Password Baru") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        onChangePassword(passLama, passBaru, passKonf) {
                            passLama = ""
                            passBaru = ""
                            passKonf = ""
                        }
                    },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Simpan Password Baru", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // ==================== C. PENGATURAN TAMPILAN ====================
        item {
            SettingsSectionCard(
                title = "C. Pengaturan Tampilan",
                icon = Icons.Rounded.Palette
            ) {
                Text(
                    text = "Pilih tema tampilan yang nyaman untuk mata Anda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemeOptionCard(
                        title = "Light Mode",
                        subtitle = "Putih & Biru Cerah",
                        icon = Icons.Rounded.LightMode,
                        selected = !settings.darkMode,
                        onClick = { onToggleDarkMode(false) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeOptionCard(
                        title = "Dark Mode",
                        subtitle = "Gelap & Elegan",
                        icon = Icons.Rounded.DarkMode,
                        selected = settings.darkMode,
                        onClick = { onToggleDarkMode(true) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    // Dialog penjelasan & permintaan izin notifikasi Just-in-Time di halaman Pengaturan
    if (showNotifPermDialog) {
        AlertDialog(
            onDismissRequest = { showNotifPermDialog = false },
            icon = { Icon(Icons.Rounded.Notifications, contentDescription = null, tint = BluePrimary) },
            title = { Text("Izin Notifikasi Diperlukan") },
            text = {
                Text(
                    "Untuk menerima pengingat deadline 24 jam dan 1 jam sebelumnya, izinkan " +
                        "APLIKASIKU menampilkan notifikasi di perangkat Anda."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotifPermDialog = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            DeadlineNotificationHelper.openNotificationSettings(context)
                        }
                    }
                ) {
                    Text("Izinkan", color = BluePrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotifPermDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun ThemeOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) BluePrimary else MaterialTheme.colorScheme.outline
    val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) BluePrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
