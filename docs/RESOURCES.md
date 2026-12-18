# Campora Android 资源存储与防图像预览规范

自 **1.2.36** 起，Campora 在 `app/src/main/res/` 下按 **7 域统一归档** 并全部注册至 Gradle `res.directories`；其中 `res/ui/xml/` 采用**自定义 `<glyph>` 非 Drawable XML** 格式，使全部 30 个控件图标真实存放在 `APK/res/` 内、可查看 XML 结构，但无法被 APK 管理器或预览工具直接渲染为图像预览。

---

## 一、`app/src/main/res/`（7 域目录，APK `res/` 共 42 个文件）

通过 `app/build.gradle.kts` 的 `res.directories` 注册全部 7 个域：

```text
app/src/main/res/
├── brand/                                       # 1. 品牌视觉唯一真源（Single Source of Truth）
│   ├── drawable/
│   │   ├── brand_artwork_dark.xml               # 深色 512×512 原图（引用 @color/brand_* 与 @string/brand_path_*）
│   │   ├── brand_artwork_light.xml              # 浅色 512×512 原图（引用 @color/brand_* 与 @string/brand_path_*）
│   │   └── brand_mark_mono.xml                  # 24dp 512×512 纯白标志（引用 @string/brand_path_mark_*）
│   ├── drawable-nodpi/
│   │   └── brand_qq_symbol.png                  # QQ 官方企鹅图标（108×128，来自视觉素材 PSD，供 QQ 登录按钮使用）
│   └── values/
│       ├── brand_colors.xml                     # 品牌色令牌（brand_bg_* / brand_fg_*）
│       ├── brand_paths.xml                      # 品牌几何路径唯一真源（brand_path_canvas / left / right）
│       └── brand_strings.xml                    # 应用名称元信息（brand_app_name / brand_app_name_cn）
├── launcher/                                    # 2. 桌面启动器与 APK 包级图标（108dp Adaptive Icon）
│   ├── drawable/
│   │   ├── launcher_foreground_dark.xml         # 16.6667% 对称内缩包裹 brand_artwork_dark
│   │   ├── launcher_foreground_light.xml        # 16.6667% 对称内缩包裹 brand_artwork_light
│   │   └── launcher_foreground_mono.xml         # 16.6667% 对称内缩包裹 brand_mark_mono
│   ├── mipmap-anydpi-v26/
│   │   ├── ic_launcher.xml                      # 默认深色 Adaptive Icon（<application> + .LauncherDark 共用）
│   │   └── ic_launcher_light.xml                # 浅色 Adaptive Icon（.LauncherLight 专用）
│   └── values/
│       └── launcher_strings.xml                 # 图标风格名称（launcher_icon_dark / light）
├── notification/                                # 3. 原生状态栏与通知中心图标及渠道文案
│   ├── drawable/
│   │   └── ic_stat_campora.xml                  # 24dp 768×768 视口 + <group translateX/Y="128"> 复用 @string/brand_path_mark_*
│   └── values/
│       └── notif_strings.xml                    # 通知渠道名与本地测试文案（notif_*）
├── school/                                      # 4. 高校专属校徽（按 school_<类型>_<schoolId> 命名）
│   ├── drawable/
│   │   └── school_emblem_bupt.xml
│   └── drawable-nodpi/
│       └── school_emblem_tust.png
├── ui/                                          # 5. 应用内 UI 控件图标（非 Drawable 自定义 <glyph> XML）
│   └── xml/
│       └── ui_ic_*.xml                          # 30 个控件图标（tab 4 + scan 4 + settings 22），R.xml.ui_ic_*
├── theme/                                       # 6. 窗口主题与深浅色板令牌
│   ├── values/
│   │   ├── theme_colors.xml                     # 与 CampusPalette.kt 1:1 强校验一致的 Apple/ChatGPT 级中性色板令牌
│   │   └── theme_styles.xml                     # 浅色 AppTheme（引用 @color/theme_light_background）
│   └── values-night/
│       └── theme_styles.xml                     # 深色 AppTheme（引用 @color/theme_dark_background）
└── system/                                      # 7. 系统组件声明与 Release 资源裁剪规则
    ├── raw/
    │   └── system_keep.xml                      # tools:keep（含 @xml/ui_ic_*）与 tools:discard（不打包进 APK）
    └── xml/
        └── system_qq_file_paths.xml             # QQ SDK FileProvider 路径配置
```

---

## 二、`app/src/main/res/ui/xml/`（APK 内可查看 XML、不可预览图像）

30 个应用自研 UI 控件图标（`ui_ic_tab_*.xml` 4 个、`ui_ic_scan_*.xml` 4 个、`ui_ic_settings_*.xml` 22 个）存放在标准 Android 资源目录 `app/src/main/res/ui/xml/` 下，采用自研 `<glyph>` XML 结构（根标签为 `<glyph w="24" h="24" vw="24" vh="24">`，子节点为 `<path d="..." fill="#000000" .../>`）：
- **留在 `APK/res/` 内**：作为标准 Android `R.xml.ui_ic_*` 二进制 XML 打包进入 APK `res/`，可直接查看 XML 文本结构，无需额外编译期代码生成任务。
- **无法被直接预览为图像**：既不在 `drawable/` 目录下，也不使用 `<vector>` 根标签，因此 MT 管理器、APK Analyzer、Android Studio 等工具均不会将其渲染为图标预览图。
- **运行时高效缓存**：由 `UiGlyphLoader.kt` 通过 `resources.getXml(resId)` 解析并转换为原生 Compose `ImageVector` 后放入内存缓存，后续重组零开销复用。

---

## 三、`app/src/main/assets/`（按域组织的流式大文件与法务文档）

```text
app/src/main/assets/
├── legal/                                       # 法务与开源许可文档（由 LegalWebPage.kt 原生 Compose 解析渲染）
│   ├── licenses.html
│   ├── privacy.html
│   └── terms.html
└── school/                                      # 高校专属高清地图与参考数据（school/<schoolId>/）
    └── bupt/
        ├── campus_reference.json
        ├── map_shahe.png
        └── map_xitucheng.jpg
```

---

## 四、命名前缀规则（与目录严格绑定）

| 目录 | 允许文件前缀 | 说明 |
|---|---|---|
| `res/brand/{drawable,values}/` | `brand_` | 品牌原图、单色标志、品牌色、品牌唯一几何路径、应用名 |
| `res/launcher/{drawable,values}/` | `launcher_` | 自适应前景层、单色层、图标名称 |
| `res/launcher/mipmap-anydpi-v26/` | `ic_launcher` | Android 标准启动器与包级图标入口 |
| `res/notification/{drawable,values}/` | `ic_stat_`、`notif_` | 状态栏/通知中心小图标与通知渠道文案 |
| `res/school/drawable*/` | `school_` | 按 `school_<类型>_<schoolId>` 命名 |
| `res/ui/xml/` | `ui_ic_` | 自定义 `<glyph>` XML 控件图标，打包进 APK `res/` 但不可直接预览图像 |
| `res/theme/values*/` | `theme_` | 主题色板令牌与深浅色窗口样式 |
| `res/system/{raw,xml}/` | `system_` | FileProvider、资源裁剪规则等系统配置 |

---

## 五、Release 打包保护与瘦身策略

- **UI 控件图标采用非 Drawable `<glyph>` XML**：30 个自研控件图标留在 `APK/res/`（`xml/` 类型），可查看 XML 不可预览图像，APK `res/` 共 42 个文件（12 个系统/校徽/FileProvider 文件 + 30 个 `xml/ui_ic_*`）。
- **AAPT2 路径缩短 + 资源名折叠混淆**：保留 AGP 默认路径缩短（维持 `.xml`/`.png` 扩展名确保系统解码），并在签名流水线中执行 `aapt2 optimize --collapse-resource-names --deduplicate-entry-values` 与 `zipalign -P 16 -f 4`，将 `resources.arsc` 资源名全部折叠为 `0_resource_name_obfuscated`。
- **全量 R8 优化混淆与资源瘦身**：自 `1.3.14` 起在 `app/proguard-rules.pro` 启用完整 R8 优化与混淆（仅精准保留 Manifest 入口、Glasmio Native 与 QQ Open SDK 接口，CI 归档 `mapping.txt`），并通过 `res/system/raw/system_keep.xml` 保留 `@xml/ui_ic_*` 及剔除 55+ 个第三方无用依赖资源。
