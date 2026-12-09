# 临时测试交付 1.0.2

所有者明确要求本次先使用 Debug 签名。仅在临时 PR 分支生成标明 debug-preview 的测试 APK，不合并此临时工作流，不变更正式固定签名规则，也不递增同版本号。签名可能不同，覆盖安装未经验证。正式签名仍待配置。

# 最新交接 1.0.2

2026-12-09 | ChatGPT | chatgpt/menu-gesture-settings-1.0.2
- PR #4 的 1.0.1 代码及固定签名规范已合并；PR CI 48256042843 成功，但尚无固定签名发布证明。
- 本次版本 1.0.2 / 3：手势方向锁、空白点按关闭、圆角命中区域、系统返回优先级、实色顶栏按钮、设置原地淡入淡出。截图比例及约 240ms 动画为依据录屏推定，需真机比对。
- 添加 DrawerGestureTest。新 PR CI 结果以 Actions 为准。发布必须使用已固定 Secrets，不以 Debug APK 替代。
- Claude 同步本分支及 PR；合并后以 main 为准。

# 最新交接：版本与固定签名

2026-12-09 | ChatGPT | chatgpt/stable-signing-versioning
- 用户要求默认补丁 +1（1.0.9 后是 1.0.10）及稳定覆盖安装；新版本 1.0.1 / 2，关于页使用实际版本号。
- PR #3 已合并，CI 48254911533 通过；本次新增版本检查、可信 main 固定签名发布与证书指纹门禁，PR 不再交付临时签名 APK。所有者需配置 Secrets，不能凭 APK 恢复旧私钥；真机升级未测试。
- 读取 docs/SIGNING.md；新 PR CI 与 main 发布状态以 Actions 为准。

# 开发交接

2026-12-09 | ChatGPT（主开发者） | 分支 chatgpt/refine-drawer-and-search
- 基于已合并 PR #2 / 91dcfd9f6fa48d6a22d33e55a16401bf70b78713；其 CI 48252565696 的单测、Lint、Debug APK 校验均成功。
- 用户录屏与截图反馈：底栏恢复实色主体、上沿独立渐变；侧栏部分开启时阻断主页触摸；菜单按钮固定位置随进度淡入、轻微缩放与由模糊到清晰；移除随菜单横移的背景边界；设置搜索失焦、键盘退出或返回时关闭 X。
- 采用全屏自定义水平拖拽与独立菜单/按钮层，保留原生 Compose、原功能、版本与包名。动画参数依据录屏视觉推断，尚未真机比对。
- 本提交的 CI 以对应 PR / Actions 为准；iQOO 13 实测仍待进行。稳定签名仍待配置。

## 上一次交接
# 开发交接

2026-12-09 | ChatGPT（主开发者） | 分支 chatgpt/fix-ci-and-handoff
- 基于 2c5f0a4d297eb568f63a836ea6d86882cd26f8fb；历史构建 https://github.com/ChenDNDN/campus-assistant/actions/runs/48246103170。
- 修正 Scaffold padding，保留自定义 Edge-to-Edge 安全间距；恢复阻断式 Lint、使用 Gradle Wrapper 并加入 PR 构建。
- 统一 AGENTS.md / CLAUDE.md；更新历史构建真实记录。新提交的测试结果需查看 PR 和 Actions；未做真机测试。
- 后续：确认 CI 全绿；确认稳定签名与上传 APK 的签名/哈希；等待所有者选定新图标；继续恢复真实校园功能。不要擅自更改包名、版本号或旧版备份兼容。
- 本次不修改应用图标、不迁移新功能、不改变版本号。若 CI 阻塞，记录日志并修复后再合并。
