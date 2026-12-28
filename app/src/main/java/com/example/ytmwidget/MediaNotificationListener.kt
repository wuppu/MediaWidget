package com.example.ytmwidget

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService

class MediaNotificationListener : NotificationListenerService() {

    companion object {
        const val YT_MUSIC_PACKAGE = "com.google.android.apps.youtube.music"
        private var active: MediaNotificationListener? = null
        fun refreshSchedule() { active?.scheduleTick() }
        private const val TICK_MS = 100L
    }

    private lateinit var sessionManager: MediaSessionManager
    private lateinit var component: ComponentName

    private var controller: MediaController? = null
    private var boundControllers: List<MediaController> = emptyList()
    private val handler = Handler(Looper.getMainLooper())

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushUpdate()
            scheduleTick()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            // 어느 세션이든 재생 상태가 바뀌면 '재생 중 우선'으로 다시 선택
            selectController()
        }

        override fun onSessionDestroyed() {
            selectController()
        }
    }

    private val power by lazy { getSystemService(android.os.PowerManager::class.java) }
    private var listening = false
    private val display = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: android.content.Intent) {
            handler.removeCallbacks(ticker)
            if (i.action != android.content.Intent.ACTION_SCREEN_OFF) {
                pushUpdate()
                scheduleTick()
            }
        }
    }
    private val ticker = object : Runnable {
        override fun run() {
            val playing = controller?.playbackState?.state == PlaybackState.STATE_PLAYING
            if (playing && power.isInteractive) {
                val next=WidgetUpdateService.tick(applicationContext)
                if(next>0) handler.postDelayed(this,next)
            }
        }
    }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bind(controllers)
        }

    override fun onListenerConnected() {
        super.onListenerConnected()
        active = this
        if (!listening) {
            val filter = android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_ON)
            filter.addAction(android.content.Intent.ACTION_SCREEN_OFF)
            filter.addAction(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(display,filter,Context.RECEIVER_NOT_EXPORTED)
            else registerReceiver(display,filter)
            listening = true
        }
        sessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        component = ComponentName(this, MediaNotificationListener::class.java)

        sessionManager.addOnActiveSessionsChangedListener(sessionsListener, component)
        bind(sessionManager.getActiveSessions(component))
    }

    override fun onListenerDisconnected() {
        if (active === this) active = null
        if (listening) { unregisterReceiver(display); listening = false }
        handler.removeCallbacks(ticker)
        boundControllers.forEach { it.unregisterCallback(callback) }
        boundControllers = emptyList()
        controller = null
        MediaControllerHolder.set(null)
        WidgetUpdateService.updateAll(applicationContext)
        if (this::sessionManager.isInitialized) {
            sessionManager.removeOnActiveSessionsChangedListener(sessionsListener)
        }
        super.onListenerDisconnected()
    }

    private fun bind(controllers: List<MediaController>?) {
        // 콜백을 모든 활성 세션에 등록해, 어느 세션이 재생을 시작해도 감지되게 함
        boundControllers.forEach { it.unregisterCallback(callback) }
        boundControllers = controllers ?: emptyList()
        boundControllers.forEach { it.registerCallback(callback) }
        selectController()
    }

    /**
     * 표시할 세션 선택:
     * 1) 재생 중인 세션 우선
     * 2) 없으면 직전에 보여주던 세션 유지 (아직 활성 상태일 때)
     * 3) 그래도 없으면 목록의 첫 세션, 세션이 하나도 없으면 null(공백)
     */
    private fun selectController() {
        val playing = boundControllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        }
        val previousStillActive = controller?.let { prev ->
            boundControllers.any { it.sessionToken == prev.sessionToken }
        } ?: false

        controller = when {
            playing != null -> playing
            previousStillActive -> controller
            else -> boundControllers.firstOrNull()
        }

        MediaControllerHolder.set(controller)
        pushUpdate()
        scheduleTick()
    }

    private fun scheduleTick() {
        handler.removeCallbacks(ticker)
        if (power.isInteractive && controller?.playbackState?.state == PlaybackState.STATE_PLAYING) {
            handler.postDelayed(ticker, TICK_MS)
        }
    }

    override fun onDestroy() {
        if (active === this) active = null
        handler.removeCallbacks(ticker)
        if (listening) { unregisterReceiver(display); listening = false }
        boundControllers.forEach { it.unregisterCallback(callback) }
        if (this::sessionManager.isInitialized) sessionManager.removeOnActiveSessionsChangedListener(sessionsListener)
        super.onDestroy()
    }

    private fun pushUpdate() {
        if (!power.isInteractive) return
        WidgetUpdateService.updateAll(applicationContext)
    }
}
