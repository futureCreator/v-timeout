# v-timeout: 기념일 탭, 반복, 음력 지원

## 개요

v-timeout D-day 카운트다운 앱에 기념일 기능을 추가한다.
일반 일정과 기념일을 탭으로 분리하고, 기념일은 반복(100일/매달/매년)과 음력을 지원한다.

## 요구사항

### 1. 탭 분리
- Material 3 `TabRow`로 상단에 "일반" / "기념일" 두 탭 배치
- 각 탭은 동일한 리스트 UI 사용, `type` 필드로 필터링
- FAB 클릭 시 현재 활성 탭의 타입으로 항목 추가

### 2. 기념일 반복 모드
세 가지 반복 모드 지원:

- **100일 단위**: `originDate`로부터 100일, 200일, 300일... 간격으로 반복. `originDate` 자체(0일)는 첫 번째 이벤트이며, 100일이 첫 번째 반복 마일스톤이다.
- **매달**: `originDate`의 원래 일자를 기준으로 매달 반복. 항상 `originDate`로부터 N개월을 더하여 계산 (체이닝 아님). 31일처럼 해당 월에 없는 날짜는 말일로 처리.
- **매년**: `originDate`와 같은 월/일을 매년 반복

### 3. 자동 갱신 및 회차 표시
- D-day가 지나면 `targetDate`를 다음 회차 날짜로 자동 갱신
- 갱신 순서: **먼저 기념일 auto-advance → 그 다음 일반 일정 만료 삭제** (경쟁 조건 방지)
- 현재 회차를 표시:
  - 100일 단위: "200일째", "300일째"
  - 매달: "5개월째"
  - 매년: "3주년"
- 기존 일반 일정의 만료 자동 삭제 로직은 `type == GENERAL`인 항목에만 적용

### 4. 음력 지원
- 기념일 추가 시 음력 토글 스위치 제공
- 음력 날짜 입력 → 양력으로 변환하여 `targetDate`에 저장
- 원본 음력 날짜는 `originDate` + `isLunar` 플래그로 보존
- 매년 반복 시 해당 연도의 음력→양력 재변환 수행
- 리스트에 음력/양력 날짜 함께 표시 (예: "음력 1.1 → 양력 2026.2.17")
- 음력 변환 라이브러리: `KoreanLunarCalendar` (한국천문연구원 기반)
- `lunarMonth`는 1~12 범위 (윤달은 v1에서 미지원)

## 데이터 모델

### Schedule 엔티티 변경

기존 필드:
- `id: Long` (PK, auto-generate)
- `name: String`
- `targetDate: LocalDate`
- `createdAt: LocalDateTime`

신규 필드:
- `type: ScheduleType` — `GENERAL` / `ANNIVERSARY` (기본값: `GENERAL`)
- `repeatMode: RepeatMode` — `NONE` / `EVERY_100_DAYS` / `MONTHLY` / `YEARLY` (기본값: `NONE`)
- `isLunar: Boolean` — 음력 여부 (기본값: `false`)
- `originDate: LocalDate?` — 기념일 시작일 (양력 기준 저장, 회차 계산용)
- `lunarMonth: Int?` — 원본 음력 월 (음력 재변환용, 1~12)
- `lunarDay: Int?` — 원본 음력 일 (음력 재변환용)

### Enum 정의 및 TypeConverter

```kotlin
enum class ScheduleType { GENERAL, ANNIVERSARY }
enum class RepeatMode { NONE, EVERY_100_DAYS, MONTHLY, YEARLY }
```

Room TypeConverter 추가 (DateConverters 클래스에):
```kotlin
@TypeConverter
fun fromScheduleType(type: ScheduleType): String = type.name

@TypeConverter
fun toScheduleType(value: String): ScheduleType = ScheduleType.valueOf(value)

@TypeConverter
fun fromRepeatMode(mode: RepeatMode): String = mode.name

@TypeConverter
fun toRepeatMode(value: String): RepeatMode = RepeatMode.valueOf(value)
```

### ScheduleUiItem 확장

```kotlin
data class ScheduleUiItem(
    val schedule: Schedule,
    val daysLeft: Long,
    val milestone: String? = null  // "200일째", "3주년", "5개월째" 등
)
```

기존 테스트에서 `ScheduleUiItem` 생성부도 `milestone` 파라미터 추가 필요 (기본값 `null`이므로 기존 코드는 호환됨).

## DB 마이그레이션

Room DB 버전 2 → 3. 기존 `fallbackToDestructiveMigration()`을 제거하고 명시적 마이그레이션 사용:

```kotlin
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
```

AppDatabase 변경:
- `version = 3`
- `.fallbackToDestructiveMigration()` 제거
- `.addMigrations(MIGRATION_2_3)` 추가

기존 데이터는 모두 `GENERAL` 타입, `NONE` 반복으로 자동 분류된다.

## DAO 변경

```kotlin
@Query("SELECT * FROM schedules WHERE type = :type ORDER BY targetDate ASC")
fun getByType(type: String): Flow<List<Schedule>>

// 기존 deleteExpired를 GENERAL 타입으로 제한
@Query("DELETE FROM schedules WHERE targetDate < :today AND type = 'GENERAL'")
fun deleteExpired(today: Long)

// 기념일 auto-advance 대상 조회
@Query("SELECT * FROM schedules WHERE type = 'ANNIVERSARY' AND repeatMode != 'NONE' AND targetDate < :today")
fun getExpiredAnniversaries(today: Long): List<Schedule>
```

기존 `getAll()` 쿼리는 auto-advance 일괄 처리 등에서 사용할 수 있으므로 유지한다.

## ViewModel 변경

### 탭 상태 관리
```kotlin
private val _selectedTab = MutableStateFlow(ScheduleType.GENERAL)
val selectedTab: StateFlow<ScheduleType> = _selectedTab
```

단일 Flow에서 `selectedTab`으로 필터링하여 `items: StateFlow<List<ScheduleUiItem>>` 생성.

### 함수 시그니처 변경

```kotlin
fun addSchedule(
    name: String,
    targetDate: LocalDate,
    type: ScheduleType = ScheduleType.GENERAL,
    repeatMode: RepeatMode = RepeatMode.NONE,
    isLunar: Boolean = false,
    originDate: LocalDate? = null,
    lunarMonth: Int? = null,
    lunarDay: Int? = null
)
```

### auto-advance 실행 순서

`ON_RESUME`에서:
1. `advanceExpiredAnniversaries()` — 기념일 먼저 갱신
2. `cleanupExpired()` — 일반 일정 삭제 (GENERAL만)
3. `refreshToday()`

## UI 변경

### MainScreen
- 상단에 `TabRow` 추가 (일반 / 기념일)
- 탭 전환 시 ViewModel의 `_selectedTab` 변경
- PixelCharacter 빈 상태는 탭별로 다른 메시지 표시

### ScheduleItem
- 기념일 항목: 회차 텍스트 표시 ("200일째" 등)
- 음력 항목: 음력/양력 날짜 병기
- 기존 D-day 텍스트 및 색상 로직은 동일하게 유지

### AddScheduleSheet
- `onSave` 콜백 시그니처 확장:
```kotlin
onSave: (
    name: String,
    targetDate: LocalDate,
    repeatMode: RepeatMode,
    isLunar: Boolean,
    originDate: LocalDate?,
    lunarMonth: Int?,
    lunarDay: Int?
) -> Unit
```
- 기념일 탭에서 열면:
  - 반복 모드 선택 (100일/매달/매년) — Material 3 SegmentedButton 또는 RadioButton
  - 음력 토글 스위치
  - 음력 ON 시: 월/일 직접 입력 UI (NumberPicker 스타일, 양력 DatePicker 대체)
- 일반 탭에서 열면: 기존 UI 유지 (변경 없음)
- 편집 모드: 기존 항목의 `repeatMode`, `isLunar`, `lunarMonth`, `lunarDay`, `originDate` 값을 프리필

## 반복 갱신 로직 (ViewModel)

```kotlin
fun advanceToNextOccurrence(schedule: Schedule): LocalDate {
    val today = LocalDate.now()
    val origin = schedule.originDate ?: return schedule.targetDate

    return when (schedule.repeatMode) {
        EVERY_100_DAYS -> {
            var next = origin
            while (next <= today) next = next.plusDays(100)
            next
        }
        MONTHLY -> {
            // origin 기준으로 N개월 더하기 (체이닝이 아닌 origin+N 방식으로 날짜 드리프트 방지)
            var monthsToAdd = 0L
            var next = origin
            while (next <= today) {
                monthsToAdd++
                next = origin.plusMonths(monthsToAdd)
            }
            next
        }
        YEARLY -> {
            if (schedule.isLunar && schedule.lunarMonth != null && schedule.lunarDay != null) {
                // 음력: 해당 연도의 음력→양력 변환
                var year = origin.year
                var next: LocalDate
                do {
                    year++
                    next = lunarToSolar(year, schedule.lunarMonth, schedule.lunarDay)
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
        NONE -> schedule.targetDate
    }
}
```

## 회차 계산 로직

```kotlin
fun calculateMilestone(schedule: Schedule): String? {
    val origin = schedule.originDate ?: return null

    return when (schedule.repeatMode) {
        EVERY_100_DAYS -> {
            val days = ChronoUnit.DAYS.between(origin, schedule.targetDate)
            "${days}일째"
        }
        MONTHLY -> {
            val months = ChronoUnit.MONTHS.between(origin, schedule.targetDate)
            "${months}개월째"
        }
        YEARLY -> {
            val years = ChronoUnit.YEARS.between(origin, schedule.targetDate)
            "${years}주년"
        }
        NONE -> null
    }
}
```

## 음력 변환

`KoreanLunarCalendar` 라이브러리 사용:
- Gradle 의존성: `implementation("com.github.usingsky:KoreanLunarCalendar:0.3.1")`
- `lunarToSolar(year, month, day)`: 음력→양력 변환
- `solarToLunar(year, month, day)`: 양력→음력 변환 (표시용)

음력 날짜 입력 UI:
- 음력 토글 ON 시 양력 DatePicker를 숨기고 월/일 직접 입력 UI 표시
- 월: 1~12 (윤달 v1 미지원)
- 일: 해당 월의 유효 범위 (29 또는 30일, 라이브러리로 검증)

## 테스트 계획

- `DateConverters` 기존 테스트 유지 + 새 enum TypeConverter 테스트
- 반복 갱신 로직 단위 테스트 (100일/매달/매년 각각, 월말 edge case 포함)
- 회차 계산 로직 단위 테스트
- 음력→양력 변환 정확성 테스트
- DB 마이그레이션 테스트 (기존 데이터 보존 확인)
- 탭 필터링 정상 동작 테스트
- auto-advance → cleanup 실행 순서 테스트
- 기존 `MainViewModelTest`의 `ScheduleUiItem` 생성부 호환성 확인

## 범위 외

- 기념일 이력 조회 (향후 확장)
- 알림/푸시 (향후 확장)
- 위젯 (향후 확장)
- 윤달 기념일 처리 (1차에서는 윤달 미지원, 향후 추가)
