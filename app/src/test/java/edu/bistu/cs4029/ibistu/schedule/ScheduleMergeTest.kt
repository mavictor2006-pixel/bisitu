package edu.bistu.cs4029.ibistu.schedule

import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleMergeTest {

    private fun course(
        name: String,
        week: String,
        classroom: String = "WLA-101",
        teacher: String = "王老师",
        dayOfWeek: Int = 1,
        beginSection: Int = 1,
        endSection: Int = 2,
        code: String = "C001",
        credit: String = "2.0",
        campus: String = "沙河校区",
        beginTime: String = "08:00",
        endTime: String = "09:35"
    ) = Course(
        name = name,
        code = code,
        credit = credit,
        teacher = teacher,
        classroom = classroom,
        campus = campus,
        week = week,
        dayOfWeek = dayOfWeek,
        beginSection = beginSection,
        endSection = endSection,
        beginTime = beginTime,
        endTime = endTime
    )

    @Test
    fun weeklyOverridesSemesterForRoomChangeCancelAndMakeup() {
        val semester = listOf(
            course(name = "高等数学", week = "1-4", classroom = "WLA-108")
        )
        val weekly = mapOf(
            1 to listOf(course(name = "高等数学", week = "1", classroom = "WLA-108")),
            // Week 2 moved to another classroom
            2 to listOf(course(name = "高等数学", week = "1", classroom = "XXB-202")),
            3 to listOf(course(name = "高等数学", week = "1", classroom = "WLA-108")),
            // Week 4 cancelled
            4 to emptyList(),
            // Week 5 makeup class
            5 to listOf(course(name = "高等数学", week = "1", classroom = "WLA-108"))
        )

        val merged = mergeWeeklyAndSemesterCourses(semester, weekly)

        assertEquals(2, merged.size)
        val mainRoom = merged.first { it.classroom == "WLA-108" }
        val movedRoom = merged.first { it.classroom == "XXB-202" }
        assertEquals("1,3,5", mainRoom.week)
        assertEquals("2", movedRoom.week)
    }

    @Test
    fun failedWeeksFallBackToSemesterSchedule() {
        val semester = listOf(
            course(name = "线性代数", week = "1-4", classroom = "WLA-213")
        )
        val weekly = mapOf(
            1 to listOf(course(name = "线性代数", week = "1", classroom = "WLA-213")),
            3 to listOf(course(name = "线性代数", week = "1", classroom = "WLA-213")),
            4 to listOf(course(name = "线性代数", week = "1", classroom = "WLA-213"))
        )

        val merged = mergeWeeklyAndSemesterCourses(
            semesterCourses = semester,
            weeklyByWeek = weekly,
            failedWeeks = setOf(2)
        )

        assertEquals(1, merged.size)
        assertEquals("1-4", merged.first().week)
        assertEquals("WLA-213", merged.first().classroom)
    }

    @Test
    fun splitsDifferentClassroomsAndCompactsIdenticalWeeks() {
        val semester = listOf(
            course(
                name = "军事理论",
                week = "1-2",
                classroom = "WLA-211; XXC-105",
                teacher = "史丽茹; 2周, 史丽茹",
                dayOfWeek = 2,
                beginSection = 6,
                endSection = 7
            )
        )
        val weekly = mapOf(
            1 to listOf(
                course(
                    name = "军事理论",
                    week = "1",
                    classroom = "WLA-211",
                    teacher = "史丽茹",
                    dayOfWeek = 2,
                    beginSection = 6,
                    endSection = 7
                )
            ),
            2 to listOf(
                course(
                    name = "军事理论",
                    week = "1",
                    classroom = "XXC-105",
                    teacher = "史丽茹",
                    dayOfWeek = 2,
                    beginSection = 6,
                    endSection = 7
                )
            ),
            3 to listOf(
                course(
                    name = "军事理论",
                    week = "1",
                    classroom = "XXC-105",
                    teacher = "史丽茹",
                    dayOfWeek = 2,
                    beginSection = 6,
                    endSection = 7
                )
            ),
            5 to listOf(
                course(
                    name = "军事理论",
                    week = "1",
                    classroom = "XXC-105",
                    teacher = "史丽茹",
                    dayOfWeek = 2,
                    beginSection = 6,
                    endSection = 7
                )
            )
        )

        val merged = mergeWeeklyAndSemesterCourses(semester, weekly)

        assertEquals(2, merged.size)
        val first = merged.first { it.classroom == "WLA-211" }
        val second = merged.first { it.classroom == "XXC-105" }
        assertEquals("1", first.week)
        assertEquals("2-3,5", second.week)
        assertEquals("史丽茹", first.teacher)
        assertEquals("史丽茹", second.teacher)
    }

    @Test
    fun emptyWeeklyMapReturnsSemesterCoursesDirectly() {
        val semester = listOf(course(name = "大学体育", week = "3-17", classroom = ""))
        assertEquals(semester, mergeWeeklyAndSemesterCourses(semester, emptyMap()))
    }

    @Test
    fun backfillsMissingCodeAndCreditFromSemesterMetadata() {
        val semester = listOf(
            course(name = "人工智能导论", code = "AI101", credit = "2.5", week = "8-9")
        )
        val weekly = mapOf(
            8 to listOf(course(name = "人工智能导论", code = "", credit = "", week = "1"))
        )

        val merged = mergeWeeklyAndSemesterCourses(semester, weekly)

        assertEquals(1, merged.size)
        val compacted = merged.first()
        assertEquals("8-9", compacted.week)
        assertEquals("AI101", compacted.code)
        assertEquals("2.5", compacted.credit)
    }

    @Test
    fun extractTeacherNameHandlesSemicolonAndDuplicates() {
        assertEquals(
            "史丽茹",
            extractTeacherName("1周[理论]/史丽茹[主讲]; 2周[理论]/史丽茹[主讲]")
        )
        assertEquals(
            "史丽茹",
            extractTeacherName("1周[理论]/史丽茹[主讲]；2周[理论]/史丽茹[主讲]")
        )
        assertEquals(
            "张翠平, 李四",
            extractTeacherName("1周[实验]/张翠平[主讲]/李四[助教]")
        )
        assertEquals(
            "张三",
            extractTeacherName("1-16周 张三")
        )
    }

    @Test
    fun formatWeekNumbersSortsDeduplicatesAndCompacts() {
        assertEquals("1-3,5,8-9", formatWeekNumbers(listOf(9, 2, 1, 5, 3, 2, 8, 0, -1)))
        assertEquals("4", formatWeekNumbers(listOf(4, 4)))
        assertEquals("", formatWeekNumbers(emptyList()))
    }
}
