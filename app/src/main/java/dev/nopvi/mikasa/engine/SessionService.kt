package dev.nopvi.mikasa.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import dev.nopvi.mikasa.MainActivity
import dev.nopvi.mikasa.MikasaApplication
import dev.nopvi.mikasa.R

class SessionService : Service() {
    private val repo get() = (application as MikasaApplication).repository
    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("sessions", "Linux sessions and downloads", NotificationManager.IMPORTANCE_LOW))
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, 1, Intent(this, SessionService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = Notification.Builder(this, "sessions").setSmallIcon(R.drawable.ic_notification_terminal)
            .setContentTitle("MikasaLinux")
            .setContentText("${repo.sessions.value.count { it.running.value }} sessions · ${repo.work.value.size} operations")
            .setContentIntent(open).setOngoing(true).addAction(Notification.Action.Builder(null, "Stop sessions", stop).build()).build()
        if (Build.VERSION.SDK_INT >= 34) {
            val types = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                if (repo.work.value.any { it.startsWith("download:") || it.startsWith("install:") }) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
            startForeground(1, notification, types)
        } else startForeground(1, notification)
        if (intent?.action == "stop") repo.stopAll()
        return START_NOT_STICKY
    }
    override fun onTimeout(startId: Int, fgsType: Int) { repo.pauseDownloads(); stopSelf() }
    override fun onBind(intent: Intent?): IBinder? = null
}
