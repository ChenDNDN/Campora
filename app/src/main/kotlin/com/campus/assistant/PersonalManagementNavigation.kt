package com.campus.assistant

/** Management pages share the existing renderer, but not the Settings root. */
internal object PersonalManagementNavigation {
    fun isSchoolPage(page:String)=page in setOf("学校","选择学校","切换学校","统一身份认证","教务查询","认证错误码说明")
    fun section(route:String,schoolId:String):String? {
        val selected=CampusSchools.isSelected(schoolId)
        return when(route) {
            "settings" -> ""
            "settings/account" -> "账户"
            "my/school" -> if(selected) "学校" else "选择学校"
            "my/auth" -> if(selected) "统一身份认证" else "选择学校"
            "my/academic" -> when {
                schoolId=="bupt" -> "教务查询"
                selected -> "学校"
                else -> "选择学校"
            }
            else -> null
        }
    }
    fun initialStack(section:String):List<String> = when(section) {
        "统一身份认证","教务查询" -> listOf("学校",section)
        "学校","选择学校","账户" -> listOf(section)
        else -> listOf("")
    }
    fun afterSchoolSelection(origin:List<String>,target:String):List<String> {
        val previous=origin.dropLast(1)
        return when {
            !CampusSchools.isSelected(target) -> listOf("选择学校")
            previous.lastOrNull()=="统一身份认证" -> previous
            else -> listOf("学校")
        }
    }
}
