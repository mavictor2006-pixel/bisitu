import Foundation

// MARK: - Schedule Service (Semester + Concurrent Weekly Merge)

enum ScheduleService {
    private static let base = "https://jwxt.bistu.edu.cn/jwapp"

    static func fetchTermList(session: BistuSession = .shared) async throws -> [TermOption] {
        let text = try await session.get(urlString: "\(base)/sys/homeapp/api/home/kb/xnxq.do")
        guard let data = text.data(using: .utf8),
              let root = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let arr = root["datas"] as? [[String: Any]] else {
            return []
        }
        return arr.compactMap { item in
            let code = WeekUtils.cleanString(item["itemCode"])
            let name = WeekUtils.cleanString(item["itemName"])
            guard !code.isEmpty else { return nil }
            return TermOption(termCode: code, termName: name.isEmpty ? code : name)
        }
    }

    static func fetchSchedule(termCode: String? = nil, session: BistuSession = .shared) async throws -> ScheduleData {
        let actualCode: String
        let actualName: String

        if let specified = termCode, !specified.isEmpty {
            actualCode = specified
            let terms = (try? await fetchTermList(session: session)) ?? []
            actualName = terms.first(where: { $0.termCode == specified })?.termName ?? "\(specified) 学期"
        } else {
            let termText = try await session.postForm(
                urlString: "\(base)/sys/jwpubapp/modules/gg/cxmrxnxq.do",
                form: ["CSDM": "SYS", "ZCSDM": "DQXNXQDM", "SFSY": "1"]
            )
            guard let termData = termText.data(using: .utf8),
                  let root = try JSONSerialization.jsonObject(with: termData) as? [String: Any],
                  let datas = root["datas"] as? [String: Any],
                  let cx = datas["cxmrxnxq"] as? [String: Any],
                  let rows = cx["rows"] as? [[String: Any]],
                  let first = rows.first else {
                throw NSError(domain: "ScheduleService", code: -1, userInfo: [NSLocalizedDescriptionKey: "登录已过期或教务返回异常，请重新登录"])
            }
            actualCode = WeekUtils.cleanString(first["XNXQDM"])
            actualName = WeekUtils.cleanString(first["XNXQMC"])
        }

        // Teaching weeks date mapping
        var termWeeks: [Int: TermWeek] = [:]
        if let weeksText = try? await session.postForm(
            urlString: "\(base)/sys/kbbpapp/api/schoolCalendar/getTermWeeks.do",
            form: ["XNXQDM": actualCode]
        ),
           let wData = weeksText.data(using: .utf8),
           let wRoot = try? JSONSerialization.jsonObject(with: wData) as? [String: Any],
           let wDatas = wRoot["datas"] as? [String: Any],
           let arr = wDatas["getTermWeeks"] as? [[String: Any]] {
            for item in arr {
                let num = (item["serialNumber"] as? NSNumber)?.intValue ?? 0
                if num > 0 {
                    termWeeks[num] = TermWeek(
                        weekNumber: num,
                        startDate: WeekUtils.cleanString(item["startDate"]),
                        endDate: WeekUtils.cleanString(item["endDate"])
                    )
                }
            }
        }

        // Campus codes
        let campusText = try await session.get(
            urlString: "\(base)/sys/homeapp/api/home/student/getMyScheduledCampus.do?termCode=\(actualCode)"
        )
        guard let cData = campusText.data(using: .utf8),
              let cRoot = try JSONSerialization.jsonObject(with: cData) as? [String: Any],
              WeekUtils.cleanString(cRoot["code"]) == "0",
              let cArr = cRoot["datas"] as? [[String: Any]] else {
            throw NSError(domain: "ScheduleService", code: -2, userInfo: [NSLocalizedDescriptionKey: "获取课表校区失败，请重新登录"])
        }
        let campusCodes = Array(Set(cArr.compactMap { item -> String? in
            let id = WeekUtils.cleanString(item["id"])
            return id.isEmpty ? nil : id
        }))

        // Semester courses
        var semesterCourses: [Course] = []
        for campus in campusCodes {
            let list = try await fetchCourses(termCode: actualCode, campusCode: campus, weekNumber: nil, session: session)
            semesterCourses.append(contentsOf: list)
        }

        // Weekly courses (authoritative override for 调课/停课/补课/分周换教室)
        let mergedCourses: [Course]
        if !termWeeks.isEmpty && !campusCodes.isEmpty {
            let sortedWeeks = termWeeks.keys.sorted()
            let (weeklyMap, failedWeeks) = await fetchAllWeeks(
                termCode: actualCode,
                campusCodes: campusCodes,
                weeks: sortedWeeks,
                session: session
            )
            mergedCourses = WeekUtils.mergeWeeklyAndSemesterCourses(
                semester: semesterCourses,
                weeklyByWeek: weeklyMap,
                failedWeeks: failedWeeks
            )
        } else {
            mergedCourses = semesterCourses
        }

        return ScheduleData(
            termCode: actualCode,
            termName: actualName,
            courses: mergedCourses,
            termWeeks: termWeeks
        )
    }

    private static func fetchAllWeeks(
        termCode: String,
        campusCodes: [String],
        weeks: [Int],
        session: BistuSession
    ) async -> ([Int: [Course]], Set<Int>) {
        var weeklyByWeek: [Int: [Course]] = [:]
        var failedWeeks: Set<Int> = []
        await withTaskGroup(of: (Int, [Course]?).self) { group in
            for w in weeks {
                group.addTask {
                    do {
                        var combined: [Course] = []
                        for campus in campusCodes {
                            let part = try await fetchCourses(
                                termCode: termCode,
                                campusCode: campus,
                                weekNumber: w,
                                session: session
                            )
                            combined.append(contentsOf: part)
                        }
                        return (w, combined)
                    } catch {
                        return (w, nil)
                    }
                }
            }
            for await (w, courses) in group {
                if let list = courses {
                    weeklyByWeek[w] = list
                } else {
                    failedWeeks.insert(w)
                }
            }
        }
        return (weeklyByWeek, failedWeeks)
    }

    private static func fetchCourses(
        termCode: String,
        campusCode: String,
        weekNumber: Int?,
        session: BistuSession
    ) async throws -> [Course] {
        var form: [String: String] = ["XNXQDM": termCode, "XQDM": campusCode]
        if let w = weekNumber { form["ZC"] = String(w) }
        let text = try await session.postForm(
            urlString: "\(base)/sys/kbapp/api/wdkbcx/getMyScheduleDetail.do",
            form: form
        )
        guard let data = text.data(using: .utf8),
              let root = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              WeekUtils.cleanString(root["code"]) == "0" else {
            throw NSError(domain: "ScheduleService", code: -3, userInfo: [NSLocalizedDescriptionKey: "课表接口返回异常"])
        }
        let detail = (root["datas"] as? [String: Any])?["getMyScheduleDetail"] as? [String: Any]
        let list = detail?["arrangedList"] as? [[String: Any]] ?? []
        return list.map { obj in
            let rawWT = WeekUtils.cleanString(obj["weeksAndTeachers"])
            let weekStr: String
            if let w = weekNumber {
                weekStr = String(w)
            } else {
                weekStr = WeekUtils.scheduleWeekText(bitmap: WeekUtils.cleanString(obj["week"]))
            }
            return Course(
                name: WeekUtils.cleanString(obj["courseName"]),
                code: WeekUtils.cleanString(obj["courseCode"]),
                credit: WeekUtils.cleanString(obj["credit"]),
                teacher: WeekUtils.extractTeacherName(rawWT),
                classroom: WeekUtils.cleanString(obj["placeName"]),
                campus: WeekUtils.cleanString(obj["campusName"]),
                week: weekStr,
                dayOfWeek: (obj["dayOfWeek"] as? NSNumber)?.intValue ?? 0,
                beginSection: (obj["beginSection"] as? NSNumber)?.intValue ?? 0,
                endSection: (obj["endSection"] as? NSNumber)?.intValue ?? 0,
                beginTime: WeekUtils.cleanString(obj["beginTime"]),
                endTime: WeekUtils.cleanString(obj["endTime"])
            )
        }
    }
}

// MARK: - Grade Service (Official BISTU 5.0 GPA)

enum GradeService {
    private static let base = "https://jwxt.bistu.edu.cn/jwapp"

    static func fetchGrades(termCode: String, session: BistuSession = .shared) async throws -> [GradeItem] {
        // 1. Official cjzhcxapp query (exact JD)
        _ = try? await session.get(urlString: "\(base)/sys/cjzhcxapp/*default/index.do")
        if let text = try? await session.postForm(
            urlString: "\(base)/sys/cjzhcxapp/modules/wdcj/cxwdcj.do",
            form: ["XNXQDM": termCode, "pageSize": "200", "pageNumber": "1"]
        ),
           let items = parseOfficial(text, termCode: termCode),
           !items.isEmpty {
            return items
        }

        // 2. Fallback to homeapp scores.do
        let fallbackText = try await session.get(
            urlString: "\(base)/sys/homeapp/api/home/student/scores.do?termCode=\(termCode)",
            headers: ["X-Requested-With": "XMLHttpRequest"]
        )
        return parseFallback(fallbackText, termCode: termCode)
    }

    private static func parseOfficial(_ jsonText: String, termCode: String) -> [GradeItem]? {
        guard let data = jsonText.data(using: .utf8),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              WeekUtils.cleanString(root["code"]) == "0",
              let datas = root["datas"] as? [String: Any],
              let cx = datas["cxwdcj"] as? [String: Any],
              let rows = cx["rows"] as? [[String: Any]] else {
            return nil
        }
        return rows.map { row in
            let scoreText = {
                let s = WeekUtils.cleanString(row["XSZCJ"])
                return s.isEmpty ? WeekUtils.cleanString(row["ZCJ"]) : s
            }()
            let scoreVal = WeekUtils.parseScoreValue(scoreText)
            let credit = Double(WeekUtils.cleanString(row["XF"])) ?? 0.0
            let jdStr = WeekUtils.cleanString(row["JD"])
            let sfjg = WeekUtils.cleanString(row["SFJG"])
            let isPassed: Bool
            if sfjg == "1" {
                isPassed = true
            } else if sfjg == "0" {
                isPassed = false
            } else {
                isPassed = scoreVal >= 60 || ["合格", "通过", "免修", "优", "优秀", "良", "良好", "中", "中等", "及格"].contains(scoreText)
            }
            let gp = Double(jdStr) ?? (scoreVal >= 0 ? WeekUtils.bistuLinearGradePoint(score: scoreVal) : 0.0)
            let countsInGpa = !jdStr.isEmpty || scoreVal >= 0
            return GradeItem(
                termCode: termCode,
                courseName: WeekUtils.cleanString(row["KCM"]),
                courseCode: WeekUtils.cleanString(row["KCH"]),
                credit: credit,
                scoreText: scoreText,
                scoreValue: scoreVal,
                gradePoint: gp,
                isPassed: isPassed,
                countsInGpa: countsInGpa,
                courseNature: WeekUtils.cleanString(row["KCXZDM_DISPLAY"])
            )
        }
    }

    private static func parseFallback(_ jsonText: String, termCode: String) -> [GradeItem] {
        guard let data = jsonText.data(using: .utf8),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let rows = root["datas"] as? [[String: Any]] else {
            return []
        }
        return rows.map { row in
            let scoreText = WeekUtils.cleanString(row["score"])
            let scoreVal = WeekUtils.parseScoreValue(scoreText)
            let credit = Double(WeekUtils.cleanString(row["credit"])) ?? 0.0
            let passed = scoreVal >= 60 || ["合格", "通过", "免修"].contains(scoreText)
            let gp = scoreVal >= 0 ? WeekUtils.bistuLinearGradePoint(score: scoreVal) : 0.0
            return GradeItem(
                termCode: termCode,
                courseName: WeekUtils.cleanString(row["courseName"]),
                courseCode: WeekUtils.cleanString(row["courseCode"]),
                credit: credit,
                scoreText: scoreText,
                scoreValue: scoreVal,
                gradePoint: gp,
                isPassed: passed,
                countsInGpa: scoreVal >= 0,
                courseNature: WeekUtils.cleanString(row["courseType"])
            )
        }
    }
}

// MARK: - Exam Service

enum ExamService {
    private static let base = "https://jwxt.bistu.edu.cn/jwapp"

    static func fetchExams(termCode: String, session: BistuSession = .shared) async throws -> [ExamItem] {
        _ = try? await session.get(urlString: "\(base)/sys/wdkwapp/*default/index.do?THEME=indigo&EMAP_LANG=zh&forceApp=wdkwapp")
        let text = try await session.postForm(
            urlString: "\(base)/sys/wdkwapp/api/wdks/queryMyExamArrangeMent.do",
            form: ["XNXQDM": termCode]
        )
        guard let data = text.data(using: .utf8),
              let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return []
        }
        var rows: [[String: Any]] = []
        if let datas = root["datas"] as? [String: Any] {
            for (_, v) in datas {
                if let sub = v as? [String: Any] {
                    for key in ["rows", "arrangedList", "arranged", "list"] {
                        if let arr = sub[key] as? [[String: Any]] {
                            rows.append(contentsOf: arr)
                        }
                    }
                }
            }
        }
        return rows.map { r in
            let name = firstNonEmpty(r, keys: ["KCM", "courseName", "kcm"])
            let date = firstNonEmpty(r, keys: ["KSRQ", "examDate", "ksrq"])
            let time = firstNonEmpty(r, keys: ["KSSJ", "examTime", "kssj", "KSSJMS"])
            let loc = firstNonEmpty(r, keys: ["JASMC", "placeName", "KSDD", "ksdd"])
            let seat = firstNonEmpty(r, keys: ["ZWH", "seatNumber", "zwh"])
            let type = firstNonEmpty(r, keys: ["KSLXDM_DISPLAY", "examType", "KSLX"])
            let campus = firstNonEmpty(r, keys: ["XXXQDM_DISPLAY", "campusName", "XQMC"])
            return ExamItem(courseName: name, examDate: date, examTime: time, location: loc, seatNumber: seat, examType: type, campus: campus)
        }.filter { !$0.courseName.isEmpty }
    }

    private static func firstNonEmpty(_ dict: [String: Any], keys: [String]) -> String {
        for k in keys {
            let s = WeekUtils.cleanString(dict[k])
            if !s.isEmpty { return s }
        }
        return ""
    }
}

// MARK: - GitHub Release Update Service

enum UpdateService {
    static let repoURL = "https://github.com/mavictor2006-pixel/bisitu"
    static let latestReleaseAPI = "https://api.github.com/repos/mavictor2006-pixel/bisitu/releases/latest"

    static func checkLatestRelease() async throws -> AppReleaseInfo {
        guard let url = URL(string: latestReleaseAPI) else {
            throw NSError(domain: "UpdateService", code: -1, userInfo: [NSLocalizedDescriptionKey: "无效的更新地址"])
        }
        var req = URLRequest(url: url)
        req.setValue("BiSiTu-Updater/1.1 (iOS)", forHTTPHeaderField: "User-Agent")
        req.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
        let (data, resp) = try await URLSession.shared.data(for: req)
        if let http = resp as? HTTPURLResponse, http.statusCode != 200 {
            throw NSError(domain: "UpdateService", code: http.statusCode, userInfo: [NSLocalizedDescriptionKey: "检查更新失败（HTTP \(http.statusCode)）"])
        }
        guard let obj = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw NSError(domain: "UpdateService", code: -2, userInfo: [NSLocalizedDescriptionKey: "无法解析版本响应"])
        }
        let tag = WeekUtils.cleanString(obj["tag_name"])
        var versionName = tag.isEmpty ? WeekUtils.cleanString(obj["name"]) : tag
        if versionName.hasPrefix("v") || versionName.hasPrefix("V") { versionName.removeFirst() }

        let body = WeekUtils.cleanString(obj["body"])
        var versionCode = 0
        if let regex = try? NSRegularExpression(pattern: "versionCode\\s*[:=]\\s*(\\d+)", options: .caseInsensitive),
           let match = regex.firstMatch(in: body, range: NSRange(body.startIndex..., in: body)),
           let range = Range(match.range(at: 1), in: body) {
            versionCode = Int(body[range]) ?? 0
        }

        var ipaUrl = ""
        var apkUrl = ""
        var size: Int64 = 0
        if let assets = obj["assets"] as? [[String: Any]] {
            for asset in assets {
                let name = WeekUtils.cleanString(asset["name"]).lowercased()
                let dl = WeekUtils.cleanString(asset["browser_download_url"])
                let sz = (asset["size"] as? NSNumber)?.int64Value ?? 0
                if name.hasSuffix(".ipa") {
                    ipaUrl = dl
                    size = sz
                } else if name.hasSuffix(".apk") {
                    apkUrl = dl
                    if size == 0 { size = sz }
                }
            }
        }
        let htmlUrl = WeekUtils.cleanString(obj["html_url"])
        let publishedAt = String(WeekUtils.cleanString(obj["published_at"]).prefix(10))

        return AppReleaseInfo(
            versionName: versionName.isEmpty ? "latest" : versionName,
            versionCode: versionCode,
            ipaUrl: ipaUrl,
            apkUrl: apkUrl,
            htmlUrl: htmlUrl.isEmpty ? repoURL : htmlUrl,
            changelog: body,
            publishedAt: publishedAt,
            fileSizeBytes: size
        )
    }
}
