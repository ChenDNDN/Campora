# 项目状态

基准：1.0.0 / VersionCode 1，包名 com.campus.assistant。主开发者 ChatGPT，辅助开发者 Claude。
历史验证基准：`2c5f0a4d297eb568f63a836ea6d86882cd26f8fb`，[Actions 48246103170](https://github.com/ChenDNDN/campus-assistant/actions/runs/48246103170)。
- 单元测试通过；Debug APK 构建、签名、包名和版本、ZIP 完整性验证通过；[Artifact](https://github.com/ChenDNDN/campus-assistant/actions/runs/48246103170/artifacts/16256004717)。
- 实际 Lint 失败：MainActivity.kt 的 Scaffold content padding 未使用。历史 workflow 设置非阻断，故总体绿色不等于全部检查通过。
- 本次拟修复 Scaffold padding，改用 Wrapper、PR CI、阻断 Lint。以本 PR 对应 Actions 的实际结果为准，不能提前认定修复已验证。
- 真机、覆盖升级、上传 APK 与 CI 产物一致性仍待验证。Debug 临时签名不保证跨 runner 安装升级；稳定发布签名需所有者安全配置。
- 功能状态见 KNOWN_ISSUES.md；新品牌图标禁止北邮蓝作为设计基础，尚未选择最终方案。

## 界面修复任务
PR #2 已通过 CI 并合并。新分支 chatgpt/refine-drawer-and-search 处理 5 项用户界面反馈，当前测试以新 PR 对应 Actions 为准，真机验证待进行。

## 版本与签名
PR #3 已通过 CI 48254911533 并合并（0929d7b24443916e2424c1a67b2762aac90672d4）。待发布 1.0.1 / 2；固定签名发布流程及版本门禁已提交，Secrets 配置、发布构建及真机升级待验证。详见 SIGNING.md。

## 1.0.2
PR #4 已合并（21f7ccbb8b0e8e42dd497d8649d6f6d884fe6b74），其 PR CI 48256042843 成功；固定签名尚未证实配置完成。本次 1.0.2 / 3 侧栏与设置交互修复待 PR CI 与真机验证。见 HANDOFF.md。

## 1.0.3
1.0.2 已合并，临时 Debug 预览构建成功；新版本 1.0.3/4 修改菜单样式与设置动画，CI/真机验证待完成。固定签名状态待确认。


## Flutter 预览版 0.1.0（独立应用）
- 新增独立工程目录 `flutter/`，不覆盖 Kotlin 原生工程。
- Android applicationId / namespace：`com.campus.assistant.flutter`；版本 0.1.0 / VersionCode 1。
- 使用 Flutter + Dart 原生 Widget，ChatGPT 风格对话首页、侧栏、校园功能预览页、设置和主题切换。
- 配色使用中性灰阶，不使用北邮蓝 `#003399`。
- 真实学校认证、教务数据、地图迁移、班车实时信息和云同步尚未接入。
- GitHub Actions 工作流：`.github/workflows/flutter-preview.yml`；Flutter analyze、widget tests、Debug APK 构建结果待本次 PR Actions 验证。
- 本次真机安装与 iQOO 13 视觉验收尚未进行。
