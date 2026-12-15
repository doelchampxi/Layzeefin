package com.layzee.finance

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat

/**
 * Notifikasi auto backup (rencana 19 §4.7): HANYA saat gagal. Sukses
 * tiap hari TIDAK dinotifikasi (spam). Bila izin POST_NOTIFICATIONS
 * ditolak, pengiriman gagal diam-diam — status gagal tetap terlihat di
 * baris "Backup terakhir" di layar Data & Backup.
 */
object AutoBackupNotifier {
    private const val CHANNEL_ID = "auto_backup"
    private const val NOTIFICATION_ID = 1001

    fun notifyFailure(context: Context, reason: AutoBackupFailureReason) {
        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.set_auto_notif_channel),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }
        val reasonText = context.getString(reason.stringRes())
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.set_auto_notif_title))
            .setContentText(context.getString(R.string.set_auto_notif_text, reasonText))
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w("AutoBackupNotifier", "Izin notifikasi ditolak, lewati", e)
        }
    }
}
