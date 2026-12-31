package edu.bistu.cs4029.ibistu.chaoxing

/** 学习通作业条目。 */
data class ChaoxingHomework(
    val id: String,
    val courseName: String,
    val title: String,
    val deadline: String,
    val status: String,
    val detailUrl: String
)

/** 学习通作业查询结果。 */
data class ChaoxingResult(
    val status: ChaoxingLoadStatus,
    val homework: List<ChaoxingHomework> = emptyList(),
    val error: String? = null
)

enum class ChaoxingLoadStatus { LOADING, SUCCESS, ERROR }