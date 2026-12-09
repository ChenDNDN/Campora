# Changelog

## 1.0.0 (VersionCode 1) — 未发布，等待 CI 验证
### 变更
- 由历史工程“北邮小助手 原生预览 0.3.7（VersionCode 178）”迁移：基础工程 ZIP + 历史增量脚本在本地重放后，作为源码直接提交
- 品牌：应用名 Campus Assistant；包名与 Namespace `com.campus.assistant`；Kotlin 目录 `kotlin/com/campus/assistant`
- 版本重置为 1.0.0 / 1
- 旧版备份导入兼容：接受 `cn.bupt.assistant`、`com.bupt.assistant`、`cn.bupt.assistant.nativepreview`；导出使用 `com.campus.assistant`
- 新增 Gradle Wrapper 8.13、GitHub Actions CI、release 签名配置（环境变量）
- 历史脚本不再参与构建，已从工作树移除（保留在 Git 历史/备份分支）

### 实际测试结果
- 本地重放历史脚本：成功（未做 Android 编译；本机无 Android SDK）
- Kotlin 编译 / 单元测试 / Lint / APK 构建：**未验证**（待 GitHub Actions）
- 真机测试、升级测试：**未测试**
- GitHub Commit / Actions 结果：待填写
