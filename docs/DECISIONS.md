# 2026-12-14 Campora 品牌与跨平台应用身份

- 所有者确认品牌名为 Campora，Android Application ID 固定为 `cn.campora.app`。
- 未来 iOS Bundle Identifier 采用 `cn.campora.app`；HarmonyOS `bundleName` 暂定 `cn.campora.harmony`，正式上架前核验可用性与平台规则。
- Gradle namespace / Kotlin 内部源码包暂保留 `com.campus.assistant`，避免无必要地迁移所有源码与测试；Android 对外应用身份由 applicationId 决定。
- 所有者提供的品牌图标资源用于 Android：深浅色两套 Adaptive Icon、单色图层与设置页预览。浅色 `#F6F4EF` / `#0E4F43` / `#299D7C`；深色 `#101917` / `#2EC492` / `#F4F1E8`。iOS AppIcon 资源待 iOS 工程建立时导入；鸿蒙图标待原生工程建立时适配。
- 正式 APK 使用 V2 + V3，关闭 V1/V4；签名身份固定为所有者生成的 Campora JKS，Alias `Campora`。新证书 MD5 与 SHA-256 已记录于 `docs/SIGNING.md`。GitHub Secrets 与 QQ 互联控制台更新完成前不合并触发正式发布。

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

# 已确认决策

- 2026-12-09：所有者确定 ChatGPT 主导、Claude 辅助，GitHub 为唯一共享开发状态中心。
- 应用名 Campus Assistant，包名 com.campus.assistant，基准 1.0.0 / 1；保持 Kotlin / Compose 原生开发。
- 新图标不以北邮蓝为设计基础；最终标志和配色未确定。现有 UI 不擅自重配色；真实学校标识保留。
- 主分支通过 PR 与 CI 审查后合并；不隐藏失败检查。稳定发布签名尚待配置。

- 2026-12-09：所有者要求每次交付默认补丁版本递增，versionCode +1，包名与签名固定。禁止临时 Debug APK 交付；固定签名迁移及测试见 SIGNING.md。
- 2026-12-10：所有者确认全新深色/浅色两套品牌图标（墨黑底 `#101917` + 薄荷绿/米白图形为默认，米白底 `#F6F4EF` + 深绿图形为备选），采用完整 Adaptive Icon + `monochrome`，在设置首页「外观」下方提供独立「应用图标」子页（`onStop()` 时切换 `activity-alias`），并移除「常规」入口与子页。
