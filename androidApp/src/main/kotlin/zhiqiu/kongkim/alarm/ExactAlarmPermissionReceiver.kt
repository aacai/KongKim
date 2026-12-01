package zhiqiu.kongkim.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 用户开启/关闭精确闹钟权限后，立刻按当前权限状态重排，避免闹钟继续挂着失效的旧调度 */
class ExactAlarmPermissionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED) return
        AlarmScheduler.scheduleAll(context)
    }
}
