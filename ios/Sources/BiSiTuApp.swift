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
                    .tag(4)
            }
            .tint(BiSiTuColors.teal)
            .environmentObject(store)
        }
    }
}
