package com.example.ytmwidget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // targetSdk 35+ edge-to-edge: 상태바/내비바 뒤로 콘텐츠가 가리지 않도록 인셋만큼 패딩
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

        status = findViewById(R.id.tv_status)

        findViewById<Button>(R.id.btn_grant).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        findViewById<Button>(R.id.btn_battery).setOnClickListener {
            openBatterySettings()
        }
    }

    private fun openBatterySettings() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            // 이미 예외 처리됨 → 전체 목록만 열어 확인할 수 있게 함
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            return
        }
        // 이 앱을 직접 지정해 예외 요청 다이얼로그를 띄움
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            .setData(Uri.parse("package:$packageName"))
        try {
            startActivity(direct)
        } catch (e: Exception) {
            // 일부 기기에서 직접 요청을 막는 경우 전체 목록으로 대체
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        val granted=hasNotificationAccess()
        val grant=findViewById<Button>(R.id.btn_grant)
        grant.text=if(granted) "알림 접근 관리" else "알림 접근 허용"
        grant.setBackgroundResource(if(granted) R.drawable.soft_wave else R.drawable.cta_wave)
        grant.setTextColor(if(granted) getColor(R.color.on_surface) else android.graphics.Color.WHITE)
        val list=findViewById<android.widget.LinearLayout>(R.id.widget_list)
        list.removeAllViews()
        val manager=android.appwidget.AppWidgetManager.getInstance(this)
        val ids=manager.getAppWidgetIds(android.content.ComponentName(this,MediaWidgetProvider::class.java))
        val dp=resources.displayMetrics.density
        if(ids.isEmpty()) list.addView(TextView(this).apply {
            setTextColor(getColor(R.color.on_surface_muted))
            setPadding(0,(8*dp).toInt(),0,0)
            setLineSpacing(4*dp,1f)
            text="홈 화면 빈 곳을 길게 누른 뒤 위젯 목록에서 "+getString(R.string.app_name)+"을 추가하세요."
        })
        ids.forEachIndexed { index,id ->
            val size=when(WidgetUpdateService.resolveSize(this,id,manager.getAppWidgetOptions(id))) {
                WidgetSize.FULL -> "크게"
                WidgetSize.MEDIUM -> "보통"
                WidgetSize.COMPACT -> "작게"
            }
            list.addView(Button(this).apply {
                text="위젯 "+(index+1)+"   ·   "+size+"      설정 열기"
                textSize=15f
                isAllCaps=false
                setTextColor(getColor(R.color.on_surface))
                setBackgroundResource(R.drawable.soft_wave)
                minHeight=(52*dp).toInt()
                layoutParams=android.widget.LinearLayout.LayoutParams(-1,-2).apply {topMargin=(10*dp).toInt()}
                setOnClickListener {
                    startActivity(Intent(this@MainActivity,WidgetConfigureActivity::class.java)
                        .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID,id))
                }
            })
        }
        if(getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName))
            findViewById<TextView>(R.id.power_info).text="배터리 최적화 예외가 적용되어 있습니다."
        status.setText(
            if (hasNotificationAccess()) R.string.status_granted
            else R.string.status_denied
        )
        if (hasNotificationAccess()) {
            WidgetUpdateService.updateAll(this)
        }
    }

    private fun hasNotificationAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
}
