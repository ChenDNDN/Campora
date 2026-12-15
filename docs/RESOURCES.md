# Campora Android 资源存储、编译期图标生成与保护规范

自 **1.2.35** 起，Campora 在源码 `app/src/main/res/` 下保持 **7 域统一归档**，但 Gradle Android `res.directories` 仅注册 6 个系统必需域，第 7 域 `res/ui/drawable/` 仅作为编译期代码生成输入源（**绝不打包进 APK `res/`**），兼顾源码统一管理与 APK 内控件图标防直接预览。

---

## 一、`app/src/main/res/`（6 个系统必需域，APK `res/` 仅 12 个文件）

通过 `app/build.gradle.kts` 的 `res.directories` 注册以下 6 个域；应用内 UI 控件图标**禁止**放进 `res/`：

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
│   │   └── ic_stat_campora.xml                  # 24dp 768×768 视口 + <group translateX/Y="128"> 复用 @string/brand_path_mark_*
│   └── values/
│       └── notif_strings.xml                    # 通知渠道名与本地测试文案（notif_*）
├── school/                                      # 4. 高校专属校徽（按 school_<类型>_<schoolId> 命名）
│   ├── drawable/
│   │   └── school_emblem_bupt.xml
│   └── drawable-nodpi/
│       └── school_emblem_tust.png
├── theme/                                       # 5. 窗口主题与深浅色板令牌
│   ├── values/
│   │   ├── theme_colors.xml                     # 与 CampusPalette.kt 1:1 强校验一致的中性极简色板令牌
│   │   └── theme_styles.xml                     # 浅色 AppTheme（引用 @color/theme_light_background）
│   └── values-night/
│       └── theme_styles.xml                     # 深色 AppTheme（引用 @color/theme_dark_background）
└── system/                                      # 6. 系统组件声明与 Release 资源裁剪规则
    ├── raw/
    │   └── system_keep.xml                      # tools:keep / tools:discard（仅资源压缩器消费，不打包进 APK）
    └── xml/
        └── system_qq_file_paths.xml             # QQ SDK FileProvider 路径配置
```

---

## 二、`app/src/main/res/ui/drawable/`（留在源码 `res/` 内，仅编译期代码生成，不打包进 APK `res/`）

30 个应用自研 UI 控件矢量图标（`ui_ic_tab_*.xml` 4 个、`ui_ic_scan_*.xml` 4 个、`ui_ic_settings_*.xml` 22 个）以标准 Android `<vector>` XML 统一归档于 `app/src/main/res/ui/drawable/`（**不注册到 Gradle `res.directories`**）：
- **源码维护**：在源码 `res/` 体系内与其余 6 域整齐并列，IDE 中可直接可视化预览、增删和修改单个图标文件。
- **编译期生成**：`app/build.gradle.kts` 中的缓存任务 `GenerateUiVectorsTask` 在编译期将 XML 路径命令直接生成为 `CamporaUiVectors.kt`（原生 Compose `ImageVector.Builder` 字节码，不产生任何 APK `res/` XML 文件）。
- **APK 效果**：打包后的 Release APK 的 `res/` 中**0 个 UI 控件 XML**（仅保留上述 12 个系统必需文件），第三方无法在 APK 浏览器里直接预览应用控件图标。

---

## 三、`app/src/main/assets/`（按域组织的流式大文件与法务页）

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

## 四、命名前缀规则（与目录严格绑定）

| 目录 | 允许文件前缀 | 说明 |
|---|---|---|
| `res/brand/{drawable,values}/` | `brand_` | 品牌原图、单色标志、品牌色、品牌唯一几何路径、应用名 |
| `res/launcher/{drawable,values}/` | `launcher_` | 自适应前景层、单色层、图标名称 |
| `res/launcher/mipmap-anydpi-v26/` | `ic_launcher` | Android 标准启动器与包级图标入口 |
| `res/notification/{drawable,values}/` | `ic_stat_`、`notif_` | 状态栏/通知中心小图标与通知渠道文案 |
| `res/school/drawable*/` | `school_` | 按 `school_<类型>_<schoolId>` 命名 |
| `res/ui/drawable/` | `ui_ic_` | 留在源码 `res/` 体系内但仅由编译期生成为 `CamporaUiVectors`，不进入 APK `res/` |
| `res/theme/values*/` | `theme_` | 主题色板令牌与深浅色窗口样式 |
| `res/system/{raw,xml}/` | `system_` | FileProvider、资源裁剪规则等系统配置 |

---

## 五、Release 打包保护与瘦身策略

- **UI 控件图标零暴露于 `APK/res/`**：30 个自研控件图标编入 DEX 字节码，不以 XML 形式存在于 APK `res/`。
- **AAPT2 路径缩短 + 资源名折叠混淆**：对剩余 12 个系统必需文件保留 AGP 路径缩短（保留 `.xml`/`.png` 后缀以确保系统解码），并在签名流水线中执行 `aapt2 optimize --collapse-resource-names --deduplicate-entry-values` 与 `zipalign -P 16 -f 4`，将 `resources.arsc` 资源名全部折叠为 `0_resource_name_obfuscated`。
- **无混淆仅裁剪 R8 资源瘦身**：通过 `app/proguard-rules.pro` 与 `res/system/raw/system_keep.xml` 剔除 55+ 个第三方无用依赖资源。
