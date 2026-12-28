package com.example.ytmwidget

import android.content.Context

object WidgetPrefs {

    private const val NAME = "ytm_widget_prefs"

    const val SIZE_AUTO = "auto"
    const val SIZE_COMPACT = "compact"
    const val SIZE_MEDIUM = "medium"
    const val SIZE_FULL = "full"

    private fun prefs(context: Context) =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun save(
        context: Context,
        id: Int,
        scrimOpacity: Int,
        artOpacity: Int,
        showArt: Boolean,
        forcedSize: String
    ) {
        prefs(context).edit()
            .putInt("scrim_$id", scrimOpacity)
            .putInt("art_alpha_$id", artOpacity)
            .putBoolean("show_art_$id", showArt)
            .putString("size_$id", forcedSize)
            .apply()
    }

    fun scrimOpacity(context: Context, id: Int) = prefs(context).getInt("scrim_$id", 45)

    fun artOpacity(context: Context, id: Int) = prefs(context).getInt("art_alpha_$id", 100)

    fun showArt(context: Context, id: Int) = prefs(context).getBoolean("show_art_$id", true)

    fun forcedSize(context: Context, id: Int): String =
        prefs(context).getString("size_$id", SIZE_AUTO) ?: SIZE_AUTO

    data class Waves(val enabled:Boolean=true, val autoColor:Boolean=true, val height:Int=100,
                     val opacity:Int=98, val speed:Int=1, val hidePaused:Boolean=true, val saver:Boolean=true)

    fun waves(c:Context,id:Int): Waves = with(prefs(c)) {
        Waves(getBoolean("enabled_$id",true),getBoolean("color_$id",true),
            getInt("height_$id",100),getInt("opacity_$id",98),getInt("speed_$id",1),
            getBoolean("hide_$id",true),getBoolean("saver_$id",true))
    }
    fun store(c:Context,id:Int,v:Waves) {
        prefs(c).edit().putBoolean("enabled_$id",v.enabled).putBoolean("color_$id",v.autoColor)
            .putInt("height_$id",v.height).putInt("opacity_$id",v.opacity).putInt("speed_$id",v.speed)
            .putBoolean("hide_$id",v.hidePaused).putBoolean("saver_$id",v.saver).apply()
    }
    fun clear(context: Context, id: Int) {
        prefs(context).edit()
            .remove("scrim_$id")
            .remove("art_alpha_$id")
            .remove("show_art_$id")
            .remove("size_$id")
            .remove("enabled_$id").remove("color_$id").remove("height_$id")
            .remove("opacity_$id").remove("speed_$id").remove("hide_$id").remove("saver_$id")
            .apply()
    }
}
