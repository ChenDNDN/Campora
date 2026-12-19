# Campora 1.3.27 / 121

基于 `main`（`abfc755` / `1.3.26`），分支 `refactor/global-ui-architecture-polish`，提交 `07acd4f`，合并提交 `9a1b914`（[PR #99](https://github.com/ChenDNDN/Campora-Android/pull/99)）。

- **发布与构建**：
  - `main` 正式构建：[Build Campora APK（50442055629）](https://github.com/ChenDNDN/Campora-Android/actions/runs/50442055629)（成功）
  - `main` 卫生检查：[Repository Hygiene（50442055674）](https://github.com/ChenDNDN/Campora-Android/actions/runs/50442055674)（成功）
  - GitHub Release：[v1.3.27](https://github.com/ChenDNDN/Campora-Android/releases/tag/v1.3.27)（含 `Campora-1.3.27.apk`、`Campora-1.3.27.apk.sha256`、`build-info.txt`）
- **核心变更**：统一设计系统 Token 与公共组件（`CampusPalette` 扩展、`CampusDesignTokens.kt`、`CampusComponents.kt`、`CampusClock.kt`、`SettingsCapsule.kt` 清理）；欢迎页与登录层触摸穿透修复、非欢迎页登录层进退场转场对齐、移除 QQ 授权打开提示行、QQ 按钮独立满饱和转圈、欢迎页无震动与动画开关/后台暂停、表单 IME Next/显隐隔离/返回路径/异步守卫；首页公告去阴影渐变与内联折叠、课程卡去脉冲圆点与冗余同步标签；日常统一工具栏并修复作业截止排序、考试跨天/待考口径/明确结束时间、空教室去重与历史快照门控；重建功能页、统一我的页、迁出权限管理至 `PermissionSettingsPage.kt`、精简扫一扫结果卡、头像按显示像素解码并完成 8 个内聚文件拆分。
- **验证状态**：本地与 CI 均通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（46 files / 180 tests，0 失败 / 0 错误 / 0 跳过）与 `:app:lintDebug`。
- **剩余未验证项**：iQOO 13（Android 16 / OriginOS）真机覆盖安装、深浅色对比度、Classic / Liquid Glass 标签栏、大字体/窄屏、IME 联动、扫码帘幕过渡与后台恢复时钟校准均**未验证**。`NativeSettings.kt` 与 `CampusScanner.kt` 仍可按需进一步细分。

---

# Campora 1.3.26 / 120

基于 `main`（`5c94397` / `1.3.25`），分支 `feat/brand-welcome-and-scanner-curtain-1.3.26`。

- **客户端修改**：`CampusAccountOnboarding.kt` 舍弃其余三种配色仅保留 Campora 品牌纯色协调方案、表单页叠加 `CampusPageHeaderBackdrop(78.dp)` 对齐设置页顶部模糊；`CampusFixedHeader.kt` 与 `MainActivity.kt` 为 `authOverlayOpen` 接管固定顶部 `48.dp` 按钮（固定原处不随页面滑动、`HeaderMorphIcon` 无缝形变）；`CampusScanner.kt` 重构 `27.dp` 结果卡片与 `54.dp` 胶囊按钮并实现基于 `VerticalCurtainShape` 的上下帘幕展开/收起过渡（保留底层相机可见），同时通过 `PreviewStability.kt` 新增 `PreviewReveal.fastScanner()`（`3 帧 / 55ms`）及 `80ms` 渐隐缩短启动过渡；`PreviewStabilityTest.kt` 补充对应单测；版本递增至 `1.3.26 / 120`。
- **本地验证（已通过）**：`python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（46 files / 178 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`；iQOO 13 真机交互与相机启动表现**未验证**。

---

# Campora 1.3.25 / 119

基线 `ce5c5b9`，分支 `feat/scanner-1.3.25`，任务 [#96](https://github.com/ChenDNDN/Campora-Android/issues/96)。保留 JourneyApps 取景与原有转场，由每个解码线程独立持有原生读码器。原生库无法加载时回退 ZXing Java。相册保持长边上限 2560 px。

验证记录见 [PR 与检查](https://github.com/ChenDNDN/Campora-Android/pulls?q=is%3Apr+head%3Afeat%2Fscanner-1.3.25) 及 [Actions](https://github.com/ChenDNDN/Campora-Android/actions/workflows/build-apk.yml)。未在本地执行 Android 构建。iQOO 13 真机、原生解码结果和覆盖安装待测，见 [测试说明](TESTING.md)。

---

# Campora 1.3.24 / 118

基于 `main`（`7620ce7` / `1.3.23`），分支 `feat/onboarding-consistency-1.3.24`。

- **客户端修改**：新增 `res/brand/drawable-nodpi/brand_qq_symbol.png`（来自官方 `03_qq_symbol.psd`）；`CampusFixedHeader.kt` 抽出 `CampusHeaderBackDisc` 统一登录流左返回箭头；`CampusAccountOnboarding.kt` 对齐全站 `54.dp` / `17.sp` 按钮与胶囊输入框、移除手绘企鹅、开启 `spatialBlur` 顶部模糊并取消固定顶/底白边、欢迎页按返回手势直接退出应用，并新增 `AuthStepMotionLayers` 统一 `PageMotion` 5% 侧滑淡入淡出（欢迎页原地仅淡入淡出）；`MainActivity.kt` 为 `authOverlayOpen` / `showOnboarding` 补齐对应转场；`CampusAppAccountPage.kt` 清理无用导入；版本递增至 `1.3.24 / 118`。
- **本地验证（已通过）**：`python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 files / 172 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`；iQOO 13 真机交互与视觉**未验证**。

---

# Campora 1.3.23 / 117

基于 `main`（`a3e7c6a` / `1.3.22`），分支 `feat/onboarding-polish-1.3.23`。

- **客户端修改**：`CampusAccountOnboarding.kt` 更换莫兰迪 3 组轮播色、第 4 句改「作业日程不错过」并修复圆点防挤压、背景加 `24.dp` 手账方格、QQ 蓝胶囊栏 + 红围巾企鹅图标、欢迎页禁系统返回、无透底 `220ms` 淡入淡出转场、表单居中 + 条款置底、输入框下方带圈小 `i` 错误提示；`CampusAppAccountPage.kt`、`NativeSettings.kt`、`MainActivity.kt` 统一未登录直入全屏认证流及退出自动返回「我的」页面；版本递增至 `1.3.23 / 117`。
- **本地验证（已通过）**：`python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 files / 172 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`；iQOO 13 真机交互与视觉**未验证**。

---

# Campora 1.3.22 / 116

基于 `cf33b5a`（`main` / `1.3.21`），所有改动按要求保存在本地工作区（`Campora-Android` 与 `Campora-Cloud` 均未提交/未推送）：

- **客户端修改**：新增 `CampusAccountOnboarding.kt`（通用校园轮播打字机欢迎页 + `CampusHaptics.kt` 逐字 `CLOCK_TICK` 轻震动 + 多步骤邮箱/验证码/设密/登录与 QQ 授权弹窗），清理 `CampusAppAccountPage.kt` 旧认证面板并支持无密码账户「设置登录密码」，更新 `CampusAccountDialogs.kt`、`CamporaCloudApi.kt`、`QqAccountRepository.kt` 与单测；`CampusScanner.kt` 对齐「扫一扫」顶栏中线、重构未授权相机 `24.dp` 圆角卡片与底部居中操作栏；`third_party/glasmio` 升级至 `v0.1.7`（`43e47b5`）并重做 `gradle/glasmio-tab-icons.patch`；`LegalWebPage.kt`、`assets/legal/*.html` 与 `LegalWebSyncTest.kt` 完成内容与排版升级；版本递增至 `1.3.22 / 116`。
- **服务端与官网修改（`Campora-Cloud`）**：`server/main.py` 与 `tests/test_api.py` 新增 `/v1/auth/email/start`、`/verify`、`/complete` 邮箱验证码与免密注册接口（需在 ECS 配置 `CAMPORA_SMTP_*` 环境变量）；`website/privacy.html`、`terms.html`、`licenses.html` 修复 CSP `connect-src https://api.campora.cn` 并重设计 Apple 风格卡片。
- **本地验证（已通过）**：`python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 files / 172 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`；`Campora-Cloud` 通过 `python -m py_compile`（本地无 `pytest`）；真机交互、线上部署及 SMTP 实际发信**未验证**。

---

# Campora 1.3.21 / 115

`fix/rooms-ucloud-and-campus-name` 基于 `478976a`（`main` / `1.3.20`）。修复空教室稳定性、教学云会话捕获与「西土城路校区」命名，并同步官网法律页版本号与首页手机预览：

- **客户端修改**：`MobileAcademic.kt` 增加域内 `CookieJar`、`/sjd/` `Referer` 与瞬态重试；`MobileAcademicModels.kt` 兼容无 `NODENAME` 的 `{"CLASSROOMS":{"array":false}}`；`AcademicRoomsPage.kt` 修复 `mobile.busy` 时切校区未补查并将「西土城」改为「西土城路校区」；`BuptWebSessionBridge.kt` / `BuptWebViewerPage.kt` 加固 `Cookie` + `localStorage` 捕获与 `bearer ` 前缀处理。
- **官网更新（`Campora-Cloud`）**：`privacy.html`、`terms.html`、`licenses.html` 顶部与底部同时随 `/v1/app/version` 更新；`index.html` 重绘 `1.3.21` 手机预览画面。ECS 需执行 `ssh root@你的服务器IP "bash /srv/campora/repo/server/deploy.sh"` 上线。
- **本地验证（已通过）**：`python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 suites / 170 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 error / 0 warning）与 `:app:assembleDebug`；iQOO 13 真机实测（空教室、教学云作业、`1.3.21` 覆盖安装）**未验证**。

---

# Campora 1.3.20 / 114

`chore/rename-repo-campora-android` 基于 `87151a4`（`main` / `1.3.19`）。同步 GitHub 仓库更名为 `ChenDNDN/Campora-Android`：

- **客户端修改**：更新 `CamporaCloudApi.kt`、`CampusFixedHeader.kt`、`NativeSettings.kt`、`assets/legal/*.html`、`CamporaCloudApiTest.kt`、`README.md`、`docs/TASKS.md` 为 `https://github.com/ChenDNDN/Campora-Android`；本地 `origin` 同步更新。
- **服务端/官网（`Campora-Cloud`）**：同步更新 `server/main.py` 默认仓库与备用下载链接、`server/tests/test_api.py` 及 `website/*.html` 页面外链；ECS 需执行 `ssh root@你的服务器IP "bash /srv/campora/repo/server/deploy.sh"` 上线。
- **本地验证（已通过）**：`python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 suites / 170 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 error / 0 warning）与 `:app:assembleDebug`；iQOO 13 真机外链跳转与 `1.3.20` 覆盖安装尚未实测（未验证）。

---

# Campora 1.3.19 / 113

`feat/simple-term-picker` 基于 `66617b4`（`main` / `1.3.18`）。完成点选式下拉学期选择器、空闲教室查询与页面重构、参考 `ucloud_plus` 的教学云作业抓取与界面重设计，并清理冗余旧代码与入口：

- **修改内容**：`AcademicPages.kt` / `AcademicExamsPage.kt` 统一切换为左标题右对齐点选式下拉学期选择器 `AcademicTermPicker`；`MobileAcademic.kt` / `MobileAcademicModels.kt` / `MobileAcademicRepository.kt` 对齐参考客户端改用 `POST` + `/sjd/#/restClassroom` `Referer` + `Cache-Control: no-store` 并增强容错；`AcademicRoomsPage.kt` 重构空闲教室界面对齐「日常」规范，支持双校区切换、胶囊搜索、「仅看当前起 / 避开我有课」过滤、按教学楼分组流式标签与折叠节次卡；`BuptWebSessionBridge.kt` / `BuptWebViewerPage.kt` / `BuptUcloudClient.kt` / `BuptUcloudRepository.kt` / `Data.kt` / `AcademicAssignmentsPage.kt` / `MainActivity.kt` 参考 `5upernova-heng/ucloud_plus` 切换教学云为 Cookie 优先（`iClass-token` + `iClass-uuid`，后台受限 WebView 自动签发与网页实时捕获，解除 `CAMPUS_UCLOUD_CLIENT_ID` 阻塞）、仅发 `Blade-Auth` + 请求体补齐 `userId`、支持 MD5 签名附件下载（`oauthKey`）及日常 `24.dp` 分段状态/课程下拉/折叠详情作业页面；删除 `AcademicPages.kt` 未使用 `Snapshot()` 及 `SchoolAccountPage.kt` / `NativeSettings.kt` / `CampusHubPages.kt` / `CampusHome.kt` 中的旧版教学云同步、免密查看教学云作业等重复入口。
- **本地验证（已通过）**：`python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（45 suites / 170 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0，0 error / 0 warning）与 `:app:assembleDebug`。
- **未验证项（真机待测）**：iQOO 13（Android 16 / OriginOS）真机下拉学期切换、沙河/西土城空闲教室实际查询、新版空教室样式、教学云 WebView Cookie 自动签发/作业拉取/附件下载、新版作业页面交互与 `1.3.19` 覆盖安装均**未验证**。

---

# Campora 1.3.18 / 112

`fix/notice-reonline-visibility` 基于 `1cb18b2`（`main` / `1.3.17`）。修复常规公告关闭后，控制台下线再上线无法再次显示的问题：

- **客户端修改**：`CamporaCloudApi.kt` 新增 `CamporaCloudNotice.dismissKey`（`"$id:$publishedAtSec"`）与 `reconcileDismissed()`，在拉取在线公告成功后自动清理已下线或 `publishedAtSec` 已更新的关闭记录。
- **服务端联动（`Campora-Cloud` `38354a3`）**：已推送 `main`，`/v1/admin/notices/{id}/toggle` 及 `/v1/admin/notices` 将下线公告重新激活上线时同步更新 `published_at`。ECS 需执行 `ssh root@你的服务器IP "bash /srv/campora/repo/server/deploy.sh"` 上线。
- **本地验证（已通过）**：`Campora-Cloud` `pytest -v server/tests/test_api.py`（11 passed）；客户端通过 `python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 162 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`。
- **未验证项（真机待测）**：iQOO 13（Android 16 / OriginOS）真机常规公告关闭后控制台下线再上线恢复展示及 `1.3.18` 覆盖安装均**未验证**，待 CI 签名版发布后验收。

---

# Campora 1.3.17 / 111

`fix/auth-button-pinned-notice-scroll` 基于 `7b91d87`（`main` / `1.3.16`）。完成 3 项界面与交互精准优化：

- **认证按钮居中**：`SettingsCapsule.kt` 新增 `CampusCenteredButtonText`（`includeFontPadding = false` + `LineHeightStyle.Center` + `SchoolAuthButtonContentPadding`）；`SchoolLoginPanel.kt` 移除 `AnimatedContent` 的 `height(26.dp)` 约束并为三个状态各自包居中容器，同步更新全宽认证与刷新按钮。
- **置顶公告重设计**：`CampusHome.kt` 重写 `HomeNoticeBanner`，置顶公告采用自绘矢量图钉眉标、发布日期、语义柔光渐变与细亮边卡片，普通公告保持纯净卡片与小圆点标识，不再使用左侧竖条与圆圈字母。
- **首页公告刷新下推锁定顶部**：`CamporaCloudApi.kt` 新增 `refreshNoticesIfStale(30_000L)`；`CampusPagePrimitives.kt` 支持可传入 `LazyListState` 与 `verticalSpacing`；`CampusHome.kt` 将 `home-cloud-notices` 永久锚定在索引 0（空时 0 高度零间距），有公告到达且页面位于顶部附近时向下平滑推开卡片并锁定 `(0, 0)`。
- **本地验证（已通过）**：`python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 161 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`。
- **未验证项（真机待测）**：iQOO 13（Android 16 / OriginOS）真机认证按钮文字居中、置顶公告新样式、刷新公告下推并停留在顶部效果及 `1.3.17` 覆盖安装均**未验证**，待 CI 签名版发布后验收。

---

# Campora 1.3.16 / 110

`fix/ui-login-legal-bus-notices` 基于 `5129d3c`（`main` / `1.3.15`）。完成 6 项客户端体验与后端联动修复：

- **客户端修复**：`SchoolLoginPanel.kt` 修复认证按钮转圈左偏与对勾拉伸；`LegalWebPage.kt` 强制 `FORCE_NETWORK` 并统一替换法务适用版本为 `BuildConfig.VERSION_NAME`；`CampusAppAccountPage.kt` / `CampusAccountDialogs.kt` 精简为单屏登录、移除登录前后隐私/撤回 QQ 授权胶囊并支持协议文本自动换行；`Data.kt` / `CampusHubPages.kt` 并发加载参考数据并增加班车兜底；`CamporaCloudApi.kt` / `CampusHome.kt` 持久化非置顶关闭记录、优化公告卡片与退出动画、隐藏置顶公告关闭按钮。
- **后端与官网联动（`Campora-Cloud` `3084ada`）**：已完成并推送 `main`，包含 `notices.pin_order`、单条置顶/排序接口、`admin.html` 双端置顶与 `↑ / ↓` 排序控件，以及官网三份法务页实时拉取 `/v1/app/version`。ECS 需执行 `ssh root@你的服务器IP "bash /srv/campora/repo/server/deploy.sh"` 上线。
- **本地验证（已通过）**：`python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 160 tests 全通过，0 failures / 0 errors / 0 skipped）、`:app:lintDebug`（exit 0）与 `:app:assembleDebug`。
- **未验证项（真机待测）**：iQOO 13（Android 16 / OriginOS）真机认证按钮动画、登录页一屏适配、班车页稳定性、置顶公告不可关闭及 `1.3.16` 覆盖安装均**未验证**，待 CI 签名版发布后验收。

---

# Campora 1.3.15 / 109

`fix/bupt-shahe-rooms-campus-id` 基于 `b73dec9`（`main` / `1.3.14`）。经企业微信抓包与移动教务实测确认：学校 `todayClassrooms` 接口沙河校区 `campusId` 实为 `"04"`（原 `"02"` 会返回服务端内部错误）。

- **修复内容**：`MobileAcademic.kt` 新增 `mobileCampusId()`（`xitucheng -> "01"`、`shahe -> "04"`）；`MobileAcademicRepository.kt` 透传安全的解析/接口失败原因；`AcademicPages.kt` 为 `Rooms()` 补齐 `AcademicRefreshStatus` 刷新栏与报错显示，同步更新 `MainActivity.kt` 两处调用；`MobileAcademicModelsTest.kt` 补充 `mobileCampusId` 与沙河响应单测。
- **本地验证（已通过）**：`python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 158 tests 全通过，0 failed / 0 skipped）、`:app:lintDebug`（0 error / 0 warning）与 `:app:assembleDebug`；PowerShell 直连学校 `/bjyddx/todayClassrooms?campusId=04` 已实测返回沙河「教学实验综合楼-N103...」。
- **未验证项（真机待测）**：iQOO 13（Android 16 / OriginOS）真机沙河空闲教室页面显示、刷新按钮交互与 `1.3.15` 覆盖安装均**未验证**，待 CI 签名版发布后验收。

---

# Campora 1.3.14 / 108

`refactor/split-large-files-and-r8` 基于 `2a2aab2`（`main` / `1.3.13`）。完成审阅跟进可选项 `#7` 大文件按领域拆分与 `#8` 全量 R8 优化混淆、`mapping.txt` CI 归档（`NativeSettings.kt` 经评估维持 1092 行不拆分）。

- **工程拆分（#7）**：新增 `CampusPagePrimitives.kt`（167 行）、`CampusHubPages.kt`（662 行）、`AcademicPages.kt`（559 行）、`CampusBackupRepository.kt`（441 行）、`QqSessionStore.kt`（314 行）、`CampusAccountDialogs.kt`（494 行）；`MainActivity.kt`（1767 → 760）、`Data.kt`（841 → 480）、`QqAccountRepository.kt`（1383 → 1084）、`CampusAppAccountPage.kt`（1315 → 869）完成瘦身并保留根包 `MainActivity`、`ReminderReceiver`、`SchoolAuthCallbackActivity`。
- **全量 R8 与 CI 归档（#8）**：`app/proguard-rules.pro` 启用完整 R8 优化与混淆（`-renamesourcefileattribute SourceFile` + 行号属性 + `com.tencent.**` / `IUiListener` Keep）；`.github/workflows/build-apk.yml` 新增 `Upload R8 mapping artifact`（`Campora-mapping-${{ env.VERSION_NAME }}`），仅上传 Actions Artifact，不附带至公开 GitHub Release。
- **本地验证（已通过）**：`python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 157 tests 全通过，0 failed / 0 skipped）、`:app:lintDebug`（0 error / 0 warning）、`:app:scanRuntimeLicenses`、`:app:assembleDebug`（91.73 MB）、`:app:assembleRelease`（无签名全量 R8 包 14.84 MB / 15,558,427 bytes，较 `1.3.13` 同口径 `22,426,901` bytes 减少 6.55 MiB / 30.6%；生成 `mapping.txt` 63.43 MB，验证 `MainActivity`/`ReminderReceiver`/`SchoolAuthCallbackActivity`/`LiquidMenuNativeField`/`QqAccountRepository$listener$1` 原样保留、内部类正常混淆，0 `missing_rules`）与 Debug/Release SFCompose 校验（均 120 规范符号 / 141 别名 / 125 载荷）。
- **未验证项（真机待测）**：iQOO 13（Android 16 / OriginOS）真机覆盖安装升级、全量 R8 混淆下的 QQ 登录/回调、学校教务/教学云、备份与系统通知等端到端运行行为均**未验证**，需待 CI 签名版发布后实机验收；若发现崩溃堆栈，可从对应 `main` Actions Run 下载 `Campora-mapping-<version>` 使用 `retrace` 还原。

---

# Campora 1.3.13 / 107

`fix/account-backup-reminder-legal-sync` 基于 `518dbda`（`main` / `1.3.12`）。已完成账户并发与设备状态机修复（#1、#5、#6）、本机备份实时导出与学校/账号隔离（#2）、教学云会话互斥同步（#4）、作业/班车提醒来源解耦（#3）及原生法务阅读器缓存优先与在线静默同步，并补充 5 组行为单元测试。

- **本地验证（已通过）**：`python scripts/prepare_sfcompose_sources.py`、`:app:testDebugUnitTest`（44 suites / 157 tests 全通过，0 failed / 0 skipped）、`:app:lintDebug`、`:app:scanRuntimeLicenses`、`:app:assembleDebug`、`assembleRelease`（无签名 R8 构建，用于编译校验）及 `scripts/verify_sfcompose_assets.py`（Debug 96.2 MB、Release 22.4 MB，均 120 规范符号 / 141 别名 / 125 载荷）。
- **未验证项（真机待测）**：iQOO 13（Android 16 / OriginOS）真机覆盖安装升级、真实 QQ 登录与弱网退出/切号、真实学校 CAS/移动教务/教学云同步、系统级通知弹窗、以及无网/有网切换下法务文档后台拉取展示均**未验证**，需待 CI 合并签名版并在真机验收。
- **架构与构建评估结论（未直接改动代码，待所有者确认）**：
  - **#7 工程结构评估**：当前核心文件行数：`MainActivity.kt`（1767）、`QqAccountRepository.kt`（1383）、`CampusAppAccountPage.kt`（1315）、`NativeSettings.kt`（1092）、`Data.kt`（841）。建议继续保持单 `:app` 模块，在后续专注重构 PR 中将 `QqSessionStore`/`QqSession`、备份编解码、`MainActivity.kt` 中的业务页面按现有领域子包拆出，避免混入功能修复 PR。
  - **#8 R8 混淆与优化评估**：`app/proguard-rules.pro` 仍维持 `-dontobfuscate`、`-dontoptimize` 与 `-keep class cn.campora.app.** { *; }` / `com.tencent.**`。应用层未引入 Retrofit/Gson/Moshi 反射序列化（仅使用 `org.json` / `OkHttp` / `Jsoup`），具备移除全量保留规则与启用完整 R8 的可行性；但实施前必须先核实 `third_party/glasmio` 及反射调用处、补全针对性 Keep 规则，并在 CI 中妥善归档 `mapping.txt`（含 `-keepattributes SourceFile,LineNumberTable`）。

---

# Campora 1.3.12 / 106

`fix/glass-tab-labels` 基于 `fdb7b7a`。Liquid Glass 标签栏胶囊内的文字与实心图标共用前景色，浅色模式为 `#1C1C1E`，深色模式为 `#F5F5F7`。胶囊外保留原有文字和镂空图标配色。自动检查见 [Actions](https://github.com/ChenDNDN/Campora/actions/workflows/build-apk.yml)，尚未真机验证。

---

# Campora 1.3.11 / 105

`feat/glass-tab-icons` 基于 `5904dbf`。Liquid Glass 标签栏按胶囊实际覆盖范围显示经典选中态图标，外侧保留原镂空图标。经典栏和透镜共用绘图逻辑，保留文字配色和玻璃动效。详见 [图标实现与真机检查](LIQUID_GLASS.md)。单元测试、Lint 和构建状态以 [GitHub Actions](https://github.com/ChenDNDN/Campora/actions/workflows/build-apk.yml) 对应提交为准。尚未真机测试。

---

# Campora 1.3.10 / 104

`refactor/android-package-structure` · 基于 main fdec603（PR #79 仓库规范化）。完成 `:app` 源码与单元测试按领域分包整理（11 个子包 + 3 个根包 Manifest 入口组件），本地通过 `:app:testDebugUnitTest`（138 项全通过）、`:app:lintDebug` 与 `:app:assembleDebug` 验证；iQOO 13 真机覆盖安装验收待实测（未测试）。

---

# Campora 1.3.9 / 103

基于 main bc6f450（1.3.8 / 102）· 按所有者 `/grill-me` 决策提交 PR，经 CI 校验后合并并发布 `v1.3.9`。

完成首页标题截断与公告丝滑折叠动画修复、课程表/考试/班车三页 `44dp` 分段胶囊与发车卡等高统一、认证按钮 `SizeTransform(clip=false)` 去裁切、教务登录页「刷新中」残留清理、「账户与安全」分类标题与静默自动云端同步、QQ 合规勾选框、全站 `28dp` 双胶囊确认弹窗统一与高危确认补齐，以及全站提示文案柔化。真机验收待 iQOO 13 实测。

---

# Campora 1.3.8 / 102

基于 main 2740887（1.3.7 / 101 + 8 位数字 Campora ID #76）· 按所有者 `/grill-me` 决策提交 PR，经 CI 校验后合并并交付正式签名 APK。

完成服务端头像/改密/会话接口与 `admin.html` 控制台增强、首页顶栏居中品牌日期、语义公告横幅、经典底栏「我的」图标修复、多行课程抽屉竖线自适应、QQ 640px 高清头像、「编辑资料」云端头像裁剪与昵称编辑、「账户与安全」重构，以及 2026 年 9 月 7 日起校际班车方向切换与下一班倒计时周表重构。真机验收待 iQOO 13 实测。

---

# Campora 1.3.6 / 100

claude/polish-1.3.6 · 基于 main 0f08ec9（1.3.5 / 99 + 服务端管理后台 #73）· 按所有者 `/grill-me` 决策直接合并、删临时分支、发布公开 GitHub Release `v1.3.6` 并交付正式签名 APK。

完成经典底栏原底部渐进模糊恢复、全站小字提示统一前置透明圆圈感叹号（`CampusHintNote`）、设置/学校及全部子页取消滑动位置记忆、日常频道抽屉禁止下滑关闭与松手提交排序、「个性化」菜单拆分（位于通知下方，含外观/标签栏/应用图标），以及按课程表风格重构的 `AcademicExamsPage.kt`。真机验收待 iQOO 13 实测。

---

# Campora 1.3.5 / 99

claude/unified-account-blur-1.3.5 · 基于 main 77d3c73（1.3.4 / 98 + 服务端/官网同步 #71）· 按所有者 `/grill-me` 决策直接合并、删临时分支、发布公开 GitHub Release `v1.3.5` 并交付正式签名 APK。

完成全栈 `Campora ID` 统一账户体系（邮箱注册/登录 + QQ 登录 + 双向绑定/安全解绑 + 修改昵称 + 「账户与安全」重命名 + 可跳过首次引导页）、全站 `.spatialBlur().background(bg)` 修复与两段式 `6dp → 18dp` 渐进模糊 + `78dp` 顶栏统一、贴右紧凑 A–Z 首字母栏、日常顶栏 3 次震动根治与频道长按拖动排序。真机验收待 iQOO 13 实测。

---

# Campora 1.3.4 / 98

claude/polish-1.3.4 · 基于 main 7d436f5（1.3.3 / 97 + 文档同步 #68/#69）· 按所有者 `/grill-me` 决策直接合并、删临时分支并交付正式签名 APK。

完成设置首页及子页顶部模糊与主页面 `mainHeaderBrush` / `topHeight` / `background(bg)` / `blockChromeTouches()` 100% 对齐；将设置页搜索框与右侧关闭圆钮统一至顶栏悬浮圆钮材质规范（浅色无边框纯白 + `Content 0.85f` 轻影，深色无影 + `0.5dp` 6% 白边，消除双重 alpha 衰减与收回形变为放大镜问题）；并将课程表行高压缩至紧凑单屏 `40dp`。真机验收待 iQOO 13 实测。

---

# Campora 1.3.3 / 97

claude/cloud-account-web-1.3.3 · 基于 main a0504d2（1.3.2 / 96）· 按所有者 `/grill-me` 决策直接合并、删临时分支、发布公开 GitHub Release `v1.3.3` 并交付正式签名 APK 与香港 ECS 一键同步脚本。

完成客户端对接 `https://api.campora.cn`（QQ 云端验签同步与云端注销、关于页检查更新与官网入口、首页活跃公告条、法务文档同步），并在仓库归档 `website/` 旗舰官网与 `server/` 无密钥后端及 `deploy.sh`。真机验收待 iQOO 13 实测。

---

# Campora 1.3.2 / 96

claude/polish-1.3.2 · 基于 main 298859a（1.3.1 / 95）· 按所有者授权直接合并、删临时分支并交付正式签名 APK。

完成 `ChenDNDN/Campora` 品牌/链接统一与 AAD 无感兼容迁移、学校/认证/教务三页顶部校徽静止转场与置顶防位移修复、课程表不透明全显色块与底部小字化、「关于」页旗舰卡片重排版、深浅色 A–Z 首字母索引栏、我的页绿色状态统一、认证/移动教务共用自定义加载与打勾按钮、「日常」顶栏无背景渐显左箭头及 5 频道排序增减管理、以及设置页搜索框深浅色边缘一致化。真机验收待 iQOO 13 实测。

---

# Campora 1.3.1 / 95

claude/bupt-auth-ucloud-1.3.1 · 基于 main 071cf70（1.3.0 / 94）· 按所有者授权直接合并、删临时分支并交付正式签名 APK。

完成 `school/bupt/` 与 `school/tust/` 分包隔离、北邮 CAS SSO Cookie 加密保存 + 可选保存统一认证密码 + `BuptWebSessionBridge` / `BuptWebViewerPage` 免密网页查看器，以及北邮教学云课程与关联作业原生同步仓库、作业页双筛选、首页计数与 1 小时截止提醒。真机北邮端到端验收待 iQOO 13 实测。

---

# Campora 1.3.0 / 94

claude/ui-overhaul-1.3.0 · 基于 main 08afd3b（1.2.36 / 93）· 按所有者授权直接合并、删临时分支并交付正式签名 APK。

完成全站 UI 1.3.0 旗舰级统一（`27dp` ChatGPT 大小胶囊 + `24dp` 全站业务卡片 + 苹果日历风课程表/班车表 + 顶栏/首页/课程详情/自定义弹窗精修 + 设置页 `18dp` 节奏与大胶囊分组）。真机验收待 iQOO 13 实测。

---

# Campora 1.2.36 / 93

claude/polish-res-theme-legal-account-1.2.36 · 基于 main 5f35a56（1.2.35 / 92）· 按所有者授权直接合并、删临时分支并交付正式签名 APK。

完成 30 个控件图标转 `res/ui/xml/` 非 Drawable `<glyph>` XML、经典底栏选中色柔和化、学校页转场静止头部、全站 Apple/ChatGPT 级纯黑 OLED 与无边框纯白卡深浅色重构、法务文档更新及原生 Compose 顶部模糊阅读器，以及账户页卡片化重设计。真机验收待 iQOO 13 实测。

---

# Campora 1.2.35 / 92

claude/ux-polish-1.2.35 · 基于 main d4ca5e5（1.2.34 / 91）· 按所有者授权直接合并、删临时分支并交付正式签名 APK。

完成 `res/ui/drawable/` 归位且不进 APK `res/`、按钮与系统手势返回动画统一（含扫一扫 320ms 淡出）、经典底栏即时高亮、浅色 `#EFEFF4` 灰底白卡强化、「学校」页与「关于」页布局整合。真机验收待 iQOO 13 实测。

---

# Campora 1.2.34 / 91

claude/hide-ui-icons-from-apk-res-1.2.34 · 基于 main edfa9d3（1.2.33 / 90）· 按所有者授权直接合并、删临时分支并交付正式签名 APK。

将 30 个 UI 控件矢量 XML 迁至 `app/src/main/icons/ui/` 并新增 `GenerateUiVectorsTask` 编译期生成 `CamporaUiVectors` 编入 DEX，移除 `res/ui/` 使 APK `res/` 仅剩 12 个系统必需文件且无控件图标 XML 预览。真机验收待 iQOO 13 实测。

---

# Campora 1.2.33 / 90

claude/palette-glass-polish-1.2.33 · 基于 main ece0f2b（1.2.32 / 89）· 按所有者授权直接合并、删临时分支并交付正式签名 APK。

完成全站深浅中性色阶升级（`#F5F5F7` 灰底白卡 / `#0E0E10` OLED 碳黑阶梯）、`theme_colors.xml` 同步及 Liquid Glass 悬浮岛比例（`24dp` / `368dp`）与 `0.18f` 微清透扩散调校。真机视觉与覆盖安装待 iQOO 13 实测。

---

# Campora 1.2.32 / 89

claude/res-architecture-1.2.32 · 基于 main 89f118b（1.2.31 / 88）· 按所有者授权直接合并并清理历史分支、交付正式签名 APK。

完成 `res/` 7 域单一数据源重构、30 个静态 UI 矢量 XML 化、`assets/school/bupt/` 归类、Release 无混淆仅裁剪 R8（剔除 Glasmio 2.2MB+ 冗余贴纸与未使用第三方资源，保留 AAPT2 路径缩短）及单测/文档同步。真机覆盖安装与视觉验收待 iQOO 13 实测。

---

# Campora 1.2.31 / 88

chatgpt/restore-glass-1.2.31 · 基于 main 954d4d3 · [#57](https://github.com/ChenDNDN/campora/issues/57) 跟踪提交、PR、测试及 Actions。

按所有者要求恢复 e691722 的源码、测试与 Gradle 依赖设置。已撤销 1.2.30 光学补丁。提交时 CI 待执行，仍需真机覆盖安装及视觉对照。

---

# Campora 1.2.30 / 87

chatgpt/clear-tab-optics-1.2.30 · 基于 main e691722 · [#55 跟踪提交、PR 和 Actions](https://github.com/ChenDNDN/campora/issues/55)

保留 Glasmio 0.1.6 子模块，Gradle 在独立目录中给底栏增加可选光学参数。更新 CampusPaletteTest 验证调用配置和默认值。提交时 CI 待完成。待实测深浅背景、滑动帧时间和覆盖安装。

---

# Campora 1.2.29 / 86

chatgpt/clear-glass-1.2.29 · 基于 main 0a99db9 · [#53 跟踪提交、PR 与 Actions](https://github.com/ChenDNDN/campora/issues/53)

CampusDesignTheme.kt 统一采用 Clear 扩散端点。CampusPaletteTest 验证扩散量、采样和固定前景色。提交时 CI 与真机验证待完成。

---

# Campora 1.2.28 / 85

chatgpt/glass-tab-style-1.2.28 · 基于 main 831e3af · [#51 跟踪提交、PR 和 Actions](https://github.com/ChenDNDN/campora/issues/51)

- 删除 GlassScrollEdge 和底栏额外亮度采样，在标签栏内部设置深浅材质与蓝色选中状态。未改 Glasmio、导航业务、签名或经典模式。
- CampusPaletteTest 覆盖明暗模式和颜色隔离。待 CI 验证及真机检查滚动、拖动、回弹和覆盖安装。

---

# Campora 1.2.27 / 84

2026-12-15 · chatgpt/liquid-glass-1.2.27 · 基于 main 7ef4ac9 · [#49 跟踪提交、PR 和 Actions](https://github.com/ChenDNDN/campora/issues/49)

- Data.kt 仅迁移失效偏好。CampusDesignTheme.kt 中玻璃与前景共用亮度采样，底部柔化层独立于玻璃采样源。
- 新增迁移与颜色测试，交由 CI 验证。真机检查深浅背景切换、长列表滑动、拖动回弹、扫码返回位置和旧版覆盖安装。

---

# Campora 1.2.26 / 83（中性极简配色）

2026-12-15 | ChatGPT | chatgpt/neutral-minimal-palette-1.2.26 -> PR CI 通过后按保护规则合并

- 基于 main 1.2.25 / VersionCode 82。
- 撤销翡翠绿 UI 特征色及象牙白 / 绿灰色调，恢复白、浅灰、石墨灰与黑白交互状态；不恢复北邮蓝。
- 原始品牌图稿、应用图标、校徽与第三方服务品牌色保持不变。
- 保留 Glasmio 0.1.6 原生 Regular diffusion（0.5）、adaptiveColorScheme、背景采样、Control Lens、折射与弹簧动画。
- 保留 DataStore「减少透明度」偏好，默认关闭，仅在 Liquid Glass 模式显示。
- 不改变页面布局、导航尺寸、四标签、Classic 标签栏或页面转场。
- 自动化 CI 与固定签名 Release 构建待 PR 检查；iQOO 13 / OriginOS 真机验收待测试。

---

# Campora 1.2.25 / 82（历史版本：视觉识别与原生 Liquid Glass）

2026-12-15 | ChatGPT | chatgpt/visual-identity-liquid-glass-1.2.25 -> PR CI 通过后按保护规则合并

- 基于 main 1.2.24 / VersionCode 81，跟踪 Issue #46。
- 深浅色语义色改为翡翠绿 + 石墨灰 + 象牙白；图标资源的品牌图稿颜色保持原样。
- Glasmio 0.1.6 采用原生默认 Regular 扩散配方（0.5）与 adaptiveColorScheme；玻璃表面不叠加品牌色，选中内容使用主题翡翠 accent。保留原生背景采样、Control Lens、折射和弹簧动画。
- 新增 DataStore「减少透明度」偏好，默认关闭，仅在 Liquid Glass 模式显示。
- 减少动态效果遵循 Android / Compose 系统动画缩放。
- 版本递增至 1.2.25 / 82。
- 自动化 CI 与固定签名 Release 构建待 PR 检查；iQOO 13 / OriginOS 深浅色、背景采样、按压镜片、系统栏及减少透明度实机验收待测试。

---

# Campora 1.2.24 / 81（图标比例统一与 `res/` 域目录重构）

2026-12-14 | Claude（按所有者确认方案与授权流程） | `claude/icon-scale-res-rules-1.2.24` -> PR CI 通过后合并 `main` 并删除临时分支
- 基于 `main` `92ec087`；按所有者确认递增至 `1.2.24` / `versionCode = 81`。
- 修改内容：
  - 统一原生四处图标比例：`<application android:icon / roundIcon>` 恢复与 `.LauncherDark` 1:1 共用 `@mipmap/ic_launcher`（`<adaptive-icon>`）；新增原生通知专用 `24dp` 单色矢量 `ic_stat_campora.xml`（`768×768` 视口，将 `512` 路径精确平移 `+128` 居于 `(384, 384)`，四边留白 `16.6667%`，与 `108dp` Adaptive Icon 全画布标志占比 1:1 相等，零误差 180° 中心对称），`ReminderEngine` 改用 `R.drawable.ic_stat_campora`。`brand_mark_mono`（原 `campora_mark`）与 `VivoReminder` 槽位策略保持不变。
  - 重构 `app/src/main/res/` 存储结构：通过 `app/build.gradle.kts` 的 `sourceSets.named("main").res.setSrcDirs(...)` 拆分为 `brand/`、`launcher/`、`notification/`、`school/`、`theme/`、`system/` 6 个域目录；统一 `brand_*` / `launcher_*` / `ic_launcher*` / `ic_stat_*` / `school_*` 命名前缀；抽离品牌色令牌至 `res/brand/values/brand_colors.xml`；新增 [docs/RESOURCES.md](RESOURCES.md) 并在 `AppIconTest` 中加入目录、前缀、色值令牌、平移缩放与中心对称强校验。
- 实际测试结果：以本次 PR 与合并后 `main` 的 GitHub Actions CI 结果为准；真机状态栏、通知中心、桌面与 APK 安装器显示效果**未测试**。

# 文档校对与分支清理（1.2.23 / 80，仅维护文档）

2026-12-14 | Claude（按所有者明确指令） | 临时分支 `claude/docs-reconcile-1.2.23` -> PR 合并 `main` 后删除
- 基于 `main` `5934dfd`（[Build Campora APK #49302116783](https://github.com/ChenDNDN/campora/actions/runs/49302116783) 已通过）。未修改 `app/`，按 `AGENTS.md` 维护文档规则保持 `versionName = 1.2.23` / `versionCode = 80`。
- 分支清理：按所有者指令删除远端除 `main` 外的全部 18 个历史分支（`chatgpt/*` 与 `fix/*`，其中 `chatgpt/launcher-icon-scale-1.2.17` 已被后续 1.2.18–1.2.23 图标提交取代），待本 PR 合并后亦删除本临时分支，使仓库仅保留 `main`。
- 文档更正：对照 1.2.23 实际代码与工作流，统一更正 `AGENTS.md`、`README.md` 与 `docs/` 全部文档中的过时表述（JKS Alias 统一小写 `campora`、补全六项 Secrets、补充 TUST 实验性认证与多高校现状、更新 4 主标签 / Glasmio 0.1.6 / Campus Motion 2.1 / 侧推面板 / 受限离线法律文档 WebView / 严格 `cn.campora.app` 备份策略、刷新 `KNOWN_ISSUES.md` / `ARCHITECTURE.md` / `ROADMAP.md` / `TASKS.md` / `TESTING.md` / `PROJECT_STATE.md` / `API.md` / `QQ_AUTH.md` / `SCHOOL_AUTH.md` / `DESIGN_SYSTEM.md` / `BRAND_IDENTITY.md` / `DECISIONS.md` / `MIGRATION.md` 及历史提案状态头）。
- 实际测试结果：以本 PR 对应的 GitHub Actions CI 结果为准；不涉及 APK 逻辑变更，iQOO 13 真机验收状态不变。

# Campora 1.2.23 / 80

分支 `chatgpt/origin-notification-artwork-1.2.23` 基于 `8f0a724`。1.2.22 在 OriginOS 17 真机复现两处彩色标志偏大。系统图标改用原始矢量，保留桌面别名。上版 [构建 #183](https://github.com/ChenDNDN/campora/actions/runs/49295923139) 通过。提交、PR、构建与安装验证跟踪 [#42](https://github.com/ChenDNDN/campora/issues/42)。

# Campora 1.2.22 / 79 交接状态

main 基于 `84ccb5b`，采用已核对的图标快照 `a12a730`。按深浅色桌面图标统一标志比例。APK 和圆形入口复用现有桌面图标，通知、菜单、关于页与主题图标共用单色矢量。应用图标资源由 19 个文件精简为 8 个。

已静态核对资源引用。AppIconTest 覆盖图案路径、内缩与入口复用。构建及签名结果见 [#42](https://github.com/ChenDNDN/campora/issues/42)。OriginOS 显示和覆盖安装待真机确认。

# Campora 1.2.21 / 78 交接状态

main 基于 `0655845`。通知标题与状态栏的单色标志居中缩至 1.2.20 的 80%。应用级彩色图标另用独立资源，按相同比例缩小标志，系统应用信息等位置也可能使用它。桌面两个别名、设置预览与 SuperX 保持原样。

AppIconTest 校验图案路径、留白、填色以及应用级和桌面图标的分离。构建和签名结果见 [#42](https://github.com/ChenDNDN/campora/issues/42)。OriginOS 取图方式、外框和实机显示待确认。

# Campora 1.2.20 / 77 交接状态

main 基于 `a93ce76`。通知中心与状态栏使用透明底 Campora 单色标志，复用深浅色品牌图的两条路径，去掉旧学士帽。vivo / iQOO SuperX 在生成课程通知时读取已启用的深浅色桌面图标。升级时刷新仍在通知栏的有效提醒，保留已划掉提醒的去重记录。

新增通知轮廓与深浅色映射测试。构建及签名结果见 [#41](https://github.com/ChenDNDN/campora/issues/41)。iQOO 13 实机效果、原子通知准入与覆盖安装待验证。

# Campora 1.2.19 / 76 交接状态

main 基于 `43a7827`。深色、浅色桌面图标沿用 Campus Assistant 1.2.15（`2c33ce7`）的 `16.6667%` 四边内缩，复用 Campora 原有矢量预览图。普通与圆形入口共用对应前景。系统主题单色图标恢复原版 mdpi 至 xxxhdpi 五档资源。设置预览、包名与签名配置不变。

已比对 1.2.13 和 1.2.15 的图标引用与前景资源。构建与签名结果见 [#40](https://github.com/ChenDNDN/campora/issues/40)，iQOO 13 桌面显示与覆盖安装待真机验证。

# Campora 1.2.18 / 75 交接状态
- 桌面 Adaptive Icon 深色、浅色与单色前景恢复为所有者提供的 `campus-assistant-brand.zip` 原版 Android 资源参数：`translateX/Y=8.176`、`scaleX/Y=0.179`；与原始 `mipmap-xxxhdpi/ic_launcher_foreground.png` 的 432×432 资源及 232×212 可见范围一致。设置页预览不作缩放修改。版本 1.2.18 / versionCode 75。

- Android 品牌名与桌面显示名：Campora；Android Application ID：`cn.campora.app`。未来 iOS Bundle ID 规划 `cn.campora.app`；HarmonyOS `bundleName` 暂定 `cn.campora.harmony`，两个原生工程未建立。
- Android `applicationId`、Gradle `namespace`、全部 Kotlin 源码及测试包统一为 `cn.campora.app`；58 个主程序 Kotlin 文件、33 个单元测试文件、1 个 Macrobenchmark 文件全部迁移至新目录与包声明。Manifest 相对组件名、AppIcon activity-alias、R 与 BuildConfig 均按新 namespace 解析。当前仓库树中的代码、配置和文档均已扫描，未发现旧命名空间字符串或旧源码目录。
- 已接入所有者上传的原版品牌矢量图标：浅色/深色 Adaptive Icon、单色图层、设置页预览；深浅色应用图标切换逻辑保留。iOS AppIcon.appiconset 与 Web 图标仍保留在所有者原始 `campus-assistant-brand.zip`，待对应工程创建时导入/适配。
- 备份只接受 `app=cn.campora.app` 的当前 Campora 文件（schemaVersion 1），不兼容其他应用身份或旧版本备份；导入后作为离线归档独立查看，不与实时教务数据混合。应用身份变化后不迁移旧沙盒、QQ 会话或学校认证状态。QQ callback scheme（APP ID 1906666851）保留；QQ 互联控制台需由所有者把包名改为 `cn.campora.app`、MD5 改为 `8E778710CE00A4D606AC87D13274001D`，更新后再做真机登录验收。CAS App Links 如获批域名上线，assetlinks 使用新包名和 SHA-256 `25:19:1F:14:2E:75:BF:BF:EF:31:AE:5A:43:27:39:B2:F9:2C:43:7A:F8:1F:32:75:C4:07:58:ED:33:46:4E:15`。
- Release APK 固定 V2 + V3：V1=false、V2=true、V3=true、V4=false。JKS `campora-release.jks`，Alias `campora`，RSA 4096 / SHA256withRSA；指纹见 `docs/SIGNING.md`。JKS/密码不进入仓库。
- GitHub Actions 需要所有者更新六项 Secrets：`CAMPUS_KEYSTORE_BASE64`、`CAMPUS_KEYSTORE_PASSWORD`、`CAMPUS_KEY_ALIAS=campora`、`CAMPUS_KEY_PASSWORD`、`CAMPUS_SIGNING_CERT_SHA256`、`CAMPUS_SIGNING_CERT_MD5`。在 Secrets 与 QQ 控制台完成前，不合并 main，避免 main 发布任务用旧凭据失败。
- PR #36 分支 `chatgpt/campora-signing-v2-v3`；GitHub Actions CI [#165](https://github.com/ChenDNDN/campora/actions/runs/49249527896) 已通过单元测试、Lint、Debug APK、SFCompose 资源校验与许可证清单。所有者已确认六项签名 Secrets 已配置、Alias 为小写 `campora`，QQ 互联 Android 包名与 MD5 已更新。PR 中正式 Release 构建按工作流规则跳过，固定签名 Release 尚未实测；iQOO 13 真机验收待进行。

# 1.2.15 / 72

分支 `chatgpt/mirrored-motion-1.2.15` 基于 `f030452`，[Issue #33](https://github.com/ChenDNDN/campus-assistant/issues/33)。PageMotion 从原 400/1.0 弹簧获取规范时间曲线，反向使用 1-f(1-t)，保持同一时长；CampusMotionLeg 统一方向、42%/58% 交接，页内和跨层透明度与位移镜像，手势使用相同视觉函数，打断/手势收尾沿用弹簧。扫码覆盖层 220ms 原位淡变、底页不透明，手势也不位移；顶栏固定与卡片收回机制未改。101 点单测覆盖镜像、预测与扫码。新版 CI 和实机尚未验证；上版正式构建 [#146](https://github.com/ChenDNDN/campus-assistant/actions/runs/49205470777) 通过。Auto-merge 仓库开关已启用，PR 仍须满足 CI。

# 1.2.14 / 71

分支 `chatgpt/campus-motion-2.1-1.2.14` 基于 `0d3c540`。[Issue #31](https://github.com/ChenDNDN/campus-assistant/issues/31)。PageMotion 5%/400/1.0、42% 交接；CampusMotionLeg 对页内和跨 Main/Settings/Scanner 平面采用相同互斥透明度规则，预测返回改为不透明上下页（上层随手势滑到屏外）；CampusMotionController 仍是唯一导航时钟。CampusOverflowSelection 与动作队列等待 MutableTransitionState 真实 closed/idle 后执行一次；两处右上角菜单绑定有效访问周期，离开时丢弃待执行动作。主页加减号读取同一浮层 reveal。新增单测，CI 与真机未验证；正式签名构建依 main 发布规则。[上版正式构建 #144](https://github.com/ChenDNDN/campus-assistant/actions/runs/49138010237) 成功。

# 1.2.13 / 70

分支 `chatgpt/campus-motion-1.2.13` 基于 `295404a`，关联 [Issue #29](https://github.com/ChenDNDN/campus-assistant/issues/29)。PageMotion 使用 10%/400/1.0 无回弹弹簧、双层交叠；正文、固定顶栏、底栏及覆盖层改由全局 CampusMotionController 的单个进度驱动；自有可保存路由栈与双层合成，预测返回显示真实前页，完成后提交栈，取消恢复；快速反向沿用当前双页与速度，第三个目标先完成当前过渡再进入。快捷菜单按 root visit 与 generation 重建，不保留未完成关闭状态。SpatialEffectCache 按尺寸/密度/输入缓存原生效果。首轮 CI #142 成功，追加架构提交需重新验收。可选 Macrobenchmark 模块与 debug JankStats 仅本地测量，尚未实测；签名与 CI 以最新 PR/Actions 为准。上版正式构建 [#141](https://github.com/ChenDNDN/campus-assistant/actions/runs/49115811962) 通过。

# 1.2.12 / 69

分支 `chatgpt/fixed-header-1.2.12` 基于 `0f4585a`。新增 CampusFixedHeader，统一顶部槽位并拆离 NavHost、设置 AnimatedContent、扫码淡入淡出层。设置/扫码通过状态绑定更新目标按钮，保留正文、侧推和玻璃效果。新增几何/槽位单测；CI、签名及真机验收以 [Issue #27](https://github.com/ChenDNDN/campus-assistant/issues/27) 关联 PR 为准。[上版正式构建](https://github.com/ChenDNDN/campus-assistant/actions/runs/49112750182) 通过，真机未验证。

# 1.2.11 / 68

同一 PR #26 追加 CampusMorph.kt：四组原生路径形变；原生动画与手势进度绑定。新增几何测试，CI 以最新提交为准，真机与 120Hz 实测待验证。

分支 `chatgpt/glass-accent-1.2.11` 基于 `a43b846`。独立底栏玻璃 accent，深色纯白、浅色纯黑；其他图标及文本不改。CI 及正式签名以 [Issue #25](https://github.com/ChenDNDN/campus-assistant/issues/25) 关联 PR 与 Actions 为准，真机未验证。

# 1.2.10 / 67

分支 `chatgpt/graphite-dark-1.2.10` 基于 `8413f18`，按 [Issue #23](https://github.com/ChenDNDN/campus-assistant/issues/23) 统一深色语义色板及旧硬编码。保留 Glasmio 原生采样、相机和图片预览专用黑色，浅色页面不改。CI、签名和真机结果以 PR / Actions 为准，真机尚未验证。上版 [正式构建](https://github.com/ChenDNDN/campus-assistant/actions/runs/49099114991) 已通过。

# 1.2.9 / 66

分支 `chatgpt/course-sheet-1.2.9` 基于 `6ea4cf5`。课程使用原有 course/ 路由标识，入口统一交给当前业务作用域内的底部面板，权限由既有业务规则判断。提交、CI 与实测结果见 [#21 关联 PR](https://github.com/ChenDNDN/campus-assistant/issues/21)。[上版正式构建](https://github.com/ChenDNDN/campus-assistant/actions/runs/49094197338) 通过。真机未验证。

# 1.2.8 / 65

分支 `chatgpt/page-offset-1.2.8` 基于 `69fdfee`，首个提交 `8f86f34` 调整转场位移与回归测试，后续统一通知设置的深浅色样式。提交与最终构建信息见 [PR #20](https://github.com/ChenDNDN/campus-assistant/pull/20)。[上版正式构建](https://github.com/ChenDNDN/campus-assistant/actions/runs/49092171925) 通过。API 37 模拟器覆盖 1.2.6 后测试课表保留，系统实时通知可进入课程详情，关闭后通知和闹钟撤销，相册双码可选择。16 次底栏点击录屏 135 帧未见纯色内容区。原子通知仍待 iQOO 真机验证。

# 1.2.7 / 64

[Issue #17](https://github.com/ChenDNDN/campus-assistant/issues/17) · [PR #18](https://github.com/ChenDNDN/campus-assistant/pull/18)。分支 `chatgpt/notifications-1.2.7` 基于 `a4deae9`，功能提交 `7e07e9c` 的[首轮 CI](https://github.com/ChenDNDN/campus-assistant/actions/runs/49090510850)通过。后续修正课间重新同步、系统权限变更和夜间调度。签名及覆盖验证结果追加在 PR。仅允许 main 发布，保留固定证书。真机需测原子通知场景授权、后台限制、相机识码与高刷切换。详见 [验收](TESTING.md) 和 [架构](ARCHITECTURE.md)。

# 1.2.6 / 63

分支 `chatgpt/tab-timetable-1.2.6` 基于 `bd55414`，实现 `62011dd`。[Issue #15 及关联 PR](https://github.com/ChenDNDN/campus-assistant/issues/15) 跟踪标签切换、节次表、圆形控件、班车周表与字母气泡。旧版参考为 NativeTimetable.java 与 academic.css，仅原生 Compose 实现。已复核后勤部四张时刻表。本地 SFCompose 201 个候选一致。待 [Actions](https://github.com/ChenDNDN/campus-assistant/actions/workflows/build-apk.yml) 和设备验收。

上版 [1.2.5 正式构建](https://github.com/ChenDNDN/campus-assistant/actions/runs/49069523583) 通过，API 37 模拟器覆盖安装和扫码预览复测通过。

# 1.2.5 / 62

分支 `chatgpt/preview-fallback-1.2.5`，基于 `bad94ab`，修复提交 `5e82fe2`。[Issue #13 及关联 PR](https://github.com/ChenDNDN/campus-assistant/issues/13) 跟踪低帧率扫码。上版 [Actions #121](https://github.com/ChenDNDN/campus-assistant/actions/runs/49067892283) 通过，模拟器实测摄像头 8–9 fps 时已产生 592 帧仍有遮罩。新版本需验证回归测试、签名构建、原设备覆盖与预览。相机物理性能仍待真机测试。

# 1.2.4 / 61

- 分支 `chatgpt/page-motion-1.2.4`，基于 `efaafee`，实现提交 `6702cf2`。[Issue #11](https://github.com/ChenDNDN/campus-assistant/issues/11) 和 [PR #12](https://github.com/ChenDNDN/campus-assistant/pull/12)。
- [Actions #119](https://github.com/ChenDNDN/campus-assistant/actions/runs/49067041876) 通过，包含班车资源与相机稳定帧回归测试。已对照后勤部常规班次两张原图。本地 SFCompose 扫描一致。复审增加地图原图分块，每块最大 2048 × 2048，最终检查见 PR。
- ADB 无设备，真机与覆盖升级待按 [TESTING.md](TESTING.md) 验收。班车为离线数据。正式包以合并后 [main 的签名构建](https://github.com/ChenDNDN/campus-assistant/actions/workflows/build-apk.yml?query=branch%3Amain) 为准。

# 1.0.38 Restore native home menu and refine overflow spacing

- Compared the same-size 698x1536 screenshots: Campus Assistant regular icon centers about 116px apart; ChatGPT regular icon centers about 93px apart. Adjust shared menu center pitch from 60dp to 48dp (~20% tighter), end padding 10dp to 8dp, horizontal inset 16dp to 24dp, icon gap 14dp to 16dp. Content-measured width, original labels/brand version, equal center spacing and edge-inclusive pressed backgrounds for classic and in-window settings menus retained.
- Liquid Glass home: restore published GlasmioMenu and GlasmioMenuItem native morph, native press/drag, and close callback before navigation. Use explicit heightOverride = measured pitch × count + two native 10dp insets. Native stock menu retains its own 20dp icon gutter, horizontal padding and highlight geometry (not app-owned full edge highlight); no custom fork. Settings retains in-window menu to avoid rapid-back popup artifacts.
- Remove all app-added campusGlassOutline modifiers/helpers from 1.0.37; preexisting borders and upstream material rims remain. Keep scanner fade, positions, shared toolbar, native navigation, dark mode correction, signing and other functionality unchanged.
- Version 1.0.38/code39. CI and device acceptance pending.

# 1.0.37 Overflow layout, scanner positioning, and glass outlines

- Both themes' home/settings overflow use common 24dp icon slots, 60dp center pitch (scales with font scale), 10dp extra first/last edge inset, measured label width, and edge-inclusive pressed backgrounds. The final version row uses the same pitch as all other rows; the title and subtitle are centered in the slot. Glass home popup now uses the same in-window panel as settings so native popup content insets cannot leave dead edge strips; its former Glasmio menu morph is replaced by the existing in-window reveal. The stock Glasmio navigation bar and its optical/gesture pipeline are unchanged.
- Liquid Glass scanner: 220ms fade both ways as classic; gallery left/torch right 52dp, shared GlasmioTopBar and shared leading button size/geometry with home, back arrow. Camera preview still mounted after enter and removed before exit; live TextureView is excluded from sampled glass and controls use camera-safe non-sampling fallback.
- Shared closed-contour outline in light/dark for app-owned Clear icon buttons/search/menu/drawer footer, card/group/settings capsule, external action and scanner controls. Native Glasmio navigation and library internal components keep their own renderer outlines. No device-side visual proof yet; verify all screens, theme modes, press edges, camera contrast, system insets and animations on target phone.
- Version 1.0.37 / code 38; signing/package/SDK unchanged. CI pending.

# 1.0.36 Restore original Glasmio navigation

- Owner requested restoration of original Glasmio 0.1.6 navigation motion, followed by a color-only integration. Removed MaskedGlassNavigation and its obsolete geometry tests; reinstated the published GlasmioNavigationBar without modifying library physics, lens geometry, gestures, or shader. Only the app-local navigation palette and existing classic outline icon resolver are supplied. No app navigation haptic.
- Normal ink uses opaque gray (light #66666B, dark #AAAAAF); selected/lens accent uses black in light, white in dark. Do not collapse accent into content. The vector resolver is independent of selected route so whole-icon fill cannot jump on route changes. Keep both original upstream rendering planes and their color-filter behavior.
- Important: Glasmio's native resting selection filter is still upstream-controlled; the exact per-pixel color behavior during all transitions must be verified on a physical device. No claim of an exact independent pixel mask; no fork or custom gesture code. Settings/search/scanner changes from 1.0.35 retained. Fixed signing and package unchanged. CI pending.

# 1.0.35 CI repair

Build #90 failed at compileDebugKotlin because GlassScannerChrome uses statusBarsIgnoringVisibility and navigationBarsIgnoringVisibility without ExperimentalLayoutApi opt-in. Added function-scoped opt-in, no UI or version change. Retry pending.

# 1.0.35 Liquid Glass refinements

- Liquid Glass navigation uses Glasmio Clear surfaces with one moving capsule geometry and complementary path clips for original/selected icon planes. Route only drives destination/semantics, not glyph tint or fill. No tab haptics. The public stock navigation component is replaced by a host using the same Glasmio material renderer; gesture feel is not identical to the upstream stock component.
- Search X grows as a whole fixed circle, never clipped into a narrowing slot. Opening spring, existing IME close progress. Settings overflow becomes in-window Clear surface with 70dp minimum brand row and content-driven height; single owner of back handling removes it before exiting. Clip settings transition and consume extra back during exit. OS predictive back artifact still requires device validation.
- New scanner: rounded aperture, top-left close, centered gallery/flash capsule, opaque vertical panel transition; native preview mounts after entry and unmounts before exit. Camera-safe translucent controls, no live camera backdrop sampling. Existing scanner business flows preserved.
- Classic theme design unchanged. Version 1.0.35 / code 36. Package/signing unchanged. CI and device tests pending.

# 1.0.34 Liquid Glass fixes

- Only Liquid Glass mode: upstream Glasmio Clear diffusion 0; settings header/search use explicit Clear surfaces and stable full-window opaque background recording, independent of IME resizing. Search retains original keyboard-inset close timing and avoids compositing a fading sampled layer. Actual device verification pending.
- Main overflow and settings menu use original icons, 204/218dp widths, and defer navigation until menu onClosed; scanner enters/exits as an opaque independent overlay (no whole-screen camera fade) and hides main floating bars during scanning. TextureView remains outside page sampling; camera-safe controls use translucent dark fill, not fake camera backdrop capture.
- Glasmio tab symbol resolver uses classic home/calendar/four-dot vectors and no app haptic. Other Glasmio actions bridge to app haptic preference; existing classic press-source behavior unchanged.
- Reuse classic drawer gesture, layout, regional blur, restore settings return behavior; Clear glass footer controls in Liquid Glass mode. Remove the sheet drawer implementation.
- Existing business/data/signing configuration preserved; 1.0.34 versionCode 35. CI and iQOO device validation pending. Need specifically inspect screenshots/IME transitions, popup close -> scanner, haptic coverage and drawer drag.

# 1.0.33 CI retry

PR #10 run 48704803045 failed at compileDebugKotlin: published Glasmio 0.1.6 does not accept `switchContentDescription` on GlasmioSwitchPreference. Removed unsupported optional argument, retained title and switch callback. Version unchanged; retry unverified.

# 1.0.33 Glasmio theme migration candidate

- Actual Glasmio 0.1.6 upstream, source reference 8cd9a9416a3a57dad41dc43f5d4c4137d9006e13. Replaces custom Haze/AGSL bottom bar, deletes GlassMotion/GlassAgslLens/LiquidGlassBottomNav and their tests. Classic UI remains selectable. Theme labels: 经典 / Liquid Glass. Appearance (system/light/dark) remains independent.
- DataStore migrates navigation_style=glass to design_theme=liquid_glass, waits for successful persistence before starting a new MainActivity task; new activity reloads saved appearance and design. No process kill or data deletion.
- Build candidate changes minSdk 26 -> 31, compileSdk 37.1, AGP 9.4.1, Gradle 9.6, JDK 21, Kotlin compose plugin 2.4.21 and Compose BOM 2026.09.00 to match upstream. targetSdk and fixed-signature configuration remain unchanged. This intentionally stays in PR until owner accepts Android 8–11 installation loss and CI validates the artifacts.
- Main tabs, backdrop host, header, drawer sheet, shared page/card/list, settings rows/preferences, search/header, confirmation dialogs and basic school credential fields use Glasmio in Liquid Glass mode. Some bespoke course grids, scanner, maps, school picker, auth controls and business detail layouts still need visual audit/conversion. Native navigation stack remains Navigation Compose, not Navigation3; original screen animations retained where not migrated. This is a partial migration, not complete one-to-one replacement.
- Upstream Apache-2.0 applies to original code; third-party icon assets / Apple artwork have separate terms. No SF Pro font or upstream demo wallpapers copied. Review AAR asset redistribution before release; keep upstream legal notices.
- CI and physical device verification pending. Upstream 0.1.6 artifact availability has not independently been verified. Test theme persistence/restart, both themes, API31 and API33+, all business routes, IME, modal backdrop, signing and upgrade. Do not merge if incompatible.

# 1.0.32 — optical liquid glass

- Base: main 92fe538; 1.0.31 CI 48695164541 succeeded including fixed-signature release.
- API 33+ applies RuntimeShader RenderEffect to a dedicated Haze-drawn rectangular backdrop; the glyph row is a sibling and is never sampled. SDF/smin, inward radial UV warp, 2dp dispersion band, diagonal rim, inner Fresnel and bottom inner shadow. Haze radius reduced to 5dp light / 7dp dark. The optical model is an approximation, not Apple proprietary rendering.
- API 31–32 keeps Haze at 15dp, no RuntimeShader, with three-pass geometric lighting and area-conserving motion. API 26–30 never attaches Haze; uses geometric material and 14dp shadow. No measured FPS claims.
- Press scale 1.10, damping .55, magnetic icon translation up to 5dp, spring scale, original route and haptic semantics. Full page background is captured; bottom spatial blur remains off for glass. No signing or business changes.
- Adjust GlassOptics.forTheme in GlassMotion.kt: refractionStrength dimensionless (1.0 = 7dp edge deflection plus 7.5% center contraction); dispersion in dp (red/blue +/- value at edge, zero after 2dp); blurDp, tintAlpha. Keep combined tint <= .12. Device tests for shader compilation, actual backdrop, gestures, clipping, dark/light, performance and fixed-signature upgrade pending; CI not yet verified at authoring.

# 1.0.31 — Floating Liquid Glass navigation

- Base: main e11a3933; minSdk 26, compile/target 36, Kotlin 2.1.21, Compose BOM 2025.05.01. Haze 1.6.5 uses Compose Multiplatform 1.8.0 / Kotlin 2.1.0 dependencies; confirm resolved AndroidX 1.8.2 in CI.
- API 33+: Haze + cached RuntimeShader / ShaderBrush with rounded-box SDF, polynomial smooth minimum and simulated optical lighting. API 31–32: Haze (explicitly enabled on API 31) + area-conserving Canvas. API 26–30: no Haze source/effect or AGSL initialization; gradient, shadow and 1dp rim. Device shader initialization failure falls back to Canvas.
- The underlying page no longer has its separate bottom spatial blur in glass mode. Existing top, drawer, settings and classic navigation effects remain. Source captures the placed page; the overlay is a sibling.
- Keep 98dp + system inset page bottom clearance, three NavHosts, route callbacks, accessibility labels, and the persisted appearance switch. Drag owns the complete capsule region while the drawer is closed; selection commits once on release with slot-normalized velocity, spring, rubber band and center-cross haptics. Original icon glyphs retained.
- AGSL simulates specular/refraction-like light, not true optical ray tracing or per-pixel background displacement. Blur/AGSL, API 31 vendor behavior, gestures, list scroll, frame pacing and real device install must be tested. CI not yet verified at authoring. No signing changes.

# 最新交接 1.0.30

- 学校统一身份认证页：天津科技大学校徽裁剪透明外边距，与北邮校徽统一可见直径约75.17dp，白底限定在校徽内部，不再绘制外圈白色背景。
- 设置首页将触觉反馈、外观和应用图标收纳至常规，常规和权限管理共用胶囊；常规页四个独立胶囊按触觉反馈、外观、主页面导航、应用图标排列。外观与导航共用右侧弹出选择卡，当前项带勾，箭头翻转；选择即时生效。
- 新增经典/液态玻璃底部导航样式，默认经典，DataStore 持久化；玻璃样式利用现有页面区域模糊、半透明浮动胶囊、高光描边和滑动选中镜片模拟玻璃效果，保留三个标签及页面栈；不改顶部导航、固定签名或业务逻辑。真机视觉和 CI 待验证。

# 最新交接 1.0.29

- 将学校选择器的更换学校标题改为切换学校；确认时根据原页面栈返回学校统一身份认证或学校，首次从设置选择学校仍进入学校概览；保留原有退出认证确认、学校隔离及输入草稿机制。
- 学校选择/切换底部确认胶囊使用深浅色绿色配色，保留禁用与加载状态。
- 实时教务查询移出设置首页，仅在选择北京邮电大学时于学校概览常用校区下方独立显示；页面仍要求当前北邮身份认证。固定签名不变，CI 与真机验证待完成。

# 最新交接 1.0.15

- 1.0.15 / 16：学校认证学工号/密码固定外部标签与胶囊输入框，非浮动；学校选择和身份信息行共用 58dp 最小高度，学号完整显示，顶部学校校徽使用 APK 内置矢量资源（SVGLOGO BUPT，保留来源），移除成功状态标题下的小字；异常提示保留。
- 键盘弹出时关闭底部区域空间模糊，设置搜索栏底部渐变与阴影改为实色无阴影，子设置页不再绘制无意义底部模糊；顶部效果保持。主页面也按键盘显示状态关闭底部模糊。
- 首页与设置右上菜单恢复独立 Popup 卡片，6dp 间距、24dp 圆角、固定窗口与宽高、轻微等比缩放淡入淡出（180/140ms），保留按钮、菜单内容和现有阴影体系；空间不足时向上弹出。移除按钮形变和旧几何测试，新增弹出定位测试。
- 1.0.14 CI 48506806267 成功，固定签名不变，新 CI/真机效果待验证。

# 最新交接 1.0.14

- 1.0.14 / 15：按所有者参考图重构账户页，使用学校标题、头像、三行身份信息卡、操作卡和独立红色清除按钮；学号默认脱敏，真实姓名来自已校验身份，无身份时显示未认证，不用示例数据。深浅色沿用现有主题与阴影规范。
- 增加更换学校子页及 DataStore 学校配置，当前仅支持 bupt；选择当前学校不影响认证记录。重新校验与切换账号进入独立认证路径，前者预填当前学号、后者为空；清除本机记录前二次确认。设置搜索可找到更换学校。未修改学校认证网络协议。
- 基于 1.0.13 CI 48496132805 成功；新 CI 和真机视觉待验证。固定签名不变。

# 最新交接 1.0.12

基于 951e2fd748912b987af70f6d30c261b21999d48b
- 1.0.12 / 13：北邮 CAS 接入预研及可配置客户端。使用官方外部浏览器、HTTPS App Link、随机一次性 state、学校 serviceValidate 校验、学工号及姓名解析；Android Keystore AES-GCM 加密保存最后校验的身份，不保存密码、Cookie、票据，不写入离线备份。设置认证页、账户及首页姓名联动。
- 未获得 Campus Assistant 专属注册 service/属性授权及 HTTPS 域名，默认禁用自动身份绑定；官方教学云入口可使用。身份缓存不等于有效在线会话；重新认证利用浏览器已有 SSO（是否有效由学校决定）。退出仅清本机记录。
- 基于 1.0.11 CI 48490187341 成功；新增 CAS XML 解析测试，CI、学校授权及真实账号端到端验证待完成。固定签名保持不变。

# 最新交接 1.0.11

2026-12-10 | ChatGPT | main
基于 24e67e89969361a517b123c7d87ac48f06fc17f3。
- 全局三瓣阴影峰值 alpha ×0.5，扩散距离及纵向偏移 ×1.5，采样 18→24，菜单阴影范围 21dp，预留 23dp；保留层级和深色比例。
- 设置输入非空显示内部清空 X；外部 X 和系统 IME 收起只结束编辑，不清除关键词与结果；子页返回保留搜索。无匹配时居中圆角搜索图标及“无匹配的设置”。
- 录屏显示旧 Popup 动态尺寸时向屏外溢出、整卡从右侧进入。改为最终尺寸恒定的 Popup 与显式锚点定位，内部实际绘制矩形从 48×48dp 至内容宽高，右边界及顶部固定，24dp 圆角不缩放，首尾按压保持整卡裁切，过渡期间禁用菜单项。新增几何及阴影测试。
- 1.0.11 / 12，基于 1.0.10 CI 48487672261 成功；固定签名不变，新 CI 和真机待验证。

# 最新交接 1.0.10

2026-12-10 | ChatGPT | main
基于 6fabd1dd79d03029a081deba21454fc0c8074802。
- 统一 CampusElevation 视觉层级（Flat / Content / Floating / Menu / Modal），三瓣高斯衰减阴影，18 段 alpha 按 source-over 反解，兼容当前 Compose，不新增图形依赖；深色降低黑影，沿用表面与描边。已接入业务卡片、设置卡片、悬浮控件、展开菜单及导入对话框。
- 主菜单实际尺寸从 48dp 按钮扩张至内容宽高，固定 24dp 圆角、同顶同右锚点、首尾行贴边裁切，压态填满圆角范围；设置菜单沿用独立锚点及边距。
- 扫一扫全屏沉浸式相机、中心缩放淡入淡出（300/240ms）、退出暂停相机并恢复系统栏；系统选择图片，限制解码最长边 2560px、本地 ZXing 多方向和反色识别，保留复制、手动打开链接和手电筒；无相机授权也能选图。
- 1.0.10 / 11，基于 1.0.9 CI 48485498335 成功；固定签名不变，CI、真机相机、动画、渲染性能待验证。

# 最新交接 1.0.9

2026-12-10 | ChatGPT | main
基于 c4d9f7620b4b64921b646cbbfc6a6c92b498aca7。
- 左侧栏底部按钮在纵向拖动及惯性滚动时原地淡出，停止后原地淡入（130/190ms，按录屏估算）；不修改底部按钮位置或大小。滚动期间禁止误触。
- 三个主标签 NavHost 常驻，稳定布局只放置当前标签；取消页面互相淡出造成的空白帧，保留独立返回栈及列表位置；列表缓存按标签和业务路由隔离。
- 设置首页移除账户、应用偏好、数据管理、关于的分组小字，保留原有卡片分组和功能。
- 主界面与设置共享浮层采用有透明留白的圆角渐变软阴影，避免原生窗口阴影被矩形边界截断；菜单展开主体快速不透明，保持原锚点、宽度和动效。
- 1.0.9 / 10，固定签名保持不变；1.0.8 CI 48461788620 成功。新 CI、设备逐帧比对待验证。

# 最新交接 1.0.8

2026-12-10 | ChatGPT | main
基于 9dad364de15497ce27872ce156663b70e28c6583。
- 按页面路由保存列表索引和像素偏移，业务和设置页面返回时恢复；保留独立标签导航栈。页面内教室筛选及设置搜索保留，移除全局业务搜索页面、顶部/侧栏/更多搜索入口及路由。
- 主菜单自适应文字宽度，保留展开过渡；添加真实相机扫码页（ZXing、本地二维码/条码识别、授权、复制、手电筒、明确点击打开 HTTP/HTTPS 链接）。设置应用偏好新增权限管理及系统权限入口。
- 开关采用截图黑白配色、56×34dp 自定义滑块；设置搜索叉号打开统一时间轴、收起继续跟随 IME；设置右上角信息按钮弹出锚定菜单（问题反馈、帮助、隐私、开源许可、版本），实际内容按项目可用功能组织。
- 1.0.8 / 9，基于 1.0.7 CI 48457358571 成功；新 CI 和设备相机、滚动恢复与动画待验证。

# 最新交接 1.0.7

2026-12-10 | ChatGPT | main
基于 a2d16eb170893f07a1781b250782ab031f396436。
- 浅色底栏取消透明黑色与浅灰的 RGB 插值，改为固定选中颜色的 alpha 过渡；离开选中态即清除背景，避免两个灰色胶囊同时出现；图标外轮廓、触觉反馈和固定尺寸不变。
- 按所有者截图采样：深色主背景 #000000，悬浮控件 #303030，选中胶囊 #1F1F1F；统一主界面、设置及冷启动窗口。保留现有功能性强调色。
- 右上角菜单替换为原生 Compose Popup：与顶部胶囊顶端、右端对齐，224dp 宽、24dp 圆角、图标与文字分行、分隔线；从右上角展开/收回，缩放与透明度共用过渡，220/170ms 为依据视频估计。保留校园业务入口，不引入 ChatGPT 聊天专属按钮。外部点击/返回关闭。
- 1.0.7 / 8；基于 1.0.6 CI 48358668589 成功，当前 CI 和真机动画对比待验证。

# 最新交接 1.0.6

2026-12-10 | ChatGPT | main
基于 463e28a93fc11035aaca19e9a5021e5b063a09ad
- 底栏实心/描边共用外轮廓，保留固定尺寸；不改动导航业务结构。
- 搜索 X 仅请求 IME 收起，宽度、叉号透明度/缩放/位置跟随真实 IME Insets 同一进度；无软键盘时回退到 260ms。
- 首帧等待持久化主题和初始 insets；系统窗口采用中性深色启动背景、禁用旧启动预览，API 31+ 同步应用级夜间模式。
- 删除 10 个已替换且不再引用的旧自适应前景 PNG；保留现用预览、monochrome、密度回退与地图等业务资产。不启用全量 R8 混淆。
- 在所有者确认后将业务菜单重构并入 1.0.6 / 7：统一 BusinessNavigation 业务注册表、三主入口独立返回栈、首页真实离线摘要、更多分类、全业务搜索、课程详情、校园通知与个人记录独立页、设置分组。保留外部官方网页、当前 Campora 离线备份、固定签名及现有视觉动画。
- 仅一个已导入课表学期可用，不伪造学期切换或实时数据；当前 CI 和设备导航状态恢复测试待验证。

# 最新交接 1.0.5

2026-12-10 | ChatGPT | main
基于 e4bf23b4f35b56cf3719cb6a5a42f4d9f0f9ae17；1.0.4 CI 48346720198 成功。
- 侧栏底部按钮仅透明度渐变，不再位移、缩放或模糊；按压显示局部圆形色层。
- 底部导航固定 74×48dp，选中和按压不改变尺寸。
- Adaptive Icon 直接复用设置预览图，按 108dp 层 / 72dp 可见窗口匹配标志比例；Android 13+ 使用原子别名切换。桌面外框尺寸、蒙版及主题着色由系统启动器决定。
- 设置「外观」上方新增「触觉反馈」开关，默认开启，DataStore 持久化；使用系统轻触反馈，尊重系统振动设置。
- 1.0.5 / 6；CI、真机图标和振感未验证。

# 最新交接 1.0.4

2026-12-10 | Claude（经所有者授权直接合并 main） | claude/app-icon-switcher-1.0.4 -> main
- 基于 `main` `7727a93`，所有者已配置完成 5 项固定签名仓库 Secrets，并明确授权本次直接合并 `main` 触发正式发布构建。
- 修改内容：
  - 将所有者提供的两套品牌图标生成为完整 Adaptive Icon（`#101917` 深色默认 / `#F6F4EF` 浅色背景、66dp 安全区前景、`monochrome` 单色层、`mdpi`–`xxxhdpi` 回退与 `drawable-nodpi` 预览图）。
  - `AndroidManifest.xml` 拆分为 `.LauncherDark`（默认启用）与 `.LauncherLight` 两个 `activity-alias`，新增 `AppIcon.kt`（DataStore 持久化 + `onStop()` 延迟切换，先启用新别名再禁用旧别名）。
  - `NativeSettings.kt` 移除「常规」入口及子页，在「外观」下方新增独立「应用图标」入口与并排卡片子页，支持底部搜索；「关于」页顶部联动显示当前图标。
  - 版本递增至 `1.0.4` / `versionCode = 5`，新增 `AppIconTest`。
- 实际测试结果：本地无 Android SDK，编译/Lint/单测/固定签名验证均以本次推送 `main` 后的 GitHub Actions 为准；iQOO 13 / OriginOS 真机图标渲染、切换延迟与首次固定签名迁移**未测试**。
- 已知提醒：从历史随机 Debug 签名包迁移至本固定签名版需先应用内导出备份并一次性卸载旧版；更换 `activity-alias` 可能使部分桌面已有快捷方式图标延迟刷新或需重放。

# 最新交接 1.0.3

2026-12-09 | ChatGPT | chatgpt/settings-motion-1.0.3
- 基于 main 4e3080d25c9d60139d61c20cc983a0c0caf950f3，1.0.2 临时 Debug 构建 48259713314 已成功，正式签名仍未确认。
- 用户新要求：侧栏无选中状态，底栏真实模糊更平滑，搜索关闭动画、全部设置子页进出转场；补充要求从右侧渐入。
- 已实现共享动画进度的搜索宽度/关闭按钮、设置栈与双向滑动渐显、渐变范围与模糊遮罩调整。新版本 1.0.3 / 4。关闭搜索的专用录屏本轮未附，实际动效参数暂定。
- 用户补充：以点击 X 的关闭动画为唯一基准，系统输入法收起时检测 IME 高度开始降低，并调用相同 closeSearch 与 260ms 动画；不再按 IME 高度直接缩放按钮。仍需设备确认起始时机和观感。
- CI 及真机测试以实际结果为准，固定签名正式规则不变；临时 Debug 预览不合并到主分支。

# 最新交接 1.0.2

2026-12-09 | ChatGPT | chatgpt/menu-gesture-settings-1.0.2
- PR #4 的 1.0.1 代码及固定签名规范已合并；PR CI 48256042843 成功，但尚无固定签名发布证明。
- 本次版本 1.0.2 / 3：手势方向锁、空白点按关闭、圆角命中区域、系统返回优先级、实色顶栏按钮、设置原地淡入淡出。截图比例及约 240ms 动画为依据录屏推定，需真机比对。
- 添加 DrawerGestureTest。新 PR CI 结果以 Actions 为准。发布必须使用已固定 Secrets，不以 Debug APK 替代。
- Claude 同步本分支及 PR；合并后以 main 为准。

# 最新交接：版本与固定签名

2026-12-09 | ChatGPT | chatgpt/stable-signing-versioning
- 用户要求默认补丁 +1（1.0.9 后是 1.0.10）及稳定覆盖安装；新版本 1.0.1 / 2，关于页使用实际版本号。
- PR #3 已合并，CI 48254911533 通过；本次新增版本检查、可信 main 固定签名发布与证书指纹门禁，PR 不再交付临时签名 APK。所有者需配置 Secrets，不能凭 APK 恢复旧私钥；真机升级未测试。
- 读取 docs/SIGNING.md；新 PR CI 与 main 发布状态以 Actions 为准。

# 开发交接

2026-12-09 | ChatGPT | 分支 chatgpt/refine-drawer-and-search
- 基于已合并 PR #2 / 91dcfd9f6fa48d6a22d33e55a16401bf70b78713；其 CI 48252565696 的单测、Lint、Debug APK 校验均成功。
- 用户录屏与截图反馈：底栏恢复实色主体、上沿独立渐变；侧栏部分开启时阻断主页触摸；菜单按钮固定位置随进度淡入、轻微缩放与由模糊到清晰；移除随菜单横移的背景边界；设置搜索失焦、键盘退出或返回时关闭 X。
- 采用全屏自定义水平拖拽与独立菜单/按钮层，保留原生 Compose、原功能、版本与包名。动画参数依据录屏视觉推断，尚未真机比对。
- 本提交的 CI 以对应 PR / Actions 为准；iQOO 13 实测仍待进行。稳定签名仍待配置。

## 上一次交接
# 开发交接

2026-12-09 | ChatGPT | 分支 chatgpt/fix-ci-and-handoff
- 基于 2c5f0a4d297eb568f63a836ea6d86882cd26f8fb；历史构建 https://github.com/ChenDNDN/campus-assistant/actions/runs/48246103170。
- 修正 Scaffold padding，保留自定义 Edge-to-Edge 安全间距；恢复阻断式 Lint、使用 Gradle Wrapper 并加入 PR 构建。
- 统一 AGENTS.md / CLAUDE.md；更新历史构建真实记录。新提交的测试结果需查看 PR 和 Actions；未做真机测试。
- 后续：确认 CI 全绿；确认稳定签名与上传 APK 的签名/哈希；等待所有者选定新图标；继续恢复真实校园功能。不要擅自更改包名、版本号或当前备份协议。
- 本次不修改应用图标、不迁移新功能、不改变版本号。若 CI 阻塞，记录日志并修复后再合并。

- 修复上一轮 Lint 48357668010 发现的 API 27 主题属性与 minSdk 26 冲突；应用运行时系统栏仍由 WindowCompat 控制。业务入口保留来源返回路径，侧栏主入口与底栏才切换独立标签栈。待新 CI 验证。

- 1.0.12 同版本认证实验：参考 byrdocs/bupt-auth MIT 源码，原生 Kotlin/OkHttp 学校登录、手动验证码、一次性票据 CAS 校验、教学云 token 换取和 refresh_token 刷新、Keystore 加密保存、清除本机会话。默认 CAS 身份校验模式不需要自建回调；教学云 token 路径需学校授权公开 native client（CAMPUS_UCLOUD_CLIENT_ID），不嵌入其他项目客户端密钥，不绕过双因素认证。本人真机端到端未测试。

1.0.13 / 14：针对用户反馈认证失败，修正 Android DOM 解析器兼容性（UTF-8 单次解码、预拒绝 DTD/实体、拒绝外部解析），区分 LOGIN、CAPTCHA、CAS、STORE、网络错误码，无敏感数据日志；自动加载认证页面、支持重新加载。1.0.12 CI 48494504334 成功，但失败阶段尚未取得，不能确认根因；学校实际账户端到端待验证。固定签名不变。

- 1.0.14 同版本修正：学校身份页与独立应用账户分离。账户仅预留 QQ 登录/独立账户，未接入时显示未登录；所有学校身份及选择归入学校统一身份认证。
- 未认证页只显示学校选择、学工号和密码的胶囊浮动标签输入框及认证按钮，按下认证才准备学校表单并提交普通账号密码登录。移除验证码输入和获取流程；若学校实际要求额外验证则停止并显示错误，不规避校方限制。不保存密码。
- 已认证页显示真实身份卡、更换学校、退出认证。更换学校先提示其他学校需要退出认证；实际选择不同已支持学校须确认后清理旧身份，取消及重新选择北邮均保留认证。当前仅北邮。退出只清本机学校凭据，独立账户不受影响。
- 版本仍 1.0.14 / 15，固定签名不变。上一轮 CI 48502804541 成功，新 CI 和真实认证、UI 测试待验证。

- 1.0.15 同版本修正：仅当普通设置子页面的键盘单独出现、且没有应用底部控件时关闭底部空间模糊；键盘收起恢复。设置搜索栏（包括键盘弹出期间）的模糊、渐变、阴影恢复，主页面底部导航和原留白恢复；顶部及侧栏模糊不变。新增四种状态组合单元测试，固定签名与版本号不变。

- 1.0.15 同版本调整：左滑菜单底部返回、设置按钮不再响应纵向拖动或惯性滚动，固定位置、透明度和可点击状态；仅保留侧栏打开/关闭的原地淡入淡出和按钮自身按压反馈。

- 1.0.15 同版本调整：设置底部空间模糊仅在带搜索栏的一级菜单启用，与键盘状态无关；所有设置子页面（含更深层页面）始终关闭底部模糊。顶部模糊、搜索栏渐变和阴影、其他业务页面及侧栏保持不变。更新底部模糊策略测试。
