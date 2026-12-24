package com.example.collegeschedule.ui.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.collegeschedule.data.db.Course
import com.example.collegeschedule.ui.theme.COURSE_COLORS
import com.example.collegeschedule.ui.theme.styleForColor

private val DAYS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CourseEditScreen(
  viewModel: TimetableViewModel,
  courseId: Long?,
  defaultDay: Int,
  defaultPeriod: Int,
  onBack: () -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val loaded by viewModel.editingCourse.collectAsStateWithLifecycle()
  val totalWeeks = uiState.settings.totalWeeks
  val periodsPerDay = uiState.settings.periodsPerDay

  LaunchedEffect(courseId, defaultDay, defaultPeriod) {
    viewModel.loadCourse(courseId, defaultDay, defaultPeriod)
  }

  var name by remember(loaded?.id) { mutableStateOf(loaded?.name ?: "") }
  var teacher by remember(loaded?.id) { mutableStateOf(loaded?.teacher ?: "") }
  var room by remember(loaded?.id) { mutableStateOf(loaded?.room ?: "") }
  var note by remember(loaded?.id) { mutableStateOf(loaded?.note ?: "") }
  var dayOfWeek by remember(loaded?.id) { mutableIntStateOf(loaded?.dayOfWeek ?: defaultDay) }
  var startPeriod by remember(loaded?.id) { mutableIntStateOf(loaded?.startPeriod ?: defaultPeriod) }
  var endPeriod by remember(loaded?.id) { mutableIntStateOf(loaded?.endPeriod ?: defaultPeriod) }
  var selectedWeeks by remember(loaded?.id) {
    mutableStateOf(loaded?.weekSet()?.takeIf { it.isNotEmpty() } ?: (1..totalWeeks).toSet())
  }
  var color by remember(loaded?.id) { mutableIntStateOf(loaded?.color ?: COURSE_COLORS.first()) }
  var confirmDelete by remember { mutableStateOf(false) }

  val isEdit = courseId != null && courseId > 0L

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(if (isEdit) "编辑课程" else "添加课程") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
          }
        },
        actions = {
          if (isEdit) {
            IconButton(onClick = { confirmDelete = true }) {
              Icon(Icons.Default.Delete, contentDescription = "删除")
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("课程名称 *") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = teacher,
          onValueChange = { teacher = it },
          label = { Text("教师") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = room,
          onValueChange = { room = it },
          label = { Text("教室") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      Text("星期", style = MaterialTheme.typography.labelLarge)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (d in 1..7) {
          FilterChip(
            selected = dayOfWeek == d,
            onClick = { dayOfWeek = d },
            label = { Text(DAYS[d - 1]) },
          )
        }
      }

      Text("节次", style = MaterialTheme.typography.labelLarge)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        PeriodStepper("开始节", startPeriod, 1..periodsPerDay) { v ->
          startPeriod = v
          if (endPeriod < v) endPeriod = v
        }
        PeriodStepper("结束节", endPeriod, startPeriod..periodsPerDay) { v ->
          endPeriod = v
        }
      }

      Text("周次", style = MaterialTheme.typography.labelLarge)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = selectedWeeks == (1..totalWeeks).toSet(),
          onClick = { selectedWeeks = (1..totalWeeks).toSet() },
          label = { Text("全部") },
        )
        FilterChip(
          selected = selectedWeeks == (1..totalWeeks).filter { it % 2 == 1 }.toSet(),
          onClick = { selectedWeeks = (1..totalWeeks).filter { it % 2 == 1 }.toSet() },
          label = { Text("单周") },
        )
        FilterChip(
          selected = selectedWeeks == (1..totalWeeks).filter { it % 2 == 0 }.toSet(),
          onClick = { selectedWeeks = (1..totalWeeks).filter { it % 2 == 0 }.toSet() },
          label = { Text("双周") },
        )
      }

      // 周次小方块网格
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        for (w in 1..totalWeeks) {
          val selected = w in selectedWeeks
          Box(
            modifier = Modifier
              .size(36.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
              )
              .clickable {
                selectedWeeks = if (selected) selectedWeeks - w else selectedWeeks + w
              },
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "$w",
              color = if (selected) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurfaceVariant,
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
      }

      Text("颜色", style = MaterialTheme.typography.labelLarge)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        COURSE_COLORS.forEach { c ->
          val chipStyle = styleForColor(c)
          Box(
            modifier = Modifier
              .size(32.dp)
              .clip(CircleShape)
              .background(Color(c))
              .border(
                width = if (c == color) 2.5.dp else 1.dp,
                color = if (c == color) Color(chipStyle.textColor) else Color(chipStyle.borderColor),
                shape = CircleShape,
              )
              .clickable { color = c },
            contentAlignment = Alignment.Center,
          ) {
            if (c == color) {
              Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = Color(chipStyle.textColor),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        label = { Text("备注") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 2,
      )

      Spacer(modifier = Modifier.height(8.dp))
      Button(
        onClick = {
          val finalWeeks = selectedWeeks.sorted().joinToString(",")
          val course = Course(
            id = if (isEdit) courseId!! else 0L,
            name = name.trim(),
            teacher = teacher.trim(),
            room = room.trim(),
            dayOfWeek = dayOfWeek,
            startPeriod = startPeriod,
            endPeriod = endPeriod,
            weeks = finalWeeks,
            color = color,
            note = note.trim(),
            source = loaded?.source ?: Course.SOURCE_MANUAL,
          )
          viewModel.saveCourse(course, onBack)
        },
        enabled = name.isNotBlank() && selectedWeeks.isNotEmpty(),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("保存")
      }
    }
  }

  if (confirmDelete && isEdit) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text("删除课程") },
      text = { Text("确定要删除「$name」吗？") },
      confirmButton = {
        TextButton(onClick = {
          confirmDelete = false
          viewModel.deleteCourse(courseId!!, onBack)
        }) { Text("删除") }
      },
      dismissButton = {
        TextButton(onClick = { confirmDelete = false }) { Text("取消") }
      },
    )
  }
}

@Composable
private fun PeriodStepper(
  label: String,
  value: Int,
  range: IntRange,
  onChange: (Int) -> Unit,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text("$label：", style = MaterialTheme.typography.bodyMedium)
    TextButton(
      onClick = { if (value > range.first) onChange(value - 1) },
      enabled = value > range.first,
    ) { Text("-", fontWeight = FontWeight.Bold) }
    Text("第${value}节", fontWeight = FontWeight.SemiBold)
    TextButton(
      onClick = { if (value < range.last) onChange(value + 1) },
      enabled = value < range.last,
    ) { Text("+", fontWeight = FontWeight.Bold) }
  }
}
