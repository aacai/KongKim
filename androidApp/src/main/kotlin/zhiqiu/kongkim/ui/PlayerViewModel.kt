package zhiqiu.kongkim.ui

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutionException
import zhiqiu.kongkim.alarm.AlarmScheduler
import zhiqiu.kongkim.media.AlarmItem
import zhiqiu.kongkim.media.AlarmRules
import zhiqiu.kongkim.media.AppPreferences
import zhiqiu.kongkim.media.MediaTrack
import zhiqiu.kongkim.media.PlaybackService
import zhiqiu.kongkim.media.WeekParity
import kotlin.math.abs
import java.util.Calendar
import java.util.UUID

/** 可快退/快进的步长，单位秒 */
const val SKIP_SECONDS = 10

data class PlayerUiState(
    val track: MediaTrack = MediaTrack.NINE,
    val audioOnly: Boolean = false,
    val speed: Float = 1f,
    val isPlaying: Boolean = false,
    val isReady: Boolean = false,
    val errorMessage: String? = null,
    val durationMs: Long = 0L,
)

data class AlarmUiState(
    val alarms: List<AlarmItem> = emptyList(),
    val holidays: Set<String> = emptySet(),
    val thisWeekIsBigWeek: Boolean = true,
)

/** 保存、删除铃声后的一句反馈；缺精确闹钟权限时带「去设置」 */
data class AlarmNotice(
    val text: String,
    val needExactPermission: Boolean = false,
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPreferences(application)
    private var controller: MediaController? = null
    private var connectFuture: ListenableFuture<MediaController>? = null
    private var decoderRetries = 0

    private val _player = MutableStateFlow(
        PlayerUiState(
            track = prefs.track,
            audioOnly = prefs.audioOnly,
            speed = nearestSpeed(prefs.speed),
        )
    )
    val player: StateFlow<PlayerUiState> = _player.asStateFlow()

    /** 播放进度单独一条流：只有进度条订阅它，避免每秒两次重组整屏 */
    private val _position = MutableStateFlow(0L)
    val position: StateFlow<Long> = _position.asStateFlow()

    private val _alarm = MutableStateFlow(
        AlarmUiState(
            alarms = prefs.alarms,
            holidays = prefs.holidays,
            thisWeekIsBigWeek = prefs.bigWeekParityValue == AlarmRules.currentWeekParity(),
        )
    )
    val alarm: StateFlow<AlarmUiState> = _alarm.asStateFlow()

    private val _notice = MutableStateFlow<AlarmNotice?>(null)
    val notice: StateFlow<AlarmNotice?> = _notice.asStateFlow()

    fun consumeNotice() {
        _notice.value = null
    }

    /** 小窗开关，设置项绑定；退出应用时是否自动进 PiP 由 [shouldEnterPictureInPicture] 判断 */
    private val _pipEnabled = MutableStateFlow(prefs.pipEnabled)
    val pipEnabled: StateFlow<Boolean> = _pipEnabled.asStateFlow()

    /** 小窗模式：由 MainActivity 在进入/退出 PiP 时写入，界面据此只渲染画面 */
    private val _pipMode = MutableStateFlow(false)
    val pipMode: StateFlow<Boolean> = _pipMode.asStateFlow()

    /** 供视频画面绑定；连接完成后 [PlayerUiState.isReady] 会变为 true */
    val sessionPlayer: Player? get() = controller

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromController()
        }

        override fun onPlayerError(error: PlaybackException) {
            // 部分 ROM 的硬解解码器会偶发失败，重新 prepare 通常即可恢复
            val wasPlaying = controller?.playWhenReady == true
            if (wasPlaying && isDecoderError(error) && decoderRetries < MAX_DECODER_RETRIES) {
                decoderRetries += 1
                viewModelScope.launch {
                    delay(400)
                    retry()
                }
                return
            }
            _player.update { it.copy(errorMessage = errorText(error), isPlaying = false) }
        }
    }

    init {
        connect()
        // 被 force-stop / 清理后台后系统会撤掉所有闹钟，回到应用时自动重建
        AlarmScheduler.scheduleAll(getApplication())
        viewModelScope.launch {
            while (isActive) {
                // 状态变化走 onEvents 回调，这里只在真正播放时补一次进度，暂停就不做跨进程调用
                if (_player.value.isPlaying) publishPosition()
                delay(POSITION_POLL_MS)
            }
        }
    }

    override fun onCleared() {
        controller?.removeListener(playerListener)
        connectFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        super.onCleared()
    }

    /** 预加载播放服务，必须在界面可见时调用（Android 12+ 禁止后台 startService） */
    fun warmUpService() {
        val app = getApplication<Application>()
        val state = _player.value
        app.startService(
            PlaybackService.configIntent(
                context = app,
                track = state.track,
                audioOnly = state.audioOnly,
                speed = state.speed,
                play = false,
            )
        )
    }

    private fun connect() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        connectFuture = future
        future.addListener(
            {
                try {
                    val result = future.get()
                    controller = result
                    result.addListener(playerListener)
                    syncFromController()
                    _player.update { it.copy(isReady = true) }
                } catch (_: ExecutionException) {
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    private fun syncFromController() {
        val c = controller ?: return
        val duration = c.duration
        val speed = nearestSpeed(c.playbackParameters.speed)
        if (c.playbackState == Player.STATE_READY) {
            decoderRetries = 0
        }
        publishPosition()
        _player.update {
            it.copy(
                isPlaying = c.isPlaying,
                // 播完一套后服务会 stop()，此时 duration 变回 unset，保留上一次的值进度条才不会塌
                durationMs = if (duration == C.TIME_UNSET || duration < 0) {
                    it.durationMs
                } else {
                    duration
                },
                speed = speed,
                errorMessage = if (c.playbackState == Player.STATE_READY ||
                    c.playbackState == Player.STATE_BUFFERING
                ) {
                    null
                } else {
                    it.errorMessage
                },
            )
        }
        if (speed != prefs.speed) {
            prefs.speed = speed
        }
    }

    private fun publishPosition() {
        val position = controller?.currentPosition ?: return
        if (position != C.TIME_UNSET && position >= 0) {
            _position.value = position
        }
    }

    private fun isDecoderError(error: PlaybackException): Boolean =
        error.errorCodeName.contains("DECOD", ignoreCase = true)

    private fun errorText(error: PlaybackException): String = when {
        isDecoderError(error) -> "解码失败，请切换播放模式后重试"
        error.errorCodeName.startsWith("ERROR_CODE_IO_") -> "资源读取失败"
        else -> "播放失败，请重试"
    }

    fun togglePlay() {
        val c = controller
        if (c == null) {
            pushConfig(play = true)
            return
        }
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            pushConfig(play = true)
            c.play()
        }
    }

    /** 播放出错后重新准备并继续 */
    fun retry() {
        _player.update { it.copy(errorMessage = null) }
        val c = controller ?: return
        c.prepare()
        c.play()
    }

    fun skipBackward() = skipBy(-SKIP_SECONDS)

    fun skipForward() = skipBy(SKIP_SECONDS)

    fun skipBy(seconds: Int) {
        val state = _player.value
        val limit = if (state.durationMs > 0) state.durationMs else Long.MAX_VALUE
        seekTo((_position.value + seconds * 1000L).coerceIn(0L, limit))
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        controller?.seekTo(target)
        _position.value = target
    }

    fun restart() = seekTo(0L)

    fun setTrack(track: MediaTrack) {
        if (track == _player.value.track) return
        _position.value = 0L
        // duration 留着上一次的：清零会让进度条换成占位条，卡片高度跟着抖一下
        _player.update { it.copy(track = track) }
        pushConfig(play = _player.value.isPlaying)
    }

    fun setAudioOnly(audioOnly: Boolean) {
        if (audioOnly == _player.value.audioOnly) return
        _player.update { it.copy(audioOnly = audioOnly) }
        pushConfig(play = _player.value.isPlaying)
    }

    /** 息屏或切后台时什么都不用做：ExoPlayer 会通过 SurfaceHolder 回调自动撤掉视频输出，声音继续 */
    fun setSpeed(speed: Float) {
        val value = nearestSpeed(speed)
        if (value == _player.value.speed) return
        _player.update { it.copy(speed = value) }
        pushConfig(play = _player.value.isPlaying)
    }

    /** 小窗开关（设置项） */
    fun setPipEnabled(enabled: Boolean) {
        if (enabled == _pipEnabled.value) return
        prefs.pipEnabled = enabled
        _pipEnabled.value = enabled
    }

    /** 进入/退出小窗，由 MainActivity 写入 */
    fun setPipMode(active: Boolean) {
        _pipMode.value = active
    }

    /** 只有视频模式、正在播放、且用户没关小窗时才进 PiP；只听声音时小窗没有意义 */
    fun shouldEnterPictureInPicture(): Boolean =
        _pipEnabled.value && _player.value.isPlaying && !_player.value.audioOnly

    /** 小窗关闭按钮用：停下播放，界面回到应用页面 */
    fun pause() {
        controller?.pause()
    }

    private fun pushConfig(play: Boolean) {
        val app = getApplication<Application>()
        val state = _player.value
        prefs.track = state.track
        prefs.audioOnly = state.audioOnly
        prefs.speed = state.speed
        val args = Bundle().apply {
            putString(PlaybackService.EXTRA_TRACK, state.track.id)
            putBoolean(PlaybackService.EXTRA_AUDIO_ONLY, state.audioOnly)
            putFloat(PlaybackService.EXTRA_SPEED, state.speed)
            putBoolean(PlaybackService.EXTRA_PLAY, play)
        }
        val c = controller
        if (c != null) {
            c.sendCustomCommand(
                SessionCommand(PlaybackService.COMMAND_SET_CONFIG, Bundle.EMPTY),
                args
            )
        } else {
            app.startService(
                PlaybackService.configIntent(
                    context = app,
                    track = state.track,
                    audioOnly = state.audioOnly,
                    speed = state.speed,
                    play = play,
                )
            )
        }
    }

    // ---------- 闹钟：多条 + 重复规则 ----------

    private fun persistAlarms(list: List<AlarmItem>): AlarmScheduler.Result {
        prefs.alarms = list
        _alarm.update { it.copy(alarms = list) }
        return AlarmScheduler.scheduleAll(getApplication())
    }

    fun addAlarm(alarm: AlarmItem) {
        val result = persistAlarms(_alarm.value.alarms + alarm)
        _notice.value = noticeFor("已添加", alarm, result)
    }

    fun updateAlarm(alarm: AlarmItem) {
        val list = _alarm.value.alarms
        val idx = list.indexOfFirst { it.id == alarm.id }
        if (idx < 0) return
        val result = persistAlarms(list.toMutableList().also { it[idx] = alarm })
        _notice.value = noticeFor("已保存", alarm, result)
    }

    fun deleteAlarm(id: String) {
        val removed = _alarm.value.alarms.find { it.id == id } ?: return
        val app = getApplication<Application>()
        // 先撤掉这一条的系统闹钟，再从列表里拿掉；否则删了还会按旧时间响
        AlarmScheduler.cancel(app, removed)
        val list = _alarm.value.alarms.filter { it.id != id }
        prefs.alarms = list
        _alarm.update { it.copy(alarms = list) }
        AlarmScheduler.scheduleAll(app)
        _notice.value = AlarmNotice("已删除 %02d:%02d".format(removed.hour, removed.minute))
    }

    fun toggleAlarm(id: String, enabled: Boolean) {
        val list = _alarm.value.alarms
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return
        val updated = list[idx].copy(enabled = enabled)
        val result = persistAlarms(list.toMutableList().also { it[idx] = updated })
        if (enabled && result == AlarmScheduler.Result.INEXACT) {
            _notice.value = AlarmNotice(
                "已打开 %02d:%02d，但系统未允许精确闹钟，到点会尽量提醒、可能延迟".format(updated.hour, updated.minute),
                needExactPermission = true,
            )
        }
    }

    /** 列表上显示的下一次响铃，关着的不显示 */
    fun nextRingText(alarm: AlarmItem): String {
        if (!alarm.enabled) return ""
        if (!canScheduleExactAlarms()) return "未允许精确闹钟，可能延迟"
        val trigger = AlarmRules.nextTriggerMillis(
            alarm,
            System.currentTimeMillis(),
            _alarm.value.holidays,
            prefs.bigWeekParityValue,
        ) ?: return "按当前规则不会响"
        return "下次 ${formatTrigger(trigger)}"
    }

    private fun noticeFor(
        verb: String,
        alarm: AlarmItem,
        result: AlarmScheduler.Result,
    ): AlarmNotice {
        val time = "%02d:%02d".format(alarm.hour, alarm.minute)
        val name = alarm.label.ifBlank { "铃声" }
        if (!alarm.enabled) return AlarmNotice("$verb $name $time（未开启）")
        val trigger = AlarmRules.nextTriggerMillis(
            alarm,
            System.currentTimeMillis(),
            _alarm.value.holidays,
            prefs.bigWeekParityValue,
        )
        val whenText = when (result) {
            AlarmScheduler.Result.EXACT ->
                if (trigger == null) "按当前重复规则不会响" else "下次 ${formatTrigger(trigger)}"
            AlarmScheduler.Result.INEXACT -> {
                val next = if (trigger == null) "暂无下次时间" else "下次 ${formatTrigger(trigger)}"
                "$next，但未允许精确闹钟，可能延迟"
            }
            AlarmScheduler.Result.NONE -> "按当前重复规则不会响"
        }
        return AlarmNotice(
            "$verb $name $time，$whenText",
            needExactPermission = result == AlarmScheduler.Result.INEXACT,
        )
    }

    private fun formatTrigger(trigger: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = trigger }
        val today = Calendar.getInstance()
        val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        val day = when {
            sameDate(cal, today) -> "今天"
            sameDate(cal, tomorrow) -> "明天"
            else -> "周${DAY_LABELS[dayIndex(cal.get(Calendar.DAY_OF_WEEK))]}"
        }
        return "$day %02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }

    private fun sameDate(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun dayIndex(calendarDay: Int): Int = (calendarDay - Calendar.MONDAY + 7) % 7

    // ---------- 节假日 ----------

    fun addHoliday(date: String) {
        val set = _alarm.value.holidays + date
        prefs.holidays = set
        _alarm.update { it.copy(holidays = set) }
        AlarmScheduler.scheduleAll(getApplication())
    }

    fun removeHoliday(date: String) {
        val set = _alarm.value.holidays - date
        prefs.holidays = set
        _alarm.update { it.copy(holidays = set) }
        AlarmScheduler.scheduleAll(getApplication())
    }

    // ---------- 大小周校准 ----------

    fun setThisWeekIsBigWeek(isBigWeek: Boolean) {
        val parity = AlarmRules.currentWeekParity()
        val value = if (isBigWeek) parity else parity xor 1
        prefs.bigWeekParityValue = value
        _alarm.update { it.copy(thisWeekIsBigWeek = isBigWeek) }
        AlarmScheduler.scheduleAll(getApplication())
    }

    /** 便捷：用当前默认参数新建一条“每天”闹钟 */
    fun newAlarmTemplate(): AlarmItem = AlarmItem(
        id = UUID.randomUUID().toString(),
        hour = 7,
        minute = 0,
        track = prefs.track,
    )

    fun canScheduleExactAlarms(): Boolean = AlarmScheduler.canScheduleExact(getApplication())

    /** 从设置页返回后按最新权限状态重建闹钟 */
    fun rescheduleAlarms() {
        AlarmScheduler.scheduleAll(getApplication())
    }

    fun openExactAlarmSettings() {
        val app = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                app.startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:${app.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return
            } catch (_: ActivityNotFoundException) {
                // 部分 ROM 没有这个设置页，退到应用详情页让用户自己找
            }
        }
        openAppDetails()
    }

    fun openNotificationSettings() {
        val app = getApplication<Application>()
        try {
            app.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, app.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: ActivityNotFoundException) {
            openAppDetails()
        }
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val app = getApplication<Application>()
        val pm = app.getSystemService(PowerManager::class.java) ?: return true
        return pm.isIgnoringBatteryOptimizations(app.packageName)
    }

    fun openBatteryOptimizationSettings() {
        val app = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                app.startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${app.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return
            } catch (_: ActivityNotFoundException) {
                // 部分 ROM 不支持该意图，退到省电设置列表
            }
        }
        try {
            app.startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: ActivityNotFoundException) {
            openAppDetails()
        }
    }

    private fun openAppDetails() {
        val app = getApplication<Application>()
        app.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:${app.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    companion object {
        private val DAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

        val SPEED_OPTIONS = AppPreferences.SPEED_OPTIONS

        /** 进度轮询间隔；暂停时不轮询 */
        private const val POSITION_POLL_MS = 250L

        private const val MAX_DECODER_RETRIES = 2

        fun nearestSpeed(speed: Float): Float =
            SPEED_OPTIONS.minBy { abs(it - speed) }

        fun formatSpeed(speed: Float): String =
            if (speed == speed.toLong().toFloat()) "${speed.toLong()}×" else "${speed}×"

        fun formatTime(positionMs: Long, durationMs: Long): String {
            val ms = if (positionMs > durationMs) durationMs else positionMs
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0) {
                "%d:%02d:%02d".format(hours, minutes, seconds)
            } else {
                "%d:%02d".format(minutes, seconds)
            }
        }
    }
}
