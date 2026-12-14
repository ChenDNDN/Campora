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


## 1.2.16 Campora 应用身份迁移

- Android Application ID 从 `com.campus.assistant` 改为 `cn.campora.app`。Android 将其视为独立新应用，可与旧应用并存；不会覆盖旧安装，也不会自动共享旧应用私有目录、DataStore、Keystore 密钥或 QQ 本地会话。
- 迁移用户数据：先在旧 Campus Assistant 中通过「设置 → 导出备份」导出 JSON；安装 Campora 后通过「设置 → 导入旧版备份」导入。备份协议仍为 `schemaVersion = 1`。导入器接受新 `cn.campora.app`、旧 `com.campus.assistant` 和历史北邮包名；导出器只写新 `cn.campora.app`。对应单元测试覆盖新旧 app 标识，但尚未使用真实用户旧备份端到端验证。
- QQ 会话凭据、学校认证密码/Cookie/Keystore 私有密钥不会通过普通备份迁移；在 Campora 中需要重新登录 QQ、重新进行学校认证。旧应用在确认 Campora 功能和数据完整前不要卸载。
- 新 JKS 与新签名只用于 Campora 新包；它不是旧应用签名的延续。旧包继续由原应用身份独立管理。
