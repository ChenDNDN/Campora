## 1.3.27 / 121

基于 `main`（`1.3.26` / `abfc755`），经 [PR #99](https://github.com/ChenDNDN/Campora-Android/pull/99)（合并提交 `9a1b914`）发布 [v1.3.27](https://github.com/ChenDNDN/Campora-Android/releases/tag/v1.3.27)。完成全局设计系统统一、核心逻辑与交互修复及大文件拆分：

- **统一设计系统与公共组件**：扩展 `CampusPalette` 语义色（`success` / `warning` / `danger` / `link` / `disabled` / `pressed` / `selectedState`）与品牌专用色（浅色欢迎页副标题提深为 `#20765E`），清理全仓分散的 `#187449` / `#7DD7A0` 硬编码；新增 `CampusDesignTokens.kt`、`CampusComponents.kt`（含 `CampusVectorIcons`）与生命周期感知时钟 `CampusClock.kt`；移除 `settingsCapsule` 无效 `outline` 参数，重命名 `schoolAuthButtonSize()` → `campusPrimaryButtonSize()`。
- **欢迎页、认证流程与转场修复**：修复欢迎页与登录层触摸穿透（底层兄弟 `blockChromeTouches()`）；对齐非欢迎页 `authOverlay` 转场（底层原地淡出/淡入、登录层 5% 侧滑，保留欢迎页原地仅淡入淡出例外）；移除「正在打开 QQ 授权（绑定）」提示行，拆分 `qqBusy`/`emailBusy` 仅在满饱和 QQ 蓝按钮播转圈；欢迎页移除逐字震动、遵循系统动画开关、后台暂停动画、修正非实时文案；修复密码框 IME Next、密码显隐按步骤重置、密码切验证码返回路径、异步回调 `authAttemptGen` 守卫与密码规则文案。
- **首页、日常、功能、我的、设置与扫一扫**：首页公告去除阴影/渐变/彩边并支持普通公告内联折叠（「还有 X 条公告」），取消课程闪烁圆点与正常态「最近同步」；日常各频道统一 `CampusSegmentedControl` 与 `CampusRefreshButton`，修复作业 `nearestPending` 日期排序与重复计数、考试跨天更新与待考口径/明确结束时间判断、空教室 `countUniqueRooms` 去重与历史快照日期门控；重建功能页为 27dp 原生分组列表，统一展示名与内外箭头；我的页接入统一列表组件；权限管理从 `CampusScanner.kt` 迁出至 `PermissionSettingsPage.kt`；扫一扫结果卡去除多余阴影与重复复制按钮；头像按展示像素解码并禁用持久磁盘缓存。
- **大文件拆分**：拆分出 `AuthFormComponents.kt`、`AuthStepMotion.kt`、`WelcomeAnimatedScreen.kt`、`HomeNotices.kt`、`HomeCards.kt`、`BusAndMapPages.kt`、`MyPage.kt`、`PermissionSettingsPage.kt`。
- **自动化验证与发布**：本地及 CI 通过 `:app:testDebugUnitTest`（46 files / 180 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug` 与构建（[Actions Run 50442055629](https://github.com/ChenDNDN/Campora-Android/actions/runs/50442055629)）；iQOO 13 真机交互与视觉验收尚未实测（**未验证**）。

---

## 1.3.26 / 120

基于 `main`（`1.3.25` / `5c94397`），分支 `feat/brand-welcome-and-scanner-curtain-1.3.26`。完成欢迎页品牌纯色化、登录流固定顶栏与模糊对齐、扫一扫结果页重设计与上下帘幕展开/收起及相机快启优化：

- **欢迎页与登录流（`CampusAccountOnboarding.kt` / `CampusFixedHeader.kt` / `MainActivity.kt`）**：欢迎页只保留 Campora 官方品牌配色（`#F6F4EF` / `#0E4F43` 与 `#101917` / `#2EC492`）实现全屏协调色调；表单页叠加 `CampusPageHeaderBackdrop(78.dp)` + `.spatialBlur` 对齐设置页顶部模糊；`authOverlayOpen` 由根层 `CampusFixedHeader` 统一接管顶部 `48.dp` 按钮（固定原地不动、`≡` ↔ `←` 矢量形变、切页不消失）。
- **扫一扫（`CampusScanner.kt` / `PreviewStability.kt` / `PreviewStabilityTest.kt`）**：扫码成功保留底层暂停相机并用 `VerticalCurtainShape` 实现从上到下展开（`300ms`）与重新扫描从下到上收起（`260ms`）；结果页重构为 `27.dp` `settingsCapsule` 结果卡 + `54.dp` 操作胶囊 + 顶部模糊栏；新增 `PreviewReveal.fastScanner()`（`3 帧 / 55ms`）+ `80ms` 黑幕揭开加速启动。
- **自动化验证**：本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（46 files / 178 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`；真机交互与耗时尚未实测（未验证）。

---

## 1.3.25 / 119

扫一扫接入 ZXing-C++ Android 3.1.1，保留 ZXing Java 回退。相机连续对焦、同帧多码按距中心排序，普通帧与增强帧轮换。相册直接读取不透明 ARGB_8888 图片，透明图片合成白底灰度图。新增 Micro QR、rMQR、MicroPDF417 等格式，MaxiCode 仅适合端正单码图。未接入平台专有码。真机性能与识别率未量化。

---

## 1.3.24 / 118

基于 `main`（`1.3.23` / `7620ce7`），分支 `feat/onboarding-consistency-1.3.24`。完成欢迎页与登录/注册流 UI 组件、模糊滚动容器、返回按钮及全站 `PageMotion` 转场的彻底统一与无用代码清理：

- **组件与视觉统一（`brand_qq_symbol.png` / `CampusAccountOnboarding.kt` / `CampusFixedHeader.kt` / `CampusAppAccountPage.kt`）**：导出 `03_qq_symbol.psd` 至 `res/brand/drawable-nodpi/brand_qq_symbol.png` 并在 QQ 蓝栏直接展示（移除旧手绘 QQ 企鹅与无用导入）；全欢迎页与认证流按钮统一至 `54.dp` / `17.sp` 大胶囊（含「跳过」），表单输入框统一至 `54.dp` 胶囊框（`AuthCapsuleField`），密码规则卡片统一至 `27.dp` `settingsCapsule`；左上角返回按钮复用 `CampusHeaderBackDisc` 自绘 `26.dp` 矢量返回箭头；表单页启用与设置页一致的 `spatialBlur` 顶部模糊且 `AuthLegalFooter` 随内容滚动（无固定白边）；欢迎页按返回手势直接退出应用。
- **转场统一（`CampusAccountOnboarding.kt` / `MainActivity.kt`）**：`AuthStepMotionLayers` 为认证步骤间接入 `PageMotion` 5% 侧滑 + 50/50 淡入淡出弹簧动画，欢迎页相关切换保持原地不动仅淡入淡出，并为 `authOverlayOpen` 补齐侧滑 + 淡入淡出。
- **自动化验证**：本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 files / 172 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`；真机交互与视觉尚未实测（未验证）。

---

## 1.3.23 / 117

基于 `main`（`1.3.22` / `a3e7c6a`），分支 `feat/onboarding-polish-1.3.23`。完成首屏欢迎页与登录/注册流打磨及账户与安全统一跳转：

- **欢迎页与表单打磨（`CampusAccountOnboarding.kt` / `MainActivity.kt`）**：更换莫兰迪 3 组轮播色、第 4 句改「作业日程不错过」、修复长句挤压跳动圆点、背景加 `24.dp` 手账方格、按钮对齐 `48.dp` 规范、「使用 QQ 账户继续」改 QQ 蓝胶囊栏 + 红围巾企鹅图标、欢迎页禁用系统返回手势、改用不透明覆盖淡入淡出彻底防漏主页、表单居中 + 条款置底、输入框下方新增带圈小 `i` 错误提示。
- **账户与安全统一（`CampusAppAccountPage.kt` / `NativeSettings.kt` / `MainActivity.kt`）**：移除旧版未登录内嵌面板，未登录点击「账户与安全」直入全屏认证流，已登录退出/注销后自动返回「我的」页面。
- **自动化验证**：本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 files / 172 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`；真机视觉与手势交互尚未实测（未验证）。

---

## 1.3.22 / 116

基于 main `cf33b5a`（本地工作区，按要求暂未提交/推送）。完成全新首屏欢迎与多步骤邮箱 / QQ 认证流程、三份法务页面内容对齐与 Apple 风格重设计及 `Glasmio v0.1.7` 升级：

- **首屏欢迎与多步骤邮箱 / QQ 认证（`CampusAccountOnboarding.kt` / `CampusAppAccountPage.kt` / `CampusAccountDialogs.kt` / `CamporaCloudApi.kt` / `QqAccountRepository.kt` / `CampusHaptics.kt`）**：重构首屏欢迎页（通用校园轮播打字机动态头部 + 逐字 `CLOCK_TICK` 轻震动 + QQ / 邮箱 / 跳过 3 按钮面板）及「邮箱 → 验证码 → 设置密码 / 密码登录」多步骤流程，统一顶部左上角 `48dp` 返回槽位、QQ 隐私授权弹窗、「此时退出不会保存进度」与「稍后设置密码」确认，并在「账户与安全」复用同一套认证面板及支持无密码账户补设密码。
- **扫一扫界面（`CampusScanner.kt`）**：标题与左侧 `48dp` 返回按钮中线对齐（`17.sp` SemiBold），未授权相机与解码中状态改为 `24.dp` 圆角卡片 + 胶囊按钮，底部选图与手电筒抬高至 `28.dp` 并居中排列。
- **后端邮箱验证码（`Campora-Cloud/server/main.py`，本地未推送）**：新增 `/v1/auth/email/start`、`/verify`、`/complete` 与 `CAMPORA_SMTP_*` 发信支持（ECS 实发邮件**未验证**）。
- **客户端（`LegalWebPage.kt` / `assets/legal/*.html` / `LegalWebSyncTest.kt`）**：扩展 `LegalHtmlParser` 支持 `LegalBlock.Highlights` 2×2 摘要卡片、`normalizeVersion()` 同步替换页脚版本号；三份离线法务页内容同步最新 `1.3.22` 真实实现与 R8 说明。
- **官网（`Campora-Cloud/website/*.html`，本地未推送）**：修复 CSP 放行 `connect-src https://api.campora.cn`，顶部与底部版本同步刷新，正文采用 Apple 隐私中心极简卡片布局与目录 Scroll-Spy。
- **Liquid Glass 子模块升级（`Glasmio v0.1.7`）**：`third_party/glasmio` 切换至 `v0.1.7`（`43e47b5`），基于新版 `GlassBottomBar.kt` 重做 `gradle/glasmio-tab-icons.patch` 保留 `LocalNavigationLensIcon` 双态图标与回退裁剪，本地编译与单测通过，真机视觉与帧率表现待验收（未验证）。
- **自动化验证**：本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 files / 172 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`；真机、线上页面与 SMTP 实发邮件尚未实测（未验证）。

---

## 1.3.21 / 115

基于 main `478976a`（`fix/rooms-ucloud-and-campus-name`）。修复北邮沙河/西土城路空教室获取异常与校区命名、加固教学云 Cookie/localStorage 会话捕获，并同步更新官网法务页双端版本号与首页 1:1 手机预览框：

- **空教室与命名**：`MobileAcademic.kt` 新增域内 `CookieJar`、无片段 `Referer` 与瞬态重试；`MobileAcademicModels.kt` 兼容无 `NODENAME` 的 `{"CLASSROOMS":{"array":false}}` 空占位；`AcademicRoomsPage.kt` 补齐切换校区防漏查逻辑并将「西土城」改为「西土城路校区」。
- **教学云作业会话**：`BuptWebSessionBridge.kt` / `BuptWebViewerPage.kt` 兼容读取 `UCLOUD_ASSIGNMENTS_URL` Cookie 与 `localStorage` 令牌、剥离 `bearer ` 前缀并优化 CAS 跳转判定与延迟捕获。
- **官网联动（`Campora-Cloud`）**：三份法务页顶部/底部同步 `.legal-app-version` 动态刷新；`website/index.html` 手机预览框按最新 `1.3.21` UI 重绘。
- **自动化验证**：本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 suites / 170 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 error / 0 warning）与 `:app:assembleDebug`；iQOO 13 真机空教室、教学云作业与覆盖安装尚未实测（未验证）。

---

## 1.3.20 / 114

基于 main `87151a4`（`chore/rename-repo-campora-android`）。将仓库更名为 `ChenDNDN/Campora-Android` 后的全部活跃地址与外链同步更新：

- **客户端与文档更新**：`CamporaCloudApi.kt`（及 `CamporaCloudApiTest.kt`）、`CampusFixedHeader.kt`、`NativeSettings.kt`、离线 `assets/legal/*.html`、`README.md` 与 `docs/TASKS.md` 统一更新为 `https://github.com/ChenDNDN/Campora-Android`，本地 `origin` 同步切换至新仓库 URL；版本号按 `AGENTS.md` 递进至 `1.3.20 / 114`。
- **关联仓库（`Campora-Cloud`）**：同步更新 `server/main.py`（`GITHUB_REPO` 与 `DEFAULT_APP_VERSION.downloadUrl`）、`server/tests/test_api.py` 及官网 `website/*.html`。
- **自动化验证**：本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 suites / 170 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 error / 0 warning）与 `:app:assembleDebug`；iQOO 13 真机外链与覆盖安装尚未实测（未验证）。

---

## 1.3.19 / 113

基于 main `66617b4`（分支 `feat/simple-term-picker`）。完成点选式下拉学期选择器、空闲教室查询优化及空教室页面样式重构，以及参考 `5upernova-heng/ucloud_plus` 的教学云作业同步、页面重设计与旧入口/冗余代码清理：

- **下拉学期选择器**：`AcademicPages.kt` 抽出 `academicTermOptions()`、`academicTermLabel()` 与基于 `CampusOverflowMenu` 的新版 `AcademicTermPicker`（左标题 + 右当前学期与箭头），`AcademicExamsPage.kt` 与 `Grades()`（含离线备份视图）统一接入。
- **空闲教室查询与页面重构**：`MobileAcademic.kt` / `MobileAcademicModels.kt` / `MobileAcademicRepository.kt` 对齐参考客户端改用 `POST` + `/sjd/#/restClassroom` `Referer` + `Cache-Control: no-store`，新增拼接错误 JSON 检测与字段容错；`AcademicRoomsPage.kt` 独立重构 `Rooms()` 界面对齐「日常」规范，支持双校区 `44.dp` 分段切换与刷新、胶囊搜索、「仅看当前起 / 避开我有课」过滤、`24.dp` 汇总与折叠节次卡（按教学楼分组流式展示教室）及底部来源页脚。
- **教学云作业 Cookie 优先同步、`24.dp` 页面与冗余清理**：`BuptWebSessionBridge.kt` / `BuptWebViewerPage.kt` / `Data.kt` 利用 `auth.bupt.edu.cn` 加密 `CASTGC` 在后台受限 WebView 自动签发并从网页实时捕获 `iClass-token` + `iClass-uuid`（解除 `CAMPUS_UCLOUD_CLIENT_ID` 阻塞）；`BuptUcloudClient.kt` / `BuptUcloudRepository.kt` 在 `/ykt-site/...` 接口仅发 `Blade-Auth`、在 `POST /ykt-site/work/student/list` 请求体补齐 `userId`、支持 MD5 签名附件下载（`oauthKey`）及有界并发（`Semaphore(4)`）同步；`AcademicAssignmentsPage.kt` / `MainActivity.kt` 提供分段状态筛选、课程下拉、摘要卡、可展开详情卡与 `assignmentDetails_fullpage` 直达；清理 `AcademicPages.kt` 未使用 `Snapshot()` 及 `SchoolAccountPage.kt` / `NativeSettings.kt` / `CampusHubPages.kt` / `CampusHome.kt` 中重复的旧版教学云同步与免密作业入口。
- **自动化验证**：`MobileAcademicModelsTest`、`AcademicRoomsTest` 与 `BuptUcloudAndSessionTest` 新增学期逻辑、教室解析、loopback 请求、课表过滤、`ucloud_plus` 会话/签名下载/请求体与作业筛选单测；本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 suites / 170 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 error / 0 warning）与 `:app:assembleDebug`；iQOO 13 真机交互与覆盖安装尚未实测（未验证）。

---

## 1.3.18 / 112

基于 main `1cb18b2`（`fix/notice-reonline-visibility`）。修复常规提示用户关闭后、控制台下线再上线无法重新显示的问题：

- **客户端复合键与清理机制**：`CamporaCloudApi.kt` 为 `CamporaCloudNotice` 增加 `dismissKey`（`"$id:$publishedAtSec"`），并在 `refreshNoticesIfStale()` 拉取成功后通过 `reconcileDismissed()` 清理已下线/变更公告的旧关闭记录（兼容 `init` 异步读取 `SharedPreferences` 顺序）。
- **服务端再上线刷新时间戳**：`Campora-Cloud`（`38354a3`）在公告从 `active = 0` 切换回 `1` 时更新 `published_at`，避免客户端未在空窗期拉取时错过状态重置。
- **自动化验证**：`Campora-Cloud` 通过 `pytest -v server/tests/test_api.py`（11 passed）；客户端通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 162 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 阻断错误）与 `:app:assembleDebug`；iQOO 13 真机联动与覆盖安装尚未实测（未验证）。

---

## 1.3.17 / 111

基于 main `7b91d87`（`fix/auth-button-pinned-notice-scroll`）。修复认证按钮文字不居中、推倒重设计置顶公告样式，并实现首页刷新公告自动下推与顶部锁定：

- **按钮文字居中重构**：`SettingsCapsule.kt` 抽出 `CampusCenteredButtonText`（去字体上下留白、居中行高与无上下挤占内边距）；`SchoolLoginPanel.kt`、`NativeSettings.kt`、`MobileAcademicPage.kt` 与 `CampusHome.kt` 全宽认证/操作按钮统一水平与垂直绝对居中。
- **置顶公告与普通公告视觉分层**：`CampusHome.kt` 去掉左竖条与圆圈字母徽标；置顶公告改用「矢量图钉眉标 + 日期 + 克制语义柔光渐变 + 细亮边」卡片且无关闭按钮，普通公告保留纯净白/深灰卡与右上角关闭。
- **首页公告下推与顶部锁定**：`CamporaCloudApi.kt` 增加 30 秒节流 `refreshNoticesIfStale()`，`MainActivity.kt` / `CampusHome.kt` 在进入首页与恢复前台时静默刷新；`Page` + `CampusHome` 永久锚定顶部公告槽位，在用户处于顶部附近时展开公告下推现有卡片并锁定在 `(0, 0)`。
- **自动化验证**：本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 161 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 阻断错误）与 `:app:assembleDebug`；iQOO 13 真机表现与覆盖安装尚未实测（未验证）。

---

## 1.3.16 / 110

基于 main `5129d3c`（`fix/ui-login-legal-bus-notices`）。修复认证按钮动画、法务版本号同步、班车偶发空白、登录页单屏排版与置顶公告控制：

- **认证按钮与登录页精简**：`SchoolLoginPanel.kt` 修复 `CampusActionSpinnerButton` 内层 `AnimatedContent` 尺寸与对勾变形；`CampusAppAccountPage.kt` / `CampusAccountDialogs.kt` 紧凑化单屏布局、移除登录前后「隐私政策」与「撤回 QQ 授权」胶囊及确认弹窗，并用可换行 `AnnotatedString` + `LinkAnnotation.Clickable` 完整显示三份协议。
- **法务与班车稳定性**：`LegalWebPage.kt` 强制网络直连拉取并用 `normalizeVersion()` 对齐当前应用版本；`Data.kt` 与 `CampusHubPages.kt` 并发加载参考数据并增加 `Bus()` 资源兜底与稳定 `remember` 键，消除班车内容偶发消失。
- **首页公告与控制台联动**：`CamporaCloudApi.kt` 持久化非置顶关闭记录并保护置顶公告不可关闭；`CampusHome.kt` 优化语义色条样式与关闭退场动画；`Campora-Cloud`（`3084ada`）同步补齐 `pin_order`、单条置顶/取消置顶与双端排序控件。
- **自动化验证**：本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 160 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 阻断错误）与 `:app:assembleDebug`；iQOO 13 真机交互与覆盖安装尚未实测（未验证）。

---

## 1.3.15 / 109

基于 main `b73dec9`（`fix/bupt-shahe-rooms-campus-id`）。修复北邮沙河校区空闲教室查询失败问题并补齐页面刷新体验：

- **沙河空闲教室接口修正**：`MobileAcademic.kt` 抽出 `mobileCampusId()`，将沙河校区 `todayClassrooms` 请求参数从 `"02"` 修正为实测有效的 `"04"`（西土城维持 `"01"`）。
- **错误透传与页面刷新**：`MobileAcademicRepository.kt` 保留安全的解析/接口失败文案不再一律吞为网络错误；`AcademicPages.kt` 的 `Rooms()` 补齐 `AcademicRefreshStatus` 刷新栏与失败提示。
- **自动化验证**：本地通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 158 tests 全通过，0 failed / 0 skipped）、`:app:lintDebug`（0 error / 0 warning）与 `:app:assembleDebug`；iQOO 13 真机沙河空闲教室实测与覆盖安装尚未实测（未验证）。

---

## 1.3.14 / 108

基于 main `2a2aab2`（`refactor/split-large-files-and-r8`）。完成 `#7` 大文件按领域拆分与 `#8` 全量 R8 优化混淆及 `mapping.txt` CI 归档：

- **文件拆分重构（#7）**：保持单 `:app` 模块及根包 `cn.campora.app` 入口组件不变，拆出 `feature/home/CampusPagePrimitives.kt`、`feature/home/CampusHubPages.kt`、`feature/academic/AcademicPages.kt`、`data/CampusBackupRepository.kt`、`data/QqSessionStore.kt`、`feature/account/CampusAccountDialogs.kt` 6 个职责文件并清理冗余导入；`MainActivity.kt` 降至 760 行、`Data.kt` 降至 480 行、`QqAccountRepository.kt` 降至 1084 行、`CampusAppAccountPage.kt` 降至 869 行（`NativeSettings.kt` 维持 1092 行）。
- **全量 R8 与映射归档（#8）**：`app/proguard-rules.pro` 移除 `-dontobfuscate`、`-dontoptimize` 与 `cn.campora.app.**` 全量保留，增加 `-renamesourcefileattribute SourceFile`、`-keepattributes SourceFile,LineNumberTable,...` 与 `com.tencent.tauth.IUiListener` 精准规则；`.github/workflows/build-apk.yml` 在 `main` 签名构建后上传 `Campora-mapping-<version>` Artifact（`if-no-files-found: error`），公开 Release 附件维持纯净。
- **自动化验证**：本地完成 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 157 tests 全通过，0 failed / 0 skipped）、`:app:lintDebug`（0 error / 0 warning）、`:app:scanRuntimeLicenses`、`:app:assembleDebug`、`:app:assembleRelease`（无签名全量 R8 包 15,558,427 bytes / 14.84 MB，较 `1.3.13` 缩减 30.6%；生成 63.43 MB `mapping.txt`，0 条缺失规则）与 Debug/Release SFCompose 校验；iQOO 13 真机覆盖安装、QQ 回调及全量 R8 实机交互尚未实测（未验证）。

---

## 1.3.13 / 107

基于 main 518dbda（`fix/account-backup-reminder-legal-sync`）。完成静态审阅高/中优先级与性能问题修复及法务文档在线同步：

- **账户安全与异步持久化（#1、#5、#6）**：`CamporaCloudClient` 抽出 `CamporaCloudGateway` 并传播 `CancellationException`（OkHttp 请求随协程取消）；`QqAccountRepository` 抽出 `QqSessionPersistence`（`QqSessionStore` 迁移至 `Dispatchers.IO + Mutex`），统一追踪/取消请求协程、引入 `sessionGeneration` 与账号身份校验及序列化持久化队列，存储写入失败不再误报成功；新增 `CloudSessionsState` 五态状态机并在 `CampusAppAccountPage.kt` 精准处理加载/失败/会话失效状态。
- **本机备份导出与隔离（#2）**：新增 `CampusBackupBuilder` 与 `BackupCodec.encodeValidated`（`MobileAcademicModels` 补齐 `source`），支持导出当前账号/学校作用域内的实时与缓存课表/成绩/考试/空教室/教学云作业（自动脱敏 `accountLabel` 与凭据过滤、空数据拒绝导出、导入编解码往返校验、跨校/跨学号隔离）。
- **教学云会话同步（#4）**：`SchoolIdentityStore` 增加内部锁，`BuptUcloudRepository` 引入 `TeachingSessionCoordinator`（`Mutex` 互斥刷新、`schoolGeneration` 与学号校验、服务器拒绝 `UcloudSessionRejected` 强制绕过有效期窗口刷新，全失败即清空旧会话）并与 `CampusViewModel.refreshSchoolSession()` 保持会话同步。
- **提醒来源解耦（#3）**：在 `ReminderPlan.kt`、`ReminderSettings.kt` 与 `ReminderEngine.kt` 抽出 `ReminderSyncPolicy` / `ReminderSyncSpec`，解除教学云作业与班车提醒对 `mobile.connected` 的耦合，按数据源独立更新/清理提醒并强化通知去重键。
- **法务文档在线同步**：同步更新 `app/src/main/assets/legal/{privacy,terms,licenses}.html`，升级 `LegalWebPage.kt` 为缓存优先 + 后台静默 HTTPS 拉取 `https://campora.cn/{privacy,terms,licenses}`，新增 `<span class="eyebrow">`、`<code>` 与页脚内链导航支持。
- **自动化验证**：本地完成 44 组共 157 项单元测试（全部通过）、`lintDebug`、`assembleDebug`、`assembleRelease`（无签名 R8 裁剪包）、`scanRuntimeLicenses` 与 SFCompose 校验；iQOO 13 真机覆盖安装与端到端交互尚未实测（未验证）。

---

## 1.3.12 / 106

Liquid Glass 标签栏胶囊内的文字与实心图标共用前景色，浅色模式为 `#1C1C1E`，深色模式为 `#F5F5F7`。胶囊外保留原有文字和镂空图标配色。覆盖范围跟随手势变化，详见 [LIQUID_GLASS.md](LIQUID_GLASS.md)。

---

## 1.3.11 / 105

Liquid Glass 标签栏按胶囊实际覆盖范围显示经典选中态图标，外侧保留原镂空图标。经典栏和透镜共用绘图逻辑，保留文字配色和玻璃动效。实现和验收项目见 [LIQUID_GLASS.md](LIQUID_GLASS.md)。

---

## 1.3.10 / 104

基于 main fdec603（PR #79 仓库规范化与后端私有化拆分后）。完成 `:app` 单模块按领域分包重构：将原平铺在 `cn.campora.app` 根包下的 51 个主源码文件与 32 个单元测试文件整理至 `design`、`motion`、`navigation`、`data`、`school`、`feature.{academic,home,account,settings,scanner}`、`reminder` 11 个领域子包，并将 `AndroidManifest.xml` 声明的入口组件（`MainActivity`、`ReminderReceiver`、`SchoolAuthCallbackActivity`）独立保留于 `cn.campora.app` 根包以保障覆盖安装与系统广播 100% 兼容，同时清理遗留空目录 `bupt/` 与 `tust/`。无功能逻辑变更，真机覆盖安装验收待实测（未测试）。

---

## 1.3.9 / 103

基于 main bc6f450（1.3.8 / 102）。修复首页顶栏重复内边距导致的标题截断与公告关闭跳变动画；以课程表 `44dp` 灰槽白滑块为基准统一考试、班车三页风格并消除两校区发车卡高度差；修复 `CampusActionSpinnerButton` 隐形裁切框与教务登录页底部「刷新中」残留；「账户与安全」分类标题收紧至 `6dp`、云端同步改为后台静默自动完成、登录页改为默认未勾选的 QQ 合规隐私勾选框；全站高危确认框统一升级为 `28dp` 双胶囊弹窗并补齐断开教务/删密码/撤回授权二次确认，全面柔化全站生硬技术文案。

---

## 1.3.8 / 102

基于 main 2740887（1.3.7 / 101 + 8 位数字 Campora ID #76）。首页顶栏居中展示品牌/学校简称与日期教学周并移除内容区旧问候块；升级首页公告为极简原生语义横幅（支持级别色点、置顶微标、展开与折叠关闭）；修复经典底栏「我的」图标头部比例与多行课程抽屉彩色竖线自适应高度；升级 QQ 头像至 640px 高清图；新增「编辑资料」云端头像裁剪上传/恢复 QQ 头像/清除头像/修改昵称，重构「账户与安全」专注 Campora ID、登录方式（含改密）、会话设备管理与高危注销；班车页删除 8.27–9.4 旧时段并重构为方向切换 + 今日下一班倒计时概览 + 精修周表；同步升级服务端 API 与 `campora.cn/admin` 控制台（用户深度管理、审计日志、系统监控维护、公告增强与 SVG 趋势图）。

---

## 1.3.6 / 100

基于 main 0f08ec9。恢复经典主题底栏原单层 `15dp` 底部渐进模糊（顶部继续保留 `6dp → 18dp` 两段式渐进高斯模糊）；新增 `CampusHintNote` 统一为全站所有小字提示前置透明底圆圈感叹号 `(!)`；取消设置页、学校页及其全部子页（含法务页）退出时的滑动位置记忆；日常频道调整抽屉关闭下滑手势并改为拖动草稿预览、松手再正式提交排序；在设置页「通知」下方新增「个性化」独立入口（承接外观、标签栏、应用图标），「常规」保留触觉反馈与日常频道；新增 `AcademicExamsPage.kt` 按课程表胶囊工具栏 + `24dp` 卡片 + 左侧彩色竖条 + 倒计时徽章风格重构考试页面；同步更新服务端/官网默认版本号并发布 GitHub Release `v1.3.6`。

---

## 1.3.5 / 99

基于 main 77d3c73。全栈上线 `Campora ID` 统一账户体系（`server/main.py` 无损迁移 SQLite `users` 表支持邮箱+密码注册/登录、QQ 一键注册/登录、双向绑定/防冲突/至少保留一种登录方式解绑与修改昵称；客户端「账户」更名为「账户与安全」并新增可跳过的首次进入账户引导页）；彻底修复 `.spatialBlur().background(bg)` 顺序使全站顶部/底部渐进模糊 100% 统一并升级为 `6dp → 18dp` 两段式渐进高斯模糊 + `48%` 通透遮罩 + 全站 `78dp` 顶栏高度；右侧首字母选择栏改为贴右 `18dp` 紧凑垂直居中排布；修复开启震动反馈后长按日常顶栏震动 3 次的问题，并将日常频道排序升级为长按拖动排序；同步更新 `website/index.html` 与发布 GitHub Release `v1.3.5`。

---

## 1.3.4 / 98

基于 main 7d436f5。统一设置首页及全部子页（含法务页）顶部模糊至主页面标准（`topHeight = maxOf(safeTop + 80.dp, 112.dp)` + `.background(bg)` + `mainHeaderBrush(80.dp)` 平滑遮罩 + 状态栏防误触层）；将设置页搜索框与关闭圆钮的阴影/描边完全对齐顶栏悬浮圆钮规范（浅色纯白无边框 + `Content 0.85f` 轻影，深色无影 + `0.5dp` 6% 白边，修复关闭圆钮双重 alpha 衰减并锁定 `X` 形态收回不变形为放大镜）；将课程表基准行高由 `54dp` 压缩至紧凑单屏 `40dp`（表头 `42dp`，保留左侧 3 行时间与不透明全显课程块）。

---

## 1.3.3 / 97

基于 main a0504d2。完成 Android 端对接 `https://api.campora.cn`（QQ 账户本机优先 + 后台静默云端同步、云端账户 ID 展示、退出会话吊销与「注销云端账户」、启动静默检查更新与「关于」页手动检查更新弹窗、首页可关闭活跃公告条）；同步更新应用内 `privacy.html` / `terms.html` 如实披露云端存储与注销权利；新增仓库 `website/`（`campora.cn` 旗舰官网 + 与 App 同步的法务页与 `assetlinks.json`）与 `server/`（无密钥 FastAPI 后端、Caddyfile 与 `deploy.sh` 一键部署脚本），并发布公开 GitHub Release `v1.3.3`。

---

## 1.3.2 / 96

基于 main 298859a。统一清理遗留 `campus-assistant` 标识并将仓库/帮助链接更新为 `https://github.com/ChenDNDN/Campora`（QQ 加密 AAD 平滑双读迁移）；为「教务查询」顶部补齐校名校徽，并修复「学校」↔「统一身份认证」↔「教务查询」转场在列表未置顶时头部产生位移的问题；升级课程表课程块为不透明盖线并完整显示课程名与地点、去除底部大卡片提示改为附于课表下方的小字；按旗舰卡片层级重排「关于」页；更新学校/错误码页右侧 A–Z 首字母索引与水滴气泡适配深浅色；统一「我的」页已认证/已连接绿色状态；升级统一身份认证与连接移动教务共用自定义圆角转圈与打勾反馈按钮；重构「日常」顶栏左返箭头为无背景随滑渐显且边缘模糊右移，新增 5 频道（至少保留 1 个）排序与增减双入口（长按顶栏 + 设置 › 常规 › 日常频道）；统一深浅色下设置页搜索框与关闭圆钮边缘与阴影一致性。

---

## 1.3.1 / 95

基于 main 071cf70。完成学校专属 `.kt` 文件按英文缩写标准分包（`cn.campora.app.school.bupt` 与 `cn.campora.app.school.tust`）；针对北邮升级统一身份认证会话加密持久化（CAS `CASTGC` Cookie + 教学云会话含 `user_id` + 可选「保存统一认证密码」默认关闭），新增 `BuptWebSessionBridge` 与 `*.bupt.edu.cn` 免密校内网页查看器（直达教学云作业与官方通知，退出一键清空）；新增 `BuptUcloudClient` / `BuptUcloudRepository`（GitHub Actions Variables/Secrets 注入 OAuth 客户端配置、本机加密缓存），并打通「日常 › 作业」课程/状态双筛选、按需详情加载、首页待完成作业与 1 小时截止提醒。详见 [API.md](API.md) 与 [SCHOOL_AUTH.md](SCHOOL_AUTH.md)。

---

## 1.3.0 / 94

基于 main 08afd3b。完成全站 UI 1.3.0 旗舰级统一：恢复设置页与「我的」页 `27dp` ChatGPT 大小胶囊并将设置垂直间距收紧至 `18dp`、合并「常规」与「学校」分组大胶囊、消除「应用图标」双层套卡；将全部业务页（功能/成绩/考试/作业/空教室/班车/通知/地图/门控）统一升级至 `24dp` 无边框白卡 / OLED 6% 高光细边卡与胶囊筛选芯片；按苹果日历轻盈风重构课程表与班车表；全站统一顶栏悬浮圆钮材质，补齐首页上课实时进度条与校园服务图标底托，统一课程详情自适应面板与教务自定义卡片弹窗。详见 [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md)。

---

## 1.2.36 / 93

基于 main 5f35a56。将 30 个 UI 控件图标转为 `res/ui/xml/ui_ic_*.xml` 自定义 `<glyph>` XML（留在 `APK/res/` 可查看 XML 但不可预览图像，运行时由 `UiGlyphLoader.kt` 缓存加载）；调轻经典底栏选中色（`#E5E5EC` / `#1E1E21`）；实现「学校」↔「统一身份认证」转场校徽校名静止固定；重构全站深浅色至 Apple iOS + ChatGPT 风格（浅色 `#F2F2F7` + 无边框纯白卡；深色纯黑 `#000000` + `#1C1C1E` 6% 白高光细边）；更新三份法务文档并将 `LegalWebPage.kt` 改为原生 Compose 阅读器接入设置页同款顶部模糊；按大厂卡片层级重构 `CampusAppAccountPage.kt`（含 `#12B7F5` QQ 登录主按钮）。详见 [RESOURCES.md](RESOURCES.md) 与 [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md)。

---

## 1.2.35 / 92

基于 main d4ca5e5。将 30 个 UI 控件 XML 归位源码 `res/ui/drawable/` 但保持不进入 Android `res.directories`（APK `res/` 维持 12 文件、0 控件 XML 预览）；统一按钮返回与系统手势返回曲线（普通页 50/50 对称淡入淡出 + 同源弹簧，扫一扫 320ms 舒缓淡出）；经典底栏高亮改为与图标同帧即时达到最亮；浅色画布调至 `#EFEFF4` 拉开白卡层次；「学校」页对齐统一身份认证页垂直排布；「关于」页整合 Campora 介绍至上方、按钮置于下方。

---

## 1.2.34 / 91

基于 main edfa9d3。将 30 个自研 UI 控件矢量 XML 从 `res/ui/` 迁出至 `app/src/main/icons/ui/`，改由 Gradle 缓存任务 `GenerateUiVectorsTask` 在编译期生成 `CamporaUiVectors` 编入 DEX，彻底消除 APK `res/` 中的控件图标 XML 预览（Release APK `res/` 缩减至 12 个系统必需文件，并继续执行 AAPT2 资源名折叠混淆）。详见 [RESOURCES.md](RESOURCES.md)。

---

## 1.2.33 / 90

基于 main ece0f2b。升级深浅色中性色阶（浅色 `#F5F5F7` 画布 + `#FFFFFF` 浮起卡片；深色 `#0E0E10` OLED 碳黑画布 + `#1C1C1E/#262628/#2C2C2E/#3A3A3C` 层级），并将 Liquid Glass 底栏调校为 `24dp` 留白 / `368dp` 上限悬浮岛与 `0.18f` 微清透扩散。

---

## 1.2.32 / 89

基于 main 89f118b。完成 7 域 `res/` 单一真源（`brand_paths.xml`、`*_strings.xml`、`theme_colors.xml`、`system_keep.xml`）、30 个静态 Kotlin UI 矢量迁入 `res/ui/drawable/`、`assets/school/bupt/` 按域归类，以及 Release 无混淆仅裁剪 R8 资源瘦身（保留 AAPT2 路径缩短，剔除 2.2MB+ 第三方无用资源）。规范详见 [RESOURCES.md](RESOURCES.md)。

---

## 1.2.31 / 88

Liquid Glass 回到 1.2.29 的效果，直接引用未修改的 Glasmio 0.1.6。版本与交付记录见 [#57](https://github.com/ChenDNDN/campora/issues/57)。

---

## 1.2.30 / 87

基于 e691722。底栏使用显式 Clear 材质和原分辨率背景，移除透镜额外柔化。构建补丁见 [Liquid Glass](LIQUID_GLASS.md)，验证记录见 [#55](https://github.com/ChenDNDN/campora/issues/55)。

---

## 1.2.29 / 86

基于 main 0a99db9，Liquid Glass 两种外观共用 Clear 扩散量。构建与测试见 [#53](https://github.com/ChenDNDN/campora/issues/53)。

---

## 1.2.28 / 85

基于 main 831e3af。按用户参考图取消玻璃底栏的全宽渐进模糊，使用分模式的固定前景色、蓝色选中项和两档玻璃扩散量。保留四个标签和经典模式。[#51](https://github.com/ChenDNDN/campora/issues/51) 跟踪验证。

---

## 1.2.27 / 84

基于 main 7ef4ac9。删除减少透明度及旧偏好，更新玻璃标签栏的背景明暗适配、底部滚动过渡和宽屏边距。经典模式不变。构建与真机状态见 [#49](https://github.com/ChenDNDN/campora/issues/49)。

---

## 1.2.26 历史版本：回归中性极简配色

- 分支：chatgpt/neutral-minimal-palette-1.2.26；基于 main 1.2.25 / VersionCode 82。
- 撤销 1.2.25 翡翠绿 UI 特征色及象牙白 / 绿灰色调；浅色恢复白色与浅灰，深色恢复中性石墨灰，主要交互使用黑白灰。
- 不恢复北邮蓝；原始品牌图标、校徽与第三方服务品牌色保持不变。
- Liquid Glass 保留固定 Glasmio 0.1.6 默认 Regular 扩散配方（0.5）、adaptiveColorScheme、原生背景采样、Control Lens、折射与弹簧动画；选中内容改用中性色。
- 保留持久化「减少透明度」偏好，默认关闭；Classic 模式不受该设置影响。减少动态效果继续遵循 Android / Compose 系统动画缩放。
- PR CI 与 iQOO 13 真机视觉验收待完成；不得把 Glasmio 的 Android 实现宣称为 Apple 引擎像素级一致。

---

# 当前主线状态（Campora 1.2.24 / VersionCode 81）

- **仓库与分支**：`https://github.com/ChenDNDN/campora`；`main` 为唯一长期主分支；1.2.26 中性配色调整在临时分支 `chatgpt/neutral-minimal-palette-1.2.26` 验证后按保护规则合并。
- **基准与工具链**：应用名 **Campora**，`applicationId` / `namespace` / Kotlin 包统一为 `cn.campora.app`；`versionName = "1.2.25"`、`versionCode = 82`；`minSdk = 31`、`targetSdk = 36`、`compileSdk = 37.1`、AGP 9.4.1 / Gradle 9.6 / JDK 21；`third_party/glasmio` 固定在 `v0.1.6`。
- **最新改动（1.2.24）**：统一 `<application>` 与 `.LauncherDark` 共用 `@mipmap/ic_launcher`（APK 与桌面 1:1）；新增 `768×768` 居中 `24dp` 原生通知小图标 `ic_stat_campora.xml` 并接入 `ReminderEngine`；将 `app/src/main/res/` 重构为 `brand/`、`launcher/`、`notification/`、`school/`、`theme/`、`system/` 6 域目录并固化于 [RESOURCES.md](RESOURCES.md) 与 `AppIconTest`。
- **构建与签名**：固定签名 Alias 为小写 `campora`，六项仓库 Secrets 与 QQ 互联配置均已生效；1.2.25 的 PR CI、正式 V2+V3 Release 构建与真机测试以对应 Actions 运行结果与设备实测为准。

---

# 1.2.23 / 80 通知图标

[#42](https://github.com/ChenDNDN/campora/issues/42) 跟踪 OriginOS 系统图标与原子通知改用原始矢量，桌面样式和单色标志不变。系统负责图标外框及遮罩，需对照真实通知验收。

# 1.2.22 / 79 统一应用图标

按深浅色桌面图标统一标志比例。APK 和圆形入口复用现有桌面图标，通知、菜单、关于页与主题图标共用单色矢量。应用图标资源由 19 个文件精简为 8 个。

已静态核对资源引用。AppIconTest 覆盖图案路径、内缩与入口复用。构建及签名结果见 [#42](https://github.com/ChenDNDN/campora/issues/42)。OriginOS 显示和覆盖安装待真机确认。

# 1.2.21 / 78 通知图标尺寸

通知标题与状态栏的单色标志居中缩至 1.2.20 的 80%。应用级彩色图标另用独立资源，按相同比例缩小标志，系统应用信息等位置也可能使用它。桌面两个别名、设置预览与 SuperX 保持原样。

AppIconTest 校验图案路径、留白、填色以及应用级和桌面图标的分离。构建和签名结果见 [#42](https://github.com/ChenDNDN/campora/issues/42)。OriginOS 取图方式、外框和实机显示待确认。

# 1.2.20 / 77 通知图标

通知中心与状态栏使用透明底 Campora 单色标志，复用深浅色品牌图的两条路径，去掉旧学士帽。vivo / iQOO SuperX 在生成课程通知时读取已启用的深浅色桌面图标。升级时刷新仍在通知栏的有效提醒，保留已划掉提醒的去重记录。

新增通知轮廓与深浅色映射测试。构建及签名结果见 [#41](https://github.com/ChenDNDN/campora/issues/41)。iQOO 13 实机效果、原子通知准入与覆盖安装待验证。

# 1.2.19 / 76 桌面图标

深色、浅色桌面图标沿用 Campus Assistant 1.2.15（`2c33ce7`）的 `16.6667%` 四边内缩，复用 Campora 原有矢量预览图。普通与圆形入口共用对应前景。系统主题单色图标恢复原版 mdpi 至 xxxhdpi 五档资源。设置预览、包名与签名配置不变。

已比对 1.2.13 和 1.2.15 的图标引用与前景资源。构建与签名结果见 [#40](https://github.com/ChenDNDN/campora/issues/40)，iQOO 13 桌面显示与覆盖安装待真机验证。

# 1.2.16 / 73（Campora 品牌与 Android 全量身份迁移）

[Issue #35](https://github.com/ChenDNDN/campora/issues/35) / [PR #36](https://github.com/ChenDNDN/campora/pull/36)：所有者已确认品牌 Campora、Android applicationId `cn.campora.app`、iOS Bundle ID 规划 `cn.campora.app`、HarmonyOS bundleName 暂定 `cn.campora.harmony`。Gradle namespace、全部 Kotlin 源码与测试包已统一迁移为 `cn.campora.app`。已接入所有者上传的深浅色品牌矢量图标与单色图层，桌面名/关于页/法律文案更新；QQ 与学校 App Links 文档切换至新包名和证书指纹。Release V2+V3，V1/V4 关闭。完整 Kotlin / 测试 / Macrobenchmark 包迁移已提交：58 个主程序 Kotlin 文件、33 个单元测试文件、1 个 Macrobenchmark 文件全部完成。新 JKS 已由所有者生成，Alias 小写 `campora`，MD5/SHA-256 记录于 `docs/SIGNING.md`。备份导入与导出均严格限定 `cn.campora.app`，拒绝其他应用标识，不提供旧版备份迁移。后续所有者已完成六项签名 Secrets 与 QQ 互联控制台更新，PR #36 已合并入 `main`（`5215391`）并自 1.2.16 起通过固定签名 Release CI。

# 1.2.15 / 72

[Issue #33](https://github.com/ChenDNDN/campus-assistant/issues/33)：普通页退出严格逆向采样进入曲线，42%/58% 内容交接；预测返回共用视觉规则；扫一扫恢复 220ms 原地覆盖淡入淡出。单一控制器、卡片关闭后导航保留。上版 1.2.14 main #146 已完成正式签名构建。新版 CI、签名及实机验收待确认。所有者已启用 GitHub Auto-merge，满足 CI 保护要求后自动合并。

# 1.2.14 / 71

[Issue #31](https://github.com/ChenDNDN/campus-assistant/issues/31)：所有者选择 Campus Motion 2.1 方案 B，保持全局单控制器，普通页面 5% 位移与 42% fade-through 交接，不透明预测返回；主页、设置右上角卡片先收回后跳转，访问作用域隔离。上版 1.2.13 main #144 已完成正式签名构建。新版 CI、签名、真机验收待确认。

# 1.2.13 / 70

[Issue #29](https://github.com/ChenDNDN/campus-assistant/issues/29)：Campus Motion 2.0 和快捷卡片生命周期修复。上版 1.2.12 main CI #141 成功。首轮 CI #142 通过。同一 PR #30 追加全局 CampusMotionController、真实前页预测返回、共享固定顶/底栏进度；替换普通 NavHost/设置 AnimatedContent 的页面级独立时钟，保留业务作用域和各标签独立栈。追加提交的 CI、正式签名、设备验收待确认。

# 1.2.12 / 69

[Issue #27](https://github.com/ChenDNDN/campus-assistant/issues/27) 跟踪固定顶部按钮和跨页面 Campus Morph。CI、正式签名和真机验收待确认。上版 1.2.11 main 构建 #139 已通过。

# 1.2.11 / 68

PR #26 同版包含深色 accent 与首轮 Campus Morph，尚未宣称 CI / 真机通过。

[Issue #25](https://github.com/ChenDNDN/campus-assistant/issues/25) 跟踪深色 Liquid Glass 底栏 accent 提亮。CI、签名及真机验收待确认。

# 1.2.10 / 67

[Issue #23](https://github.com/ChenDNDN/campus-assistant/issues/23) 跟踪方案 A 石墨灰深色主题。CI、正式签名及真机覆盖验证待确认；课表网格优化仍待选择。

# 1.2.9 / 66

[Issue #21](https://github.com/ChenDNDN/campus-assistant/issues/21) 跟踪课程详情底部面板、功能标签、通知与权限管理顺序。课表网格优化方案待选择。

# 1.2.8 / 65

[Issue #19](https://github.com/ChenDNDN/campus-assistant/issues/19) 修正页面位移为 15%。1.2.7 已合并并完成签名和模拟器覆盖验收。

# 1.2.7 / 64

[Issue #17](https://github.com/ChenDNDN/campus-assistant/issues/17) · [PR #18](https://github.com/ChenDNDN/campus-assistant/pull/18)。本地课程动态通知、可选考试/作业/班车提醒、扫码和页面交互已实现。[首轮 CI](https://github.com/ChenDNDN/campus-assistant/actions/runs/49090510850)通过。主线发布记录与设备实测见关联 PR。原子通知待厂商准入与真机确认。

# 1.2.4 / 61 候选

[PR #12](https://github.com/ChenDNDN/campus-assistant/pull/12) 调整转场、课表、日常页、首页、班车、地图和相机预览。包名、签名配置、业务接口与当前备份协议不变。设备验收见 [TESTING.md](TESTING.md)，尚无真机结果。

# 1.0.33 Glasmio theme migration candidate

- Actual Glasmio 0.1.6 upstream, source reference 8cd9a9416a3a57dad41dc43f5d4c4137d9006e13. Replaces custom Haze/AGSL bottom bar, deletes GlassMotion/GlassAgslLens/LiquidGlassBottomNav and their tests. Classic UI remains selectable. Theme labels: 经典 / Liquid Glass. Appearance (system/light/dark) remains independent.
- DataStore migrates navigation_style=glass to design_theme=liquid_glass, waits for successful persistence before starting a new MainActivity task; new activity reloads saved appearance and design. No process kill or data deletion.
- Build candidate changes minSdk 26 -> 31, compileSdk 37.1, AGP 9.4.1, Gradle 9.6, JDK 21, Kotlin compose plugin 2.4.21 and Compose BOM 2026.09.00 to match upstream. targetSdk and fixed-signature configuration remain unchanged. This intentionally stays in PR until owner accepts Android 8–11 installation loss and CI validates the artifacts.
- Main tabs, backdrop host, header, drawer sheet, shared page/card/list, settings rows/preferences, search/header, confirmation dialogs and basic school credential fields use Glasmio in Liquid Glass mode. Some bespoke course grids, scanner, maps, school picker, auth controls and business detail layouts still need visual audit/conversion. Native navigation stack remains Navigation Compose, not Navigation3; original screen animations retained where not migrated. This is a partial migration, not complete one-to-one replacement.
- Upstream Apache-2.0 applies to original code; third-party icon assets / Apple artwork have separate terms. No SF Pro font or upstream demo wallpapers copied. Review AAR asset redistribution before release; keep upstream legal notices.
- CI and physical device verification pending. Upstream 0.1.6 artifact availability has not independently been verified. Test theme persistence/restart, both themes, API31 and API33+, all business routes, IME, modal backdrop, signing and upgrade. Do not merge if incompatible.

# 项目状态

当前基准：Campora 1.2.16 / VersionCode 73，包名与 namespace `cn.campora.app`。
历史验证基准：`2c5f0a4d297eb568f63a836ea6d86882cd26f8fb`，[Actions 48246103170](https://github.com/ChenDNDN/campus-assistant/actions/runs/48246103170)。
- 单元测试通过；Debug APK 构建、签名、包名和版本、ZIP 完整性验证通过；[Artifact](https://github.com/ChenDNDN/campus-assistant/actions/runs/48246103170/artifacts/16256004717)。
- 实际 Lint 失败：MainActivity.kt 的 Scaffold content padding 未使用。历史 workflow 设置非阻断，故总体绿色不等于全部检查通过。
- 本次拟修复 Scaffold padding，改用 Wrapper、PR CI、阻断 Lint。以本 PR 对应 Actions 的实际结果为准，不能提前认定修复已验证。
- 真机、覆盖升级、上传 APK 与 CI 产物一致性仍待验证。Debug 临时签名不保证跨 runner 安装升级；稳定发布签名需所有者安全配置。
- 功能状态见 KNOWN_ISSUES.md；新品牌图标禁止北邮蓝作为设计基础，尚未选择最终方案。

## 界面修复任务
PR #2 已通过 CI 并合并。新分支 chatgpt/refine-drawer-and-search 处理 5 项用户界面反馈，当前测试以新 PR 对应 Actions 为准，真机验证待进行。

## 版本与签名
PR #3 已通过 CI 48254911533 并合并（0929d7b24443916e2424c1a67b2762aac90672d4）。待发布 1.0.1 / 2；固定签名发布流程及版本门禁已提交，Secrets 配置、发布构建及真机升级待验证。详见 SIGNING.md。

## 1.0.2
PR #4 已合并（21f7ccbb8b0e8e42dd497d8649d6f6d884fe6b74），其 PR CI 48256042843 成功；固定签名尚未证实配置完成。本次 1.0.2 / 3 侧栏与设置交互修复待 PR CI 与真机验证。见 HANDOFF.md。

## 1.0.3
1.0.2 已合并，临时 Debug 预览构建成功；新版本 1.0.3/4 修改菜单样式与设置动画，CI/真机验证待完成。固定签名状态待确认。

## 1.0.4
所有者已授权本次直接合并 `main` 并配置完成仓库签名 Secrets。实现新深色/浅色品牌图标（默认深色，含 Adaptive Icon + monochrome）、设置「应用图标」独立子页（移除「常规」）、`onStop()` 延迟切换 `activity-alias` 及「关于」页图标联动，版本递增至 1.0.4 / 5；CI 固定签名构建与真机验证待完成。

## 1.0.5
基于 main e4bf23b4f35b56cf3719cb6a5a42f4d9f0f9ae17；1.0.4 Actions 48346720198 成功。本次直接修改 main，待固定签名 CI 与真机验证。
- 侧栏底部按钮仅透明度渐变，不再位移、缩放或模糊；按压显示局部圆形色层。
- 底部导航固定 74×48dp，选中和按压不改变尺寸。
- Adaptive Icon 直接复用设置预览图，按 108dp 层 / 72dp 可见窗口匹配标志比例；Android 13+ 使用原子别名切换。桌面外框尺寸、蒙版及主题着色由系统启动器决定。
- 设置「外观」上方新增「触觉反馈」开关，默认开启，DataStore 持久化；使用系统轻触反馈，尊重系统振动设置。
- 1.0.5 / 6；CI、真机图标和振感未验证。

## 1.0.6
基于 main 463e28a93fc11035aaca19e9a5021e5b063a09ad；1.0.5 固定签名构建 48352868932 成功。
- 底栏实心/描边共用外轮廓，保留固定尺寸；不改动导航业务结构。
- 搜索 X 与 IME 主动关闭统一由 IME hide 起点触发同一 260ms 过渡；无软键盘时直接关闭。
- 首帧等待持久化主题和初始 insets；系统窗口增加深色资源、禁用旧启动预览，API 31+ 同步应用级夜间模式。
- 删除 10 个已替换且不再引用的旧自适应前景 PNG；保留现用预览、monochrome、密度回退与地图等业务资产。不启用全量 R8 混淆。
- 业务菜单树仅设计提案，等待所有者确认后实施。CI、真机逐帧动画和冷启动未验证。

- 在所有者确认后将业务菜单重构并入 1.0.6 / 7：统一 BusinessNavigation 业务注册表、三主入口独立返回栈、首页真实离线摘要、更多分类、全业务搜索、课程详情、校园通知与个人记录独立页、设置分组。保留外部官方网页、当前备份协议、固定签名及现有视觉动画。
- 仅一个已导入课表学期可用，不伪造学期切换或实时数据；当前 CI 和设备导航状态恢复测试待验证。

## 1.0.7
- 浅色底栏取消透明黑色与浅灰的 RGB 插值，改为固定选中颜色的 alpha 过渡；离开选中态即清除背景，避免两个灰色胶囊同时出现；图标外轮廓、触觉反馈和固定尺寸不变。
- 按所有者截图采样：深色主背景 #000000，悬浮控件 #303030，选中胶囊 #1F1F1F；统一主界面、设置及冷启动窗口。保留现有功能性强调色。
- 右上角菜单替换为原生 Compose Popup：与顶部胶囊顶端、右端对齐，224dp 宽、24dp 圆角、图标与文字分行、分隔线；从右上角展开/收回，缩放与透明度共用过渡，220/170ms 为依据视频估计。保留校园业务入口，不引入 ChatGPT 聊天专属按钮。外部点击/返回关闭。
- 1.0.7 / 8；基于 1.0.6 CI 48358668589 成功，当前 CI 和真机动画对比待验证。

## 1.0.8
- 按页面路由保存列表索引和像素偏移，业务和设置页面返回时恢复；保留独立标签导航栈。页面内教室筛选及设置搜索保留，移除全局业务搜索页面、顶部/侧栏/更多搜索入口及路由。
- 主菜单自适应文字宽度，保留展开过渡；添加真实相机扫码页（ZXing、本地二维码/条码识别、授权、复制、手电筒、明确点击打开 HTTP/HTTPS 链接）。设置应用偏好新增权限管理及系统权限入口。
- 开关采用截图黑白配色、56×34dp 自定义滑块；设置搜索叉号打开统一时间轴、收起继续跟随 IME；设置右上角信息按钮弹出锚定菜单（问题反馈、帮助、隐私、开源许可、版本），实际内容按项目可用功能组织。
- 1.0.8 / 9，基于 1.0.7 CI 48457358571 成功；新 CI 和设备相机、滚动恢复与动画待验证。

## 1.0.9
- 左侧栏底部按钮在纵向拖动及惯性滚动时原地淡出，停止后原地淡入（130/190ms，按录屏估算）；不修改底部按钮位置或大小。滚动期间禁止误触。
- 三个主标签 NavHost 常驻，稳定布局只放置当前标签；取消页面互相淡出造成的空白帧，保留独立返回栈及列表位置；列表缓存按标签和业务路由隔离。
- 设置首页移除账户、应用偏好、数据管理、关于的分组小字，保留原有卡片分组和功能。
- 主界面与设置共享浮层采用有透明留白的圆角渐变软阴影，避免原生窗口阴影被矩形边界截断；菜单展开主体快速不透明，保持原锚点、宽度和动效。
- 1.0.9 / 10，固定签名保持不变；1.0.8 CI 48461788620 成功。新 CI、设备逐帧比对待验证。

## 1.0.10
- 统一 CampusElevation 视觉层级（Flat / Content / Floating / Menu / Modal），三瓣高斯衰减阴影，18 段 alpha 按 source-over 反解，兼容当前 Compose，不新增图形依赖；深色降低黑影，沿用表面与描边。已接入业务卡片、设置卡片、悬浮控件、展开菜单及导入对话框。
- 主菜单实际尺寸从 48dp 按钮扩张至内容宽高，固定 24dp 圆角、同顶同右锚点、首尾行贴边裁切，压态填满圆角范围；设置菜单沿用独立锚点及边距。
- 扫一扫全屏沉浸式相机、中心缩放淡入淡出（300/240ms）、退出暂停相机并恢复系统栏；系统选择图片，限制解码最长边 2560px、本地 ZXing 多方向和反色识别，保留复制、手动打开链接和手电筒；无相机授权也能选图。
- 1.0.10 / 11，基于 1.0.9 CI 48485498335 成功；固定签名不变，CI、真机相机、动画、渲染性能待验证。

## 1.0.11
- 全局三瓣阴影峰值 alpha ×0.5，扩散距离及纵向偏移 ×1.5，采样 18→24，菜单阴影范围 21dp，预留 23dp；保留层级和深色比例。
- 设置输入非空显示内部清空 X；外部 X 和系统 IME 收起只结束编辑，不清除关键词与结果；子页返回保留搜索。无匹配时居中圆角搜索图标及“无匹配的设置”。
- 录屏显示旧 Popup 动态尺寸时向屏外溢出、整卡从右侧进入。改为最终尺寸恒定的 Popup 与显式锚点定位，内部实际绘制矩形从 48×48dp 至内容宽高，右边界及顶部固定，24dp 圆角不缩放，首尾按压保持整卡裁切，过渡期间禁用菜单项。新增几何及阴影测试。
- 1.0.11 / 12，基于 1.0.10 CI 48487672261 成功；固定签名不变，新 CI 和真机待验证。

## 1.0.12
- 1.0.12 / 13：北邮 CAS 接入预研及可配置客户端。使用官方外部浏览器、HTTPS App Link、随机一次性 state、学校 serviceValidate 校验、学工号及姓名解析；Android Keystore AES-GCM 加密保存最后校验的身份，不保存密码、Cookie、票据，不写入本机备份。设置认证页、账户及首页姓名联动。
- 未获得 Campus Assistant 专属注册 service/属性授权及 HTTPS 域名，默认禁用自动身份绑定；官方教学云入口可使用。身份缓存不等于有效在线会话；重新认证利用浏览器已有 SSO（是否有效由学校决定）。退出仅清本机记录。
- 基于 1.0.11 CI 48490187341 成功；新增 CAS XML 解析测试，CI、学校授权及真实账号端到端验证待完成。固定签名保持不变。

- 1.0.12 同版本认证实验：参考 byrdocs/bupt-auth MIT 源码，原生 Kotlin/OkHttp 学校登录、手动验证码、一次性票据 CAS 校验、教学云 token 换取和 refresh_token 刷新、Keystore 加密保存、清除本机会话。默认 CAS 身份校验模式不需要自建回调；教学云 token 路径需学校授权公开 native client（CAMPUS_UCLOUD_CLIENT_ID），不嵌入其他项目客户端密钥，不绕过双因素认证。本人真机端到端未测试。

1.0.13 / 14：针对用户反馈认证失败，修正 Android DOM 解析器兼容性（UTF-8 单次解码、预拒绝 DTD/实体、拒绝外部解析），区分 LOGIN、CAPTCHA、CAS、STORE、网络错误码，无敏感数据日志；自动加载认证页面、支持重新加载。1.0.12 CI 48494504334 成功，但失败阶段尚未取得，不能确认根因；学校实际账户端到端待验证。固定签名不变。

## 1.0.14
- 1.0.14 / 15：按所有者参考图重构账户页，使用学校标题、头像、三行身份信息卡、操作卡和独立红色清除按钮；学号默认脱敏，真实姓名来自已校验身份，无身份时显示未认证，不用示例数据。深浅色沿用现有主题与阴影规范。
- 增加更换学校子页及 DataStore 学校配置，当前仅支持 bupt；选择当前学校不影响认证记录。重新校验与切换账号进入独立认证路径，前者预填当前学号、后者为空；清除本机记录前二次确认。设置搜索可找到更换学校。未修改学校认证网络协议。
- 基于 1.0.13 CI 48496132805 成功；新 CI 和真机视觉待验证。固定签名不变。

- 1.0.14 同版本修正：学校身份页与独立应用账户分离。账户仅预留 QQ 登录/独立账户，未接入时显示未登录；所有学校身份及选择归入学校统一身份认证。
- 未认证页只显示学校选择、学工号和密码的胶囊浮动标签输入框及认证按钮，按下认证才准备学校表单并提交普通账号密码登录。移除验证码输入和获取流程；若学校实际要求额外验证则停止并显示错误，不规避校方限制。不保存密码。
- 已认证页显示真实身份卡、更换学校、退出认证。更换学校先提示其他学校需要退出认证；实际选择不同已支持学校须确认后清理旧身份，取消及重新选择北邮均保留认证。当前仅北邮。退出只清本机学校凭据，独立账户不受影响。
- 版本仍 1.0.14 / 15，固定签名不变。上一轮 CI 48502804541 成功，新 CI 和真实认证、UI 测试待验证。

## 1.0.15
- 1.0.15 / 16：学校认证学工号/密码固定外部标签与胶囊输入框，非浮动；学校选择和身份信息行共用 58dp 最小高度，学号完整显示，顶部学校校徽使用 APK 内置矢量资源（SVGLOGO BUPT，保留来源），移除成功状态标题下的小字；异常提示保留。
- 键盘弹出时关闭底部区域空间模糊，设置搜索栏底部渐变与阴影改为实色无阴影，子设置页不再绘制无意义底部模糊；顶部效果保持。主页面也按键盘显示状态关闭底部模糊。
- 首页与设置右上菜单恢复独立 Popup 卡片，6dp 间距、24dp 圆角、固定窗口与宽高、轻微等比缩放淡入淡出（180/140ms），保留按钮、菜单内容和现有阴影体系；空间不足时向上弹出。移除按钮形变和旧几何测试，新增弹出定位测试。
- 1.0.14 CI 48506806267 成功，固定签名不变，新 CI/真机效果待验证。

- 1.0.15 同版本修正：仅当普通设置子页面的键盘单独出现、且没有应用底部控件时关闭底部空间模糊；键盘收起恢复。设置搜索栏（包括键盘弹出期间）的模糊、渐变、阴影恢复，主页面底部导航和原留白恢复；顶部及侧栏模糊不变。新增四种状态组合单元测试，固定签名与版本号不变。

- 1.0.15 同版本调整：左滑菜单底部返回、设置按钮不再响应纵向拖动或惯性滚动，固定位置、透明度和可点击状态；仅保留侧栏打开/关闭的原地淡入淡出和按钮自身按压反馈。

- 1.0.15 同版本调整：设置底部空间模糊仅在带搜索栏的一级菜单启用，与键盘状态无关；所有设置子页面（含更深层页面）始终关闭底部模糊。顶部模糊、搜索栏渐变和阴影、其他业务页面及侧栏保持不变。更新底部模糊策略测试。
