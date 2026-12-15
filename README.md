# Campora（校园助手）

面向高校学生的原生 Android 校园服务应用，已建立多学校业务适配框架。北京邮电大学支持实验性移动教务查询；天津科技大学支持实验性身份认证及校区管理，其他校园服务待接入。

- Application ID：`cn.campora.app`
- Android Application ID / Gradle Namespace / Kotlin package：`cn.campora.app`
- 版本以 `app/build.gradle.kts` 为准
- 技术栈：Kotlin、Jetpack Compose、Material 3；仅本地法律文档采用受限 WebView，业务页面为原生 UI

## 当前状态
支持 QQ 独立账户、学校认证、课程表、教务查询、校园服务、扫码与本机备份导入与导出。在「设置 → 通知」可开启本地动态课程通知、考试、离线作业和班车提醒。提醒计划仅在本机保存需要的字段。完整在线查询结果当前仅在内存中保留，Room 持久化及独立刷新调度仍待实现。详见 [1.2 业务架构](docs/ARCHITECTURE_1_2.md) 与 [更新日志](CHANGELOG.md)。
详见 [docs/KNOWN_ISSUES.md](docs/KNOWN_ISSUES.md) 与 [docs/MIGRATION.md](docs/MIGRATION.md)。

## 构建
需要 JDK 21、Android SDK 37.1、Build Tools 36.0.0、NDK 27.1.12297006、CMake 3.22.1、Python 3（命令 `python3`）及 Git。

Glasmio 固定为 v0.1.6 Git 子模块，通过 Gradle composite build 构建。首次克隆或更新后执行 `git submodule update --init --recursive`。Gradle 自动从子模块的 HEAD 创建独立构建副本，并应用 `gradle/glasmio-clear-tabs.patch`。修改子模块工作区不会影响构建，需维护补丁或更新固定提交。详见 [Liquid Glass](docs/LIQUID_GLASS.md)。Windows 请确保 `python3` 在 PATH 中可用。官方打包任务扫描本项目与 Glasmio 源码，动态名称保留列表在 `gradle.properties`；勿手动删除分片。CI 校验 Debug/Release APK 并输出资源统计 `sfcompose-assets.txt`。

```
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

未配置签名时 release 产物为未签名 APK，不可安装。签名通过环境变量 `CAMPUS_KEYSTORE_PATH`、`CAMPUS_KEYSTORE_PASSWORD`、`CAMPUS_KEY_ALIAS`、`CAMPUS_KEY_PASSWORD` 提供；
CI 使用仓库六项 Secrets：`CAMPUS_KEYSTORE_BASE64`、`CAMPUS_KEYSTORE_PASSWORD`、`CAMPUS_KEY_ALIAS`（`campora`）、`CAMPUS_KEY_PASSWORD`、`CAMPUS_SIGNING_CERT_SHA256`、`CAMPUS_SIGNING_CERT_MD5`。

生成密钥示例（密钥文件切勿提交）：
```
keytool -genkeypair -v -keystore campora-release.jks -storetype JKS -alias campora -keyalg RSA -keysize 4096 -sigalg SHA256withRSA -validity 36500
base64 -w0 campora-release.jks   # 写入 Secret CAMPUS_KEYSTORE_BASE64
```

Debug APK 仅用于 CI。正式 APK 只从可信 main 固定签名发布，未配置签名或证书不一致时禁止上传。版本默认补丁 +1、versionCode +1。详细配置见 [docs/SIGNING.md](docs/SIGNING.md)。

共享开发规范见 [AGENTS.md](AGENTS.md)，Claude 入口见 [CLAUDE.md](CLAUDE.md)，实时状态见 [docs/PROJECT_STATE.md](docs/PROJECT_STATE.md)。
