package com.campus.assistant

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
