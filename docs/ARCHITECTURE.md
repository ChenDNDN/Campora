# 架构（1.0.0 实际状态）

## 1.2.7 本地提醒

ReminderCoordinator 在业务状态就绪后按学校和身份隔离计划，使用独立的离线授权。ReminderPlan 将课表、可解析的考试与待交作业、常用校区的常规班次映射成 ReminderEvent。ReminderEngine 在 IO 协程中串行更新最少必要字段，只保留下一个调度时刻，收到闹钟、重启、改时或更新广播后重新计算。系统负责通知倒计时，课中进度每五分钟计划一次刷新。课程卡使用固定标识，其他提醒按事件去重。

后续方案 C 可复用 ReminderKind、ReminderEvent 和路由，将新来源接到计划层，独立扩展历史列表、订阅和已读状态。本版未实现消息中心或远程推送。

单模块 `:app`；Android Application ID 为 `cn.campora.app`，Gradle namespace / Kotlin 内部源码包保留 `com.campus.assistant`：

- `MainActivity.kt`：入口、主题、导航（Navigation Compose）、各页面与 `CampusViewModel`
- `GlassNavigation.kt`：悬浮顶栏、全屏侧滑菜单与模糊渲染
- `BottomNavigation.kt`：悬浮底栏与矢量图标
- `NativeSettings.kt`：独立设置页与设置搜索
- `Data.kt`：DataStore 存储、旧版备份导入/导出
- `AcademicLogic.kt`：教学周、课程日期、节次与作业状态规则（有单元测试）

目标架构（core / feature / university 多模块、`UniversityProvider`）为长期目标，尚未拆分；拆分应随真实功能增长逐步进行，避免过度设计。
