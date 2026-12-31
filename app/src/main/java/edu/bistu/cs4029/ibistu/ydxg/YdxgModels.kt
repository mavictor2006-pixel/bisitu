package edu.bistu.cs4029.ibistu.ydxg

data class YdxgActivity(
    val id: String,
    val name: String,
    val type: String = "",
    val level: String = "",
    val category: String = "",
    val status: String = "",
    val signupCount: String = "",
    val quota: String = "",
    val signupStart: String = "",
    val signupEnd: String = "",
    val activityStart: String = "",
    val activityEnd: String = "",
    val address: String = "",
    val credits: String = "",
    val admitMode: String = "",
    val subtitle: String = "",
    val organizer: String = ""
) {
    val detailTargetPath: String
        get() = "/webApp/xuegong/index.html#/dmkj/detailViews?id=$id"

    val detailUrl: String
        get() = "https://ydxg.bistu.edu.cn$detailTargetPath"
}

data class SecondClassCategorySummary(
    val id: String,
    val category: String,
    val earnedCredits: String,
    val targetCredits: String
)

data class SecondClassTermSummary(
    val period: String,
    val score: String,
    val studentName: String = "",
    val studentId: String = "",
    val type: String = ""
)

data class SecondClassCreditItem(
    val id: String,
    val activityName: String,
    val projectName: String = "",
    val category: String = "",
    val level: String = "",
    val credits: String = "",
    val status: String = "",
    val award: String = "",
    val time: String = ""
)

data class SecondClassReport(
    val categorySummaries: List<SecondClassCategorySummary> = emptyList(),
    val termSummaries: List<SecondClassTermSummary> = emptyList(),
    val creditItems: List<SecondClassCreditItem> = emptyList()
)
