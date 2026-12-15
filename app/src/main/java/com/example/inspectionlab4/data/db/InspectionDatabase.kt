package com.example.inspectionlab4.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        InspectionRecord::class,
        InspectionTrip::class,
        InspectionTripPoint::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class InspectionDatabase : RoomDatabase() {
    abstract fun recordDao(): InspectionRecordDao
    abstract fun tripDao(): InspectionTripDao

    companion object {
        private val addInspectionDetails = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN note TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN photoNames TEXT NOT NULL DEFAULT ''")
            }
        }

        private val upgradeToRecheckAndTrips = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN resultType TEXT NOT NULL DEFAULT 'NORMAL'")
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN rootIssueId INTEGER")
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN parentRecordId INTEGER")
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN checklistSummary TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN latitude REAL")
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN longitude REAL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS inspection_trips (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        inspectorName TEXT NOT NULL,
                        startedAt INTEGER NOT NULL,
                        endedAt INTEGER NOT NULL,
                        totalDistanceMeters REAL NOT NULL,
                        rawPointCount INTEGER NOT NULL,
                        validPointCount INTEGER NOT NULL,
                        filteredCount INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS inspection_trip_points (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        tripId INTEGER NOT NULL,
                        sequence INTEGER NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        accuracy REAL NOT NULL,
                        recordedAt INTEGER NOT NULL,
                        FOREIGN KEY(tripId) REFERENCES inspection_trips(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_inspection_trip_points_tripId ON inspection_trip_points (tripId)",
                )
            }
        }

        private var instance: InspectionDatabase? = null

        @Synchronized
        fun get(context: Context): InspectionDatabase =
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                InspectionDatabase::class.java,
                "inspection.db",
            ).addMigrations(addInspectionDetails, upgradeToRecheckAndTrips)
                .build()
                .also { instance = it }
    }
}
