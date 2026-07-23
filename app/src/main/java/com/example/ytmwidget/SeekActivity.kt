package com.example.ytmwidget

import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.SystemClock
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class SeekActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_seek)

        val controller = MediaControllerHolder.get()
        if (controller == null) {
            finish()
            return
        }

        val metadata: MediaMetadata? = controller.metadata
        val state: PlaybackState? = controller.playbackState

        val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        if (duration <= 0) {
            finish()
            return
        }

        val position = if (state?.state == PlaybackState.STATE_PLAYING) {
            val elapsed = SystemClock.elapsedRealtime() - (state.lastPositionUpdateTime)
            state.position + (elapsed * state.playbackSpeed).toLong()
        } else {
            state?.position ?: 0L
        }

        val title = findViewById<TextView>(R.id.tv_seek_title)
        val current = findViewById<TextView>(R.id.tv_seek_position)
        val total = findViewById<TextView>(R.id.tv_seek_duration)
        val bar = findViewById<SeekBar>(R.id.seek_bar)

        title.text = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
        total.text = WidgetUpdateService.formatTime(duration)
        current.text = WidgetUpdateService.formatTime(position)

        bar.max = 1000
        bar.progress = ((position.coerceIn(0, duration) * 1000) / duration).toInt()

        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                current.text = WidgetUpdateService.formatTime(progress * duration / 1000)
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}

            override fun onStopTrackingTouch(sb: SeekBar?) {
                val target = (sb?.progress ?: 0) * duration / 1000
                controller.transportControls.seekTo(target)
                WidgetUpdateService.updateAll(applicationContext)
                finish()
            }
        })

        findViewById<android.view.View>(R.id.seek_scrim).setOnClickListener { finish() }
    }
}
