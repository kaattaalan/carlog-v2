package com.carlog.garage.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FuelLogEntity::class,
        ExpenseEntity::class,
        MaintenanceEntity::class,
        VehiclePreferencesEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CarLogDatabase : RoomDatabase() {

    abstract fun carLogDao(): CarLogDao

    companion object {
        private const val DATABASE_NAME = "carlog_local.db"

        @Volatile
        private var instance: CarLogDatabase? = null

        fun getInstance(context: Context): CarLogDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CarLogDatabase::class.java,
                    DATABASE_NAME
                ).build().also { instance = it }
            }
        }
    }
}
