# 比斯兔 (BiSiTu)

> 北京信息科技大学（BISTU）跨平台校园助手 — **Android（Jetpack Compose）& iOS（SwiftUI）原生双端**

---

## 下载安装

前往 **[GitHub Releases](https://github.com/mavictor2006-pixel/bisitu/releases/latest)** 下载最新版：

- **Android**：`BiSiTu-Android-v*.apk`
  - 直接安装；已安装用户可在 **设置 → 检查更新** 一键检查、下载并覆盖升级。
- **iOS**：`BiSiTu-iOS-v*.ipa`（iOS 16+，未签名包）
  - 使用 **AltStore / SideStore / Sideloadly / TrollStore** 等常见侧载工具导入安装。
  - 在 **我的 → 检查更新** 可自动检测 GitHub 最新 Release 并跳转下载新版 IPA。

---

## 功能亮点

- **课表（学期 + 逐周联合校对）**：同时抓取整学期课表与逐周课表，自动修正调课/停课/补课/分周换教室；支持教学周快速选择、本周/今日高亮与日期显示、动态 12–16 节晚课、重叠课程角标与多课详情弹窗。
- **成绩 & 绩点沙盘**：直连教务官方「我的成绩」模块获取真实单科 `JD`（北信科 5 分制），内置 **What-If 绩点模拟沙盘**。
- **考试安排**：倒计时票据式卡片，展示日期、时间、校区教室与座位号。
- **数智学工 & 二课学分**：免微信查看活动广场与二课学分汇总（Android 支持零微信 SSO 直登，iOS 共享登录态 WebView）。
- **校园一卡通付款码**：全校通用，支持学生自行绑定个人 `openid`（仅保存在本地，零硬编码）。
- **今天吃啥**：收录第一食堂 / 第二食堂分楼层档口，一键随机拯救选择困难。
- **学习通作业（Android）**：实时抓取课程作业并智能归类。
- **百宝箱（Apple HIG 风格三合一）**：
  - **自习室**：圆环专注计时器、自定义学习科目（可从课表一键导入）、自定义时长预设与精确分钟数输入（`1–360`）。
  - **自律 & DDL**：每日习惯打卡与连胜统计、DDL 倒计时增改删、原生日期选择器。
  - **校园账本**：月度预算进度条、自定义收支分类与账单编辑。

---

## 项目结构

```
bisitu/
├── app/                     # Android 主应用 (Kotlin + Jetpack Compose + Material 3)
├── bistulogin/              # 纯 Kotlin/JVM 北信科 SSO + SM2 国密登录库
├── ios/                     # iOS 原生应用 (Swift 5 + SwiftUI, XcodeGen 零第三方依赖)
│   ├── project.yml
│   ├── Resources/Assets.xcassets/
│   └── Sources/
│       ├── BiSiTuApp.swift
│       ├── Theme/BiSiTuTheme.swift
│       ├── Models/Models.swift
│       ├── Services/BistuSession.swift
│       ├── Services/BistuServices.swift
│       ├── Store/AppStore.swift
│       └── Views/
└── .github/workflows/
    ├── android-ci.yml       # PR / Push 双端编译与单元测试
    └── release.yml          # 打 v* 标签自动构建并发布 APK + IPA 到 GitHub Releases
```

---

## 本地构建

### Android
需要 JDK 21 与 Android SDK（Platform 37）：
```bash
./gradlew :bistulogin:test :app:testDebugUnitTest :app:assembleDebug
```

### iOS
需要 macOS、Xcode 16+ 与 [XcodeGen](https://github.com/yonaskolb/XcodeGen)：
```bash
cd ios
brew install xcodegen
xcodegen generate
open BiSiTu.xcodeproj
```

---

## 致谢

本项目基于开源项目 [ProjektMing/iBistu](https://github.com/ProjektMing/iBistu) 进行深度重构、全校通用化改造、UI 视觉重设计及 iOS 原生客户端开发，感谢原作者及社区贡献者。
