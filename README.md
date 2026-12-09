# Campus Assistant（校园助手）

面向高校学生的校园学习与生活助手，当前首个支持的学校为北京邮电大学。

仓库并存两套可独立安装的 Android 工程：

| 工程 | 目录 | Android 包名 | 技术栈 | 定位 |
|---|---|---|---|---|
| Kotlin 原生版 | `app/` | `com.campus.assistant` | Kotlin、Jetpack Compose、Material 3 | 原生主工程 |
| Flutter 预览版 | `flutter/` | `com.campus.assistant.flutter` | Flutter、Dart | 独立 UI 与交互预览 |

两套工程使用不同包名，不会相互覆盖安装。Flutter 预览版不修改原生工程的包名、版本和签名配置。

## Kotlin 原生版

当前版本：1.0.3（VersionCode 4，待固定签名发布）。

详见 [docs/KNOWN_ISSUES.md](docs/KNOWN_ISSUES.md) 与 [docs/MIGRATION.md](docs/MIGRATION.md)。

需要 JDK 17 与 Android SDK 36：

```powershell
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleRelease
```

正式 APK 的固定签名规则见 [docs/SIGNING.md](docs/SIGNING.md)。

## Flutter 预览版

当前版本：0.1.0（VersionCode 1）。使用 Flutter 原生 Widget 绘制，不使用 WebView。

```powershell
cd flutter
flutter pub get
flutter analyze
flutter test
flutter run
flutter build apk --debug
```

Debug APK 路径：`flutter/build/app/outputs/flutter-apk/app-debug.apk`。

预览版包含 ChatGPT 风格对话首页、侧栏导航、校园功能页面、主题切换和校区设置。学校认证、实时课表/成绩/考试/作业、教室查询、地图、班车、QQ 登录与云同步尚未接入。详细说明见 [docs/FLUTTER_PREVIEW.md](docs/FLUTTER_PREVIEW.md)。

## 开发协作

共享开发规范见 [AGENTS.md](AGENTS.md)，Claude 入口见 [CLAUDE.md](CLAUDE.md)，实时状态见 [docs/PROJECT_STATE.md](docs/PROJECT_STATE.md)。
