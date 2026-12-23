package com.example.collegeschedule.ui.theme

val COURSE_COLORS: List<Int> = listOf(
  0xFF5C6BC0.toInt(), // Indigo
  0xFF26A69A.toInt(), // Teal
  0xFFEF5350.toInt(), // Red
  0xFFAB47BC.toInt(), // Purple
  0xFF42A5F5.toInt(), // Blue
  0xFFFF7043.toInt(), // Deep Orange
  0xFF66BB6A.toInt(), // Green
  0xFFFFA726.toInt(), // Orange
  0xFF26C6DA.toInt(), // Cyan
  0xFFEC407A.toInt(), // Pink
)

fun pickCourseColor(seed: String): Int {
  val idx = (seed.hashCode().let { if (it < 0) -it else it }) % COURSE_COLORS.size
  return COURSE_COLORS[idx]
}
