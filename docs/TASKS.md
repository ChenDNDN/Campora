# 任务索引

GitHub Issues 与 Pull Requests（`https://github.com/ChenDNDN/Campora`）是任务状态的唯一权威来源；此页仅作轻量索引。

- **当前主线基准**：`main`（Campora `1.3.15` / `versionCode = 109`），进行中分支 `fix/ui-login-legal-bus-notices`（`1.3.16` / `110`，修复认证按钮动画、法务版本同步、登录单屏精简、班车稳定加载与置顶公告控制）。仓库定位为纯 Android 客户端开源仓库（后端与官网由独立私有仓库维护）。
- **持续关注项**：
  - iQOO 13 / OriginOS 真机验收（系统/通知图标、原子通知、Campus Motion 2.1 转场、QQ 与学校账号实机登录、1.3.9–1.3.13 全站修复细节，以及 1.3.14 分包拆分 + 全量 R8 Release 包覆盖安装与异常栈 `mapping.txt` 校验）。
  - Room 加密本地持久化与独立同步调度规划（历史设计背景见 [archive/ARCHITECTURE_1_2.md](archive/ARCHITECTURE_1_2.md)）。
  - TUST 等多高校真实校园服务扩展及公开发布前的许可证与第三方资源复核（见 [LICENSE_AUDIT.md](LICENSE_AUDIT.md)）。
- **协作约定**：分支使用语义前缀（`feat/*`、`fix/*`、`refactor/*`、`docs/*`、`chore/*`），提交与 PR 标题遵循 Conventional Commits。按 [共享开发规范](../AGENTS.md) 提交 PR，经审查并通过 CI 后合并并清理临时分支。
