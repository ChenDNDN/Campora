# Campus Assistant Flutter Preview

独立的 Flutter Android 预览工程，与仓库根目录的 Kotlin 原生版本并存。

- App 名称：Campus Assistant
- Android applicationId / namespace：\`com.campus.assistant.flutter\`
- Flutter/Dart：Flutter stable channel
- 版本：0.1.0（versionCode 1）
- UI：纯 Flutter 原生 Widget，无 WebView、HTML 或网页套壳
- 主题：中性灰阶浅色/深色，不使用北邮蓝

## 本地运行

需要 Flutter stable、Android SDK、JDK 17。

\`\`\`powershell
cd flutter
flutter doctor
flutter pub get
flutter analyze
flutter test
flutter run
\`\`\`

构建 Debug APK：

\`\`\`powershell
flutter build apk --debug
\`\`\`

APK 路径：\`build\\app\\outputs\\flutter-apk\\app-debug.apk\`

## 当前预览范围

- ChatGPT 风格的对话首页、输入框和快捷入口
- 左侧功能菜单、功能页切换
- 设置页、浅色/深色/跟随系统主题
- 常用校区选择
- 本地演示消息与预览状态提示

## 暂未实现

学校统一身份认证、实时课表/成绩/考试/作业、空闲教室接口、地图数据迁移、班车实时信息、QQ 登录、云同步和通知提醒。预览页不会伪造实时数据。
