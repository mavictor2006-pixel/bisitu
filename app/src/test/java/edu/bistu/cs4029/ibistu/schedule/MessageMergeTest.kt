package edu.bistu.cs4029.ibistu.schedule

import org.junit.Assert.assertEquals
import org.junit.Test

/** 消息合并去重与排序测试。 */
class MessageMergeTest {

    @Test
    fun mergeMessagesProducesUniqueIdsAndSortsByDateDescending() {
        val notices = listOf(
            Notice("n1", "放假通知", "内容", "2026-12-20", "通知"),
            Notice("n1", "重复ID通知", "内容2", "2026-12-19", "通知")
        )
        val exams = listOf(
            Exam("高等数学", "2026-12-20", "09:00-11:00", "教1-101", "1", "期末", "沙河"),
            Exam("高等数学", "2026-12-20", "09:00-11:00", "教1-101", "2", "期末", "沙河"),
            Exam("大学物理", "2026-12-20", "14:00-16:00", "教2-202", "3", "期末", "沙河")
        )

        val merged = mergeMessages(notices, exams)
        assertEquals(5, merged.size)
        assertEquals(5, merged.map { it.id }.toSet().size)
        // 同一天考试排在通知前
        assertEquals(MessageCategory.EXAM, merged[0].category)
        assertEquals(MessageCategory.EXAM, merged[1].category)
        assertEquals(MessageCategory.EXAM, merged[2].category)
        assertEquals(MessageCategory.NOTICE, merged[3].category)
        assertEquals("2026-12-19", merged[4].publishDate)
    }
}
