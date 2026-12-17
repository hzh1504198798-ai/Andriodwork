# 智巡校园（CampusInspect）—— 校园设备巡检与轨迹核验 App

**Android · Kotlin · Gradle**

[环境要求](#环境要求) · [运行步骤](#从零复现与运行) · [项目分工](#三人分支分工约定)

| 目录 | 用途 |
| --- | --- |
| [`app/`](app/) | Android 应用 |
| [`backend/`](backend/) | 服务端代码 |
| [`docs/`](docs/) | 项目文档 |

基于课程实验一至七与《第7次课_location-and-map》体系构建的 Kotlin + Jetpack Compose 三人协作课程大作业工程。

## 环境要求

- JDK 21（Gradle Daemon 与编译工具链）
- Android SDK Platform 37（`compileSdk = 37`, `minSdk = 24`, `targetSdk = 36`）
- Python 3（仅用标准库运行本地测试后端）
- Android Studio 模拟器（推荐带 Google APIs 的虚拟设备，并启用 Back Camera 与 Virtual Sensors/Location）

## 从零复现与运行

1. **启动教学后端**：
   ```powershell
   python backend/server.py
   ```
   浏览器打开 `http://127.0.0.1:8765/health` 确认返回 `{"status": "ok"}`。模拟器内通过 `http://10.0.2.2:8765` 访问宿主机服务。
2. **构建与运行 App**：
   使用 Android Studio 打开本仓库根目录（确认为纯英文无空格路径），待 Gradle Sync 完成后选择模拟器点击 **Run**。
   命令行验证构建与测试：
   ```powershell
   .\gradlew.bat assembleDebug testDebugUnitTest compileDebugAndroidTestKotlin
   ```
3. **模拟器轨迹路线测试**：
   打开模拟器的 `Extended Controls (...) -> Location`，导入测试路线 GPX 文件播放虚拟定位，在「轨迹」Tab 申请精确位置权限后点击「开始记录」即可测试连续采点与回看。

## 三人分支分工约定

- `main`：受保护主干（含 Phase 0 统一 4-Tab 底座、Room v3 契约与接口桩）
- `feat/core-recheck`（**何志恒**）：4-Tab 交互完善、异常复查闭环与原/复查对比、分支合并联调
- `feat/location-trip`（**武建志**）：GPS 连续采点、四级滤波与坐标转换、Room 轨迹事务、`osmdroid` + `Canvas` 双视图地图与单元测试
- `feat/settings-checklist-backend`（**李啸**）：`SettingsScreen`、`DeviceChecklistTemplates`、`InspectionTheme`、`backend/server.py` 扩充、全量验收与报告材料

> 详细分工、接口契约与排期请查阅 [三人详细分工文档.md](三人详细分工文档.md)。
