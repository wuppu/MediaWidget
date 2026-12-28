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

        val light=(resources.configuration.uiMode and 48)==16
        androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).apply {
            isAppearanceLightStatusBars=light
            isAppearanceLightNavigationBars=light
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

        val panel = findViewById<android.widget.LinearLayout>(R.id.wave_settings)
        val cfg = WidgetPrefs.waves(this,appWidgetId)
        val dp = resources.displayMetrics.density
        fun label(value:String) = TextView(this).apply {
            text = value
            setTextColor(getColor(R.color.on_surface_muted))
            setPadding(0,(10*dp).toInt(),0,0)
            panel.addView(this)
        }
        fun option(title:String, value:Boolean) = SwitchCompat(this).apply {
            text = title
            isChecked = value
            textSize=15f
            setTextColor(getColor(R.color.on_surface))
            minHeight = (50*dp).toInt()
            panel.addView(this)
        }
        fun slider(title:String, value:Int, minimum:Int, limit:Int, format:(Int)->String): SeekBar {
            val caption = label(title+"  "+format(value))
            return SeekBar(this).apply {
                val tint=android.content.res.ColorStateList.valueOf(0xFF8274EB.toInt())
                progressTintList=tint
                thumbTintList=tint
                min = minimum
                max = limit
                progress = value
                contentDescription = title
                minimumHeight = (48*dp).toInt()
                setOnSeekBarChangeListener(simpleListener { caption.text = title+"  "+format(it) })
                panel.addView(this)
            }
        }

        val enabled = option("파도 애니메이션",cfg.enabled)
        val autoColor = option("앨범 색상 사용",cfg.autoColor)
        val amplitude = slider("파도 높이",cfg.height,10,100) { "$it%" }
        val opacity = slider("파도 불투명도",cfg.opacity,10,100) { "$it%" }
        val speed = slider("파도 속도",cfg.speed,0,2) { listOf("느리게","보통","빠르게")[it] }
        val hide = option("일시정지 시 파도 숨기기",cfg.hidePaused)
        val saver = option("절전 모드에서 움직임 끄기",cfg.saver)
        val preview=findViewById<WavePreview>(R.id.preview)
        fun refresh() {
            preview.options=WidgetPrefs.Waves(enabled.isChecked,autoColor.isChecked,amplitude.progress,
                opacity.progress,speed.progress,hide.isChecked,saver.isChecked)
            preview.invalidate()
            listOf(autoColor,amplitude,opacity,speed,hide,saver).forEach {
                it.isEnabled=enabled.isChecked
                it.alpha=if(enabled.isChecked) 1f else .45f
            }
        }
        preview.readConfig={WidgetPrefs.Waves(enabled.isChecked,autoColor.isChecked,amplitude.progress,
                opacity.progress,speed.progress,hide.isChecked,saver.isChecked)}
        enabled.setOnCheckedChangeListener { _,_->refresh() }
        autoColor.setOnCheckedChangeListener { _,_->refresh() }
        refresh()
        findViewById<Button>(R.id.btn_save).setOnClickListener {
            WidgetPrefs.store(this,appWidgetId,WidgetPrefs.Waves(enabled.isChecked,autoColor.isChecked,
                amplitude.progress,opacity.progress,speed.progress,hide.isChecked,saver.isChecked))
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
            MediaNotificationListener.refreshSchedule()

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
