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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
  val settings by viewModel.settings.collectAsStateWithLifecycle()

  var showStartPicker by remember { mutableStateOf(false) }
  var showPeriodTimesDialog by remember { mutableStateOf(false) }
  var editingPeriodIndex by remember { mutableStateOf<Int?>(null) }
  var showUrlDialog by remember { mutableStateOf(false) }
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
