package com.bt2wa

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import java.io.File

/**
 * Watches the Bluetooth "received files" folders. When a new, fully received file appears,
 * it opens WhatsApp on the chosen number with the file attached.
 */
class ForwardService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val seen = HashSet<String>()
    private val lastSize = HashMap<String, Long>()
    private var baselined = false

    private val poller = object : Runnable {
        override fun run() {
            try {
                scan()
            } catch (_: Exception) {
            }
            handler.postDelayed(this, 3000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannels()
        val n = Notification.Builder(this, CH_SERVICE)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("بلوتوث إلى واتساب يعمل")
            .setContentText("بانتظار الملفات الواصلة بالبلوتوث")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(1, n)
        }
        handler.removeCallbacks(poller)
        handler.post(poller)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(poller)
        super.onDestroy()
    }

    private fun scan() {
        for (dir in Prefs.bluetoothDirs()) {
            val files = dir.listFiles() ?: continue
            for (f in files) {
                if (!f.isFile) continue
                val p = f.absolutePath
                if (seen.contains(p)) continue
                if (!baselined) {
                    // files that existed when the service started are ignored
                    seen.add(p)
                    continue
                }
                if (f.name.startsWith(".") || f.name.endsWith(".partial")) continue
                val size = f.length()
                val prev = lastSize[p]
                if (prev != null && prev == size && size > 0L) {
                    lastSize.remove(p)
                    seen.add(p)
                    onNewFile(f)
                } else {
                    lastSize[p] = size
                }
            }
        }
        baselined = true
    }

    private fun onNewFile(f: File) {
        val open = Intent(this, SendActivity::class.java).apply {
            putExtra("path", f.absolutePath)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pi = PendingIntent.getActivity(
            this,
            f.absolutePath.hashCode(),
            open,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = Notification.Builder(this, CH_FILES)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("وصل ملف جديد")
            .setContentText("اضغط لإرسال «" + f.name + "» إلى واتساب")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(f.absolutePath.hashCode(), n)

        // With the "draw over other apps" permission, WhatsApp opens by itself.
        if (Settings.canDrawOverlays(this)) {
            try {
                startActivity(open)
            } catch (_: Exception) {
            }
        }
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_SERVICE, "حالة الخدمة", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_FILES, "الملفات الواصلة", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    companion object {
        const val CH_SERVICE = "service"
        const val CH_FILES = "files"
    }
}
