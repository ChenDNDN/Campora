# 业务接口（实验接入）

## 1.2.7 通知接口

提醒只消费现有本地数据，无新增网络接口。使用 NotificationManager 与 AlarmManager。vivo / iQOO 通过 VivoReminder 添加 SuperX 日程模板参数，保留常规通知。Android 16 及以上请求实时更新，最终展示由系统决定。

移动教务客户端仅直连 `https://jwglweixin.bupt.edu.cn/bjyddx/`，禁止重定向、限制响应体、仅使用本人的账户。参考公开实现 [wts_py](https://github.com/xiewoc/wts_py) 的 classrooms.py、academic.py、schedule.py；独立 Kotlin 实现，尚未经过真实账号联网测试。

| 请求 | 方法 | 参数 |
|---|---|---|
| /login | POST | 表单 userNo, pwd |
| /currentTerm | POST | 当前学期 |
| /semesterList | POST | 学期列表 |
| /student/curriculum | POST | week=all 或周次 |
| /student/examinationArrangement | POST | semester |
| /student/termGPA | POST | semester, type=1 |
| /todayClassrooms | GET | campusId=01（西土城）/02（沙河） |

登录响应 code=1、data.token；查询使用 Token 请求头。当前版本（1.2.x）在校验通过的 BUPT 账户作用域下于内存中保留移动教务会话令牌与查询结果并投影至对应 BUPT 业务页，不写入本机备份或 Room 持久化数据库；退出登录、切换学校/账户或进程重启后清空，不与离线归档混显。真实接口字段和空数据语义仍待真机账号持续验证；不得将失败视为无记录。

课程作业属于教学云（`https://apiucloud.bupt.edu.cn`）。参照公开实现 `byrdocs/bupt-auth`（MIT）与 `Yokumii/bupt-api-collected`（Apache-2.0），自 **1.3.1** 起在 `cn.campora.app.school.bupt` 实现 `BuptUcloudClient` 与 `BuptUcloudRepository`：

| 请求 | 方法 | 参数 / 用途 |
|---|---|---|
| `/ykt-basics/oauth/token` | POST | `grant_type=third&ticket=ST-...` 或 `grant_type=refresh_token`，需通过构建变量 `CAMPUS_UCLOUD_CLIENT_ID` / `CAMPUS_UCLOUD_CLIENT_SECRET` 注入授权客户端 Basic 鉴权 |
| `/ykt-site/site/list/student/current` | GET | `size=999999&current=1&userId=<uid>&siteRoleCode=2`（当前学期课程列表） |
| `/ykt-site/work/student/list` | POST | JSON `{ siteId, current, size }`（按课程分页获取关联作业） |
| `/ykt-site/work/detail` | GET | `assignmentId=<id>`（按需加载作业正文、评语、得分与附件名） |

同步后的课程与作业按学号隔离并以 AndroidKeyStore AES-256-GCM 加密缓存在本机私有区（退出认证或切换学校彻底清空，不与离线备份混显）；未配置 `CAMPUS_UCLOUD_CLIENT_ID` 时诚实降级提示，并可通过 `BuptWebSessionBridge` + `BuptWebViewerPage`（注入已加密保存的 `auth.bupt.edu.cn` `CASTGC` Cookie）免密直达官方教学云作业页与校园通知页。

不得提交真实学号、密码、token、成绩或其他学生隐私；禁止绕过认证、访问控制和 TLS 校验。
