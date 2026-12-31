package edu.bistu.cs4029.ibistu.chaoxing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChaoxingStuWorkParserTest {

    @Test
    fun parseCourseNameMap_extractsIdsAndNames() {
        val json = """
            {
              "channelList": [
                {
                  "content": {
                    "course": {
                      "data": [
                        { "id": 123456, "name": "线性代数A 2026~2027（1）" }
                      ]
                    }
                  }
                },
                {
                  "content": {
                    "course": {
                      "data": [
                        { "id": 789012, "name": "高等数学A（1）" }
                      ]
                    }
                  }
                }
              ]
            }
        """.trimIndent()

        val map = ChaoxingClient.parseCourseNameMap(json)
        assertEquals(2, map.size)
        assertEquals("线性代数A 2026~2027（1）", map["123456"])
        assertEquals("高等数学A（1）", map["789012"])
    }

    @Test
    fun parseStuWorkHtml_parsesActiveOverdueAndDoneItems() {
        val courseMap = mapOf(
            "123456" to "线性代数A 2026~2027（1）",
            "789012" to "高等数学A（1）"
        )
        val html = """
            <ul class="nav">
              <li onclick="goTask(this);" data="/work/phone/doHomeWork?courseId=123456&amp;workId=1">
                <p>h13-12.27</p>
                <span>未提交</span>
                <span>《线性代数A...》</span>
                <span>剩余84小时1分钟</span>
              </li>
              <li onclick="goTask(this);" data="/work/phone/doHomeWork?courseId=789012&amp;workId=2">
                <p>第1章习题</p>
                <span>未提交</span>
                <span>《高等数学A（1）》</span>
              </li>
              <li onclick="goTask(this);" data="https://mooc1-api.chaoxing.com/work/phone/review?courseId=789012&amp;workId=3">
                <p>第2章测验</p>
                <span>已完成</span>
                <span>《高等数学A（1）》</span>
              </li>
            </ul>
        """.trimIndent()

        val items = ChaoxingClient.parseStuWorkHtml(html, courseMap)
        assertEquals(3, items.size)

        val linear = items[0]
        assertEquals("线性代数A 2026~2027（1）", linear.courseName)
        assertEquals("h13-12.27", linear.title)
        assertEquals("未提交", linear.status)
        assertEquals("剩余84小时1分钟", linear.deadline)
        assertTrue(linear.id.startsWith("todo-"))
        assertTrue(linear.detailUrl.startsWith("https://mooc1-api.chaoxing.com/"))

        val overdue = items[1]
        assertEquals("高等数学A（1）", overdue.courseName)
        assertEquals("未提交·已过期", overdue.status)
        assertEquals("已过期", overdue.deadline)
        assertTrue(overdue.id.startsWith("todo-"))

        val done = items[2]
        assertEquals("已完成", done.status)
        assertTrue(done.id.startsWith("done-"))
    }

    @Test
    fun parseStuWorkHtml_handlesReversedAttributesAndDistinctIdsForSameTitle() {
        val courseMap = mapOf("267166493" to "线性代数A 2026~2027（1）")
        val html = """
            <ul>
              <li data="https://mooc1-api.chaoxing.com/mooc-ans/android/mtaskmsgspecial?taskrefId=59701519&amp;courseId=267166493" onclick="goTask(this);">
                <p>h13-12.27</p>
                <span>未提交</span>
                <span>《线性代数A...》</span>
                <span>剩余64小时44分钟</span>
              </li>
              <li onclick="goTask(this);" data="https://mooc1-api.chaoxing.com/mooc-ans/work/phone/eval-list?courseId=267166493&amp;workRelationId=59447109">
                <p>h12-12.10</p>
                <span>已互评</span>
                <span>《线性代数A...》</span>
                <span>剩余52小时50分钟</span>
              </li>
              <li onclick="goTask(this);" data="https://mooc1-api.chaoxing.com/mooc-ans/android/mtaskmsgspecial?taskrefId=59447109&amp;courseId=267166493">
                <p>h12-12.10</p>
                <span>已完成</span>
                <span>《线性代数A...》</span>
              </li>
            </ul>
        """.trimIndent()

        val items = ChaoxingClient.parseStuWorkHtml(html, courseMap)
        assertEquals(3, items.size)
        assertEquals("h13-12.27", items[0].title)
        assertTrue(items[0].id.contains("-59701519-"))
        assertEquals("h12-12.10", items[1].title)
        assertEquals("已互评", items[1].status)
        assertEquals("h12-12.10", items[2].title)
        assertEquals("已完成", items[2].status)
    }
}
