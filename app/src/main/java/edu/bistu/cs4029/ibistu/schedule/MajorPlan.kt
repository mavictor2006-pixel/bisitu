package edu.bistu.cs4029.ibistu.schedule

/** 培养方案课程组（官网分类树节点，如：通识教育 70 学分）。 */
data class MajorPlanGroup(
    val groupId: String,
    val groupName: String,
    val requiredCredit: Double,
    val courseCount: Int,
    val groupLevel: String = "",
    val category: String = ""
)

/** 培养方案课程条目。 */
data class MajorPlanCourse(
    val courseId: String,
    val courseName: String,
    val nutrientIncrement: Double,
    val nutrientSum: Double,
    val courseType: String = "",
    val termDisplay: String = "",
    val groupName: String = ""
)

/** 培养方案主对象（真实接口数据）。 */
data class MajorPlan(
    val planId: String,
    val planName: String,
    val totalCredit: Double,
    val alreadyGainCredit: Double,
    val academicRate: Double,
    val courses: List<MajorPlanCourse>,
    val graduate: Boolean = false,
    val flunkCount: Int = 0,
    val wid: String = "",
    val levelName: String = "",
    val categoryName: String = "",
    val department: String = "",
    val majorName: String = "",
    val groups: List<MajorPlanGroup> = emptyList()
)
