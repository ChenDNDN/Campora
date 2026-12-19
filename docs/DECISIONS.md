## 1.3.27 全局设计系统与交互一致性决策

- **欢迎页例外与非欢迎页登录层转场**：保留欢迎页原地不动仅淡入淡出的例外；非欢迎页登录层（`authOverlay`）与非登录页（如设置/账户与安全）之间切换时，非登录页原地按 `PageMotion.outgoingAlpha` 淡出/淡入，登录层按 `PageMotion.distance`（5%）滑入/滑出并配合 `PageMotion.incomingAlpha`；登录步骤间维持完整 `PageMotion` 5% 侧滑与 50/50 淡入淡出。
- **QQ 授权视觉反馈**：移除「正在打开 QQ 授权」与「正在打开 QQ 授权绑定」提示行以避免页面上下跳动；QQ 授权转圈仅在满饱和 `#12B7F5` QQ 按钮上居中播放，其余表单控件禁止交互但保持原色外观不闪烁。
- **首页公告折叠策略**：置顶与提醒/重要公告始终完整展示；多条普通公告默认仅显示第 1 条，并在标题行右侧内联提供「还有 X 条公告 / 收起」展开开关，不单独占用一行。
- **统计口径诚实性**：空教室顶部总数按「校区 + 教学楼 + 教室编号」去重；历史快照不应用今日课程占用或「仅看当前起」；考试仅在原始时间明确含结束时间且已过时于当天标为「已结束」，不虚构缺失时间；首页未同步作业提示改为「前往同步」以匹配导航行为。
- **子模块版本**：`third_party/glasmio` 现为 `v0.1.7`（自 `1.3.22` 起升级并保留 `gradle/glasmio-tab-icons.patch`），不改变 Classic / Liquid Glass 已定材质与交互。

---

## 1.2.31 恢复 1.2.29

撤销 1.2.30 的底栏材质与采样修改，保持扩散量为 0，使用 Glasmio 原有的导航材质、采样和透镜。

---

## 1.2.30 消除额外柔化

直接选用 Clear 导航材质，保留现有的着色器和交互。Glasmio 0.1.6 未对底栏提供材质、原分辨率采样和选中模糊参数，故以独立构建补丁新增可选参数，仅由 Campora 底栏启用。

---

## 1.2.29 Clear

按用户要求将浅色与深色的标签栏扩散量统一为 0，保留按外观区分的颜色。

---

## 1.2.28 按参考图调整 Liquid Glass

删除胶囊外的整宽模糊和渐隐层。将底栏配色绑定到应用深浅模式，蓝色仅用于玻璃底栏选中项，其他界面保持中性。保留原有导航结构和透镜手势。

---

## 1.2.27 标签栏材质

移除“减少透明度”设置。保持中性极简配色，使用同一背景亮度驱动玻璃和标签前景。仅在底栏附近渐进柔化内容，透镜仍读取原始页面。保留现有 Glasmio 版本、手势与系统动画缩放。

---

# 2026-12-15 回归中性极简配色（1.2.26）

- 所有者决定撤销 1.2.25 新增的翡翠绿 UI 特征色及象牙白 / 绿灰色调，恢复白、浅灰、石墨灰与黑白交互状态。
- Material 3 主色、导航选中、开关和主要操作按钮均采用中性色；不恢复北邮蓝。
- 原始 Campora 品牌图稿、应用图标、学校校徽与第三方服务品牌色不修改。
- 保留 Glasmio 0.1.6 原生 Regular 配方、adaptiveColorScheme、背景采样、折射、Control Lens、弹簧动画与「减少透明度」设置。
- 不改变页面布局、尺寸、经典标签栏、四主标签、Campus Motion 或 Glasmio 内部动画。

---

## 1.2.25 翡翠特征色方案（历史记录，已由 1.2.26 撤销）

- 1.2.25 曾采用翡翠绿 + 石墨灰 + 象牙白 UI 语义色；此方案已被所有者明确撤销，不再作为当前设计方向。
- 图标资产色值与 UI 语义色分开维护；原始品牌图稿未随该次 UI 配色变化。
- Liquid Glass 使用固定 Glasmio 0.1.6 默认 Regular 配方（diffusion 0.5）、adaptiveColorScheme、原生背景采样、折射、Control Lens 与弹簧动画。
- 新增可选「减少透明度」偏好，默认关闭；仅在 Liquid Glass 模式显示。
- 减少动态效果遵循 Android / Compose 系统动画缩放。应用内单独开关需确认其覆盖范围，避免出现设置看似生效却不能控制 Glasmio 内部动画的假选项。

---

# 2026-12-14 Campora 品牌与跨平台应用身份

- 所有者确认品牌名为 Campora，Android Application ID 固定为 `cn.campora.app`。
- 未来 iOS Bundle Identifier 采用 `cn.campora.app`；HarmonyOS `bundleName` 暂定 `cn.campora.harmony`，正式上架前核验可用性与平台规则。
- Android `applicationId`、Gradle `namespace`、全部 Kotlin 源码与测试包统一为 `cn.campora.app`；不保留双命名空间。
- 所有者提供的品牌图标资源用于 Android：深浅色两套 Adaptive Icon、单色图层与设置页预览。浅色 `#F6F4EF` / `#0E4F43` / `#299D7C`；深色 `#101917` / `#2EC492` / `#F4F1E8`。iOS AppIcon 资源待 iOS 工程建立时导入；鸿蒙图标待原生工程建立时适配。
- 正式 APK 使用 V2 + V3，关闭 V1/V4；签名身份固定为所有者生成的 Campora JKS，Alias 小写 `campora`。新证书 MD5 与 SHA-256 已记录于 `docs/SIGNING.md`；六项 GitHub Secrets 与 QQ 互联 `cn.campora.app` / MD5 配置已完成并在 `main` 发布构建中验证通过。

# 1.2.15 动画镜像与扫码

所有者确认普通页退出为进入逆过程，5% 位移、42%/58% 交接，正常完整进退时间曲线严格镜像；手势也复用视觉函数。扫码恢复原地覆盖淡入淡出，底页固定。所有页面共用 CampusMotionController；菜单收回规则不改。启用 GitHub Auto-merge 以 CI 通过为前提，不绕过保护或失败检查。

# 1.2.14 转场与菜单生命周期

所有者明确选择方案 B：在现有唯一 CampusMotionController 上替换渲染策略为 5% 位移与 42% fade-through，不创建第二套页面动画时钟。预测手势使用不透明层级而非依序淡化，保持真实前页。快捷卡片及设置应用菜单选项先收回再导航；以实际关闭状态与访问作用域约束待执行动作，不使用固定延时模拟动画完成。保留主题、签名、业务与页面栈。

# 1.2.13 转场

所有者确认方案 B。全局单一 CampusMotionController 与独立可保存主标签路由栈、设置层级栈替代原有 NavHost/AnimatedContent 的独立转场时钟；使用统一 spring 规格替代 130ms 退出后再 190ms 进入的串行过渡，保留页面状态和固定按钮。只对上层做透明度变化，降低整屏空白风险。性能诊断仅本地，不上传数据。可选 benchmark 使用独立测试包名与临时调试签名，不影响正式包名、固定证书及发布构建。

# 1.2.10 深色配色

所有者确认方案 A 石墨灰，统一两种设计主题的基础深色语义色；不更改浅色页面、品牌、导航及动画。

# 1.0.33 Glasmio theme migration candidate

- Actual Glasmio 0.1.6 upstream, source reference 8cd9a9416a3a57dad41dc43f5d4c4137d9006e13. Replaces custom Haze/AGSL bottom bar, deletes GlassMotion/GlassAgslLens/LiquidGlassBottomNav and their tests. Classic UI remains selectable. Theme labels: 经典 / Liquid Glass. Appearance (system/light/dark) remains independent.
- DataStore migrates navigation_style=glass to design_theme=liquid_glass, waits for successful persistence before starting a new MainActivity task; new activity reloads saved appearance and design. No process kill or data deletion.
- Build candidate changes minSdk 26 -> 31, compileSdk 37.1, AGP 9.4.1, Gradle 9.6, JDK 21, Kotlin compose plugin 2.4.21 and Compose BOM 2026.09.00 to match upstream. targetSdk and fixed-signature configuration remain unchanged. This intentionally stays in PR until owner accepts Android 8–11 installation loss and CI validates the artifacts.
- Main tabs, backdrop host, header, drawer sheet, shared page/card/list, settings rows/preferences, search/header, confirmation dialogs and basic school credential fields use Glasmio in Liquid Glass mode. Some bespoke course grids, scanner, maps, school picker, auth controls and business detail layouts still need visual audit/conversion. Native navigation stack remains Navigation Compose, not Navigation3; original screen animations retained where not migrated. This is a partial migration, not complete one-to-one replacement.
- Upstream Apache-2.0 applies to original code; third-party icon assets / Apple artwork have separate terms. No SF Pro font or upstream demo wallpapers copied. Review AAR asset redistribution before release; keep upstream legal notices.
- CI and physical device verification pending. Upstream 0.1.6 artifact availability has not independently been verified. Test theme persistence/restart, both themes, API31 and API33+, all business routes, IME, modal backdrop, signing and upgrade. Do not merge if incompatible.

# 历史早期决策（2026-12-09 – 2026-12-10，已被上方 2026-12-14 决策覆盖更新）

- 2026-12-09：GitHub 为唯一共享开发状态中心。
- 2026-12-09：保持 Kotlin / Compose 原生开发；主分支通过 PR 与 CI 审查后合并，不隐藏失败检查；每次交付默认补丁版本递增，versionCode +1，包名与签名固定，禁止临时 Debug APK 交付（见 [SIGNING.md](SIGNING.md)）。
- 2026-12-10：所有者确认深浅色两套品牌图标方向（不使用北邮蓝），默认深色并提供设置内图标切换；后续于 1.2.16–1.2.23 正式演进为上方 Campora 品牌图标与通知/系统图标规范。
