# Campora 身份与数据规则

## Android 工程身份

- Application ID：`cn.campora.app`
- Gradle namespace：`cn.campora.app`
- 全部 Kotlin 源码与测试 package：`cn.campora.app`
- Kotlin 源码目录：`app/src/main/kotlin/cn/campora/app/` 与 `app/src/test/kotlin/cn/campora/app/`
- Macrobenchmark 测试包：`cn.campora.app.benchmark.tests`
- 应用工程名：`Campora`

这五项身份必须保持一致。工程中不保留第二套 Android/Kotlin 命名空间。

## 备份规则

- 当前备份协议使用 `schemaVersion = 1`，顶层 `app` 必须严格等于 `cn.campora.app`。
- 导出文件只写入当前 Campora 身份；导入器只接受当前 Campora 身份，其他应用标识一律拒绝。
- 不提供其他应用身份或旧版本导出文件的兼容迁移；当前 Campora 备份导入后作为离线归档独立查看，不与实时教务数据混合。
- 备份文件只包含明确列入导出数据结构的应用数据，不包含 QQ 登录会话、学校认证密码、Cookie 或 Android Keystore 私钥。

## 校园业务数据

BUPT / 北邮相关域名、校区地图、学校认证协议、教学云接口和官方业务来源字段属于校园业务本身，不是应用身份兼容层。不得因品牌与包名统一而误删真实业务所需的学校标识。

## 应用图标与签名

Android 资源按 `res/{brand,launcher,notification,school,theme,system}` 6 域存放（见 [RESOURCES.md](RESOURCES.md)）。`<application>` 与 `.LauncherDark` 共用 `@mipmap/ic_launcher`（Campora 深色 Adaptive Icon + `monochrome`），`.LauncherLight` 使用 `@mipmap/ic_launcher_light`；原生状态栏与通知中心 `setSmallIcon` 使用独立 `24dp` 的 `ic_stat_campora.xml`（`768×768` 居中视口）；关于页与菜单使用 `brand_mark_mono.xml`；OriginOS SuperX 读取当前启用的深浅色 `brand_artwork_*`。正式 Release APK 固定使用所有者的 JKS、Alias 小写 `campora`，V2 + V3 签名；V1/V4 关闭。证书指纹与六项 CI Secrets 见 [SIGNING.md](SIGNING.md)。

## 发布前验证

- 确认 applicationId、namespace、Kotlin package 和源码目录全部一致。
- 全仓搜索不得出现旧 Android/Kotlin 命名空间。
- 执行完整单元测试、Lint、Debug APK 和 Release 签名校验。
- 在 iQOO 13 / OriginOS 上验证首次安装、QQ 登录、学校认证、通知、图标切换与当前版本备份导入/导出。
