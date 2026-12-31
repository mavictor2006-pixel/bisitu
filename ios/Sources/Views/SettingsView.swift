import SwiftUI

struct SettingsView: View {
    @EnvironmentObject var store: AppStore
    @State private var showLogin = false
    @State private var checkingUpdate = false
    @State private var releaseInfo: AppReleaseInfo?
    @State private var updateError = ""
    @State private var showPay = false
    @State private var showSecondClass = false

    private var appVersion: String {
        let short = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.1.0"
        let build = Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "2"
        return "v\(short) (\(build))"
    }

    var body: some View {
        NavigationStack {
            Form {
                Section(header: Text("北信科账号")) {
                    HStack(spacing: 12) {
                        BiSiTuLogoView(size: 44)
                        VStack(alignment: .leading, spacing: 2) {
                            Text("比斯兔 · iOS 版").font(.headline)
                            Text(store.isLoggedIn ? "已通过统一身份认证登录" : "尚未登录教务系统")
                                .font(.caption)
                                .foregroundColor(store.isLoggedIn ? BiSiTuColors.teal : .secondary)
                        }
                    }
                    Button(store.isLoggedIn ? "重新登录 / 切换账号" : "统一身份认证登录") {
                        showLogin = true
                    }
                    if store.isLoggedIn {
                        Button("立即同步课表、成绩与考试") {
                            Task { await store.refreshAll() }
                        }
                        Button("退出登录", role: .destructive) {
                            store.logout()
                        }
                    }
                }

                Section(header: Text("校园快捷工具")) {
                    Button("校园付款码（绑定个人 openid）") { showPay = true }
                    Button("数智学工 / 二课学分") { showSecondClass = true }
                    Button("清理本地课表与成绩缓存", role: .destructive) {
                        store.clearCaches()
                    }
                }

                Section(header: Text("检查更新（GitHub Releases）")) {
                    LabeledContent("当前版本", value: appVersion)
                    Button {
                        Task { await checkUpdate() }
                    } label: {
                        HStack {
                            Text("检查新版本")
                            Spacer()
                            if checkingUpdate { ProgressView().scaleEffect(0.8) }
                        }
                    }
                    .disabled(checkingUpdate)

                    if !updateError.isEmpty {
                        Text(updateError).font(.caption).foregroundColor(.red)
                    }
                    if let info = releaseInfo ?? store.availableUpdate {
                        let currentShort = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.1.0"
                        let isNewer = WeekUtils.compareSemVer(info.versionName, currentShort) > 0
                        VStack(alignment: .leading, spacing: 6) {
                            Text(isNewer ? "发现新版本 v\(info.versionName)" : "当前已是最新版本 (v\(info.versionName))")
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(isNewer ? BiSiTuColors.apricot : BiSiTuColors.teal)
                            if !info.changelog.isEmpty {
                                Text(info.changelog).font(.caption).foregroundColor(.secondary).lineLimit(6)
                            }
                            if let dlURL = URL(string: info.ipaUrl.isEmpty ? info.htmlUrl : info.ipaUrl) {
                                Link(isNewer ? "下载新版 IPA（AltStore/SideStore/Sideloadly 安装）" : "打开 GitHub Release 页面", destination: dlURL)
                                    .font(.caption.weight(.semibold))
                            }
                        }
                        .padding(.vertical, 4)
                    }
                }

                Section(header: Text("关于")) {
                    if let repoURL = URL(string: UpdateService.repoURL) {
                        Link("GitHub 开源仓库（Android & iOS 双端）", destination: repoURL)
                    }
                    Text("iOS 版支持通过 AltStore、SideStore、Sideloadly 或 TrollStore 侧载安装 IPA。")
                        .font(.caption2)
                        .foregroundColor(.secondary)
                }
            }
            .navigationTitle("我的")
            .sheet(isPresented: $showLogin) {
                BistuSSOLoginSheet {
                    Task { await store.refreshAll() }
                }
            }
            .sheet(isPresented: $showPay) {
                NavigationStack { CampusPayView() }
            }
            .sheet(isPresented: $showSecondClass) {
                NavigationStack { SecondClassWebView() }
            }
        }
    }

    private func checkUpdate() async {
        checkingUpdate = true
        updateError = ""
        do {
            let info = try await UpdateService.checkLatestRelease()
            releaseInfo = info
            let currentShort = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.1.2"
            let currentBuild = Int(Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "4") ?? 4
            let isNewer = info.versionCode > 0
                ? info.versionCode > currentBuild
                : WeekUtils.compareSemVer(info.versionName, currentShort) > 0
            store.availableUpdate = isNewer ? info : nil
        } catch {
            updateError = error.localizedDescription
        }
        checkingUpdate = false
    }
}
