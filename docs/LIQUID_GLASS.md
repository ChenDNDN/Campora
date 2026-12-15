## 1.2.30 当前实现

1.2.29 已将扩散量归零，但 Glasmio 0.1.6 的 GlasmioNavigationBar 默认仍按普通导航材质绘制。当前版本在 Campora 的独立四标签底栏上显式传入 GlasmioTabBarOptics。

- 玻璃本体采用 NavigationGlassMaterial.Clear，扩散量 0、主模糊半径 0dp。此组合使 Clear 填充半径和权重为零。背景采样比例从 0.5 调整为 1。保留内侧折射与边缘高光，使用轻微外阴影区分纯色页面。
- 选中透镜直接使用原始采样，跳过单独的模糊层和降采样。预热和实际绘制传入相同参数，保留静止压暗矩阵、抬升、位移与前景。Android 12 / 12L 兼容路径使用半透明黑色选中区，无着色器折射。
- 不改变 Glasmio 其他控件的默认参数。当前应用的 compactProgress 固定为 0，本次不涉及分离搜索和收缩变形路径。

### 构建与维护

`settings.gradle.kts` 从固定子模块 HEAD 导出编译所需源码和许可，在 `.gradle/glass/` 的独立目录中应用 `gradle/glasmio-clear-tabs.patch`，然后通过 composite build 编译。缓存键包含上游提交与补丁内容，不读取未提交的子模块改动。补丁不匹配时构建失败。无需修改上游工作树，无需额外联网。

升级 Glasmio 前检查 GlassBottomBar.kt、GlassSurface.kt 和 NativeControlLens.kt 的接口与采样行为。构建后核对普通控件默认值、两种主题和原分辨率采样下的 GPU 帧时间。

---

## 1.2.29 历史实现

Glasmio 0.1.6 的 Clear 扩散端点为 `glassDiffusion = 0f`。标签栏从 GlasmioTheme 继承唯一的 glassBarAppearance，移除旧的分模式覆盖。两种模式保留 1.2.28 的前景色、静止选中区域、实时页面采样及透镜交互。Clear 调整扩散参数，保留组件本身的光学处理。

---

## 1.2.28 历史实现

- 删除 GlassScrollEdge，包括 Android 13+ 底部渐进模糊及 Android 12 / 12L 渐隐层。胶囊外不再单独处理页面。Glasmio 0.1.6 仍直接采样真实页面并处理透镜、按压、横拖和回弹。
- 仅在 GlasmioNavigationBar 内覆盖颜色和材质。关闭这一层的自适应明暗，不再额外采集亮度。外观由 LocalCampusDark 决定。
- 浅色扩散量 0.20，未选黑色、选中 #007AFF。深色扩散量 0.50，未选白色、选中 #0A84FF。深色选中区域由 Glasmio 的 TabBarIndicator 深色材质绘制。
- 水平边距 12dp，底部安全区以上 8dp，宽度上限 480dp。保留 Campora 四个入口。参数依据两张参考图估算，待真机比对。

---

## 1.2.27 历史实现

- 固定 Glasmio 0.1.6（611819e）。应用不再提供减少透明度选项。背景采样开启，扩散量从 0.50 调到 0.42，保留 Regular 折射、边缘光与按压形变。
- 玻璃、选中内容和未选内容共用标签栏范围内的一次亮度采样。图标和文字随材质的明暗弹簧过渡，深浅色由 Glasmio 的滞回阈值控制。选中层使用材质解析后的前景色，未选层在中性深灰与浅灰之间插值。
- API 33+ 在原始页面与标签栏之间单独画底部渐进模糊，最大半径 6dp。API 31–32 使用渐隐底色，保留库的兼容材质。玻璃和选中透镜继续采样原始内容，避免对模糊层再次折射。
- 胶囊两侧各留 16dp，最大宽度 480dp，保留 58dp 高度与底部 8dp 间距。继续由 Glasmio 管理按压、横拖、松手与取消，应用只处理最终选择和触觉反馈。
- 设计参考 [Apple WWDC25 Meet Liquid Glass](https://developer.apple.com/videos/play/wwdc2025/219/)。参数为 Android 端设计选择，视觉和性能待真机验收。

---

## 1.2.26 — 中性 Liquid Glass 与无障碍适配

- 固定 Glasmio 0.1.6，不升级上游依赖。
- 使用 Glasmio 原生 Regular 扩散配方：glassDiffusion 默认值 0.5；启用 adaptiveColorScheme。
- 玻璃表面与选中内容均保持中性黑白灰，不使用翡翠品牌强调色，不对玻璃本体叠加色彩滤镜。
- 保留原生 backdrop sampling、Control Lens、真实折射、边缘高光、按压抬升、拖动形变、滚动响应与弹簧动画。
- 保留持久化「减少透明度」无障碍偏好（默认关闭），由 Glasmio GlassAppearance.reduceTransparency 处理。
- 减少动态效果遵循 Android / Compose 系统动画缩放；不添加未接入 Glasmio 内部 motion clock 的虚假应用内开关。
- 不改变底栏尺寸、布局、四标签、触控区域、Classic 标签栏或页面转场。
- iQOO 13 / OriginOS 真机视觉、背景采样和性能仍待验收；不宣称与 Apple 原生引擎像素级一致。

---

> **当前状态（1.2.23）**：1.0.31–1.0.32 的自定义 Haze/AGSL 实现已被 1.0.33+ 的官方 `third_party/glasmio`（`v0.1.6`）子模块方案取代并正式合入 `main`（`minSdk 31`）。以下保留为早期技术演进记录。

# 1.0.33 Glasmio theme migration candidate

- Actual Glasmio 0.1.6 upstream, source reference 8cd9a9416a3a57dad41dc43f5d4c4137d9006e13. Replaces custom Haze/AGSL bottom bar, deletes GlassMotion/GlassAgslLens/LiquidGlassBottomNav and their tests. Classic UI remains selectable. Theme labels: 经典 / Liquid Glass. Appearance (system/light/dark) remains independent.
- DataStore migrates navigation_style=glass to design_theme=liquid_glass, waits for successful persistence before starting a new MainActivity task; new activity reloads saved appearance and design. No process kill or data deletion.
- Build candidate changes minSdk 26 -> 31, compileSdk 37.1, AGP 9.4.1, Gradle 9.6, JDK 21, Kotlin compose plugin 2.4.21 and Compose BOM 2026.09.00 to match upstream. targetSdk and fixed-signature configuration remain unchanged. This intentionally stays in PR until owner accepts Android 8–11 installation loss and CI validates the artifacts.
- Main tabs, backdrop host, header, drawer sheet, shared page/card/list, settings rows/preferences, search/header, confirmation dialogs and basic school credential fields use Glasmio in Liquid Glass mode. Some bespoke course grids, scanner, maps, school picker, auth controls and business detail layouts still need visual audit/conversion. Native navigation stack remains Navigation Compose, not Navigation3; original screen animations retained where not migrated. This is a partial migration, not complete one-to-one replacement.
- Upstream Apache-2.0 applies to original code; third-party icon assets / Apple artwork have separate terms. No SF Pro font or upstream demo wallpapers copied. Review AAR asset redistribution before release; keep upstream legal notices.
- CI and physical device verification pending. Upstream 0.1.6 artifact availability has not independently been verified. Test theme persistence/restart, both themes, API31 and API33+, all business routes, IME, modal backdrop, signing and upgrade. Do not merge if incompatible.

# 1.0.32 — optical liquid glass

- Base: main 92fe538; 1.0.31 CI 48695164541 succeeded including fixed-signature release.
- API 33+ applies RuntimeShader RenderEffect to a dedicated Haze-drawn rectangular backdrop; the glyph row is a sibling and is never sampled. SDF/smin, inward radial UV warp, 2dp dispersion band, diagonal rim, inner Fresnel and bottom inner shadow. Haze radius reduced to 5dp light / 7dp dark. The optical model is an approximation, not Apple proprietary rendering.
- API 31–32 keeps Haze at 15dp, no RuntimeShader, with three-pass geometric lighting and area-conserving motion. API 26–30 never attaches Haze; uses geometric material and 14dp shadow. No measured FPS claims.
- Press scale 1.10, damping .55, magnetic icon translation up to 5dp, spring scale, original route and haptic semantics. Full page background is captured; bottom spatial blur remains off for glass. No signing or business changes.
- Adjust GlassOptics.forTheme in GlassMotion.kt: refractionStrength dimensionless (1.0 = 7dp edge deflection plus 7.5% center contraction); dispersion in dp (red/blue +/- value at edge, zero after 2dp); blurDp, tintAlpha. Keep combined tint <= .12. Device tests for shader compilation, actual backdrop, gestures, clipping, dark/light, performance and fixed-signature upgrade pending; CI not yet verified at authoring.

# 1.0.31 — Floating Liquid Glass navigation

- Base: main e11a3933; minSdk 26, compile/target 36, Kotlin 2.1.21, Compose BOM 2025.05.01. Haze 1.6.5 uses Compose Multiplatform 1.8.0 / Kotlin 2.1.0 dependencies; confirm resolved AndroidX 1.8.2 in CI.
- API 33+: Haze + cached RuntimeShader / ShaderBrush with rounded-box SDF, polynomial smooth minimum and simulated optical lighting. API 31–32: Haze (explicitly enabled on API 31) + area-conserving Canvas. API 26–30: no Haze source/effect or AGSL initialization; gradient, shadow and 1dp rim. Device shader initialization failure falls back to Canvas.
- The underlying page no longer has its separate bottom spatial blur in glass mode. Existing top, drawer, settings and classic navigation effects remain. Source captures the placed page; the overlay is a sibling.
- Keep 98dp + system inset page bottom clearance, three NavHosts, route callbacks, accessibility labels, and the persisted appearance switch. Drag owns the complete capsule region while the drawer is closed; selection commits once on release with slot-normalized velocity, spring, rubber band and center-cross haptics. Original icon glyphs retained.
- AGSL simulates specular/refraction-like light, not true optical ray tracing or per-pixel background displacement. Blur/AGSL, API 31 vendor behavior, gestures, list scroll, frame pacing and real device install must be tested. CI not yet verified at authoring. No signing changes.
