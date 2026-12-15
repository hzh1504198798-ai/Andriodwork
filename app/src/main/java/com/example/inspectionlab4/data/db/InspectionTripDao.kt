package com.example.inspectionlab4.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * 轨迹数据访问对象（武建志模块冻结契约）。
 */
@Dao
interface InspectionTripDao {
    @Insert
    suspend fun insertTrip(trip: InspectionTrip): Long

    @Insert
    suspend fun insertPoints(points: List<InspectionTripPoint>)

    @Transaction
    suspend fun saveTrip(trip: InspectionTrip, points: List<InspectionTripPoint>): Long {
        val id = insertTrip(trip)
        if (points.isNotEmpty()) {
            insertPoints(points.map { it.copy(tripId = id) })
        }
        return id
    }

    @Query("SELECT * FROM inspection_trips ORDER BY startedAt DESC, id DESC")
    fun observeAllTrips(): Flow<List<InspectionTrip>>

    @Query("SELECT * FROM inspection_trip_points WHERE tripId = :tripId ORDER BY sequence ASC")
    fun observePoints(tripId: Long): Flow<List<InspectionTripPoint>>
}
