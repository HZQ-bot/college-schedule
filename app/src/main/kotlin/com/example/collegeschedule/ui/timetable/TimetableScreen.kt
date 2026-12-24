package com.example.collegeschedule.ui.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.collegeschedule.data.db.Course
import com.example.collegeschedule.data.settings.AppSettings
import com.example.collegeschedule.domain.WeekUtils
import com.example.collegeschedule.ui.theme.styleForColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private val DAY_LABELS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
private val DATE_FMT = DateTimeFormatter.ofPattern("MM/dd")
private val PERIOD_HEIGHT: Dp = 62.dp
private val TIME_COL_WIDTH: Dp = 38.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
  viewModel: TimetableViewModel,
  onAddCourse: (dayOfWeek: Int, startPeriod: Int) -> Unit,
  onEditCourse: (Long) -> Unit,
  onImportJwxt: () -> Unit,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val settings = state.settings
  val totalWeeks = settings.totalWeeks.coerceAtLeast(1)
  val initialPage = (state.todayWeek - 1).coerceIn(0, totalWeeks - 1)
  val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { totalWeeks })
  val scope = rememberCoroutineScope()
  var menuExpanded by remember { mutableStateOf(false) }
  var overlapChoices by remember { mutableStateOf<List<Course>?>(null) }

  LaunchedEffect(state.settings.semesterStartDate, state.todayWeek) {
    val target = (state.todayWeek - 1).coerceIn(0, totalWeeks - 1)
    if (pagerState.currentPage != target) {
      pagerState.scrollToPage(target)
    }
  }

  val displayedWeek = pagerState.currentPage + 1

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = {
                if (pagerState.currentPage > 0) {
                  scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                }
              },
              enabled = pagerState.currentPage > 0,
            ) {
              Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一周")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = "第 $displayedWeek 周",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              if (displayedWeek == state.todayWeek) {
                Text(
                  text = "本周",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            IconButton(
              onClick = {
                if (pagerState.currentPage < totalWeeks - 1) {
                  scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }
              },
              enabled = pagerState.currentPage < totalWeeks - 1,
            ) {
              Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一周")
            }
          }
        },
        actions = {
          Box {
            IconButton(onClick = { menuExpanded = true }) {
              Icon(Icons.Default.MoreVert, contentDescription = "更多操作")
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
              DropdownMenuItem(
                text = { Text("从教务系统导入") },
                leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onImportJwxt()
                },
              )
              DropdownMenuItem(
                text = { Text("添加课程") },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onAddCourse(1, 1)
                },
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    HorizontalPager(
      state = pagerState,
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) { page ->
      val week = page + 1
      WeekGrid(
        week = week,
        courses = state.courses,
        settings = settings,
        onEmptyCellClick = onAddCourse,
        onCourseClick = { overlapping ->
          if (overlapping.size == 1) {
            onEditCourse(overlapping.first().id)
          } else {
            overlapChoices = overlapping
          }
        },
      )
    }
  }

  overlapChoices?.let { list ->
    AlertDialog(
      onDismissRequest = { overlapChoices = null },
      title = { Text("该时段有多门课程") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          list.forEach { course ->
            val style = styleForColor(course.color)
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color(style.bgColor),
              modifier = Modifier
                .fillMaxWidth()
                .border(0.8.dp, Color(style.borderColor), RoundedCornerShape(8.dp))
                .clickable {
                  overlapChoices = null
                  onEditCourse(course.id)
                },
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Text(course.name, fontWeight = FontWeight.SemiBold, color = Color(style.textColor))
                val info = buildString {
                  append("第${course.startPeriod}-${course.endPeriod}节")
                  if (course.room.isNotBlank()) append(" · ${course.room}")
                  if (course.teacher.isNotBlank()) append(" · ${course.teacher}")
                }
                Text(
                  text = info,
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(style.textColor).copy(alpha = 0.85f),
                )
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { overlapChoices = null }) { Text("关闭") }
      },
    )
  }
}

@Composable
private fun WeekGrid(
  week: Int,
  courses: List<Course>,
  settings: AppSettings,
  onEmptyCellClick: (dayOfWeek: Int, startPeriod: Int) -> Unit,
  onCourseClick: (List<Course>) -> Unit,
) {
  val dayCount = if (settings.showWeekend) 7 else 5
  val today = LocalDate.now()
  val weekCourses = remember(courses, week) {
    courses.filter { week in it.weekSet() }
  }
  val mondayDate = WeekUtils.dateOf(settings.semesterStartDate, week, 1)

  Column(modifier = Modifier.fillMaxSize()) {
    // 星期表头
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
        .padding(vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "${mondayDate.monthValue}月",
        modifier = Modifier.width(TIME_COL_WIDTH),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
      )
      for (day in 1..dayCount) {
        val date = WeekUtils.dateOf(settings.semesterStartDate, week, day)
        val isToday = date == today
        Column(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(
              if (isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
              else Color.Transparent
            )
            .padding(vertical = 2.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = DAY_LABELS[day - 1],
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = date.format(DATE_FMT),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
    HorizontalDivider(thickness = 0.5.dp)

    // 主体可滚动课程网格
    val scrollState = rememberScrollState()
    val totalHeight = PERIOD_HEIGHT * settings.periodsPerDay
    Row(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(scrollState),
    ) {
      // 左侧节次与时间列
      Column(modifier = Modifier.width(TIME_COL_WIDTH)) {
        for (period in 1..settings.periodsPerDay) {
          val pt = settings.periodTimes.getOrNull(period - 1)
          Column(
            modifier = Modifier
              .width(TIME_COL_WIDTH)
              .height(PERIOD_HEIGHT)
              .border(0.25.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Text(
              text = "$period",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
            )
            if (pt != null) {
              Text(
                text = pt.start,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = pt.end,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // 右侧课程列区域
      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .height(totalHeight),
      ) {
        val colWidth = maxWidth / dayCount

        // 空白格子背景，支持点击新建课程
        Row(modifier = Modifier.fillMaxSize()) {
          for (day in 1..dayCount) {
            Column(modifier = Modifier.width(colWidth).fillMaxHeight()) {
              for (period in 1..settings.periodsPerDay) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(PERIOD_HEIGHT)
                    .border(0.25.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    .clickable { onEmptyCellClick(day, period) },
                )
              }
            }
          }
        }

        // 按天分组，合并同一时段重叠课程
        for (day in 1..dayCount) {
          val dayCourses = weekCourses.filter { it.dayOfWeek == day }
          val groups = groupOverlappingCourses(dayCourses)
          for (group in groups) {
            val primary = group.first()
            val startP = primary.startPeriod.coerceIn(1, settings.periodsPerDay)
            val endP = primary.endPeriod.coerceIn(startP, settings.periodsPerDay)
            val topOffset = PERIOD_HEIGHT * (startP - 1)
            val blockHeight = PERIOD_HEIGHT * (endP - startP + 1)
            val leftOffset = colWidth * (day - 1)

            val cardStyle = styleForColor(primary.color)
            val textColor = Color(cardStyle.textColor)

            Box(
              modifier = Modifier
                .offset(x = leftOffset, y = topOffset)
                .width(colWidth)
                .height(blockHeight)
                .padding(1.5.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(cardStyle.bgColor))
                .border(0.8.dp, Color(cardStyle.borderColor), RoundedCornerShape(8.dp))
                .clickable { onCourseClick(group) }
                .padding(horizontal = 3.dp, vertical = 4.dp),
            ) {
              Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = primary.name,
                  color = textColor,
                  fontSize = 10.5.sp,
                  lineHeight = 12.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = if (endP > startP) 3 else 2,
                  overflow = TextOverflow.Ellipsis,
                  modifier = if (group.size > 1) Modifier.padding(end = 14.dp) else Modifier,
                )
                if (primary.room.isNotBlank()) {
                  Text(
                    text = primary.room,
                    color = textColor.copy(alpha = 0.9f),
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if ((endP > startP || primary.name.startsWith("[考试]")) && primary.teacher.isNotBlank()) {
                  Text(
                    text = primary.teacher,
                    color = textColor.copy(alpha = 0.78f),
                    fontSize = 9.sp,
                    lineHeight = 10.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              if (group.size > 1) {
                Surface(
                  color = textColor.copy(alpha = 0.16f),
                  shape = RoundedCornerShape(4.dp),
                  modifier = Modifier.align(Alignment.TopEnd),
                ) {
                  Text(
                    text = "+${group.size - 1}",
                    color = textColor,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

private fun groupOverlappingCourses(dayCourses: List<Course>): List<List<Course>> {
  if (dayCourses.isEmpty()) return emptyList()
  val sorted = dayCourses.sortedBy { it.startPeriod }
  val groups = mutableListOf<MutableList<Course>>()
  for (course in sorted) {
    val target = groups.firstOrNull { g ->
      g.any { existing ->
        course.startPeriod <= existing.endPeriod && course.endPeriod >= existing.startPeriod
      }
    }
    if (target != null) {
      target.add(course)
    } else {
      groups.add(mutableListOf(course))
    }
  }
  return groups
}
