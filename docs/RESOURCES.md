# Campora Android 资源存储与命名规范（`app/src/main/res/`）

为便于后续快速查找、修改与新增资源，自 **1.2.24** 起，工程通过 `app/build.gradle.kts` 中的 `android.sourceSets.named("main").res.setSrcDirs(...)` 将 `app/src/main/res/` 按职责拆分为 **6 个独立域目录**，禁止在 `app/src/main/res/` 根下堆放未分类的扁平 `drawable/`、`values/`、`xml/` 目录。

---

## 一、目录结构与职责

```text
app/src/main/res/
├── brand/                                   # 1. 品牌主图稿与品牌色值唯一来源（512×512 基准原画）
│   ├── drawable/
│   │   ├── brand_artwork_dark.xml           # 深色满画布品牌原图（桌面前景、设置预览、SuperX 共用）
│   │   ├── brand_artwork_light.xml          # 浅色满画布品牌原图
│   │   └── brand_mark_mono.xml              # 透明底纯白品牌标志（关于页、菜单、桌面单色层共用）
│   └── values/
│       └── brand_colors.xml                 # 品牌色令牌（brand_bg_* / brand_fg_*）
├── launcher/                                # 2. 桌面启动器与 APK 包级图标（108dp Adaptive Icon）
│   ├── drawable/
│   │   ├── launcher_foreground_dark.xml     # 深色前景：16.6667% 四边对称内缩包裹 brand_artwork_dark
│   │   ├── launcher_foreground_light.xml    # 浅色前景：16.6667% 四边对称内缩包裹 brand_artwork_light
│   │   └── launcher_foreground_mono.xml     # 单色主题层：16.6667% 四边对称内缩包裹 brand_mark_mono
│   └── mipmap-anydpi-v26/
│       ├── ic_launcher.xml                  # 默认深色 Adaptive Icon（<application> APK 图标 + .LauncherDark 共用）
│       └── ic_launcher_light.xml            # 浅色 Adaptive Icon（.LauncherLight 专用）
├── notification/                            # 3. 原生状态栏与通知中心图标（24dp Alpha 遮罩）
│   └── drawable/
│       └── ic_stat_campora.xml              # 24dp 通知小图标（768×768 居中视口，与 108dp Adaptive Icon 1:1 等比）
├── school/                                  # 4. 高校专属视觉资源（校徽等）
│   ├── drawable/
│   │   └── school_emblem_bupt.xml           # 北京邮电大学矢量校徽
│   └── drawable-nodpi/
│       └── school_emblem_tust.png           # 天津科技大学校徽
├── theme/                                   # 5. 应用窗口主题与深浅色系统样式
│   ├── values/styles.xml
│   └── values-night/styles.xml
└── system/                                  # 6. 系统组件与 SDK 声明 XML（FileProvider 等）
    └── xml/qq_file_paths.xml
```

---

## 二、命名前缀规则（与目录严格绑定）

| 资源域目录 | 允许文件前缀 | 说明 |
|---|---|---|
| `res/brand/drawable/`、`values/` | `brand_` | 品牌原图、品牌单色标志、品牌色令牌 |
| `res/launcher/drawable/` | `launcher_` | 自适应前景层与单色层 |
| `res/launcher/mipmap-anydpi-v26/` | `ic_launcher` | Android 标准启动器与包级图标入口 |
| `res/notification/drawable/` | `ic_stat_`、`notif_` | 状态栏与通知专用图标（遵循 24dp 纯白透明底 Alpha 规范） |
| `res/school/drawable*/` | `school_` | 按 `school_<类型>_<schoolId>` 命名（如 `school_emblem_bupt`） |
| `res/theme/values*/` | `styles.xml` / `theme_*.xml` | 窗口主题与系统栏样式 |
| `res/system/xml/` | `<模块>_*.xml` | FileProvider、Shortcuts、网络安全配置等系统声明 |

---

## 三、常见操作速查

1. **修改品牌图标配色**：只改 `res/brand/values/brand_colors.xml`，深浅色原图与桌面自适应背景层自动同步生效，无需逐个文件改硬编码十六进制色值。
2. **修改品牌图形路径**：同步更新 `res/brand/drawable/brand_{artwork_dark,artwork_light,mark_mono}.xml`（`512×512`）并将 `(x, y)` 平移 `+128` 更新至 `res/notification/drawable/ic_stat_campora.xml`（`768×768`）；运行 `./gradlew :app:testDebugUnitTest` 由 `AppIconTest` 自动校验路径一致性、缩放比与 180° 中心对称。
3. **新增高校校徽**：将矢量放至 `res/school/drawable/school_emblem_<schoolId>.xml`（或高分辨率位图放至 `res/school/drawable-nodpi/school_emblem_<schoolId>.png`），无需改动 Gradle 配置。
4. **新增全新资源域**：在 `app/src/main/res/` 下建立新域目录，并在 `app/build.gradle.kts` 的 `sourceSets.named("main").res.setSrcDirs(...)` 及 `AppIconTest.resourceTreeFollowsDomainDirectoriesAndPrefixes()` 中同步登记。

---

## 四、CI 自动化门禁

`AppIconTest` 在每次 PR / `main` CI 运行时自动强校验：
- `app/src/main/res/` 顶层仅存在已登记的 6 个域目录；
- 各资源域内文件严格遵守命名前缀；
- 品牌矢量全部引用 `@color/brand_*` 令牌且路径完全一致；
- `ic_stat_campora.xml` 精确等于 `brand_mark_mono.xml` 在 `768×768` 视口中的 `+128` 居中平移并满足 180° 中心对称；
- `<application>` 与 `.LauncherDark` 1:1 共用 `@mipmap/ic_launcher`。
