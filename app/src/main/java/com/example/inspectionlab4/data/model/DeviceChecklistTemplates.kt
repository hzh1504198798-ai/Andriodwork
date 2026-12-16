package com.example.inspectionlab4.data.model

/**
 * 按设备类型提供动态检查清单模板（李啸模块）。
 */
object DeviceChecklistTemplates {
    fun templatesFor(deviceName: String): List<String> = when {
        deviceName.contains("投影") -> listOf(
            "画面亮度与对焦清晰度正常",
            "信号线（HDMI/VGA）连接稳固",
            "散热风扇运行正常无异响",
        )
        deviceName.contains("电源") ||
            deviceName.contains("供电") ||
            deviceName.contains("配电") -> listOf(
            "指示灯与电压读数正常",
            "插座及接线端无松动烧灼",
            "漏电保护与急停开关正常",
        )
        deviceName.contains("灭火") ||
            deviceName.contains("消防") ||
            deviceName.contains("照明") -> listOf(
            "压力表指针处于绿色正常区",
            "保险销、铅封及外观完好",
            "摆放位置无遮挡且在有效期内",
        )
        deviceName.contains("传感") ||
            deviceName.contains("通风") ||
            deviceName.contains("空调") -> listOf(
            "设备运行平稳无异常噪音",
            "读数、风速或温控状态正常",
            "滤网及外壳清洁无阻塞",
        )
        else -> listOf(
            "设备外观完好无明显破损",
            "供电与指示灯状态正常",
            "网络连接或安装固定牢靠",
        )
    }
}
