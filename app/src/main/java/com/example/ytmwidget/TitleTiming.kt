package com.example.ytmwidget

internal object TitleTiming {
    // The same travel speed as 1.7, with the idle portion removed from each cycle.
    val durationsMs=intArrayOf(21500, 27500, 33500, 40500, 48500, 58500, 70500, 85500, 103500, 125500, 151500, 182500, 221500, 267500, 322500, 392500, 477500, 577500)
    data class Plan(val index:Int,val spacingDp:Float)
    fun plan(textDp:Float, viewportDp:Float):Plan {
        val speed=minOf(15f,(textDp+40f)/21f).coerceAtLeast(5f)
        val travelMs=(textDp+viewportDp)/speed*1000f
        val i=durationsMs.indices.minByOrNull { kotlin.math.abs(durationsMs[it]-travelMs) } ?: 0
        // The next copy reaches the right edge as the previous copy clears the left.
        return Plan(i,viewportDp)
    }
}
