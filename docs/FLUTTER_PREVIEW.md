# Flutter 预览版

## 工程边界

Flutter 预览版位于 \`flutter/\`，通过独立 applicationId 安装，与根目录 \`app/\` 中的 Kotlin 原生版并存。

| 项目 | Kotlin 原生版 | Flutter 预览版 |
|---|---|---|
| 工程目录 | \`app/\` | \`flutter/\` |
| Android applicationId | \`com.campus.assistant\` | \`com.campus.assistant.flutter\` |
| 技术栈 | Kotlin + Jetpack Compose | Flutter + Dart |
| 当前定位 | 原生版本 | 独立 UI / 交互预览 |
| 数据接入 | 以现有状态文档为准 | 尚未接入真实学校数据 |

不得把 Flutter applicationId 写回原生工程，也不得用 Flutter 预览版覆盖原生版本的包名、版本或发布签名。

## 设计基线

- 以 ChatGPT Android 客户端的布局和交互作为参考，不复制 ChatGPT 标识。
- 使用 Flutter Widget 绘制界面，不采用 WebView、HTML/CSS/JS 或网页套壳。
- 浅色采用白色与暖灰色，深色采用炭灰与近黑色。
- 不使用北邮蓝 \`#003399\` 作为主题色或品牌基础。
- 预览功能必须清楚标注未连接实时数据，不得展示虚构课程、成绩、考试或空闲教室结果。

## 构建与验证

GitHub Actions 工作流：\`.github/workflows/flutter-preview.yml\`。

工作流执行 \`flutter pub get\`、\`flutter analyze\`、\`flutter test\` 和 Android Debug APK 构建。CI Artifact 仅用于预览安装，不代表正式发布签名，也不代表已完成真机验证。
