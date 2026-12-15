package com.example.inspectionlab4.data.model

/**
 * 契约接口：按设备类型提供动态检查清单项。
 *
 * TODO(李啸): 在 feat/settings-checklist-backend 分支中扩展为至少 5 类常见校园设备模板：
 *  1. 投影仪；2. 电源/供电；3. 灭火器/消防；4. 传感器/通风/空调；5. 网络/门窗/通用设备。
 */
object DeviceChecklistTemplates {
    fun templatesFor(deviceName: String): List<String> = listOf(
        "外观完好无破损",
        "供电与运行状态正常",
    )
}
