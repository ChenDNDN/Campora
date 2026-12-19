package cn.campora.app.navigation
import cn.campora.app.design.*

internal data class BusinessDestination(val route:String,val title:String,val keywords:String="",val url:String?=null)
internal data class BusinessGroup(val route:String,val title:String,val entries:List<BusinessDestination>)

internal object BusinessNavigation {
    val tabs=listOf(BusinessDestination("home","主页","首页"),BusinessDestination("schedule","日常","课表 课程表"),BusinessDestination("services","功能","全部功能"),BusinessDestination("my","我的","账户 个人"))
    val groups=listOf(
        BusinessGroup("learning","教务学习",listOf(
            BusinessDestination("schedule","课程表","课表"),BusinessDestination("grades","成绩查询","绩点 GPA"),BusinessDestination("exams","考试","考试安排"),BusinessDestination("assignments","作业","学校作业 待办"),
            BusinessDestination("rooms","空教室","空闲教室 自习 教室"),BusinessDestination("official_academic","本科教务系统","教务", "https://jwgl.bupt.edu.cn/"),
            BusinessDestination("official_cloud","教学云","ucloud","https://ucloud.bupt.edu.cn/")
        )),
        BusinessGroup("campus_life","校园生活",listOf(
            BusinessDestination("map","校园地图","校区 地点"),BusinessDestination("bus","班车","校际班车 校车 交通"),
            BusinessDestination("library","图书馆预约","图书馆","https://lib.bupt.edu.cn/"),BusinessDestination("dining","后勤与餐饮","食堂 后勤","https://hq.bupt.edu.cn/"),
            BusinessDestination("weather","校园天气","天气缓存"),BusinessDestination("notices","校园通知","公告")
        )),
        BusinessGroup("personal","个人中心",listOf(
            BusinessDestination("posts","失物招领与二手交易","失物 二手")
        ))
    )
    val entries=groups.flatMap { it.entries }.distinctBy { it.route }
    val destinations=(tabs+groups.map { BusinessDestination(it.route,it.title) }+entries).distinctBy { it.route }
    val titles=destinations.associate { it.route to it.title }+mapOf("settings" to "设置","schedule/detail" to "课程表","services/detail" to "全部服务","bupt_web/ucloud" to "教学云作业","bupt_web/ucloud_home" to "北邮教学云","bupt_web/notices" to "北邮校园通知")
    val shortcuts=listOf("grades","exams","assignments","rooms","map","bus","notices","personal")
    fun external(route:String):String?=entries.firstOrNull { it.route==route }?.url
    fun isTab(route:String)=tabs.any { it.route==route }
    fun isInternal(route:String)=route in setOf("schedule/detail","services/detail") || route.startsWith("course/") || route.startsWith("bupt_web/") || destinations.any { it.route==route && it.url==null }
}
