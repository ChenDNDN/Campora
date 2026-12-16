# 业务接口契约（客户端视角）

本文件仅记录 Campora Android 客户端直接调用的公开接口契约与本地数据边界。后端服务端实现与管理后台位于独立私有仓库，不在此公开。

## 1. Campora Cloud 公开客户端契约（`https://api.campora.cn`）

客户端通过 `CamporaCloudApi.kt` 消费以下公开 HTTPS 能力（不含管理员接口）：

- **Campora ID 账户认证**：邮箱 + 密码注册/登录、QQ OpenID 验签同步、双向绑定与安全解绑（至少保留一种登录方式）、修改密码、设备会话查看与吊销、注销云端账户。
- **个人资料同步**：修改昵称、自定义头像上传/恢复 QQ 头像/清除头像。
- **应用元数据**：启动静默与「关于」页手动版本更新检查（版本号、最低支持版本、更新日志与下载地址）、首页活跃公告拉取（支持级别色点、置顶与本地折叠关闭）。

安全约束：所有云端请求强制 `https://` 且不携带 URL `userInfo`；本机 Token 与敏感会话信息仅存私有区加密存储，退出或注销时即时清理。

## 2. 本地提醒与通知接口

提醒仅消费本机已有数据，无额外远程推送接口。基于 `NotificationManager` 与 `AlarmManager` 调度；vivo / iQOO 设备通过 `VivoReminder` 附加 SuperX 日程模板参数，同时保留常规通知。Android 16 及以上请求实时更新，最终呈现由系统决定。

## 3. 北京邮电大学（BUPT）实验性业务接口

### 移动教务（`https://jwglweixin.bupt.edu.cn/bjyddx/`）

禁止自动重定向、限制响应体大小、仅使用本人账户。参考公开实现 [wts_py](https://github.com/xiewoc/wts_py) 独立以 Kotlin 实现：

| 请求 | 方法 | 参数 |
|---|---|---|
| `/login` | POST | 表单 `userNo`, `pwd` |
| `/currentTerm` | POST | 当前学期 |
| `/semesterList` | POST | 学期列表 |
| `/student/curriculum` | POST | `week=all` 或周次 |
| `/student/examinationArrangement` | POST | `semester` |
| `/student/termGPA` | POST | `semester`, `type=1` |
| `/todayClassrooms` | GET | `campusId=01`（西土城）/`02`（沙河） |

登录响应 `code=1`、`data.token`；查询使用 `Token` 请求头。会话令牌与完整在线查询结果仅保留在当前校验通过的 BUPT 账户内存作用域中，不写入本机备份；退出登录、切换学校/账户或进程重启后清空。

### 教学云（`https://apiucloud.bupt.edu.cn`）

参照公开实现 `byrdocs/bupt-auth`（MIT）与 `Yokumii/bupt-api-collected`（Apache-2.0），在 `cn.campora.app.school.bupt` 中通过 `BuptUcloudClient` 与 `BuptUcloudRepository` 实现：

| 请求 | 方法 | 参数 / 用途 |
|---|---|---|
| `/ykt-basics/oauth/token` | POST | `grant_type=third&ticket=ST-...` 或 `grant_type=refresh_token`，通过构建变量 `CAMPUS_UCLOUD_CLIENT_ID` / `CAMPUS_UCLOUD_CLIENT_SECRET` 注入客户端鉴权 |
| `/ykt-site/site/list/student/current` | GET | `size=999999&current=1&userId=<uid>&siteRoleCode=2`（当前学期课程列表） |
| `/ykt-site/work/student/list` | POST | JSON `{ siteId, current, size }`（按课程分页获取作业） |
| `/ykt-site/work/detail` | GET | `assignmentId=<id>`（按需加载作业正文、评语、得分与附件名） |

同步后的课程与作业按学号隔离，并以 AndroidKeyStore AES-256-GCM 加密缓存在本机私有区（退出认证或切换学校彻底清空）。未配置 `CAMPUS_UCLOUD_CLIENT_ID` 时诚实降级提示，并可通过 `BuptWebSessionBridge` + `BuptWebViewerPage`（注入加密保存的 `auth.bupt.edu.cn` `CASTGC` Cookie）免密直达官方教学云作业页与校园通知页。

---

**安全红线**：不得提交真实学号、密码、Token、Cookie、成绩或其他用户隐私；禁止绕过认证、访问控制与 TLS 校验。
