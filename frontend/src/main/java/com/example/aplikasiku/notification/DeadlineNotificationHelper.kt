package com.example.aplikasiku.notification

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.aplikasiku.MainActivity
import com.example.aplikasiku.R
import com.example.aplikasiku.data.AppSettings
import com.example.aplikasiku.data.CatatanHarian
import com.example.aplikasiku.util.formatDeadlineTampilan
import com.example.aplikasiku.util.parseDeadlineInstant

/**
 * DeadlineNotificationHelper.kt
 *
 * File ini mengatur seluruh sistem pengingat otomatis deadline tugas di Android memakai
 * `AlarmManager`, `NotificationChannel`, dan `BroadcastReceiver`:
 * - Pengingat 1 (Prioritas Normal): aktif saat deadline tinggal < 24 jam.
 * - Pengingat 2 (Prioritas Tinggi / Heads-Up): aktif saat deadline tinggal < 1 jam.
 * - Kalau user mencentang tugas jadi Selesai atau menghapus catatan -> alarm & notifikasi langsung dibatalkan.
 * - Kalau user mematikan notifikasi di halaman Pengaturan -> semua alarm dibersihkan.
 *
 * Kenapa ada 4 channel (Sound vs Silent untuk 24 jam & 1 jam)?
 * Karena di Android 8+, pengaturan suara NotificationChannel tidak bisa diubah setelah dibuat.
 * Jadi dengan memisahkan channel bersuara & senyap, toggle "Suara Notifikasi" langsung bekerja!
 */
object DeadlineNotificationHelper {

    const val CHANNEL_24H_SOUND = "aplikasiku_deadline_24h_sound"
    const val CHANNEL_24H_SILENT = "aplikasiku_deadline_24h_silent"
    const val CHANNEL_1H_SOUND = "aplikasiku_deadline_1h_sound"
    const val CHANNEL_1H_SILENT = "aplikasiku_deadline_1h_silent"

    const val EXTRA_NOTE_ID = "extra_note_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_DEADLINE_TEXT = "extra_deadline_text"
    const val EXTRA_IS_URGENT_1H = "extra_is_urgent_1h"
    const val EXTRA_SOUND_ENABLED = "extra_sound_enabled"

    // SharedPreferences lokal kecil supaya notifikasi yang langsung tampil tidak spam berulang kali
    private const val PREF_NOTIFIED = "aplikasiku_notified_cache"

    // Daftarkan seluruh NotificationChannel ke sistem Android saat aplikasi pertama kali jalan
    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val ch24Sound = NotificationChannel(
            CHANNEL_24H_SOUND,
            "Pengingat Deadline (< 24 Jam)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Pengingat otomatis saat deadline tugas kurang dari 24 jam"
            setSound(soundUri, audioAttr)
        }

        val ch24Silent = NotificationChannel(
            CHANNEL_24H_SILENT,
            "Pengingat Deadline (< 24 Jam - Senyap)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Pengingat deadline 24 jam tanpa suara"
            setSound(null, null)
        }

        val ch1Sound = NotificationChannel(
            CHANNEL_1H_SOUND,
            "Deadline Mendesak (< 1 Jam)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifikasi prioritas tinggi saat deadline kurang dari 1 jam"
            enableVibration(true)
            setSound(soundUri, audioAttr)
        }

        val ch1Silent = NotificationChannel(
            CHANNEL_1H_SILENT,
            "Deadline Mendesak (< 1 Jam - Senyap)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifikasi prioritas tinggi tanpa suara"
            setSound(null, null)
        }

        manager.createNotificationChannels(listOf(ch24Sound, ch24Silent, ch1Sound, ch1Silent))
    }

    // Cek izin notifikasi runtime (Android 13+) sekaligus status notifikasi di pengaturan sistem HP
    fun hasNotificationPermission(context: Context): Boolean {
        val systemEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val runtimeGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            runtimeGranted && systemEnabled
        } else {
            systemEnabled
        }
    }

    // Buka langsung halaman pengaturan Notifikasi khusus aplikasi APLIKASIKU di Setelan HP
    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        }
    }

    // Sinkronisasi ulang semua alarm berdasarkan daftar catatan terbaru dan pengaturan user
    fun syncReminders(context: Context, notes: List<CatatanHarian>, settings: AppSettings) {
        createChannels(context)
        val now = System.currentTimeMillis()
        val notifiedPrefs = context.getSharedPreferences(PREF_NOTIFIED, Context.MODE_PRIVATE)

        for (note in notes) {
            // Kalau notifikasi dimatikan atau tugas sudah dicentang selesai -> hentikan pengingat
            if (!settings.notificationsEnabled || note.selesai) {
                cancelRemindersForNote(context, note.id)
                continue
            }

            val deadlineMs = parseDeadlineInstant(note.deadline)?.toEpochMilli()
            if (deadlineMs == null || deadlineMs <= now) {
                cancelRemindersForNote(context, note.id)
                continue
            }

            val deadlineText = formatDeadlineTampilan(note.deadline)
            val remainingMs = deadlineMs - now

            // 1. Atur pengingat 24 jam sebelum deadline
            if (settings.reminder24hEnabled) {
                val trigger24h = deadlineMs - 24L * 3_600_000L
                val key24 = "n24_${note.id}_$deadlineMs"
                if (trigger24h > now) {
                    // Masih lebih dari 24 jam -> jadwalkan alarm di masa depan
                    scheduleAlarm(context, note.id, note.judul, deadlineText, false, settings.soundEnabled, trigger24h)
                } else if (remainingMs > 3_600_000L && !notifiedPrefs.getBoolean(key24, false)) {
                    // Sudah masuk rentang < 24 jam -> langsung tampilkan notifikasi sekali
                    showNotification(context, note.id, note.judul, deadlineText, false, settings.soundEnabled)
                    notifiedPrefs.edit().putBoolean(key24, true).apply()
                }
            } else {
                cancelSingleAlarm(context, note.id, isUrgent1h = false)
            }

            // 2. Atur pengingat prioritas tinggi 1 jam sebelum deadline
            if (settings.reminder1hEnabled) {
                val trigger1h = deadlineMs - 3_600_000L
                val key1 = "n1_${note.id}_$deadlineMs"
                if (trigger1h > now) {
                    scheduleAlarm(context, note.id, note.judul, deadlineText, true, settings.soundEnabled, trigger1h)
                } else if (remainingMs in 1L..3_600_000L && !notifiedPrefs.getBoolean(key1, false)) {
                    showNotification(context, note.id, note.judul, deadlineText, true, settings.soundEnabled)
                    notifiedPrefs.edit().putBoolean(key1, true).apply()
                }
            } else {
                cancelSingleAlarm(context, note.id, isUrgent1h = true)
            }
        }
    }

    // Batalkan semua alarm & hapus notifikasi yang sedang muncul di status bar untuk catatan tertentu
    fun cancelRemindersForNote(context: Context, noteId: Long) {
        cancelSingleAlarm(context, noteId, isUrgent1h = false)
        cancelSingleAlarm(context, noteId, isUrgent1h = true)
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(notificationId(noteId, false))
        nm.cancel(notificationId(noteId, true))
    }

    // Jadwalkan alarm ke Android AlarmManager (tetap jalan walau HP masuk mode hemat daya/Doze)
    private fun scheduleAlarm(
        context: Context,
        noteId: Long,
        judul: String,
        deadlineText: String,
        isUrgent1h: Boolean,
        soundEnabled: Boolean,
        triggerAtMillis: Long
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, DeadlineReminderReceiver::class.java).apply {
            putExtra(EXTRA_NOTE_ID, noteId)
            putExtra(EXTRA_TITLE, judul)
            putExtra(EXTRA_DEADLINE_TEXT, deadlineText)
            putExtra(EXTRA_IS_URGENT_1H, isUrgent1h)
            putExtra(EXTRA_SOUND_ENABLED, soundEnabled)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            notificationId(noteId, isUrgent1h),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
    }

    private fun cancelSingleAlarm(context: Context, noteId: Long, isUrgent1h: Boolean) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, DeadlineReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            notificationId(noteId, isUrgent1h),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    // Munculkan notifikasi ke panel notifikasi HP
    fun showNotification(
        context: Context,
        noteId: Long,
        judul: String,
        deadlineText: String,
        isUrgent1h: Boolean,
        soundEnabled: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
        createChannels(context)

        val channelId = when {
            isUrgent1h && soundEnabled -> CHANNEL_1H_SOUND
            isUrgent1h && !soundEnabled -> CHANNEL_1H_SILENT
            !isUrgent1h && soundEnabled -> CHANNEL_24H_SOUND
            else -> CHANNEL_24H_SILENT
        }

        // Kalau notifikasi diklik user, langsung buka aplikasi APLIKASIKU
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notificationId(noteId, isUrgent1h),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isUrgent1h) {
            "URGENT: Deadline < 1 Jam!"
        } else {
            "Pengingat Deadline (< 24 Jam)"
        }
        val message = if (isUrgent1h) {
            "\"$judul\" akan segera berakhir pada $deadlineText. Segera selesaikan!"
        } else {
            "\"$judul\" memiliki tenggat waktu pada $deadlineText."
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(if (isUrgent1h) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(if (isUrgent1h) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPi)

        if (!soundEnabled) {
            builder.setSilent(true)
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationId(noteId, isUrgent1h), builder.build())
        } catch (_: SecurityException) {
            // Aman kalau tiba-tiba izin notifikasi dicabut user di pengaturan HP
        }
    }

    // Bikin ID notifikasi unik per catatan & jenis pengingat (biar nggak saling menimpa)
    private fun notificationId(noteId: Long, isUrgent1h: Boolean): Int {
        val base = ((noteId % 100000L).toInt() * 10)
        return base + if (isUrgent1h) 1 else 2
    }
}

/**
 * BroadcastReceiver yang otomatis dipanggil sistem Android tepat ketika waktu alarm deadline tiba,
 * bahkan ketika aplikasi sedang ditutup di background.
 */
class DeadlineReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val noteId = intent.getLongExtra(DeadlineNotificationHelper.EXTRA_NOTE_ID, -1L)
        if (noteId <= 0L) return
        val judul = intent.getStringExtra(DeadlineNotificationHelper.EXTRA_TITLE) ?: "Tugas Harian"
        val deadlineText = intent.getStringExtra(DeadlineNotificationHelper.EXTRA_DEADLINE_TEXT) ?: ""
        val isUrgent1h = intent.getBooleanExtra(DeadlineNotificationHelper.EXTRA_IS_URGENT_1H, false)
        val soundEnabled = intent.getBooleanExtra(DeadlineNotificationHelper.EXTRA_SOUND_ENABLED, true)

        DeadlineNotificationHelper.showNotification(
            context = context,
            noteId = noteId,
            judul = judul,
            deadlineText = deadlineText,
            isUrgent1h = isUrgent1h,
            soundEnabled = soundEnabled
        )
    }
}
