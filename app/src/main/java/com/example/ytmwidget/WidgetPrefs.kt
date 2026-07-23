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

    fun clear(context: Context, id: Int) {
        prefs(context).edit()
            .remove("scrim_$id")
            .remove("art_alpha_$id")
            .remove("show_art_$id")
            .remove("size_$id")
            .apply()
    }
}
