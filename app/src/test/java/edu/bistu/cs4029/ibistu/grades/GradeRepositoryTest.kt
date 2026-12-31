package edu.bistu.cs4029.ibistu.grades

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 成绩解析与 GPA 计算测试（北信科官方 5.0 绩点制）。 */
class GradeRepositoryTest {

    @Test
    fun parseScoreValueHandlesNumericAndChineseLevels() {
        assertEquals(92.5, parseScoreValue("92.5"), 0.001)
        assertEquals(95.0, parseScoreValue("优秀"), 0.001)
        assertEquals(85.0, parseScoreValue("良"), 0.001)
        assertEquals(75.0, parseScoreValue("中等"), 0.001)
        assertEquals(65.0, parseScoreValue("及格"), 0.001)
        assertEquals(0.0, parseScoreValue("不及格"), 0.001)
        assertEquals(-1.0, parseScoreValue("合格"), 0.001)
    }

    @Test
    fun scoreToGradePointFollowsBistuFivePointScale() {
        assertEquals(5.0, scoreToGradePoint(100.0), 0.001)
        assertEquals(4.7, scoreToGradePoint(97.0), 0.001)
        assertEquals(4.5, scoreToGradePoint(95.0), 0.001)
        assertEquals(4.0, scoreToGradePoint(90.0), 0.001)
        assertEquals(1.0, scoreToGradePoint(60.0), 0.001)
        assertEquals(0.0, scoreToGradePoint(59.0), 0.001)
    }

    @Test
    fun parseScoresAndComputeGpaExcludePassFailFromNumericAverage() {
        val json = """
            {
              "code": "0",
              "datas": [
                {"courseName": "高等数学", "courseNo": "M101", "score": "90", "courseType": "必修", "credit": 4.0},
                {"courseName": "军事理论", "courseNo": "P201", "score": "合格", "courseType": "必修", "credit": 2.0},
                {"courseName": "大学英语", "courseNo": "E101", "score": "优秀", "courseType": "必修", "credit": 2.0},
                {"courseName": "选修课", "courseNo": "X301", "score": "不及格", "courseType": "选修", "credit": 1.0}
              ]
            }
        """.trimIndent()

        val result = parseScores(json, "2026-2027-1")
        assertEquals(GradeLoadStatus.SUCCESS, result.status)
        assertEquals(4, result.items.size)

        val passFail = result.items[1]
        assertTrue(passFail.isPassed)
        assertEquals("通过", passFail.semesterGrade)
        assertTrue(passFail.score < 0.0)

        val failed = result.items[3]
        assertFalse(failed.isPassed)
        assertEquals("未通过", failed.semesterGrade)

        // 计入 GPA 的课程（北信科 5.0 制）：高数(90,4学分->4.0), 英语(95,2学分->4.5), 选修(0,1学分->0.0)
        val (gpa, avg) = computeGpa(result.items)
        assertEquals(25.0 / 7.0, gpa, 0.001)
        assertEquals(550.0 / 7.0, avg, 0.001)
    }

    @Test
    fun parseOfficialGrades_usesExactBistuJdAndComputesExactGpa() {
        val json = """
            {
              "code": "0",
              "datas": {
                "cxwdcj": {
                  "rows": [
                    {"KCM": "高等数学(1)", "KCH": "MATH131", "XSZCJ": "90", "XF": 3.0, "JD": "4.0", "KCLBDM_DISPLAY": "自然科学", "SFJG": "1", "XNXQDM": "2026-2027-1"},
                    {"KCM": "大学生职业规划", "KCH": "UNIV103", "XSZCJ": "97", "XF": 1.0, "JD": "4.7", "KCLBDM_DISPLAY": "综合素养", "SFJG": "1", "XNXQDM": "2026-2027-1"},
                    {"KCM": "认识美，欣赏美，创造美——大学美育(通识课)", "KCH": "AE113", "XSZCJ": "95", "XF": 2.0, "JD": "4.5", "KCLBDM_DISPLAY": "通识选修", "SFJG": "1", "XNXQDM": "2026-2027-1"},
                    {"KCM": "艺术导论(通识课)", "KCH": "AE107", "XSZCJ": "95", "XF": 2.0, "JD": "4.5", "KCLBDM_DISPLAY": "通识选修", "SFJG": "1", "XNXQDM": "2026-2027-1"}
                  ]
                }
              }
            }
        """.trimIndent()

        val result = parseOfficialGrades(json, "2026-2027-1")
        assertEquals(GradeLoadStatus.SUCCESS, result.status)
        assertEquals(4, result.items.size)
        assertEquals(4.0, result.items[0].gradePoint!!, 0.001)
        assertEquals(4.7, result.items[1].gradePoint!!, 0.001)
        assertEquals(4.5, result.items[2].gradePoint!!, 0.001)
        assertEquals(4.5, result.items[3].gradePoint!!, 0.001)

        val (gpa, avg) = computeGpa(result.items)
        assertEquals(34.7 / 8.0, gpa, 0.0001)
        assertEquals((90 * 3 + 97 * 1 + 95 * 2 + 95 * 2) / 8.0, avg, 0.0001)
    }
}
