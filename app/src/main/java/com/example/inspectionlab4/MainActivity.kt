package com.example.inspectionlab4

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.inspectionlab4.ui.theme.CampusColors
import com.example.inspectionlab4.ui.theme.CampusIcon
import com.example.inspectionlab4.ui.theme.CampusIconKind
import com.example.inspectionlab4.data.db.InspectionDatabase
import com.example.inspectionlab4.data.db.InspectionRecordDao
import com.example.inspectionlab4.data.db.InspectionTripDao
import com.example.inspectionlab4.data.model.AppTab
import com.example.inspectionlab4.data.model.InspectionTask
import com.example.inspectionlab4.data.model.IssueTracker
import com.example.inspectionlab4.data.model.RecheckTarget
import com.example.inspectionlab4.data.network.checkHealth
import com.example.inspectionlab4.location.ObserveGpsUpdates
import com.example.inspectionlab4.ui.history.InspectionDetailScreen
import com.example.inspectionlab4.ui.history.InspectionHistoryScreen
import com.example.inspectionlab4.ui.inspection.InspectionController
import com.example.inspectionlab4.ui.inspection.InspectionForm
import com.example.inspectionlab4.ui.inspection.InspectionScreen
import com.example.inspectionlab4.ui.settings.SettingsScreen
import com.example.inspectionlab4.ui.theme.InspectionTheme
import com.example.inspectionlab4.ui.trip.InspectionTripRecorder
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

private val recheckTargetSaver = Saver<RecheckTarget?, ArrayList<String>>(
    save = { target ->
        target?.let {
            arrayListOf(
                it.rootIssueId.toString(),
                it.parentRecordId.toString(),
                it.taskId,
                it.deviceName,
                it.location,
                it.recheckCount.toString(),
            )
        }
    },
    restore = {
        RecheckTarget(
            rootIssueId = it[0].toLong(),
            parentRecordId = it[1].toLong(),
            taskId = it[2],
            deviceName = it[3],
            location = it[4],
            recheckCount = it[5].toInt(),
        )
    },
)

@Composable
fun InspectionApp(
    recordDao: InspectionRecordDao,
    tripDao: InspectionTripDao,
) {
    val scope = rememberCoroutineScope()
    val controller = remember(scope) { InspectionController(scope) }
    val tripRecorder = remember { InspectionTripRecorder() }
    ObserveGpsUpdates(
        enabled = tripRecorder.recording,
        onSample = tripRecorder::accept,
        onError = { tripRecorder.message = it },
    )
    val liveTripLocation = tripRecorder.points.lastOrNull()?.let { it.latitude to it.longitude }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.INSPECTION) }
    var selectedTask by rememberSaveable(stateSaver = taskSaver) { mutableStateOf<InspectionTask?>(null) }
    var recheckTarget by rememberSaveable(stateSaver = recheckTargetSaver) { mutableStateOf<RecheckTarget?>(null) }
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }

    val allRecords by remember(recordDao) { recordDao.observeAll() }
        .collectAsState(initial = emptyList())
    val pendingCount = remember(allRecords) { IssueTracker.computePendingIssues(allRecords).size }
    val checkInRecords = remember(allRecords) {
        allRecords.filter { it.latitude != null && it.longitude != null }
    }

    val startRecheck: (RecheckTarget) -> Unit = { target ->
        detailId = null
        selectedTask = null
        recheckTarget = target
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().fillMaxSize()) {
            val activeDetailId = detailId
            val activeRecheck = recheckTarget
            val activeTask = selectedTask
            when {
                activeDetailId != null -> {
                    BackHandler { detailId = null }
                    InspectionDetailScreen(
                        dao = recordDao,
                        id = activeDetailId,
                        onBack = { detailId = null },
                        onStartRecheck = startRecheck,
                    )
                }
                activeRecheck != null -> {
                    InspectionForm(
                        task = InspectionTask(
                            id = activeRecheck.taskId,
                            deviceName = activeRecheck.deviceName,
                            location = activeRecheck.location,
                            status = "异常待复查",
                        ),
                        dao = recordDao,
                        recheckTarget = activeRecheck,
                        liveTripLocation = liveTripLocation,
                        onBack = { recheckTarget = null },
                        onSaved = { id ->
                            currentTab = AppTab.HISTORY
                            recheckTarget = null
                            detailId = id
                        },
                    )
                }
                activeTask != null -> {
                    InspectionForm(
                        task = activeTask,
                        dao = recordDao,
                        liveTripLocation = liveTripLocation,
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
                                onStartRecheck = startRecheck,
                            )
                            AppTab.TRIP -> InspectionTripScreen(
                                tripDao = tripDao,
                                checkInRecords = checkInRecords,
                                onOpenRecordDetail = { detailId = it },
                                recorder = tripRecorder,
                            )
                            AppTab.SETTINGS -> SettingsScreen(onTestHealth = ::checkHealth)
                        }
                    }
                    HorizontalDivider(color = CampusColors.CardBorder, thickness = 1.dp)
                    val activeAccent = if (currentTab == AppTab.SETTINGS) {
                        CampusColors.WarmOrange
                    } else {
                        CampusColors.BluePrimary
                    }
                    NavigationBar(
                        containerColor = Color.White,
                        tonalElevation = 0.dp,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val label = when {
                                tab == AppTab.HISTORY && pendingCount > 0 -> "${tab.label}($pendingCount)"
                                tab == AppTab.TRIP && tripRecorder.recording -> "${tab.label}●"
                                else -> tab.label
                            }
                            val tabIcon = when (tab) {
                                AppTab.INSPECTION -> CampusIconKind.HOME
                                AppTab.HISTORY -> CampusIconKind.LIST
                                AppTab.TRIP -> CampusIconKind.LOCATION
                                AppTab.SETTINGS -> CampusIconKind.SETTINGS
                            }
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    CampusIcon(
                                        kind = tabIcon,
                                        tint = if (selected) activeAccent else CampusColors.TextMuted,
                                        modifier = Modifier.size(22.dp),
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = activeAccent,
                                    selectedTextColor = activeAccent,
                                    indicatorColor = activeAccent.copy(alpha = 0.12f),
                                    unselectedIconColor = CampusColors.TextMuted,
                                    unselectedTextColor = CampusColors.TextSecondary,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
