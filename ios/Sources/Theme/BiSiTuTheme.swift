import SwiftUI
import UIKit

enum BiSiTuColors {
    static func adaptive(light: UInt32, dark: UInt32) -> Color {
        Color(UIColor { traits in
            let hex = traits.userInterfaceStyle == .dark ? dark : light
            return UIColor(
                red: CGFloat((hex >> 16) & 0xFF) / 255.0,
                green: CGFloat((hex >> 8) & 0xFF) / 255.0,
                blue: CGFloat(hex & 0xFF) / 255.0,
                alpha: 1.0
            )
        })
    }

    static let teal = adaptive(light: 0x0F766E, dark: 0x2DD4BF)
    static let tealDeep = adaptive(light: 0x115E59, dark: 0x0F766E)
    static let tealSoft = adaptive(light: 0xCCFBF1, dark: 0x134E4A)
    static let apricot = adaptive(light: 0xEA580C, dark: 0xFB923C)
    static let apricotSoft = adaptive(light: 0xFFEDD5, dark: 0x431407)

    static let heroStart = adaptive(light: 0x0F766E, dark: 0x0B3E3B)
    static let heroEnd = adaptive(light: 0x134E4A, dark: 0x115E59)

    static let canvas = Color(UIColor.systemGroupedBackground)
    static let card = Color(UIColor.secondarySystemGroupedBackground)
    static let hairline = Color(UIColor.separator)

    private static let lightPalette: [(UInt32, UInt32)] = [
        (0xE3F2FD, 0x0D47A1),
        (0xE8F5E9, 0x1B5E20),
        (0xFFF3E0, 0xE65100),
        (0xF3E5F5, 0x4A148C),
        (0xE0F7FA, 0x006064),
        (0xFFEBEE, 0xB71C1C),
        (0xF1F8E9, 0x33691E),
        (0xFFF8E1, 0xE65100),
        (0xE8EAF6, 0x1A237E),
        (0xFCE4EC, 0x880E4F)
    ]

    private static let darkPalette: [(UInt32, UInt32)] = [
        (0x16324A, 0xD1E9FF),
        (0x1B3A24, 0xC8F0D2),
        (0x452C12, 0xFFE0B2),
        (0x3A1F47, 0xEED2F7),
        (0x123840, 0xC7F2F8),
        (0x471C22, 0xFFCDD2),
        (0x283919, 0xDCECC6),
        (0x423410, 0xFFECB3),
        (0x1F274A, 0xD5DCFA),
        (0x451B31, 0xF8CBE0)
    ]

    static func courseColors(for name: String) -> (bg: Color, fg: Color) {
        var hash: UInt64 = 5381
        for scalar in name.unicodeScalars {
            hash = ((hash &<< 5) &+ hash) &+ UInt64(scalar.value)
        }
        let idx = Int(hash % UInt64(lightPalette.count))
        let bg = adaptive(light: lightPalette[idx].0, dark: darkPalette[idx].0)
        let fg = adaptive(light: lightPalette[idx].1, dark: darkPalette[idx].1)
        return (bg, fg)
    }
}

struct BiSiTuLogoView: View {
    var size: CGFloat = 34

    var body: some View {
        ZStack {
            Circle()
                .fill(
                    LinearGradient(
                        colors: [Color(red: 0.06, green: 0.46, blue: 0.43), Color(red: 0.04, green: 0.24, blue: 0.23)],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                )
            VStack(spacing: -size * 0.14) {
                HStack(spacing: size * 0.12) {
                    Capsule()
                        .fill(Color.white)
                        .frame(width: size * 0.17, height: size * 0.42)
                        .overlay(
                            Capsule()
                                .fill(Color(red: 0.98, green: 0.57, blue: 0.24))
                                .padding(size * 0.04)
                        )
                        .rotationEffect(.degrees(-12))
                    Capsule()
                        .fill(Color.white)
                        .frame(width: size * 0.17, height: size * 0.42)
                        .overlay(
                            Capsule()
                                .fill(Color(red: 0.98, green: 0.57, blue: 0.24))
                                .padding(size * 0.04)
                        )
                        .rotationEffect(.degrees(12))
                }
                RoundedRectangle(cornerRadius: size * 0.26)
                    .fill(Color.white)
                    .frame(width: size * 0.56, height: size * 0.40)
                    .overlay(
                        HStack(spacing: size * 0.12) {
                            Circle().fill(Color(red: 0.05, green: 0.37, blue: 0.35)).frame(width: size * 0.08, height: size * 0.08)
                            Circle().fill(Color(red: 0.05, green: 0.37, blue: 0.35)).frame(width: size * 0.08, height: size * 0.08)
                        }
                        .offset(y: -size * 0.03)
                    )
                    .overlay(
                        Capsule()
                            .fill(Color(red: 0.98, green: 0.57, blue: 0.24))
                            .frame(width: size * 0.09, height: size * 0.05)
                            .offset(y: size * 0.06)
                    )
            }
            .offset(y: size * 0.02)
        }
        .frame(width: size, height: size)
    }
}

enum CampusQuotes {
    static let all: [String] = [
        "早八不慌，沙河的风会替你清醒。",
        "代码能跑起来，线代就能想明白。",
        "一食二楼黄焖鸡，拯救一切满课日。",
        "今天的每一步，都在给期末的自己留退路。",
        "把手机倒扣 25 分钟，你会感谢现在的自己。",
        "宁可先写出一版粗糙的，也别一直停在想。",
        "信科的夜很安静，正适合解一道卡住的题。",
        "喝口水，伸个懒腰，继续冲下一节。",
        "别忘了看看 DDL，比斯兔已经帮你盯住了。",
        "食堂高峰期前十分钟出发，幸福感翻倍。",
        "偶尔迷茫很正常，先完成眼前的这一小步。",
        "GPA 是一场长跑，稳住节奏比熬夜更有用。",
        "去二食来碗热面，烦恼能消掉一半。",
        "笔记写得越简洁，考前复习越丝滑。",
        "课间五分钟看看窗外，眼睛也需要下课。",
        "bug 终究会被修好，你只管多试一次。",
        "图书馆靠窗的位置，留给早起的你。",
        "二课学分慢慢攒，活动广场记得常刷。",
        "把大任务拆成半小时的小块，阻力瞬间减半。",
        "今天天气不管怎样，好心情由自己排班。",
        "实验报告早写一天，周末就能多睡两小时。",
        "每一次复盘，都是在给未来少踩一个坑。",
        "别和别人比进度，和昨天的自己比就够了。",
        "早点睡也是一种高级的自律。",
        "记一笔小账，月底不再对着余额发呆。",
        "学会说「我再推一遍」，就赢了一大半。",
        "愿你代码零报错，考试全在重点里。",
        "欢迎回来，比斯兔已就绪。"
    ]

    static func dailyQuote(for date: Date = Date()) -> String {
        let day = Calendar.current.ordinality(of: .day, in: .year, for: date) ?? 1
        return all[abs(day) % all.count]
    }
}
