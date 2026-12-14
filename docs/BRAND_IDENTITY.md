## UI 语义色（1.2.25 起）

UI 语义色独立采用「翡翠绿 + 石墨灰 + 象牙白」，集中维护于 CampusPalette.kt，不修改原始品牌图稿：

- 浅色：背景 #F6F4EF、卡片 #FFFFFF、次级表面 #F0EEE8、边界 #E7E3DA、正文 #20211F、accent #0E4F43。
- 深色：背景 #181818、卡片 #242724、浮层 #2D312E、控件 #333A35、选中 #303A35、正文 #F2F2F2、accent #2EC492。
- 品牌色只用于关键交互、选中内容、开关和进度；Liquid Glass 玻璃本体保持 Glasmio 原生中性材质。
- 学校官方校徽、QQ 等服务方品牌色不随 Campora accent 改变。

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
