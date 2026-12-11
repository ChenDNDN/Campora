# Campus Assistant（校园助手）

面向高校学生的原生 Android 校园服务应用，当前首个支持的学校为北京邮电大学。

- Application ID：`com.campus.assistant`
- 版本：1.0.15（VersionCode 16，待 CI 验证）
- 技术栈：Kotlin、Jetpack Compose、Material 3，无 WebView

## 当前状态（1.0.15）
本版本由历史项目“北邮小助手（原生预览 0.3.7）”迁移而来，是工程标准化版本，**不是**功能完整版本。
详见 [docs/KNOWN_ISSUES.md](docs/KNOWN_ISSUES.md) 与 [docs/MIGRATION.md](docs/MIGRATION.md)。

## 构建
需要 JDK 21、Android SDK 37.1、Build Tools 36.0.0、NDK 27.1.12297006、CMake 3.22.1、Python 3（命令 `python3`）及 Git。

Glasmio 固定为 v0.1.6 Git 子模块，通过 Gradle composite build 构建。首次克隆或更新后执行 `git submodule update --init --recursive`。Windows 请确保 `python3` 在 PATH 中可用。官方打包任务扫描本项目与 Glasmio 源码，动态名称保留列表在 `gradle.properties`；勿手动删除分片。CI 校验 Debug/Release APK 并输出资源统计 `sfcompose-assets.txt`。

```
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

未配置签名时 release 产物为未签名 APK，不可安装。签名通过环境变量 `CAMPUS_KEYSTORE_PATH`、`CAMPUS_KEYSTORE_PASSWORD`、`CAMPUS_KEY_ALIAS`、`CAMPUS_KEY_PASSWORD` 提供；
CI 使用仓库 Secrets `CAMPUS_KEYSTORE_BASE64`、`CAMPUS_KEYSTORE_PASSWORD`、`CAMPUS_KEY_ALIAS`、`CAMPUS_KEY_PASSWORD`。

生成密钥示例（密钥文件切勿提交）：
```
keytool -genkeypair -v -keystore campus-release.jks -alias campus -keyalg RSA -keysize 4096 -validity 36500
base64 -w0 campus-release.jks   # 写入 Secret CAMPUS_KEYSTORE_BASE64
```

Debug APK 仅用于 CI。正式 APK 只从可信 main 固定签名发布，未配置签名或证书不一致时禁止上传。版本默认补丁 +1、versionCode +1。详细配置见 [docs/SIGNING.md](docs/SIGNING.md)。

共享开发规范见 [AGENTS.md](AGENTS.md)，Claude 入口见 [CLAUDE.md](CLAUDE.md)，实时状态见 [docs/PROJECT_STATE.md](docs/PROJECT_STATE.md)。
