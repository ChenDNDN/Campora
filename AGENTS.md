# Campus Assistant — 共享长期开发指令

项目所有者即产品负责人。开发者直接修改代码、构建、测试并交付 APK，不只给教程或方案。

## 主辅开发与同步协议
- 项目所有者拥有最终决定权。ChatGPT 主导架构、任务规划、核心开发、最终审查、版本与发布；Claude 是辅助开发者，按明确任务执行、测试、审查及提出建议。
- 每次任务先同步 main，阅读 AGENTS.md、docs/PROJECT_STATE.md、docs/HANDOFF.md、docs/DECISIONS.md、CHANGELOG.md、相关模块文档及未合并 PR / Issues / Actions。
- ChatGPT 使用 chatgpt/*；Claude 使用 claude/*。不得擅自修改 main、强推、回退其他开发者成果或修改版本号、包名、品牌决策。Claude 提交 PR，由主开发者或所有者审查并在 CI 通过后合并。
- GitHub 是共享状态的唯一来源；任务登记在 Issues，进展记录在 PR 与交接文档。修改同一模块前检查冲突；未完成、失败或阻塞也必须记录。交接必须包含分支、提交、PR、实际测试与构建链接、剩余问题。
- 不得用 continue-on-error 掩盖必须通过的 Lint、单元测试或 APK 验证；未验证不得宣称成功。版本发布需要稳定签名、构建产物校验及明确真机测试状态。
- 代码优先于过时文档；发现矛盾先核验再修正文档。

## 固定参数
- 应用名 Campus Assistant（校园助手），工程名 CampusAssistant
- Kotlin 原生工程（`app/`）的 Application ID / Namespace / 根包名固定为 `com.campus.assistant`。
- 独立 Flutter 预览工程（`flutter/`）使用 `com.campus.assistant.flutter`；这是所有者明确批准的独立预览包名，不得写回或覆盖 Kotlin 原生工程。
- 版本从 1.0.0 / VersionCode 1 开始，按下方版本规范递增
- APK 文件名 `Campus-Assistant-<versionName>.apk`
- 新应用图标不得采用北邮蓝 `#003399` 作为设计基础；独立品牌图标及新全局配色由所有者确认。暂保留已有 UI 主题与学校专属真实标识，勿将现有颜色误作新品牌决策。
- compileSdk 36 / targetSdk 36 / minSdk 26；主要测试设备 iQOO 13（Android 16、OriginOS）
- 原生 CI：GitHub Actions，Ubuntu 24.04、JDK 17、Gradle 8.13（使用仓库 Gradle Wrapper）、Android SDK 36。
- Flutter 预览 CI：GitHub Actions + Flutter stable，独立执行 analyze、widget tests 与 Debug APK 构建。

## 技术约束
- Kotlin 原生工程（`app/`）：Jetpack Compose + Material 3 + Navigation Compose，MVVM / Repository / StateFlow / Coroutines；按实际需要使用 Retrofit、OkHttp、DataStore、Room、Coil。
- Flutter 预览工程（`flutter/`）：Flutter + Dart，使用 Flutter Widget 绘制界面；Android applicationId / namespace 为 `com.campus.assistant.flutter`，不得使用 WebView 或网页套壳。
- 禁止 WebView、HTML/CSS/JS 渲染、Electron、Ionic、Capacitor、Cordova 等网页套壳；外部链接与认证流程使用系统浏览器 / Custom Tabs
- 禁止继续使用“基础 ZIP + Python 字符串补丁”开发模式，直接修改 Kotlin / Gradle / 资源
- 不引入不必要的依赖；不在主线程做网络或磁盘耗时操作

## 设计（Campus Design System）
- 以 ChatGPT 官方 Android 客户端为视觉与交互参考（不复制品牌标识），具体以所有者提供的截图/录屏为准
- 悬浮顶栏与底栏、真实原生渐变模糊（RenderEffect 高斯模糊 + RuntimeShader 渐变合成，不得仅降低透明度冒充）
- 全屏侧滑菜单：模糊随进度从右向左加深，菜单仅文字附近可点击
- 独立全屏设置页（隐藏主导航，返回恢复进入前页面与侧滑菜单状态）；设置搜索框随 IME 上移、缩短并出现圆形关闭按钮
- Edge-to-Edge：内容可绘制到系统栏后方，仅对交互控件保留安全间距；系统栏图标随主题切换
- 物理弹簧动画，支持中断与连续操作；未经实测不得宣称稳定 120FPS

## 多高校架构
- 通用模块与学校专属模块解耦，通过 `UniversityProvider` 类适配器接入学校
- 当前仅北京邮电大学（BUPT）真实可用，不得虚构其他学校
- 不得无差别删除 BUPT / 北邮标识：真实接口域名、校园地图、校区资料、认证协议、旧备份格式标识必须保留

## 诚信与安全
- 明确区分：已实现 / 部分实现 / 离线展示 / 未迁移 / 未验证；不得虚构接口、数据或无作用的按钮
- 编译成功 ≠ 真机测试成功；无法执行的测试如实标注“未测试”，禁止伪造结果
- 禁止提交 Keystore、密码、Token、Cookie、真实用户数据；密钥只放 GitHub Actions Secrets
- 禁止绕过认证、权限或访问控制
- 旧版备份（schemaVersion 1）导入兼容必须保留

## 版本与覆盖安装（所有者强制要求）
- 每一批交付给用户的实际修改默认递增补丁版本，1.0.0 → 1.0.1 → … → 1.0.9 → 1.0.10；补丁号是整数，不按小数或十进制进位。只有所有者明确要求才切换主/次版本。
- 每个新交付版本的 versionCode 在上一个已合并版本基础上 +1，不得重复使用或回退；同一版本修复 CI 的重试不重复递增。维护文档/CI 而不交付新 APK 时可保持版本。
- 版本以 app/build.gradle.kts 为唯一来源，关于页读取 BuildConfig.VERSION_NAME；APK 文件名 Campus-Assistant-<versionName>.apk。
- Kotlin 原生正式 APK 的 applicationId 固定为 `com.campus.assistant`，正式交付使用同一份持久签名密钥，签名证书 SHA-256 必须与已固定基准一致。
- Flutter 预览 APK 独立使用 `com.campus.assistant.flutter`，当前仅构建 Debug 预览产物；不与原生版共享 applicationId、签名基准或覆盖升级承诺。
- 私钥、密码只存所有者安全保管处和 GitHub Actions Secrets；不得提交、输出、分享。PR 只执行 Debug 编译/测试，不交付临时签名 APK；main 的发布构建签名校验不通过或 Secrets 未配置时必须失败，不上传 APK。
- 检查升级兼容性及数据迁移，不擅自清除数据；真机覆盖安装未验证时必须说明。现有随机 Debug 签名版本若无法取得其原私钥，迁移至固定签名时需要先备份并一次性卸载旧版。

## 文档与版本
- 维护 README.md、CHANGELOG.md、docs/ARCHITECTURE.md、DESIGN_SYSTEM.md、API.md、MIGRATION.md、TESTING.md、KNOWN_ISSUES.md，并与真实代码一致
- CHANGELOG 记录新增/修复/界面/性能/已知问题/实际测试结果/Commit/Actions 构建结果，未验证内容标注“未验证”
