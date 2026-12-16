package cn.campora.app.motion

internal object PushDrawerMotion {
    const val fraction=.8f
    const val scrimAlpha=.20f
    const val darkScrimAlpha=.12f
    fun scrimAlpha(dark:Boolean)=if(dark) darkScrimAlpha else scrimAlpha
    fun drag(progress:Float,delta:Float,screenWidth:Float):Float =
        (progress+delta/(screenWidth*fraction).coerceAtLeast(1f)).coerceIn(0f,1f)
    fun shouldClose(progress:Float)=progress<.82f
}
