package com.example.collegeschedule.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

data class CourseColorStyle(
  val bgColor: Int,
  val textColor: Int,
  val borderColor: Int,
)

val COURSE_COLOR_STYLES: List<CourseColorStyle> = listOf(
  CourseColorStyle(0xFFE3F2FD.toInt(), 0xFF1565C0.toInt(), 0xFFBBDEFB.toInt()), // 雾霭蓝
  CourseColorStyle(0xFFE0F2F1.toInt(), 0xFF00695C.toInt(), 0xFFB2DFDB.toInt()), // 薄荷绿
  CourseColorStyle(0xFFEDE7F6.toInt(), 0xFF5E35B1.toInt(), 0xFFD1C4E9.toInt()), // 薰衣草紫
  CourseColorStyle(0xFFFCE4EC.toInt(), 0xFFAD1457.toInt(), 0xFFF8BBD0.toInt()), // 蜜桃粉
  CourseColorStyle(0xFFFFF3E0.toInt(), 0xFFE65100.toInt(), 0xFFFFE0B2.toInt()), // 暖杏橙
  CourseColorStyle(0xFFE8F5E9.toInt(), 0xFF2E7D32.toInt(), 0xFFC8E6C9.toInt()), // 鼠尾草绿
  CourseColorStyle(0xFFE0F7FA.toInt(), 0xFF00838F.toInt(), 0xFFB2EBF2.toInt()), // 天青蓝
  CourseColorStyle(0xFFFFF8E1.toInt(), 0xFFF57F17.toInt(), 0xFFFFECB3.toInt()), // 鹅黄奶油
  CourseColorStyle(0xFFE8EAF6.toInt(), 0xFF283593.toInt(), 0xFFC5CAE9.toInt()), // 烟灰蓝
  CourseColorStyle(0xFFFBE9E7.toInt(), 0xFFBF360C.toInt(), 0xFFFFCCBC.toInt()), // 豆沙粉
  CourseColorStyle(0xFFF1F8E9.toInt(), 0xFF558B2F.toInt(), 0xFFDCEDC8.toInt()), // 淡青柠
  CourseColorStyle(0xFFF3E5F5.toInt(), 0xFF6A1B9A.toInt(), 0xFFE1BEE7.toInt()), // 藕荷紫
  CourseColorStyle(0xFFE1F5FE.toInt(), 0xFF0277BD.toInt(), 0xFFB3E5FC.toInt()), // 浅水蓝
  CourseColorStyle(0xFFEFEBE9.toInt(), 0xFF4E342E.toInt(), 0xFFD7CCC8.toInt()), // 莫兰迪棕
)

val EXAM_COLOR_STYLE = CourseColorStyle(
  bgColor = 0xFFFFEBEE.toInt(),
  textColor = 0xFFC62828.toInt(),
  borderColor = 0xFFFFCDD2.toInt(),
)

val COURSE_COLORS: List<Int> = COURSE_COLOR_STYLES.map { it.bgColor }

val EXAM_COLOR: Int = EXAM_COLOR_STYLE.bgColor

private val STYLE_MAP: Map<Int, CourseColorStyle> =
  (COURSE_COLOR_STYLES + EXAM_COLOR_STYLE).associateBy { it.bgColor }

fun styleForColor(bgColor: Int): CourseColorStyle {
  STYLE_MAP[bgColor]?.let { return it }
  val isLight = Color(bgColor).luminance() > 0.45f
  return if (isLight) {
    CourseColorStyle(bgColor, 0xFF1E293B.toInt(), 0xFFCBD5E1.toInt())
  } else {
    CourseColorStyle(bgColor, 0xFFFFFFFF.toInt(), bgColor)
  }
}

fun assignCourseColors(courseNames: List<String>): Map<String, Int> {
  val uniqueNames = courseNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
  return uniqueNames.mapIndexed { index, name ->
    name to COURSE_COLORS[index % COURSE_COLORS.size]
  }.toMap()
}

fun pickUnusedCourseColor(usedColors: Collection<Int>): Int {
  val usedSet = usedColors.toSet()
  return COURSE_COLORS.firstOrNull { it !in usedSet } ?: COURSE_COLORS.first()
}
