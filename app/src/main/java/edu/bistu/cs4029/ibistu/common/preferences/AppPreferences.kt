package edu.bistu.cs4029.ibistu.common.preferences

import android.content.Context
import android.content.SharedPreferences

/**
 * 应用偏好设置封装（基于 SharedPreferences）。
 * 持久化自动静音开关状态、解除静音时间戳和原始勿扰模式状态。
 */
class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 自动静音是否开启，默认 false。 */
    var isAutoMuteEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_MUTE, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_MUTE, value).apply()

    /** Whether course notifications should be posted before class. */
    var isClassReminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_CLASS_REMINDER_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_CLASS_REMINDER_ENABLED, value).apply()

    /** Number of minutes before class at which a reminder should appear. */
    var classReminderLeadMinutes: Int
        get() = prefs.getInt(KEY_CLASS_REMINDER_LEAD_MINUTES, DEFAULT_CLASS_REMINDER_LEAD_MINUTES)
        set(value) = prefs.edit()
            .putInt(KEY_CLASS_REMINDER_LEAD_MINUTES, value.coerceIn(5, 30))
            .apply()

    /** 启动时是否显示第二屏的一句话，默认 true。 */
    var showSplashGreeting: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SPLASH_GREETING, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_SPLASH_GREETING, value).apply()

    var showCrazyThursdayReminder: Boolean
        get() = prefs.getBoolean(KEY_CRAZY_THURSDAY_REMINDER, true)
        set(value) = prefs.edit().putBoolean(KEY_CRAZY_THURSDAY_REMINDER, value).apply()
    /**
     * 解除静音的目标时间戳（毫秒），0 表示当前没有待解除的静音。
     * 用于处理课程重叠：每节课都会将解除时间延长 45 分钟。
     */
    var unmuteUntil: Long
        get() = prefs.getLong(KEY_UNMUTE_UNTIL, 0L)
        set(value) = prefs.edit().putLong(KEY_UNMUTE_UNTIL, value).apply()

    /**
     * 静音前系统原始的勿扰模式过滤级别。
     * 解除静音时恢复到此级别。
     * 默认值为 INTERRUPTION_FILTER_ALL (1)。
     */
    var savedInterruptionFilter: Int
        get() = prefs.getInt(KEY_SAVED_FILTER, 1) // INTERRUPTION_FILTER_ALL = 1
        set(value) = prefs.edit().putInt(KEY_SAVED_FILTER, value).apply()

    /** 课表快照 JSON，供 BroadcastReceiver 独立恢复闹钟使用。 */
    var scheduleSnapshot: String?
        get() = prefs.getString(KEY_SCHEDULE_SNAPSHOT, null)
        set(value) {
            if (value != null) {
                prefs.edit().putString(KEY_SCHEDULE_SNAPSHOT, value).apply()
            } else {
                prefs.edit().remove(KEY_SCHEDULE_SNAPSHOT).apply()
            }
        }

    /** Independent timetable snapshot used to restore class reminders after reboot. */
    var classReminderScheduleSnapshot: String?
        get() = prefs.getString(KEY_CLASS_REMINDER_SCHEDULE_SNAPSHOT, null)
        set(value) {
            if (value != null) {
                prefs.edit().putString(KEY_CLASS_REMINDER_SCHEDULE_SNAPSHOT, value).apply()
            } else {
                prefs.edit().remove(KEY_CLASS_REMINDER_SCHEDULE_SNAPSHOT).apply()
            }
        }

    /** 上次用户选择的学期名称，用于启动时恢复，默认空字符串。 */
    var selectedTermName: String
        get() = prefs.getString(KEY_SELECTED_TERM, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SELECTED_TERM, value).apply()

    /** 清除课表快照。 */
    fun clearScheduleSnapshot() {
        prefs.edit().remove(KEY_SCHEDULE_SNAPSHOT).apply()
    }

    /** Removes the persisted reminder timetable so no later restore can reuse stale course data. */
    fun clearClassReminderScheduleSnapshot() {
        prefs.edit().remove(KEY_CLASS_REMINDER_SCHEDULE_SNAPSHOT).apply()
    }

    /** 学习通未交作业快照 JSON（用户删除后同步更新）。 */
    var homeworkSnapshot: String?
        get() = prefs.getString(KEY_HOMEWORK_SNAPSHOT, null)
        set(value) {
            if (value != null) {
                prefs.edit().putString(KEY_HOMEWORK_SNAPSHOT, value).apply()
            } else {
                prefs.edit().remove(KEY_HOMEWORK_SNAPSHOT).apply()
            }
        }

    /** 学习通 Cookie（分号分隔 name=value），用于跨启动保持登录。 */
    var chaoxingCookies: String?
        get() = prefs.getString(KEY_CHAOXING_COOKIES, null)
        set(value) {
            if (value != null) {
                prefs.edit().putString(KEY_CHAOXING_COOKIES, value).apply()
            } else {
                prefs.edit().remove(KEY_CHAOXING_COOKIES).apply()
            }
        }

    /** 快递单号列表（每行一个单号）。 */
    var expressNumbers: String
        get() = prefs.getString(KEY_EXPRESS_NUMBERS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_EXPRESS_NUMBERS, value).apply()

    /** 用户手动隐藏的学习通作业 ID 集合（持久化）。 */
    var dismissedHomeworkIds: Set<String>
        get() = prefs.getStringSet(KEY_DISMISSED_HOMEWORK_IDS, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_DISMISSED_HOMEWORK_IDS, value.toSet()).apply()

    /** 一卡通付款码 openid（可填写完整 URL 或纯 openid）。 */
    var yktOpenId: String
        get() = prefs.getString(KEY_YKT_OPEN_ID, DEFAULT_YKT_OPEN_ID) ?: DEFAULT_YKT_OPEN_ID
        set(value) = prefs.edit().putString(KEY_YKT_OPEN_ID, value.trim()).apply()

    /** 数智学工会话 Cookie（由内置网页或手动导入同步）。 */
    var ydxgCookie: String
        get() = prefs.getString(KEY_YDXG_COOKIE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_YDXG_COOKIE, value.trim()).apply()

    /** 应用内更新源地址（支持 GitHub 仓库 URL / Releases API / 自定义 latest.json）。 */
    var updateFeedUrl: String
        get() = prefs.getString(KEY_UPDATE_FEED_URL, DEFAULT_UPDATE_FEED_URL) ?: DEFAULT_UPDATE_FEED_URL
        set(value) = prefs.edit().putString(KEY_UPDATE_FEED_URL, value.trim()).apply()

    /** 下载 GitHub Release APK 时是否优先使用国内加速镜像（失败自动回退直连）。 */
    var updateUseChinaMirror: Boolean
        get() = prefs.getBoolean(KEY_UPDATE_USE_CHINA_MIRROR, true)
        set(value) = prefs.edit().putBoolean(KEY_UPDATE_USE_CHINA_MIRROR, value).apply()

    /** 用户忽略提醒的版本号（空字符串表示未忽略）。 */
    var dismissedUpdateVersion: String
        get() = prefs.getString(KEY_DISMISSED_UPDATE_VERSION, "") ?: ""
        set(value) = prefs.edit().putString(KEY_DISMISSED_UPDATE_VERSION, value.trim()).apply()

    /** 上次自动静默检查更新的时间戳（毫秒）。 */
    var lastUpdateCheckMs: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK_MS, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_UPDATE_CHECK_MS, value).apply()

    /** 本机保存的教务学号（仅用于账号展示与自动续登）。 */
    var savedStudentId: String
        get() = prefs.getString(KEY_SAVED_STUDENT_ID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SAVED_STUDENT_ID, value.trim()).apply()

    /** Android Keystore AES-256-GCM 加密后的教务密码（格式 ivBase64:cipherBase64）。 */
    var savedEncryptedPassword: String
        get() = prefs.getString(KEY_SAVED_ENCRYPTED_PASSWORD, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SAVED_ENCRYPTED_PASSWORD, value).apply()

    /** 是否开启“更新/会话过期自动无感续登”，默认开启。 */
    var autoReloginEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RELOGIN_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_RELOGIN_ENABLED, value).apply()

    /** 自定义校园 DDL 倒计时 JSON 列表。 */
    var customCountdowns: String
        get() = prefs.getString(KEY_CUSTOM_COUNTDOWNS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CUSTOM_COUNTDOWNS, value).apply()

    /** 自习室学习记录 JSON 列表。 */
    var studySessionsJson: String
        get() = prefs.getString(KEY_STUDY_SESSIONS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STUDY_SESSIONS, value).apply()

    /** 自律习惯打卡 JSON 列表。 */
    var habitsJson: String
        get() = prefs.getString(KEY_HABITS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_HABITS, value).apply()

    /** 校园账本明细 JSON 列表。 */
    var ledgerEntriesJson: String
        get() = prefs.getString(KEY_LEDGER_ENTRIES, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LEDGER_ENTRIES, value).apply()

    /** 每月生活费预算（元）。 */
    var monthlyBudgetYuan: Float
        get() = prefs.getFloat(KEY_MONTHLY_BUDGET, 1500f)
        set(value) = prefs.edit().putFloat(KEY_MONTHLY_BUDGET, value.coerceAtLeast(0f)).apply()

    /** 自定义自习室课程/学科列表 JSON。 */
    var studySubjectsJson: String
        get() = prefs.getString(KEY_STUDY_SUBJECTS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STUDY_SUBJECTS, value).apply()

    /** 自定义自习室专注时长快捷预设列表 JSON（分钟）。 */
    var studyPresetsJson: String
        get() = prefs.getString(KEY_STUDY_PRESETS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STUDY_PRESETS, value).apply()

    /** 自定义账本支出分类 JSON。 */
    var expenseCategoriesJson: String
        get() = prefs.getString(KEY_EXPENSE_CATEGORIES, "") ?: ""
        set(value) = prefs.edit().putString(KEY_EXPENSE_CATEGORIES, value).apply()

    /** 自定义账本收入分类 JSON。 */
    var incomeCategoriesJson: String
        get() = prefs.getString(KEY_INCOME_CATEGORIES, "") ?: ""
        set(value) = prefs.edit().putString(KEY_INCOME_CATEGORIES, value).apply()

    companion object {
        const val DEFAULT_CLASS_REMINDER_LEAD_MINUTES = 15
        const val DEFAULT_YKT_OPEN_ID = ""
        /**
         * 预置全校通用更新源：指向你的 GitHub 仓库 Releases，同学点「检查更新」即可直连你的最新版。
         */
        const val DEFAULT_UPDATE_FEED_URL = "https://github.com/mavictor2006-pixel/bisitu"
        private const val PREFS_NAME = "ibistu_prefs"
        private const val KEY_HOMEWORK_SNAPSHOT = "homework_snapshot"
        private const val KEY_DISMISSED_HOMEWORK_IDS = "dismissed_homework_ids"
        private const val KEY_CHAOXING_COOKIES = "chaoxing_cookies"
        private const val KEY_EXPRESS_NUMBERS = "express_numbers"
        private const val KEY_YKT_OPEN_ID = "ykt_open_id"
        private const val KEY_YDXG_COOKIE = "ydxg_cookie"
        private const val KEY_UPDATE_FEED_URL = "update_feed_url"
        private const val KEY_UPDATE_USE_CHINA_MIRROR = "update_use_china_mirror"
        private const val KEY_DISMISSED_UPDATE_VERSION = "dismissed_update_version"
        private const val KEY_LAST_UPDATE_CHECK_MS = "last_update_check_ms"
        private const val KEY_SAVED_STUDENT_ID = "saved_student_id"
        private const val KEY_SAVED_ENCRYPTED_PASSWORD = "saved_encrypted_password"
        private const val KEY_AUTO_RELOGIN_ENABLED = "auto_relogin_enabled"
        private const val KEY_CUSTOM_COUNTDOWNS = "custom_countdowns"
        private const val KEY_STUDY_SESSIONS = "study_sessions_json"
        private const val KEY_HABITS = "habits_json"
        private const val KEY_LEDGER_ENTRIES = "ledger_entries_json"
        private const val KEY_MONTHLY_BUDGET = "monthly_budget_yuan"
        private const val KEY_STUDY_SUBJECTS = "study_subjects_json"
        private const val KEY_STUDY_PRESETS = "study_presets_json"
        private const val KEY_EXPENSE_CATEGORIES = "expense_categories_json"
        private const val KEY_INCOME_CATEGORIES = "income_categories_json"
        private const val KEY_AUTO_MUTE = "auto_mute_enabled"
        private const val KEY_CLASS_REMINDER_ENABLED = "class_reminder_enabled"
        private const val KEY_CLASS_REMINDER_LEAD_MINUTES = "class_reminder_lead_minutes"
        private const val KEY_CLASS_REMINDER_SCHEDULE_SNAPSHOT = "class_reminder_schedule_snapshot"
        private const val KEY_SHOW_SPLASH_GREETING = "show_splash_greeting"
        private const val KEY_CRAZY_THURSDAY_REMINDER = "crazy_thursday_reminder"
        private const val KEY_UNMUTE_UNTIL = "unmute_until"
        private const val KEY_SAVED_FILTER = "saved_interruption_filter"
        private const val KEY_SCHEDULE_SNAPSHOT = "schedule_snapshot"
        private const val KEY_SELECTED_TERM = "selected_term_name"
    }
}
