package com.example.ytmwidget

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlin.math.*

class WavePreview(c:Context,attrs:AttributeSet):View(c,attrs) {
    var options=WidgetPrefs.Waves()
    var readConfig:(()->WidgetPrefs.Waves)?=null
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val d=resources.displayMetrics.density
    private val start=android.os.SystemClock.uptimeMillis()
    override fun onDraw(canvas:Canvas) {
        super.onDraw(canvas)
        val cfg=readConfig?.invoke() ?: options
        val y=height*.72f
        val end=width*.75f
        val t=android.os.SystemClock.uptimeMillis()-start
        val color=if(cfg.autoColor) 0xFF5CF0D3.toInt() else Color.WHITE
        if(cfg.enabled) for(layer in 0..2){
            val count=if(layer==2) 43 else 37
            val ms=if(layer==2) WaveMath.frontMs(cfg.speed) else WaveMath.backMs(cfg.speed)
            val index=((t/ms)%count).toInt()
            path.reset()
            path.moveTo(0f,y)
            for(x in 0..240) {
                val z=(x/240.0-.5)*5
                val envelope=(exp(-.5*z*z)-exp(-3.125))/(1-exp(-3.125))
                val h=WaveMath.height(layer,x,index,count)*d*1.85f*cfg.height/100
                path.lineTo(x*end/240,y-h*envelope.toFloat())
            }
            path.close()
            ink.color=if(layer==2) color else if(cfg.autoColor) 0xFFB3A1FF.toInt() else Color.WHITE
            ink.alpha=(if(layer==2) 245 else 132)*cfg.opacity/100
            canvas.drawPath(path,ink)
        }
        ink.color=0x48FFFFFF
        canvas.drawRoundRect(0f,y,width.toFloat(),y+4*d,2*d,2*d,ink)
        ink.color=color
        canvas.drawRoundRect(0f,y,end,y+4*d,2*d,2*d,ink)
        if(cfg.enabled && isShown) postInvalidateDelayed(27L)
    }
}
