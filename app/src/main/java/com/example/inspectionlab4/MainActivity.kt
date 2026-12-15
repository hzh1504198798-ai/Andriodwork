package com.example.inspectionlab4

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.example.inspectionlab4.data.db.InspectionDatabase
import com.example.inspectionlab4.data.db.InspectionRecordDao
import com.example.inspectionlab4.data.db.InspectionTripDao
import com.example.inspectionlab4.data.model.AppTab
import com.example.inspectionlab4.data.model.InspectionTask
import com.example.inspectionlab4.data.network.checkHealth
import com.example.inspectionlab4.ui.history.InspectionDetailScreen
import com.example.inspectionlab4.ui.history.InspectionHistoryScreen
import com.example.inspectionlab4.ui.inspection.InspectionController
import com.example.inspectionlab4.ui.inspection.InspectionForm
import com.example.inspectionlab4.ui.inspection.InspectionScreen
import com.example.inspectionlab4.ui.settings.SettingsScreen
import com.example.inspectionlab4.ui.theme.InspectionTheme
import com.example.inspectionlab4.ui.trip.InspectionTripScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = InspectionDatabase.get(applicationContext)
        setContent {
            InspectionTheme {
                InspectionApp(
                    recordDao = database.recordDao(),
                    tripDao = database.tripDao(),
                )
            }
        }
    }
}

private val taskSaver = Saver<InspectionTask?, ArrayList<String>>(
    save = { task -> task?.let { arrayListOf(it.id, it.deviceName, it.location, it.status) } },
    restore = { InspectionTask(it[0], it[1], it[2], it[3]) },
)

@Composable
fun InspectionApp(
    recordDao: InspectionRecordDao,
    tripDao: InspectionTripDao,
) {
    val scope = rememberCoroutineScope()
    val controller = remember(scope) { InspectionController(scope) }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.INSPECTION) }
    var selectedTask by rememberSaveable(stateSaver = taskSaver) { mutableStateOf<InspectionTask?>(null) }
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    val checkInRecords by remember(recordDao) { recordDao.observeWithLocation() }
        .collectAsState(initial = emptyList())

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().fillMaxSize()) {
            val activeDetailId = detailId
            val activeTask = selectedTask
            when {
                activeDetailId != null -> {
                    BackHandler { detailId = null }
                    InspectionDetailScreen(recordDao, activeDetailId) { detailId = null }
                }
                activeTask != null -> {
                    InspectionForm(
                        task = activeTask,
                        dao = recordDao,
                        onBack = { selectedTask = null },
                        onSaved = { id ->
                            currentTab = AppTab.HISTORY
                            selectedTask = null
                            detailId = id
                        },
                    )
                }
                else -> {
                    if (currentTab != AppTab.INSPECTION) {
                        BackHandler { currentTab = AppTab.INSPECTION }
                    }
                    Box(Modifier.weight(1f)) {
                        when (currentTab) {
                            AppTab.INSPECTION -> InspectionScreen(
                                controller = controller,
                                recordDao = recordDao,
                                onOpen = { selectedTask = it },
                                onOpenSettings = { currentTab = AppTab.SETTINGS },
                            )
                            AppTab.HISTORY -> InspectionHistoryScreen(
                                dao = recordDao,
                                onOpen = { detailId = it },
                                onOpenTripTab = { currentTab = AppTab.TRIP },
                            )
                            AppTab.TRIP -> InspectionTripScreen(
                                tripDao = tripDao,
                                checkInRecords = checkInRecords,
                                onOpenRecordDetail = { detailId = it },
                            )
                            AppTab.SETTINGS -> SettingsScreen(onTestHealth = ::checkHealth)
                        }
                    }
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Text(tab.iconText) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            }
        }
    }
}
