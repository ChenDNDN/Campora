## 1.3.12 胶囊内文字与图标同色

Liquid Glass 标签栏胶囊内的文字与实心图标共用前景色，浅色模式为 `#1C1C1E`，深色模式为 `#F5F5F7`。胶囊外保留原有文字和镂空图标配色。

- 玻璃栏单独使用 `CampusPalette.ink(dark)` 作为强调色。普通图层不再对已选标签文字额外着色。文字和图标共用透镜覆盖范围，其他页面的蓝色操作项保持原样。
- Android 12 / 12L 在同一胶囊路径内外互补裁剪，避免文字重叠。Android 13 及以上保留原透镜取样。
- 验收时分别在浅色和深色下将胶囊边缘拖至文字中间，检查内外颜色、反向拖动和松手回弹。

---

## 1.3.11 胶囊内外图标

- 普通图层沿用四个 `ClassicTabVectors` 镂空资源。透镜内容层通过 `LocalNavigationLensIcon` 为所有标签绘制经典 `BottomGlyph` 选中态。沿用液态玻璃的 28dp 图标槽，经典标签栏仍为 26dp。日历细节使用经典选中底色。
- Android 13 及以上沿用 Glasmio 透镜的采样、折射、形变和覆盖范围。文字单独使用原强调色。Android 12 / 12L 使用同一个指示器的中心、宽高、按压缩放和弹性偏移裁剪实心图层，不重复显示文字。
- [图标补丁](../gradle/glasmio-tab-icons.patch) 仅作用于构建目录中的 Glasmio 0.1.6 UI 副本，升级子模块时需审核补丁。原始渲染器、手势、弹簧、扩散值与经典栏交互均沿用既有实现。
- 真机验收待完成。浅色、深色分别慢拖至半个图标、跨两个标签、按住、取消及快速反向拖动。检查轮廓衔接、日历内部细节、文字颜色和松手回弹，并对照经典栏。

---

## 1.2.33 历史实现

保持原生固定 `Glasmio 0.1.6` 子模块不打补丁。底栏采用精致悬浮岛比例（水平 `24dp`、垂直 `10dp`、最大宽 `368dp`），共享微清透扩散 `glassDiffusion = 0.18f`（保留清澈折射与高光并提升密集列表滚过时的可读性），配合升级后的 `#F5F5F7` / `#0E0E10` 中性画布及系统清澈蓝选中态（浅 `#007AFF` / 深 `#0A84FF`）。胶囊外仍无额外模糊带。

---

## 1.2.31 当前实现

恢复 1.2.29 的源码和构建方式。两种外观保持 `glassDiffusion = 0f`，由 Glasmio 0.1.6 自带的导航材质和选中透镜处理背景。已移除 1.2.30 的光学参数覆盖及补丁。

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
