package cn.campora.app.motion

/** Reveal only after several distinct, regularly arriving camera frames. */
internal class PreviewStability(
    private val minimumFrames:Int=6,
    private val minimumSpanMs:Long=150,
    private val maximumGapMs:Long=160
) {
    private var lastTimestamp=0L
    private var firstAt=0L
    private var lastAt=0L
    private var count=0
    fun observe(timestamp:Long,nowMs:Long):Boolean {
        if(timestamp<=0L || timestamp==lastTimestamp) return false
        if(count==0 || timestamp<lastTimestamp || nowMs-lastAt>maximumGapMs) {
            count=1;firstAt=nowMs
        } else count++
        lastTimestamp=timestamp;lastAt=nowMs
        return count>=minimumFrames && nowMs-firstAt>=minimumSpanMs
    }
}

/** The decoder already runs behind the cover. A slow but updating camera must
 * not restart the fast path forever. A few drivers expose no texture timestamp;
 * in that case defer to the active preview after a bounded warm-up. */
internal class PreviewReveal(
    private val fastMinimumFrames:Int=6,
    private val fastMinimumSpanMs:Long=150
) {
    private var fast=PreviewStability(minimumFrames=fastMinimumFrames,minimumSpanMs=fastMinimumSpanMs,maximumGapMs=110)
    private var slow=PreviewStability(minimumFrames=fastMinimumFrames,minimumSpanMs=500,maximumGapMs=500)
    private var activeSince:Long?=null
    private var reportedFrame=false

    fun observe(timestamp:Long,nowMs:Long,previewActive:Boolean):Boolean {
        if(!previewActive) {
            if(activeSince!=null) {
                fast=PreviewStability(minimumFrames=fastMinimumFrames,minimumSpanMs=fastMinimumSpanMs,maximumGapMs=110)
                slow=PreviewStability(minimumFrames=fastMinimumFrames,minimumSpanMs=500,maximumGapMs=500)
                activeSince=null
                reportedFrame=false
            }
            return false
        }
        val start=activeSince ?: nowMs.also { activeSince=it }
        if(timestamp>0L) reportedFrame=true
        if(!reportedFrame) return nowMs-start>=1500L
        return fast.observe(timestamp,nowMs) || slow.observe(timestamp,nowMs)
    }

    companion object {
        fun fastScanner()=PreviewReveal(fastMinimumFrames=3,fastMinimumSpanMs=55)
    }
}
