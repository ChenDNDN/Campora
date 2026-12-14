# Campora 架构总览（1.2.24）

当前工程采用单主模块 `:app` + Git 子模块组合构建 `third_party/glasmio`（固定 `v0.1.6`）+ 可选本地 `:macrobenchmark` 模块；Android Application ID、Gradle namespace、全部 Kotlin 源码与测试包统一为 `cn.campora.app`。`app/src/main/res/` 按 6 个职责域目录组织，详见 [RESOURCES.md](RESOURCES.md)；1.2 业务隔离与权限边界细则另见 [ARCHITECTURE_1_2.md](ARCHITECTURE_1_2.md)。

## 主要分层与核心文件（`app/src/main/kotlin/cn/campora/app/`）

- **入口、导航与动效**：`MainActivity.kt`、`BusinessNavigation.kt`（四个独立返回栈主标签：`主页 / 日常 / 功能 / 我的`）、`CampusMotionController`（Campus Motion 2.1 单控制器镜像转场与不透明预测返回）、`PageScrollMemory.kt`、`DrawerMotion.kt`（左上角按钮打开的 80% 宽侧推面板）。
- **设计系统与双主题**：`CampusDesignTheme.kt`（经典与 Liquid Glass 双主题，Liquid Glass 基于 `third_party/glasmio` v0.1.6）、`CampusPalette.kt`（方案 A 石墨灰深色与浅色语义色板）、`CampusElevation.kt`（三瓣高斯近似阴影）、`CampusFixedHeader` / `CampusMorph`（固定顶栏按钮槽位与连续 Bézier 图标形变）、`BottomNavigation.kt`、`GlassNavigation.kt`、`CampusHaptics.kt`。
- **设置与系统能力**：`NativeSettings.kt`（独立全屏设置覆盖层、IME 联动搜索、顶部溢出菜单与内置离线法律文档受限本地 WebView）、`AppIcon.kt`（`.LauncherDark` / `.LauncherLight` 桌面别名在 `onStop()` 延迟切换，API 33+ 使用原子 API）、`CampusScanner.kt` / `GlassScannerChrome.kt`（原生相机 + 相册选图 ZXing 多码制与反色识别）。
- **多高校与账户/教务模块**：`CampusSchool.kt`（支持 `none` / `bupt` / `tust`）、`SchoolProviders` / `CampusBusinessPolicy` / `PersonalManagementNavigation`、`QqAccountRepository.kt`（QQ Connect SDK 3.5.20，隐私同意门控 + AndroidKeyStore AES-GCM 本地加密会话，与学校身份独立）、`SchoolAuth.kt` / `SchoolTeachingCloud.kt` / `MobileAcademic.kt`（BUPT 实验性认证与移动教务客户端）、`TustLogin.kt` / `TustChallenge.kt`（TUST 实验性 CAS + 二次认证）。
- **数据、备份与本地提醒**：`Data.kt`（DataStore 偏好与严格校验 `app = "cn.campora.app"` / `schemaVersion = 1` 的 `BackupCodec`）、`AcademicLogic.kt`、`ReminderCoordinator` / `ReminderEngine` / `VivoReminder`（课程动态通知、OriginOS SuperX 适配与考试/离线作业/班车本地调度）。

## 1.2.7+ 本地提醒机制

`ReminderCoordinator` 在业务状态就绪后按学校和身份隔离计划，使用独立的离线授权。`ReminderPlan` 将课表、可解析的考试与待交作业、常用校区的常规班次映射成 `ReminderEvent`。`ReminderEngine` 在 IO 协程中串行更新最少必要字段，只保留下一个调度时刻，收到闹钟、重启、改时或更新广播后重新计算。系统负责通知倒计时，课中进度每五分钟计划一次刷新。课程卡使用固定标识，其他提醒按事件去重。本版未实现消息中心或远程推送。

## 长期演进目标

多模块拆分（`core/*`、`feature/*`、`university/*`）、Room 加密本地持久化与独立后台同步调度为后续演进方向，按实际业务增长推进，避免过度设计。
