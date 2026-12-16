package cn.campora.app.navigation
import cn.campora.app.school.*

internal sealed interface SchoolSelectionDestination {
    data object Home:SchoolSelectionDestination
    data class Management(val stack:List<String>):SchoolSelectionDestination
}

/** Management pages share the existing renderer, but not the Settings root. */
internal object PersonalManagementNavigation {
    fun isSchoolPage(page:String)=page in setOf("学校","选择学校","切换学校","统一身份认证","教务查询","认证错误码说明")
    fun section(route:String,schoolId:String):String? {
        val selected=CampusSchools.isSelected(schoolId)
        return when(route) {
            "settings" -> ""
            "settings/account" -> "账户与安全"
            "my/profile" -> "编辑资料"
            "settings/data" -> "数据管理"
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
        "账户" -> listOf("账户与安全")
        "学校","选择学校","账户与安全","编辑资料","统一身份认证","教务查询","数据管理" -> listOf(section)
        else -> listOf("")
    }
    fun afterSchoolSelection(origin:List<String>,target:String):SchoolSelectionDestination {
        val previous=origin.dropLast(1)
        if(target==CampusSchools.none.id) return SchoolSelectionDestination.Home
        return SchoolSelectionDestination.Management(previous.ifEmpty { listOf("学校") })
    }
}
