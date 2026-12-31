import SwiftUI
import CoreImage
import CoreImage.CIFilterBuiltins
import Combine

struct ToolboxView: View {
    @EnvironmentObject var store: AppStore
    @State private var segment = 0
    @State private var showFood = false
    @State private var showPay = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                Picker("百宝箱", selection: $segment) {
                    Text("自习室").tag(0)
                    Text("自律 & DDL").tag(1)
                    Text("校园账本").tag(2)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16)
                .padding(.vertical, 8)

                if segment == 0 {
                    StudyRoomSection()
                } else if segment == 1 {
                    HabitsAndDdlSection()
                } else {
                    LedgerSection()
                }
            }
            .background(BiSiTuColors.canvas.ignoresSafeArea())
            .navigationTitle("百宝箱")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button { showFood = true } label: {
                        Label("食堂", systemImage: "fork.knife")
                    }
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button { showPay = true } label: {
                        Label("付款码", systemImage: "qrcode")
                    }
                }
            }
            .sheet(isPresented: $showFood) {
                NavigationStack { CanteenPickerView() }
            }
            .sheet(isPresented: $showPay) {
                NavigationStack { CampusPayView() }
            }
        }
    }
}

// MARK: - Study Room (Activity Ring + Custom Subjects & Presets)

private struct StudyRoomSection: View {
    @EnvironmentObject var store: AppStore
    @State private var selectedSubject = "高等数学"
    @State private var durationMinutes = 25
    @State private var remainingSeconds = 25 * 60
    @State private var isRunning = false
    @State private var note = ""
    @State private var selectedDate = Date()
    @State private var showCustomMinutes = false
    @State private var customMinutesText = "25"
    @State private var showManageSubjects = false
    @State private var showManagePresets = false
    private let ticker = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    private var totalSeconds: Int { max(60, durationMinutes * 60) }
    private var progress: Double { 1.0 - Double(remainingSeconds) / Double(totalSeconds) }
    private var todayMinutes: Int {
        let today = WeekUtils.todayString()
        return store.studySessions.filter { $0.dateString == today }.reduce(0) { $0 + $1.minutes }
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                // Activity Ring Card
                VStack(spacing: 14) {
                    ZStack {
                        Circle()
                            .stroke(BiSiTuColors.teal.opacity(0.16), lineWidth: 16)
                        Circle()
                            .trim(from: 0, to: CGFloat(max(0, min(1, progress))))
                            .stroke(
                                LinearGradient(colors: [BiSiTuColors.teal, BiSiTuColors.apricot], startPoint: .topLeading, endPoint: .bottomTrailing),
                                style: StrokeStyle(lineWidth: 16, lineCap: .round)
                            )
                            .rotationEffect(.degrees(-90))
                            .animation(.easeInOut(duration: 0.3), value: progress)

                        VStack(spacing: 4) {
                            Text(String(format: "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60))
                                .font(.system(size: 38, weight: .bold, design: .rounded).monospacedDigit())
                            Button {
                                customMinutesText = "\(durationMinutes)"
                                showCustomMinutes = true
                            } label: {
                                Text("当前：\(durationMinutes) 分钟 ✎")
                                    .font(.caption.weight(.medium))
                                    .foregroundColor(BiSiTuColors.teal)
                            }
                        }
                    }
                    .frame(width: 190, height: 190)

                    // Duration Presets
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(store.studyPresets, id: \.self) { m in
                                Button("\(m)m") {
                                    isRunning = false
                                    durationMinutes = m
                                    remainingSeconds = m * 60
                                }
                                .font(.caption.weight(.semibold).monospacedDigit())
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .foregroundColor(durationMinutes == m ? .white : .primary)
                                .background(durationMinutes == m ? BiSiTuColors.teal : Color.secondary.opacity(0.12))
                                .clipShape(Capsule())
                            }
                            Button("管理") { showManagePresets = true }
                                .font(.caption.weight(.semibold))
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .foregroundColor(BiSiTuColors.apricot)
                                .background(BiSiTuColors.apricotSoft)
                                .clipShape(Capsule())
                        }
                    }

                    // Controls
                    HStack(spacing: 12) {
                        Button {
                            isRunning.toggle()
                        } label: {
                            Label(isRunning ? "暂停" : "开始专注", systemImage: isRunning ? "pause.fill" : "play.fill")
                                .font(.subheadline.weight(.bold))
                                .foregroundColor(.white)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(BiSiTuColors.teal)
                                .clipShape(Capsule())
                        }
                        Button {
                            isRunning = false
                            let studied = max(1, (totalSeconds - remainingSeconds) / 60)
                            store.addStudySession(
                                subject: selectedSubject,
                                note: note,
                                minutes: remainingSeconds == totalSeconds ? durationMinutes : studied,
                                dateString: WeekUtils.dayFormatter.string(from: selectedDate)
                            )
                            note = ""
                            remainingSeconds = durationMinutes * 60
                        } label: {
                            Text("记一笔")
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(BiSiTuColors.teal)
                                .padding(.horizontal, 18)
                                .padding(.vertical, 12)
                                .background(BiSiTuColors.tealSoft)
                                .clipShape(Capsule())
                        }
                    }
                }
                .padding(18)
                .background(BiSiTuColors.card)
                .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))

                // Subject, Note & Date Card
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Text("学习科目").font(.subheadline.weight(.semibold))
                        Spacer()
                        Button("从课表导入") {
                            store.importSubjectsFromSchedule()
                            if let first = store.studySubjects.first, !store.studySubjects.contains(selectedSubject) {
                                selectedSubject = first
                            }
                        }
                        .font(.caption)
                        Button("自定义") { showManageSubjects = true }
                            .font(.caption.weight(.semibold))
                            .foregroundColor(BiSiTuColors.teal)
                    }
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(store.studySubjects, id: \.self) { sub in
                                Button(sub) { selectedSubject = sub }
                                    .font(.caption.weight(.semibold))
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 6)
                                    .foregroundColor(selectedSubject == sub ? .white : .primary)
                                    .background(selectedSubject == sub ? BiSiTuColors.apricot : Color.secondary.opacity(0.12))
                                    .clipShape(Capsule())
                            }
                        }
                    }
                    TextField("记录学了什么（可选）", text: $note)
                        .textFieldStyle(.roundedBorder)
                    DatePicker("记录日期", selection: $selectedDate, displayedComponents: .date)
                        .font(.subheadline)
                }
                .padding(16)
                .background(BiSiTuColors.card)
                .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))

                // History
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("今日已专注 \(todayMinutes) 分钟")
                            .font(.headline.weight(.bold).monospacedDigit())
                        Spacer()
                        Text("共 \(store.studySessions.count) 条")
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                    ForEach(store.studySessions.prefix(20)) { s in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(s.subject).font(.subheadline.weight(.semibold))
                                Text([s.dateString, s.note].filter { !$0.isEmpty }.joined(separator: " · "))
                                    .font(.caption2)
                                    .foregroundColor(.secondary)
                            }
                            Spacer()
                            Text("\(s.minutes) min")
                                .font(.subheadline.weight(.bold).monospacedDigit())
                                .foregroundColor(BiSiTuColors.teal)
                            Button { store.deleteStudySession(s) } label: {
                                Image(systemName: "trash").font(.caption).foregroundColor(.secondary)
                            }
                        }
                        .padding(.vertical, 6)
                        Divider()
                    }
                }
                .padding(16)
                .background(BiSiTuColors.card)
                .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            }
            .padding(16)
        }
        .onReceive(ticker) { _ in
            guard isRunning else { return }
            if remainingSeconds > 0 {
                remainingSeconds -= 1
            } else {
                isRunning = false
                store.addStudySession(
                    subject: selectedSubject,
                    note: note.isEmpty ? "完成专注计时" : note,
                    minutes: durationMinutes,
                    dateString: WeekUtils.dayFormatter.string(from: selectedDate)
                )
                note = ""
                remainingSeconds = durationMinutes * 60
            }
        }
        .alert("自定义专注时长（1–360 分钟）", isPresented: $showCustomMinutes) {
            TextField("分钟数", text: $customMinutesText).keyboardType(.numberPad)
            Button("确定") {
                if let m = Int(customMinutesText.trimmingCharacters(in: .whitespaces)) {
                    let clamped = max(1, min(360, m))
                    isRunning = false
                    durationMinutes = clamped
                    remainingSeconds = clamped * 60
                }
            }
            Button("取消", role: .cancel) {}
        }
        .sheet(isPresented: $showManageSubjects) {
            StringListEditorSheet(title: "自定义学习科目", items: store.studySubjects) { updated in
                store.saveStudySubjects(updated)
                if let first = updated.first, !updated.contains(selectedSubject) {
                    selectedSubject = first
                }
            }
        }
        .sheet(isPresented: $showManagePresets) {
            IntPresetEditorSheet(title: "自定义时长预设（分钟）", items: store.studyPresets) { updated in
                store.saveStudyPresets(updated)
            }
        }
        .onAppear {
            if !store.studySubjects.contains(selectedSubject), let first = store.studySubjects.first {
                selectedSubject = first
            }
        }
    }
}

// MARK: - Habits & DDL

private struct HabitsAndDdlSection: View {
    @EnvironmentObject var store: AppStore
    @State private var showAddHabit = false
    @State private var newHabitName = ""
    @State private var showAddDdl = false
    @State private var newDdlTitle = ""
    @State private var newDdlDate = Date()
    @State private var newDdlCategory = "作业"

    private let today = WeekUtils.todayString()

    var body: some View {
        List {
            Section(header: HStack {
                Text("自律习惯打卡")
                Spacer()
                Button("+ 新习惯") { showAddHabit = true }.font(.caption)
            }) {
                if store.habits.isEmpty {
                    Text("点击右上角添加你的每日习惯，如早起、背单词、写 C 语言")
                        .font(.caption).foregroundColor(.secondary)
                } else {
                    ForEach(store.habits) { h in
                        let done = h.isDone(on: today)
                        HStack {
                            Button {
                                store.toggleHabit(h.id, dateString: today)
                            } label: {
                                Image(systemName: done ? "checkmark.circle.fill" : "circle")
                                    .font(.title3)
                                    .foregroundColor(done ? BiSiTuColors.teal : .secondary)
                            }
                            .buttonStyle(.plain)
                            Text(h.name)
                                .font(.subheadline.weight(.medium))
                                .strikethrough(done)
                            Spacer()
                            Text("🔥 \(h.currentStreak)天")
                                .font(.caption.monospacedDigit())
                                .foregroundColor(BiSiTuColors.apricot)
                        }
                    }
                    .onDelete { idx in
                        var copy = store.habits
                        copy.remove(atOffsets: idx)
                        store.saveHabits(copy)
                    }
                }
            }

            Section(header: HStack {
                Text("DDL 倒计时")
                Spacer()
                Button("+ 新 DDL") { showAddDdl = true }.font(.caption)
            }) {
                if store.ddls.isEmpty {
                    Text("点击添加作业、实验报告、考试或比赛截止日期")
                        .font(.caption).foregroundColor(.secondary)
                } else {
                    ForEach(store.ddls) { d in
                        let left = d.daysRemaining()
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(d.title).font(.subheadline.weight(.semibold))
                                Text("\(d.dateString) · \(d.category)")
                                    .font(.caption2).foregroundColor(.secondary)
                            }
                            Spacer()
                            Text(left < 0 ? "已过期" : (left == 0 ? "今天" : "\(left)天"))
                                .font(.subheadline.weight(.bold).monospacedDigit())
                                .foregroundColor(left <= 2 ? .red : (left <= 7 ? BiSiTuColors.apricot : BiSiTuColors.teal))
                        }
                    }
                    .onDelete { idx in
                        var copy = store.ddls
                        copy.remove(atOffsets: idx)
                        store.saveDdls(copy)
                    }
                }
            }
        }
        .listStyle(.insetGrouped)
        .alert("添加自律习惯", isPresented: $showAddHabit) {
            TextField("例如：背 30 个单词", text: $newHabitName)
            Button("添加") {
                let name = newHabitName.trimmingCharacters(in: .whitespaces)
                if !name.isEmpty {
                    var copy = store.habits
                    copy.append(HabitItem(name: name, targetPerDay: 1, completedDates: []))
                    store.saveHabits(copy)
                    newHabitName = ""
                }
            }
            Button("取消", role: .cancel) { newHabitName = "" }
        }
        .sheet(isPresented: $showAddDdl) {
            NavigationStack {
                Form {
                    TextField("任务名称", text: $newDdlTitle)
                    TextField("分类（作业/实验/考试/比赛）", text: $newDdlCategory)
                    DatePicker("截止日期", selection: $newDdlDate, displayedComponents: .date)
                }
                .navigationTitle("新增 DDL")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("取消") { showAddDdl = false }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("保存") {
                            let t = newDdlTitle.trimmingCharacters(in: .whitespaces)
                            if !t.isEmpty {
                                var copy = store.ddls
                                copy.append(DdlItem(title: t, dateString: WeekUtils.dayFormatter.string(from: newDdlDate), category: newDdlCategory.isEmpty ? "作业" : newDdlCategory))
                                store.saveDdls(copy)
                                newDdlTitle = ""
                                showAddDdl = false
                            }
                        }
                    }
                }
            }
        }
    }
}

// MARK: - Campus Ledger

private struct LedgerSection: View {
    @EnvironmentObject var store: AppStore
    @State private var showAddEntry = false
    @State private var showBudgetAlert = false
    @State private var budgetDraft = ""
    @State private var showCatEditor = false
    @State private var editIncomeCats = false

    private var monthKey: String { WeekUtils.monthFormatter.string(from: Date()) }
    private var monthEntries: [LedgerEntry] {
        store.ledgerEntries.filter { $0.dateString.hasPrefix(monthKey) }
    }
    private var monthExpense: Double { monthEntries.filter { !$0.isIncome }.reduce(0) { $0 + $1.amount } }
    private var monthIncome: Double { monthEntries.filter { $0.isIncome }.reduce(0) { $0 + $1.amount } }

    var body: some View {
        List {
            Section {
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("\(monthKey) 支出").font(.caption).foregroundColor(.secondary)
                            Text(String(format: "¥%.2f", monthExpense))
                                .font(.title2.weight(.bold).monospacedDigit())
                                .foregroundColor(BiSiTuColors.apricot)
                        }
                        Spacer()
                        VStack(alignment: .trailing, spacing: 2) {
                            Text("收入").font(.caption).foregroundColor(.secondary)
                            Text(String(format: "¥%.2f", monthIncome))
                                .font(.headline.weight(.semibold).monospacedDigit())
                                .foregroundColor(BiSiTuColors.teal)
                        }
                    }
                    let ratio = store.monthlyBudget > 0 ? min(1.0, monthExpense / store.monthlyBudget) : 0
                    ProgressView(value: ratio)
                        .tint(ratio > 0.9 ? .red : BiSiTuColors.teal)
                    HStack {
                        Text(String(format: "月预算 ¥%.0f（剩余 ¥%.0f）", store.monthlyBudget, max(0, store.monthlyBudget - monthExpense)))
                            .font(.caption2.monospacedDigit())
                            .foregroundColor(.secondary)
                        Spacer()
                        Button("修改预算") {
                            budgetDraft = String(format: "%.0f", store.monthlyBudget)
                            showBudgetAlert = true
                        }
                        .font(.caption2.weight(.semibold))
                    }
                }
                .padding(.vertical, 4)

                HStack {
                    Button("+ 记一笔账") { showAddEntry = true }
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(BiSiTuColors.teal)
                    Spacer()
                    Menu("自定义分类") {
                        Button("编辑支出分类") { editIncomeCats = false; showCatEditor = true }
                        Button("编辑收入分类") { editIncomeCats = true; showCatEditor = true }
                    }
                    .font(.caption)
                }
            }

            Section(header: Text("账单明细")) {
                if store.ledgerEntries.isEmpty {
                    Text("还没有记账记录，点上方「记一笔账」开始吧")
                        .font(.caption).foregroundColor(.secondary)
                } else {
                    ForEach(store.ledgerEntries) { entry in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(entry.category).font(.subheadline.weight(.semibold))
                                Text([entry.dateString, entry.note].filter { !$0.isEmpty }.joined(separator: " · "))
                                    .font(.caption2).foregroundColor(.secondary)
                            }
                            Spacer()
                            Text(String(format: "%@¥%.2f", entry.isIncome ? "+" : "-", entry.amount))
                                .font(.subheadline.weight(.bold).monospacedDigit())
                                .foregroundColor(entry.isIncome ? BiSiTuColors.teal : .primary)
                        }
                    }
                    .onDelete { idx in
                        var copy = store.ledgerEntries
                        copy.remove(atOffsets: idx)
                        store.saveLedger(copy)
                    }
                }
            }
        }
        .listStyle(.insetGrouped)
        .sheet(isPresented: $showAddEntry) {
            AddLedgerSheet()
        }
        .alert("设置月度预算（元）", isPresented: $showBudgetAlert) {
            TextField("例如：1500", text: $budgetDraft).keyboardType(.decimalPad)
            Button("保存") {
                if let val = Double(budgetDraft) { store.saveMonthlyBudget(val) }
            }
            Button("取消", role: .cancel) {}
        }
        .sheet(isPresented: $showCatEditor) {
            StringListEditorSheet(
                title: editIncomeCats ? "自定义收入分类" : "自定义支出分类",
                items: editIncomeCats ? store.incomeCategories : store.expenseCategories
            ) { updated in
                if editIncomeCats { store.saveIncomeCategories(updated) }
                else { store.saveExpenseCategories(updated) }
            }
        }
    }
}

private struct AddLedgerSheet: View {
    @EnvironmentObject var store: AppStore
    @Environment(\.dismiss) private var dismiss
    @State private var isIncome = false
    @State private var amountText = ""
    @State private var category = ""
    @State private var note = ""
    @State private var date = Date()

    private var categories: [String] { isIncome ? store.incomeCategories : store.expenseCategories }

    var body: some View {
        NavigationStack {
            Form {
                Picker("类型", selection: $isIncome) {
                    Text("支出").tag(false)
                    Text("收入").tag(true)
                }
                .pickerStyle(.segmented)
                .onChange(of: isIncome) { _ in
                    category = categories.first ?? "其他"
                }

                TextField("金额（元）", text: $amountText).keyboardType(.decimalPad)
                Picker("分类", selection: $category) {
                    ForEach(categories, id: \.self) { c in Text(c).tag(c) }
                }
                DatePicker("日期", selection: $date, displayedComponents: .date)
                TextField("备注（可选）", text: $note)
            }
            .navigationTitle("记一笔")
            .navigationBarTitleDisplayMode(.inline)
            .onAppear { category = categories.first ?? "其他" }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("取消") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("保存") {
                        if let amount = Double(amountText), amount > 0 {
                            var copy = store.ledgerEntries
                            copy.insert(LedgerEntry(
                                isIncome: isIncome,
                                amount: amount,
                                category: category.isEmpty ? (categories.first ?? "其他") : category,
                                note: note,
                                dateString: WeekUtils.dayFormatter.string(from: date)
                            ), at: 0)
                            store.saveLedger(copy)
                            dismiss()
                        }
                    }
                }
            }
        }
    }
}

// MARK: - Canteen Picker

struct CanteenPickerView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var filterCanteen = "全部"
    @State private var picked: CanteenStall?

    private var filtered: [CanteenStall] {
        if filterCanteen == "全部" { return CanteenStall.defaultCatalog }
        return CanteenStall.defaultCatalog.filter { $0.canteen == filterCanteen }
    }

    var body: some View {
        List {
            Section {
                Picker("食堂", selection: $filterCanteen) {
                    Text("全部").tag("全部")
                    Text("第一食堂").tag("第一食堂")
                    Text("第二食堂").tag("第二食堂")
                }
                .pickerStyle(.segmented)

                Button {
                    picked = filtered.randomElement()
                } label: {
                    HStack {
                        Spacer()
                        Label(picked == nil ? "随机帮我选一家" : "再抽一次", systemImage: "dice.fill")
                            .font(.subheadline.weight(.bold))
                            .foregroundColor(.white)
                        Spacer()
                    }
                    .padding(.vertical, 10)
                    .background(BiSiTuColors.apricot)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
                .buttonStyle(.plain)

                if let p = picked {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("今天就吃：\(p.name)")
                            .font(.headline.weight(.bold))
                            .foregroundColor(BiSiTuColors.teal)
                        Text("\(p.locationBadge) · \(p.note)")
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                    .padding(.vertical, 4)
                }
            }

            Section(header: Text("全校档口（共 \(filtered.count) 家）")) {
                ForEach(filtered) { stall in
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(stall.name).font(.subheadline.weight(.semibold))
                            Text(stall.note).font(.caption2).foregroundColor(.secondary)
                        }
                        Spacer()
                        Text(stall.shortTag)
                            .font(.caption2.weight(.semibold))
                            .foregroundColor(BiSiTuColors.teal)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(BiSiTuColors.tealSoft)
                            .clipShape(Capsule())
                    }
                }
            }
        }
        .listStyle(.insetGrouped)
        .navigationTitle("今天吃啥")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .confirmationAction) { Button("关闭") { dismiss() } }
        }
    }
}

// MARK: - Campus Pay (User openid binding + WebView & QR)

struct CampusPayView: View {
    @EnvironmentObject var store: AppStore
    @Environment(\.dismiss) private var dismiss
    @State private var draft = ""
    @State private var reloadToken = 0

    private var payURL: String {
        guard !store.yktOpenId.isEmpty else { return "" }
        return "https://yktapp.bistu.edu.cn/#/pages/homepage/index/index?openid=\(store.yktOpenId)&usertype=1"
    }

    var body: some View {
        VStack(spacing: 0) {
            if store.yktOpenId.isEmpty {
                Form {
                    Section(header: Text("绑定你自己的校园一卡通"), footer: Text("仅保存在你的手机本地，不会上传到任何服务器。在微信打开校园一卡通付款码页面复制链接粘贴到这里即可。")) {
                        TextField("粘贴一卡通链接或 openid", text: $draft)
                        Button("保存并打开付款码") {
                            store.saveYktOpenId(draft)
                        }
                        .disabled(draft.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                }
            } else {
                HStack {
                    Text("已绑定个人一卡通")
                        .font(.caption)
                        .foregroundColor(BiSiTuColors.teal)
                    Spacer()
                    Button("刷新") { reloadToken += 1 }.font(.caption)
                    Button("重新绑定") {
                        draft = store.yktOpenId
                        store.saveYktOpenId("")
                    }.font(.caption).foregroundColor(BiSiTuColors.apricot)
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(BiSiTuColors.card)

                AuthenticatedWebView(urlString: payURL, reloadToken: reloadToken)
            }
        }
        .navigationTitle("校园付款码")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .confirmationAction) { Button("关闭") { dismiss() } }
        }
    }
}

// MARK: - Reusable Editors

private struct StringListEditorSheet: View {
    @Environment(\.dismiss) private var dismiss
    let title: String
    @State var items: [String]
    let onSave: ([String]) -> Void
    @State private var newItem = ""

    var body: some View {
        NavigationStack {
            List {
                Section {
                    HStack {
                        TextField("新增名称", text: $newItem)
                        Button("添加") {
                            let s = newItem.trimmingCharacters(in: .whitespaces)
                            if !s.isEmpty && !items.contains(s) {
                                items.append(s)
                                newItem = ""
                            }
                        }
                    }
                }
                Section {
                    ForEach(items, id: \.self) { item in Text(item) }
                        .onDelete { idx in items.remove(atOffsets: idx) }
                }
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("取消") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("保存") {
                        onSave(items)
                        dismiss()
                    }
                }
            }
        }
    }
}

private struct IntPresetEditorSheet: View {
    @Environment(\.dismiss) private var dismiss
    let title: String
    @State var items: [Int]
    let onSave: ([Int]) -> Void
    @State private var newMinutes = ""

    var body: some View {
        NavigationStack {
            List {
                Section {
                    HStack {
                        TextField("输入 1–360 分钟", text: $newMinutes).keyboardType(.numberPad)
                        Button("添加") {
                            if let m = Int(newMinutes.trimmingCharacters(in: .whitespaces)) {
                                let clamped = max(1, min(360, m))
                                if !items.contains(clamped) {
                                    items.append(clamped)
                                    items.sort()
                                }
                                newMinutes = ""
                            }
                        }
                    }
                }
                Section {
                    ForEach(items, id: \.self) { m in Text("\(m) 分钟").monospacedDigit() }
                        .onDelete { idx in items.remove(atOffsets: idx) }
                }
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("取消") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("保存") {
                        onSave(items)
                        dismiss()
                    }
                }
            }
        }
    }
}
