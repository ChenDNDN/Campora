# 架构（1.0.0 实际状态）

单模块 `:app`，包 `com.campus.assistant`：

- `MainActivity.kt`：入口、主题、导航（Navigation Compose）、各页面与 `CampusViewModel`
- `GlassNavigation.kt`：悬浮顶栏、全屏侧滑菜单与模糊渲染
- `BottomNavigation.kt`：悬浮底栏与矢量图标
- `NativeSettings.kt`：独立设置页与设置搜索
- `Data.kt`：DataStore 存储、旧版备份导入/导出
- `AcademicLogic.kt`：教学周、课程日期、节次与作业状态规则（有单元测试）

目标架构（core / feature / university 多模块、`UniversityProvider`）为长期目标，尚未拆分；拆分应随真实功能增长逐步进行，避免过度设计。


## Flutter 预览工程（独立）
- `flutter/lib/main.dart`：Flutter 应用入口、主题、对话首页、左侧导航、功能预览页与设置页。
- `flutter/android/`：独立 Android embedding 与包名 `com.campus.assistant.flutter`。
- Flutter 预览版不依赖根目录 Kotlin 模块，不使用 WebView；当前为本地交互预览，尚未接入学校业务 API。
