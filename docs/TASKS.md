# 任务索引

GitHub Issues 与 Pull Requests（`https://github.com/ChenDNDN/Campora`）是任务状态的唯一权威来源；此页仅作轻量索引。

- **当前主线基准**：`main`（Campora `1.3.9` / `versionCode = 103`），仓库定位为纯 Android 客户端开源仓库（后端与官网由独立私有仓库维护）。
- **持续关注项**：
  - 仓库与代码结构规范化（PR 1：仓库规范与文档治理；PR 2：Android 单模块按领域分包重构）。
  - iQOO 13 / OriginOS 真机验收（系统/通知图标、原子通知、Campus Motion 2.1 转场、QQ 与学校账号实机登录、1.3.9 全站弹窗与交互细节）。
  - Room 加密本地持久化与独立同步调度规划（历史设计背景见 [archive/ARCHITECTURE_1_2.md](archive/ARCHITECTURE_1_2.md)）。
  - TUST 等多高校真实校园服务扩展及公开发布前的许可证与第三方资源复核（见 [LICENSE_AUDIT.md](LICENSE_AUDIT.md)）。
- **协作约定**：分支使用语义前缀（`feat/*`、`fix/*`、`refactor/*`、`docs/*`、`chore/*`），提交与 PR 标题遵循 Conventional Commits。按 [共享开发规范](../AGENTS.md) 提交 PR，经审查并通过 CI 后合并并清理临时分支。
