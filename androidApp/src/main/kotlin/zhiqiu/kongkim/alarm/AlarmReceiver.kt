package zhiqiu.kongkim.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import zhiqiu.kongkim.MainActivity
import zhiqiu.kongkim.R
import zhiqiu.kongkim.media.AlarmItem
import zhiqiu.kongkim.media.AppPreferences
import zhiqiu.kongkim.media.PlaybackService

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != AlarmScheduler.ACTION_FIRE) return
        val id = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_ID) ?: return

        // 闹钟触发时进程可能在后台甚至被冻结：持一小会儿唤醒锁，确保服务能拉起来
        val pendingResult = goAsync()
        val wakeLock = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
        wakeLock?.acquire(WAKE_LOCK_TIMEOUT_MS)
        try {
            val prefs = AppPreferences(context)
            val alarm = prefs.alarms.find { it.id == id } ?: return
            // 先把这一条排到下一次合法时间（若刚被关闭，scheduleOne 会撤销它）
            AlarmScheduler.scheduleOne(context, alarm)
            if (!alarm.enabled) return
            val serviceIntent = PlaybackService.configIntent(
                context = context,
                track = alarm.track,
                audioOnly = true,
                speed = prefs.speed,
                play = true,
                alarm = true
            )
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            } catch (_: IllegalStateException) {
                // Android 12+ 后台启动前台服务可能被拦截，至少用高优先级通知把人叫醒
                showFallbackNotification(context, alarm)
            } catch (_: SecurityException) {
                showFallbackNotification(context, alarm)
            }
        } finally {
            if (wakeLock?.isHeld == true) wakeLock.release()
            pendingResult.finish()
        }
    }

    private fun showFallbackNotification(context: Context, alarm: AlarmItem) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "闹钟提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), null)
                enableVibration(true)
            }
            context.getSystemService(NotificationManager::class.java)
                ?.createNotificationChannel(channel)
        }
        val requestCode = alarm.id.hashCode() and 0x7FFFFFFF
        val openApp = PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = "%02d:%02d %s".format(
            alarm.hour,
            alarm.minute,
            alarm.label.ifBlank { alarm.track.label }
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("闹钟响起")
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setAutoCancel(false)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
            .build()
        NotificationManagerCompat.from(context).notify(requestCode, notification)
    }

    companion object {
        private const val CHANNEL_ID = "kongkim_alarm_fallback"
        private const val WAKE_LOCK_TAG = "kongkim:alarm"
        private const val WAKE_LOCK_TIMEOUT_MS = 60_000L
    }
}
