# 北邮统一身份认证接入（实验）
官方说明：https://welcome.bupt.edu.cn/info/1003/1148.htm
协议：https://apereo.github.io/cas/development/protocol/CAS-Protocol-Specification.html
字段参考（非学校官方应用接入授权）：https://github.com/byrdocs/bupt-auth
## 启用条件
1. 向学校数智化部申请 Campora 自有 HTTPS service：https://<自有域名>/campus-assistant/cas，并确认允许随机 state 查询参数、serviceValidate 和 uid/employeeNumber/name 属性返回。不得借用其他服务的注册身份。
2. 自有域名发布 /.well-known/assetlinks.json，声明 delegate_permission/common.handle_all_urls、cn.campora.app 和 Campora 新固定签名证书 SHA-256：25:19:1F:14:2E:75:BF:BF:EF:31:AE:5A:43:27:39:B2:F9:2C:43:7A:F8:1F:32:75:C4:07:58:ED:33:46:4E:15。未安装应用时回调网页只显示打开应用的说明，不记录查询串或票据。
3. 构建环境设置 CAMPUS_CAS_HOST 为获批域名（不含 scheme/path）。默认保留 campus-assistant.invalid 且 UI 禁用认证。
4. 用本人学校账户在真机完成登录、多因素认证、回调、XML 属性验证、进程重启、重新校验、取消、错误票据、登出和切换账户测试。检查 Android App Links 验证状态。
## 状态
浏览器保留自己的学校 SSO Cookie；应用不读取。CAS service ticket 单次验证，不是持久会话 token。应用 Keystore 加密保存最近校验身份、时间；本地状态不声称在线有效。学校过期后再次校验需要重新登录。清除本机身份不注销学校浏览器的其他会话。未来需学校授权接口或应用后端才能有可刷新在线会话。

GitHub Actions 正式构建可通过仓库 Settings → Secrets and variables → Actions → Variables 新建 CAMPUS_CAS_HOST（仅在获批域名及 App Links 配置完成后）。

## 1.0.12 实验原生认证
- 1.0.12 同版本认证实验：参考 byrdocs/bupt-auth MIT 源码，原生 Kotlin/OkHttp 学校登录、手动验证码、一次性票据 CAS 校验、教学云 token 换取和 refresh_token 刷新、Keystore 加密保存、清除本机会话。默认 CAS 身份校验模式不需要自建回调；教学云 token 路径需学校授权公开 native client（CAMPUS_UCLOUD_CLIENT_ID），不嵌入其他项目客户端密钥，不绕过双因素认证。本人真机端到端未测试。
学校认证表单与教学云协议参考：https://github.com/byrdocs/bupt-auth/blob/b0771c23c1d60c501dd0b570f475ae14c3c3c14b/index.ts 。使用同一票据只执行一次校验或换取。验证码手动输入；遇到学校额外安全验证时停下，官方浏览器入口不能自动绑定。学校是否允许第三方复用教学云 service 仍待确认，公开发行前应确认。OAuth 公共客户端须经学校批准；若学校只支持 confidential client，须部署受控后端，不能将密钥编译进 APK。默认未配置该客户端，不宣称在线登录。MIT notice: docs/licenses/byrdocs-bupt-auth.txt。

已配置教学云客户端时，启动恢复后主动刷新；前台每分钟检查，距过期不足两分钟时尝试刷新，离开前台停止检查。网络异常仅标记状态待确认，不自动重复提交密码。

1.0.13 / 14：针对用户反馈认证失败，修正 Android DOM 解析器兼容性（UTF-8 单次解码、预拒绝 DTD/实体、拒绝外部解析），区分 LOGIN、CAPTCHA、CAS、STORE、网络错误码，无敏感数据日志；自动加载认证页面、支持重新加载。1.0.12 CI 48494504334 成功，但失败阶段尚未取得，不能确认根因；学校实际账户端到端待验证。固定签名不变。

- 1.0.14 同版本修正：学校身份页与独立应用账户分离。账户仅预留 QQ 登录/独立账户，未接入时显示未登录；所有学校身份及选择归入学校统一身份认证。
- 未认证页只显示学校选择、学工号和密码的胶囊浮动标签输入框及认证按钮，按下认证才准备学校表单并提交普通账号密码登录。移除验证码输入和获取流程；若学校实际要求额外验证则停止并显示错误，不规避校方限制。不保存密码。
- 已认证页显示真实身份卡、更换学校、退出认证。更换学校先提示其他学校需要退出认证；实际选择不同已支持学校须确认后清理旧身份，取消及重新选择北邮均保留认证。当前仅北邮。退出只清本机学校凭据，独立账户不受影响。
- 版本仍 1.0.14 / 15，固定签名不变。上一轮 CI 48502804541 成功，新 CI 和真实认证、UI 测试待验证。

## 天津科技大学原生认证（实验）
- 原生 OkHttp + Compose，无 WebView、浏览器跳转、自动读取短信、第三方验证码服务或 TLS 例外。
- 登录协议参考 RoomGap cas-login.mjs (759fb76e825bb9f27738c243d67f32cf54631213, MIT)，手工输入短信二次认证，不跳过学校安全验证。
- 个人中心路径来自用户实测；同类 CAS 产品的 getUserConf 与 queryPersonalInfo 路径参考 your-szu-life / WUSTFoundation，TUST 响应结构尚未真实验证，必须由学校返回完整姓名及匹配学工号才保存身份。图片验证码若出现则提示尚不支持，不绕过。
- 仅访问 id.tust.edu.cn HTTPS；会话 cookie 内存保留，成功或取消后清理，密码不持久化。北邮移动教务不接受其他学校的身份。

### 1.0.25 二次认证补充
依据公开同类 CAS 实现的验证渠道映射，解析当前 reAuthType（隐藏字段或脚本声明），支持短信、企业微信、今日校园、邮箱、钉钉、WeLink 动态码和已绑定 OTP。仅使用学校声明的当前方式，无法识别则停止；天津科技大学真实返回类型仍需验证。错误码说明入口在学校认证页右上角。

### 1.0.26
TUST 二次认证提交真实验证码时按用户要求自动选择信任本设备（skipTmpReAuth=true）。参考同类 CAS 官方前端协议的开源实现： https://github.com/miaoliwen/cumt-lab-toolkit/blob/1eb838dcfd4d45beddd2054eace1d74c476405c4/aqzrui_login.py 。设备指纹使用本机不进入备份的随机种子与账号派生，密码、验证码、Cookie 不落盘；是否认可设备及其信任时限由学校决定，仍需真实身份校验。TUST 滨海、河西校区设置独立存储；尚未接入 TUST 地图、班车、教务业务数据。

### 1.0.27
首次安装默认未选择学校。旧版已有认证身份的用户保留原学校，已明确选择学校的用户不重置。校区选择只依赖学校，不要求认证。认证输入仅在设置界面存活期间按学校分开保留，不写入存储或系统状态；已提交密码和验证码仍清空。TUST-01：同身份域 HTTP 默认端口重定向仅转换为 HTTPS，绝不发出 HTTP 请求；验证码被学校接受后，遇到其他来源跳转就停止跟随，直接验证官方个人中心身份接口。真实跳转链仍待设备验证。

### 1.0.28+ 学校导航（1.1.9 起迁至「我的」标签）
自 1.1.9 起，学校选择、学校概览、统一身份认证与 BUPT 移动教务连接入口均位于「我的」标签页的独立学校管理流（`PersonalManagementNavigation`），不再置于设置页或设置搜索中。未选择时进入“选择学校”，已选时进入“学校”概览。首次选择和更换共用列表与固定按钮，草稿选择仅在点击确认后提交。更换已认证学校仍需确认退出认证；取消选择学校（切回「未选择」）退出学校管理并返回主页。认证页共用校徽标题，原有按学校隔离的内存表单草稿保留。
