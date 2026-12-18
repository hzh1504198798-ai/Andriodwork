package com.example.inspectionlab4.location

import java.util.Locale

// 教学设备的 WGS-84 预设点。按巡检顺序折返排列，相邻约 12.5 米。
private val deviceLocations = mapOf(
    "A203-T001" to Pair(28.192800, 112.943800),
    "A203-T002" to Pair(28.192800, 112.943927),
    "A203-T003" to Pair(28.192800, 112.944054),
    "A203-T004" to Pair(28.192800, 112.944181),
    "A203-T005" to Pair(28.192800, 112.944308),
    "A203-T006" to Pair(28.192912, 112.944308),
    "A203-T007" to Pair(28.192912, 112.944181),
    "A203-T008" to Pair(28.192912, 112.944054),
    "A204-T001" to Pair(28.192912, 112.943927),
    "A204-T002" to Pair(28.192912, 112.943800),
    "B305-T001" to Pair(28.193024, 112.943800),
    "B305-T002" to Pair(28.193024, 112.943927),
    "B305-T003" to Pair(28.193024, 112.944054),
    "B305-T004" to Pair(28.193024, 112.944181),
    "B305-T005" to Pair(28.193024, 112.944308),
    "C102-T001" to Pair(28.193136, 112.944308),
    "C102-T002" to Pair(28.193136, 112.944181),
    "C102-T003" to Pair(28.193136, 112.944054),
    "C102-T004" to Pair(28.193136, 112.943927),
)

internal fun deviceLocation(taskId: String): Pair<Double, Double>? = deviceLocations[taskId]

internal fun formatDeviceLocation(point: Pair<Double, Double>): String =
    "设备预设坐标 · %.6f, %.6f".format(Locale.US, point.first, point.second)
