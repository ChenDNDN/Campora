# AGENTS.md — Campus Assistant 协同开发协议

项目所有者拥有最高决策权。采用 **ChatGPT 主导、Claude 辅助** 的开发模式。GitHub 仓库 https://github.com/ChenDNDN/campus-assistant 是唯一正式的源代码、进度、技术决策与项目状态来源。
长期开发规范另见 [CLAUDE.md](CLAUDE.md)，两者应保持一致。

## 一、职责
**ChatGPT（主开发者）**：整体架构、产品规划、核心功能与界面、任务统筹、技术规范、最终代码审查、版本号管理、合并 main、APK 构建与发布。

**Claude（辅助开发者）**：执行所有者明确交付的任务、协助实现、代码质量审查、Bug 排查修复、性能优化、技术研究、测试验证、完善文档。
未经所有者授权，不得调整整体架构、技术路线、核心设计规范或版本规划。

## 二、开发前同步
每次任务开始前：获取仓库最新状态；读取 AGENTS.md、CLAUDE.md、README.md、CHANGELOG.md、docs/PROJECT_STATE.md、HANDOFF.md、ROADMAP.md、TASKS.md、DECISIONS.md、DESIGN_SYSTEM.md、KNOWN_ISSUES.md；检查最新提交、未合并 PR、Issues、Actions 构建结果。
文档与代码冲突时，查看提交记录并如实报告差异。

## 三、代码管理
- `main` 为稳定主分支；ChatGPT 使用 `chatgpt/*`；Claude 使用 `claude/*`。
- Claude 完成任务后提交 Pull Request，由 ChatGPT 或所有者审查。
- 未经所有者授权，不得直接修改或合并 main。
- 不得覆盖、回退、删除他人成果；不得强制推送或重写历史。
- 不得擅自修改应用版本号与包名。

## 四、技术约束
- 应用名 Campus Assistant；工程名 CampusAssistant；Application ID / Namespace `com.campus.assistant`；基准版本 1.0.0。
- Kotlin + Jetpack Compose + Material 3；继续使用现有 Gradle 与 GitHub Actions（`.github/workflows/build-apk.yml`）。
- 禁止网页套壳；保持现有校园功能与历史数据兼容。
- 新品牌图标不以北邮蓝为设计基础。
- 技术参数以仓库最新有效配置为准。

## 五、任务交接
完成或中止每项任务后，在 `docs/HANDOFF.md` 追加记录：开发者、任务编号、分支、时间、修改内容、涉及文件、Commit SHA、PR 链接、构建结果、实际测试结果、未解决问题、后续建议。不得虚构测试结果、进度或构建状态。

## 六、优先级
所有者最新明确指令 > 仓库已确认的规范、决策与任务安排。Claude 可提供专业建议，但不得未经授权改变主路线。

## 安全
禁止提交 Keystore、密码、令牌、Cookie、真实用户数据。
