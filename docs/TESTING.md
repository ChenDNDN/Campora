# 测试

## 自动化
- 单元测试：`./gradlew :app:testDebugUnitTest`（`AcademicLogicTest`）
- Lint：`./gradlew :app:lintDebug`
- CI 还会验证 APK 包名、版本号、签名（若已配置）、完整性并生成 SHA-256

## 实际结果
| 项目 | 结果 |
|---|---|
| 单元测试 / Debug APK 构建与校验 | 通过（历史 Actions 48246103170） |
| Lint | 失败（Scaffold padding 未使用，历史工作流非阻断；修复待本次 CI 验证） |
| 真机（iQOO 13）功能、视觉、动画、IME | 未测试 |
| 安装、覆盖升级、数据迁移 | 未测试 |
 
历史记录：https://github.com/ChenDNDN/campus-assistant/actions/runs/48246103170。新提交的测试结论以对应 Actions 为准。Debug APK 可安装性不代表签名一致或覆盖升级成功。
