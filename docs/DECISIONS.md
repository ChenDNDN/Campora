# 技术决策记录

| 日期 | 决策 | 决定人 |
|---|---|---|
| 2026-12-09 | 应用名 Campus Assistant；包名/Namespace `com.campus.assistant`，永久固定 | 所有者 |
| 2026-12-09 | 版本从 1.0.0 / VersionCode 1 开始，不延续 0.3.x | 所有者 |
| 2026-12-09 | 原生 Kotlin + Compose + Material 3；禁止网页套壳 | 所有者 |
| 2026-12-09 | CI 为 GitHub Actions（Ubuntu 24.04、JDK 17、Gradle 8.13、SDK 36、AGP 8.10.1、Kotlin 2.1.21） | 所有者 |
| 2026-12-09 | 旧备份导入兼容 `cn.bupt.assistant` / `com.bupt.assistant` / `cn.bupt.assistant.nativepreview` | 所有者（迁移要求） |
| 2026-12-09 | 协同模式：ChatGPT 主导、Claude 辅助；Claude 走 `claude/*` 分支 + PR | 所有者 |
| 2026-12-09 | 新品牌图标不使用北邮蓝作为设计基础 | 所有者 |
