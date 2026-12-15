package com.example.inspectionlab4.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.inspectionlab4.data.model.InspectionResultType

@Entity(tableName = "inspection_records")
data class InspectionRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: String,
    val deviceName: String,
    val location: String,
    val inspectorName: String,
    val recordedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "''") val note: String = "",
    @ColumnInfo(defaultValue = "''") val photoNames: String = "",
    @ColumnInfo(defaultValue = "'NORMAL'") val resultType: String = InspectionResultType.NORMAL.name,
    val rootIssueId: Long? = null,
    val parentRecordId: Long? = null,
    @ColumnInfo(defaultValue = "''") val checklistSummary: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
)

fun InspectionRecord.photos(): List<String> =
    photoNames.lineSequence().filter(String::isNotBlank).toList()
