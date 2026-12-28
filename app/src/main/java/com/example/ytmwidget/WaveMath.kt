package com.example.ytmwidget

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal object WaveMath {
    fun backMs(speed:Int) = when(speed) { 0 -> 58; 2 -> 29; else -> 39 }
    fun frontMs(speed:Int) = when(speed) { 0 -> 41; 2 -> 21; else -> 27 }

    // Integer temporal harmonics. Sample [0, 2π) without duplicating the end frame.
    fun height(layer:Int,x:Int,index:Int,count:Int):Float {
        val t=2*PI*index/count
        // All travelling components use k*x - w*t with positive k and w.
        val phase=x*.075 - t + 2*layer
        return (7.5 - 1.35*layer + 2.45*sin(phase) +
            1.25*sin(x*.1235 - t + layer) + .48*cos(x*.038 - t + layer)).toFloat()
    }
}
