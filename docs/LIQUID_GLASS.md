## 1.2.25 — 原生 Liquid Glass 与无障碍适配

- 固定 Glasmio 0.1.6，不升级上游依赖。
- 使用 Glasmio 原生 Regular 扩散配方：glassDiffusion 默认值 0.5；启用 adaptiveColorScheme。
- 玻璃表面保持原生中性材质，不叠加翡翠色滤镜；翡翠色仅作为 selected-content accent。
- 保留原生 backdrop sampling、Control Lens、真实折射、边缘高光、按压抬升、拖动形变、滚动响应与弹簧动画。
- 新增持久化「减少透明度」无障碍偏好（默认关闭），由 Glasmio GlassAppearance.reduceTransparency 处理。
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
