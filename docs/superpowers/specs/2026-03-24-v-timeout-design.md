# v-timeout Design Spec

## Overview

Android app that shows remaining time until target dates as a percentage (remaining rate). Multiple schedules displayed as a sorted list with pixel character animations running along progress bars.

## Core Concept

- **Remaining rate**: `(targetDate - today) / (targetDate - startDate) × 100`
- Decreases toward 0% as time passes
- Clamped to `0..100` range (future start date → 100%, past target date → 0%)
- Auto-archive when target date has passed

## Validation Rules

- `targetDate` must be after `startDate` (enforced in UI — save button disabled until valid)
- `targetDate == today` → shows 0%, still visible in list (archived next day)
- `today < startDate` → shows 100% (hasn't started yet)

## Screens

### 1. Main Screen (Schedule List)

**Top App Bar**
- Title: "v-timeout"
- No menu or settings in v1

**List**
- Vertical list of schedule items
- Sorted by **lowest remaining rate first** (most urgent on top)
- Secondary sort: `targetDate` ascending, then `createdAt` ascending
- Each item is a card containing:
  - Schedule name (left, single line, ellipsis if overflow, max 50 chars) + remaining percentage (right)
  - Linear progress bar (40dp height) with pixel character overlaid at the bar's edge
  - Target date (left) + days remaining (right)
- FAB (Floating Action Button) to add new schedule
- Empty state: centered pixel character waving, text "일정을 추가해보세요!"

**Item Interactions**
- Tap → open Edit bottom sheet (same as Add, pre-filled)
- Swipe left → delete with undo Snackbar ("일정이 삭제되었습니다" + "실행 취소")

### 2. Add/Edit Schedule (Bottom Sheet)

- Name text field (required, max 50 chars)
- Target date picker (required, must be after start date)
- Start date picker (optional, defaults to today)
- Save button (disabled until name + valid target date entered)
- In edit mode: pre-fill existing values

## Pixel Character Design

- Character rendered via Compose Canvas API on a **16×20 logical pixel grid**
- Displayed at the progress bar's edge, vertically centered on bar, upper body extends above bar boundary
- Progress bar height: **40dp** (character overflows ~12dp above)

### State Variations

- **Comfortable (≥50%)**: Blue outfit (`#4D7CFF`), calm running pose, dust particles behind
- **Caution (20–49%)**: Orange outfit (`#FFB84D`), faster running pose, more dust
- **Urgent (<20%)**: Red outfit (`#FF6B6B`), frantic running, sweat drops + dust

### Detail Elements

- Hair (brown `#8B5E3C`), blushing cheeks (pink `#FF9B9B`), colored shoes
- Dust particles: 2–3 small semi-transparent white squares trailing behind
- Sweat drops (urgent only): cyan `#6BE0FF` drops near head
- Static pose per state (no frame animation in v1)

## Data Model

```kotlin
@Entity(tableName = "schedules")
data class Schedule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,           // max 50 chars
    val targetDate: LocalDate,
    val startDate: LocalDate,   // defaults to creation date
    val createdAt: LocalDateTime = LocalDateTime.now()
)
```

Room `TypeConverter` required for `LocalDate` ↔ `Long` (epoch day) and `LocalDateTime` ↔ `Long` (epoch second).

## Architecture

- **UI Layer**: Jetpack Compose + Material 3
- **Data Layer**: Room (SQLite)
- **Pattern**: Single-Activity, MVVM with ViewModel + StateFlow
- **DI**: Manual — `AppDatabase` singleton via `Application` class, passed to ViewModel via `ViewModelProvider.Factory`
- **Package**: `com.handongho.vtimeout`

### Key Components

```
app/src/main/java/com/handongho/vtimeout/
├── VTimeoutApp.kt              # Application class (DB singleton)
├── MainActivity.kt
├── data/
│   ├── Schedule.kt             # Entity + TypeConverters
│   ├── ScheduleDao.kt          # Room DAO
│   └── AppDatabase.kt          # Room Database
├── ui/
│   ├── theme/
│   │   ├── Theme.kt            # Material 3, light/dark system theme
│   │   ├── Color.kt            # Fixed state colors (not dynamic)
│   │   └── Type.kt             # Pretendard + JetBrains Mono
│   ├── MainScreen.kt           # Schedule list + FAB
│   ├── AddScheduleSheet.kt     # Bottom sheet for add/edit
│   ├── ScheduleItem.kt         # Single list item with progress bar
│   └── PixelCharacter.kt       # Canvas-drawn pixel character
└── viewmodel/
    ├── MainViewModel.kt        # State management, CRUD
    └── MainViewModelFactory.kt # Factory for DI
```

## Design System

- **Theme**: Material 3, light/dark follows system setting. No dynamic color — fixed palette.
- **Fonts**: Pretendard (body — subset Regular/Medium/Bold, ~2MB), JetBrains Mono (percentages, dates)
- **Cards**: 12dp corner radius, surface container color
- **Progress bar**: 40dp height, 12dp corner radius
- **Touch targets**: 48dp minimum per Material Design guidelines
- **Layout**: Edge-to-edge with proper WindowInsets handling

## Remaining Rate Color Mapping

- **≥50%**: `#4D7CFF` → `#7BA4FF` gradient (blue, comfortable)
- **20–49%**: `#FFB84D` → `#FFD93D` gradient (orange, caution)
- **<20%**: `#FF6B6B` → `#FF9B9B` gradient (red, urgent)

These are fixed semantic colors, independent of Material dynamic color.

## Auto-Archive Behavior

- Check on **every screen resume** (`LaunchedEffect` with `Lifecycle.Event.ON_RESUME`)
- If `targetDate < today`, delete from DB silently
- No notification, no archive storage in v1

## Target SDK

- minSdk: 26 (Android 8.0)
- targetSdk: 35 (Android 15)
- Kotlin 2.1+, Compose BOM latest stable

## Out of Scope (v1)

- Home screen widget
- Notifications / reminders
- Data backup / export
- Categories or color customization
- Frame animation for pixel character
