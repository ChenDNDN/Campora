# 北邮统一身份认证接入（实验）
官方说明：https://welcome.bupt.edu.cn/info/1003/1148.htm
协议：https://apereo.github.io/cas/development/protocol/CAS-Protocol-Specification.html
字段参考（非学校官方应用接入授权）：https://github.com/byrdocs/bupt-auth
## 启用条件
1. 向学校数智化部申请 Campus Assistant 自有 HTTPS service：https://<自有域名>/campus-assistant/cas，并确认允许随机 state 查询参数、serviceValidate 和 uid/employeeNumber/name 属性返回。不得借用其他服务的注册身份。
2. 自有域名发布 /.well-known/assetlinks.json，声明 delegate_permission/common.handle_all_urls、com.campus.assistant 和现有正式签名证书 SHA-256：34:84:78:CD:47:77:74:CC:93:35:11:EA:F1:85:D7:DA:D6:98:FD:D5:C6:D8:76:2B:96:0E:AE:FA:3C:FB:41:D4。未安装应用时回调网页只显示打开应用的说明，不记录查询串或票据。
3. 构建环境设置 CAMPUS_CAS_HOST 为获批域名（不含 scheme/path）。默认保留 campus-assistant.invalid 且 UI 禁用认证。
4. 用本人学校账户在真机完成登录、多因素认证、回调、XML 属性验证、进程重启、重新校验、取消、错误票据、登出和切换账户测试。检查 Android App Links 验证状态。
## 状态
浏览器保留自己的学校 SSO Cookie；应用不读取。CAS service ticket 单次验证，不是持久会话 token。应用 Keystore 加密保存最近校验身份、时间；本地状态不声称在线有效。学校过期后再次校验需要重新登录。清除本机身份不注销学校浏览器的其他会话。未来需学校授权接口或应用后端才能有可刷新在线会话。

GitHub Actions 正式构建可通过仓库 Settings → Secrets and variables → Actions → Variables 新建 CAMPUS_CAS_HOST（仅在获批域名及 App Links 配置完成后）。
