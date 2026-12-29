package com.example.aplikasiku.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aplikasiku.data.StatusTugas
import com.example.aplikasiku.data.UserProfile
import com.example.aplikasiku.notification.DeadlineNotificationHelper
import com.example.aplikasiku.ui.components.AppLogoMark
import com.example.aplikasiku.ui.components.NotificationsDialog
import com.example.aplikasiku.ui.components.ProfileDetailDialog
import com.example.aplikasiku.ui.components.UserAvatar
import com.example.aplikasiku.ui.screens.AuthContainerScreen
import com.example.aplikasiku.ui.screens.CatatanHarianScreen
import com.example.aplikasiku.ui.screens.DashboardScreen
import com.example.aplikasiku.ui.screens.KeuanganScreen
import com.example.aplikasiku.ui.screens.PengaturanScreen
import com.example.aplikasiku.ui.theme.AplikasikuTheme
import com.example.aplikasiku.ui.theme.BluePrimary
import com.example.aplikasiku.ui.theme.RoseRed
import com.example.aplikasiku.util.hitungStatusTugas
import com.example.aplikasiku.util.isDeadlineDekat24Jam
import com.example.aplikasiku.util.parseDeadlineInstant
import kotlinx.coroutines.launch

/**
 * MainAppShell.kt
 *
 * Kerangka utama (Shell) aplikasi setelah user berhasil login.
 * Di sini kita mengatur:
 * 1. Routing awal: kalau belum login -> tampilkan `AuthContainerScreen` (Login/Register);
 *    kalau sudah login -> tampilkan Dashboard lengkap dengan Sidebar kiri.
 * 2. Layout responsif:
 *    - Di smartphone (< 840dp): pakai `ModalNavigationDrawer` biar layar lega & sidebar bisa
 *      dibuka lewat tombol menu kiri atas atau swipe dari tepi kiri.
 *    - Di tablet / layar lebar (>= 840dp): pakai `PermanentNavigationDrawer` sehingga sidebar
 *      selalu tampil permanen di kiri dan konten utama di sebelah kanan.
 * 3. TopAppBar dengan Logo APLIKASIKU, ikon notifikasi (berbadge angka deadline aktif),
 *    dan foto profil pojok kanan atas (menu Lihat Profil, Edit Profil, Pengaturan, Logout).
 */
@Composable
fun AplikasikuApp(viewModel: AppViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AplikasikuTheme(darkTheme = uiState.settings.darkMode) {
        if (!uiState.isLoggedIn) {
            AuthContainerScreen(
                authMode = uiState.authMode,
                isLoading = uiState.isAuthLoading,
                errorMessage = uiState.authError,
                onLogin = viewModel::login,
                onRegister = viewModel::register,
                onSwitchMode = viewModel::setAuthMode,
                onClearError = viewModel::clearAuthError
            )
        } else {
            MainDashboardShell(
                uiState = uiState,
                viewModel = viewModel
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainDashboardShell(
    uiState: AppUiState,
    viewModel: AppViewModel
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp >= 840

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // State popup/dialog di TopBar
    var showProfileMenu by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showNotifDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showNotifPermissionRationale by remember { mutableStateOf(false) }

    // Launcher izin notifikasi resmi Android 13+ (POST_NOTIFICATIONS)
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val aktif = granted || DeadlineNotificationHelper.hasNotificationPermission(context)
        viewModel.setNotificationPromptShown(true)
        viewModel.setNotificationsEnabled(aktif)
        if (aktif) {
            viewModel.tampilkanPesan("Izin notifikasi diaktifkan! Pengingat deadline siap bekerja.")
        } else {
            viewModel.tampilkanPesan(
                "Izin notifikasi ditolak. Anda dapat mengaktifkannya kapan saja di menu Pengaturan.",
                isError = true
            )
        }
    }

    // Tampilkan dialog permintaan izin notifikasi terlebih dahulu (Just-in-Time Rationale)
    // saat pertama kali masuk Dashboard atau jika izin notifikasi belum diberikan
    LaunchedEffect(uiState.settings.notificationPromptShown) {
        val hasPerm = DeadlineNotificationHelper.hasNotificationPermission(context)
        if (!uiState.settings.notificationPromptShown || !hasPerm) {
            if (!uiState.settings.notificationPromptShown) {
                showNotifPermissionRationale = true
            }
        }
    }

    // Tampilkan notifikasi toast/snackbar singkat setiap kali ada pesan sukses atau error dari ViewModel
    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Kumpulkan daftar catatan yang terlambat atau deadline < 24 jam buat badge lonceng notifikasi
    val alertNotes = remember(uiState.catatanList, uiState.nowMillis) {
        uiState.catatanList
            .filter { note ->
                !note.selesai && (
                    hitungStatusTugas(note, uiState.nowMillis) == StatusTugas.TERLAMBAT ||
                        isDeadlineDekat24Jam(note, uiState.nowMillis)
                    )
            }
            .sortedBy { parseDeadlineInstant(it.deadline)?.toEpochMilli() ?: Long.MAX_VALUE }
    }

    val sidebarContent: @Composable () -> Unit = {
        SidebarMenuContent(
            user = uiState.currentUser,
            activeMenu = uiState.activeMenu,
            onSelectMenu = { menu ->
                viewModel.pilihMenu(menu)
                if (!isWideScreen) {
                    scope.launch { drawerState.close() }
                }
            },
            onLogoutClick = {
                if (!isWideScreen) scope.launch { drawerState.close() }
                showLogoutDialog = true
            }
        )
    }

    val mainContent: @Composable () -> Unit = {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = if (uiState.isSnackbarError) RoseRed else BluePrimary,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    navigationIcon = {
                        if (!isWideScreen) {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Rounded.Menu, contentDescription = "Buka Menu Sidebar")
                            }
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppLogoMark(size = 30.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "APLIKASIKU",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    letterSpacing = 0.6.sp
                                )
                                Text(
                                    text = uiState.activeMenu.judul,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        // Tombol lonceng notifikasi beserta angka badge jumlah pengingat aktif
                        IconButton(onClick = { showNotifDialog = true }) {
                            BadgedBox(
                                badge = {
                                    if (alertNotes.isNotEmpty() && uiState.settings.notificationsEnabled) {
                                        Badge(containerColor = RoseRed, contentColor = Color.White) {
                                            Text("${alertNotes.size.coerceAtMost(99)}")
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.Notifications,
                                    contentDescription = "Notifikasi Deadline"
                                )
                            }
                        }

                        // Foto profil pojok kanan atas -> diklik muncul dropdown menu akun
                        Box(modifier = Modifier.padding(end = 10.dp)) {
                            UserAvatar(
                                nama = uiState.currentUser?.nama ?: "U",
                                fotoBase64 = uiState.currentUser?.fotoBase64,
                                size = 36.dp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { showProfileMenu = true }
                            )

                            DropdownMenu(
                                expanded = showProfileMenu,
                                onDismissRequest = { showProfileMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Lihat Profil") },
                                    leadingIcon = { Icon(Icons.Rounded.AccountCircle, null) },
                                    onClick = {
                                        showProfileMenu = false
                                        showProfileDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Edit Profil") },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                    onClick = {
                                        showProfileMenu = false
                                        viewModel.pilihMenu(MenuNavigasi.PENGATURAN, focusProfile = true)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Pengaturan") },
                                    leadingIcon = { Icon(Icons.Rounded.Settings, null) },
                                    onClick = {
                                        showProfileMenu = false
                                        viewModel.pilihMenu(MenuNavigasi.PENGATURAN)
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Logout", color = RoseRed, fontWeight = FontWeight.SemiBold) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = RoseRed) },
                                    onClick = {
                                        showProfileMenu = false
                                        showLogoutDialog = true
                                    }
                                )
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            // Area konten utama sebelah kanan yang berubah sesuai menu sidebar yang dipilih
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (uiState.activeMenu) {
                    MenuNavigasi.BERANDA -> DashboardScreen(
                        user = uiState.currentUser,
                        catatanList = uiState.catatanList,
                        pemasukanList = uiState.pemasukanList,
                        pengeluaranList = uiState.pengeluaranList,
                        isLoading = uiState.isLoadingData,
                        nowMillis = uiState.nowMillis,
                        onRefresh = viewModel::muatSemuaData,
                        onToggleSelesai = viewModel::toggleSelesaiCatatan,
                        onNavigate = { viewModel.pilihMenu(it) }
                    )

                    MenuNavigasi.CATATAN_HARIAN -> CatatanHarianScreen(
                        catatanList = uiState.catatanList,
                        isSubmitting = uiState.isSubmitting,
                        nowMillis = uiState.nowMillis,
                        onTambah = viewModel::tambahCatatan,
                        onUbah = viewModel::ubahCatatan,
                        onToggleSelesai = viewModel::toggleSelesaiCatatan,
                        onHapus = viewModel::hapusCatatan
                    )

                    MenuNavigasi.PEMASUKAN -> KeuanganScreen(
                        isPemasukan = true,
                        items = uiState.pemasukanList,
                        isSubmitting = uiState.isSubmitting,
                        onTambah = viewModel::tambahPemasukan,
                        onUbah = viewModel::ubahPemasukan,
                        onHapus = viewModel::hapusPemasukan
                    )

                    MenuNavigasi.PENGELUARAN -> KeuanganScreen(
                        isPemasukan = false,
                        items = uiState.pengeluaranList,
                        isSubmitting = uiState.isSubmitting,
                        onTambah = viewModel::tambahPengeluaran,
                        onUbah = viewModel::ubahPengeluaran,
                        onHapus = viewModel::hapusPengeluaran
                    )

                    MenuNavigasi.PENGATURAN -> PengaturanScreen(
                        user = uiState.currentUser,
                        settings = uiState.settings,
                        isSubmitting = uiState.isSubmitting,
                        focusProfileSection = uiState.focusProfileSection,
                        onResetFocusProfile = viewModel::resetFocusProfile,
                        onToggleNotifications = viewModel::setNotificationsEnabled,
                        onToggleReminder24h = viewModel::setReminder24hEnabled,
                        onToggleReminder1h = viewModel::setReminder1hEnabled,
                        onToggleSound = viewModel::setSoundEnabled,
                        onTestNotification = viewModel::kirimTesNotifikasi,
                        onShowFeedback = viewModel::tampilkanPesan,
                        onSaveProfile = viewModel::simpanProfil,
                        onSavePhoto = viewModel::simpanFotoProfil,
                        onChangePassword = viewModel::gantiPassword,
                        onToggleDarkMode = viewModel::setDarkMode
                    )
                }
            }
        }
    }

    if (isWideScreen) {
        PermanentNavigationDrawer(
            drawerContent = {
                PermanentDrawerSheet(
                    modifier = Modifier.width(270.dp),
                    drawerContainerColor = MaterialTheme.colorScheme.surface
                ) {
                    sidebarContent()
                }
            },
            content = mainContent
        )
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(285.dp),
                    drawerContainerColor = MaterialTheme.colorScheme.surface
                ) {
                    sidebarContent()
                }
            },
            content = mainContent
        )
    }

    // Dialog Lihat Profil (dari menu foto profil pojok kanan atas)
    if (showProfileDialog && uiState.currentUser != null) {
        ProfileDetailDialog(
            user = uiState.currentUser,
            totalCatatan = uiState.catatanList.size,
            tugasSelesai = uiState.catatanList.count { it.selesai },
            onDismiss = { showProfileDialog = false },
            onEditProfil = {
                showProfileDialog = false
                viewModel.pilihMenu(MenuNavigasi.PENGATURAN, focusProfile = true)
            }
        )
    }

    // Dialog daftar pengingat deadline (dari ikon lonceng TopBar)
    if (showNotifDialog) {
        NotificationsDialog(
            alertNotes = alertNotes,
            nowMillis = uiState.nowMillis,
            notificationsEnabled = uiState.settings.notificationsEnabled,
            onDismiss = { showNotifDialog = false },
            onToggleSelesai = viewModel::toggleSelesaiCatatan,
            onOpenSettings = {
                showNotifDialog = false
                viewModel.pilihMenu(MenuNavigasi.PENGATURAN)
            }
        )
    }

    // Dialog permintaan izin notifikasi pertama kali (penjelasan sebelum popup sistem Android)
    if (showNotifPermissionRationale) {
        AlertDialog(
            onDismissRequest = {
                showNotifPermissionRationale = false
                viewModel.setNotificationPromptShown(true)
            },
            icon = { Icon(Icons.Rounded.Notifications, contentDescription = null, tint = BluePrimary) },
            title = { Text("Izinkan Notifikasi Deadline?") },
            text = {
                Text(
                    "APLIKASIKU membutuhkan izin notifikasi untuk mengirimkan pengingat otomatis " +
                        "saat deadline tugas Anda kurang dari 24 jam dan prioritas tinggi saat kurang dari 1 jam."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotifPermissionRationale = false
                        viewModel.setNotificationPromptShown(true)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            if (DeadlineNotificationHelper.hasNotificationPermission(context)) {
                                viewModel.setNotificationsEnabled(true)
                                viewModel.tampilkanPesan("Izin notifikasi sudah aktif.")
                            } else {
                                // Memicu dialog izin resmi sistem Android (POST_NOTIFICATIONS)
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        } else {
                            if (DeadlineNotificationHelper.hasNotificationPermission(context)) {
                                viewModel.setNotificationsEnabled(true)
                                viewModel.tampilkanPesan("Notifikasi pengingat deadline diaktifkan.")
                            } else {
                                DeadlineNotificationHelper.openNotificationSettings(context)
                            }
                        }
                    }
                ) {
                    Text("Izinkan", color = BluePrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNotifPermissionRationale = false
                        viewModel.setNotificationPromptShown(true)
                        viewModel.setNotificationsEnabled(false)
                        viewModel.tampilkanPesan("Notifikasi dinonaktifkan. Anda bisa mengaktifkannya di Pengaturan.")
                    }
                ) {
                    Text("Jangan Izinkan")
                }
            }
        )
    }

    // Dialog konfirmasi aman sebelum Logout
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Keluar dari APLIKASIKU?") },
            text = { Text("Sesi login Anda di perangkat ini akan diakhiri dan token autentikasi akan dicabut secara aman.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout()
                    }
                ) {
                    Text("Logout", color = RoseRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

// Isi Sidebar sebelah kiri: Logo APLIKASIKU, kartu profil singkat, 5 menu utama, & tombol Logout di bawah
@Composable
private fun SidebarMenuContent(
    user: UserProfile?,
    activeMenu: MenuNavigasi,
    onSelectMenu: (MenuNavigasi) -> Unit,
    onLogoutClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(vertical = 16.dp, horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppLogoMark(size = 38.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "APLIKASIKU",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Personal Workspace",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (user != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(nama = user.nama, fotoBase64 = user.fotoBase64, size = 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user.nama,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "@${user.username}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

        val navItems: List<Pair<MenuNavigasi, ImageVector>> = listOf(
            MenuNavigasi.BERANDA to Icons.Rounded.Dashboard,
            MenuNavigasi.CATATAN_HARIAN to Icons.AutoMirrored.Rounded.EventNote,
            MenuNavigasi.PEMASUKAN to Icons.Rounded.ArrowDownward,
            MenuNavigasi.PENGELUARAN to Icons.Rounded.ArrowUpward,
            MenuNavigasi.PENGATURAN to Icons.Rounded.Settings
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            navItems.forEach { (menu, icon) ->
                NavigationDrawerItem(
                    label = { Text(menu.judul, fontWeight = if (activeMenu == menu) FontWeight.Bold else FontWeight.Medium) },
                    icon = { Icon(icon, contentDescription = null) },
                    selected = activeMenu == menu,
                    onClick = { onSelectMenu(menu) },
                    shape = RoundedCornerShape(12.dp),
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        Spacer(Modifier.weight(1f))
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        NavigationDrawerItem(
            label = { Text("Logout", color = RoseRed, fontWeight = FontWeight.SemiBold) },
            icon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = RoseRed) },
            selected = false,
            onClick = onLogoutClick,
            shape = RoundedCornerShape(12.dp)
        )
    }
}
