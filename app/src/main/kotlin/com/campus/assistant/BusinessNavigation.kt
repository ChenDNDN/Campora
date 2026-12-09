package com.campus.assistant

internal data class BusinessDestination(val route:String,val title:String,val keywords:String="",val url:String?=null)
internal data class BusinessGroup(val route:String,val title:String,val entries:List<BusinessDestination>)

internal object BusinessNavigation {
    val tabs=listOf(BusinessDestination("home","主页","首页"),BusinessDestination("schedule","课程表","课表"),BusinessDestination("services","更多","全部功能"))
    val groups=listOf(
        BusinessGroup("learning","教务学习",listOf(
            tabs[1],BusinessDestination("grades","成绩查询","绩点 GPA"),BusinessDestination("exams","考试安排","考试"),BusinessDestination("assignments","学校作业","待办 作业"),
            BusinessDestination("rooms","空闲教室","自习 教室"),BusinessDestination("official_academic","本科教务系统","教务", "https://jwgl.bupt.edu.cn/"),
            BusinessDestination("official_cloud","教学云","ucloud","https://ucloud.bupt.edu.cn/")
        )),
        BusinessGroup("campus_life","校园生活",listOf(
            BusinessDestination("map","校园地图","校区 地点"),BusinessDestination("bus","校际班车","校车 交通"),
            BusinessDestination("library","图书馆预约","图书馆","https://lib.bupt.edu.cn/"),BusinessDestination("dining","后勤与餐饮","食堂 后勤","https://hq.bupt.edu.cn/"),
            BusinessDestination("weather","校园天气","天气缓存"),BusinessDestination("notices","校园通知","公告")
        )),
        BusinessGroup("personal","个人中心",listOf(
            BusinessDestination("tasks","个人任务","待办"),BusinessDestination("materials","学习资料","资料"),BusinessDestination("reservations","自习计划","预约"),
            BusinessDestination("posts","失物招领与二手交易","失物 二手")
        ))
    )
    val entries=groups.flatMap { it.entries }.distinctBy { it.route }
    val destinations=(tabs+groups.map { BusinessDestination(it.route,it.title) }+entries).distinctBy { it.route }
    val titles=destinations.associate { it.route to it.title }+mapOf("settings" to "设置","search" to "搜索功能")
    val shortcuts=listOf("grades","exams","assignments","rooms","map","bus","notices","personal")
    val drawerGroups=listOf("教务学习" to shortcuts.take(4),"校园生活" to listOf("map","bus","notices"),"个人中心" to listOf("personal"))
    fun search(query:String):List<BusinessDestination> {
        val words=query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return destinations.filter { d ->
            val group=groups.firstOrNull { it.entries.any { e -> e.route==d.route } }?.title.orEmpty()
            words.all { (d.title+" "+d.keywords+" "+group).contains(it,true) }
        }
    }
    fun external(route:String):String?=entries.firstOrNull { it.route==route }?.url
    fun isTab(route:String)=tabs.any { it.route==route }
    fun isInternal(route:String)=route=="search" || route.startsWith("course/") || destinations.any { it.route==route && it.url==null }
}
