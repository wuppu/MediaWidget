package com.example.ytmwidget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import kotlin.math.*

internal object Wave {
    private val rear = intArrayOf(
        R.id.swell_00, R.id.swell_01, R.id.swell_02, R.id.swell_03, R.id.swell_04,
        R.id.swell_05, R.id.swell_06, R.id.swell_07, R.id.swell_08, R.id.swell_09,
        R.id.swell_10, R.id.swell_11, R.id.swell_12, R.id.swell_13, R.id.swell_14,
        R.id.swell_15, R.id.swell_16, R.id.swell_17, R.id.swell_18, R.id.swell_19,
        R.id.swell_20, R.id.swell_21, R.id.swell_22, R.id.swell_23, R.id.swell_24,
        R.id.swell_25, R.id.swell_26, R.id.swell_27, R.id.swell_28, R.id.swell_29,
        R.id.swell_30, R.id.swell_31, R.id.swell_32, R.id.swell_33, R.id.swell_34,
        R.id.swell_35, R.id.swell_36,
    )
    private val front = intArrayOf(
        R.id.wave_00, R.id.wave_01, R.id.wave_02, R.id.wave_03, R.id.wave_04,
        R.id.wave_05, R.id.wave_06, R.id.wave_07, R.id.wave_08, R.id.wave_09,
        R.id.wave_10, R.id.wave_11, R.id.wave_12, R.id.wave_13, R.id.wave_14,
        R.id.wave_15, R.id.wave_16, R.id.wave_17, R.id.wave_18, R.id.wave_19,
        R.id.wave_20, R.id.wave_21, R.id.wave_22, R.id.wave_23, R.id.wave_24,
        R.id.wave_25, R.id.wave_26, R.id.wave_27, R.id.wave_28, R.id.wave_29,
        R.id.wave_30, R.id.wave_31, R.id.wave_32, R.id.wave_33, R.id.wave_34,
        R.id.wave_35, R.id.wave_36, R.id.wave_37, R.id.wave_38, R.id.wave_39,
        R.id.wave_40, R.id.wave_41, R.id.wave_42,
    )
    private val ids = rear + front
    private const val W = 320
    private const val H = 12
    private val main = Handler(Looper.getMainLooper())
    private data class Key(val end:Int,val color:Int,val height:Int,val opacity:Int,val pixels:Int)
    private class State(val moving:Boolean, val key:Key, val gain:Float, val origin:Long)
    private val cache = android.util.LruCache<Key,Array<Bitmap>>(2)
    private val states = mutableMapOf<Int, State>()
    private var lastArt: Bitmap? = null
    private var lastColor = Color.WHITE

    fun clear(id: Int) {
        states.remove(id)?.let { main.removeCallbacksAndMessages(it) }
        if (states.isEmpty()) {lastArt = null; cache.evictAll()}
    }

    private fun tint(art: Bitmap?): Int {
        if (art == null || art.isRecycled) return Color.WHITE
        if (art === lastArt) return lastColor
        val sample = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val src = BitmapUtils.software(art) ?: return Color.WHITE
        Canvas(sample).drawBitmap(src, null, Rect(0,0,32,32), Paint(Paint.FILTER_BITMAP_FLAG))
        val bins = IntArray(512)
        var best = 0.0
        var result = Color.WHITE
        for (y in 0..31) for (x in 0..31) {
            val p = sample.getPixel(x,y)
            if (Color.alpha(p) < 128) continue
            val r = Color.red(p); val g = Color.green(p); val b = Color.blue(p)
            val hi = maxOf(r,g,b)
            val sat = hi - minOf(r,g,b)
            val n = ++bins[(r/32)*64+(g/32)*8+b/32]
            val score = n * (0.18 + sat/120.0) * (0.12 + hi/255.0).pow(2)
            if (score > best) {
                best = score
                result = if (sat < 12) Color.WHITE else
                    Color.rgb(85+170*r/hi,85+170*g/hi,85+170*b/hi)
            }
        }
        lastArt = art
        lastColor = result
        return result
    }

    // Gaussian over the played interval. Subtract its tails to meet the rail exactly.
    private val tail = exp(-3.125)
    // Different periods keep the silhouettes from reaching their first frame together.
    private val profile = Array(3) { layer ->
        val count = if (layer==2) front.size else rear.size
        Array(count) { j -> FloatArray(W+1) { x -> WaveMath.height(layer,x,j,count) } }
    }

    private fun envelope(end:Int):FloatArray = FloatArray(end+1) { x ->
        if (x == 0 || x == end) 0f else {
            val z = (x.toDouble()/end - .5)*5
            (((exp(-.5*z*z)-tail)/(1-tail))*min(1.0,end/40.0)).toFloat()
        }
    }

    private fun frame(key:Key,back:Int,top:Int,gain:Float,curve:FloatArray):Bitmap {
        // Single-channel masks keep 80 high-resolution frames within the widget budget.
        val mask=back<0 || top<0
        val rows=when(key.pixels){640 -> 44;512 -> 36;else -> 24}
        val bitmap = Bitmap.createBitmap(key.pixels,rows,
            if(mask) Bitmap.Config.ALPHA_8 else Bitmap.Config.ARGB_8888)
        if (key.end<2) return bitmap
        val canvas = Canvas(bitmap)
        canvas.scale(key.pixels.toFloat()/W,rows.toFloat()/H)
        canvas.clipRect(0f,0f,key.end.toFloat(),H.toFloat())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color=key.color }
        val path = Path()
        val scale = gain*key.height/100f
        for (layer in 0..2) {
            val index=if (layer==2) top else back
            if (index<0) continue
            path.reset()
            paint.style=Paint.Style.FILL
            paint.color=if(mask) Color.WHITE else key.color
            path.moveTo(0f,H.toFloat())
            paint.alpha = (when(layer){0 -> 100;1 -> 165;else -> 220})*key.opacity/100
            val heights=profile[layer][index]
            for (x in curve.indices) {
                val y=H-scale*curve[x]*heights[x]
                path.lineTo(x.toFloat(),y)
            }
            path.lineTo(key.end.toFloat(),H.toFloat())
            path.close()
            canvas.drawPath(path,paint)
        }
        return bitmap
    }

    fun isMoving(context:Context,id:Int,playing:Boolean):Boolean {
        if (!playing) return false
        val cfg=WidgetPrefs.waves(context,id)
        val power=context.getSystemService(android.os.PowerManager::class.java)
        return cfg.enabled && !(cfg.saver && power.isPowerSaveMode) && power.isInteractive
    }

    private fun contrast(color:Int, background:Bitmap):Int {
        var lum = 0f
        for (i in 1..9) lum += Color.luminance(background.getPixel(background.width*i/10,background.height*58/100))
        lum /= 9
        val target = if (lum > 0.18f) Color.BLACK else Color.WHITE
        var c = color
        repeat(8) {
            val l = Color.luminance(c)
            if ((max(l,lum)+.05f)/(min(l,lum)+.05f) >= 4.5f) return c
            c = mix(c,target,.18f)
        }
        return c
    }

    private fun mix(from:Int,to:Int,u:Float) =
        android.animation.ArgbEvaluator().evaluate(u,from,to) as Int

    fun progressOnly(id:Int,views:RemoteViews,fraction:Float) {
        rail(views,fraction,states[id]?.key?.color ?: Color.WHITE)
    }

    private fun rail(views:RemoteViews,fraction:Float,color:Int) {
        val image=Bitmap.createBitmap(1024,16,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(image)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color=0x40FFFFFF
        canvas.drawRoundRect(0f,0f,1024f,16f,8f,8f,paint)
        val end=1024f*fraction.coerceIn(0f,1f)
        paint.color=mix(color,Color.WHITE,.16f)
        // A floating-point edge keeps subpixel motion instead of snapping a clip rect.
        if(end>0f) canvas.drawRoundRect(0f,0f,end,16f,minOf(end/2,8f),8f,paint)
        views.setImageViewBitmap(R.id.pb_progress,image)
        views.setContentDescription(R.id.pb_progress,"재생 진행률 "+(fraction*100).toInt()+"%")
    }

    fun bind(context:Context,id:Int,views:RemoteViews,art:Bitmap?,background:Bitmap,
             fraction:Float,playing:Boolean,full:Boolean) {
        val cfg=WidgetPrefs.waves(context,id)
        val power=context.getSystemService(android.os.PowerManager::class.java)
        val reduced=cfg.saver && power.isPowerSaveMode
        val moving=views.layoutId==R.layout.widget_motion || views.layoutId==R.layout.alternate_motion
        val backMs=WaveMath.backMs(cfg.speed)
        val topMs=WaveMath.frontMs(cfg.speed)
        val color=if(cfg.autoColor) contrast(tint(art),background) else Color.WHITE
        val dm=context.resources.displayMetrics
        val remaining=6L*dm.widthPixels*dm.heightPixels-background.allocationByteCount-400000
        val pixels=when {
            remaining>=80*640*44 && dm.widthPixels>=900 -> 640
            remaining>=80*512*36 -> 512
            else -> 320
        }
        val key=Key((fraction*W).toInt().coerceIn(0,W),color,cfg.height,cfg.opacity,pixels)
        val gain=when {
            !cfg.enabled || key.end<2 -> 0f
            moving -> 1f
            playing || !cfg.hidePaused -> .6f
            else -> 0f
        }
        val old=states[id]
        rail(views,fraction,color)
        if(!full && old?.key==key && old.moving==moving && old.gain==gain) return
        if(old!=null) main.removeCallbacksAndMessages(old)
        val now=android.os.SystemClock.uptimeMillis()
        val origin=if(old?.moving==true) old.origin else now
        val state=State(moving,key,gain,origin)
        states[id]=state
        val transition=full && old!=null && key.end>=2 && !reduced && cfg.enabled &&
            (old.moving!=moving || old.key.color!=color) && power.isInteractive
        // No removeAllViews/addView or setDisplayedChild on progress updates.
        // Reapplying to the same layout preserves both launcher clocks.
        if(full && moving) {
            views.setInt(R.id.swell_loop,"setFlipInterval",backMs)
            views.setInt(R.id.wave_loop,"setFlipInterval",topMs)
        }
        val curve=envelope(key.end)
        if(moving) {
            val frames=cache.get(key) ?: Array(ids.size){ i ->
                if(i<rear.size) frame(key,i,-1,1f,curve)
                else frame(key,-1,i-rear.size,1f,curve)
            }.also {cache.put(key,it)}
            val bright=Color.luminance(color)>.45f
            val ink=mix(color,if(bright) Color.WHITE else Color.BLACK,.22f)
            ids.forEachIndexed { j,target ->
                views.setImageViewBitmap(target,frames[j])
                views.setInt(target,"setColorFilter",if(j<rear.size) color else ink)
            }
        }
        fun draw(v:RemoteViews,u:Float) {
            val finished=u>=1f
            val alpha=if(finished) gain else old!!.gain+(gain-old.gain)*u
            val shade=if(finished) color else mix(old!!.key.color,color,u)
            if(!finished || transition) {
                val controller=MediaControllerHolder.get()
                val duration=controller?.metadata?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION) ?: 0L
                val f=if(duration>0 && playing) WidgetUpdateService.estimatedPosition(controller?.playbackState,duration).toFloat()/duration else fraction
                rail(v,f,shade)
            }
            v.setViewVisibility(R.id.wave_host,if(moving && finished) View.VISIBLE else View.INVISIBLE)
            v.setImageViewBitmap(R.id.wave_fade,if(alpha<=0f || (moving && finished)) null
                else {
                    val elapsed=android.os.SystemClock.uptimeMillis()-origin
                    frame(key.copy(color=shade),((elapsed/backMs)%rear.size).toInt(),
                        ((elapsed/topMs)%front.size).toInt(),alpha,curve)
                })
        }
        draw(views,if(transition) 0f else 1f)
        if(!transition) return
        val app=context.applicationContext
        val start=android.os.SystemClock.uptimeMillis()
        val steps=if(old!!.key.color!=color) 12 else 9
        for(step in 1..steps) main.postAtTime({
            if(states[id] !== state) return@postAtTime
            val partial=RemoteViews(app.packageName,views.layoutId)
            draw(partial,(.5-.5*cos(PI*step/steps)).toFloat())
            AppWidgetManager.getInstance(app).partiallyUpdateAppWidget(id,partial)
        },state,start+step*66L)
    }
}
