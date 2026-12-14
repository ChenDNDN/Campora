> **当前状态（1.2.23）**：Glasmio `v0.1.6` 已正式合入 `main`（通过 `third_party/glasmio` Git 子模块组合构建，`minSdk 31` / `compileSdk 37.1` / AGP 9.4.1 / Gradle 9.6 / JDK 21），支持「经典 / Liquid Glass」双主题切换，并按 1.1.1+ 约束收敛至底栏与指定设置控件。以下为 1.0.33–1.0.38 迁移阶段历史记录。

# 1.0.38 Restore native home menu and refine overflow spacing

- Compared the same-size 698x1536 screenshots: Campus Assistant regular icon centers about 116px apart; ChatGPT regular icon centers about 93px apart. Adjust shared menu center pitch from 60dp to 48dp (~20% tighter), end padding 10dp to 8dp, horizontal inset 16dp to 24dp, icon gap 14dp to 16dp. Content-measured width, original labels/brand version, equal center spacing and edge-inclusive pressed backgrounds for classic and in-window settings menus retained.
- Liquid Glass home: restore published GlasmioMenu and GlasmioMenuItem native morph, native press/drag, and close callback before navigation. Use explicit heightOverride = measured pitch × count + two native 10dp insets. Native stock menu retains its own 20dp icon gutter, horizontal padding and highlight geometry (not app-owned full edge highlight); no custom fork. Settings retains in-window menu to avoid rapid-back popup artifacts.
- Remove all app-added campusGlassOutline modifiers/helpers from 1.0.37; preexisting borders and upstream material rims remain. Keep scanner fade, positions, shared toolbar, native navigation, dark mode correction, signing and other functionality unchanged.
- Version 1.0.38/code39. CI and device acceptance pending.

# 1.0.37 Overflow layout, scanner positioning, and glass outlines

- Both themes' home/settings overflow use common 24dp icon slots, 60dp center pitch (scales with font scale), 10dp extra first/last edge inset, measured label width, and edge-inclusive pressed backgrounds. The final version row uses the same pitch as all other rows; the title and subtitle are centered in the slot. Glass home popup now uses the same in-window panel as settings so native popup content insets cannot leave dead edge strips; its former Glasmio menu morph is replaced by the existing in-window reveal. The stock Glasmio navigation bar and its optical/gesture pipeline are unchanged.
- Liquid Glass scanner: 220ms fade both ways as classic; gallery left/torch right 52dp, shared GlasmioTopBar and shared leading button size/geometry with home, back arrow. Camera preview still mounted after enter and removed before exit; live TextureView is excluded from sampled glass and controls use camera-safe non-sampling fallback.
- Shared closed-contour outline in light/dark for app-owned Clear icon buttons/search/menu/drawer footer, card/group/settings capsule, external action and scanner controls. Native Glasmio navigation and library internal components keep their own renderer outlines. No device-side visual proof yet; verify all screens, theme modes, press edges, camera contrast, system insets and animations on target phone.
- Version 1.0.37 / code 38; signing/package/SDK unchanged. CI pending.

# 1.0.36 Restore original Glasmio navigation

- Owner requested restoration of original Glasmio 0.1.6 navigation motion, followed by a color-only integration. Removed MaskedGlassNavigation and its obsolete geometry tests; reinstated the published GlasmioNavigationBar without modifying library physics, lens geometry, gestures, or shader. Only the app-local navigation palette and existing classic outline icon resolver are supplied. No app navigation haptic.
- Normal ink uses opaque gray (light #66666B, dark #AAAAAF); selected/lens accent uses black in light, white in dark. Do not collapse accent into content. The vector resolver is independent of selected route so whole-icon fill cannot jump on route changes. Keep both original upstream rendering planes and their color-filter behavior.
- Important: Glasmio's native resting selection filter is still upstream-controlled; the exact per-pixel color behavior during all transitions must be verified on a physical device. No claim of an exact independent pixel mask; no fork or custom gesture code. Settings/search/scanner changes from 1.0.35 retained. Fixed signing and package unchanged. CI pending.

# 1.0.35 Liquid Glass refinements

- Liquid Glass navigation uses Glasmio Clear surfaces with one moving capsule geometry and complementary path clips for original/selected icon planes. Route only drives destination/semantics, not glyph tint or fill. No tab haptics. The public stock navigation component is replaced by a host using the same Glasmio material renderer; gesture feel is not identical to the upstream stock component.
- Search X grows as a whole fixed circle, never clipped into a narrowing slot. Opening spring, existing IME close progress. Settings overflow becomes in-window Clear surface with 70dp minimum brand row and content-driven height; single owner of back handling removes it before exiting. Clip settings transition and consume extra back during exit. OS predictive back artifact still requires device validation.
- New scanner: rounded aperture, top-left close, centered gallery/flash capsule, opaque vertical panel transition; native preview mounts after entry and unmounts before exit. Camera-safe translucent controls, no live camera backdrop sampling. Existing scanner business flows preserved.
- Classic theme design unchanged. Version 1.0.35 / code 36. Package/signing unchanged. CI and device tests pending.

# 1.0.34 Liquid Glass fixes

- Only Liquid Glass mode: upstream Glasmio Clear diffusion 0; settings header/search use explicit Clear surfaces and stable full-window opaque background recording, independent of IME resizing. Search retains original keyboard-inset close timing and avoids compositing a fading sampled layer. Actual device verification pending.
- Main overflow and settings menu use original icons, 204/218dp widths, and defer navigation until menu onClosed; scanner enters/exits as an opaque independent overlay (no whole-screen camera fade) and hides main floating bars during scanning. TextureView remains outside page sampling; camera-safe controls use translucent dark fill, not fake camera backdrop capture.
- Glasmio tab symbol resolver uses classic home/calendar/four-dot vectors and no app haptic. Other Glasmio actions bridge to app haptic preference; existing classic press-source behavior unchanged.
- Reuse classic drawer gesture, layout, regional blur, restore settings return behavior; Clear glass footer controls in Liquid Glass mode. Remove the sheet drawer implementation.
- Existing business/data/signing configuration preserved; 1.0.34 versionCode 35. CI and iQOO device validation pending. Need specifically inspect screenshots/IME transitions, popup close -> scanner, haptic coverage and drawer drag.

# 1.0.33 Glasmio theme migration candidate

- Actual Glasmio 0.1.6 upstream, source reference 8cd9a9416a3a57dad41dc43f5d4c4137d9006e13. Replaces custom Haze/AGSL bottom bar, deletes GlassMotion/GlassAgslLens/LiquidGlassBottomNav and their tests. Classic UI remains selectable. Theme labels: 经典 / Liquid Glass. Appearance (system/light/dark) remains independent.
- DataStore migrates navigation_style=glass to design_theme=liquid_glass, waits for successful persistence before starting a new MainActivity task; new activity reloads saved appearance and design. No process kill or data deletion.
- Build candidate changes minSdk 26 -> 31, compileSdk 37.1, AGP 9.4.1, Gradle 9.6, JDK 21, Kotlin compose plugin 2.4.21 and Compose BOM 2026.09.00 to match upstream. targetSdk and fixed-signature configuration remain unchanged. This intentionally stays in PR until owner accepts Android 8–11 installation loss and CI validates the artifacts.
- Main tabs, backdrop host, header, drawer sheet, shared page/card/list, settings rows/preferences, search/header, confirmation dialogs and basic school credential fields use Glasmio in Liquid Glass mode. Some bespoke course grids, scanner, maps, school picker, auth controls and business detail layouts still need visual audit/conversion. Native navigation stack remains Navigation Compose, not Navigation3; original screen animations retained where not migrated. This is a partial migration, not complete one-to-one replacement.
- Upstream Apache-2.0 applies to original code; third-party icon assets / Apple artwork have separate terms. No SF Pro font or upstream demo wallpapers copied. Review AAR asset redistribution before release; keep upstream legal notices.
- CI and physical device verification pending. Upstream 0.1.6 artifact availability has not independently been verified. Test theme persistence/restart, both themes, API31 and API33+, all business routes, IME, modal backdrop, signing and upgrade. Do not merge if incompatible.
