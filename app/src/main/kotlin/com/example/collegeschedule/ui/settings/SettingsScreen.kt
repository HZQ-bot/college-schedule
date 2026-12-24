package com.example.collegeschedule.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.collegeschedule.capture.ScheduleNotificationListener
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
  val context = LocalContext.current
  val settings by viewModel.settings.collectAsStateWithLifecycle()

  var hasNotifyAccess by remember { mutableStateOf(ScheduleNotificationListener.isAccessGranted(context)) }
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    hasNotifyAccess = ScheduleNotificationListener.isAccessGranted(context)
  }

  var showStartPicker by remember { mutableStateOf(false) }
  var showPeriodTimesDialog by remember { mutableStateOf(false) }
  var editingPeriodIndex by remember { mutableStateOf<Int?>(null) }
  var showUrlDialog by remember { mutableStateOf(false) }
  var showWhitelistDialog by remember { mutableStateOf(false) }
  var showBlacklistDialog by remember { mutableStateOf(false) }
  var showAiDialog by remember { mutableStateOf(false) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var clearedNotice by remember { mutableStateOf(false) }

  Scaffold(
    topBar = { TopAppBar(title = { Text("设置") }) },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      item {
        ListItem(
          headlineContent = { Text("学期第一周周一") },
          supportingContent = { Text(settings.semesterStartDate.toString()) },
          modifier = Modifier.clickable { showStartPicker = true },
        )
      }
      item {
        ListItem(
          headlineContent = { Text("总周数") },
          trailingContent = {
            Row {
              TextButton(
                onClick = { viewModel.setTotalWeeks(settings.totalWeeks - 1) },
                enabled = settings.totalWeeks > 1,
              ) { Text("-") }
              Text("${settings.totalWeeks} 周", modifier = Modifier.padding(top = 12.dp))
              TextButton(
                onClick = { viewModel.setTotalWeeks(settings.totalWeeks + 1) },
                enabled = settings.totalWeeks < 30,
              ) { Text("+") }
            }
          },
        )
      }
      item {
        ListItem(
          headlineContent = { Text("每天节数") },
          trailingContent = {
            Row {
              TextButton(
                onClick = { viewModel.setPeriodsPerDay(settings.periodsPerDay - 1) },
                enabled = settings.periodsPerDay > 4,
              ) { Text("-") }
              Text("${settings.periodsPerDay} 节", modifier = Modifier.padding(top = 12.dp))
              TextButton(
                onClick = { viewModel.setPeriodsPerDay(settings.periodsPerDay + 1) },
                enabled = settings.periodsPerDay < 16,
              ) { Text("+") }
            }
          },
        )
      }
      item {
        ListItem(
          headlineContent = { Text("每节课上课时间") },
          supportingContent = { Text("点击查看或修改各节起止时间") },
          modifier = Modifier.clickable { showPeriodTimesDialog = true },
        )
      }
      item { HorizontalDivider() }
      item {
        ListItem(
          headlineContent = { Text("显示周末") },
          trailingContent = {
            Switch(
              checked = settings.showWeekend,
              onCheckedChange = { viewModel.setShowWeekend(it) },
            )
          },
        )
      }
      item {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
          Text("课前提醒", style = MaterialTheme.typography.bodyLarge)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "关闭", 5 to "5分钟", 10 to "10分钟", 15 to "15分钟", 30 to "30分钟").forEach { (m, label) ->
              FilterChip(
                selected = settings.courseRemindMinutes == m,
                onClick = { viewModel.setCourseRemindMinutes(m) },
                label = { Text(label) },
              )
            }
          }
        }
      }
      item { HorizontalDivider() }
      item {
        Text(
          text = "消息自动识别日程（学习通 / QQ）",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
        )
      }
      item {
        ListItem(
          headlineContent = { Text("通知使用权") },
          supportingContent = {
            Text(
              if (hasNotifyAccess) "已授权（可读取学习通与 QQ 通知）"
              else "未授权（点击前往系统设置开启）",
            )
          },
          modifier = Modifier.clickable { ScheduleNotificationListener.openAccessSettings(context) },
        )
      }
      item {
        ListItem(
          headlineContent = { Text("启用消息自动识别") },
          supportingContent = { Text("收到相关通知时自动解析时间与地点") },
          trailingContent = {
            Switch(
              checked = settings.notifyCaptureEnabled,
              onCheckedChange = { enabled ->
                viewModel.setNotifyCaptureEnabled(enabled)
                if (enabled && !hasNotifyAccess) {
                  ScheduleNotificationListener.openAccessSettings(context)
                }
              },
            )
          },
        )
      }
      item {
        ListItem(
          headlineContent = { Text("监听超星学习通") },
          trailingContent = {
            Switch(
              checked = settings.captureChaoxing,
              onCheckedChange = { viewModel.setCaptureChaoxing(it) },
            )
          },
        )
      }
      item {
        ListItem(
          headlineContent = { Text("监听 QQ / TIM") },
          trailingContent = {
            Switch(
              checked = settings.captureQq,
              onCheckedChange = { viewModel.setCaptureQq(it) },
            )
          },
        )
      }
      item {
        ListItem(
          headlineContent = { Text("识别后自动加入日程") },
          supportingContent = {
            Text(if (settings.autoAddSchedule) "已开启：直接入库并弹通知" else "已关闭：先进入日程页待确认列表")
          },
          trailingContent = {
            Switch(
              checked = settings.autoAddSchedule,
              onCheckedChange = { viewModel.setAutoAddSchedule(it) },
            )
          },
        )
      }
      item {
        ListItem(
          headlineContent = { Text("群名 / 发送者白名单") },
          supportingContent = {
            Text(settings.senderWhitelist.ifBlank { "未限制（推荐填写班级群、课程群关键词，用逗号分隔）" })
          },
          modifier = Modifier.clickable { showWhitelistDialog = true },
        )
      }
      item {
        ListItem(
          headlineContent = { Text("忽略关键词黑名单") },
          supportingContent = {
            Text(settings.keywordBlacklist.ifBlank { "未设置（命中的闲聊/广告消息会被忽略）" })
          },
          modifier = Modifier.clickable { showBlacklistDialog = true },
        )
      }
      item {
        ListItem(
          headlineContent = { Text("AI 增强识别（OpenAI 兼容接口）") },
          supportingContent = {
            val status = if (settings.aiEnabled && settings.aiApiKey.isNotBlank()) {
              "已启用 · ${settings.aiModel}（失败自动回退本地规则）"
            } else {
              "未配置（当前使用免费离线本地规则）"
            }
            Text(status)
          },
          modifier = Modifier.clickable { showAiDialog = true },
        )
      }
      item { HorizontalDivider() }
      item {
        ListItem(
          headlineContent = { Text("教务系统地址") },
          supportingContent = { Text(settings.jwxtUrl.ifBlank { "未设置（点击填写学校教务系统网址）" }) },
          modifier = Modifier.clickable { showUrlDialog = true },
        )
      }
      item {
        OutlinedButton(
          onClick = { showClearConfirm = true },
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
          Text("清空导入的课程")
        }
      }
    }
  }

  if (showStartPicker) {
    val pickerState = rememberDatePickerState(
      initialSelectedDateMillis = settings.semesterStartDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
      onDismissRequest = { showStartPicker = false },
      confirmButton = {
        TextButton(onClick = {
          pickerState.selectedDateMillis?.let { millis ->
            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
            viewModel.setSemesterStartDate(picked)
          }
          showStartPicker = false
        }) { Text("确定") }
      },
      dismissButton = { TextButton(onClick = { showStartPicker = false }) { Text("取消") } },
    ) { DatePicker(state = pickerState) }
  }

  if (showPeriodTimesDialog) {
    AlertDialog(
      onDismissRequest = { showPeriodTimesDialog = false },
      title = { Text("每节课时间") },
      text = {
        LazyColumn {
          itemsIndexed(settings.periodTimes) { index, pt ->
            ListItem(
              headlineContent = { Text("第 ${index + 1} 节") },
              trailingContent = { Text("${pt.start} - ${pt.end}") },
              modifier = Modifier.clickable { editingPeriodIndex = index },
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showPeriodTimesDialog = false }) { Text("关闭") }
      },
    )
  }

  editingPeriodIndex?.let { idx ->
    val current = settings.periodTimes.getOrNull(idx)
    var start by remember(idx) { mutableStateOf(current?.start ?: "08:00") }
    var end by remember(idx) { mutableStateOf(current?.end ?: "08:45") }
    AlertDialog(
      onDismissRequest = { editingPeriodIndex = null },
      title = { Text("修改第 ${idx + 1} 节时间") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("开始时间 (HH:mm)") }, singleLine = true)
          OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text("结束时间 (HH:mm)") }, singleLine = true)
        }
      },
      confirmButton = {
        TextButton(onClick = {
          viewModel.updatePeriodTime(idx, start.trim(), end.trim())
          editingPeriodIndex = null
        }) { Text("保存") }
      },
      dismissButton = { TextButton(onClick = { editingPeriodIndex = null }) { Text("取消") } },
    )
  }

  if (showWhitelistDialog) {
    var text by remember(settings.senderWhitelist) { mutableStateOf(settings.senderWhitelist) }
    AlertDialog(
      onDismissRequest = { showWhitelistDialog = false },
      title = { Text("群名 / 发送者白名单") },
      text = {
        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          label = { Text("逗号分隔，留空表示不限制") },
          placeholder = { Text("例如：班级群,高数,辅导员") },
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(onClick = {
          viewModel.setSenderWhitelist(text)
          showWhitelistDialog = false
        }) { Text("保存") }
      },
      dismissButton = { TextButton(onClick = { showWhitelistDialog = false }) { Text("取消") } },
    )
  }

  if (showBlacklistDialog) {
    var text by remember(settings.keywordBlacklist) { mutableStateOf(settings.keywordBlacklist) }
    AlertDialog(
      onDismissRequest = { showBlacklistDialog = false },
      title = { Text("忽略关键词黑名单") },
      text = {
        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          label = { Text("逗号分隔") },
          placeholder = { Text("例如：广告,代拿,拼车,红包") },
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(onClick = {
          viewModel.setKeywordBlacklist(text)
          showBlacklistDialog = false
        }) { Text("保存") }
      },
      dismissButton = { TextButton(onClick = { showBlacklistDialog = false }) { Text("取消") } },
    )
  }

  if (showAiDialog) {
    var enabled by remember(settings.aiEnabled) { mutableStateOf(settings.aiEnabled) }
    var baseUrl by remember(settings.aiBaseUrl) { mutableStateOf(settings.aiBaseUrl) }
    var apiKey by remember(settings.aiApiKey) { mutableStateOf(settings.aiApiKey) }
    var model by remember(settings.aiModel) { mutableStateOf(settings.aiModel) }
    AlertDialog(
      onDismissRequest = { showAiDialog = false },
      title = { Text("AI 增强识别设置") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "API Key 仅保存在本机，不会上传到任何第三方服务器。留空时自动使用免费离线本地规则。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          ListItem(
            headlineContent = { Text("启用 AI 增强识别") },
            trailingContent = { Switch(checked = enabled, onCheckedChange = { enabled = it }) },
          )
          OutlinedTextField(
            value = baseUrl,
            onValueChange = { baseUrl = it },
            label = { Text("Base URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = { Text("API Key") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = model,
            onValueChange = { model = it },
            label = { Text("Model") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        TextButton(onClick = {
          viewModel.setAiConfig(enabled, baseUrl, apiKey, model)
          showAiDialog = false
        }) { Text("保存") }
      },
      dismissButton = { TextButton(onClick = { showAiDialog = false }) { Text("取消") } },
    )
  }

  if (showUrlDialog) {
    var urlText by remember { mutableStateOf(settings.jwxtUrl) }
    AlertDialog(
      onDismissRequest = { showUrlDialog = false },
      title = { Text("教务系统地址") },
      text = {
        OutlinedTextField(
          value = urlText,
          onValueChange = { urlText = it },
          label = { Text("URL") },
          placeholder = { Text("https://jwxt.example.edu.cn") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(onClick = {
          viewModel.setJwxtUrl(urlText)
          showUrlDialog = false
        }) { Text("保存") }
      },
      dismissButton = { TextButton(onClick = { showUrlDialog = false }) { Text("取消") } },
    )
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text("清空导入的课程") },
      text = { Text("将删除所有从教务系统导入的课程，手动添加的课程会保留。确定继续吗？") },
      confirmButton = {
        TextButton(onClick = {
          showClearConfirm = false
          viewModel.clearImportedCourses { clearedNotice = true }
        }) { Text("清空") }
      },
      dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("取消") } },
    )
  }

  if (clearedNotice) {
    AlertDialog(
      onDismissRequest = { clearedNotice = false },
      title = { Text("已清空") },
      text = { Text("已删除所有导入的课程。") },
      confirmButton = { TextButton(onClick = { clearedNotice = false }) { Text("确定") } },
    )
  }
}
