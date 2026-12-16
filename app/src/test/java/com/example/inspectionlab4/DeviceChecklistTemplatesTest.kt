package com.example.inspectionlab4

import com.example.inspectionlab4.data.model.DeviceChecklistTemplates
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceChecklistTemplatesTest {
    @Test
    fun projectorMatchesProjectorChecklist() {
        val items = DeviceChecklistTemplates.templatesFor("高清激光投影仪")
        assertTrue(items.any { it.contains("亮度") || it.contains("对焦") })
    }

    @Test
    fun powerSupplyMatchesElectricalChecklist() {
        val items = DeviceChecklistTemplates.templatesFor("总配电箱供电模块")
        assertTrue(items.any { it.contains("电压") || it.contains("漏电") })
    }

    @Test
    fun fireEquipmentMatchesSafetyChecklist() {
        val items = DeviceChecklistTemplates.templatesFor("干粉灭火器")
        assertTrue(items.any { it.contains("压力表") || it.contains("保险销") })
    }

    @Test
    fun sensorAndAcMatchEnvironmentChecklist() {
        val items = DeviceChecklistTemplates.templatesFor("实验室温湿度传感器")
        assertTrue(items.any { it.contains("读数") || it.contains("噪音") })
    }

    @Test
    fun unknownDeviceFallsBackToGenericChecklist() {
        val items = DeviceChecklistTemplates.templatesFor("未知便携仪器")
        assertTrue(items.size >= 2)
        assertTrue(items.any { it.contains("外观") })
    }
}
