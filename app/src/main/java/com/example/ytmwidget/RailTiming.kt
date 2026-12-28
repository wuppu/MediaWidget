package com.example.ytmwidget

internal object RailTiming {
    // Approximately half a source pixel between updates; long tracks need fewer calls.
    fun interval(duration:Long,speed:Float,saver:Boolean):Long {
        if(saver || duration<=0 || !speed.isFinite() || speed==0f) return 1000L
        return (duration/(2048.0*kotlin.math.abs(speed))).toLong().coerceIn(100L,1000L)
    }
}
