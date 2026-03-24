# 기념일 탭, 반복, 음력 지원 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** v-timeout 앱에 일반/기념일 탭 분리, 반복 모드(100일/매달/매년), 자동 갱신, 음력 지원을 추가한다.

**Architecture:** 기존 Schedule 엔티티에 type/repeatMode/isLunar/originDate/lunarMonth/lunarDay 필드를 추가하고, Room 마이그레이션으로 기존 데이터를 보존한다. ViewModel에서 탭 필터링과 auto-advance 로직을 처리하고, 음력 변환은 KoreanLunarCalendar 라이브러리를 사용한다.

**Tech Stack:** Kotlin, Jetpack Compose, Room, Material 3, KoreanLunarCalendar (JitPack)

**Spec:** `docs/superpowers/specs/2026-03-24-anniversary-tabs-lunar-design.md`

---

## File Structure

**Create:**
- `app/src/main/java/com/handongho/vtimeout/data/ScheduleType.kt` — ScheduleType, RepeatMode enum 정의
- `app/src/main/java/com/handongho/vtimeout/util/LunarCalendarUtil.kt` — 음력↔양력 변환 유틸
- `app/src/main/java/com/handongho/vtimeout/util/RepeatCalculator.kt` — 반복 갱신 + 회차 계산 로직
- `app/src/test/java/com/handongho/vtimeout/util/RepeatCalculatorTest.kt` — 반복/회차 단위 테스트
- `app/src/test/java/com/handongho/vtimeout/util/LunarCalendarUtilTest.kt` — 음력 변환 테스트

**Modify:**
- `settings.gradle.kts:9-15` — JitPack repository 추가
- `app/build.gradle.kts:37-68` — KoreanLunarCalendar 의존성 추가
- `app/src/main/java/com/handongho/vtimeout/data/Schedule.kt:1-37` — 신규 필드 + enum TypeConverter 추가
- `app/src/main/java/com/handongho/vtimeout/data/ScheduleDao.kt:1-25` — getByType, deleteExpired 수정, getExpiredAnniversaries 추가
- `app/src/main/java/com/handongho/vtimeout/data/AppDatabase.kt:1-27` — version 3, 마이그레이션 추가
- `app/src/main/java/com/handongho/vtimeout/viewmodel/MainViewModel.kt:1-70` — 탭 필터링, auto-advance, addSchedule 시그니처 변경
- `app/src/main/java/com/handongho/vtimeout/ui/MainScreen.kt:1-184` — TabRow 추가, onSave 시그니처 변경
- `app/src/main/java/com/handongho/vtimeout/ui/ScheduleItem.kt:1-95` — 회차/음력 표시
- `app/src/main/java/com/handongho/vtimeout/ui/AddScheduleSheet.kt:1-108` — 반복모드/음력 입력 UI

---

### Task 1: Gradle 의존성 추가

**Files:**
- Modify: `settings.gradle.kts:9-15`
- Modify: `app/build.gradle.kts:37-68`

- [ ] **Step 1: settings.gradle.kts에 JitPack repository 추가**

`settings.gradle.kts`의 `dependencyResolutionManagement.repositories` 블록에 JitPack 추가:

```kotlin
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

- [ ] **Step 2: app/build.gradle.kts에 KoreanLunarCalendar 의존성 추가**

`dependencies` 블록에 추가:

```kotlin
    // Lunar Calendar
    implementation("com.github.usingsky:KoreanLunarCalendar:0.3.1")
```

- [ ] **Step 3: Gradle sync 확인**

Run: `cd /Users/handongho/.openclaw/workspace/projects/v-timeout && ./gradlew dependencies --configuration releaseRuntimeClasspath | grep -i lunar`
Expected: KoreanLunarCalendar 의존성이 resolve됨

- [ ] **Step 4: Commit**

```bash
git add settings.gradle.kts app/build.gradle.kts
git commit -m "build: add KoreanLunarCalendar dependency via JitPack"
```

---

### Task 2: Enum 정의 및 Schedule 엔티티 확장

**Files:**
- Create: `app/src/main/java/com/handongho/vtimeout/data/ScheduleType.kt`
- Modify: `app/src/main/java/com/handongho/vtimeout/data/Schedule.kt`

- [ ] **Step 1: ScheduleType.kt 생성 — enum 정의**

```kotlin
package com.handongho.vtimeout.data

enum class ScheduleType { GENERAL, ANNIVERSARY }
enum class RepeatMode { NONE, EVERY_100_DAYS, MONTHLY, YEARLY }
```

- [ ] **Step 2: Schedule.kt에 신규 필드 추가**

`Schedule` data class에 필드 추가:

```kotlin
@Entity(tableName = "schedules")
@TypeConverters(DateConverters::class)
data class Schedule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetDate: LocalDate,
    val createdAt: LocalDateTime = LocalDateTime.now(),
    val type: ScheduleType = ScheduleType.GENERAL,
    val repeatMode: RepeatMode = RepeatMode.NONE,
    val isLunar: Boolean = false,
    val originDate: LocalDate? = null,
    val lunarMonth: Int? = null,
    val lunarDay: Int? = null
)
```

- [ ] **Step 3: DateConverters에 enum TypeConverter 추가**

`DateConverters` 클래스에 4개의 TypeConverter 메서드 추가:

```kotlin
class DateConverters {
    // ... 기존 메서드 유지 ...

    @TypeConverter
    fun fromScheduleType(type: ScheduleType): String = type.name

    @TypeConverter
    fun toScheduleType(value: String): ScheduleType = ScheduleType.valueOf(value)

    @TypeConverter
    fun fromRepeatMode(mode: RepeatMode): String = mode.name

    @TypeConverter
    fun toRepeatMode(value: String): RepeatMode = RepeatMode.valueOf(value)
}
```

- [ ] **Step 4: 기존 테스트 컴파일 확인**

Run: `./gradlew compileDebugKotlin 2>&1 | tail -5`
Expected: BUILD SUCCESSFUL (기존 Schedule 사용부는 default 파라미터로 호환됨)

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/handongho/vtimeout/data/ScheduleType.kt app/src/main/java/com/handongho/vtimeout/data/Schedule.kt
git commit -m "feat: add ScheduleType/RepeatMode enums and extend Schedule entity"
```

---

### Task 3: DB 마이그레이션 및 DAO 변경

**Files:**
- Modify: `app/src/main/java/com/handongho/vtimeout/data/AppDatabase.kt`
- Modify: `app/src/main/java/com/handongho/vtimeout/data/ScheduleDao.kt`

- [ ] **Step 1: AppDatabase.kt — 마이그레이션 추가 및 version 3으로 변경**

```kotlin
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
```

- [ ] **Step 2: ScheduleDao.kt — 쿼리 변경 및 추가**

```kotlin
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
```

- [ ] **Step 3: 컴파일 확인**

Run: `./gradlew compileDebugKotlin 2>&1 | tail -5`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/handongho/vtimeout/data/AppDatabase.kt app/src/main/java/com/handongho/vtimeout/data/ScheduleDao.kt
git commit -m "feat: add Room migration 2→3 and update DAO queries for anniversary support"
```

---

### Task 4: 음력 변환 유틸리티

**Files:**
- Create: `app/src/main/java/com/handongho/vtimeout/util/LunarCalendarUtil.kt`
- Create: `app/src/test/java/com/handongho/vtimeout/util/LunarCalendarUtilTest.kt`

- [ ] **Step 1: 테스트 작성**

```kotlin
package com.handongho.vtimeout.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate

class LunarCalendarUtilTest {

    @Test
    fun `lunar to solar - 설날 2026`() {
        // 음력 2026년 1월 1일 = 양력 2026년 2월 17일
        val result = LunarCalendarUtil.lunarToSolar(2026, 1, 1)
        assertNotNull(result)
        assertEquals(LocalDate.of(2026, 2, 17), result)
    }

    @Test
    fun `lunar to solar - 추석 2026`() {
        // 음력 2026년 8월 15일 = 양력 2026년 9월 27일 (확인 필요)
        val result = LunarCalendarUtil.lunarToSolar(2026, 8, 15)
        assertNotNull(result)
        // 양력 월이 9월 또는 10월 범위 내인지 확인
        assert(result!!.monthValue in 9..10)
    }

    @Test
    fun `solar to lunar round-trip`() {
        val solarDate = LocalDate.of(2026, 2, 17)
        val lunar = LunarCalendarUtil.solarToLunar(solarDate)
        assertNotNull(lunar)
        assertEquals(1, lunar!!.month)
        assertEquals(1, lunar.day)
    }

    @Test
    fun `invalid lunar date returns null`() {
        val result = LunarCalendarUtil.lunarToSolar(2026, 13, 1)
        assertEquals(null, result)
    }
}
```

- [ ] **Step 2: 테스트 실행 — 실패 확인**

Run: `./gradlew test --tests "com.handongho.vtimeout.util.LunarCalendarUtilTest" 2>&1 | tail -10`
Expected: FAIL (LunarCalendarUtil not found)

- [ ] **Step 3: LunarCalendarUtil 구현**

```kotlin
package com.handongho.vtimeout.util

import com.usingsky.calendar.KoreanLunarCalendar
import java.time.LocalDate

data class LunarDate(val year: Int, val month: Int, val day: Int, val isLeapMonth: Boolean = false)

object LunarCalendarUtil {
    private fun calendar(): KoreanLunarCalendar = KoreanLunarCalendar.getInstance()

    fun lunarToSolar(year: Int, month: Int, day: Int, isLeapMonth: Boolean = false): LocalDate? {
        val cal = calendar()
        val valid = cal.setLunarDate(year, month, day, isLeapMonth)
        if (!valid) return null
        val iso = cal.solarIsoFormat // "YYYY-MM-DD"
        return try {
            LocalDate.parse(iso)
        } catch (_: Exception) {
            null
        }
    }

    fun solarToLunar(date: LocalDate): LunarDate? {
        val cal = calendar()
        val valid = cal.setSolarDate(date.year, date.monthValue, date.dayOfMonth)
        if (!valid) return null
        val iso = cal.lunarIsoFormat // "YYYY-MM-DD"
        return try {
            val parts = iso.split("-")
            LunarDate(
                year = parts[0].toInt(),
                month = parts[1].toInt(),
                day = parts[2].toInt(),
                isLeapMonth = cal.isIntercalation
            )
        } catch (_: Exception) {
            null
        }
    }
}
```

- [ ] **Step 4: 테스트 실행 — 통과 확인**

Run: `./gradlew test --tests "com.handongho.vtimeout.util.LunarCalendarUtilTest" 2>&1 | tail -10`
Expected: BUILD SUCCESSFUL, 4 tests passed

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/handongho/vtimeout/util/LunarCalendarUtil.kt app/src/test/java/com/handongho/vtimeout/util/LunarCalendarUtilTest.kt
git commit -m "feat: add LunarCalendarUtil for Korean lunar-solar date conversion"
```

---

### Task 5: 반복 갱신 및 회차 계산 로직

**Files:**
- Create: `app/src/main/java/com/handongho/vtimeout/util/RepeatCalculator.kt`
- Create: `app/src/test/java/com/handongho/vtimeout/util/RepeatCalculatorTest.kt`

- [ ] **Step 1: 테스트 작성**

```kotlin
package com.handongho.vtimeout.util

import com.handongho.vtimeout.data.RepeatMode
import com.handongho.vtimeout.data.Schedule
import com.handongho.vtimeout.data.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RepeatCalculatorTest {

    private fun anniversary(
        originDate: LocalDate,
        targetDate: LocalDate,
        repeatMode: RepeatMode,
        isLunar: Boolean = false,
        lunarMonth: Int? = null,
        lunarDay: Int? = null
    ) = Schedule(
        name = "test",
        targetDate = targetDate,
        type = ScheduleType.ANNIVERSARY,
        repeatMode = repeatMode,
        originDate = originDate,
        isLunar = isLunar,
        lunarMonth = lunarMonth,
        lunarDay = lunarDay
    )

    // --- advanceToNextOccurrence ---

    @Test
    fun `100-day repeat advances correctly`() {
        val origin = LocalDate.of(2026, 1, 1)
        val schedule = anniversary(origin, origin, RepeatMode.EVERY_100_DAYS)
        val today = LocalDate.of(2026, 4, 15) // day 104
        val next = RepeatCalculator.advanceToNextOccurrence(schedule, today)
        // origin + 200 days = 2026-07-20
        assertEquals(LocalDate.of(2026, 7, 20), next)
    }

    @Test
    fun `100-day repeat when today is exactly on milestone`() {
        val origin = LocalDate.of(2026, 1, 1)
        val schedule = anniversary(origin, origin, RepeatMode.EVERY_100_DAYS)
        val today = LocalDate.of(2026, 4, 11) // exactly day 100
        val next = RepeatCalculator.advanceToNextOccurrence(schedule, today)
        // day 100 has passed (<=today), so next is day 200
        assertEquals(LocalDate.of(2026, 7, 20), next)
    }

    @Test
    fun `monthly repeat no drift from origin`() {
        val origin = LocalDate.of(2026, 1, 31)
        val schedule = anniversary(origin, origin, RepeatMode.MONTHLY)
        val today = LocalDate.of(2026, 3, 15)
        val next = RepeatCalculator.advanceToNextOccurrence(schedule, today)
        // origin + 3 months = 2026-04-30 (Apr has 30 days, caps from 31)
        assertEquals(LocalDate.of(2026, 4, 30), next)
    }

    @Test
    fun `monthly repeat origin-based avoids chain drift`() {
        // Jan 31 → Feb 28 → should go to Mar 31, not Mar 28
        val origin = LocalDate.of(2026, 1, 31)
        val schedule = anniversary(origin, origin, RepeatMode.MONTHLY)
        val today = LocalDate.of(2026, 3, 30) // after Feb 28, before Apr 30
        val next = RepeatCalculator.advanceToNextOccurrence(schedule, today)
        // origin + 2 = Mar 31 is past, origin + 3 = Apr 30
        assertEquals(LocalDate.of(2026, 4, 30), next)
    }

    @Test
    fun `yearly repeat advances correctly`() {
        val origin = LocalDate.of(2024, 6, 15)
        val schedule = anniversary(origin, origin, RepeatMode.YEARLY)
        val today = LocalDate.of(2026, 7, 1)
        val next = RepeatCalculator.advanceToNextOccurrence(schedule, today)
        assertEquals(LocalDate.of(2027, 6, 15), next)
    }

    @Test
    fun `no repeat returns targetDate`() {
        val schedule = anniversary(
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 6, 1),
            RepeatMode.NONE
        )
        val result = RepeatCalculator.advanceToNextOccurrence(schedule, LocalDate.of(2026, 3, 1))
        assertEquals(LocalDate.of(2026, 6, 1), result)
    }

    @Test
    fun `null originDate returns targetDate`() {
        val schedule = Schedule(
            name = "test",
            targetDate = LocalDate.of(2026, 6, 1),
            type = ScheduleType.GENERAL,
            repeatMode = RepeatMode.NONE
        )
        val result = RepeatCalculator.advanceToNextOccurrence(schedule, LocalDate.of(2026, 3, 1))
        assertEquals(LocalDate.of(2026, 6, 1), result)
    }

    // --- calculateMilestone ---

    @Test
    fun `100-day milestone text`() {
        val origin = LocalDate.of(2026, 1, 1)
        val target = LocalDate.of(2026, 4, 11) // day 100
        val schedule = anniversary(origin, target, RepeatMode.EVERY_100_DAYS)
        assertEquals("100일째", RepeatCalculator.calculateMilestone(schedule))
    }

    @Test
    fun `monthly milestone text`() {
        val origin = LocalDate.of(2026, 1, 15)
        val target = LocalDate.of(2026, 6, 15) // 5 months
        val schedule = anniversary(origin, target, RepeatMode.MONTHLY)
        assertEquals("5개월째", RepeatCalculator.calculateMilestone(schedule))
    }

    @Test
    fun `yearly milestone text`() {
        val origin = LocalDate.of(2023, 6, 15)
        val target = LocalDate.of(2026, 6, 15) // 3 years
        val schedule = anniversary(origin, target, RepeatMode.YEARLY)
        assertEquals("3주년", RepeatCalculator.calculateMilestone(schedule))
    }

    @Test
    fun `no repeat returns null milestone`() {
        val schedule = anniversary(
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 6, 1),
            RepeatMode.NONE
        )
        assertNull(RepeatCalculator.calculateMilestone(schedule))
    }

    @Test
    fun `null originDate returns null milestone`() {
        val schedule = Schedule(
            name = "test",
            targetDate = LocalDate.of(2026, 6, 1),
            type = ScheduleType.GENERAL,
            repeatMode = RepeatMode.NONE
        )
        assertNull(RepeatCalculator.calculateMilestone(schedule))
    }

    // --- yearly lunar repeat ---

    @Test
    fun `yearly lunar repeat advances using lunar-to-solar conversion`() {
        // 음력 1월 1일 (설날) 기념일
        val origin = LocalDate.of(2025, 1, 29) // 2025년 음력 1.1 = 양력 1.29
        val schedule = anniversary(
            originDate = origin,
            targetDate = origin,
            repeatMode = RepeatMode.YEARLY,
            isLunar = true,
            lunarMonth = 1,
            lunarDay = 1
        )
        val today = LocalDate.of(2026, 3, 1) // 2026년 설날(2.17) 이후
        val next = RepeatCalculator.advanceToNextOccurrence(schedule, today)
        // 2027년 음력 1.1의 양력 날짜여야 함
        assert(next.year == 2027)
    }
}
```

- [ ] **Step 2: 테스트 실행 — 실패 확인**

Run: `./gradlew test --tests "com.handongho.vtimeout.util.RepeatCalculatorTest" 2>&1 | tail -10`
Expected: FAIL (RepeatCalculator not found)

- [ ] **Step 3: RepeatCalculator 구현**

```kotlin
package com.handongho.vtimeout.util

import com.handongho.vtimeout.data.RepeatMode
import com.handongho.vtimeout.data.Schedule
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object RepeatCalculator {

    fun advanceToNextOccurrence(schedule: Schedule, today: LocalDate): LocalDate {
        val origin = schedule.originDate ?: return schedule.targetDate

        return when (schedule.repeatMode) {
            RepeatMode.EVERY_100_DAYS -> {
                var next = origin
                while (next <= today) next = next.plusDays(100)
                next
            }
            RepeatMode.MONTHLY -> {
                var monthsToAdd = 0L
                var next = origin
                while (next <= today) {
                    monthsToAdd++
                    next = origin.plusMonths(monthsToAdd)
                }
                next
            }
            RepeatMode.YEARLY -> {
                if (schedule.isLunar && schedule.lunarMonth != null && schedule.lunarDay != null) {
                    var year = origin.year
                    var next: LocalDate
                    do {
                        year++
                        next = LunarCalendarUtil.lunarToSolar(year, schedule.lunarMonth, schedule.lunarDay)
                            ?: origin.plusYears((year - origin.year).toLong())
                    } while (next <= today)
                    next
                } else {
                    var yearsToAdd = 0L
                    var next = origin
                    while (next <= today) {
                        yearsToAdd++
                        next = origin.plusYears(yearsToAdd)
                    }
                    next
                }
            }
            RepeatMode.NONE -> schedule.targetDate
        }
    }

    fun calculateMilestone(schedule: Schedule): String? {
        val origin = schedule.originDate ?: return null

        return when (schedule.repeatMode) {
            RepeatMode.EVERY_100_DAYS -> {
                val days = ChronoUnit.DAYS.between(origin, schedule.targetDate)
                "${days}일째"
            }
            RepeatMode.MONTHLY -> {
                val months = ChronoUnit.MONTHS.between(origin, schedule.targetDate)
                "${months}개월째"
            }
            RepeatMode.YEARLY -> {
                val years = ChronoUnit.YEARS.between(origin, schedule.targetDate)
                "${years}주년"
            }
            RepeatMode.NONE -> null
        }
    }
}
```

- [ ] **Step 4: 테스트 실행 — 통과 확인**

Run: `./gradlew test --tests "com.handongho.vtimeout.util.RepeatCalculatorTest" 2>&1 | tail -10`
Expected: BUILD SUCCESSFUL, 12 tests passed

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/handongho/vtimeout/util/RepeatCalculator.kt app/src/test/java/com/handongho/vtimeout/util/RepeatCalculatorTest.kt
git commit -m "feat: add RepeatCalculator for advance and milestone logic"
```

---

### Task 6: ViewModel 확장 — 탭 필터링 + auto-advance

**Files:**
- Modify: `app/src/main/java/com/handongho/vtimeout/viewmodel/MainViewModel.kt`

- [ ] **Step 1: ScheduleUiItem에 milestone 필드 추가**

`MainViewModel.kt` 상단의 `ScheduleUiItem` 변경:

```kotlin
data class ScheduleUiItem(
    val schedule: Schedule,
    val daysLeft: Long,
    val milestone: String? = null
)
```

- [ ] **Step 2: MainViewModel에 탭 상태 및 필터링 추가**

전체 `MainViewModel` 교체:

```kotlin
package com.handongho.vtimeout.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.handongho.vtimeout.data.RepeatMode
import com.handongho.vtimeout.data.Schedule
import com.handongho.vtimeout.data.ScheduleDao
import com.handongho.vtimeout.data.ScheduleType
import com.handongho.vtimeout.util.RepeatCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ScheduleUiItem(
    val schedule: Schedule,
    val daysLeft: Long,
    val milestone: String? = null
)

class MainViewModel(private val dao: ScheduleDao) : ViewModel() {

    private val _today = MutableStateFlow(LocalDate.now())

    private val _selectedTab = MutableStateFlow(ScheduleType.GENERAL)
    val selectedTab: StateFlow<ScheduleType> = _selectedTab

    // 세 개의 Flow를 combine하여 탭 변경에 반응적으로 필터링
    val items: StateFlow<List<ScheduleUiItem>> = combine(
        dao.getAll(), _today, _selectedTab
    ) { schedules, today, tab ->
        schedules
            .filter { it.type == tab }
            .map { schedule ->
                val daysLeft = (schedule.targetDate.toEpochDay() - today.toEpochDay()).coerceAtLeast(0)
                val milestone = RepeatCalculator.calculateMilestone(schedule)
                ScheduleUiItem(schedule = schedule, daysLeft = daysLeft, milestone = milestone)
            }.sortedWith(
                compareBy<ScheduleUiItem> { it.daysLeft }
                    .thenBy { it.schedule.targetDate }
                    .thenBy { it.schedule.createdAt }
            )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectTab(tab: ScheduleType) {
        _selectedTab.value = tab
    }

    fun refreshToday() {
        _today.value = LocalDate.now()
    }

    // auto-advance와 cleanup을 단일 코루틴에서 순차 실행 (경쟁 조건 방지)
    fun onResume() {
        viewModelScope.launch {
            // 1. 먼저 기념일 auto-advance
            val today = LocalDate.now()
            val expired = dao.getExpiredAnniversaries(today.toEpochDay())
            for (schedule in expired) {
                val nextDate = RepeatCalculator.advanceToNextOccurrence(schedule, today)
                dao.update(schedule.copy(targetDate = nextDate))
            }
            // 2. 그 다음 일반 일정 만료 삭제
            dao.deleteExpired(today.toEpochDay())
            // 3. 오늘 날짜 갱신
            _today.value = today
        }
    }

    fun addSchedule(
        name: String,
        targetDate: LocalDate,
        type: ScheduleType = ScheduleType.GENERAL,
        repeatMode: RepeatMode = RepeatMode.NONE,
        isLunar: Boolean = false,
        originDate: LocalDate? = null,
        lunarMonth: Int? = null,
        lunarDay: Int? = null
    ) {
        viewModelScope.launch {
            dao.insert(
                Schedule(
                    name = name,
                    targetDate = targetDate,
                    type = type,
                    repeatMode = repeatMode,
                    isLunar = isLunar,
                    originDate = originDate,
                    lunarMonth = lunarMonth,
                    lunarDay = lunarDay
                )
            )
        }
    }

    fun updateSchedule(schedule: Schedule) {
        viewModelScope.launch {
            dao.update(schedule)
        }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch {
            dao.deleteById(id)
        }
    }

    fun reinsertSchedule(schedule: Schedule) {
        viewModelScope.launch {
            dao.insert(schedule.copy(id = 0))
        }
    }
}
```

- [ ] **Step 3: 컴파일 확인**

Run: `./gradlew compileDebugKotlin 2>&1 | tail -5`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: 기존 테스트 호환성 확인**

Run: `./gradlew test 2>&1 | tail -10`
Expected: BUILD SUCCESSFUL (ScheduleUiItem의 milestone 기본값 null로 기존 테스트 호환)

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/handongho/vtimeout/viewmodel/MainViewModel.kt
git commit -m "feat: add tab filtering and auto-advance to MainViewModel"
```

---

### Task 7: MainScreen — TabRow 추가

**Files:**
- Modify: `app/src/main/java/com/handongho/vtimeout/ui/MainScreen.kt`

- [ ] **Step 1: MainScreen에 TabRow 추가 및 라이프사이클 순서 변경**

`MainScreen` composable 전체 교체:

```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val items by viewModel.items.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    var showAddSheet by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<Schedule?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // auto-advance → cleanup → refresh를 단일 코루틴에서 순차 실행
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onResume()
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("v-timeout") }
                )
                TabRow(
                    selectedTabIndex = if (selectedTab == ScheduleType.GENERAL) 0 else 1
                ) {
                    Tab(
                        selected = selectedTab == ScheduleType.GENERAL,
                        onClick = { viewModel.selectTab(ScheduleType.GENERAL) },
                        text = { Text("일반") }
                    )
                    Tab(
                        selected = selectedTab == ScheduleType.ANNIVERSARY,
                        onClick = { viewModel.selectTab(ScheduleType.ANNIVERSARY) },
                        text = { Text("기념일") }
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true }
            ) {
                Icon(Icons.Default.Add, contentDescription = "일정 추가")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PixelCharacter(
                        state = CharacterState.COMFORTABLE,
                        modifier = Modifier.size(56.dp, 72.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (selectedTab == ScheduleType.GENERAL)
                            "일정을 추가해보세요!"
                        else
                            "기념일을 추가해보세요!",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = items,
                    key = { it.schedule.id }
                ) { item ->
                    SwipeToDismissItem(
                        item = item,
                        onDelete = { deletedItem ->
                            viewModel.deleteSchedule(deletedItem.schedule.id)
                        },
                        onClick = { editingSchedule = item.schedule },
                        snackbarHostState = snackbarHostState,
                        onUndo = { schedule ->
                            viewModel.reinsertSchedule(schedule)
                        }
                    )
                }
            }
        }
    }

    // Add sheet — pass current tab type
    if (showAddSheet) {
        AddScheduleSheet(
            isAnniversary = selectedTab == ScheduleType.ANNIVERSARY,
            onSave = { name, targetDate, repeatMode, isLunar, originDate, lunarMonth, lunarDay ->
                viewModel.addSchedule(
                    name = name,
                    targetDate = targetDate,
                    type = selectedTab,
                    repeatMode = repeatMode,
                    isLunar = isLunar,
                    originDate = originDate,
                    lunarMonth = lunarMonth,
                    lunarDay = lunarDay
                )
                showAddSheet = false
            },
            onDismiss = { showAddSheet = false }
        )
    }

    // Edit sheet
    editingSchedule?.let { schedule ->
        AddScheduleSheet(
            editSchedule = schedule,
            isAnniversary = schedule.type == ScheduleType.ANNIVERSARY,
            onSave = { name, targetDate, repeatMode, isLunar, originDate, lunarMonth, lunarDay ->
                viewModel.updateSchedule(
                    schedule.copy(
                        name = name,
                        targetDate = targetDate,
                        repeatMode = repeatMode,
                        isLunar = isLunar,
                        originDate = originDate,
                        lunarMonth = lunarMonth,
                        lunarDay = lunarDay
                    )
                )
                editingSchedule = null
            },
            onDismiss = { editingSchedule = null }
        )
    }
}
```

MainScreen.kt 파일 상단에 아래 import 추가 필요:
```kotlin
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import com.handongho.vtimeout.data.ScheduleType
import com.handongho.vtimeout.data.RepeatMode
```

- [ ] **Step 2: AddScheduleSheet 전체 교체**

MainScreen과 AddScheduleSheet는 시그니처 의존성이 있으므로 함께 변경한다.

```kotlin
package com.handongho.vtimeout.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.handongho.vtimeout.data.RepeatMode
import com.handongho.vtimeout.data.Schedule
import com.handongho.vtimeout.util.LunarCalendarUtil
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScheduleSheet(
    editSchedule: Schedule? = null,
    isAnniversary: Boolean = false,
    onSave: (
        name: String,
        targetDate: LocalDate,
        repeatMode: RepeatMode,
        isLunar: Boolean,
        originDate: LocalDate?,
        lunarMonth: Int?,
        lunarDay: Int?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(editSchedule?.name ?: "") }
    var targetDate by remember { mutableStateOf(editSchedule?.targetDate) }
    var showTargetPicker by remember { mutableStateOf(false) }

    // Anniversary fields
    var repeatMode by remember {
        mutableStateOf(editSchedule?.repeatMode ?: if (isAnniversary) RepeatMode.EVERY_100_DAYS else RepeatMode.NONE)
    }
    var isLunar by remember { mutableStateOf(editSchedule?.isLunar ?: false) }
    var lunarMonthText by remember { mutableStateOf(editSchedule?.lunarMonth?.toString() ?: "") }
    var lunarDayText by remember { mutableStateOf(editSchedule?.lunarDay?.toString() ?: "") }

    // Compute originDate and actual targetDate for lunar
    val lunarMonth = lunarMonthText.toIntOrNull()
    val lunarDay = lunarDayText.toIntOrNull()

    val computedTargetDate = if (isAnniversary && isLunar && lunarMonth != null && lunarDay != null) {
        val currentYear = LocalDate.now().year
        LunarCalendarUtil.lunarToSolar(currentYear, lunarMonth, lunarDay)
            ?: LunarCalendarUtil.lunarToSolar(currentYear + 1, lunarMonth, lunarDay)
    } else {
        targetDate
    }

    val isValid = name.isNotBlank() && if (isAnniversary && isLunar) {
        lunarMonth != null && lunarDay != null && lunarMonth in 1..12 && lunarDay in 1..30 && computedTargetDate != null
    } else if (isAnniversary) {
        targetDate != null
    } else {
        targetDate != null && targetDate?.isAfter(LocalDate.now()) == true
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = if (editSchedule != null) {
                    if (isAnniversary) "기념일 수정" else "일정 수정"
                } else {
                    if (isAnniversary) "새 기념일" else "새 일정"
                },
                style = MaterialTheme.typography.headlineMedium
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Name field
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 50) name = it },
                label = { Text("이름") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Anniversary-specific fields
            if (isAnniversary) {
                // Repeat mode selector
                Text(
                    text = "반복",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val modes = listOf(
                        RepeatMode.EVERY_100_DAYS to "100일",
                        RepeatMode.MONTHLY to "매달",
                        RepeatMode.YEARLY to "매년"
                    )
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = repeatMode == mode,
                            onClick = { repeatMode = mode },
                            shape = SegmentedButtonDefaults.itemShape(index, modes.size)
                        ) {
                            Text(label)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Lunar toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "음력",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Switch(
                        checked = isLunar,
                        onCheckedChange = { isLunar = it }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Date input
            if (isAnniversary && isLunar) {
                // Lunar date input — month/day fields
                Text(
                    text = "음력 날짜",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = lunarMonthText,
                        onValueChange = { v ->
                            if (v.length <= 2 && v.all { it.isDigit() }) lunarMonthText = v
                        },
                        label = { Text("월") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lunarDayText,
                        onValueChange = { v ->
                            if (v.length <= 2 && v.all { it.isDigit() }) lunarDayText = v
                        },
                        label = { Text("일") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Show converted solar date
                if (computedTargetDate != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "→ 양력 ${computedTargetDate}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                // Solar date picker button
                OutlinedButton(
                    onClick = { showTargetPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = targetDate?.toString() ?: if (isAnniversary) "시작일 선택" else "목표일 선택",
                        color = if (targetDate != null)
                            MaterialTheme.colorScheme.onSurface
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Save button
            Button(
                onClick = {
                    val finalTarget: LocalDate
                    val finalOrigin: LocalDate?
                    val finalLunarMonth: Int?
                    val finalLunarDay: Int?

                    if (isAnniversary && isLunar && computedTargetDate != null) {
                        finalTarget = computedTargetDate
                        finalOrigin = computedTargetDate
                        finalLunarMonth = lunarMonth
                        finalLunarDay = lunarDay
                    } else if (isAnniversary && targetDate != null) {
                        finalTarget = targetDate!!
                        finalOrigin = targetDate!!
                        finalLunarMonth = null
                        finalLunarDay = null
                    } else if (targetDate != null) {
                        finalTarget = targetDate!!
                        finalOrigin = null
                        finalLunarMonth = null
                        finalLunarDay = null
                    } else return@Button

                    onSave(
                        name.trim(),
                        finalTarget,
                        if (isAnniversary) repeatMode else RepeatMode.NONE,
                        isLunar && isAnniversary,
                        finalOrigin,
                        finalLunarMonth,
                        finalLunarDay
                    )
                },
                enabled = isValid,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("저장")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Solar date picker dialog
    if (showTargetPicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = targetDate?.atStartOfDay(ZoneId.systemDefault())
                ?.toInstant()?.toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showTargetPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        targetDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                    }
                    showTargetPicker = false
                }) { Text("확인") }
            },
            dismissButton = {
                TextButton(onClick = { showTargetPicker = false }) { Text("취소") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
```

- [ ] **Step 3: 컴파일 확인**

Run: `./gradlew compileDebugKotlin 2>&1 | tail -10`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/handongho/vtimeout/ui/MainScreen.kt app/src/main/java/com/handongho/vtimeout/ui/AddScheduleSheet.kt
git commit -m "feat: add TabRow, repeat mode selector, and lunar date input UI"
```

---

### Task 8: ScheduleItem — 회차 및 음력 표시

**Files:**
- Modify: `app/src/main/java/com/handongho/vtimeout/ui/ScheduleItem.kt`

- [ ] **Step 1: ScheduleItem에 회차 텍스트와 음력 날짜 표시 추가**

기존 `ScheduleItem` composable 교체:

```kotlin
package com.handongho.vtimeout.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.handongho.vtimeout.ui.theme.*
import com.handongho.vtimeout.viewmodel.ScheduleUiItem

@Composable
fun ScheduleItem(
    item: ScheduleUiItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = stateFromDaysLeft(item.daysLeft)
    val ddayColor = when (state) {
        CharacterState.COMFORTABLE -> ComfortableStart
        CharacterState.CAUTION -> CautionStart
        CharacterState.URGENT -> UrgentStart
    }
    val ddayText = if (item.daysLeft > 0) "D-${item.daysLeft}" else "D-Day"

    val targetDate = item.schedule.targetDate

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Calendar block
            Column(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "${targetDate.monthValue}월",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${targetDate.dayOfMonth}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Name + milestone/lunar info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.schedule.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Milestone or lunar info
                val subtitle = buildSubtitle(item)
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // D-day
            Text(
                text = ddayText,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = ddayColor
            )
        }
    }
}

private fun buildSubtitle(item: ScheduleUiItem): String? {
    val parts = mutableListOf<String>()

    // Milestone text
    item.milestone?.let { parts.add(it) }

    // Lunar date info: "음력 1.1 → 양력 2026.2.17"
    if (item.schedule.isLunar && item.schedule.lunarMonth != null && item.schedule.lunarDay != null) {
        val target = item.schedule.targetDate
        parts.add("음력 ${item.schedule.lunarMonth}.${item.schedule.lunarDay} → 양력 ${target.year}.${target.monthValue}.${target.dayOfMonth}")
    }

    return parts.joinToString(" · ").ifEmpty { null }
}
```

- [ ] **Step 2: 컴파일 확인**

Run: `./gradlew compileDebugKotlin 2>&1 | tail -5`
Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/handongho/vtimeout/ui/ScheduleItem.kt
git commit -m "feat: display milestone and lunar date info in ScheduleItem"
```

---

### Task 9: 전체 테스트 실행 및 최종 확인

**Files:**
- Modify: `app/src/test/java/com/handongho/vtimeout/data/ScheduleTest.kt` (enum converter 테스트 추가)

- [ ] **Step 1: DateConvertersTest에 enum TypeConverter 테스트 추가**

`ScheduleTest.kt`에 테스트 추가:

```kotlin
package com.handongho.vtimeout.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class DateConvertersTest {
    private val converters = DateConverters()

    @Test
    fun `localDate round-trips through epoch day`() {
        val date = LocalDate.of(2026, 7, 15)
        val epoch = converters.fromLocalDate(date)
        assertEquals(date, converters.toLocalDate(epoch))
    }

    @Test
    fun `localDateTime round-trips through epoch second`() {
        val dt = LocalDateTime.of(2026, 3, 24, 14, 30, 0)
        val epoch = converters.fromLocalDateTime(dt)
        assertEquals(dt, converters.toLocalDateTime(epoch))
    }

    @Test
    fun `scheduleType round-trips through string`() {
        val type = ScheduleType.ANNIVERSARY
        val str = converters.fromScheduleType(type)
        assertEquals("ANNIVERSARY", str)
        assertEquals(type, converters.toScheduleType(str))
    }

    @Test
    fun `repeatMode round-trips through string`() {
        val mode = RepeatMode.EVERY_100_DAYS
        val str = converters.fromRepeatMode(mode)
        assertEquals("EVERY_100_DAYS", str)
        assertEquals(mode, converters.toRepeatMode(str))
    }
}
```

- [ ] **Step 2: 전체 단위 테스트 실행**

Run: `./gradlew test 2>&1 | tail -15`
Expected: BUILD SUCCESSFUL, 모든 테스트 통과

- [ ] **Step 3: APK 빌드 확인**

Run: `./gradlew assembleDebug 2>&1 | tail -5`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add app/src/test/java/com/handongho/vtimeout/data/ScheduleTest.kt
git commit -m "test: add enum TypeConverter round-trip tests"
```

---

### Task 10: 최종 통합 커밋

- [ ] **Step 1: 전체 변경 파일 확인**

Run: `git log --oneline -10`
Expected: Task 1~10의 커밋들이 순서대로 나타남

- [ ] **Step 2: 전체 테스트 최종 확인**

Run: `./gradlew test assembleDebug 2>&1 | tail -10`
Expected: BUILD SUCCESSFUL
