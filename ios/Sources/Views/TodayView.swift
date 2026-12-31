import SwiftUI

struct TodayView: View {
    @EnvironmentObject var store: AppStore
    @Binding var selectedTab: Int
    @State private var showLogin = false
    @State private var showFood = false
    @State private var showPay = false
    @State private var showSecondClass = false

    private var todayCourses: [Course] {
        let dow = WeekUtils.isoWeekday()
        let w = store.actualCurrentWeek
        return store.courses
            .filter { $0.dayOfWeek == dow && WeekUtils.isCourse($0, inWeek: w) }
            .sorted { $0.beginSection < $1.beginSection }
    }

    private var nextExam: ExamItem? {
        let today = WeekUtils.todayString()
        return store.exams
            .filter { !$0.examDate.isEmpty && String($0.examDate.prefix(10)) >= today }
            .sorted { $0.examDate < $1.examDate }
            .first
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    heroCard
                    bentoGrid
                    if let exam = nextExam {
                        examTicket(exam)
                    }
                    timelineSection
                }
                .padding(.horizontal, 16)
                .padding(.top, 8)
                .padding(.bottom, 28)
            }
            .background(BiSiTuColors.canvas.ignoresSafeArea())
            .navigationTitle("比斯兔")
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button {
                        if store.isLoggedIn {
                            Task { await store.refreshAll() }
                        } else {
                            showLogin = true
                        }
                    } label: {
                        if store.isRefreshing {
                            ProgressView().scaleEffect(0.8)
                        } else {
                            Image(systemName: store.isLoggedIn ? "arrow.clockwise" : "person.crop.circle")
                                .foregroundColor(BiSiTuColors.teal)
                        }
                    }
                }
            }
            .sheet(isPresented: $showLogin) {
                BistuSSOLoginSheet {
                    Task { await store.refreshAll() }
                }
            }
            .sheet(isPresented: $showFood) {
                NavigationStack { CanteenPickerView() }
            }
            .sheet(isPresented: $showPay) {
                NavigationStack { CampusPayView() }
            }
            .sheet(isPresented: $showSecondClass) {
                NavigationStack { SecondClassWebView() }
            }
        }
    }

    private var heroCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                BiSiTuLogoView(size: 38)
                VStack(alignment: .leading, spacing: 2) {
                    Text(store.schedule != nil ? "第 \(store.actualCurrentWeek) 周 · 星期\(WeekUtils.dayLabels[WeekUtils.isoWeekday()] ?? "一")" : "尚未同步课表")
                        .font(.caption.weight(.semibold))
                        .foregroundColor(.white.opacity(0.85))
                    Text(store.isLoggedIn ? (todayCourses.isEmpty ? "今日无课，自由安排" : "今日共 \(todayCourses.count) 节课程安排") : "登录北信科教务，一键开启双端体验")
                        .font(.headline.weight(.bold))
                        .foregroundColor(.white)
                }
                Spacer()
            }

            Text(CampusQuotes.dailyQuote())
                .font(.subheadline)
                .foregroundColor(.white.opacity(0.92))
                .lineLimit(2)

            if !store.isLoggedIn {
                Button {
                    showLogin = true
                } label: {
                    Text("统一身份认证登录")
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(BiSiTuColors.tealDeep)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)
                        .background(Color.white)
                        .clipShape(Capsule())
                }
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            LinearGradient(
                colors: [BiSiTuColors.heroStart, BiSiTuColors.heroEnd],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
        )
        .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
    }

    private var bentoGrid: some View {
        HStack(spacing: 12) {
            bentoTile(title: "校园付款码", subtitle: "免微信出示", icon: "qrcode", tint: BiSiTuColors.teal) {
                showPay = true
            }
            bentoTile(title: "二课学工", subtitle: "活动与学分", icon: "sparkles", tint: BiSiTuColors.apricot) {
                showSecondClass = true
            }
            bentoTile(title: "今天吃啥", subtitle: "一二食全收录", icon: "fork.knife", tint: .blue) {
                showFood = true
            }
            bentoTile(title: "百宝箱", subtitle: "自习/DDL/账本", icon: "shippingbox.fill", tint: .purple) {
                selectedTab = 3
            }
        }
    }

    private func bentoTile(title: String, subtitle: String, icon: String, tint: Color, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 6) {
                Image(systemName: icon)
                    .font(.system(size: 20, weight: .semibold))
                    .foregroundColor(tint)
                    .frame(width: 40, height: 40)
                    .background(tint.opacity(0.14))
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                Text(title)
                    .font(.caption.weight(.semibold))
                    .foregroundColor(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                Text(subtitle)
                    .font(.system(size: 9))
                    .foregroundColor(.secondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 10)
            .background(BiSiTuColors.card)
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        }
        .buttonStyle(.plain)
    }

    private func examTicket(_ exam: ExamItem) -> some View {
        let dateStr = String(exam.examDate.prefix(10))
        let daysLeft: Int = {
            guard let target = WeekUtils.dayFormatter.date(from: dateStr) else { return 0 }
            let start = Calendar.current.startOfDay(for: Date())
            return Calendar.current.dateComponents([.day], from: start, to: Calendar.current.startOfDay(for: target)).day ?? 0
        }()
        return Button { selectedTab = 2 } label: {
            HStack(spacing: 14) {
                VStack(spacing: 2) {
                    Text("\(max(0, daysLeft))")
                        .font(.title2.weight(.bold).monospacedDigit())
                        .foregroundColor(BiSiTuColors.apricot)
                    Text("天后")
                        .font(.caption2)
                        .foregroundColor(.secondary)
                }
                .frame(width: 56)
                Divider().frame(height: 40)
                VStack(alignment: .leading, spacing: 3) {
                    Text("下一场考试")
                        .font(.caption2.weight(.semibold))
                        .foregroundColor(BiSiTuColors.apricot)
                    Text(exam.courseName)
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(.primary)
                        .lineLimit(1)
                    Text("\(dateStr) \(exam.examTime) · \(exam.location)")
                        .font(.caption2)
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.caption)
                    .foregroundColor(.secondary)
            }
            .padding(14)
            .background(BiSiTuColors.card)
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
        .buttonStyle(.plain)
    }

    private var timelineSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("今日时间线")
                    .font(.headline.weight(.bold))
                Spacer()
                Button("查看完整课表 ›") {
                    selectedTab = 1
                }
                .font(.caption.weight(.semibold))
                .foregroundColor(BiSiTuColors.teal)
            }

            if todayCourses.isEmpty {
                VStack(spacing: 6) {
                    Image(systemName: "sun.max.fill")
                        .font(.title2)
                        .foregroundColor(BiSiTuColors.apricot)
                    Text(store.isLoggedIn ? "今天没有排课，好好享受或去自习室专注一会儿" : "登录同步后自动显示今日课程")
                        .font(.subheadline)
                        .foregroundColor(.secondary)
                        .multilineTextAlignment(.center)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 24)
                .background(BiSiTuColors.card)
                .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            } else {
                VStack(spacing: 0) {
                    ForEach(Array(todayCourses.enumerated()), id: \.offset) { idx, course in
                        HStack(spacing: 12) {
                            VStack(alignment: .trailing, spacing: 2) {
                                Text(String(course.beginTime.prefix(5)))
                                    .font(.subheadline.weight(.semibold).monospacedDigit())
                                Text(String(course.endTime.prefix(5)))
                                    .font(.caption2.monospacedDigit())
                                    .foregroundColor(.secondary)
                            }
                            .frame(width: 48, alignment: .trailing)

                            RoundedRectangle(cornerRadius: 2)
                                .fill(BiSiTuColors.courseColors(for: course.name).fg)
                                .frame(width: 4, height: 38)

                            VStack(alignment: .leading, spacing: 2) {
                                Text(course.name)
                                    .font(.subheadline.weight(.semibold))
                                    .lineLimit(1)
                                Text([course.classroom, course.teacher].filter { !$0.isEmpty }.joined(separator: " · "))
                                    .font(.caption)
                                    .foregroundColor(.secondary)
                                    .lineLimit(1)
                            }
                            Spacer()
                            Text("第\(course.beginSection)-\(course.endSection)节")
                                .font(.caption2)
                                .foregroundColor(.secondary)
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        if idx < todayCourses.count - 1 {
                            Divider().padding(.leading, 76)
                        }
                    }
                }
                .background(BiSiTuColors.card)
                .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            }
        }
    }
}
