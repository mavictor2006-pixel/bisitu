package edu.bistu.cs4029.ibistu.toolbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ToolboxModelsTest {

    @Test
    fun studySessions_statsAndJsonRoundTrip() {
        val today = LocalDate.of(2026, 12, 21)
        val sessions = listOf(
            StudySession("1", "高数", "极限习题", 60, today.toString(), "10:00"),
            StudySession("2", "C语言", "指针练习", 90, today.minusDays(1).toString(), "15:00"),
            StudySession("3", "高数", "积分回顾", 45, today.minusDays(2).toString(), "19:00")
        )
        val stats = computeStudyStats(sessions, today)
        assertEquals(60, stats.todayMinutes)
        assertEquals(195, stats.totalMinutes)
        assertEquals(3, stats.streakDays)
        assertEquals(2, stats.levelIndex)
        assertEquals("认真兔", stats.levelName)
        assertEquals("高数", stats.bySubjectMinutes.first().first)
        assertEquals(105, stats.bySubjectMinutes.first().second)

        val decoded = decodeStudySessions(encodeStudySessions(sessions))
        assertEquals(sessions, decoded)
    }

    @Test
    fun habits_toggleStreakAndJsonRoundTrip() {
        val today = LocalDate.of(2026, 12, 21)
        var habit = HabitItem("h1", "背单词")
        habit = toggleHabitOnDate(habit, today.minusDays(1).toString())
        habit = toggleHabitOnDate(habit, today.toString())
        assertEquals(2, habitStreak(habit, today))
        habit = toggleHabitOnDate(habit, today.toString())
        assertEquals(1, habitStreak(habit, today))

        val decoded = decodeHabits(encodeHabits(listOf(habit)))
        assertEquals(listOf(habit), decoded)
        assertTrue(decodeHabits("").isNotEmpty())
    }

    @Test
    fun ledger_monthlyStatsAndJsonRoundTrip() {
        val today = LocalDate.of(2026, 12, 21)
        val entries = listOf(
            LedgerEntry("1", 18.5, true, "餐饮", "一食堂", today.toString()),
            LedgerEntry("2", 12.0, true, "饮品零食", "瑞幸", today.minusDays(1).toString()),
            LedgerEntry("3", 1500.0, false, "生活费", "", "2026-12-01"),
            LedgerEntry("4", 99.0, true, "其他", "上月", "2026-11-28")
        )
        val stats = computeMonthlyLedgerStats(entries, today)
        assertEquals(30.5, stats.monthExpense, 0.001)
        assertEquals(1500.0, stats.monthIncome, 0.001)
        assertEquals(18.5, stats.todayExpense, 0.001)
        assertEquals("餐饮", stats.byCategory.first().first)

        val decoded = decodeLedgerEntries(encodeLedgerEntries(entries))
        assertEquals(entries, decoded)
    }

    @Test
    fun customLists_encodeDecodeDeduplicateAndValidateBounds() {
        val rawSubjects = encodeStringList(listOf("高数", " C语言 ", "c语言", "", "离散数学"))
        assertEquals(listOf("高数", "C语言", "离散数学"), decodeStringList(rawSubjects, STUDY_SUBJECT_OPTIONS))
        assertEquals(STUDY_SUBJECT_OPTIONS, decodeStringList("[]", STUDY_SUBJECT_OPTIONS))

        val rawPresets = encodeIntList(listOf(60, 0, 25, 25, 400, 10, 120))
        assertEquals(listOf(10, 25, 60, 120), decodeIntList(rawPresets, DEFAULT_STUDY_PRESETS))
        assertEquals(DEFAULT_STUDY_PRESETS, decodeIntList("", DEFAULT_STUDY_PRESETS))
    }
}
