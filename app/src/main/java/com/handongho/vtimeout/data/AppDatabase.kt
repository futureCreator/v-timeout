package com.handongho.vtimeout.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE schedules ADD COLUMN type TEXT NOT NULL DEFAULT 'GENERAL'")
        db.execSQL("ALTER TABLE schedules ADD COLUMN repeatMode TEXT NOT NULL DEFAULT 'NONE'")
        db.execSQL("ALTER TABLE schedules ADD COLUMN isLunar INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE schedules ADD COLUMN originDate INTEGER")
        db.execSQL("ALTER TABLE schedules ADD COLUMN lunarMonth INTEGER")
        db.execSQL("ALTER TABLE schedules ADD COLUMN lunarDay INTEGER")
    }
}

@Database(entities = [Schedule::class], version = 3)
@TypeConverters(DateConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scheduleDao(): ScheduleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "vtimeout.db"
                ).addMigrations(MIGRATION_2_3).build().also { INSTANCE = it }
            }
    }
}
