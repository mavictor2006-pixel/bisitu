import Foundation
import SwiftUI

@MainActor
final class AppStore: ObservableObject {
    // MARK: Auth & Campus State
    @Published var isLoggedIn: Bool = BistuSession.shared.hasCampusCookies
    @Published var isRefreshing: Bool = false
    @Published var statusMessage: String = ""
    @Published var errorMessage: String = ""
    @Published var availableUpdate: AppReleaseInfo?
    @Published var showUpdateAlert: Bool = false

    @Published var schedule: ScheduleData?
    @Published var termOptions: [TermOption] = []
    @Published var currentWeek: Int = 1
    @Published var grades: [GradeItem] = []
    @Published var exams: [ExamItem] = []
    @Published var yktOpenId: String = ""

    // MARK: Customizable Toolbox State
    @Published var studySessions: [StudySession] = []
    @Published var studySubjects: [String] = ["高等数学", "线性代数", "C语言", "英语", "人工智能导论"]
    @Published var studyPresets: [Int] = [15, 25, 45, 60, 90]
    @Published var habits: [HabitItem] = []
    @Published var ddls: [DdlItem] = []
    @Published var ledgerEntries: [LedgerEntry] = []
    @Published var expenseCategories: [String] = ["食堂餐饮", "咖啡饮品", "日用百货", "交通出行", "学习资料", "其他"]
    @Published var incomeCategories: [String] = ["生活费", "奖助学金", "兼职收入", "红包返现", "其他"]
    @Published var monthlyBudget: Double = 1500.0

    // MARK: Storage Keys
    private enum Keys {
        static let schedule = "bisitu.cache.schedule"
        static let terms = "bisitu.cache.terms"
        static let grades = "bisitu.cache.grades"
        static let exams = "bisitu.cache.exams"
        static let yktOpenId = "bisitu.pref.yktOpenId"
        static let studySessions = "bisitu.tb.studySessions"
        static let studySubjects = "bisitu.tb.studySubjects"
        static let studyPresets = "bisitu.tb.studyPresets"
        static let habits = "bisitu.tb.habits"
        static let ddls = "bisitu.tb.ddls"
        static let ledger = "bisitu.tb.ledger"
        static let expenseCats = "bisitu.tb.expenseCats"
        static let incomeCats = "bisitu.tb.incomeCats"
        static let budget = "bisitu.tb.budget"
        static let dismissedUpdate = "bisitu.pref.dismissedUpdateVersion"
        static let lastUpdateCheck = "bisitu.pref.lastUpdateCheckMs"
    }

    init() {
        loadAll()
    }

    var courses: [Course] { schedule?.courses ?? [] }
    var termWeeks: [Int: TermWeek] { schedule?.termWeeks ?? [:] }
    var actualCurrentWeek: Int { WeekUtils.resolveCurrentWeek(termWeeks: termWeeks) }
    var weekRange: ClosedRange<Int> {
        let courseMax = courses.flatMap { WeekUtils.parseWeeks($0.week) }.max() ?? 0
        let termMax = termWeeks.keys.max() ?? 0
        let maxW = max(courseMax, termMax, 19)
        return 1...maxW
    }

    // MARK: Refresh Actions

    func refreshAll(termCode: String? = nil) async {
        guard !isRefreshing else { return }
        isRefreshing = true
        errorMessage = ""
        statusMessage = "正在同步学期 + 逐周课表…"
        do {
            async let termsTask = (try? ScheduleService.fetchTermList()) ?? []
            let freshSchedule = try await ScheduleService.fetchSchedule(termCode: termCode)
            let terms = await termsTask
            schedule = freshSchedule
            if !terms.isEmpty { termOptions = terms }
            currentWeek = WeekUtils.resolveCurrentWeek(termWeeks: freshSchedule.termWeeks)
            isLoggedIn = true
            BistuSession.shared.persistCookies()
            save(freshSchedule, forKey: Keys.schedule)
            save(termOptions, forKey: Keys.terms)

            async let gradesTask = (try? GradeService.fetchGrades(termCode: freshSchedule.termCode)) ?? []
            async let examsTask = (try? ExamService.fetchExams(termCode: freshSchedule.termCode)) ?? []
            let (freshGrades, freshExams) = await (gradesTask, examsTask)
            if !freshGrades.isEmpty {
                grades = freshGrades
                save(freshGrades, forKey: Keys.grades)
            }
            if !freshExams.isEmpty {
                exams = freshExams
                save(freshExams, forKey: Keys.exams)
            }
            statusMessage = "已同步最新课表（含逐周校对 · \(freshSchedule.courses.count) 条）"
        } catch {
            errorMessage = error.localizedDescription
            statusMessage = ""
        }
        isRefreshing = false
    }

    func checkForUpdateSilently(force: Bool = false) async {
        let nowMs = Date().timeIntervalSince1970 * 1000.0
        let lastMs = UserDefaults.standard.double(forKey: Keys.lastUpdateCheck)
        if !force && (nowMs - lastMs) < (4.0 * 60.0 * 60.0 * 1000.0) && availableUpdate == nil {
            return
        }
        let currentShort = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.1.2"
        let currentBuild = Int(Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "4") ?? 4
        guard let remote = try? await UpdateService.checkLatestRelease() else { return }
        UserDefaults.standard.set(nowMs, forKey: Keys.lastUpdateCheck)
        let isNewer = remote.versionCode > 0
            ? remote.versionCode > currentBuild
            : WeekUtils.compareSemVer(remote.versionName, currentShort) > 0
        if isNewer {
            availableUpdate = remote
            let dismissed = UserDefaults.standard.string(forKey: Keys.dismissedUpdate) ?? ""
            if force || dismissed.caseInsensitiveCompare(remote.versionName) != .orderedSame {
                showUpdateAlert = true
            }
        } else {
            availableUpdate = nil
        }
    }

    func dismissUpdate(ignoreVersion: Bool) {
        showUpdateAlert = false
        if ignoreVersion, let ver = availableUpdate?.versionName {
            UserDefaults.standard.set(ver, forKey: Keys.dismissedUpdate)
        }
    }

    func logout() {
        BistuSession.shared.clearSession { [weak self] in
            self?.isLoggedIn = false
            self?.statusMessage = "已退出教务登录"
        }
    }

    func clearCaches() {
        schedule = nil
        grades = []
        exams = []
        termOptions = []
        for key in [Keys.schedule, Keys.terms, Keys.grades, Keys.exams] {
            UserDefaults.standard.removeObject(forKey: key)
        }
        statusMessage = "已清理本地课程与成绩缓存"
    }

    // MARK: Toolbox Persistence

    func saveYktOpenId(_ raw: String) {
        yktOpenId = WeekUtils.parseOpenId(from: raw)
        UserDefaults.standard.set(yktOpenId, forKey: Keys.yktOpenId)
    }

    func addStudySession(subject: String, note: String, minutes: Int, dateString: String) {
        let s = StudySession(subject: subject, note: note, minutes: minutes, dateString: dateString)
        studySessions.insert(s, at: 0)
        save(studySessions, forKey: Keys.studySessions)
    }

    func deleteStudySession(_ item: StudySession) {
        studySessions.removeAll { $0.id == item.id }
        save(studySessions, forKey: Keys.studySessions)
    }

    func saveStudySubjects(_ subjects: [String]) {
        let cleaned = subjects.map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        studySubjects = Array(NSOrderedSet(array: cleaned)) as? [String] ?? cleaned
        save(studySubjects, forKey: Keys.studySubjects)
    }

    func importSubjectsFromSchedule() {
        let fromSchedule = courses.map { $0.name }.filter { !$0.isEmpty }
        var merged = studySubjects
        for name in fromSchedule where !merged.contains(name) {
            merged.append(name)
        }
        saveStudySubjects(merged)
    }

    func saveStudyPresets(_ presets: [Int]) {
        let cleaned = Array(Set(presets.map { max(1, min(360, $0)) })).sorted()
        studyPresets = cleaned.isEmpty ? [25, 45, 60] : cleaned
        save(studyPresets, forKey: Keys.studyPresets)
    }

    func saveHabits(_ list: [HabitItem]) {
        habits = list
        save(habits, forKey: Keys.habits)
    }

    func toggleHabit(_ id: String, dateString: String) {
        guard let idx = habits.firstIndex(where: { $0.id == id }) else { return }
        if habits[idx].completedDates.contains(dateString) {
            habits[idx].completedDates.removeAll { $0 == dateString }
        } else {
            habits[idx].completedDates.append(dateString)
        }
        save(habits, forKey: Keys.habits)
    }

    func saveDdls(_ list: [DdlItem]) {
        ddls = list.sorted { $0.dateString < $1.dateString }
        save(ddls, forKey: Keys.ddls)
    }

    func saveLedger(_ list: [LedgerEntry]) {
        ledgerEntries = list.sorted { $0.dateString > $1.dateString }
        save(ledgerEntries, forKey: Keys.ledger)
    }

    func saveExpenseCategories(_ list: [String]) {
        expenseCategories = list.filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }
        save(expenseCategories, forKey: Keys.expenseCats)
    }

    func saveIncomeCategories(_ list: [String]) {
        incomeCategories = list.filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }
        save(incomeCategories, forKey: Keys.incomeCats)
    }

    func saveMonthlyBudget(_ value: Double) {
        monthlyBudget = max(0, value)
        UserDefaults.standard.set(monthlyBudget, forKey: Keys.budget)
    }

    // MARK: Private Codable Helpers

    private func save<T: Encodable>(_ value: T, forKey key: String) {
        if let data = try? JSONEncoder().encode(value) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }

    private func load<T: Decodable>(_ type: T.Type, forKey key: String) -> T? {
        guard let data = UserDefaults.standard.data(forKey: key) else { return nil }
        return try? JSONDecoder().decode(type, from: data)
    }

    private func loadAll() {
        schedule = load(ScheduleData.self, forKey: Keys.schedule)
        termOptions = load([TermOption].self, forKey: Keys.terms) ?? []
        grades = load([GradeItem].self, forKey: Keys.grades) ?? []
        exams = load([ExamItem].self, forKey: Keys.exams) ?? []
        if let s = schedule {
            currentWeek = WeekUtils.resolveCurrentWeek(termWeeks: s.termWeeks)
        }
        yktOpenId = UserDefaults.standard.string(forKey: Keys.yktOpenId) ?? ""
        studySessions = load([StudySession].self, forKey: Keys.studySessions) ?? []
        if let subs = load([String].self, forKey: Keys.studySubjects), !subs.isEmpty { studySubjects = subs }
        if let pre = load([Int].self, forKey: Keys.studyPresets), !pre.isEmpty { studyPresets = pre }
        habits = load([HabitItem].self, forKey: Keys.habits) ?? []
        ddls = load([DdlItem].self, forKey: Keys.ddls) ?? []
        ledgerEntries = load([LedgerEntry].self, forKey: Keys.ledger) ?? []
        if let ec = load([String].self, forKey: Keys.expenseCats), !ec.isEmpty { expenseCategories = ec }
        if let ic = load([String].self, forKey: Keys.incomeCats), !ic.isEmpty { incomeCategories = ic }
        if UserDefaults.standard.object(forKey: Keys.budget) != nil {
            monthlyBudget = UserDefaults.standard.double(forKey: Keys.budget)
        }
    }
}
