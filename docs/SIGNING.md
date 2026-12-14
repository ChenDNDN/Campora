# Campora 固定签名与版本发布

## 已确认的 APK 签名方案

- 正式 Release APK 固定使用 V2 + V3：V1=false、V2=true、V3=true、V4=false。
- 当前项目实际 minSdk = 31。所有受支持的 Android 版本均支持 V2 和 V3；无需为 Android 6 及以下保留 V1。
- V3 提供签名密钥轮换证明能力，但启用 V3 不代表已经执行密钥轮换。V4 用于增量安装配套的签名文件，本项目普通 APK 分发暂不启用。
- 仅启用 V2/V3 不会改变证书、公钥或 SHA-256/MD5 指纹。换用新 JKS 会产生新的签名身份，需要重新登记 QQ 互联签名，并更新依赖证书指纹的 App Links 等配置。
- CI 将 Release APK 先以未签名方式构建，再使用 apksigner sign 显式设置 V1=false、V2=true、V3=true、V4=false。签名后分两次验证：使用 `apksigner verify --min-sdk-version 24` 让验证器覆盖 API 24–27 的 V2 验证路径及 API 28+ 的 V3 验证路径；再按 APK manifest 实际 minSdk 进行平台范围验证。分别校验 SHA-256 与 QQ 互联使用的 MD5。

## Campora 新密钥生成（所有者本机执行）

在 Android Studio 自带 JBR 的 PowerShell 中运行。请将密钥保存在安全位置，密码只由所有者保管：

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v -keystore "$env:USERPROFILE\Desktop\campora-release.jks" -storetype JKS -alias campora -keyalg RSA -keysize 4096 -sigalg SHA256withRSA -validity 36500 -dname "CN=Campora, OU=Development, O=Campora, L=Beijing, ST=Beijing, C=CN"
```

检查证书：

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v -keystore "$env:USERPROFILE\Desktop\campora-release.jks" -alias campora
```

从输出中记录 SHA-256 与 MD5 指纹。不要把 JKS、私钥或密码上传到聊天、仓库或 Issue。

## 已生成的 Campora 证书（公开指纹）

- 文件：`campora-release.jks`
- Alias：`campora`；Entry type：`PrivateKeyEntry`
- MD5：`8E778710CE00A4D606AC87D13274001D`
- SHA-256：`25:19:1F:14:2E:75:BF:BF:EF:31:AE:5A:43:27:39:B2:F9:2C:43:7A:F8:1F:32:75:C4:07:58:ED:33:46:4E:15`
- RSA 4096 / SHA256withRSA；CN=Campora、O=Campora。
- 证书指纹是公开校验值，不是私钥。JKS 与两种密码由所有者离线保管。

## GitHub Actions Secrets

生成新密钥并确定永久包名后，由所有者在仓库 Settings → Secrets and variables → Actions 更新：

- CAMPUS_KEYSTORE_BASE64：新 JKS 的 Base64 内容
- CAMPUS_KEYSTORE_PASSWORD：密钥库密码
- CAMPUS_KEY_ALIAS：campora
- CAMPUS_KEY_PASSWORD：私钥密码
- CAMPUS_SIGNING_CERT_SHA256：新证书 SHA-256
- CAMPUS_SIGNING_CERT_MD5：新证书 MD5（供 QQ 互联指纹校验）

Base64 可在本机通过以下命令复制到剪贴板：

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\Desktop\campora-release.jks")) | Set-Clipboard
```

切勿把 Base64 内容、密码或 JKS 提交到 Git。新密钥启用前，不合并会触发正式发布的签名迁移提交。

## 发布要求

- 默认补丁版本递增，versionCode 每次新交付 +1。
- 签名由所有者一次性配置。APK 证书或 SHA-256 不包含私钥，不能逆推出原密钥。
- 旧版随机 Debug 签名或更换签名后的安装包不能保证直接升级；迁移前导出并检查应用内备份，按发布迁移方案处理。
- PR 只执行 Debug 编译、测试、Lint 与版本递增检查；固定签名 Release 只在可信 main 发布构建中执行。
- 缺失 Secrets、证书指纹不匹配或 V1/V2/V3/V4 scheme 不符合要求，发布必须失败且不得上传 APK。
- 私钥及密码仅保存在所有者安全存储和 GitHub Actions Secrets，绝不提交、输出或分享。
- 首次成功发布后记录公开证书指纹和构建链接，不记录秘密。真机安装、登录与数据迁移未经实测不得标注通过。