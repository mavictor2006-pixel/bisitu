package edu.bistu.cs4029.ibistu.schedule

/** 消息条目：合并教学通知、考试提醒、活动公告三类消息。 */
data class Message(
    val id: String,
    val title: String,
    val content: String,
    val publishDate: String,
    val source: String,
    val category: MessageCategory,
    val url: String? = null
)

/** 消息来源类型枚举。 */
enum class MessageCategory(val label: String) {
    NOTICE("通知"),
    EXAM("考试"),
    EVENT("活动");

    companion object {
        fun fromString(s: String): MessageCategory =
            values().firstOrNull { it.name == s } ?: NOTICE
    }
}

/** 将 Notice 转为 Message（添加来源标签）。 */
fun Notice.toMessage(): Message = Message(
    id = id,
    title = title,
    content = content,
    publishDate = publishDate,
    source = "教务通知",
    category = MessageCategory.NOTICE,
    url = url
)

/** 将 Exam 转为 Message（添加考试来源标签）。 */
fun Exam.toMessage(): Message = Message(
    id = "exam-$courseName-$examDate-$examTime-$location",
    title = "考试提醒：$courseName",
    content = listOf(examTime, location).filter { it.isNotBlank() }.joinToString(" | "),
    publishDate = examDate,
    source = "教务考试",
    category = MessageCategory.EXAM,
    url = null
)

/** 合并通知列表和考试列表为消息列表，并确保 ID 唯一。 */
fun mergeMessages(notices: List<Notice>, exams: List<Exam>): List<Message> {
    val raw = mutableListOf<Message>()
    notices.forEach { raw.add(it.toMessage()) }
    exams.forEach { raw.add(it.toMessage()) }
    raw.sortWith(
        compareByDescending<Message> { it.publishDate }
            .thenBy { if (it.category == MessageCategory.EXAM) 0 else 1 }
            .thenBy { it.title }
    )
    val seen = mutableMapOf<String, Int>()
    return raw.map { msg ->
        val count = seen.getOrDefault(msg.id, 0)
        seen[msg.id] = count + 1
        if (count == 0) msg else msg.copy(id = "${msg.id}#$count")
    }
}