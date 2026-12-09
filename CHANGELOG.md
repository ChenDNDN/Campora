# Changelog

## 1.0.4 (VersionCode 5) — 已合并 main，待 CI 验证
- 替换应用默认与备选品牌图标为两套全新设计图标（不使用北邮蓝），提供完整 Adaptive Icon（纯色背景层 + 66dp 安全区前景层 + Android 13+ 单色主题图标层 `monochrome` + 全密度回退）。默认启用深色图标。
- 在「设置 → 外观」下方新增独立入口「应用图标」（右侧显示当前名称），移除设置首页「常规」入口及其子页；支持底部设置搜索直达。
- 新增「应用图标」子页：沿用右滑渐显动画，并排大圆角卡片预览深色/浅色图标及选中勾标；点选后在 `onStop` 退回后台时执行 `activity-alias` 切换（先启新再禁旧），避免设置页被系统意外关闭。
- 「关于」页顶部联动展示当前选中的应用图标。
- 新增 `AppIconTest` 单元测试；固定签名发布与 iQOO 13 / OriginOS 真机测试待 CI 与设备验证（首次由随机 Debug 签名迁往固定签名需先导出备份并一次性卸载旧版；更换 `activity-alias` 后旧桌面快捷方式可能需要重新打开）。


## 1.0.3 (VersionCode 4) — 待 CI
- 侧栏菜单不显示当前路由选中背景或特殊字重，保持按钮命中范围。
- 底栏纯色主体不变，独立渐变由 16dp 扩至 36dp；真实模糊遮罩按底栏及系统栏高度单独计算。
- 搜索框宽度与关闭按钮的淡入淡出、缩放使用同一动画进度，沿用 IME 和失焦关闭逻辑。
- 设置首页及所有子页进入时从右侧滑入并渐显；返回时反向滑出，子页栈保留实际上级。
- 关闭搜索的专用参考视频本轮未提供，动画参数为暂定；真机及 CI 待验证。


## 1.0.2 (VersionCode 3) — 待构建与固定签名发布
- 根据两张截图与录屏调整侧栏：空白点击关闭，主要入口整块圆角胶囊点击，次级入口随文字宽度。
- 每次触摸只判定一次横纵方向；纵向主页面手势不打开侧栏，打开侧栏时主页面不参与触摸。
- 系统返回优先关闭侧栏；主页面顶栏按钮完全不透明，保留背景渐变模糊。
- 设置页原地交叉淡入淡出，保留侧栏下层状态。
- 新增手势方向判定单元测试；真机、动画及签名覆盖升级仍待验证。


## 1.0.1 (VersionCode 2) — 待固定签名发布
- 纳入 1.0.0 界面修复，默认补丁版本递增；关于页显示实际版本。
- 新增 PR 版本门禁、固定签名发布与签名证书核验。未配置密钥不产出交付 APK。
- 历史 UI 构建 48254911533 已通过单元测试、Lint 和 APK 校验；本版本 CI、正式签名与真机覆盖升级待验证。


## 1.0.0 (VersionCode 1) — Debug APK 已构建，Lint 待修复验证
### 变更
- 由历史工程“北邮小助手 原生预览 0.3.7（VersionCode 178）”迁移：基础工程 ZIP + 历史增量脚本在本地重放后，作为源码直接提交
- 品牌：应用名 Campus Assistant；包名与 Namespace `com.campus.assistant`；Kotlin 目录 `kotlin/com/campus/assistant`
- 版本重置为 1.0.0 / 1
- 旧版备份导入兼容：接受 `cn.bupt.assistant`、`com.bupt.assistant`、`cn.bupt.assistant.nativepreview`；导出使用 `com.campus.assistant`
- 新增 Gradle Wrapper 8.13、GitHub Actions CI、release 签名配置（环境变量）
- 历史脚本不再参与构建，已从工作树移除（保留在 Git 历史/备份分支）

### 实际测试结果
- 本地重放历史脚本：成功（未做 Android 编译；本机无 Android SDK）
- Kotlin 编译、单元测试、Debug APK 构建及产物验证：通过；Lint：失败（Scaffold padding 未使用，历史 CI 非阻断）。
- 真机测试、升级测试：**未测试**
- GitHub Commit：`2c5f0a4d297eb568f63a836ea6d86882cd26f8fb`；[Actions 48246103170](https://github.com/ChenDNDN/campus-assistant/actions/runs/48246103170)。尚无正式签名发布或真机测试证明。

### 后续维护（未发布）
- 修正 Scaffold padding、CI 质量门禁、共享交接规则；新提交测试结果以对应 PR / Actions 为准。
