# 最新交接 1.0.5

2026-12-10 | ChatGPT | main
基于 e4bf23b4f35b56cf3719cb6a5a42f4d9f0f9ae17；1.0.4 CI 48346720198 成功。
- 侧栏底部按钮仅透明度渐变，不再位移、缩放或模糊；按压显示局部圆形色层。
- 底部导航固定 74×48dp，选中和按压不改变尺寸。
- Adaptive Icon 直接复用设置预览图，按 108dp 层 / 72dp 可见窗口匹配标志比例；Android 13+ 使用原子别名切换。桌面外框尺寸、蒙版及主题着色由系统启动器决定。
- 设置「外观」上方新增「触觉反馈」开关，默认开启，DataStore 持久化；使用系统轻触反馈，尊重系统振动设置。
- 1.0.5 / 6；CI、真机图标和振感未验证。

# 最新交接 1.0.4

2026-12-10 | Claude（经所有者授权直接合并 main） | claude/app-icon-switcher-1.0.4 -> main
- 基于 `main` `7727a93`，所有者已配置完成 5 项固定签名仓库 Secrets，并明确授权本次直接合并 `main` 触发正式发布构建。
- 修改内容：
  - 将所有者提供的两套品牌图标生成为完整 Adaptive Icon（`#101917` 深色默认 / `#F6F4EF` 浅色背景、66dp 安全区前景、`monochrome` 单色层、`mdpi`–`xxxhdpi` 回退与 `drawable-nodpi` 预览图）。
  - `AndroidManifest.xml` 拆分为 `.LauncherDark`（默认启用）与 `.LauncherLight` 两个 `activity-alias`，新增 `AppIcon.kt`（DataStore 持久化 + `onStop()` 延迟切换，先启用新别名再禁用旧别名）。
  - `NativeSettings.kt` 移除「常规」入口及子页，在「外观」下方新增独立「应用图标」入口与并排卡片子页，支持底部搜索；「关于」页顶部联动显示当前图标。
  - 版本递增至 `1.0.4` / `versionCode = 5`，新增 `AppIconTest`。
- 实际测试结果：本地无 Android SDK，编译/Lint/单测/固定签名验证均以本次推送 `main` 后的 GitHub Actions 为准；iQOO 13 / OriginOS 真机图标渲染、切换延迟与首次固定签名迁移**未测试**。
- 已知提醒：从历史随机 Debug 签名包迁移至本固定签名版需先应用内导出备份并一次性卸载旧版；更换 `activity-alias` 可能使部分桌面已有快捷方式图标延迟刷新或需重放。

# 最新交接 1.0.3

2026-12-09 | ChatGPT | chatgpt/settings-motion-1.0.3
- 基于 main 4e3080d25c9d60139d61c20cc983a0c0caf950f3，1.0.2 临时 Debug 构建 48259713314 已成功，正式签名仍未确认。
- 用户新要求：侧栏无选中状态，底栏真实模糊更平滑，搜索关闭动画、全部设置子页进出转场；补充要求从右侧渐入。
- 已实现共享动画进度的搜索宽度/关闭按钮、设置栈与双向滑动渐显、渐变范围与模糊遮罩调整。新版本 1.0.3 / 4。关闭搜索的专用录屏本轮未附，实际动效参数暂定。
- 用户补充：以点击 X 的关闭动画为唯一基准，系统输入法收起时检测 IME 高度开始降低，并调用相同 closeSearch 与 260ms 动画；不再按 IME 高度直接缩放按钮。仍需设备确认起始时机和观感。
- CI 及真机测试以实际结果为准，固定签名正式规则不变；临时 Debug 预览不合并到主分支。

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
