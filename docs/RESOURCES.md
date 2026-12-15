# Campora Android 资源存储与命名规范（`app/src/main/res/` & `assets/`）

为便于后续快速查找、修改、可视化预览与新增资源，自 **1.2.32** 起，工程通过 `app/build.gradle.kts` 中的 `android.sourceSets.named("main").res.setSrcDirs(...)` 将 `app/src/main/res/` 按职责拆分为 **7 个独立域目录**，并同步规范 `app/src/main/assets/` 与 Release 阶段无混淆仅裁剪资源瘦身策略。

---

## 一、`app/src/main/res/` 7 域目录与单一数据源

```text
app/src/main/res/
├── brand/                                       # 1. 品牌视觉唯一真源（Single Source of Truth）
│   ├── drawable/
│   │   ├── brand_artwork_dark.xml               # 深色 512×512 原图（引用 @color/brand_* 与 @string/brand_path_*）
│   │   ├── brand_artwork_light.xml              # 浅色 512×512 原图（引用 @color/brand_* 与 @string/brand_path_*）
│   │   └── brand_mark_mono.xml                  # 24dp 512×512 纯白标志（引用 @string/brand_path_mark_*）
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
│   │   └── ic_stat_campora.xml                  # 24dp 768×768 视口 + <group translateX/Y="128"> 直接复用 @string/brand_path_mark_*
│   └── values/
│       └── notif_strings.xml                    # 通知渠道名与本地测试文案（notif_*）
├── school/                                      # 4. 高校专属视觉资源（按 school_<类型>_<schoolId> 命名）
│   ├── drawable/
│   │   └── school_emblem_bupt.xml
│   └── drawable-nodpi/
│       └── school_emblem_tust.png
├── ui/                                          # 5. 全应用静态 UI 矢量图标（30 个标准 VectorDrawable）
│   └── drawable/
│       ├── ui_ic_tab_*.xml                      # 底栏 4 个标签图标（26dp）
│       ├── ui_ic_scan_*.xml                     # 扫一扫/相册/手电筒 4 个图标（24dp）
│       └── ui_ic_settings_*.xml                 # 设置与首页功能入口 22 个图标（24dp）
├── theme/                                       # 6. 窗口主题与深浅色板令牌
│   ├── values/
│   │   ├── theme_colors.xml                     # 与 CampusPalette.kt 1:1 强校验一致的中性极简色板令牌
│   │   └── theme_styles.xml                     # 浅色 AppTheme（引用 @color/theme_light_background）
│   └── values-night/
│       └── theme_styles.xml                     # 深色 AppTheme（引用 @color/theme_dark_background）
└── system/                                      # 7. 系统组件声明与 Release 资源裁剪规则
    ├── raw/
    │   └── system_keep.xml                      # tools:keep / tools:discard（仅资源压缩器消费，不打包进 APK）
    └── xml/
        └── system_qq_file_paths.xml             # QQ SDK FileProvider 路径配置
```

---

## 二、`app/src/main/assets/` 同步按域组织

需要流式分块解码（`BitmapRegionDecoder`）或原始文本读取的静态大文件保留在 `assets/` 中，按同源域规则存放：

```text
app/src/main/assets/
├── legal/                                       # 法务与开源许可 HTML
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

## 三、命名前缀规则（与目录严格绑定）

| 资源域目录 | 允许文件前缀 | 说明 |
|---|---|---|
| `res/brand/{drawable,values}/` | `brand_` | 品牌原图、单色标志、品牌色、品牌唯一几何路径、应用名 |
| `res/launcher/{drawable,values}/` | `launcher_` | 自适应前景层、单色层、图标名称 |
| `res/launcher/mipmap-anydpi-v26/` | `ic_launcher` | Android 标准启动器与包级图标入口 |
| `res/notification/{drawable,values}/` | `ic_stat_`、`notif_` | 状态栏/通知中心小图标与通知渠道文案 |
| `res/school/drawable*/` | `school_` | 按 `school_<类型>_<schoolId>` 命名 |
| `res/ui/drawable/` | `ui_ic_` | 按 `ui_ic_<模块>_<名称>` 命名，统一由 `vectorResource` 加载 |
| `res/theme/values*/` | `theme_` | 主题色板令牌与深浅色窗口样式 |
| `res/system/{raw,xml}/` | `system_` | FileProvider、资源裁剪规则等系统配置 |

---

## 四、Release 打包优化策略

- **AAPT2 路径缩短 + 资源名折叠混淆**：保留 AGP 默认路径缩短（`res/mP.xml` 等，保留 `.xml`/`.png` 扩展名保证 Android `ResourcesImpl` 与系统启动器/通知栏正常加载），并在正式签名流水线中追加 `aapt2 optimize --collapse-resource-names --deduplicate-entry-values` 与 `zipalign -P 16 -f 4`，将 `resources.arsc` 中的明文资源名全部折叠为 `0_resource_name_obfuscated`。
- **无混淆仅裁剪 R8 资源瘦身**：`release` 开启 `isMinifyEnabled = true` 与 `isShrinkResources = true`，配合 `app/proguard-rules.pro`（`-dontobfuscate`、`-dontoptimize`、保留 `cn.campora.app.**` 与 `com.tencent.**`）及 `res/system/raw/system_keep.xml`（`tools:keep` / `tools:discard`），并在 `AndroidManifest.xml` 中 `tools:node="remove"` 移除未使用的 ZXing `CaptureActivity`，彻底剔除 Glasmio 贴纸（2.21 MB+）、未用音频与旧版通知布局等第三方冗余资源，同时保持应用代码零混淆、堆栈可读。

---

## 五、CI 自动化门禁

- `AppIconTest`：强校验 7 域顶层结构、全目录前缀、30 个 `ui_ic_*.xml` 合法性、`brand_paths.xml` 单一真源复用、`ic_stat_campora.xml` `<group translateX/Y="128">` 居中对称、Manifest `@string/brand_app_name` 与 `assets/school/bupt/` 目录。
- `CampusPaletteTest`：强校验 `res/theme/values/theme_colors.xml` 与 `CampusPalette.kt` 全部 30 个色板令牌 1:1 一致。
