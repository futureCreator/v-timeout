package com.handongho.vtimeout.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.time.LocalDate
import java.time.LocalDateTime

@Entity(tableName = "schedules")
@TypeConverters(DateConverters::class)
data class Schedule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetDate: LocalDate,
    val createdAt: LocalDateTime = LocalDateTime.now()
)

class DateConverters {
    @TypeConverter
    fun fromLocalDate(date: LocalDate): Long = date.toEpochDay()

    @TypeConverter
    fun toLocalDate(epoch: Long): LocalDate = LocalDate.ofEpochDay(epoch)

    @TypeConverter
    fun fromLocalDateTime(dt: LocalDateTime): Long =
        dt.atZone(java.time.ZoneId.systemDefault()).toEpochSecond()

    @TypeConverter
    fun toLocalDateTime(epoch: Long): LocalDateTime =
        LocalDateTime.ofInstant(
            java.time.Instant.ofEpochSecond(epoch),
            java.time.ZoneId.systemDefault()
        )
}
