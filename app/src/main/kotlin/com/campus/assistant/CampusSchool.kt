package com.campus.assistant

internal data class CampusSchool(val id:String,val name:String,val teachingCloudUrl:String,
    val campuses:List<Pair<String,String>> = emptyList(),
    val firstPinyin:String="",val firstStrokes:Int=0) {
    val initial:Char get()=firstPinyin.firstOrNull()?.uppercaseChar() ?: '#'
}
internal object CampusSchools {
    val none=CampusSchool("none","未选择","")
    val bupt=CampusSchool("bupt","北京邮电大学","https://ucloud.bupt.edu.cn/",
        listOf("shahe" to "沙河校区","xitucheng" to "西土城路校区"),"bei",5)
    val tust=CampusSchool("tust","天津科技大学","",
        listOf("tust_binhai" to "滨海校区","tust_hexi" to "河西校区"),"tian",4)
    fun sorted(schools:List<CampusSchool>)=schools.sortedWith(compareBy<CampusSchool>(
        {it.initial},{it.firstPinyin},{it.firstStrokes},{it.name}))
    val supported=sorted(listOf(bupt,tust))
    val groups=supported.groupBy { it.initial }.toSortedMap()
    fun find(id:String):CampusSchool?=if(id==none.id) none else supported.firstOrNull { it.id==id }
    fun resolve(id:String):CampusSchool=find(id)?:none
    fun isSelected(id:String):Boolean=supported.any { it.id==id }
    fun selectedCampus(school:CampusSchool,saved:String):String =
        saved.takeIf { id -> school.campuses.any { it.first==id } }.orEmpty()
    fun availableCampuses(id:String):List<Pair<String,String>> =
        find(id)?.campuses.orEmpty()
}
internal fun maskedSchoolId(value:String):String {
    if(value.isEmpty()) return "未认证"
    val visible=if(value.length>4) 4 else 0
    return value.take(visible)+"*".repeat(value.length-visible)
}

internal fun canSwitchSchool(current:String,target:String,authenticated:Boolean,confirmed:Boolean):Boolean =
    CampusSchools.find(target)!=null && (current==target || !authenticated || confirmed)
