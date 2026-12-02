package zhiqiu.kongkim.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CalendarViewWeek
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.window.Dialog
import zhiqiu.applewidgets.kmp.basic.DateComponents
import zhiqiu.applewidgets.kmp.basic.DatePicker
import zhiqiu.applewidgets.kmp.basic.Surface as AppleSurface
import zhiqiu.applewidgets.kmp.basic.SurfaceDefaults
import zhiqiu.applewidgets.kmp.basic.TimePicker
import zhiqiu.applewidgets.kmp.oink.basic.OinkButton
import zhiqiu.applewidgets.kmp.oink.basic.OinkButtonSize
import zhiqiu.applewidgets.kmp.oink.basic.OinkButtonVariant
import zhiqiu.applewidgets.kmp.oink.basic.OinkIcon
import zhiqiu.applewidgets.kmp.oink.basic.OinkIconButton
import zhiqiu.applewidgets.kmp.oink.basic.OinkProgress
import zhiqiu.applewidgets.kmp.oink.basic.OinkSlider
import zhiqiu.applewidgets.kmp.oink.basic.OinkSwitch
import zhiqiu.applewidgets.kmp.oink.basic.OinkText
import zhiqiu.applewidgets.kmp.oink.form.OinkTextField
import zhiqiu.applewidgets.kmp.oink.overlay.OinkToastHost
import zhiqiu.applewidgets.kmp.oink.overlay.OinkToastVariant
import zhiqiu.applewidgets.kmp.oink.overlay.rememberOinkToastState
import zhiqiu.applewidgets.kmp.oink.theme.LocalOinkContentColor
import zhiqiu.applewidgets.kmp.oink.theme.OinkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.flow.StateFlow
import zhiqiu.kongkim.media.AlarmRules
import zhiqiu.kongkim.media.AlarmItem
import zhiqiu.kongkim.media.MediaTrack
import zhiqiu.kongkim.media.WeekParity
import java.util.Calendar

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val viewModel: PlayerViewModel = viewModel()
    val player by viewModel.player.collectAsStateWithLifecycle()
    val alarm by viewModel.alarm.collectAsStateWithLifecycle()
    val pipEnabled by viewModel.pipEnabled.collectAsStateWithLifecycle()
    val pipMode by viewModel.pipMode.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var notificationsEnabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    var exactAlarmsAllowed by remember { mutableStateOf(viewModel.canScheduleExactAlarms()) }
    var batteryExempt by remember { mutableStateOf(viewModel.isIgnoringBatteryOptimizations()) }
    /** 正在编辑的闹钟：非 null 时弹编辑框；新建时是一个模板 */
    var editingAlarm by remember { mutableStateOf<AlarmItem?>(null) }
    var showHolidayManager by rememberSaveable { mutableStateOf(false) }
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val toastState = rememberOinkToastState()
    OinkToastHost(state = toastState)

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notificationsEnabled = granted }

    LaunchedEffect(notice) {
        val current = notice ?: return@LaunchedEffect
        toastState.show(
            message = current.text,
            variant = if (current.needExactPermission) OinkToastVariant.Danger else OinkToastVariant.Success,
        )
        viewModel.consumeNotice()
    }

    LaunchedEffect(Unit) {
        viewModel.warmUpService()
        val granted = NotificationManagerCompat.from(context).areNotificationsEnabled()
        notificationsEnabled = granted
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    exactAlarmsAllowed = viewModel.canScheduleExactAlarms()
                    notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
                    batteryExempt = viewModel.isIgnoringBatteryOptimizations()
                    // 用户刚在系统设置里改完权限，回来就按最新状态重建
                    viewModel.rescheduleAlarms()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize().background(OinkTheme.colors.bg)) {
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        // 小窗模式：整页只留一块黑底画面，控制交给系统小窗按钮和通知
        if (pipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                StageSurface(sessionPlayer = viewModel.sessionPlayer)
            }
            return@Box
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OinkTheme.colors.bg),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                AppHeader(isPlaying = player.isPlaying)

                NowPlayingCard(
                    state = player,
                    position = viewModel.position,
                    sessionPlayer = viewModel.sessionPlayer,
                    surfaceAttached = !fullscreen,
                    onTogglePlay = viewModel::togglePlay,
                    onSkipBackward = viewModel::skipBackward,
                    onSkipForward = viewModel::skipForward,
                    onSeek = viewModel::seekTo,
                    onRestart = viewModel::restart,
                    onSpeedChange = viewModel::setSpeed,
                    onRetry = viewModel::retry,
                    onEnterFullscreen = { fullscreen = true },
                )

                SectionHeader("练习设置")
                SectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MediaTrack.entries.forEach { option ->
                                VersionTile(
                                    track = option,
                                    selected = option == player.track,
                                    onClick = { viewModel.setTrack(option) }
                                )
                            }
                        }
                        SwitchRow(
                            icon = if (player.audioOnly) {
                                Icons.Filled.VideocamOff
                            } else {
                                Icons.Filled.Videocam
                            },
                            title = "仅音频播放",
                            subtitle = "关闭画面更省电，息屏也能继续跟练",
                            checked = player.audioOnly,
                            onCheckedChange = viewModel::setAudioOnly
                        )
                        SwitchRow(
                            icon = Icons.Filled.PictureInPictureAlt,
                            title = "退出应用时小窗播放",
                            subtitle = "视频模式下按 Home 键，自动换成小窗继续跟练",
                            checked = pipEnabled,
                            onCheckedChange = viewModel::setPipEnabled
                        )
                    }
                }

                SectionHeader("闹钟日历")
                SectionCard {
                    AlarmCalendar(
                        alarms = alarm.alarms,
                        holidays = alarm.holidays,
                        thisWeekIsBigWeek = alarm.thisWeekIsBigWeek,
                    )
                }

                SectionHeader("闹钟")
                SectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (alarm.alarms.isEmpty()) {
                            OinkText(
                                text = "还没有铃声。想加几条都行，早上、晚上、中午都可以，不需要的点右边删除。",
                                style = OinkTheme.textStyles.body,
                                color = OinkTheme.colors.text
                            )
                        }
                        alarm.alarms
                            .sortedWith(compareBy({ it.hour }, { it.minute }))
                            .forEach { item ->
                                AlarmListRow(
                                    alarm = item,
                                    nextText = viewModel.nextRingText(item),
                                    onToggle = { enabled ->
                                        viewModel.toggleAlarm(item.id, enabled)
                                        exactAlarmsAllowed = viewModel.canScheduleExactAlarms()
                                    },
                                    onClick = { editingAlarm = item },
                                    onDelete = { viewModel.deleteAlarm(item.id) },
                                )
                            }

                        OinkButton(
                            onClick = { editingAlarm = viewModel.newAlarmTemplate() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OinkIcon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            OinkText("添加铃声")
                        }

                        // 节假日管理
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showHolidayManager = true }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OinkIcon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                tint = OinkTheme.colors.text
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                OinkText("节假日管理", style = OinkTheme.textStyles.h4)
                                OinkText(
                                    text = "已设 ${alarm.holidays.size} 天 · 勾选“节假日跳过”的闹钟当天不响",
                                    style = OinkTheme.textStyles.caption,
                                    color = OinkTheme.colors.text
                                )
                            }
                            OinkIcon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = OinkTheme.colors.text
                            )
                        }

                        SwitchRow(
                            icon = Icons.Outlined.CalendarViewWeek,
                            title = "本周是大周",
                            subtitle = "校准一次，大周/小周闹钟即与你排班一致",
                            checked = alarm.thisWeekIsBigWeek,
                            onCheckedChange = viewModel::setThisWeekIsBigWeek
                        )

                        OinkText(
                            text = "条数不限，点「添加铃声」就能再加。保存后会提示下次响铃时间；到点由本应用直接播放对应版本。",
                            style = OinkTheme.textStyles.caption,
                            color = OinkTheme.colors.text
                        )
                    }
                }

                if (alarm.alarms.isNotEmpty() && !exactAlarmsAllowed) {
                    HintCard(
                        icon = Icons.Outlined.Warning,
                        text = "系统未允许精确闹钟，提醒可能延迟；建议开启以获得准点提醒",
                        actionLabel = "去设置",
                        onAction = viewModel::openExactAlarmSettings,
                        containerColor = OinkTheme.colors.dangerSoft,
                        contentColor = OinkTheme.colors.dangerText
                    )
                }

                if (alarm.alarms.isNotEmpty() && !batteryExempt) {
                    HintCard(
                        icon = Icons.Outlined.Warning,
                        text = "电池优化可能拦截闹钟；允许后台运行，国产机型还需开启“自启动”",
                        actionLabel = "去设置",
                        onAction = viewModel::openBatteryOptimizationSettings,
                        containerColor = OinkTheme.colors.dangerSoft,
                        contentColor = OinkTheme.colors.dangerText
                    )
                }

                if (!notificationsEnabled) {
                    HintCard(
                        icon = Icons.Outlined.Notifications,
                        text = "通知权限关闭时，到点提醒与锁屏播放控制可能不可用",
                        actionLabel = "去设置",
                        onAction = viewModel::openNotificationSettings,
                        containerColor = OinkTheme.colors.well,
                        contentColor = OinkTheme.colors.text
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }

        if (fullscreen) {
            FullscreenPlayer(
                state = player,
                position = viewModel.position,
                sessionPlayer = viewModel.sessionPlayer,
                onTogglePlay = viewModel::togglePlay,
                onSkipBackward = viewModel::skipBackward,
                onSkipForward = viewModel::skipForward,
                onSeek = viewModel::seekTo,
                onRestart = viewModel::restart,
                onRetry = viewModel::retry,
                onSpeedChange = viewModel::setSpeed,
                onExit = { fullscreen = false }
            )
        }
        }
    }

    editingAlarm?.let { draft ->
        AlarmEditorDialog(
            alarm = draft,
            isNew = !alarm.alarms.any { it.id == draft.id },
            onDismiss = { editingAlarm = null },
            onSave = { updated ->
                if (alarm.alarms.any { it.id == updated.id }) {
                    viewModel.updateAlarm(updated)
                } else {
                    viewModel.addAlarm(updated)
                }
                editingAlarm = null
            },
            onDelete = {
                viewModel.deleteAlarm(draft.id)
                editingAlarm = null
            }
        )
    }

    if (showHolidayManager) {
        HolidayManagerDialog(
            holidays = alarm.holidays,
            onAdd = viewModel::addHoliday,
            onRemove = viewModel::removeHoliday,
            onDismiss = { showHolidayManager = false }
        )
    }
}

// ===================== 闹钟相关 UI =====================

/** 一周七天标签，索引 0..6 对应周一到周日 */
private val DAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")
/** Calendar 星期常量(SUNDAY=1..SATURDAY=7) → DAY_LABELS 索引(0..6) */
private fun dayIndex(calendarDay: Int): Int = (calendarDay - Calendar.MONDAY + 7) % 7

/** 把一条闹钟的重复规则翻译成人话 */
private fun repeatSummary(alarm: AlarmItem): String {
    val days = alarm.repeatDays
    val base = when {
        days == AlarmItem.DEFAULT_DAYS -> "每天"
        days == setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY) -> "工作日"
        days == setOf(Calendar.SATURDAY, Calendar.SUNDAY) -> "周末"
        days.isEmpty() -> "不重复"
        else -> days.sortedBy { dayIndex(it) }.joinToString("") { DAY_LABELS[dayIndex(it)] }
    }
    val prefix = when (alarm.weekParity) {
        WeekParity.BIG_WEEK -> "大周·"
        WeekParity.SMALL_WEEK -> "小周·"
        WeekParity.EVERY -> ""
    }
    return prefix + base + if (alarm.skipOnHoliday) " · 节假日跳过" else ""
}

@Composable
private fun AlarmListRow(
    alarm: AlarmItem,
    nextText: String,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            OinkText(
                text = "%02d:%02d".format(alarm.hour, alarm.minute),
                style = OinkTheme.textStyles.h3
            )
            val sub = buildList {
                if (alarm.label.isNotBlank()) add(alarm.label)
                add(repeatSummary(alarm))
                add(alarm.track.label)
            }.joinToString(" · ")
            OinkText(
                text = sub,
                style = OinkTheme.textStyles.caption,
                color = OinkTheme.colors.text
            )
            if (nextText.isNotEmpty()) {
                OinkText(
                    text = nextText,
                    style = OinkTheme.textStyles.caption,
                    color = OinkTheme.colors.accent
                )
            }
        }
        OinkIconButton(
            icon = Icons.Filled.Delete,
            onClick = onDelete,
            contentDescription = "删除这条铃声",
        )
        OinkSwitch(checked = alarm.enabled, onCheckedChange = onToggle)
    }
}

@Composable
private fun AlarmEditorDialog(
    alarm: AlarmItem,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (AlarmItem) -> Unit,
    onDelete: () -> Unit,
) {
    var draft by remember { mutableStateOf(alarm) }

    ModalDialog(
        onDismissRequest = onDismiss,
        title = { OinkText(if (isNew) "新建铃声" else "编辑铃声") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 时间：okui 提供的滚轮选择器
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    OinkText("时间", style = OinkTheme.textStyles.label, color = OinkTheme.colors.text)
                    TimePicker(
                        hour = draft.hour,
                        minute = draft.minute,
                        onValueChange = { h, m -> draft = draft.copy(hour = h, minute = m) },
                    )
                }

                // 标签（可选）
                LabeledField(
                    value = draft.label,
                    onValueChange = { draft = draft.copy(label = it) },
                    label = { OinkText("备注（可选，如 晨练 / 晚练）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // 练习版本
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OinkText("练习版本", style = OinkTheme.textStyles.label,
                        color = OinkTheme.colors.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MediaTrack.entries.forEach { option ->
                            ChoiceChip(
                                selected = option == draft.track,
                                onClick = { draft = draft.copy(track = option) },
                                label = { OinkText(option.label) }
                            )
                        }
                    }
                }

                // 重复星期
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OinkText("重复", style = OinkTheme.textStyles.label,
                        color = OinkTheme.colors.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DAY_LABELS.forEachIndexed { index, label ->
                            val dayConst = DAY_INDEX_TO_CAL[index]
                            val selected = dayConst in draft.repeatDays
                            ChoiceChip(
                                selected = selected,
                                onClick = {
                                    draft = draft.copy(
                                        repeatDays = if (selected) {
                                            draft.repeatDays - dayConst
                                        } else {
                                            draft.repeatDays + dayConst
                                        }
                                    )
                                },
                                label = { OinkText(label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 周奇偶
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OinkText("大小周", style = OinkTheme.textStyles.label,
                        color = OinkTheme.colors.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WeekParity.entries.forEach { parity ->
                            ChoiceChip(
                                selected = draft.weekParity == parity,
                                onClick = { draft = draft.copy(weekParity = parity) },
                                label = {
                                    OinkText(
                                        when (parity) {
                                            WeekParity.EVERY -> "每周"
                                            WeekParity.BIG_WEEK -> "仅大周"
                                            WeekParity.SMALL_WEEK -> "仅小周"
                                        }
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 节假日跳过
                SwitchRow(
                    icon = Icons.Outlined.CalendarMonth,
                    title = "节假日跳过",
                    subtitle = "当天是节假日时不响",
                    checked = draft.skipOnHoliday,
                    onCheckedChange = { draft = draft.copy(skipOnHoliday = it) }
                )
            }
        },
        confirmButton = {
            OinkButton(
                onClick = { onSave(draft) },
                variant = OinkButtonVariant.Accent,
            ) {
                OinkText("保存", color = OinkTheme.colors.onAccent)
            }
        },
        dismissButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!isNew) {
                    OinkButton(
                        onClick = onDelete,
                        variant = OinkButtonVariant.Soft,
                    ) {
                        OinkText("删除", color = OinkTheme.colors.danger)
                    }
                }
                OinkButton(
                    onClick = onDismiss,
                    variant = OinkButtonVariant.Soft,
                ) {
                    OinkText("取消", color = OinkTheme.colors.text)
                }
            }
        }
    )
}

/** 周一到周日(Calendar 常量) 的索引映射：DAY_INDEX_TO_CAL[0]=MONDAY ... [6]=SUNDAY */
private val DAY_INDEX_TO_CAL = listOf(
    Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY,
    Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
)

@Composable
private fun HolidayManagerDialog(
    holidays: Set<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val sorted = holidays.sortedDescending()

    ModalDialog(
        onDismissRequest = onDismiss,
        title = { OinkText("节假日管理") },
        dismissButton = {
            OinkButton(
                onClick = onDismiss,
                variant = OinkButtonVariant.Soft,
            ) {
                OinkText("取消", color = OinkTheme.colors.text)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OinkText(
                    "勾选了“节假日跳过”的闹钟，在这些日期不会响。可手动增删。",
                    style = OinkTheme.textStyles.caption,
                    color = OinkTheme.colors.text
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OinkButton(onClick = {
                        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                            .format(java.util.Date())
                        onAdd(today)
                    }) { OinkText("加今天") }
                    OinkButton(onClick = {
                        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
                        onAdd(Sdf.format(cal.time))
                    }) { OinkText("加明天") }
                    OinkButton(onClick = { showDatePicker = true }) { OinkText("选日期") }
                }
                if (sorted.isEmpty()) {
                    OinkText("暂无节假日", style = OinkTheme.textStyles.body,
                        color = OinkTheme.colors.text)
                }
                sorted.forEach { date ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OinkText(date, style = OinkTheme.textStyles.bodyLarge,
                            modifier = Modifier.weight(1f))
                        OinkIconButton(
                            icon = Icons.Filled.Delete,
                            onClick = { onRemove(date) },
                            contentDescription = "删除",
                        )
                    }
                }
            }
        },
        confirmButton = {
            OinkButton(
                onClick = onDismiss,
                variant = OinkButtonVariant.Accent,
            ) {
                OinkText("完成", color = OinkTheme.colors.onAccent)
            }
        }
    )

    if (showDatePicker) {
        val today = Calendar.getInstance()
        var picked by remember {
            mutableStateOf(
                DateComponents(
                    year = today.get(Calendar.YEAR),
                    month = today.get(Calendar.MONTH) + 1,
                    day = today.get(Calendar.DAY_OF_MONTH),
                )
            )
        }
        ModalDialog(
            onDismissRequest = { showDatePicker = false },
            title = { OinkText("选择日期", style = OinkTheme.textStyles.h4) },
            text = { DatePicker(value = picked, onValueChange = { picked = it }) },
            confirmButton = {
                OinkButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply {
                            clear()
                            set(picked.year, picked.month - 1, picked.day)
                        }
                        onAdd(Sdf.format(cal.time))
                        showDatePicker = false
                    },
                    variant = OinkButtonVariant.Accent,
                ) {
                    OinkText("确定", color = OinkTheme.colors.onAccent)
                }
            },
            dismissButton = {
                OinkButton(
                    onClick = { showDatePicker = false },
                    variant = OinkButtonVariant.Soft,
                ) {
                    OinkText("取消", color = OinkTheme.colors.text)
                }
            },
        )
    }
}

/** 与 AlarmRules 同格式的日期串，供节假日对话框复用 */
private val Sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)

@Composable
private fun AppHeader(isPlaying: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(OinkTheme.colors.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            OinkIcon(
                imageVector = Icons.Filled.SelfImprovement,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = OinkTheme.colors.accentText
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            OinkText("金刚功", style = OinkTheme.textStyles.h3)
            OinkText(
                text = "跟着口令，练完全程",
                style = OinkTheme.textStyles.caption,
                color = OinkTheme.colors.text
            )
        }
        StatusPill(isPlaying = isPlaying)
    }
}

@Composable
private fun StatusPill(isPlaying: Boolean) {
    val container = if (isPlaying) {
        OinkTheme.colors.accentSoft
    } else {
        OinkTheme.colors.well
    }
    val content = if (isPlaying) {
        OinkTheme.colors.accentText
    } else {
        OinkTheme.colors.text
    }
    Panel(shape = CircleShape, color = container, modifier = Modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying) OinkTheme.colors.accent else content)
            )
            OinkText(
                text = if (isPlaying) "练习中" else "待机",
                style = OinkTheme.textStyles.label,
                color = content
            )
        }
    }
}

private data class CalendarDay(
    val day: Int,
    val inMonth: Boolean,
    val hasAlarm: Boolean,
    val holiday: Boolean,
)

@Composable
private fun AlarmCalendar(
    alarms: List<AlarmItem>,
    holidays: Set<String>,
    thisWeekIsBigWeek: Boolean,
) {
    var month by remember {
        mutableStateOf(
            Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        )
    }
    val parity = AlarmRules.currentWeekParity().let { if (thisWeekIsBigWeek) it else 1 - it }
    val days = remember(month, alarms, holidays, parity) {
        buildCalendarDays(month, alarms, holidays, parity)
    }
    val today = remember { Calendar.getInstance() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OinkIconButton(
                icon = Icons.Filled.ChevronLeft,
                onClick = { month = (month.clone() as Calendar).apply { add(Calendar.MONTH, -1) } },
                contentDescription = "上个月",
            )
            OinkText(
                text = "%d年%d月".format(month.get(Calendar.YEAR), month.get(Calendar.MONTH) + 1),
                style = OinkTheme.textStyles.h4,
                color = OinkTheme.colors.text,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
            )
            OinkIconButton(
                icon = Icons.Filled.ChevronRight,
                onClick = { month = (month.clone() as Calendar).apply { add(Calendar.MONTH, 1) } },
                contentDescription = "下个月",
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                OinkText(
                    text = label,
                    style = OinkTheme.textStyles.caption,
                    color = OinkTheme.colors.text,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
            }
        }
        days.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { day ->
                    val isToday = day.inMonth &&
                        day.day == today.get(Calendar.DAY_OF_MONTH) &&
                        month.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                        month.get(Calendar.MONTH) == today.get(Calendar.MONTH)
                    val background = when {
                        isToday -> OinkTheme.colors.accentSoft
                        day.holiday -> OinkTheme.colors.dangerSoft
                        day.hasAlarm -> OinkTheme.colors.well
                        else -> Color.Transparent
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(background),
                        contentAlignment = Alignment.Center,
                    ) {
                        OinkText(
                            text = day.day.toString(),
                            style = OinkTheme.textStyles.caption,
                            color = OinkTheme.colors.text.copy(alpha = if (day.inMonth) 1f else 0.4f),
                        )
                        if (day.hasAlarm) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .align(Alignment.BottomCenter)
                                    .clip(CircleShape)
                                    .background(OinkTheme.colors.accent),
                            )
                        }
                    }
                }
            }
        }
        OinkText(
            text = "底部圆点表示当天有闹钟；浅红色为节假日",
            style = OinkTheme.textStyles.caption,
            color = OinkTheme.colors.text,
        )
    }
}

private fun buildCalendarDays(
    month: Calendar,
    alarms: List<AlarmItem>,
    holidays: Set<String>,
    bigWeekParity: Int,
): List<CalendarDay> {
    val cal = (month.clone() as Calendar).apply {
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val offset = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
    cal.add(Calendar.DAY_OF_MONTH, -offset)
    return (0 until 42).map {
        CalendarDay(
            day = cal.get(Calendar.DAY_OF_MONTH),
            inMonth = cal.get(Calendar.MONTH) == month.get(Calendar.MONTH) &&
                cal.get(Calendar.YEAR) == month.get(Calendar.YEAR),
            hasAlarm = alarms.any { alarm -> AlarmRules.matches(alarm, cal, holidays, bigWeekParity) },
            holiday = AlarmRules.isHoliday(cal, holidays),
        ).also { cal.add(Calendar.DAY_OF_MONTH, 1) }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OinkText(
            text = title,
            style = OinkTheme.textStyles.h4,
            color = OinkTheme.colors.text
        )
        Box(
            modifier = Modifier
                .height(1.dp)
                .weight(1f)
                .background(OinkTheme.colors.line)
        )
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Panel(
        shape = RoundedCornerShape(24.dp),
        color = OinkTheme.colors.wellHi,
        modifier = Modifier.fillMaxWidth()
    ) { content() }
}

@Composable
private fun NowPlayingCard(
    state: PlayerUiState,
    position: StateFlow<Long>,
    sessionPlayer: Player?,
    surfaceAttached: Boolean,
    onTogglePlay: () -> Unit,
    onSkipBackward: () -> Unit,
    onSkipForward: () -> Unit,
    onSeek: (Long) -> Unit,
    onRestart: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onRetry: () -> Unit,
    onEnterFullscreen: () -> Unit,
) {
    Panel(
        shape = RoundedCornerShape(28.dp),
        color = OinkTheme.colors.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            MediaStage(
                state = state,
                sessionPlayer = sessionPlayer,
                surfaceAttached = surfaceAttached,
                onTogglePlay = onTogglePlay,
                onEnterFullscreen = onEnterFullscreen
            )
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        OinkText(
                            text = state.track.label,
                            style = OinkTheme.textStyles.h3
                        )
                        OinkText(
                            text = "${if (state.audioOnly) "音频" else "画面"}模式 · " + when {
                                state.errorMessage != null -> "播放异常"
                                state.isPlaying -> "正在播放"
                                else -> "已暂停"
                            },
                            style = OinkTheme.textStyles.caption,
                            color = OinkTheme.colors.text
                        )
                    }
                    OinkText(
                        text = PlayerViewModel.formatTime(state.durationMs, state.durationMs),
                        style = OinkTheme.textStyles.label,
                        color = OinkTheme.colors.text
                    )
                }

                state.errorMessage?.let { message ->
                    HintCard(
                        icon = Icons.Outlined.Warning,
                        text = message,
                        actionLabel = "重试",
                        onAction = onRetry,
                        containerColor = OinkTheme.colors.dangerSoft,
                        contentColor = OinkTheme.colors.dangerText
                    )
                }

                PositionScrubber(
                    position = position,
                    durationMs = state.durationMs,
                    onSeek = onSeek
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkipButton(
                        icon = Icons.Filled.Replay10,
                        description = "后退 ${SKIP_SECONDS} 秒",
                        onClick = onSkipBackward
                    )
                    OinkButton(
                        onClick = onTogglePlay,
                        modifier = Modifier.size(76.dp),
                        variant = OinkButtonVariant.Accent,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        OinkIcon(
                            imageVector = if (state.isPlaying) {
                                Icons.Filled.Pause
                            } else {
                                Icons.Filled.PlayArrow
                            },
                            contentDescription = if (state.isPlaying) "暂停" else "播放",
                            modifier = Modifier.size(38.dp),
                            tint = OinkTheme.colors.onAccent,
                        )
                    }
                    SkipButton(
                        icon = Icons.Filled.Forward10,
                        description = "快进 ${SKIP_SECONDS} 秒",
                        onClick = onSkipForward
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OinkText(
                        text = "倍速",
                        style = OinkTheme.textStyles.label,
                        color = OinkTheme.colors.text,
                        modifier = Modifier.width(44.dp)
                    )
                    PlayerViewModel.SPEED_OPTIONS.forEach { option ->
                        ChoiceChip(
                            selected = option == state.speed,
                            onClick = { onSpeedChange(option) },
                            label = { OinkText(PlayerViewModel.formatSpeed(option)) }
                        )
                    }
                }

                ActionText(
                    onClick = onRestart,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    OinkIcon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    OinkText("从头播放")
                }
            }
        }
    }
}

@Composable
private fun MediaStage(
    state: PlayerUiState,
    sessionPlayer: Player?,
    surfaceAttached: Boolean,
    onTogglePlay: () -> Unit,
    onEnterFullscreen: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(
                if (state.audioOnly) {
                    OinkTheme.colors.well
                } else {
                    Color.Black
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // 同一时刻只能有一个 PlayerView 占着这条视频输出，全屏时卡片这边先让位
        if (surfaceAttached) {
            StageSurface(sessionPlayer = sessionPlayer, onTogglePlay = onTogglePlay)
        }
        if (sessionPlayer == null) {
            OinkText(
                text = "正在连接播放服务…",
                style = OinkTheme.textStyles.label,
                color = Color.White
            )
        }
        if (state.audioOnly) {
            AudioModeOverlay()
        } else if (surfaceAttached) {
            StageControls(
                fullscreen = false,
                onToggleFullscreen = onEnterFullscreen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }
    }
}

@Composable
private fun StageSurface(
    sessionPlayer: Player?,
    onTogglePlay: () -> Unit = {},
) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                // 换曲、播完后重新 prepare 都会 reset，默认亮出黑色快门，保留上一帧就不闪
                setKeepContentOnPlayerReset(true)
            }
        },
        update = { view ->
            // setPlayer 会先解绑再重绑 Surface，重组一次就闪一下，只在实例真变了时才设
            if (view.player !== sessionPlayer) {
                view.player = sessionPlayer
            }
            view.setOnClickListener { onTogglePlay() }
        },
        onRelease = { view ->
            // 离开这个界面时解绑 Surface，别把解码输出留在内存里
            view.player = null
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun StageControls(
    fullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center
    ) {
        OinkIconButton(
            icon = if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
            onClick = onToggleFullscreen,
            modifier = Modifier.size(42.dp),
            contentDescription = if (fullscreen) "退出全屏" else "全屏播放",
        )
    }
}

@Composable
private fun AudioModeOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        OinkTheme.colors.accentSoft.copy(alpha = 0.30f),
                        OinkTheme.colors.well2
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(OinkTheme.colors.surface),
                contentAlignment = Alignment.Center
            ) {
                OinkIcon(
                    imageVector = Icons.Filled.Headphones,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = OinkTheme.colors.text
                )
            }
            OinkText(
                text = "音频模式",
                style = OinkTheme.textStyles.label,
                color = OinkTheme.colors.text
            )
        }
    }
}

@Composable
private fun SkipButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        OinkButton(
            onClick = onClick,
            modifier = Modifier.size(58.dp),
            insideMargin = PaddingValues(0.dp),
        ) {
            OinkIcon(
                imageVector = icon,
                contentDescription = description,
                modifier = Modifier.size(28.dp),
            )
        }
        OinkText(
            text = "$SKIP_SECONDS 秒",
            style = OinkTheme.textStyles.micro,
            color = OinkTheme.colors.text
        )
    }
}

@Composable
private fun PositionScrubber(
    position: StateFlow<Long>,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (durationMs <= 0L) {
        OinkProgress(
            progress = 0f,
            modifier = modifier
                .fillMaxWidth()
                .height(4.dp)
        )
        return
    }
    // 进度单独订阅：每秒四次的跳动只重组这一块，不再牵动整张卡片
    val positionMs by position.collectAsStateWithLifecycle()
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    val shown = (dragPosition ?: positionMs.toFloat()).coerceIn(0f, durationMs.toFloat())
    Column(modifier = modifier) {
        OinkSlider(
            value = shown,
            onValueChange = { dragPosition = it },
            onValueChangeFinished = {
                dragPosition?.let { onSeek(it.toLong()) }
                dragPosition = null
            },
            valueRange = 0f..durationMs.toFloat(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OinkText(
                text = PlayerViewModel.formatTime(positionMs, durationMs),
                style = OinkTheme.textStyles.caption,
                color = OinkTheme.colors.text
            )
            OinkText(
                text = "-" + PlayerViewModel.formatTime(durationMs - positionMs, durationMs),
                style = OinkTheme.textStyles.caption,
                color = OinkTheme.colors.text
            )
        }
    }
}

@Composable
private fun RowScope.VersionTile(
    track: MediaTrack,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val container = if (selected) {
        OinkTheme.colors.accentSoft
    } else {
        OinkTheme.colors.well
    }
    val content = if (selected) {
        OinkTheme.colors.accentText
    } else {
        OinkTheme.colors.text
    }
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(shape)
            .background(container)
            .border(
                width = if (selected) 0.dp else 1.dp,
                color = OinkTheme.colors.line,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OinkText(
                text = track.label,
                style = OinkTheme.textStyles.h4,
                color = content,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                OinkIcon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = OinkTheme.colors.accent
                )
            }
        }
        OinkText(
            text = if (selected) "当前版本" else "切换版本",
            style = OinkTheme.textStyles.micro,
            color = if (selected) {
                OinkTheme.colors.accent
            } else {
                OinkTheme.colors.text
            }
        )
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(OinkTheme.colors.well2),
            contentAlignment = Alignment.Center
        ) {
            OinkIcon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = OinkTheme.colors.text
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            OinkText(title, style = OinkTheme.textStyles.h4)
            OinkText(
                text = subtitle,
                style = OinkTheme.textStyles.caption,
                color = OinkTheme.colors.text
            )
        }
        Spacer(Modifier.width(12.dp))
        OinkSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TimeRow(hour: Int, minute: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(OinkTheme.colors.well)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            OinkText(
                text = "提醒时间",
                style = OinkTheme.textStyles.caption,
                color = OinkTheme.colors.text
            )
            OinkText(
                text = "%02d:%02d".format(hour, minute),
                style = OinkTheme.textStyles.h2,
                color = OinkTheme.colors.text
            )
        }
        OinkIcon(
            imageVector = Icons.Filled.Schedule,
            contentDescription = "修改提醒时间",
            tint = OinkTheme.colors.text
        )
    }
}

@Composable
private fun HintCard(
    icon: ImageVector,
    text: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    containerColor: Color,
    contentColor: Color,
) {
    Panel(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OinkIcon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = contentColor
            )
            Spacer(Modifier.width(12.dp))
            OinkText(
                text = text,
                style = OinkTheme.textStyles.caption,
                color = contentColor,
                modifier = Modifier.weight(1f)
            )
            if (actionLabel != null && onAction != null) {
                ActionText(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    OinkText(actionLabel, color = contentColor)
                }
            }
        }
    }
}

@Composable
private fun Panel(
    modifier: Modifier = Modifier,
    color: Color = OinkTheme.colors.card,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(20.dp),
    content: @Composable () -> Unit,
) {
    AppleSurface(
        modifier = modifier,
        shape = shape,
        colors = SurfaceDefaults.surfaceColors(containerColor = color),
        content = content,
    )
}

@Composable
private fun ChoiceChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background = if (selected) OinkTheme.colors.accentFill else OinkTheme.colors.fill
    val foreground = if (selected) OinkTheme.colors.onAccent else OinkTheme.colors.text
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalOinkContentColor provides foreground) {
            label()
        }
    }
}

@Composable
private fun ActionText(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable RowScope.() -> Unit,
) {
    OinkButton(
        onClick = onClick,
        modifier = modifier,
        variant = OinkButtonVariant.Ghost,
        size = OinkButtonSize.Sm,
        insideMargin = contentPadding,
        content = content,
    )
}

@Composable
private fun LabeledField(
    value: String,
    onValueChange: (String) -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
) {
    Column(modifier = modifier) {
        Box(Modifier.padding(bottom = 4.dp)) { label() }
        OinkTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = singleLine,
        )
    }
}

@Composable
private fun ModalDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismissRequest) {
        Panel(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                title()
                text()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    dismissButton()
                    confirmButton()
                }
            }
        }
    }
}

