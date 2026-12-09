# 固定签名与版本发布

默认补丁版本递增：1.0.9 → 1.0.10；versionCode 每次交付 +1。当前待发布版本 1.0.1 / 2。

签名由所有者一次性配置。若能取得已安装 APK 的原始私钥，应优先复用；否则建立新的专用长期密钥。APK 证书或 SHA-256 不包含私钥，不能逆推出原密钥。旧版 CI 48246103170 与 48254911533 签名不同，不能承诺旧随机 Debug APK 直接升级为新固定签名 APK。迁移前使用应用内备份导出并检查备份；若签名不同且原私钥不可获得，需要一次性卸载旧版后安装固定签名版，再恢复支持的备份数据。不能保证所有本地数据都在备份内。

在安全的本地环境（JDK 17）生成专用密钥，仅由所有者保管：
```powershell
keytool -genkeypair -v -keystore campus-release.jks -storetype PKCS12 -alias campus -keyalg RSA -keysize 3072 -validity 36500
keytool -list -v -keystore campus-release.jks -alias campus
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path .\campus-release.jks).Path)) | Set-Clipboard
```
在 GitHub Settings > Secrets and variables > Actions > New repository secret 配置：
- CAMPUS_KEYSTORE_BASE64：上一步 Base64 内容（保密）
- CAMPUS_KEYSTORE_PASSWORD：密钥库密码
- CAMPUS_KEY_ALIAS：campus（或原密钥别名）
- CAMPUS_KEY_PASSWORD：私钥密码（PKCS12 通常与密钥库密码一致）
- CAMPUS_SIGNING_CERT_SHA256：keytool 的证书 SHA256 指纹（允许冒号）

妥善备份私钥及密码，切勿提交或分享。签名步骤仅在可信 main 的 push / workflow_dispatch 执行；PR 仅验证 Debug 编译、测试、Lint 与版本递增。缺失 Secrets 或证书不匹配，发布失败且不上传 APK。固定证书一经建立不得擅自变更；合并前审查所有能读取签名秘密的 CI/Gradle 修改。首次成功后记录公开证书指纹与构建链接，不记录秘密。

真机验收：先安装固定签名版，写入测试记录，再覆盖安装更高 versionCode 的同证书 APK，确认数据保留；没有设备测试不得标注已通过。
