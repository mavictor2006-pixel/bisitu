package edu.bistu.cs4029.ibistu.schedule

import android.util.Log
import edu.bistu.cs4029.ibistu.login.BistuLogin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "MessageRepository"

/**
 * 获取消息收件箱：合并教学通知 + 近期考试提醒。
 * 复用 NoticeRepository.fetchNotices 和 ExamRepository.fetchExams。
 *
 * @param login 已建立教务系统会话的登录客户端。
 * @return 合并后的消息列表；取不到时返回空列表。
 */
suspend fun fetchMessages(login: BistuLogin): List<Message> = withContext(Dispatchers.IO) {
    try {
        val notices = fetchNotices(login)
        val exams = fetchExams(login, "")
        mergeMessages(notices, exams)
    } catch (e: Exception) {
        Log.w(TAG, "fetchMessages failed: ${e.message}")
        emptyList()
    }
}