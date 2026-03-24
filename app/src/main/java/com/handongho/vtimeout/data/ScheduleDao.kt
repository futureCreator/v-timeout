package com.handongho.vtimeout.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY targetDate ASC, createdAt ASC")
    fun getAll(): Flow<List<Schedule>>

    @Query("SELECT * FROM schedules WHERE type = :type ORDER BY targetDate ASC, createdAt ASC")
    fun getByType(type: String): Flow<List<Schedule>>

    @Insert
    suspend fun insert(schedule: Schedule)

    @Update
    suspend fun update(schedule: Schedule)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM schedules WHERE targetDate < :today AND type = 'GENERAL'")
    suspend fun deleteExpired(today: Long)

    @Query("SELECT * FROM schedules WHERE type = 'ANNIVERSARY' AND repeatMode != 'NONE' AND targetDate < :today")
    suspend fun getExpiredAnniversaries(today: Long): List<Schedule>
}
