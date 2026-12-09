# 项目状态

更新于 2026-12-09（以 `main` 提交 `2c5f0a4` 为准）。

- 基准版本：1.0.0 / VersionCode 1，`com.campus.assistant`
- 源码：由北邮小助手原生预览 0.3.7（VersionCode 178）迁移，单模块 `:app`
- CI：`Build APK` 工作流在提交 `2c5f0a4` 上成功（单元测试、`assembleDebug`、`apksigner`、`aapt` 校验通过）；运行编号 48246103170
- APK：debug 签名，可安装，但每次构建签名不同，无法跨构建覆盖升级；正式签名未配置
- Lint：`MainActivity.kt` 第 158 行仍有 1 个错误（`UnusedMaterial3ScaffoldPaddingParameter`），Lint 步骤当前不阻塞构建
- 真机测试（iQOO 13）：**未测试**
- 业务功能：仅离线展示与备份导入导出，无实时网络业务，详见 [KNOWN_ISSUES.md](KNOWN_ISSUES.md)
- 远程分支：`main`、`legacy/bupt-native-0.3.7`（历史 0.3.7 完整提交，只读存档）
