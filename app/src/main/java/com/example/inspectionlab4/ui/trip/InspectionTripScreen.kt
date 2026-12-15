package com.example.inspectionlab4.ui.trip

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.data.db.InspectionRecord
import com.example.inspectionlab4.data.db.InspectionTripDao

/**
 * 契约页面：巡检轨迹录制、地图绘制与历史回看。
 *
 * TODO(武建志): 在 feat/location-trip 分支中实现完整功能：
 *  1. 定位权限申请（ACCESS_FINE_LOCATION / ACCESS_COARSE_LOCATION）；
 *  2. LocationManager.GPS_PROVIDER 连续采点 + 四级滤波（TrackFilter）；
 *  3. osmdroid 真实底图与 Compose Canvas 双视图切换；
 *  4. 叠加 checkInRecords 中带有效坐标的设备打卡点，点击回调 onOpenRecordDetail(record.id)；
 *  5. 事务保存（tripDao.saveTrip）及下方历史轨迹回看列表。
 */
@Composable
fun InspectionTripScreen(
    tripDao: InspectionTripDao,
    checkInRecords: List<InspectionRecord>,
    onOpenRecordDetail: (Long) -> Unit,
) {
    val trips by remember(tripDao) { tripDao.observeAllTrips() }
        .collectAsState(initial = emptyList())

    Column(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("巡检轨迹与地图", style = MaterialTheme.typography.headlineMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("定位与轨迹模块底座已就绪（待武建志在 feat/location-trip 分支接入）")
                Text("已保存轨迹数：${trips.size} 条")
                Text("含定位打卡点的巡检记录：${checkInRecords.size} 条")
                if (checkInRecords.isNotEmpty()) {
                    TextButton(onClick = { onOpenRecordDetail(checkInRecords.first().id) }) {
                        Text("查看最近一条定位巡检详情")
                    }
                }
            }
        }
    }
}
