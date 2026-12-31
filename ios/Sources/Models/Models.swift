import Foundation

// MARK: - Schedule & Academic Models

struct TermOption: Identifiable, Codable, Equatable, Hashable {
    var id: String { termCode }
    let termCode: String
    let termName: String
}

struct TermWeek: Codable, Equatable {
    let weekNumber: Int
    let startDate: String
    let endDate: String
}

struct Course: Identifiable, Codable, Equatable, Hashable {
    var id: String {
        "\(name)|\(code)|\(teacher)|\(classroom)|\(dayOfWeek)|\(beginSection)-\(endSection)|\(week)"
    }
    let name: String
    let code: String
    let credit: String
    let teacher: String
    let classroom: String
    let campus: String
    let week: String
    let dayOfWeek: Int
    let beginSection: Int
    let endSection: Int
    let beginTime: String
    let endTime: String

    var roomLabel: String {
        let parts = [campus, classroom].filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
        return parts.joined(separator: " · ")
    }
}

struct ScheduleData: Codable, Equatable {
    let termCode: String
    let termName: String
    let courses: [Course]
    let termWeeks: [Int: TermWeek]
}

struct ExamItem: Identifiable, Codable, Equatable {
    var id: String { "\(courseName)|\(examDate)|\(examTime)|\(location)" }
    let courseName: String
    let examDate: String
    let examTime: String
    let location: String
    let seatNumber: String
    let examType: String
    let campus: String
}

struct GradeItem: Identifiable, Codable, Equatable {
    var id: String { "\(termCode)|\(courseCode)|\(courseName)" }
    let termCode: String
    let courseName: String
    let courseCode: String
    let credit: Double
    let scoreText: String
    let scoreValue: Double
    let gradePoint: Double
    let isPassed: Bool
    let countsInGpa: Bool
    let courseNature: String
}

struct GradesSummary: Equatable {
    let weightedGPA: Double
    let averageScore: Double
    let totalCredits: Double
    let earnedCredits: Double
    let count: Int
}

// MARK: - Canteen Models

struct CanteenStall: Identifiable, Equatable, Hashable {
    let id: String
    let name: String
    let canteen: String
    let floor: Int
    let note: String

    var locationBadge: String { "\(canteen) · \(floor)楼" }
    var shortTag: String {
        if canteen == "第一食堂" { return "一食\(floor)F" }
        if canteen == "第二食堂" { return "二食\(floor)F" }
        return "\(canteen)\(floor)F"
    }

    static let defaultCatalog: [CanteenStall] = [
        // 第一食堂 1F
        CanteenStall(id: "c1-1-1", name: "西部马华", canteen: "第一食堂", floor: 1, note: "牛肉面 / 盖饭"),
        CanteenStall(id: "c1-1-2", name: "基本伙自选", canteen: "第一食堂", floor: 1, note: "家常菜"),
        CanteenStall(id: "c1-1-3", name: "手工面食", canteen: "第一食堂", floor: 1, note: "拉面 / 刀削面"),
        CanteenStall(id: "c1-1-4", name: "现包水饺", canteen: "第一食堂", floor: 1, note: "水饺 / 馄饨"),
        CanteenStall(id: "c1-1-5", name: "广式猪脚饭", canteen: "第一食堂", floor: 1, note: "卤味饭"),
        CanteenStall(id: "c1-1-6", name: "小吃粥铺", canteen: "第一食堂", floor: 1, note: "包子 / 粥 / 煎饼"),
        // 第一食堂 2F
        CanteenStall(id: "c1-2-1", name: "黄焖鸡米饭", canteen: "第一食堂", floor: 2, note: "经典下饭"),
        CanteenStall(id: "c1-2-2", name: "麻辣香锅", canteen: "第一食堂", floor: 2, note: "自选炒锅"),
        CanteenStall(id: "c1-2-3", name: "麻辣烫", canteen: "第一食堂", floor: 2, note: "自选汤锅"),
        CanteenStall(id: "c1-2-4", name: "重庆鸡公煲", canteen: "第一食堂", floor: 2, note: "煲仔 / 拌面"),
        CanteenStall(id: "c1-2-5", name: "照烧鸡排饭", canteen: "第一食堂", floor: 2, note: "脆皮鸡排"),
        CanteenStall(id: "c1-2-6", name: "老北京卤煮", canteen: "第一食堂", floor: 2, note: "重口热乎"),
        CanteenStall(id: "c1-2-7", name: "滋滋烤盘饭", canteen: "第一食堂", floor: 2, note: "铁板饭"),
        CanteenStall(id: "c1-2-8", name: "意面披萨", canteen: "第一食堂", floor: 2, note: "西式简餐"),
        CanteenStall(id: "c1-2-9", name: "茶饮果茶", canteen: "第一食堂", floor: 2, note: "饮品甜点"),
        // 第一食堂 3F
        CanteenStall(id: "c1-3-1", name: "轻食减脂餐", canteen: "第一食堂", floor: 3, note: "鸡胸沙拉"),
        CanteenStall(id: "c1-3-2", name: "小炒盖浇饭", canteen: "第一食堂", floor: 3, note: "现炒盖饭"),
        CanteenStall(id: "c1-3-3", name: "砂锅米线", canteen: "第一食堂", floor: 3, note: "热汤米线"),
        CanteenStall(id: "c1-3-4", name: "炸串小吃", canteen: "第一食堂", floor: 3, note: "解馋加餐"),
        CanteenStall(id: "c1-3-5", name: "铁板拌饭", canteen: "第一食堂", floor: 3, note: "酱香拌饭"),
        // 第二食堂 1F
        CanteenStall(id: "c2-1-1", name: "自选称重快餐", canteen: "第二食堂", floor: 1, note: "丰俭由人"),
        CanteenStall(id: "c2-1-2", name: "猪脚烧腊饭", canteen: "第二食堂", floor: 1, note: "港式烧腊"),
        CanteenStall(id: "c2-1-3", name: "柳州螺蛳粉", canteen: "第二食堂", floor: 1, note: "酸辣臭香"),
        CanteenStall(id: "c2-1-4", name: "锡纸花甲粉", canteen: "第二食堂", floor: 1, note: "锡纸汤粉"),
        CanteenStall(id: "c2-1-5", name: "烤肉拌饭", canteen: "第二食堂", floor: 1, note: "脆皮/五花"),
        CanteenStall(id: "c2-1-6", name: "基本伙家常菜", canteen: "第二食堂", floor: 1, note: "实惠套餐"),
        // 第二食堂 2F
        CanteenStall(id: "c2-2-1", name: "兰州牛肉面", canteen: "第二食堂", floor: 2, note: "清真"),
        CanteenStall(id: "c2-2-2", name: "新疆大盘鸡拌面", canteen: "第二食堂", floor: 2, note: "清真 / 份足"),
        CanteenStall(id: "c2-2-3", name: "牛肉盖饭烩面", canteen: "第二食堂", floor: 2, note: "清真"),
        CanteenStall(id: "c2-2-4", name: "泡馍肉夹馍", canteen: "第二食堂", floor: 2, note: "清真 / 西北"),
        CanteenStall(id: "c2-2-5", name: "清真麻辣烫", canteen: "第二食堂", floor: 2, note: "清真"),
        CanteenStall(id: "c2-2-6", name: "清真基本伙", canteen: "第二食堂", floor: 2, note: "清真"),
        // 第二食堂 3F
        CanteenStall(id: "c2-3-1", name: "烤鱼酸菜鱼", canteen: "第二食堂", floor: 3, note: "下饭硬菜"),
        CanteenStall(id: "c2-3-2", name: "石锅拌饭", canteen: "第二食堂", floor: 3, note: "韩式石锅"),
        CanteenStall(id: "c2-3-3", name: "木桶饭锅包肉", canteen: "第二食堂", floor: 3, note: "东北口味"),
        CanteenStall(id: "c2-3-4", name: "瓦罐煨汤", canteen: "第二食堂", floor: 3, note: "清淡暖胃"),
        // 第二食堂 4F
        CanteenStall(id: "c2-4-1", name: "55号小碗菜", canteen: "第二食堂", floor: 4, note: "55号餐厅"),
        CanteenStall(id: "c2-4-2", name: "铁板牛排简餐", canteen: "第二食堂", floor: 4, note: "55号餐厅")
    ]
}

// MARK: - Toolbox Models

struct StudySession: Identifiable, Codable, Equatable {
    var id: String = UUID().uuidString
    var subject: String
    var note: String
    var minutes: Int
    var dateString: String // yyyy-MM-dd
    var timestamp: TimeInterval = Date().timeIntervalSince1970
}

struct HabitItem: Identifiable, Codable, Equatable {
    var id: String = UUID().uuidString
    var name: String
    var targetPerDay: Int
    var completedDates: [String] // yyyy-MM-dd

    func isDone(on dateString: String) -> Bool {
        completedDates.contains(dateString)
    }

    var currentStreak: Int {
        let cal = Calendar.current
        let fmt = WeekUtils.dayFormatter
        let doneSet = Set(completedDates)
        var streak = 0
        var cursor = Date()
        if !doneSet.contains(fmt.string(from: cursor)) {
            if let yesterday = cal.date(byAdding: .day, value: -1, to: cursor) {
                cursor = yesterday
            }
        }
        while doneSet.contains(fmt.string(from: cursor)) {
            streak += 1
            guard let prev = cal.date(byAdding: .day, value: -1, to: cursor) else { break }
            cursor = prev
        }
        return streak
    }
}

struct DdlItem: Identifiable, Codable, Equatable {
    var id: String = UUID().uuidString
    var title: String
    var dateString: String // yyyy-MM-dd
    var category: String

    func daysRemaining(from today: Date = Date()) -> Int {
        let fmt = WeekUtils.dayFormatter
        guard let target = fmt.date(from: dateString) else { return 0 }
        let startToday = Calendar.current.startOfDay(for: today)
        let startTarget = Calendar.current.startOfDay(for: target)
        return Calendar.current.dateComponents([.day], from: startToday, to: startTarget).day ?? 0
    }
}

struct LedgerEntry: Identifiable, Codable, Equatable {
    var id: String = UUID().uuidString
    var isIncome: Bool
    var amount: Double
    var category: String
    var note: String
    var dateString: String // yyyy-MM-dd
    var timestamp: TimeInterval = Date().timeIntervalSince1970
}

struct AppReleaseInfo: Equatable {
    let versionName: String
    let versionCode: Int
    let ipaUrl: String
    let apkUrl: String
    let htmlUrl: String
    let changelog: String
    let publishedAt: String
    let fileSizeBytes: Int64
}

// MARK: - Week, Merge & Grade Utilities

enum WeekUtils {
    static let dayLabels: [Int: String] = [
        1: "一", 2: "二", 3: "三", 4: "四", 5: "五", 6: "六", 7: "日"
    ]

    static let sectionStartTimes: [String] = [
        "08:00", "08:50", "09:50", "10:40", "11:30", "13:30", "14:20",
        "15:20", "16:10", "18:30", "19:20", "20:10", "21:00"
    ]

    static let sectionEndTimes: [String] = [
        "08:50", "09:50", "10:40", "11:30", "12:20", "14:20", "15:20",
        "16:10", "17:00", "19:20", "20:10", "21:00", "21:50"
    ]

    static let dayFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "yyyy-MM-dd"
        f.locale = Locale(identifier: "en_US_POSIX")
        return f
    }()

    static let monthFormatter: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "yyyy-MM"
        f.locale = Locale(identifier: "en_US_POSIX")
        return f
    }()

    static func todayString(_ date: Date = Date()) -> String {
        dayFormatter.string(from: date)
    }

    static func cleanString(_ value: Any?) -> String {
        guard let v = value, !(v is NSNull) else { return "" }
        let s = String(describing: v).trimmingCharacters(in: .whitespacesAndNewlines)
        return s.caseInsensitiveCompare("null") == .orderedSame ? "" : s
    }

    static func scheduleWeekText(bitmap: String) -> String {
        var ranges: [String] = []
        let chars = Array(bitmap)
        var i = 0
        while i < chars.count {
            if chars[i] != "1" {
                i += 1
                continue
            }
            let start = i + 1
            while i < chars.count && chars[i] == "1" {
                i += 1
            }
            ranges.append(start == i ? "\(start)" : "\(start)-\(i)")
        }
        return ranges.joined(separator: ",")
    }

    static func parseWeeks(_ weekText: String) -> Set<Int> {
        let trimmed = weekText.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return [] }
        let isOddOnly = trimmed.contains("单")
        let isEvenOnly = trimmed.contains("双")
        let cleaned = trimmed
            .replacingOccurrences(of: "(单周)", with: "")
            .replacingOccurrences(of: "(单)", with: "")
            .replacingOccurrences(of: "（单周）", with: "")
            .replacingOccurrences(of: "（单）", with: "")
            .replacingOccurrences(of: "(双周)", with: "")
            .replacingOccurrences(of: "(双)", with: "")
            .replacingOccurrences(of: "（双周）", with: "")
            .replacingOccurrences(of: "（双）", with: "")
            .replacingOccurrences(of: "第", with: "")
            .replacingOccurrences(of: "周", with: "")
            .replacingOccurrences(of: "，", with: ",")
        var weeks: Set<Int> = []
        for seg in cleaned.split(separator: ",") {
            let s = seg.trimmingCharacters(in: .whitespaces)
            if s.contains("-") {
                let parts = s.split(separator: "-")
                if parts.count == 2,
                   let start = Int(parts[0].trimmingCharacters(in: .whitespaces)),
                   let end = Int(parts[1].trimmingCharacters(in: .whitespaces)),
                   start <= end {
                    for w in start...end { weeks.insert(w) }
                }
            } else if let single = Int(s) {
                weeks.insert(single)
            }
        }
        if isOddOnly { return weeks.filter { $0 % 2 == 1 } }
        if isEvenOnly { return weeks.filter { $0 % 2 == 0 } }
        return weeks
    }

    static func isCourse(_ course: Course, inWeek week: Int) -> Bool {
        parseWeeks(course.week).contains(week)
    }

    static func formatWeekNumbers(_ weeks: [Int]) -> String {
        let sorted = Array(Set(weeks.filter { $0 > 0 })).sorted()
        guard let first = sorted.first else { return "" }
        var ranges: [String] = []
        var start = first
        var prev = first
        for i in 1..<sorted.count {
            let cur = sorted[i]
            if cur == prev + 1 {
                prev = cur
            } else {
                ranges.append(start == prev ? "\(start)" : "\(start)-\(prev)")
                start = cur
                prev = cur
            }
        }
        ranges.append(start == prev ? "\(start)" : "\(start)-\(prev)")
        return ranges.joined(separator: ",")
    }

    static func extractTeacherName(_ raw: String) -> String {
        let trimmedRaw = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmedRaw.isEmpty { return "" }

        let semiParts = trimmedRaw.components(separatedBy: CharacterSet(charactersIn: ";；"))
        var segments: [String] = []
        for semi in semiParts {
            for part in semi.components(separatedBy: "/") {
                let t = part.trimmingCharacters(in: .whitespaces)
                if let idx = t.lastIndex(of: "周"), idx < t.index(before: t.endIndex) {
                    let after = String(t[t.index(after: idx)...]).trimmingCharacters(in: .whitespaces)
                    if !after.isEmpty && !after.hasPrefix("[") && !after.hasPrefix("]") && !after.hasPrefix(")") {
                        segments.append(String(t[...idx]))
                        segments.append(after)
                        continue
                    }
                }
                segments.append(t)
            }
        }

        let regexBracket = try? NSRegularExpression(pattern: "\\[[^\\]]*\\]")
        let regexOddEven = try? NSRegularExpression(pattern: "[（(]\\s*(单周?|双周?)\\s*[）)]")
        let regexWeekOnly = try? NSRegularExpression(pattern: "^\\d+.*周?$")

        var seen: Set<String> = []
        var result: [String] = []
        for seg in segments {
            var s = seg.trimmingCharacters(in: .whitespaces)
            if let r = regexBracket {
                s = r.stringByReplacingMatches(in: s, range: NSRange(s.startIndex..., in: s), withTemplate: "")
            }
            if let r = regexOddEven {
                s = r.stringByReplacingMatches(in: s, range: NSRange(s.startIndex..., in: s), withTemplate: "")
            }
            s = s.trimmingCharacters(in: .whitespaces)
            guard !s.isEmpty else { continue }
            if let r = regexWeekOnly, r.firstMatch(in: s, range: NSRange(s.startIndex..., in: s)) != nil {
                continue
            }
            if seen.insert(s).inserted {
                result.append(s)
            }
        }
        return result.joined(separator: ", ")
    }

    private struct SlotKey: Hashable {
        let name: String
        let code: String
        let credit: String
        let teacher: String
        let classroom: String
        let campus: String
        let dayOfWeek: Int
        let beginSection: Int
        let endSection: Int
        let beginTime: String
        let endTime: String
    }

    static func mergeWeeklyAndSemesterCourses(
        semester: [Course],
        weeklyByWeek: [Int: [Course]],
        failedWeeks: Set<Int> = []
    ) -> [Course] {
        guard !weeklyByWeek.isEmpty else { return semester }

        var metaByCode: [String: Course] = [:]
        var metaByName: [String: Course] = [:]
        for c in semester {
            if !c.code.isEmpty && metaByCode[c.code] == nil { metaByCode[c.code] = c }
            if !c.name.isEmpty && metaByName[c.name] == nil { metaByName[c.name] = c }
        }

        var weeksBySlot: [SlotKey: Set<Int>] = [:]
        for (weekNum, list) in weeklyByWeek where weekNum > 0 {
            for c in list {
                let meta = metaByCode[c.code] ?? metaByName[c.name]
                let key = SlotKey(
                    name: c.name,
                    code: c.code.isEmpty ? (meta?.code ?? "") : c.code,
                    credit: c.credit.isEmpty ? (meta?.credit ?? "") : c.credit,
                    teacher: c.teacher,
                    classroom: c.classroom,
                    campus: c.campus,
                    dayOfWeek: c.dayOfWeek,
                    beginSection: c.beginSection,
                    endSection: c.endSection,
                    beginTime: c.beginTime,
                    endTime: c.endTime
                )
                weeksBySlot[key, default: []].insert(weekNum)
            }
        }

        var semesterWeeks: Set<Int> = []
        for c in semester { semesterWeeks.formUnion(parseWeeks(c.week)) }
        let fallbackWeeks = failedWeeks.union(semesterWeeks).subtracting(weeklyByWeek.keys)
        for w in fallbackWeeks where w > 0 {
            for c in semester where parseWeeks(c.week).contains(w) {
                let key = SlotKey(
                    name: c.name, code: c.code, credit: c.credit, teacher: c.teacher,
                    classroom: c.classroom, campus: c.campus, dayOfWeek: c.dayOfWeek,
                    beginSection: c.beginSection, endSection: c.endSection,
                    beginTime: c.beginTime, endTime: c.endTime
                )
                weeksBySlot[key, default: []].insert(w)
            }
        }

        return weeksBySlot.map { (key, weeks) in
            Course(
                name: key.name,
                code: key.code,
                credit: key.credit,
                teacher: key.teacher,
                classroom: key.classroom,
                campus: key.campus,
                week: formatWeekNumbers(Array(weeks)),
                dayOfWeek: key.dayOfWeek,
                beginSection: key.beginSection,
                endSection: key.endSection,
                beginTime: key.beginTime,
                endTime: key.endTime
            )
        }.sorted { a, b in
            if a.dayOfWeek != b.dayOfWeek { return a.dayOfWeek < b.dayOfWeek }
            if a.beginSection != b.beginSection { return a.beginSection < b.beginSection }
            if a.endSection != b.endSection { return a.endSection < b.endSection }
            if a.name != b.name { return a.name < b.name }
            return a.week < b.week
        }
    }

    static func resolveCurrentWeek(termWeeks: [Int: TermWeek], now: Date = Date()) -> Int {
        let today = Calendar.current.startOfDay(for: now)
        for (weekNum, info) in termWeeks.sorted(by: { $0.key < $1.key }) {
            let startStr = String(info.startDate.prefix(10))
            let endStr = String(info.endDate.prefix(10))
            if let s = dayFormatter.date(from: startStr),
               let e = dayFormatter.date(from: endStr),
               today >= s && today <= e {
                return weekNum
            }
        }
        return termWeeks.keys.min() ?? 1
    }

    static func isoWeekday(for date: Date = Date()) -> Int {
        let w = Calendar.current.component(.weekday, from: date)
        return w == 1 ? 7 : (w - 1)
    }

    static func computeGpaSummary(items: [GradeItem]) -> GradesSummary {
        var gpaCredits = 0.0
        var weightedJd = 0.0
        var weightedScore = 0.0
        var earned = 0.0
        for item in items {
            if item.isPassed { earned += item.credit }
            if item.countsInGpa && item.credit > 0 {
                gpaCredits += item.credit
                weightedJd += item.gradePoint * item.credit
                if item.scoreValue >= 0 {
                    weightedScore += item.scoreValue * item.credit
                }
            }
        }
        let gpa = gpaCredits > 0 ? weightedJd / gpaCredits : 0.0
        let avg = gpaCredits > 0 ? weightedScore / gpaCredits : 0.0
        return GradesSummary(
            weightedGPA: gpa,
            averageScore: avg,
            totalCredits: gpaCredits,
            earnedCredits: earned,
            count: items.count
        )
    }

    static func bistuLinearGradePoint(score: Double) -> Double {
        if score < 60 { return 0.0 }
        return min(5.0, max(1.0, (score - 50.0) / 10.0))
    }

    static func parseScoreValue(_ scoreText: String) -> Double {
        let s = scoreText.trimmingCharacters(in: .whitespacesAndNewlines)
        if let n = Double(s) { return n }
        switch s {
        case "优秀", "优": return 95.0
        case "良好", "良": return 85.0
        case "中等", "中": return 75.0
        case "及格": return 65.0
        case "不及格", "不合格", "未通过", "缺考", "旷考", "作弊": return 0.0
        default: return -1.0
        }
    }

    static func parseOpenId(from raw: String) -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return "" }
        if let url = URL(string: trimmed), let comps = URLComponents(url: url, resolvingAgainstBaseURL: false) {
            if let q = comps.queryItems?.first(where: { $0.name.lowercased() == "openid" })?.value, !q.isEmpty {
                return q
            }
            if let frag = comps.fragment, let idx = frag.range(of: "?") {
                let queryStr = String(frag[idx.upperBound...])
                if let fComps = URLComponents(string: "https://dummy?" + queryStr),
                   let q = fComps.queryItems?.first(where: { $0.name.lowercased() == "openid" })?.value,
                   !q.isEmpty {
                    return q
                }
            }
        }
        return trimmed
    }

    static func compareSemVer(_ a: String, _ b: String) -> Int {
        func parts(_ v: String) -> [Int] {
            var s = v.trimmingCharacters(in: .whitespaces)
            if s.hasPrefix("v") || s.hasPrefix("V") { s.removeFirst() }
            let clean = s.components(separatedBy: "-")[0].components(separatedBy: "+")[0]
            return clean.split(separator: ".").map { Int($0) ?? 0 }
        }
        let pa = parts(a)
        let pb = parts(b)
        let n = max(pa.count, pb.count)
        for i in 0..<n {
            let va = i < pa.count ? pa[i] : 0
            let vb = i < pb.count ? pb[i] : 0
            if va != vb { return va < vb ? -1 : 1 }
        }
        return 0
    }
}
