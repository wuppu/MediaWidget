package com.example.ytmwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.media.session.PlaybackState
import android.os.Bundle
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat

class MediaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { WidgetUpdateService.updateWidget(context, it) }
        MediaNotificationListener.refreshSchedule()
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        WidgetUpdateService.updateWidget(context, appWidgetId)
        MediaNotificationListener.refreshSchedule()
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetUpdateService.forget(it); WidgetPrefs.clear(context, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        val controller = MediaControllerHolder.get()
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )

        when (intent.action) {
            WidgetUpdateService.ACTION_PLAY_PAUSE -> {
                if (controller == null) return
                if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    controller.transportControls.pause()
                } else {
                    controller.transportControls.play()
                }
            }

            WidgetUpdateService.ACTION_NEXT ->
                controller?.transportControls?.skipToNext()

            WidgetUpdateService.ACTION_PREV ->
                controller?.transportControls?.skipToPrevious()

            WidgetUpdateService.ACTION_SHUFFLE -> {
                val token = controller?.sessionToken ?: return
                try {
                    val compat = MediaControllerCompat(
                        context,
                        MediaSessionCompat.Token.fromToken(token)
                    )
                    val next =
                        if (compat.shuffleMode == PlaybackStateCompat.SHUFFLE_MODE_NONE)
                            PlaybackStateCompat.SHUFFLE_MODE_ALL
                        else PlaybackStateCompat.SHUFFLE_MODE_NONE
                    compat.transportControls.setShuffleMode(next)
                } catch (e: Exception) {
                    // Session may not expose shuffle control
                }
            }
        }

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            WidgetUpdateService.updateWidget(context, appWidgetId)
        } else {
            WidgetUpdateService.updateAll(context)
        }
    }
}
