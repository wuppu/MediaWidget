package com.example.ytmwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.SystemClock
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews

enum class WidgetSize { COMPACT, MEDIUM, FULL }

object WidgetUpdateService {

    const val ACTION_PLAY_PAUSE = "com.example.ytmwidget.PLAY_PAUSE"
    const val ACTION_NEXT = "com.example.ytmwidget.NEXT"
    const val ACTION_PREV = "com.example.ytmwidget.PREV"
    const val ACTION_SHUFFLE = "com.example.ytmwidget.SHUFFLE"
    // 박스 배경(앨범아트 없을 때/스크림 바탕) 색
    private val BOX_COLOR = 0xFF1E1E1E.toInt()

    // 박스 가로:세로 비율 (1200:525)
    private const val BOX_ASPECT = 1200f / 525f

    // 처리된 박스 비트맵 캐시: 1초 간격 진행바 갱신마다 비트맵을 다시 만들지 않도록 함
    private var cachedArtKey: String? = null
    private var cachedArtBitmap: Bitmap? = null

    private data class Track(val duration:Long, val art:Bitmap?, val background:Bitmap, val layout:Int, var lastWave:Long, var second:Long, var lastPos:Long)
    private val tracks = mutableMapOf<Int, Track>()
    private data class TitleState(val layout:Int,val width:Int,val text:String,val scale:Float)
    private val shownTitles=mutableMapOf<Int,TitleState>()
    fun forget(id:Int) { shownTitles.remove(id); tracks.remove(id); Wave.clear(id) }
    fun tick(context:Context):Long {
        if (tracks.isEmpty()) return 0
        val state=MediaControllerHolder.get()?.playbackState ?: return 0
        if(state.state!=PlaybackState.STATE_PLAYING) return 0
        val manager=AppWidgetManager.getInstance(context)
        val now=SystemClock.uptimeMillis()
        val saver=context.getSystemService(android.os.PowerManager::class.java).isPowerSaveMode
        var delay=1000L
        for ((id,track) in tracks.toMap()) {
            val position=estimatedPosition(state,track.duration)
            delay=minOf(delay,RailTiming.interval(track.duration,state.playbackSpeed,saver))
            if(position==track.lastPos) continue
            val views=RemoteViews(context.packageName,track.layout)
            val second=position/1000
            if(second!=track.second) {
                views.setTextViewText(R.id.tv_position,formatTime(position))
                track.second=second
            }
            val fraction=(position.toDouble()/track.duration).toFloat()
            if(now-track.lastWave>=950 || position==track.duration ||
                kotlin.math.abs(position-track.lastPos)>1500 || position<track.lastPos) {
                Wave.bind(context,id,views,track.art,track.background,fraction,true,false)
                track.lastWave=now
            } else Wave.progressOnly(id,views,fraction)
            track.lastPos=position
            manager.partiallyUpdateAppWidget(id,views)
        }
        return delay
    }

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, MediaWidgetProvider::class.java)
        )
        tracks.keys.filter { it !in ids }.forEach { forget(it) }
        ids.forEach { updateWidget(context, it) }
    }

    fun updateWidget(context: Context, appWidgetId: Int) {
        val manager = AppWidgetManager.getInstance(context)
        val options: Bundle = manager.getAppWidgetOptions(appWidgetId)

        val size = resolveSize(context, appWidgetId, options)
        val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val controller=MediaControllerHolder.get()
        val metadata=controller?.metadata
        val title=metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: context.getString(R.string.nothing_playing)
        val width=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,0)
        val scale=context.resources.configuration.fontScale
        val previous=shownTitles[appWidgetId]
        // Fresh layout only for a new title or new geometry. Re-applying progress
        // never calls startAnimation or setDisplayedChild on the title.
        val changed=previous!=null && (previous.text!=title || previous.width!=width || previous.scale!=scale)
        val alternate=(previous!=null && previous.layout in alternateLayouts.values) != changed
        val views=build(context,appWidgetId,size,heightDp,alternate,controller,metadata)
        val state=TitleState(views.layoutId,width,title,scale)
        if (shownTitles[appWidgetId]==state) {
            manager.partiallyUpdateAppWidget(appWidgetId,views)
        } else {
            bindTitle(context,views,size,state.width,title)
            manager.updateAppWidget(appWidgetId,views)
            shownTitles[appWidgetId]=state
        }
    }

    fun resolveSize(context: Context, appWidgetId: Int, options: Bundle): WidgetSize {
        when (WidgetPrefs.forcedSize(context, appWidgetId)) {
            WidgetPrefs.SIZE_COMPACT -> return WidgetSize.COMPACT
            WidgetPrefs.SIZE_MEDIUM -> return WidgetSize.MEDIUM
            WidgetPrefs.SIZE_FULL -> return WidgetSize.FULL
        }

        val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)

        return when {
            h == 0 && w == 0 -> WidgetSize.FULL
            h < 70 || w < 180 -> WidgetSize.COMPACT
            h < 110 -> WidgetSize.MEDIUM
            else -> WidgetSize.FULL
        }
    }

    private fun layoutFor(size: WidgetSize) = when (size) {
        WidgetSize.COMPACT -> R.layout.widget_compact
        WidgetSize.MEDIUM -> R.layout.widget_medium
        WidgetSize.FULL -> R.layout.widget_full
    }

    // 이 높이(dp) 미만이면 FULL이라도 진행바를 숨기고 컨트롤만 남김 (예: 4x1)
    private const val PROGRESS_MIN_HEIGHT_DP = 150

    private val alternateLayouts=mapOf(
        R.layout.widget_motion to R.layout.alternate_motion,
        R.layout.widget_full to R.layout.alternate_full,
        R.layout.widget_medium to R.layout.alternate_medium,
        R.layout.widget_compact to R.layout.alternate_compact
    )

    private fun build(
        context: Context,
        appWidgetId: Int,
        size: WidgetSize,
        heightDp:Int,alternate:Boolean,
        controller:android.media.session.MediaController?,metadata:MediaMetadata?
    ): RemoteViews {
        val state = controller?.playbackState

        val showProgress = size == WidgetSize.FULL &&
            (heightDp == 0 || heightDp >= PROGRESS_MIN_HEIGHT_DP)

        val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val playing = duration > 0 && state?.state == PlaybackState.STATE_PLAYING
        val baseLayout = if (showProgress && Wave.isMoving(context,appWidgetId,playing))
            R.layout.widget_motion else layoutFor(size)
        val layout=if(alternate) alternateLayouts.getValue(baseLayout) else baseLayout
        val views = RemoteViews(context.packageName,layout)
        val background = applyBackground(context, views, appWidgetId, metadata)
        val position = estimatedPosition(state,duration)
        bindMetadata(context, views, size, metadata, state, controller, showProgress,
            duration, position)
        if (showProgress) {
            val cover = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            if (duration > 0) tracks[appWidgetId] = Track(duration,cover,background,layout,SystemClock.uptimeMillis(),position/1000,position)
            else tracks.remove(appWidgetId)
            Wave.bind(context,appWidgetId,views,cover,background,
                if (duration > 0) (position.toDouble()/duration).toFloat() else 0f,
                playing,true)
        } else { tracks.remove(appWidgetId); Wave.clear(appWidgetId) }
        bindActions(context, views, appWidgetId, size)

        return views
    }

    private fun applyBackground(
        context: Context,
        views: RemoteViews,
        appWidgetId: Int,
        metadata: MediaMetadata?
    ): Bitmap {
        val scrim = WidgetPrefs.scrimOpacity(context, appWidgetId)
        val widgetOpacity = WidgetPrefs.artOpacity(context, appWidgetId) // 위젯(배경) 투명도로 사용
        val showArt = WidgetPrefs.showArt(context, appWidgetId)

        // 스크림은 합성 비트맵에 포함되므로 별도 오버레이는 투명 처리
        views.setInt(R.id.v_scrim, "setBackgroundColor", Color.TRANSPARENT)

        val art: Bitmap? = if (showArt) {
            metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        } else null

        val scrimAlpha = scrim.coerceIn(0, 100) * 255 / 100
        // 정사각형 앨범아트는 기존대로(zoom 없음), 좌우로 긴 이미지(유튜브 썸네일 등)만 확대
        val zoom = if (art != null && art.width.toFloat() / art.height > 1.2f) 1.6f else 1f

        // 원본 앨범아트 가로 해상도를 그대로 사용(메모리 안전 위해 800~1440로 제한) → 화질 손실 최소화
        val metrics = context.resources.displayMetrics
        val targetW = (art?.width ?: 800).coerceIn(540, 1080)
            .coerceAtMost(metrics.widthPixels.coerceAtLeast(360))
        val targetH = (targetW / BOX_ASPECT).toInt()
        val cornerPx = targetW * 0.0625f

        val key = "${System.identityHashCode(art)}_${art?.generationId}_${targetW}_${scrim}_${widgetOpacity}_$showArt"
        val processed = cachedArtBitmap?.takeIf { key == cachedArtKey } ?: run {
            // 박스(어두운 배경+앨범아트+스크림)를 합성하고 전체에 위젯 투명도 적용 → 배경만 투명, 글자/버튼은 위에 별도로 그려져 선명
            val result = BitmapUtils.composeBox(
                art = BitmapUtils.software(art),
                targetW = targetW,
                targetH = targetH,
                boxColor = BOX_COLOR,
                scrimAlpha255 = scrimAlpha,
                zoom = zoom,
                cornerRadiusPx = cornerPx,
                overallAlphaPercent = widgetOpacity
            )
            cachedArtKey = key
            cachedArtBitmap = result
            result
        }

        views.setViewVisibility(R.id.iv_album_art, View.VISIBLE)
        views.setImageViewBitmap(R.id.iv_album_art, processed)
        return processed
    }

    private fun bindTitle(context:Context,views:RemoteViews,size:WidgetSize,widthDp:Int,raw:String) {
        val title=raw.replace('\n',' ').replace('\r',' ').trim()
        val dm=context.resources.displayMetrics
        val (space,sp)=when(size) {
            WidgetSize.COMPACT -> 62 to 13f
            WidgetSize.MEDIUM -> 28 to 15f
            WidgetSize.FULL -> 52 to 20f
        }
        val paint=android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize=android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,sp,dm)
            typeface=android.graphics.Typeface.DEFAULT_BOLD
        }
        val available=((if(widthDp>0) widthDp else 300)-space).coerceAtLeast(1)*dm.density
        val measured=paint.measureText(title)
        val scroll=measured>available
        views.setContentDescription(R.id.tv_title,title)
        views.setTextViewText(R.id.title_fixed,if(scroll) "" else title)
        views.setViewVisibility(R.id.title_fixed,if(scroll) View.GONE else View.VISIBLE)
        val plan=TitleTiming.plan(measured/dm.density,available/dm.density)
        for (index in titleLoops.indices) {
            val active=scroll && index==plan.index
            views.setViewVisibility(titleLoops[index],if(active) View.VISIBLE else View.GONE)
            if (!active) continue
            val gap=Math.round(plan.spacingDp*dm.density)
            for(strip in intArrayOf(titleStrips[index],titleCopies[index])) {
                views.setTextViewText(strip,title)
                views.setTextViewTextSize(strip,android.util.TypedValue.COMPLEX_UNIT_SP,sp)
                views.setViewPadding(strip,0,0,gap,0)
            }
        }
    }
    private val titleCopies=intArrayOf(R.id.title_next_24, R.id.title_next_30, R.id.title_next_36, R.id.title_next_43, R.id.title_next_51, R.id.title_next_61, R.id.title_next_73, R.id.title_next_88, R.id.title_next_106, R.id.title_next_128, R.id.title_next_154, R.id.title_next_185, R.id.title_next_224, R.id.title_next_270, R.id.title_next_325, R.id.title_next_395, R.id.title_next_480, R.id.title_next_580)
    private val titleLoops=intArrayOf(R.id.title_loop_24, R.id.title_loop_30, R.id.title_loop_36, R.id.title_loop_43, R.id.title_loop_51, R.id.title_loop_61, R.id.title_loop_73, R.id.title_loop_88, R.id.title_loop_106, R.id.title_loop_128, R.id.title_loop_154, R.id.title_loop_185, R.id.title_loop_224, R.id.title_loop_270, R.id.title_loop_325, R.id.title_loop_395, R.id.title_loop_480, R.id.title_loop_580)
    private val titleStrips=intArrayOf(R.id.title_strip_24, R.id.title_strip_30, R.id.title_strip_36, R.id.title_strip_43, R.id.title_strip_51, R.id.title_strip_61, R.id.title_strip_73, R.id.title_strip_88, R.id.title_strip_106, R.id.title_strip_128, R.id.title_strip_154, R.id.title_strip_185, R.id.title_strip_224, R.id.title_strip_270, R.id.title_strip_325, R.id.title_strip_395, R.id.title_strip_480, R.id.title_strip_580)

    private fun bindMetadata(
        context: Context,
        views: RemoteViews,
        size: WidgetSize,
        metadata: MediaMetadata?,
        state: PlaybackState?,
        controller: android.media.session.MediaController?,
        showProgress: Boolean,
        duration: Long,
        position: Long
    ) {
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""


        if (size != WidgetSize.COMPACT) {
            views.setTextViewText(R.id.tv_artist, artist)
            views.setViewVisibility(
                R.id.tv_artist,
                if (artist.isBlank()) View.GONE else View.VISIBLE
            )
        }

        val isPlaying = state?.state == PlaybackState.STATE_PLAYING
        views.setImageViewResource(
            R.id.btn_play_pause,
            if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        )
        views.setContentDescription(
            R.id.btn_play_pause,
            context.getString(if (isPlaying) R.string.pause else R.string.play)
        )

        if (size == WidgetSize.FULL) {
            // 박스 상단에 현재 오디오 출력 장치 표시
            val device = outputDeviceName(context)
            if (!device.isNullOrBlank()) {
                views.setTextViewText(R.id.tv_album, device)
                views.setViewVisibility(R.id.tv_album, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.tv_album, View.GONE)
            }

            if (!showProgress) {
                // 4x1 등 낮은 높이: 진행바+시간과 컨트롤러를 모두 숨김
                views.setViewVisibility(R.id.pb_progress_touch, View.GONE)
                views.setViewVisibility(R.id.ll_controls, View.GONE)
            } else {
                views.setViewVisibility(R.id.pb_progress_touch, View.VISIBLE)
                views.setViewVisibility(R.id.ll_controls, View.VISIBLE)

                val live = duration <= 0 && controller != null
                views.setViewVisibility(R.id.pb_progress,if (duration<=0) View.INVISIBLE else View.VISIBLE)
                views.setViewVisibility(R.id.tv_position,if (live) View.INVISIBLE else View.VISIBLE)
                views.setTextViewText(R.id.tv_position, formatTime(position))
                views.setTextViewText(R.id.tv_duration, if (live) "LIVE" else formatTime(duration))
            }
        }

        if (size == WidgetSize.MEDIUM) {
            val shuffleOn = try {
                val token = controller?.sessionToken
                if (token != null) {
                    val compat = MediaControllerCompat(
                        context,
                        android.support.v4.media.session.MediaSessionCompat.Token.fromToken(token)
                    )
                    compat.shuffleMode != PlaybackStateCompat.SHUFFLE_MODE_NONE
                } else false
            } catch (e: Exception) {
                false
            }

            views.setViewVisibility(
                R.id.v_shuffle_dot,
                if (shuffleOn) View.VISIBLE else View.INVISIBLE
            )
        }
    }

    fun estimatedPosition(state: PlaybackState?,duration:Long):Long {
        if (state == null || state.position < 0 || duration <= 0) return 0
        val now = SystemClock.elapsedRealtime()
        val delta = if (state.state == PlaybackState.STATE_PLAYING &&
            state.lastPositionUpdateTime in 1..now && state.playbackSpeed.isFinite())
            (now - state.lastPositionUpdateTime) * state.playbackSpeed.toDouble() else 0.0
        return (state.position + delta).toLong().coerceIn(0L,duration)
    }

    private fun bindActions(
        context: Context,
        views: RemoteViews,
        appWidgetId: Int,
        size: WidgetSize
    ) {
        views.setOnClickPendingIntent(
            R.id.btn_play_pause,
            actionIntent(context, ACTION_PLAY_PAUSE, appWidgetId)
        )

        if (size != WidgetSize.COMPACT) {
            views.setOnClickPendingIntent(
                R.id.btn_prev,
                actionIntent(context, ACTION_PREV, appWidgetId)
            )
            views.setOnClickPendingIntent(
                R.id.btn_next,
                actionIntent(context, ACTION_NEXT, appWidgetId)
            )
        }

        if (size == WidgetSize.MEDIUM) {
            views.setOnClickPendingIntent(
                R.id.btn_shuffle,
                actionIntent(context, ACTION_SHUFFLE, appWidgetId)
            )
        }

        // Share the media application's launch action across all non-control areas.
        val pm = context.packageManager
        val current = MediaControllerHolder.get()
        val sessionApp = current?.sessionActivity?.takeIf {
            it.creatorPackage == current.packageName && (android.os.Build.VERSION.SDK_INT < 31 || it.isActivity)
        }
        val openPi = sessionApp ?: run {
            val openApp = current?.packageName?.let { pm.getLaunchIntentForPackage(it) }
                ?: pm.getLaunchIntentForPackage(MediaNotificationListener.YT_MUSIC_PACKAGE)
                ?: Intent(context,MainActivity::class.java)
            PendingIntent.getActivity(context,appWidgetId,openApp,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        views.setOnClickPendingIntent(R.id.tv_title, openPi)
        if (size == WidgetSize.FULL) {
            views.setOnClickPendingIntent(R.id.box_root, openPi)
            views.setOnClickPendingIntent(R.id.pb_progress_touch, openPi)
            views.setOnClickPendingIntent(R.id.tv_position, openPi)
            views.setOnClickPendingIntent(R.id.tv_duration, openPi)
        }
    }

    private fun actionIntent(context: Context, action: String, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, MediaWidgetProvider::class.java).apply {
            this.action = action
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            action.hashCode() + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 현재 미디어가 나가는 오디오 출력 장치 이름(가능하면 실제 기기명, 아니면 종류 라벨). */
    private fun outputDeviceName(context: Context): String? {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)

            // 우선순위: 블루투스 > 유선 헤드셋 > USB (없으면 내장 스피커)
            val priority = intArrayOf(
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE
            )

            var chosen: AudioDeviceInfo? = null
            for (type in priority) {
                chosen = outputs.firstOrNull { it.type == type }
                if (chosen != null) break
            }

            if (chosen == null) {
                return context.getString(R.string.output_phone_speaker)
            }

            val name = chosen.productName?.toString()?.trim()
            if (!name.isNullOrBlank()) name else labelForDeviceType(context, chosen.type)
        } catch (e: Exception) {
            null
        }
    }

    private fun labelForDeviceType(context: Context, type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> context.getString(R.string.output_bluetooth)
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> context.getString(R.string.output_wired)
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE -> context.getString(R.string.output_usb)
        else -> context.getString(R.string.output_phone_speaker)
    }

    fun formatTime(ms: Long): String {
        if (ms <= 0) return "0:00"
        val total = ms / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(java.util.Locale.US, "%d:%02d", m, s)
    }
}
