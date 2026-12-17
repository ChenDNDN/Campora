# Campora Android 架构总览

本仓库为 **Campora Android 客户端** 开源仓库，采用单主模块 `:app` + Git 子模块组合构建 `third_party/glasmio`（固定 `v0.1.6`）+ 可选本地 `:macrobenchmark` 模块。后端服务与官网由独立私有仓库维护，客户端仅通过 HTTPS 公开接口契约与之通信。

- **统一身份**：`applicationId`、Gradle `namespace`、全部 Kotlin 源码与测试根包统一为 `cn.campora.app`。
- **工具链**：`compileSdk 37.1` / `targetSdk 36` / `minSdk 31`；AGP `9.4.1` / Gradle `9.6` / Kotlin `2.4.21` / JDK `21`。
- **资源域划分**：`app/src/main/res/` 严格按 `brand/`、`launcher/`、`notification/`、`school/`、`theme/`、`system/`（及 `ui/` 非 Drawable 自定义 `<glyph>` XML）组织，详见 [RESOURCES.md](RESOURCES.md)。

## 核心模块与职责

- **应用入口与导航动效**：`MainActivity`、`BusinessNavigation`（四独立返回栈主标签：`主页 / 日常 / 功能 / 我的`）、`CampusMotionController`（Campus Motion 2.1 单控制器镜像转场与不透明预测返回）、`PushDrawerMotion`（左上角 80% 宽侧推面板）、`PageScrollMemory`。
- **设计系统与双主题**：`CampusDesignTheme`（Classic 与 Liquid Glass 双主题）、`CampusPalette`（浅色 `#F2F2F7` + 无边框纯白卡；深色 OLED 纯黑 `#000000` + `#1C1C1E` 6% 白高光细边）、`CampusElevation`、`CampusFixedHeader`、`CampusMorph`、`BottomNavigation`、`GlassNavigation`、`BottomBlurPolicy`、`CampusHaptics`。
- **设置、法务与系统能力**：`NativeSettings`（独立全屏设置覆盖层、IME 联动搜索与顶部溢出菜单）、`LegalWebPage`（内置法务文档原生 Compose 阅读器）、`AppIcon`（`.LauncherDark` / `.LauncherLight` 桌面图标别名延迟切换）、`CampusScanner`（原生相机 + 相册选图 ZXing 扫码）。
- **云端账户与多高校业务**：
  - `CamporaCloudApi`：对接 `https://api.campora.cn` 的统一 Campora ID（邮箱/密码 + QQ 登录、资料与头像同步、设备会话管理、版本检查与首页公告）。
  - `QqAccountRepository` / `QqSessionStore`：QQ Connect SDK 3.5.20 集成、合规勾选门控与 AndroidKeyStore AES-GCM 本地加密会话。
  - `CampusSchool`、`SchoolAuth`、`SchoolLoginPanel`、`school/bupt/`、`school/tust/`：多高校抽象与按学校英文缩写隔离的专属业务（BUPT 认证/移动教务/教学云作业/免密校内网页查看器/班车；TUST 认证与校区管理）。
- **本地数据、备份与提醒**：`Data` / `CampusBackupRepository`（DataStore 偏好与严格校验 `app = "cn.campora.app"` / `schemaVersion = 1` 的 `BackupCodec`）、`AcademicLogic`、`ReminderEngine` / `ReminderPlan` / `ReminderSettings` / `VivoReminder`（课程动态通知、OriginOS SuperX 适配与考试/作业/班车本地调度）。

## 本地提醒机制

`ReminderCoordinator` 在业务状态就绪后按学校和身份隔离计划，使用独立的离线授权。`ReminderPlan` 将课表、可解析的考试与待交作业、常用校区的常规班次映射成 `ReminderEvent`。`ReminderEngine` 在 IO 协程中串行更新最少必要字段，只保留下一个调度时刻，收到闹钟、重启、改时或更新广播后重新计算。课程卡使用固定标识，其他提醒按事件去重。当前版本未实现远程推送。

## 现行包结构（`cn.campora.app`）

自 `1.3.10` 起，`:app` 内全部源码与单元测试已完成单模块按领域分包；`AndroidManifest.xml` 中直接声明的入口组件（`MainActivity`、`ReminderReceiver`、`SchoolAuthCallbackActivity`）继续保留在根包 `cn.campora.app` 以保障覆盖安装与系统广播兼容：

- `cn.campora.app` — 入口组件（`MainActivity`、`ReminderReceiver`、`SchoolAuthCallbackActivity`）
- `cn.campora.app.design` — 主题、色板、阴影、顶栏、底栏、图标与触觉
- `cn.campora.app.motion` — 转场控制器、矢量形变、抽屉、搜索动效与滚动记忆
- `cn.campora.app.navigation` — 主标签与业务/个人管理导航
- `cn.campora.app.data` — DataStore、本机备份编解码（`CampusBackupRepository`）、Campora Cloud API、QQ 会话加密存储（`QqSessionStore`）与 QQ 账户仓库
- `cn.campora.app.school` — 多高校抽象、通用认证/登录/诊断面板，以及 `school.bupt`、`school.tust` 各高校专属实现
- `cn.campora.app.feature.academic` — 课程表（`AcademicPages`）、考试（`AcademicExamsPage`）、课程详情抽屉与教务逻辑
- `cn.campora.app.feature.home` — 首页仪表盘、日常频道页、通用页面原语（`CampusPagePrimitives`）、校园服务枢纽（`CampusHubPages`）与地图灯箱
- `cn.campora.app.feature.account` — Campora ID 账户页（`CampusAppAccountPage`）、资料编辑页与账户弹窗组件（`CampusAccountDialogs`）
- `cn.campora.app.feature.settings` — 独立全屏设置页与原生法务阅读器
- `cn.campora.app.feature.scanner` — 相机/相册扫码与码制解析
- `cn.campora.app.reminder` — 本地通知、日程计划与 OriginOS SuperX 适配

更早期的 1.2 业务隔离设计见 [archive/ARCHITECTURE_1_2.md](archive/ARCHITECTURE_1_2.md)。
