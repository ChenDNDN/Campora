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

## 1.0.4
所有者已授权本次直接合并 `main` 并配置完成仓库签名 Secrets。实现新深色/浅色品牌图标（默认深色，含 Adaptive Icon + monochrome）、设置「应用图标」独立子页（移除「常规」）、`onStop()` 延迟切换 `activity-alias` 及「关于」页图标联动，版本递增至 1.0.4 / 5；CI 固定签名构建与真机验证待完成。

## 1.0.5
基于 main e4bf23b4f35b56cf3719cb6a5a42f4d9f0f9ae17；1.0.4 Actions 48346720198 成功。本次直接修改 main，待固定签名 CI 与真机验证。
- 侧栏底部按钮仅透明度渐变，不再位移、缩放或模糊；按压显示局部圆形色层。
- 底部导航固定 74×48dp，选中和按压不改变尺寸。
- Adaptive Icon 直接复用设置预览图，按 108dp 层 / 72dp 可见窗口匹配标志比例；Android 13+ 使用原子别名切换。桌面外框尺寸、蒙版及主题着色由系统启动器决定。
- 设置「外观」上方新增「触觉反馈」开关，默认开启，DataStore 持久化；使用系统轻触反馈，尊重系统振动设置。
- 1.0.5 / 6；CI、真机图标和振感未验证。

## 1.0.6
基于 main 463e28a93fc11035aaca19e9a5021e5b063a09ad；1.0.5 固定签名构建 48352868932 成功。
- 底栏实心/描边共用外轮廓，保留固定尺寸；不改动导航业务结构。
- 搜索 X 与 IME 主动关闭统一由 IME hide 起点触发同一 260ms 过渡；无软键盘时直接关闭。
- 首帧等待持久化主题和初始 insets；系统窗口增加深色资源、禁用旧启动预览，API 31+ 同步应用级夜间模式。
- 删除 10 个已替换且不再引用的旧自适应前景 PNG；保留现用预览、monochrome、密度回退与地图等业务资产。不启用全量 R8 混淆。
- 业务菜单树仅设计提案，等待所有者确认后实施。CI、真机逐帧动画和冷启动未验证。
