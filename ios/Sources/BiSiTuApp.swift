import SwiftUI

@main
struct BiSiTuApp: App {
    @StateObject private var store = AppStore()
    @State private var selectedTab = 0

    var body: some Scene {
        WindowGroup {
            TabView(selection: $selectedTab) {
                TodayView(selectedTab: $selectedTab)
                    .tabItem {
                        Label("今日", systemImage: "house.fill")
                    }
                    .tag(0)

                ScheduleView()
                    .tabItem {
                        Label("课表", systemImage: "calendar")
                    }
                    .tag(1)

                AcademicsView()
                    .tabItem {
                        Label("学业", systemImage: "graduationcap.fill")
                    }
                    .tag(2)

                ToolboxView()
                    .tabItem {
                        Label("百宝箱", systemImage: "square.grid.2x2.fill")
                    }
                    .tag(3)

                SettingsView()
                    .tabItem {
                        Label("我的", systemImage: "person.fill")
                    }
                    .badge(store.availableUpdate != nil ? "新" : nil)
                    .tag(4)
            }
            .tint(BiSiTuColors.teal)
            .environmentObject(store)
            .task {
                await store.checkForUpdateSilently()
            }
            .alert(
                "发现新版本 v\(store.availableUpdate?.versionName ?? "")",
                isPresented: $store.showUpdateAlert
            ) {
                Button("前往下载") {
                    let target = store.availableUpdate?.ipaUrl.isEmpty == false
                        ? (store.availableUpdate?.ipaUrl ?? UpdateService.repoURL)
                        : (store.availableUpdate?.htmlUrl ?? UpdateService.repoURL)
                    store.dismissUpdate(ignoreVersion: false)
                    if let url = URL(string: target) {
                        UIApplication.shared.open(url)
                    }
                }
                Button("忽略此版本", role: .destructive) {
                    store.dismissUpdate(ignoreVersion: true)
                }
                Button("稍后", role: .cancel) {
                    store.dismissUpdate(ignoreVersion: false)
                }
            } message: {
                Text(store.availableUpdate?.changelog.isEmpty == false
                     ? "\(store.availableUpdate!.changelog)\n\n同包名覆盖安装会通过钥匙串保留登录状态。"
                     : "包含体验优化与问题修复。同包名覆盖安装会通过钥匙串保留登录状态。")
            }
        }
    }
}
