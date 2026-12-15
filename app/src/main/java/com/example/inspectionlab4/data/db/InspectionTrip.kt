package com.example.inspectionlab4.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 轨迹主表（武建志模块冻结实体）。
 */
@Entity(tableName = "inspection_trips")
data class InspectionTrip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val inspectorName: String,
    val startedAt: Long,
    val endedAt: Long,
    val totalDistanceMeters: Double = 0.0,
    val rawPointCount: Int = 0,
    val validPointCount: Int = 0,
    val filteredCount: Int = 0,
)

/**
 * 轨迹点明细表，严格保存 Android GPS 原始 WGS-84 坐标（武建志模块冻结实体）。
 */
@Entity(
    tableName = "inspection_trip_points",
    foreignKeys = [
        ForeignKey(
            entity = InspectionTrip::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("tripId")],
)
data class InspectionTripPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long = 0,
    val sequence: Int,
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val recordedAt: Long,
)
