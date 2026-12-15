## UI 语义色（1.2.26 起）

Campora 延续中性极简视觉，不设置独立的翡翠绿等 UI 品牌强调色，颜色令牌集中维护于 CampusPalette.kt：

- 浅色：白色背景与卡片、浅灰次级表面和选中状态、黑色正文与主要操作。
- 深色：石墨黑背景、深灰卡片与浮层、白色正文与主要操作。
- 导航选中、Material 3 主色、开关和主要按钮均采用黑白灰；不恢复北邮蓝。
- 原始 Campora 品牌图稿、应用图标、学校校徽与第三方服务品牌色独立保留，不随 UI 中性色方案修改。

---

# Campora 品牌与跨平台身份规范

## 应用身份

| 平台 | 标识字段 | 目标值 | 状态 |
|---|---|---|---|
| Android | `applicationId` | `cn.campora.app` | 所有者已确认并已完成全量迁移（1.2.16+） |
| iOS | Bundle Identifier | `cn.campora.app` | 已规划，待 iOS 工程创建及 Apple 后台登记 |
| HarmonyOS | `bundleName` | `cn.campora.harmony` | 暂定，正式上架前核验平台规则与可用性 |

Android `applicationId`、Gradle `namespace` 与 Kotlin 源码包统一为 `cn.campora.app`；所有 Kotlin 文件位于 `cn/campora/app` 目录。

## 图标资产

Android 已从所有者提供的 `campus-assistant-brand.zip` 导入原版矢量路径：独立深色/浅色 Adaptive Icon、单色图层和设置页预览。iOS 原始 `ios/AppIcon.appiconset`（含浅色/深色 1024 图标及设备尺寸）和 Web 图标仍以所有者原始资源包为准，待 iOS/Web 工程接入时使用；HarmonyOS 工程建立后从同一矢量标志导出其所需尺寸。

## 品牌色（仅图标）

- 浅色：背景 `#F6F4EF`；标志 `#0E4F43`、`#299D7C`。
- 深色：背景 `#101917`；标志 `#2EC492`、`#F4F1E8`。
- Monochrome：单色黑色路径，由 Android launcher 提供系统主题着色。

图标配色不自动改变应用现有浅色/深色 UI 语义色、Accent 或学校校徽配色。所有平台保持同一标志几何，不重新绘制或拉伸。
