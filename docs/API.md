# 业务接口

当前应用**没有实现任何实时网络接口**。以下仅为从原版 APK 字符串分析得到的线索（不是已验证的 API 契约），尚未接入：

- 主机：`auth.bupt.edu.cn`、`jwglweixin.bupt.edu.cn`、`ucloud.bupt.edu.cn`、`apiucloud.bupt.edu.cn`、`appucloud.bupt.edu.cn`
- 路径：`/bjyddx/login`、`/bjyddx/semesterList`、`/bjyddx/student/curriculum?week=`、`/bjyddx/student/examinationArrangement`、`/bjyddx/student/termGPA`、`/bjyddx/todayClassrooms?campusId=`、`/ykt-basics/oauth/token`、`/ykt-site/work/student/list`、`/ykt-site/work/detail?`

请求方法、参数、会话与错误结构均未确认。接入时不得绕过认证与访问控制，不得硬编码凭据。
