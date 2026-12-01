@file:OptIn(ExperimentalMaterial3Api::class)

package zhiqiu.kongkim.ui

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notificationsEnabled = granted }

    LaunchedEffect(notice) {
        val current = notice ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = current.text,
            actionLabel = if (current.needExactPermission) "去设置" else null,
            duration = if (current.needExactPermission) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.openExactAlarmSettings()
        }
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

    Box(modifier = Modifier.fillMaxSize()) {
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

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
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

                SectionHeader("闹钟")
                SectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (alarm.alarms.isEmpty()) {
                            Text(
                                text = "还没有铃声。想加几条都行，早上、晚上、中午都可以，不需要的点右边删除。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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

                        Button(
                            onClick = { editingAlarm = viewModel.newAlarmTemplate() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("添加铃声")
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
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("节假日管理", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "已设 ${alarm.holidays.size} 天 · 勾选“节假日跳过”的闹钟当天不响",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        SwitchRow(
                            icon = Icons.Outlined.CalendarViewWeek,
                            title = "本周是大周",
                            subtitle = "校准一次，大周/小周闹钟即与你排班一致",
                            checked = alarm.thisWeekIsBigWeek,
                            onCheckedChange = viewModel::setThisWeekIsBigWeek
                        )

                        Text(
                            text = "条数不限，点「添加铃声」就能再加。保存后会提示下次响铃时间；到点由本应用直接播放对应版本。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (alarm.alarms.isNotEmpty() && !exactAlarmsAllowed) {
                    HintCard(
                        icon = Icons.Outlined.Warning,
                        text = "系统未允许精确闹钟，提醒可能延迟；建议开启以获得准点提醒",
                        actionLabel = "去设置",
                        onAction = viewModel::openExactAlarmSettings,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }

                if (alarm.alarms.isNotEmpty() && !batteryExempt) {
                    HintCard(
                        icon = Icons.Outlined.Warning,
                        text = "电池优化可能拦截闹钟；允许后台运行，国产机型还需开启“自启动”",
                        actionLabel = "去设置",
                        onAction = viewModel::openBatteryOptimizationSettings,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }

                if (!notificationsEnabled) {
                    HintCard(
                        icon = Icons.Outlined.Notifications,
                        text = "通知权限关闭时，到点提醒与锁屏播放控制可能不可用",
                        actionLabel = "去设置",
                        onAction = viewModel::openNotificationSettings,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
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
            Text(
                text = "%02d:%02d".format(alarm.hour, alarm.minute),
                style = MaterialTheme.typography.headlineSmall
            )
            val sub = buildList {
                if (alarm.label.isNotBlank()) add(alarm.label)
                add(repeatSummary(alarm))
                add(alarm.track.label)
            }.joinToString(" · ")
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (nextText.isNotEmpty()) {
                Text(
                    text = nextText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "删除这条铃声",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = alarm.enabled, onCheckedChange = onToggle)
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
    val context = LocalContext.current
    var draft by remember { mutableStateOf(alarm) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "新建铃声" else "编辑铃声") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 时间
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable {
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    draft = draft.copy(hour = hour, minute = minute)
                                },
                                draft.hour,
                                draft.minute,
                                true
                            ).show()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("时间", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("%02d:%02d".format(draft.hour, draft.minute),
                            style = MaterialTheme.typography.headlineMedium)
                    }
                    Icon(Icons.Filled.Schedule, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                // 标签（可选）
                OutlinedTextField(
                    value = draft.label,
                    onValueChange = { draft = draft.copy(label = it) },
                    label = { Text("备注（可选，如 晨练 / 晚练）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // 练习版本
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("练习版本", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MediaTrack.entries.forEach { option ->
                            FilterChip(
                                selected = option == draft.track,
                                onClick = { draft = draft.copy(track = option) },
                                label = { Text(option.label) }
                            )
                        }
                    }
                }

                // 重复星期
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("重复", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DAY_LABELS.forEachIndexed { index, label ->
                            val dayConst = DAY_INDEX_TO_CAL[index]
                            val selected = dayConst in draft.repeatDays
                            FilterChip(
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
                                label = { Text(label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 周奇偶
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("大小周", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WeekParity.entries.forEach { parity ->
                            FilterChip(
                                selected = draft.weekParity == parity,
                                onClick = { draft = draft.copy(weekParity = parity) },
                                label = {
                                    Text(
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
            TextButton(onClick = { onSave(draft) }) { Text("保存") }
        },
        dismissButton = {
            Row {
                if (!isNew) {
                    TextButton(onClick = onDelete) { Text("删除", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("节假日管理") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "勾选了“节假日跳过”的闹钟，在这些日期不会响。可手动增删。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                            .format(java.util.Date())
                        onAdd(today)
                    }) { Text("加今天") }
                    Button(onClick = {
                        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
                        onAdd(Sdf.format(cal.time))
                    }) { Text("加明天") }
                    Button(onClick = { showDatePicker = true }) { Text("选日期") }
                }
                if (sorted.isEmpty()) {
                    Text("暂无节假日", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                sorted.forEach { date ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(date, style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = { onRemove(date) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "删除")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val cal = Calendar.getInstance().apply { timeInMillis = millis }
                        onAdd(Sdf.format(cal.time))
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = state)
        }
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
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.SelfImprovement,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("金刚功", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "跟着口令，练完全程",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        StatusPill(isPlaying = isPlaying)
    }
}

@Composable
private fun StatusPill(isPlaying: Boolean) {
    val container = if (isPlaying) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val content = if (isPlaying) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = CircleShape, color = container, modifier = Modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying) MaterialTheme.colorScheme.primary else content)
            )
            Text(
                text = if (isPlaying) "练习中" else "待机",
                style = MaterialTheme.typography.labelLarge,
                color = content
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier
                .height(1.dp)
                .weight(1f)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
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
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 2.dp,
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
                        Text(
                            text = state.track.label,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${if (state.audioOnly) "音频" else "画面"}模式 · " + when {
                                state.errorMessage != null -> "播放异常"
                                state.isPlaying -> "正在播放"
                                else -> "已暂停"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = PlayerViewModel.formatTime(state.durationMs, state.durationMs),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                state.errorMessage?.let { message ->
                    HintCard(
                        icon = Icons.Outlined.Warning,
                        text = message,
                        actionLabel = "重试",
                        onAction = onRetry,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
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
                    FilledIconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier.size(76.dp),
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) {
                                Icons.Filled.Pause
                            } else {
                                Icons.Filled.PlayArrow
                            },
                            contentDescription = if (state.isPlaying) "暂停" else "播放",
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    SkipButton(
                        icon = Icons.Filled.Forward10,
                        description = "快进 ${SKIP_SECONDS} 秒",
                        onClick = onSkipForward
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "倍速",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(44.dp)
                    )
                    PlayerViewModel.SPEED_OPTIONS.forEach { option ->
                        FilterChip(
                            selected = option == state.speed,
                            onClick = { onSpeedChange(option) },
                            label = { Text(PlayerViewModel.formatSpeed(option)) }
                        )
                    }
                }

                TextButton(
                    onClick = onRestart,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("从头播放")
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
                    MaterialTheme.colorScheme.surfaceContainerHigh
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
            Text(
                text = "正在连接播放服务…",
                style = MaterialTheme.typography.labelLarge,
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
        IconButton(
            onClick = onToggleFullscreen,
            modifier = Modifier.size(42.dp)
        ) {
            Icon(
                imageVector = if (fullscreen) {
                    Icons.Filled.FullscreenExit
                } else {
                    Icons.Filled.Fullscreen
                },
                contentDescription = if (fullscreen) "退出全屏" else "全屏播放",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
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
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f),
                        MaterialTheme.colorScheme.surfaceContainerHighest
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
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Headphones,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "音频模式",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
        FilledTonalIconButton(
            onClick = onClick,
            modifier = Modifier.size(58.dp),
            shape = CircleShape
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = "$SKIP_SECONDS 秒",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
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
        LinearProgressIndicator(
            progress = { 0f },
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
        Slider(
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
            Text(
                text = PlayerViewModel.formatTime(positionMs, durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "-" + PlayerViewModel.formatTime(durationMs - positionMs, durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(shape)
            .background(container)
            .border(
                width = if (selected) 0.dp else 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = track.label,
                style = MaterialTheme.typography.titleMedium,
                color = content,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        Text(
            text = if (selected) "当前版本" else "切换版本",
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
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
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TimeRow(hour: Int, minute: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "提醒时间",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "%02d:%02d".format(hour, minute),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Icon(
            imageVector = Icons.Filled.Schedule,
            contentDescription = "修改提醒时间",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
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
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = contentColor
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
                modifier = Modifier.weight(1f)
            )
            if (actionLabel != null && onAction != null) {
                TextButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    Text(actionLabel, color = contentColor)
                }
            }
        }
    }
}

