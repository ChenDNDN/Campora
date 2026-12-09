# Campus Assistant — 长期开发指令

> 协同流程（分支、PR、同步、交接）以 [AGENTS.md](AGENTS.md) 为准：ChatGPT 主导，Claude 辅助；Claude 使用 `claude/*` 分支并提交 PR，不得直接改 main、不得强制推送。

项目所有者即产品负责人。开发者直接修改代码、构建、测试并交付 APK，不只给教程或方案。

## 固定参数
- 应用名 Campus Assistant（校园助手），工程名 CampusAssistant
- Application ID / Namespace / 根包名：`com.campus.assistant`（永久固定，未经所有者明确要求不得修改）
- 版本从 1.0.0 / VersionCode 1 开始，VersionCode 只增不减
- APK 文件名 `Campus-Assistant-<versionName>.apk`
- 品牌色 `#003399`（避免大面积使用）
- compileSdk 36 / targetSdk 36 / minSdk 26；主要测试设备 iQOO 13（Android 16、OriginOS）
- CI：GitHub Actions，Ubuntu 24.04、JDK 17、Gradle 8.13（使用仓库 Gradle Wrapper）、Android SDK 36

## 技术约束
- Kotlin + Jetpack Compose + Material 3 + Navigation Compose，MVVM / Repository / StateFlow / Coroutines；按实际需要使用 Retrofit、OkHttp、DataStore、Room、Coil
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

## 文档与版本
- 维护 README.md、CHANGELOG.md、docs/ARCHITECTURE.md、DESIGN_SYSTEM.md、API.md、MIGRATION.md、TESTING.md、KNOWN_ISSUES.md，并与真实代码一致
- CHANGELOG 记录新增/修复/界面/性能/已知问题/实际测试结果/Commit/Actions 构建结果，未验证内容标注“未验证”
