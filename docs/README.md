# Campora 文档索引

本目录维护 Campora Android 客户端的现行架构、设计系统、接口契约、签名构建与项目状态文档。服务端与官网代码已迁移至独立私有仓库，本仓库仅保留纯 Android 客户端相关文档与公开接口契约。

## 架构与开发规范

- [开发协作指令](../AGENTS.md) — 仓库长期工程约束、版本规范与协作协议
- [架构总览](ARCHITECTURE.md) — 模块边界、分层与核心能力概览
- [身份与数据规则](MIGRATION.md) — 包名/应用身份一致性、备份协议（`schemaVersion = 1`）与升级规则
- [业务接口契约](API.md) — 客户端对接 Campora Cloud 公开契约与高校业务接口
- [高校认证说明](SCHOOL_AUTH.md) — BUPT / TUST 实验性原生认证与会话管理
- [QQ 账户说明](QQ_AUTH.md) — QQ Connect SDK 集成、隐私门控与本地加密存储

## 设计系统与资源

- [设计系统规范](DESIGN_SYSTEM.md) — 双主题（Classic / Liquid Glass）、色彩与组件层级
- [Liquid Glass 规范](LIQUID_GLASS.md) — 基于 `third_party/glasmio` v0.1.7 的液态玻璃实现与材质约束
- [阴影与层级](ELEVATION.md) — 光影近似、卡片描边与悬浮控件规范
- [品牌视觉规范](BRAND_IDENTITY.md) — Campora 品牌图标与浅/深色配色规范
- [资源目录规范](RESOURCES.md) — `app/src/main/res/` 职责域划分与命名前缀约束

## 构建、签名、测试与合规

- [签名与发布指南](SIGNING.md) — 正式 Release 签名 Secrets、V2/V3 校验与指纹规范
- [CI 构建性能](CI_BUILD_PERFORMANCE.md) — GitHub Actions 缓存与构建加速说明
- [测试说明](TESTING.md) — 单元测试、Lint 与真机验证清单
- [已知问题](KNOWN_ISSUES.md) — 当前未解决缺陷与限制
- [许可审计记录](LICENSE_AUDIT.md) — 依赖开源许可与第三方资源版权说明
- [第三方许可声明](licenses/) — 上游代码与校徽相关许可文本

## 项目状态与演进

- [实时项目状态](PROJECT_STATE.md) — 按版本记录的最近迭代与现状
- [交接记录](HANDOFF.md) — 各版本分支、交付与验证交接摘要
- [架构决策记录](DECISIONS.md) — 关键技术与产品决策记录
- [路线图](ROADMAP.md) — 中长期功能与架构演进方向
- [任务索引](TASKS.md) — 当前主线基准与持续关注项
- [更新日志](../CHANGELOG.md) — 完整版本变更记录

## 历史归档（`archive/`）

已完成的一次性迁移或旧版提案归档于 `docs/archive/`，仅供历史追溯，不作为现行规范：

- [1.2 业务隔离架构](archive/ARCHITECTURE_1_2.md)
- [Glasmio 迁移记录](archive/GLASMIO_MIGRATION.md)
- [菜单重设计提案](archive/MENU_REDESIGN_PROPOSAL.md)
