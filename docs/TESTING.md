# 测试

## 自动化
- 单元测试：`./gradlew :app:testDebugUnitTest`（`AcademicLogicTest`）
- Lint：`./gradlew :app:lintDebug`
- CI 还会验证 APK 包名、版本号、签名（若已配置）、完整性并生成 SHA-256

## 实际结果
| 项目 | 结果 |
|---|---|
| 单元测试 / Lint / 构建 | 未验证（待 CI 首次运行） |
| 真机（iQOO 13）功能、视觉、动画、IME | 未测试 |
| 安装、覆盖升级、数据迁移 | 未测试 |
