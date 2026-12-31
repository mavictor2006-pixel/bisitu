<div align="center">

# 比斯兔 · BiSiTu

**北京信息科技大学（BISTU）跨平台校园助手 — Android & iOS 原生双端**

[![Latest Release](https://img.shields.io/github/v/release/mavictor2006-pixel/bisitu?color=0F766E&label=%E6%9C%80%E6%96%B0%E7%89%88%E6%9C%AC)](https://github.com/mavictor2006-pixel/bisitu/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/mavictor2006-pixel/bisitu/total?color=EA580C&label=%E6%80%BB%E4%B8%8B%E8%BD%BD)](https://github.com/mavictor2006-pixel/bisitu/releases)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://github.com/mavictor2006-pixel/bisitu/releases/latest)
[![iOS](https://img.shields.io/badge/iOS-16%2B-000000?logo=apple&logoColor=white)](https://github.com/mavictor2006-pixel/bisitu/releases/latest)
[![CI](https://img.shields.io/github/actions/workflow/status/mavictor2006-pixel/bisitu/android-ci.yml?branch=main&label=CI)](https://github.com/mavictor2006-pixel/bisitu/actions)

[立即下载最新版](https://github.com/mavictor2006-pixel/bisitu/releases/latest) · [反馈 Bug](https://github.com/mavictor2006-pixel/bisitu/issues/new?template=bug_report.yml) · [功能建议](https://github.com/mavictor2006-pixel/bisitu/issues/new?template=feature_request.yml)

</div>

---

## 下载安装

| 平台 | 安装包 | 系统要求 | 安装与更新说明 |
| :--- | :--- | :--- | :--- |
| **Android** | `BiSiTu-Android-v*.apk` | Android 8.0+ | 直接安装（独立包名 `edu.bistu.bisitu`，不与旧版 `iBistu` 冲突）。App 内置 **启动静默更新提醒 + 国内加速镜像下载**，后续覆盖升级自动保留账号与数据。 |
| **iOS** | `BiSiTu-iOS-v*.ipa` | iOS 16+ | 未签名包，支持 **AltStore / SideStore / Sideloadly / TrollStore** 侧载安装；登录态同步写入系统钥匙串 Keychain，重签后可保留会话。 |

> **国内下载提示**：Android 应用内更新默认开启加速镜像（失败自动回退直连）；网页手动下载若较慢，可复制 Release 链接配合常用加速节点下载。

---

## 双端功能对照

| 功能 | Android（Jetpack Compose） | iOS（SwiftUI） |
| :--- | :---: | :---: |
| 学期 + 逐周联合校对课表（调课/停课/分周换教室） | ✅ | ✅ |
| 教学周快选弹窗、本周/今日高亮与日期、动态 12–16 节 | ✅ | ✅ |
| 重叠课程 `+N` 角标与多课详情弹窗 | ✅ | ✅ |
| 官方教务 5.0 制真实绩点 `JD` + What-If 沙盘 | ✅ | ✅ |
| 考试安排倒计时卡片 | ✅ | ✅ |
| 数智学工 / 二课活动与学分查询 | ✅（零微信 SSO 直登） | ✅（共享会话 WebView） |
| 校园一卡通付款码（学生自绑个人 `openid`） | ✅ | ✅ |
| 今天吃啥（第一/第二食堂分楼层档口随机） | ✅ | ✅ |
| Apple HIG 风格三合一自定义百宝箱（自习室 / 自律&DDL / 账本） | ✅ | ✅ |
| 自动更新提醒 + 本机安全保活 | ✅（Keystore AES-256-GCM） | ✅（Keychain） |
| 学习通作业抓取 / 空教室 / 桌面小组件 / 课前提醒 / iCal 导出 | ✅ | 规划中 |

---

## 常见问题（FAQ）

**Q：为什么旧版 `iBistu` / `v1.0.0` 不能直接覆盖升级？**  
`v1.1.1` 起已启用独立包名 **`edu.bistu.bisitu`** 与固定正式签名密钥，与旧版 `edu.bistu.cs4029.ibistu` 彻底解耦。无需卸载旧版即可并存；自 `v1.1.1` 之后，所有版本均可直接覆盖安装并保留本地数据。

**Q：账号、密码、一卡通 `openid` 会上传到第三方服务器吗？**  
**不会。** 本项目无任何自有后端：所有请求仅直连北信科官方系统（`sso.bistu.edu.cn`、`jwxt.bistu.edu.cn`、`ydxg.bistu.edu.cn`、`yktapp.bistu.edu.cn`）。Android 密码仅使用 Android Keystore `AES-256-GCM` 在本机加密保存；主动退出登录或服务端明确拒绝密码时立即清除。

**Q：iOS 免费签名的 IPA 7 天过期怎么办？**  
建议使用 SideStore（设备端自动刷新）或 AltStore（局域网自动续签）。更新或重签时保持相同 Bundle ID，登录 Cookie 会由系统钥匙串自动恢复。

---

## 项目结构

```text
bisitu/
├── app/                      # Android 主应用 (Kotlin + Jetpack Compose + Material 3)
├── bistulogin/               # 纯 Kotlin/JVM 北信科 SSO + SM2 国密登录库
├── ios/                      # iOS 原生应用 (Swift 5 + SwiftUI, XcodeGen 零依赖)
│   ├── project.yml
│   ├── Resources/Assets.xcassets/
│   └── Sources/
└── .github/
    ├── ISSUE_TEMPLATE/       # Bug 反馈与功能建议表单
    └── workflows/
        ├── android-ci.yml    # PR / Push 双端编译与单元测试
        └── release.yml       # 推送 v* 标签自动构建发布 APK + IPA
```

## 本地构建

### Android（JDK 21 + Android SDK 37）
```bash
./gradlew :bistulogin:test :app:testDebugUnitTest :app:assembleDebug
```

### iOS（macOS + Xcode 16+ + XcodeGen）
```bash
cd ios
brew install xcodegen
xcodegen generate
open BiSiTu.xcodeproj
```

## 致谢

本项目基于开源项目 [ProjektMing/iBistu](https://github.com/ProjektMing/iBistu) 进行深度优化、全校通用化改造、UI 视觉重设计及 iOS 原生客户端开发，感谢原作者与社区贡献者。
