# 历史项目迁移

## 1.2.7

保留 schemaVersion 1。通知默认关闭，reminders_v1 是独立的应用私有计划，关闭时清除事件。导入旧备份不会自动订阅，先确认查看，再在通知中开启使用当前备份。退出查看后停止使用该来源。

## 来源
- 基础工程：`bupt-native-cloud-build.zip`（早期原生基础工程）
- 历史最终版：0.3.7-native-preview，VersionCode 178，包名 `com.bupt.assistant`，提交 `8f4d2cea8e7ed590f9213a6c8fd3a7d6ea6b3725`
- 增量脚本：`tools/apply-native-ui-update.py`（0.3.4 → 0.3.7 连续补丁）

## 恢复结果
在本地对解压的基础工程执行完整脚本，成功生成 0.3.7（versionCode 178）源码：
`AcademicLogic.kt`、`BottomNavigation.kt`、`Data.kt`、`GlassNavigation.kt`、`MainActivity.kt`、`NativeSettings.kt`，另有资源、`campus_reference.json` 与两张校区地图。
该源码已作为 1.0.0 的迁移基础直接提交，今后不再依赖脚本构建。

## 迁移变更
见 CHANGELOG 1.0.0。保留未改的真实业务标识：BUPT 域名（`jwgl.bupt.edu.cn`、`auth.bupt.edu.cn`、`ucloud.bupt.edu.cn` 等）、校区资料与地图、旧备份 `source` 字段（`bupt-undergraduate`、`bupt-ucloud`、`bupt-mobile-*`）。

## 数据迁移
包名变更后 Android 视其为全新应用，不能覆盖安装 `cn.bupt.assistant`、`cn.bupt.assistant.nativepreview`、`com.bupt.assistant`。
用户需在旧应用导出备份，再在新应用“设置 → 导入旧版备份”导入（schemaVersion 1）。导入兼容性：代码层面已放宽 `app` 字段，**未用真实旧备份验证**。

## 未提供/缺失
- 交接资料 zip 已收到并核对：其中基础工程 ZIP 与历史仓库中的 ZIP 完全一致（SHA-256 6DEBC034…12E1）。原版 APK 与 UI 参考截图/录屏含个人资料可能性，未提交到公开仓库；尚未做 APK 对照分析与 UI 对照。
- 原版 WebView/JS 业务逻辑（认证、教务同步、QQ 登录等）未迁移，无实时网络业务。
- 第三方登录（QQ 开放平台）需用新包名与签名证书重新配置，尚未处理。
