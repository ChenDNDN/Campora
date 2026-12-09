package com.campus.assistant
internal fun imeSearchExpansion(bottom:Int,extent:Int):Float =
    if(extent<=0) 0f else (bottom.toFloat()/extent).coerceIn(0f,1f)
