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

课程作业属于教学云。公开实现参考路径 /ykt-site/site/list/student/current、/ykt-site/work/student/list，详情接口线索 /ykt-site/work/detail 尚未验证。必须使用获学校授权的 OAuth 客户端及教学云用户标识，禁止借用第三方客户端密钥；暂保留官方教学云入口，不宣称已经同步作业。

不得提交真实学号、密码、token、成绩或其他学生隐私；禁止绕过认证、访问控制和 TLS 校验。
