package com.example.inspectionlab4.data.model

data class InspectionTask(
    val id: String,
    val deviceName: String,
    val location: String,
    val status: String,
)

enum class LoadPhase { INITIAL, LOADING, SUCCESS, EMPTY, ERROR }

data class InspectionUiState(
    val phase: LoadPhase = LoadPhase.INITIAL,
    val tasks: List<InspectionTask> = emptyList(),
    val message: String = "",
)

enum class DemoScenario(val value: String, val label: String) {
    NORMAL("normal", "正常"),
    EMPTY("empty", "空数据"),
    ERROR("error", "500错误"),
    RETRY("retry", "失败后重试"),
    SLOW("slow", "延迟"),
    MALFORMED("malformed", "格式错误"),
}

enum class InspectionResultType(val label: String) {
    NORMAL("正常"),
    ABNORMAL("异常"),
    RECHECK_RESOLVED("复查-已恢复"),
    RECHECK_STILL_ABNORMAL("复查-仍异常"),
}

enum class AppTab(val label: String, val iconText: String) {
    INSPECTION("巡检", "▤"),
    HISTORY("历史", "◷"),
    TRIP("轨迹", "⌖"),
    SETTINGS("设置", "⚙"),
}
