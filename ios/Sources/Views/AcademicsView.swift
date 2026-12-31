import SwiftUI

struct AcademicsView: View {
    @EnvironmentObject var store: AppStore
    @State private var segment = 0
    @State private var whatIfDeltas: [String: Double] = [:]

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                Picker("学业视图", selection: $segment) {
                    Text("成绩 & GPA").tag(0)
                    Text("考试安排").tag(1)
                    Text("二课学工").tag(2)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16)
                .padding(.vertical, 8)

                if segment == 0 {
                    gradesSection
                } else if segment == 1 {
                    examsSection
                } else {
                    SecondClassWebView()
                }
            }
            .background(BiSiTuColors.canvas.ignoresSafeArea())
            .navigationTitle("学业")
            .navigationBarTitleDisplayMode(.inline)
        }
    }

    private var adjustedGrades: [GradeItem] {
        store.grades.map { g in
            if let score = whatIfDeltas[g.id] {
                return GradeItem(
                    termCode: g.termCode,
                    courseName: g.courseName,
                    courseCode: g.courseCode,
                    credit: g.credit,
                    scoreText: String(format: "%.0f", score),
                    scoreValue: score,
                    gradePoint: WeekUtils.bistuLinearGradePoint(score: score),
                    isPassed: score >= 60,
                    countsInGpa: true,
                    courseNature: g.courseNature
                )
            }
            return g
        }
    }

    private var gradesSection: some View {
        let baseSummary = WeekUtils.computeGpaSummary(items: store.grades)
        let simSummary = WeekUtils.computeGpaSummary(items: adjustedGrades)
        return List {
            Section {
                HStack(spacing: 12) {
                    statBox(title: "加权绩点", value: String(format: "%.2f", simSummary.weightedGPA), accent: BiSiTuColors.teal)
                    statBox(title: "加权均分", value: String(format: "%.1f", simSummary.averageScore), accent: BiSiTuColors.apricot)
                    statBox(title: "已获学分", value: String(format: "%.1f", simSummary.earnedCredits), accent: .blue)
                }
                if !whatIfDeltas.isEmpty {
                    HStack {
                        Text(String(format: "沙盘模拟中（原始 %.2f → %.2f）", baseSummary.weightedGPA, simSummary.weightedGPA))
                            .font(.caption)
                            .foregroundColor(BiSiTuColors.apricot)
                        Spacer()
                        Button("重置") { whatIfDeltas.removeAll() }
                            .font(.caption.weight(.semibold))
                    }
                }
            }

            Section(header: Text("成绩明细（北信科 5 分制 · 滑动体验 GPA 沙盘）")) {
                if store.grades.isEmpty {
                    Text("登录后同步官方「我的成绩」与精确单科绩点 JD")
                        .font(.subheadline)
                        .foregroundColor(.secondary)
                        .padding(.vertical, 8)
                } else {
                    ForEach(store.grades) { item in
                        let currentScore = whatIfDeltas[item.id] ?? max(0, item.scoreValue)
                        let displayGp = whatIfDeltas[item.id].map { WeekUtils.bistuLinearGradePoint(score: $0) } ?? item.gradePoint
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(item.courseName)
                                        .font(.subheadline.weight(.semibold))
                                    Text("\(String(format: "%.1f", item.credit)) 学分 · \(item.courseNature.isEmpty ? "课程" : item.courseNature)")
                                        .font(.caption2)
                                        .foregroundColor(.secondary)
                                }
                                Spacer()
                                VStack(alignment: .trailing, spacing: 2) {
                                    Text(whatIfDeltas[item.id] != nil ? String(format: "%.0f*", currentScore) : item.scoreText)
                                        .font(.headline.weight(.bold).monospacedDigit())
                                        .foregroundColor(item.isPassed ? BiSiTuColors.teal : .red)
                                    Text(item.countsInGpa ? String(format: "绩点 %.2f", displayGp) : "不计绩点")
                                        .font(.caption2.monospacedDigit())
                                        .foregroundColor(.secondary)
                                }
                            }
                            if item.countsInGpa && item.scoreValue >= 0 {
                                Slider(
                                    value: Binding(
                                        get: { currentScore },
                                        set: { whatIfDeltas[item.id] = $0 }
                                    ),
                                    in: 60...100,
                                    step: 1
                                )
                                .tint(BiSiTuColors.teal)
                            }
                        }
                        .padding(.vertical, 2)
                    }
                }
            }
        }
        .listStyle(.insetGrouped)
    }

    private func statBox(title: String, value: String, accent: Color) -> some View {
        VStack(spacing: 4) {
            Text(value)
                .font(.title2.weight(.bold).monospacedDigit())
                .foregroundColor(accent)
            Text(title)
                .font(.caption2)
                .foregroundColor(.secondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 8)
    }

    private var examsSection: some View {
        List {
            if store.exams.isEmpty {
                Text("暂无考试安排（登录同步后自动拉取教务考试信息）")
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                    .padding(.vertical, 8)
            } else {
                ForEach(store.exams.sorted { $0.examDate < $1.examDate }) { exam in
                    VStack(alignment: .leading, spacing: 4) {
                        HStack {
                            Text(exam.courseName)
                                .font(.headline)
                            Spacer()
                            if !exam.examType.isEmpty {
                                Text(exam.examType)
                                    .font(.caption2.weight(.semibold))
                                    .foregroundColor(BiSiTuColors.apricot)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 2)
                                    .background(BiSiTuColors.apricotSoft)
                                    .clipShape(Capsule())
                            }
                        }
                        Text("\(exam.examDate) \(exam.examTime)")
                            .font(.subheadline.monospacedDigit())
                            .foregroundColor(BiSiTuColors.teal)
                        HStack {
                            Text([exam.campus, exam.location].filter { !$0.isEmpty }.joined(separator: " · "))
                                .font(.caption)
                                .foregroundColor(.secondary)
                            Spacer()
                            if !exam.seatNumber.isEmpty {
                                Text("座位 \(exam.seatNumber)")
                                    .font(.caption.weight(.semibold))
                                    .foregroundColor(.primary)
                            }
                        }
                    }
                    .padding(.vertical, 4)
                }
            }
        }
        .listStyle(.insetGrouped)
    }
}

struct SecondClassWebView: View {
    @State private var mode = 0
    @State private var reloadToken = 0

    private var targetURL: String {
        mode == 0
            ? "https://ydxg.bistu.edu.cn/webApp/xuegong/index.html#/dmkj/baomingViews?type=hdbm"
            : "https://ydxg.bistu.edu.cn/webApp/xuegong/index.html#/dmkj/hdtjlist"
    }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Picker("数智学工", selection: $mode) {
                    Text("活动广场").tag(0)
                    Text("二课学分").tag(1)
                }
                .pickerStyle(.segmented)
                Button {
                    reloadToken += 1
                } label: {
                    Image(systemName: "arrow.clockwise")
                        .padding(6)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(BiSiTuColors.card)

            AuthenticatedWebView(urlString: targetURL, reloadToken: reloadToken)
        }
    }
}
