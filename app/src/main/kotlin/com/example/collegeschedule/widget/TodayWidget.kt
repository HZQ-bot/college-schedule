package com.example.collegeschedule.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.collegeschedule.CollegeApp
import com.example.collegeschedule.MainActivity
import com.example.collegeschedule.domain.WeekUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class TodayWidget : GlanceAppWidget() {
  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val container = (context.applicationContext as CollegeApp).container
    val settings = container.settingsRepository.getOnce()
    val today = LocalDate.now()
    val week = WeekUtils.currentWeek(settings.semesterStartDate, today)
    val dow = today.dayOfWeek.value

    val todayCourses = if (week in 1..settings.totalWeeks) {
      container.courseDao.getAllOnce().filter { it.dayOfWeek == dow && week in it.weekSet() }
    } else {
      emptyList()
    }

    val zone = ZoneId.systemDefault()
    val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
    val dayEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val todayEvents = container.eventDao.getAllOnce().filter {
      !it.done && it.startMillis in dayStart until dayEnd
    }

    val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
    val lines = buildList {
      todayCourses.forEach { c ->
        val pt = settings.periodTimes.getOrNull(c.startPeriod - 1)
        val timeHint = if (c.name.startsWith("[考试]") && c.teacher.matches(Regex("^\\d{2}:\\d{2}-\\d{2}:\\d{2}$"))) {
          c.teacher
        } else {
          pt?.start ?: "第${c.startPeriod}节"
        }
        val roomHint = if (c.room.isNotBlank()) " · ${c.room}" else ""
        add("$timeHint  ${c.name}$roomHint")
      }
      todayEvents.forEach { e ->
        val timeHint = if (e.allDay) {
          "全天"
        } else {
          Instant.ofEpochMilli(e.startMillis).atZone(zone).toLocalTime().format(timeFmt)
        }
        val locHint = if (e.location.isNotBlank()) " · ${e.location}" else ""
        add("$timeHint  [日程] ${e.title}$locHint")
      }
    }

    val headerText = if (week in 1..settings.totalWeeks) {
      "今日安排 · 第${week}周"
    } else {
      "今日安排"
    }

    provideContent {
      GlanceTheme {
        TodayWidgetContent(header = headerText, lines = lines)
      }
    }
  }
}

@Composable
private fun TodayWidgetContent(header: String, lines: List<String>) {
  Column(
    modifier = GlanceModifier
      .fillMaxSize()
      .background(GlanceTheme.colors.surface)
      .clickable(actionStartActivity<MainActivity>())
      .padding(12.dp),
  ) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
      Text(
        text = header,
        style = TextStyle(
          fontWeight = FontWeight.Bold,
          fontSize = 15.sp,
          color = GlanceTheme.colors.primary,
        ),
      )
    }
    Spacer(modifier = GlanceModifier.height(6.dp))
    if (lines.isEmpty()) {
      Text(
        text = "今天没有课程或待办日程",
        style = TextStyle(
          fontSize = 13.sp,
          color = GlanceTheme.colors.onSurfaceVariant,
        ),
      )
    } else {
      LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
        items(lines) { line ->
          Text(
            text = line,
            maxLines = 1,
            style = TextStyle(
              fontSize = 13.sp,
              color = GlanceTheme.colors.onSurface,
            ),
            modifier = GlanceModifier.padding(vertical = 2.dp),
          )
        }
      }
    }
  }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}
