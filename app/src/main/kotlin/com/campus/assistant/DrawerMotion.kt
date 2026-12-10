package com.campus.assistant

internal object DrawerMotion {
    // Narrow steps at the sharp end avoid ghosting on slow finger movement.
    val blurStops=listOf(0f,.035f,.07f,.12f,.18f,.25f,.34f,.44f,.56f,.70f,.85f,1f)
    data class Blend(val lower:Int,val upper:Int,val fraction:Float)
    data class Foreground(val opacity:Float,val slide:Float,val blur:Float,
        val footerOpacity:Float,val footerBlur:Float)
    private fun range(p:Float,start:Float,end:Float)=((p-start)/(end-start)).coerceIn(0f,1f)
    private fun smooth(t:Float)=t*t*(3f-2f*t)
    fun backdrop(p:Float):Float {
        val t=p.coerceIn(0f,1f)
        return if(t<.6f) t*1.3f else .78f+.22f*range(t,.6f,1f)
    }
    fun foreground(p:Float):Foreground {
        val incoming=range(p,.34f,1f)
        val resolve=smooth(range(p,.48f,1f))
        val footer=smooth(range(p,.48f,.9f))
        return Foreground(smooth(incoming),1f-incoming,1f-resolve,footer,1f-resolve)
    }
    fun blurBlend(p:Float):Blend {
        val value=p.coerceIn(0f,1f)
        val hi=blurStops.indexOfFirst { it>=value }.coerceAtLeast(0)
        if(hi==0) return Blend(0,0,0f)
        val lo=hi-1
        return Blend(lo,hi,range(value,blurStops[lo],blurStops[hi]))
    }
}
