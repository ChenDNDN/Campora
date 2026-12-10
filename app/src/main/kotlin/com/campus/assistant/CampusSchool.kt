package com.campus.assistant

internal data class CampusSchool(val id:String,val name:String,val teachingCloudUrl:String,
    val campuses:List<Pair<String,String>> = emptyList())
internal object CampusSchools {
    val bupt=CampusSchool("bupt","北京邮电大学","https://ucloud.bupt.edu.cn/",
        listOf("shahe" to "沙河校区","xitucheng" to "西土城路校区"))
    val supported=listOf(bupt)
    fun find(id:String):CampusSchool?=supported.firstOrNull { it.id==id }
    fun resolve(id:String):CampusSchool=find(id)?:bupt
    fun availableCampuses(id:String,authenticated:Boolean):List<Pair<String,String>> =
        if(authenticated) find(id)?.campuses.orEmpty() else emptyList()
}
internal fun maskedSchoolId(value:String):String {
    if(value.isEmpty()) return "未认证"
    val visible=if(value.length>4) 4 else 0
    return value.take(visible)+"*".repeat(value.length-visible)
}

internal fun canSwitchSchool(current:String,target:String,authenticated:Boolean,confirmed:Boolean):Boolean =
    CampusSchools.find(target)!=null && (current==target || !authenticated || confirmed)
