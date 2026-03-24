# v-timeout Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build an Android countdown timer app that shows remaining time until target dates as a percentage with pixel character animations.

**Architecture:** Single-Activity MVVM with Jetpack Compose + Room. Data flows from Room DB → DAO → ViewModel (StateFlow) → Compose UI. Pixel characters drawn via Canvas API at the progress bar edge.

**Tech Stack:** Kotlin 2.1, Jetpack Compose (BOM 2025.08.00), Material 3, Room, KSP

**Spec:** `docs/superpowers/specs/2026-03-24-v-timeout-design.md`

---

## File Structure

```
v-timeout/
├── build.gradle.kts                          # Root build (AGP + Kotlin + KSP plugins)
├── settings.gradle.kts                       # Project settings
├── gradle.properties                         # JVM + Android properties
├── gradle/
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties
├── gradlew / gradlew.bat
├── app/
│   ├── build.gradle.kts                      # App module (Compose + Room deps)
│   ├── src/
│   │   ├── main/
│   │   │   ├── AndroidManifest.xml
│   │   │   ├── res/
│   │   │   │   ├── font/
│   │   │   │   │   ├── pretendard_regular.otf
│   │   │   │   │   ├── pretendard_medium.otf
│   │   │   │   │   ├── pretendard_bold.otf
│   │   │   │   │   └── jetbrainsmono_regular.ttf
│   │   │   │   └── values/
│   │   │   │       └── strings.xml
│   │   │   └── java/com/handongho/vtimeout/
│   │   │       ├── VTimeoutApp.kt            # Application class (DB singleton)
│   │   │       ├── MainActivity.kt           # Single activity, setContent
│   │   │       ├── data/
│   │   │       │   ├── Schedule.kt           # Entity + TypeConverters
│   │   │       │   ├── ScheduleDao.kt        # Room DAO
│   │   │       │   └── AppDatabase.kt        # Room Database
│   │   │       ├── ui/
│   │   │       │   ├── theme/
│   │   │       │   │   ├── Color.kt          # Fixed state colors
│   │   │       │   │   ├── Type.kt           # Pretendard + JetBrains Mono
│   │   │       │   │   └── Theme.kt          # Material 3 light/dark
│   │   │       │   ├── MainScreen.kt         # List + FAB + empty state
│   │   │       │   ├── ScheduleItem.kt       # Card with progress bar + character
│   │   │       │   ├── PixelCharacter.kt     # Canvas pixel art renderer
│   │   │       │   └── AddScheduleSheet.kt   # Bottom sheet for add/edit
│   │   │       └── viewmodel/
│   │   │           ├── MainViewModel.kt      # State, CRUD, remaining rate calc
│   │   │           └── MainViewModelFactory.kt
│   │   └── test/java/com/handongho/vtimeout/
│   │       ├── data/
│   │       │   └── ScheduleTest.kt           # Entity + TypeConverter tests
│   │       └── viewmodel/
│   │           └── MainViewModelTest.kt      # Remaining rate + sort logic tests
│   └── (androidTest deferred to v1.1)
└── docs/
    └── superpowers/
        ├── specs/2026-03-24-v-timeout-design.md
        └── plans/2026-03-24-v-timeout-implementation.md
```

---

## Task 1: Project Scaffolding

**Files:**
- Create: `build.gradle.kts` (root)
- Create: `settings.gradle.kts`
- Create: `gradle.properties`
- Create: `app/build.gradle.kts`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/res/values/strings.xml`

- [ ] **Step 0: Create .gitignore**

```gitignore
# .gitignore
*.iml
.gradle
/local.properties
/.idea
/build
/app/build
/captures
.externalNativeBuild
.cxx
*.apk
*.aab
*.ap_
*.dex
```

- [ ] **Step 1: Generate Gradle wrapper**

```bash
cd /Users/handongho/.openclaw/workspace/projects/v-timeout
gradle wrapper --gradle-version 8.11.1
```

Expected: `gradlew`, `gradlew.bat`, `gradle/wrapper/` created.

- [ ] **Step 2: Create root build.gradle.kts**

```kotlin
// build.gradle.kts
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.1.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.0" apply false
    id("com.google.devtools.ksp") version "2.1.0-1.0.29" apply false
}
```

- [ ] **Step 3: Create settings.gradle.kts**

```kotlin
// settings.gradle.kts
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "v-timeout"
include(":app")
```

- [ ] **Step 4: Create gradle.properties**

```properties
# gradle.properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
```

- [ ] **Step 5: Create app/build.gradle.kts**

```kotlin
// app/build.gradle.kts
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.handongho.vtimeout"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.handongho.vtimeout"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // Compose BOM
    val composeBom = platform("androidx.compose:compose-bom:2025.08.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    // Compose
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Activity + ViewModel
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")

    // Room
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Core
    implementation("androidx.core:core-ktx:1.15.0")

    // Test
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.room:room-testing:2.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
```

- [ ] **Step 6: Create AndroidManifest.xml**

```xml
<!-- app/src/main/AndroidManifest.xml -->
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application
        android:name=".VTimeoutApp"
        android:label="@string/app_name"
        android:icon="@mipmap/ic_launcher"
        android:theme="@android:style/Theme.Material.Light.NoActionBar"
        android:supportsRtl="true">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

- [ ] **Step 7: Create strings.xml**

```xml
<!-- app/src/main/res/values/strings.xml -->
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">v-timeout</string>
</resources>
```

- [ ] **Step 8: Create placeholder Application + Activity**

`VTimeoutApp.kt`:
```kotlin
package com.handongho.vtimeout

import android.app.Application

class VTimeoutApp : Application()
```

`MainActivity.kt`:
```kotlin
package com.handongho.vtimeout

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // TODO: Theme + MainScreen
        }
    }
}
```

- [ ] **Step 9: Verify project builds**

```bash
cd /Users/handongho/.openclaw/workspace/projects/v-timeout
./gradlew assembleDebug
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 10: Commit**

```bash
git add build.gradle.kts settings.gradle.kts gradle.properties gradle/ gradlew gradlew.bat app/
git commit -m "feat: scaffold v-timeout Android project with Compose + Room deps"
```

---

## Task 2: Data Layer (Room)

**Files:**
- Create: `app/src/main/java/com/handongho/vtimeout/data/Schedule.kt`
- Create: `app/src/main/java/com/handongho/vtimeout/data/ScheduleDao.kt`
- Create: `app/src/main/java/com/handongho/vtimeout/data/AppDatabase.kt`
- Test: `app/src/test/java/com/handongho/vtimeout/data/ScheduleTest.kt`

- [ ] **Step 1: Write TypeConverter tests**

```kotlin
// app/src/test/java/com/handongho/vtimeout/data/ScheduleTest.kt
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
}

class RemainingRateTest {
    @Test
    fun `remaining rate at midpoint is 50`() {
        val start = LocalDate.of(2026, 1, 1)
        val target = LocalDate.of(2026, 12, 31)
        val today = LocalDate.of(2026, 7, 1)
        val rate = calcRemainingRate(start, target, today)
        assertEquals(50, rate)
    }

    @Test
    fun `remaining rate on start date is 100`() {
        val start = LocalDate.of(2026, 3, 1)
        val target = LocalDate.of(2026, 3, 31)
        val rate = calcRemainingRate(start, target, start)
        assertEquals(100, rate)
    }

    @Test
    fun `remaining rate on target date is 0`() {
        val start = LocalDate.of(2026, 3, 1)
        val target = LocalDate.of(2026, 3, 31)
        val rate = calcRemainingRate(start, target, target)
        assertEquals(0, rate)
    }

    @Test
    fun `remaining rate clamps to 100 before start date`() {
        val start = LocalDate.of(2026, 4, 1)
        val target = LocalDate.of(2026, 5, 1)
        val today = LocalDate.of(2026, 3, 15)
        val rate = calcRemainingRate(start, target, today)
        assertEquals(100, rate)
    }

    @Test
    fun `remaining rate clamps to 0 after target date`() {
        val start = LocalDate.of(2026, 1, 1)
        val target = LocalDate.of(2026, 2, 1)
        val today = LocalDate.of(2026, 3, 1)
        val rate = calcRemainingRate(start, target, today)
        assertEquals(0, rate)
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

```bash
./gradlew :app:testDebugUnitTest --tests "com.handongho.vtimeout.data.*"
```

Expected: FAIL — `DateConverters` and `calcRemainingRate` not found.

- [ ] **Step 3: Implement Schedule entity, TypeConverters, and calcRemainingRate**

```kotlin
// app/src/main/java/com/handongho/vtimeout/data/Schedule.kt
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
    val startDate: LocalDate,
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

fun calcRemainingRate(startDate: LocalDate, targetDate: LocalDate, today: LocalDate): Int {
    val total = targetDate.toEpochDay() - startDate.toEpochDay()
    if (total <= 0) return 0
    val remaining = targetDate.toEpochDay() - today.toEpochDay()
    val rate = (remaining * 100 / total).toInt()
    return rate.coerceIn(0, 100)
}
```

- [ ] **Step 4: Run tests to verify they pass**

```bash
./gradlew :app:testDebugUnitTest --tests "com.handongho.vtimeout.data.*"
```

Expected: ALL PASS

- [ ] **Step 5: Create ScheduleDao**

```kotlin
// app/src/main/java/com/handongho/vtimeout/data/ScheduleDao.kt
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

    @Insert
    suspend fun insert(schedule: Schedule)

    @Update
    suspend fun update(schedule: Schedule)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM schedules WHERE targetDate < :today")
    suspend fun deleteExpired(today: Long)
}
```

- [ ] **Step 6: Create AppDatabase**

```kotlin
// app/src/main/java/com/handongho/vtimeout/data/AppDatabase.kt
package com.handongho.vtimeout.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [Schedule::class], version = 1)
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
                ).build().also { INSTANCE = it }
            }
    }
}
```

- [ ] **Step 7: Update VTimeoutApp with DB singleton**

```kotlin
// app/src/main/java/com/handongho/vtimeout/VTimeoutApp.kt
package com.handongho.vtimeout

import android.app.Application
import com.handongho.vtimeout.data.AppDatabase

class VTimeoutApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
}
```

- [ ] **Step 8: Verify build**

```bash
./gradlew assembleDebug
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 9: Commit**

```bash
git add app/src/
git commit -m "feat: add Room data layer with Schedule entity, DAO, and remaining rate calc"
```

---

## Task 3: ViewModel

**Files:**
- Create: `app/src/main/java/com/handongho/vtimeout/viewmodel/MainViewModel.kt`
- Create: `app/src/main/java/com/handongho/vtimeout/viewmodel/MainViewModelFactory.kt`
- Test: `app/src/test/java/com/handongho/vtimeout/viewmodel/MainViewModelTest.kt`

- [ ] **Step 1: Write sort logic tests**

```kotlin
// app/src/test/java/com/handongho/vtimeout/viewmodel/MainViewModelTest.kt
package com.handongho.vtimeout.viewmodel

import com.handongho.vtimeout.data.Schedule
import com.handongho.vtimeout.data.calcRemainingRate
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ScheduleSortTest {
    private val today = LocalDate.of(2026, 3, 24)

    private fun schedule(name: String, target: String, start: String = "2026-01-01") =
        Schedule(
            name = name,
            targetDate = LocalDate.parse(target),
            startDate = LocalDate.parse(start),
            createdAt = LocalDateTime.now()
        )

    @Test
    fun `schedules sorted by remaining rate ascending`() {
        val schedules = listOf(
            schedule("far", "2026-12-31"),
            schedule("close", "2026-04-01"),
            schedule("mid", "2026-06-15")
        )
        val sorted = schedules.sortedWith(
            compareBy<Schedule> { calcRemainingRate(it.startDate, it.targetDate, today) }
                .thenBy { it.targetDate }
                .thenBy { it.createdAt }
        )
        assertEquals("close", sorted[0].name)
        assertEquals("mid", sorted[1].name)
        assertEquals("far", sorted[2].name)
    }

    @Test
    fun `same remaining rate sorts by target date ascending`() {
        val start = LocalDate.of(2026, 3, 24)
        val schedules = listOf(
            schedule("b", "2026-04-24", "2026-03-24"),
            schedule("a", "2026-04-23", "2026-03-23")
        )
        // Both have ~same remaining rate, secondary sort by targetDate
        val sorted = schedules.sortedWith(
            compareBy<Schedule> { calcRemainingRate(it.startDate, it.targetDate, today) }
                .thenBy { it.targetDate }
                .thenBy { it.createdAt }
        )
        assertEquals("a", sorted[0].name)
        assertEquals("b", sorted[1].name)
    }
}
```

- [ ] **Step 2: Run tests to verify they pass** (uses existing `calcRemainingRate`)

```bash
./gradlew :app:testDebugUnitTest --tests "com.handongho.vtimeout.viewmodel.*"
```

Expected: PASS

- [ ] **Step 3: Create MainViewModel**

```kotlin
// app/src/main/java/com/handongho/vtimeout/viewmodel/MainViewModel.kt
package com.handongho.vtimeout.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.handongho.vtimeout.data.Schedule
import com.handongho.vtimeout.data.ScheduleDao
import com.handongho.vtimeout.data.calcRemainingRate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ScheduleUiItem(
    val schedule: Schedule,
    val remainingRate: Int,
    val daysLeft: Long
)

class MainViewModel(private val dao: ScheduleDao) : ViewModel() {

    private val _today = MutableStateFlow(LocalDate.now())

    val items: StateFlow<List<ScheduleUiItem>> = dao.getAll()
        .combine(_today) { schedules, today ->
            schedules.map { schedule ->
                ScheduleUiItem(
                    schedule = schedule,
                    remainingRate = calcRemainingRate(schedule.startDate, schedule.targetDate, today),
                    daysLeft = (schedule.targetDate.toEpochDay() - today.toEpochDay()).coerceAtLeast(0)
                )
            }.sortedWith(
                compareBy<ScheduleUiItem> { it.remainingRate }
                    .thenBy { it.schedule.targetDate }
                    .thenBy { it.schedule.createdAt }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun refreshToday() {
        _today.value = LocalDate.now()
    }

    fun cleanupExpired() {
        viewModelScope.launch {
            dao.deleteExpired(LocalDate.now().toEpochDay())
        }
    }

    fun addSchedule(name: String, targetDate: LocalDate, startDate: LocalDate) {
        viewModelScope.launch {
            dao.insert(Schedule(name = name, targetDate = targetDate, startDate = startDate))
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

- [ ] **Step 4: Create MainViewModelFactory**

```kotlin
// app/src/main/java/com/handongho/vtimeout/viewmodel/MainViewModelFactory.kt
package com.handongho.vtimeout.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.handongho.vtimeout.data.ScheduleDao

class MainViewModelFactory(private val dao: ScheduleDao) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(dao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
```

- [ ] **Step 5: Verify build**

```bash
./gradlew assembleDebug
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 6: Commit**

```bash
git add app/src/
git commit -m "feat: add MainViewModel with remaining rate calculation and sorting"
```

---

## Task 4: Theme (Colors, Typography, Material 3)

**Files:**
- Create: `app/src/main/java/com/handongho/vtimeout/ui/theme/Color.kt`
- Create: `app/src/main/java/com/handongho/vtimeout/ui/theme/Type.kt`
- Create: `app/src/main/java/com/handongho/vtimeout/ui/theme/Theme.kt`
- Add: font files to `app/src/main/res/font/`

Note: Font files (Pretendard subset Regular/Medium/Bold + JetBrains Mono Regular) must be downloaded and placed in `res/font/` before this task. Use `.ttf` format for compatibility.

- [ ] **Step 1: Download fonts**

```bash
# Pretendard — download subset from GitHub releases
cd /Users/handongho/.openclaw/workspace/projects/v-timeout
mkdir -p app/src/main/res/font

# Download Pretendard (Korean subset)
curl -L -o /tmp/Pretendard.zip "https://github.com/orioncactus/pretendard/releases/download/v1.3.9/Pretendard-1.3.9.zip"
unzip -o /tmp/Pretendard.zip -d /tmp/pretendard/
cp /tmp/pretendard/public/static/Pretendard-Regular.otf app/src/main/res/font/pretendard_regular.otf
cp /tmp/pretendard/public/static/Pretendard-Medium.otf app/src/main/res/font/pretendard_medium.otf
cp /tmp/pretendard/public/static/Pretendard-Bold.otf app/src/main/res/font/pretendard_bold.otf

# Download JetBrains Mono
curl -L -o /tmp/JetBrainsMono.zip "https://github.com/JetBrains/JetBrainsMono/releases/download/v2.304/JetBrainsMono-2.304.zip"
unzip -o /tmp/JetBrainsMono.zip -d /tmp/jetbrainsmono/
cp /tmp/jetbrainsmono/fonts/ttf/JetBrainsMono-Regular.ttf app/src/main/res/font/jetbrainsmono_regular.ttf
```

Note: If exact URLs don't work, find the latest release on GitHub and adjust. The key filenames in `res/font/` must be lowercase with underscores (Android resource naming rule).

- [ ] **Step 2: Create Color.kt**

```kotlin
// app/src/main/java/com/handongho/vtimeout/ui/theme/Color.kt
package com.handongho.vtimeout.ui.theme

import androidx.compose.ui.graphics.Color

// State colors for progress bar
val ComfortableStart = Color(0xFF4D7CFF)
val ComfortableEnd = Color(0xFF7BA4FF)
val CautionStart = Color(0xFFFFB84D)
val CautionEnd = Color(0xFFFFD93D)
val UrgentStart = Color(0xFFFF6B6B)
val UrgentEnd = Color(0xFFFF9B9B)

// Pixel character colors
val SkinColor = Color(0xFFFFD93D)
val HairColor = Color(0xFF8B5E3C)
val CheekColor = Color(0xFFFF9B9B)
val SweatColor = Color(0xFF6BE0FF)
val ShoeColorComfortable = Color(0xFF4D7CFF)
val ShoeColorCaution = Color(0xFFFFB84D)
val ShoeColorUrgent = Color(0xFFFF6B6B)
val DustColor = Color(0x66FFFFFF)
val PantsColor = Color(0xFF444444)

// Light theme
val LightPrimary = Color(0xFF4D7CFF)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightBackground = Color(0xFFF8F9FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceContainer = Color(0xFFF0F1F3)
val LightOnSurface = Color(0xFF1A1A1A)
val LightOnSurfaceVariant = Color(0xFF888888)

// Dark theme
val DarkPrimary = Color(0xFF7BA4FF)
val DarkOnPrimary = Color(0xFF1A1A1A)
val DarkBackground = Color(0xFF121212)
val DarkSurface = Color(0xFF1E1E1E)
val DarkSurfaceContainer = Color(0xFF222222)
val DarkOnSurface = Color(0xFFFFFFFF)
val DarkOnSurfaceVariant = Color(0xFF888888)
```

- [ ] **Step 3: Create Type.kt**

```kotlin
// app/src/main/java/com/handongho/vtimeout/ui/theme/Type.kt
package com.handongho.vtimeout.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.handongho.vtimeout.R

val Pretendard = FontFamily(
    Font(R.font.pretendard_regular, FontWeight.Normal),
    Font(R.font.pretendard_medium, FontWeight.Medium),
    Font(R.font.pretendard_bold, FontWeight.Bold)
)

val JetBrainsMono = FontFamily(
    Font(R.font.jetbrainsmono_regular, FontWeight.Normal)
)

val VTimeoutTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp
    )
)
```

- [ ] **Step 4: Create Theme.kt**

```kotlin
// app/src/main/java/com/handongho/vtimeout/ui/theme/Theme.kt
package com.handongho.vtimeout.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    background = LightBackground,
    surface = LightSurface,
    surfaceContainer = LightSurfaceContainer,
    onSurface = LightOnSurface,
    onSurfaceVariant = LightOnSurfaceVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    background = DarkBackground,
    surface = DarkSurface,
    surfaceContainer = DarkSurfaceContainer,
    onSurface = DarkOnSurface,
    onSurfaceVariant = DarkOnSurfaceVariant
)

@Composable
fun VTimeoutTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VTimeoutTypography,
        content = content
    )
}
```

- [ ] **Step 5: Verify build**

```bash
./gradlew assembleDebug
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 6: Commit**

```bash
git add app/src/
git commit -m "feat: add Material 3 theme with Pretendard/JetBrains Mono and state colors"
```

---

## Task 5: Pixel Character (Canvas Renderer)

**Files:**
- Create: `app/src/main/java/com/handongho/vtimeout/ui/PixelCharacter.kt`

- [ ] **Step 1: Create PixelCharacter.kt**

This is pure Canvas drawing. Three poses: comfortable, caution, urgent. Each drawn on a 16×20 logical pixel grid.

```kotlin
// app/src/main/java/com/handongho/vtimeout/ui/PixelCharacter.kt
package com.handongho.vtimeout.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.handongho.vtimeout.ui.theme.*

enum class CharacterState { COMFORTABLE, CAUTION, URGENT }

fun stateFromRate(rate: Int): CharacterState = when {
    rate >= 50 -> CharacterState.COMFORTABLE
    rate >= 20 -> CharacterState.CAUTION
    else -> CharacterState.URGENT
}

@Composable
fun PixelCharacter(
    state: CharacterState,
    modifier: Modifier = Modifier
) {
    val outfitColor = when (state) {
        CharacterState.COMFORTABLE -> ComfortableStart
        CharacterState.CAUTION -> CautionStart
        CharacterState.URGENT -> UrgentStart
    }
    val shoeColor = when (state) {
        CharacterState.COMFORTABLE -> ShoeColorComfortable
        CharacterState.CAUTION -> ShoeColorCaution
        CharacterState.URGENT -> ShoeColorUrgent
    }

    Canvas(modifier = modifier.size(28.dp, 36.dp)) {
        val px = size.width / 14f  // 14 columns used out of 16 grid
        val py = size.height / 16f // 16 rows used out of 20 grid

        fun rect(col: Int, row: Int, w: Int, h: Int, color: Color) {
            drawRect(color, Offset(col * px, row * py), Size(w * px, h * py))
        }

        // Hair
        rect(4, 0, 6, 1, HairColor)
        rect(3, 1, 8, 1, HairColor)

        // Head
        rect(4, 2, 6, 3, SkinColor)
        // Eyes
        rect(6, 3, 2, 1, Color(0xFF333333))
        // Cheeks
        rect(4, 3, 1, 1, CheekColor.copy(alpha = 0.6f))
        rect(9, 3, 1, 1, CheekColor.copy(alpha = 0.6f))
        // Mouth
        rect(5, 4, 4, 1, CheekColor)

        // Body
        rect(3, 5, 8, 4, outfitColor)
        // Collar detail
        rect(5, 5, 4, 1, outfitColor.copy(alpha = 0.7f))

        // Arms (running pose varies by state)
        when (state) {
            CharacterState.COMFORTABLE -> {
                rect(0, 6, 3, 2, SkinColor)
                rect(11, 5, 3, 2, SkinColor)
            }
            CharacterState.CAUTION -> {
                rect(0, 5, 3, 2, SkinColor)
                rect(11, 6, 3, 2, SkinColor)
            }
            CharacterState.URGENT -> {
                rect(0, 4, 3, 2, SkinColor)
                rect(11, 6, 3, 2, SkinColor)
            }
        }

        // Pants
        rect(3, 9, 3, 4, PantsColor)
        rect(8, 9, 3, 3, PantsColor)

        // Shoes (pose varies)
        when (state) {
            CharacterState.COMFORTABLE -> {
                rect(2, 13, 4, 2, shoeColor)
                rect(9, 12, 4, 2, shoeColor)
            }
            CharacterState.CAUTION -> {
                rect(1, 13, 5, 2, shoeColor)
                rect(9, 11, 4, 2, shoeColor)
            }
            CharacterState.URGENT -> {
                rect(0, 13, 5, 2, shoeColor)
                rect(10, 11, 4, 2, shoeColor)
            }
        }

        // Sweat drops (urgent only)
        if (state == CharacterState.URGENT) {
            rect(11, 1, 2, 1, SweatColor)
            rect(12, 2, 1, 2, SweatColor)
        }
    }
}

@Composable
fun DustParticles(
    state: CharacterState,
    modifier: Modifier = Modifier
) {
    val count = when (state) {
        CharacterState.COMFORTABLE -> 2
        CharacterState.CAUTION -> 3
        CharacterState.URGENT -> 3
    }
    Canvas(modifier = modifier.size(16.dp, 12.dp)) {
        val px = size.width / 8f
        val positions = listOf(0 to 3, 2 to 1, 4 to 4)
        positions.take(count).forEachIndexed { i, (x, y) ->
            val alpha = 0.3f - i * 0.08f
            drawRect(
                DustColor.copy(alpha = alpha),
                Offset(x * px, y * px),
                Size(2 * px, 2 * px)
            )
        }
    }
}
```

- [ ] **Step 2: Verify build**

```bash
./gradlew assembleDebug
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/handongho/vtimeout/ui/PixelCharacter.kt
git commit -m "feat: add pixel character Canvas renderer with 3 state variations"
```

---

## Task 6: Schedule Item (Card with Progress Bar)

**Files:**
- Create: `app/src/main/java/com/handongho/vtimeout/ui/ScheduleItem.kt`

- [ ] **Step 1: Create ScheduleItem.kt**

```kotlin
// app/src/main/java/com/handongho/vtimeout/ui/ScheduleItem.kt
package com.handongho.vtimeout.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.handongho.vtimeout.ui.theme.*
import com.handongho.vtimeout.viewmodel.ScheduleUiItem
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

@Composable
fun ScheduleItem(
    item: ScheduleUiItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = stateFromRate(item.remainingRate)
    val (startColor, endColor) = when (state) {
        CharacterState.COMFORTABLE -> ComfortableStart to ComfortableEnd
        CharacterState.CAUTION -> CautionStart to CautionEnd
        CharacterState.URGENT -> UrgentStart to UrgentEnd
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Name + percentage row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Baseline
            ) {
                Text(
                    text = item.schedule.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${item.remainingRate}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = startColor
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Progress bar with character
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp) // 40dp bar + 12dp overflow above
            ) {
                // Progress bar background
                val fraction = item.remainingRate / 100f
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .align(Alignment.BottomCenter)
                ) {
                    // Background track
                    drawRoundRect(
                        color = Color(0xFF333333),
                        cornerRadius = CornerRadius(12.dp.toPx()),
                        size = size
                    )
                    // Filled portion
                    if (fraction > 0f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(startColor, endColor),
                                endX = size.width * fraction
                            ),
                            cornerRadius = CornerRadius(12.dp.toPx()),
                            size = Size(size.width * fraction, size.height)
                        )
                    }
                }

                // Dust particles (behind character)
                val characterX = (fraction * 1f).coerceIn(0.05f, 0.95f)
                DustParticles(
                    state = state,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(
                            x = (characterX * 300).dp - 44.dp, // approximate offset
                            y = (-8).dp
                        )
                )

                // Pixel character at bar edge
                PixelCharacter(
                    state = state,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(
                            x = (characterX * 300).dp - 14.dp, // center on bar edge
                            y = 0.dp
                        )
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Date + days remaining row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.schedule.targetDate.format(dateFormatter),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (item.daysLeft > 0) "${item.daysLeft}일 남음" else "오늘까지!",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (item.daysLeft <= 7) FontWeight.Bold else FontWeight.Normal,
                    color = if (item.daysLeft <= 7) UrgentStart else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
```

- [ ] **Step 2: Verify build**

```bash
./gradlew assembleDebug
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/handongho/vtimeout/ui/ScheduleItem.kt
git commit -m "feat: add ScheduleItem card with progress bar and pixel character overlay"
```

---

## Task 7: Add/Edit Bottom Sheet

**Files:**
- Create: `app/src/main/java/com/handongho/vtimeout/ui/AddScheduleSheet.kt`

- [ ] **Step 1: Create AddScheduleSheet.kt**

```kotlin
// app/src/main/java/com/handongho/vtimeout/ui/AddScheduleSheet.kt
package com.handongho.vtimeout.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.handongho.vtimeout.data.Schedule
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScheduleSheet(
    editSchedule: Schedule? = null,
    onSave: (name: String, targetDate: LocalDate, startDate: LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(editSchedule?.name ?: "") }
    var targetDate by remember { mutableStateOf(editSchedule?.targetDate) }
    var startDate by remember { mutableStateOf(editSchedule?.startDate ?: LocalDate.now()) }
    var showTargetPicker by remember { mutableStateOf(false) }
    var showStartPicker by remember { mutableStateOf(false) }

    val isValid = name.isNotBlank() && targetDate != null && (targetDate?.isAfter(startDate) == true)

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
                text = if (editSchedule != null) "일정 수정" else "새 일정",
                style = MaterialTheme.typography.headlineMedium
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Name input
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 50) name = it },
                label = { Text("이름") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Target date
            OutlinedButton(
                onClick = { showTargetPicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = targetDate?.toString() ?: "목표일 선택",
                    color = if (targetDate != null)
                        MaterialTheme.colorScheme.onSurface
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Start date
            OutlinedButton(
                onClick = { showStartPicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "시작일: $startDate",
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Save button
            Button(
                onClick = {
                    targetDate?.let { target ->
                        onSave(name.trim(), target, startDate)
                    }
                },
                enabled = isValid,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("저장")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Target date picker dialog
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

    // Start date picker dialog
    if (showStartPicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = startDate.atStartOfDay(ZoneId.systemDefault())
                .toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        startDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                    }
                    showStartPicker = false
                }) { Text("확인") }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker = false }) { Text("취소") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
```

- [ ] **Step 2: Verify build**

```bash
./gradlew assembleDebug
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/handongho/vtimeout/ui/AddScheduleSheet.kt
git commit -m "feat: add AddScheduleSheet bottom sheet with date pickers"
```

---

## Task 8: Main Screen (List + FAB + Empty State + Swipe)

**Files:**
- Create: `app/src/main/java/com/handongho/vtimeout/ui/MainScreen.kt`
- Modify: `app/src/main/java/com/handongho/vtimeout/MainActivity.kt`

- [ ] **Step 1: Create MainScreen.kt**

```kotlin
// app/src/main/java/com/handongho/vtimeout/ui/MainScreen.kt
package com.handongho.vtimeout.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.handongho.vtimeout.data.Schedule
import com.handongho.vtimeout.viewmodel.MainViewModel
import com.handongho.vtimeout.viewmodel.ScheduleUiItem
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val items by viewModel.items.collectAsState()
    var showAddSheet by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<Schedule?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Refresh today + cleanup on every resume
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshToday()
        viewModel.cleanupExpired()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("v-timeout") }
            )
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
            // Empty state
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
                        text = "일정을 추가해보세요!",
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

    // Add bottom sheet
    if (showAddSheet) {
        AddScheduleSheet(
            onSave = { name, targetDate, startDate ->
                viewModel.addSchedule(name, targetDate, startDate)
                showAddSheet = false
            },
            onDismiss = { showAddSheet = false }
        )
    }

    // Edit bottom sheet
    editingSchedule?.let { schedule ->
        AddScheduleSheet(
            editSchedule = schedule,
            onSave = { name, targetDate, startDate ->
                viewModel.updateSchedule(
                    schedule.copy(name = name, targetDate = targetDate, startDate = startDate)
                )
                editingSchedule = null
            },
            onDismiss = { editingSchedule = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDismissItem(
    item: ScheduleUiItem,
    onDelete: (ScheduleUiItem) -> Unit,
    onClick: () -> Unit,
    snackbarHostState: SnackbarHostState,
    onUndo: (Schedule) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                val deleted = item.schedule
                onDelete(item)
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = "일정이 삭제되었습니다",
                        actionLabel = "실행 취소",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onUndo(deleted)
                    }
                }
                true
            } else false
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val color by animateColorAsState(
                if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart)
                    Color(0xFFFF6B6B) else Color.Transparent,
                label = "swipe-bg"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "삭제",
                    tint = Color.White
                )
            }
        },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true
    ) {
        ScheduleItem(item = item, onClick = onClick)
    }
}
```

- [ ] **Step 2: Wire up MainActivity**

```kotlin
// app/src/main/java/com/handongho/vtimeout/MainActivity.kt
package com.handongho.vtimeout

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.handongho.vtimeout.ui.MainScreen
import com.handongho.vtimeout.ui.theme.VTimeoutTheme
import com.handongho.vtimeout.viewmodel.MainViewModel
import com.handongho.vtimeout.viewmodel.MainViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as VTimeoutApp
        val factory = MainViewModelFactory(app.database.scheduleDao())

        setContent {
            VTimeoutTheme {
                val viewModel: MainViewModel = viewModel(factory = factory)
                MainScreen(viewModel = viewModel)
            }
        }
    }
}
```

- [ ] **Step 3: Verify build**

```bash
./gradlew assembleDebug
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/handongho/vtimeout/
git commit -m "feat: add MainScreen with list, FAB, empty state, swipe-to-delete"
```

---

## Task 9: Final Integration + Polish

**Files:**
- Rewrite: `app/src/main/java/com/handongho/vtimeout/ui/ScheduleItem.kt` (fix character positioning to use BoxWithConstraints)

- [ ] **Step 1: Rewrite ScheduleItem.kt with BoxWithConstraints**

Replace the entire `ScheduleItem.kt` file with:

```kotlin
// app/src/main/java/com/handongho/vtimeout/ui/ScheduleItem.kt
package com.handongho.vtimeout.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.handongho.vtimeout.ui.theme.*
import com.handongho.vtimeout.viewmodel.ScheduleUiItem
import java.time.format.DateTimeFormatter

private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

@Composable
fun ScheduleItem(
    item: ScheduleUiItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = stateFromRate(item.remainingRate)
    val (startColor, endColor) = when (state) {
        CharacterState.COMFORTABLE -> ComfortableStart to ComfortableEnd
        CharacterState.CAUTION -> CautionStart to CautionEnd
        CharacterState.URGENT -> UrgentStart to UrgentEnd
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Name + percentage row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Baseline
            ) {
                Text(
                    text = item.schedule.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${item.remainingRate}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = startColor
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Progress bar with character — uses BoxWithConstraints for accurate width
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp) // 40dp bar + 12dp overflow above
            ) {
                val barWidth = maxWidth
                val fraction = item.remainingRate / 100f
                val characterX = barWidth * fraction.coerceIn(0.05f, 0.95f)

                // Progress bar
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .align(Alignment.BottomCenter)
                ) {
                    // Background track
                    drawRoundRect(
                        color = Color(0xFF333333),
                        cornerRadius = CornerRadius(12.dp.toPx()),
                        size = size
                    )
                    // Filled portion
                    if (fraction > 0f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(startColor, endColor),
                                endX = size.width * fraction
                            ),
                            cornerRadius = CornerRadius(12.dp.toPx()),
                            size = Size(size.width * fraction, size.height)
                        )
                    }
                }

                // Dust particles (behind character)
                DustParticles(
                    state = state,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = characterX - 44.dp, y = (-8).dp)
                )

                // Pixel character at bar edge
                PixelCharacter(
                    state = state,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = characterX - 14.dp, y = 0.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Date + days remaining row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.schedule.targetDate.format(dateFormatter),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (item.daysLeft > 0) "${item.daysLeft}일 남음" else "오늘까지!",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (item.daysLeft <= 7) FontWeight.Bold else FontWeight.Normal,
                    color = if (item.daysLeft <= 7) UrgentStart else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
```

- [ ] **Step 2: Full build + verify**

```bash
./gradlew assembleDebug
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add app/src/
git commit -m "fix: use BoxWithConstraints for accurate character positioning"
```

- [ ] **Step 4: Build APK for testing**

```bash
./gradlew assembleDebug
ls -la app/build/outputs/apk/debug/app-debug.apk
```

Expected: APK file exists, ready for device install.

- [ ] **Step 5: Final commit**

```bash
git add -A
git commit -m "chore: v-timeout v1.0.0 ready"
```
