package com.example.ytmwidget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.RadioGroup
import android.view.View
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class WidgetConfigureActivity : AppCompatActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        setContentView(R.layout.activity_configure)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val root = findViewById<View>(R.id.root)
        val basePadding = root.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(v.paddingLeft, basePadding + bars.top, v.paddingRight, bars.bottom)
            insets
        }

        val sizeGroup = findViewById<RadioGroup>(R.id.rg_size)
        val seekScrim = findViewById<SeekBar>(R.id.seek_scrim_level)
        val seekArt = findViewById<SeekBar>(R.id.seek_art)
        val switchArt = findViewById<SwitchCompat>(R.id.switch_art)
        val labelScrim = findViewById<TextView>(R.id.tv_scrim_value)
        val labelArt = findViewById<TextView>(R.id.tv_art_value)

        seekScrim.progress = WidgetPrefs.scrimOpacity(this, appWidgetId)
        seekArt.progress = WidgetPrefs.artOpacity(this, appWidgetId)
        switchArt.isChecked = WidgetPrefs.showArt(this, appWidgetId)

        labelScrim.text = getString(R.string.percent_format, seekScrim.progress)
        labelArt.text = getString(R.string.percent_format, seekArt.progress)

        sizeGroup.check(
            when (WidgetPrefs.forcedSize(this, appWidgetId)) {
                WidgetPrefs.SIZE_COMPACT -> R.id.rb_compact
                WidgetPrefs.SIZE_MEDIUM -> R.id.rb_medium
                WidgetPrefs.SIZE_FULL -> R.id.rb_full
                else -> R.id.rb_auto
            }
        )

        seekScrim.setOnSeekBarChangeListener(simpleListener {
            labelScrim.text = getString(R.string.percent_format, it)
        })

        seekArt.setOnSeekBarChangeListener(simpleListener {
            labelArt.text = getString(R.string.percent_format, it)
        })

        // 투명도(seekArt)는 앨범아트 표시 여부와 무관하게 항상 조절 가능

        findViewById<Button>(R.id.btn_save).setOnClickListener {
            val forced = when (sizeGroup.checkedRadioButtonId) {
                R.id.rb_compact -> WidgetPrefs.SIZE_COMPACT
                R.id.rb_medium -> WidgetPrefs.SIZE_MEDIUM
                R.id.rb_full -> WidgetPrefs.SIZE_FULL
                else -> WidgetPrefs.SIZE_AUTO
            }

            WidgetPrefs.save(
                context = this,
                id = appWidgetId,
                scrimOpacity = seekScrim.progress,
                artOpacity = seekArt.progress,
                showArt = switchArt.isChecked,
                forcedSize = forced
            )

            WidgetUpdateService.updateWidget(this, appWidgetId)

            setResult(
                RESULT_OK,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            )
            finish()
        }
    }

    private fun simpleListener(onChange: (Int) -> Unit) =
        object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                onChange(progress)
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        }
}
