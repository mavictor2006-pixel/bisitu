package edu.bistu.cs4029.ibistu.grades

/** 成绩数据类。 */
data class GradeItem(
    val courseName: String,
    val courseCode: String,
    val score: Double,
    val totalScore: Double,
    val grade: String,
    val type: String,
    val semester: String,
    val semesterGrade: String,
    val credit: Double = 0.0,
    val isPassed: Boolean = score >= 60.0,
    val gradePoint: Double? = null
)

/** 成绩列表结果。 */
data class GradesResult(
    val status: GradeLoadStatus,
    val items: List<GradeItem> = emptyList(),
    val error: String? = null
)

enum class GradeLoadStatus { LOADING, SUCCESS, ERROR }

/** GPA 计算。 */
data class GPATranscript(
    val semester: String,
    val weightedCreditSum: Double,
    val qualityPoints: Double,
    val gpa: Double,
    val overall: Double
)

/** 班级/学期报告。 */
data class SemesterReport(
    val semester: String,
    val semesterGPAGPASummary: GPATranscript,
    val courseCount: Int,
    val classes: List<ClassReport>
)

data class ClassReport(
    val className: String,
    val overallGPA: Double,
    val topCourse: String,
    val weakCourse: String?
)