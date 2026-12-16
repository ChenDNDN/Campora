# Campora — 共享长期开发指令

项目所有者即产品负责人。开发者直接修改代码、构建、测试并交付 APK，不只给教程或方案。

## 仓库边界与协作同步协议
- 本仓库为 **Campora Android 客户端** 开源仓库（Apache-2.0）；服务端与官网由独立私有仓库维护，不得在本仓库重新提交后端源码、管理后台或运维部署脚本。
- 项目所有者拥有最终决定权。
- 每次任务先同步 `main`，阅读 `AGENTS.md`、`docs/PROJECT_STATE.md`、`docs/HANDOFF.md`、`docs/DECISIONS.md`、`CHANGELOG.md`、相关模块文档及未合并 PR / Issues / Actions。
- 分支命名统一使用通用语义前缀：`feat/*`、`fix/*`、`refactor/*`、`docs/*`、`chore/*`；提交信息与 PR 标题遵循 **Conventional Commits**（如 `feat(timetable): ...`、`fix(auth): ...`、`chore: ...`）。不得擅自修改 `main`、强推、回退其他开发者成果或修改版本号、包名、品牌决策。通过 PR 提交变更，经审查并通过 CI 后合并。
- GitHub 是共享状态的唯一来源；任务登记在 Issues，进展记录在 PR 与交接文档。修改同一模块前检查冲突；未完成、失败或阻塞也必须记录。交接必须包含分支、提交、PR、实际测试与构建链接、剩余问题。
- 所有者授权后续 PR 使用 GitHub Auto-merge：提交后启用自动合并，确保 CI 必须通过后才允许进入 `main`；不绕过保护规则，自动合并不可用时先检查 CI 再合并。
- 不得用 `continue-on-error` 掩盖必须通过的 Lint、单元测试或 APK 验证；未验证不得宣称成功。版本发布需要稳定签名、构建产物校验及明确真机测试状态。
- 代码优先于过时文档；发现矛盾先核验再修正文档。

## 固定参数
- 应用名 Campora（校园助手），工程名 Campora
- Android `applicationId`、Gradle `namespace`、全部 Kotlin 源码及测试根包统一为 `cn.campora.app`；源码目录必须位于 `cn/campora/app`。禁止重新引入旧命名空间或保留旧版备份兼容。
- 版本从 `1.0.0` / `versionCode 1` 开始，按下方版本规范递增
- APK 文件名 `Campora-<versionName>.apk`
- 使用所有者提供的 Campora 品牌图标：浅色背景 `#F6F4EF`、标志 `#0E4F43` / `#299D7C`；深色背景 `#101917`、标志 `#2EC492` / `#F4F1E8`。图标不得改用北邮蓝；既有 UI 主题语义色不因图标配色而自动重配。学校真实标识继续保留。
- `compileSdk 37.1` / `targetSdk 36` / `minSdk 31`；AGP `9.4.1` / Gradle `9.6` / Kotlin `2.4.21` / JDK `21`；主要测试设备 iQOO 13（Android 16、OriginOS）
- CI：GitHub Actions，Ubuntu 24.04、JDK 21、Gradle 9.6（使用仓库 Gradle Wrapper）、Android SDK 37.1

## 技术约束
- Kotlin + Jetpack Compose + Material 3 + Navigation Compose，MVVM / Repository / StateFlow / Coroutines；按实际需要使用 Retrofit、OkHttp、DataStore、Room、Coil
- 业务与主体界面禁止网页套壳（Electron、Ionic、Capacitor、Cordova 或将主体业务塞进 WebView）；内置法务文档已采用原生 Compose 阅读器（`LegalWebPage.kt`）；校内免密直达仅限明确受控的校内网页查看器，外部链接与网页认证流程使用系统浏览器 / Custom Tabs
- 禁止继续使用“基础 ZIP + Python 字符串补丁”开发模式，直接修改 Kotlin / Gradle / 资源
- 不引入不必要的依赖；不在主线程做网络或磁盘耗时操作
- 代码格式遵循根目录 `.editorconfig` 与 Android Lint 约束；Android 源码在 `:app` 内按领域子包组织（`MainActivity` 及 `AndroidManifest.xml` 声明的入口组件留在 `cn.campora.app` 以保障覆盖安装兼容）

## 设计（Campus Design System）
- 以 ChatGPT 官方 Android 客户端及原生液态玻璃交互为视觉参考（不复制品牌标识），具体以所有者提供的截图/录屏为准
- 双设计主题：经典（Classic）与 Liquid Glass（基于 `third_party/glasmio` v0.1.6 子模块）；浅色采用 `#F2F2F7` 画布 + 无边框纯白卡，深色采用 OLED 纯黑 `#000000` 画布 + `#1C1C1E`（6% 白高光细边）层级
- 四个独立返回栈主标签（主页、日常、功能、我的）；顶部左右 `48dp` 固定槽位配合 `CampusMorph` 连续矢量形变；左上角按钮打开 80% 宽侧推面板（平移主页面并带半透明遮罩，不支持内容页横向滑出）；右上角 `+` 快捷卡片提供扫一扫与设置入口
- 独立全屏设置页（隐藏主导航，包含顶部溢出菜单与随 IME 联动的底部搜索框）；学校管理与认证入口位于「我的」标签页
- 页面转场由全局唯一 `CampusMotionController`（Campus Motion 2.1）驱动，支持镜像进退与不透明预测返回；Edge-to-Edge 全屏绘制且系统栏图标随主题同步
- 物理弹簧动画支持中断与连续操作；未经实测不得宣称稳定 120FPS

## 多高校架构
- 通用模块与学校专属模块通过 `CampusSchools`、`SchoolProviders` 与 `CampusBusinessPolicy` 解耦；学校专属代码按英文缩写归档于 `cn.campora.app.school.<code >`（如 `school/bupt/`、`school/tust/`）
- 当前支持「未选择」、北京邮电大学（BUPT：实验性原生认证、实验性移动教务会话查询、实验性教学云课程与作业同步、离线地图/班车/参考通知与官方外链）及天津科技大学（TUST：实验性原生 CAS + 二次认证与滨海/河西校区选择，教务及校园服务尚未接入）；不得虚构其他高校或未实现的业务接口
- 不得无差别删除 BUPT / 北邮、TUST / 天科大等学校真实标识：真实接口域名、校园地图、校区资料、认证协议及官方业务来源字段必须保留；但不保留旧应用身份或旧备份兼容

## 诚信与安全
- 明确区分：已实现 / 部分实现 / 离线展示 / 未迁移 / 未验证；不得虚构接口、数据或无作用的按钮
- 编译成功 ≠ 真机测试成功；无法执行的测试如实标注「未测试」，禁止伪造结果
- 禁止提交 Keystore、密码、Token、Cookie、APK 或真实用户数据；密钥只放 GitHub Actions Secrets
- 禁止绕过认证、权限或访问控制
- 备份仅接受 `cn.campora.app` 导出的当前 Campora 文件（`schemaVersion = 1`）；其他应用标识一律拒绝，不做旧版迁移兼容

## 版本与覆盖安装（所有者强制要求）
- 每一批交付给用户的实际修改默认递增补丁版本，`1.0.0` → `1.0.1` → … → `1.0.9` → `1.0.10`；补丁号是整数，不按小数或十进制进位。只有所有者明确要求才切换主/次版本。
- 每个新交付版本的 `versionCode` 在上一个已合并版本基础上 `+1`，不得重复使用或回退；同一版本修复 CI 的重试不重复递增。维护文档/CI 而不触碰 `app/` 时保持版本不变。
- 版本以 `app/build.gradle.kts` 为唯一来源，关于页读取 `BuildConfig.VERSION_NAME`；APK 文件名 `Campora-<versionName>.apk`。
- 所有正式 APK 使用所有者的固定 Campora JKS（Alias 小写 `campora`），正式 Release APK 固定 V2 + V3（V1/V4 关闭），CI 必须验证六项签名 Secrets（`CAMPUS_KEYSTORE_BASE64`、`CAMPUS_KEYSTORE_PASSWORD`、`CAMPUS_KEY_ALIAS`、`CAMPUS_KEY_PASSWORD`、`CAMPUS_SIGNING_CERT_SHA256`、`CAMPUS_SIGNING_CERT_MD5`）、scheme 状态及证书 SHA-256、QQ MD5。
- 私钥、密码只存所有者安全保管处和 GitHub Actions Secrets；不得提交、输出、分享。PR 只执行 Debug 编译/测试，不交付临时签名 APK；`main` 的发布构建签名校验不通过或 Secrets 未配置时必须失败，不上传 APK。
- 检查升级兼容性及数据迁移，不擅自清除数据；真机覆盖安装未验证时必须说明。

## 文档与资源
- 维护 `README.md`、`CHANGELOG.md` 及 [docs/README.md](docs/README.md) 中列出的现行核心文档，并与真实代码保持一致；已完成的历史提案/一次性迁移文档归档至 `docs/archive/`
- `app/src/main/res/` 严格遵循 [docs/RESOURCES.md](docs/RESOURCES.md) 的职责域目录结构与命名前缀，禁止在 `res/` 根下直接新建扁平 `drawable/` / `values/` / `xml/`
- `CHANGELOG.md` 记录新增/修复/界面/性能/已知问题/实际测试结果/Commit/Actions 构建结果，未验证内容标注「未验证」
