package edu.bistu.cs4029.ibistu.schedule

/** 教学通知条目。 */
data class Notice(
    val id: String,
    val title: String,
    val content: String,
    val publishDate: String,
    val noticeType: String,
    val url: String? = null
)