import SwiftUI

private struct SelectedSlotCourses: Identifiable {
    let id = UUID()
    let courses: [Course]
}

struct ScheduleView: View {
    @EnvironmentObject var store: AppStore
    @State private var showWeekPicker = false
    @State private var showLogin = false
    @State private var selectedSlot: SelectedSlotCourses?

    private let rowHeight: CGFloat = 56
    private let sectionColWidth: CGFloat = 34

    private var sectionCount: Int {
        let maxEnd = store.courses.map { $0.endSection }.max() ?? 12
        return min(16, max(12, maxEnd))
    }

    private var weekCourses: [Course] {
        store.courses.filter { c in
            c.dayOfWeek >= 1 && c.dayOfWeek <= 7 &&
            c.beginSection >= 1 && c.endSection >= c.beginSection &&
            WeekUtils.isCourse(c, inWeek: store.currentWeek)
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                headerControls
                if !store.statusMessage.isEmpty {
                    Text(store.statusMessage)
                        .font(.caption2)
                        .foregroundColor(BiSiTuColors.teal)
                        .padding(.bottom, 4)
                }
                if !store.errorMessage.isEmpty {
                    Text(store.errorMessage)
                        .font(.caption2)
                        .foregroundColor(.red)
                        .padding(.bottom, 4)
                }

                weekdayHeader
                Divider()

                ScrollView {
                    GeometryReader { geo in
                        let dayWidth = max(20, (geo.size.width - sectionColWidth) / 7.0)
                        ZStack(alignment: .topLeading) {
                            gridBackground(dayWidth: dayWidth)
                            courseCards(dayWidth: dayWidth)
                            if weekCourses.isEmpty {
                                VStack(spacing: 8) {
                                    Text(store.courses.isEmpty ? "课表尚未同步" : "本周无课")
                                        .font(.subheadline)
                                        .foregroundColor(.secondary)
                                    if !store.isLoggedIn {
                                        Button("登录教务同步") { showLogin = true }
                                            .font(.subheadline.weight(.semibold))
                                            .foregroundColor(BiSiTuColors.teal)
                                    }
                                }
                                .frame(width: geo.size.width, height: 140)
                            }
                        }
                    }
                    .frame(height: rowHeight * CGFloat(sectionCount) + 12)
                }
            }
            .background(BiSiTuColors.canvas.ignoresSafeArea())
            .navigationTitle(store.schedule?.termName ?? "课程表")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    if !store.termOptions.isEmpty {
                        Menu {
                            ForEach(store.termOptions) { opt in
                                Button(opt.termName) {
                                    Task { await store.refreshAll(termCode: opt.termCode) }
                                }
                            }
                        } label: {
                            Label("学期", systemImage: "calendar")
                        }
                    }
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button {
                        if store.isLoggedIn {
                            Task { await store.refreshAll(termCode: store.schedule?.termCode) }
                        } else {
                            showLogin = true
                        }
                    } label: {
                        if store.isRefreshing {
                            ProgressView().scaleEffect(0.8)
                        } else {
                            Image(systemName: "arrow.clockwise")
                        }
                    }
                }
            }
            .sheet(isPresented: $showWeekPicker) {
                WeekPickerSheet(
                    range: store.weekRange,
                    selectedWeek: store.currentWeek,
                    actualWeek: store.actualCurrentWeek
                ) { w in
                    store.currentWeek = w
                    showWeekPicker = false
                }
            }
            .sheet(item: $selectedSlot) { slot in
                CourseDetailSheet(courses: slot.courses)
            }
            .sheet(isPresented: $showLogin) {
                BistuSSOLoginSheet {
                    Task { await store.refreshAll() }
                }
            }
        }
    }

    private var headerControls: some View {
        HStack {
            Button {
                if store.currentWeek > store.weekRange.lowerBound {
                    store.currentWeek -= 1
                }
            } label: {
                Image(systemName: "chevron.left")
                    .font(.subheadline.weight(.semibold))
                    .frame(width: 36, height: 32)
            }
            .disabled(store.currentWeek <= store.weekRange.lowerBound)

            Spacer()

            Button { showWeekPicker = true } label: {
                VStack(spacing: 1) {
                    Text("第 \(store.currentWeek) 周 ▾")
                        .font(.headline.weight(.bold))
                        .foregroundColor(.primary)
                    if let tw = store.termWeeks[store.currentWeek] {
                        Text("\(shortDate(tw.startDate)) — \(shortDate(tw.endDate))")
                            .font(.caption2)
                            .foregroundColor(.secondary)
                    }
                }
            }

            Spacer()

            if store.currentWeek != store.actualCurrentWeek && store.weekRange.contains(store.actualCurrentWeek) {
                Button("本周") {
                    store.currentWeek = store.actualCurrentWeek
                }
                .font(.caption.weight(.semibold))
                .foregroundColor(BiSiTuColors.teal)
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
                .background(BiSiTuColors.tealSoft)
                .clipShape(Capsule())
            }

            Button {
                if store.currentWeek < store.weekRange.upperBound {
                    store.currentWeek += 1
                }
            } label: {
                Image(systemName: "chevron.right")
                    .font(.subheadline.weight(.semibold))
                    .frame(width: 36, height: 32)
            }
            .disabled(store.currentWeek >= store.weekRange.upperBound)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 6)
        .background(BiSiTuColors.card)
    }

    private var weekdayHeader: some View {
        let isThisWeek = store.currentWeek == store.actualCurrentWeek
        let todayDow = WeekUtils.isoWeekday()
        let baseDate: Date? = {
            guard let raw = store.termWeeks[store.currentWeek]?.startDate else { return nil }
            return WeekUtils.dayFormatter.date(from: String(raw.prefix(10)))
        }()

        return HStack(spacing: 0) {
            Text(baseDate.map { "\(Calendar.current.component(.month, from: $0))月" } ?? "")
                .font(.system(size: 10, weight: .medium))
                .foregroundColor(.secondary)
                .frame(width: sectionColWidth)

            ForEach(1...7, id: \.self) { day in
                let isToday = isThisWeek && day == todayDow
                let dayNum = baseDate.flatMap {
                    Calendar.current.date(byAdding: .day, value: day - 1, to: $0)
                }.map { Calendar.current.component(.day, from: $0) }

                VStack(spacing: 1) {
                    Text(WeekUtils.dayLabels[day] ?? "")
                        .font(.caption.weight(.bold))
                        .foregroundColor(isToday ? .white : BiSiTuColors.teal)
                    if let d = dayNum {
                        Text("\(d)")
                            .font(.system(size: 9))
                            .foregroundColor(isToday ? .white.opacity(0.9) : .secondary)
                    }
                }
                .padding(.vertical, 3)
                .frame(maxWidth: .infinity)
                .background(
                    RoundedRectangle(cornerRadius: 8, style: .continuous)
                        .fill(isToday ? BiSiTuColors.teal : Color.clear)
                        .padding(.horizontal, 2)
                )
            }
        }
        .padding(.vertical, 4)
        .background(BiSiTuColors.card.opacity(0.8))
    }

    private func gridBackground(dayWidth: CGFloat) -> some View {
        VStack(spacing: 0) {
            ForEach(1...sectionCount, id: \.self) { sec in
                HStack(spacing: 0) {
                    VStack(spacing: 1) {
                        Text("\(sec)")
                            .font(.caption2.weight(.semibold))
                            .foregroundColor(.secondary)
                        if sec - 1 < WeekUtils.sectionStartTimes.count {
                            Text(WeekUtils.sectionStartTimes[sec - 1])
                                .font(.system(size: 7).monospacedDigit())
                                .foregroundColor(.secondary.opacity(0.75))
                        }
                    }
                    .frame(width: sectionColWidth, height: rowHeight)

                    Rectangle()
                        .fill(Color.clear)
                        .frame(width: dayWidth * 7, height: rowHeight)
                }
                Divider().opacity(0.45)
            }
        }
    }

    private func courseCards(dayWidth: CGFloat) -> some View {
        ForEach(weekCourses) { course in
            let b = max(1, min(course.beginSection, sectionCount))
            let e = max(b, min(course.endSection, sectionCount))
            let span = CGFloat(e - b + 1)
            let x = sectionColWidth + dayWidth * CGFloat(course.dayOfWeek - 1) + 1.5
            let y = rowHeight * CGFloat(b - 1) + 1.5
            let w = max(10, dayWidth - 3)
            let h = max(20, rowHeight * span - 3)
            let colors = BiSiTuColors.courseColors(for: course.name)
            let overlaps = weekCourses.filter {
                $0.dayOfWeek == course.dayOfWeek &&
                $0.beginSection <= course.endSection &&
                $0.endSection >= course.beginSection
            }
            let extraCount = max(0, overlaps.count - 1)

            Button {
                selectedSlot = SelectedSlotCourses(courses: overlaps)
            } label: {
                ZStack(alignment: .topTrailing) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(course.name)
                            .font(.system(size: 10, weight: .semibold))
                            .foregroundColor(colors.fg)
                            .lineLimit(2)
                        if !course.classroom.isEmpty {
                            Text(course.classroom)
                                .font(.system(size: 8))
                                .foregroundColor(colors.fg.opacity(0.85))
                                .lineLimit(1)
                        }
                        if !course.beginTime.isEmpty {
                            Text(String(course.beginTime.prefix(5)))
                                .font(.system(size: 7.5).monospacedDigit())
                                .foregroundColor(colors.fg.opacity(0.75))
                                .lineLimit(1)
                        }
                        if !course.endTime.isEmpty {
                            Text(String(course.endTime.prefix(5)))
                                .font(.system(size: 7.5).monospacedDigit())
                                .foregroundColor(colors.fg.opacity(0.75))
                                .lineLimit(1)
                        }
                        Spacer(minLength: 0)
                    }
                    .padding(3)
                    .frame(width: w, height: h, alignment: .topLeading)
                    .background(colors.bg)
                    .clipShape(RoundedRectangle(cornerRadius: 7, style: .continuous))

                    if extraCount > 0 {
                        Text("+\(extraCount)")
                            .font(.system(size: 7.5, weight: .bold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 3)
                            .padding(.vertical, 1)
                            .background(colors.fg)
                            .clipShape(RoundedRectangle(cornerRadius: 4))
                            .padding(2)
                    }
                }
            }
            .buttonStyle(.plain)
            .position(x: x + w / 2, y: y + h / 2)
        }
    }

    private func shortDate(_ raw: String) -> String {
        let p = String(raw.prefix(10)).split(separator: "-")
        guard p.count == 3, let m = Int(p[1]), let d = Int(p[2]) else { return raw }
        return "\(m)月\(d)日"
    }
}

private struct WeekPickerSheet: View {
    let range: ClosedRange<Int>
    let selectedWeek: Int
    let actualWeek: Int
    let onSelect: (Int) -> Void

    private let cols = [GridItem(.adaptive(minimum: 72), spacing: 10)]

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVGrid(columns: cols, spacing: 10) {
                    ForEach(Array(range), id: \.self) { w in
                        let isSelected = w == selectedWeek
                        let isActual = w == actualWeek
                        Button { onSelect(w) } label: {
                            VStack(spacing: 2) {
                                Text("第\(w)周")
                                    .font(.subheadline.weight(isSelected || isActual ? .bold : .regular))
                                if isActual {
                                    Text("本周")
                                        .font(.system(size: 9, weight: .semibold))
                                }
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .foregroundColor(isSelected ? .white : (isActual ? BiSiTuColors.teal : .primary))
                            .background(isSelected ? BiSiTuColors.teal : (isActual ? BiSiTuColors.tealSoft : BiSiTuColors.card))
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(16)
            }
            .background(BiSiTuColors.canvas.ignoresSafeArea())
            .navigationTitle("快速切换教学周")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

private struct CourseDetailSheet: View {
    @Environment(\.dismiss) private var dismiss
    let courses: [Course]

    var body: some View {
        NavigationStack {
            List {
                ForEach(courses) { course in
                    Section(header: Text(course.name).font(.headline)) {
                        LabeledContent("时间", value: "星期\(WeekUtils.dayLabels[course.dayOfWeek] ?? "?") 第\(course.beginSection)-\(course.endSection)节")
                        if !course.beginTime.isEmpty || !course.endTime.isEmpty {
                            LabeledContent("时段", value: "\(String(course.beginTime.prefix(5))) - \(String(course.endTime.prefix(5)))")
                        }
                        if !course.roomLabel.isEmpty {
                            LabeledContent("地点", value: course.roomLabel)
                        }
                        if !course.teacher.isEmpty {
                            LabeledContent("教师", value: course.teacher)
                        }
                        LabeledContent("周次", value: course.week)
                        if !course.credit.isEmpty {
                            LabeledContent("学分", value: course.credit)
                        }
                    }
                }
            }
            .navigationTitle(courses.count == 1 ? "课程详情" : "此时段共 \(courses.count) 门课")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("关闭") { dismiss() }
                }
            }
        }
    }
}
