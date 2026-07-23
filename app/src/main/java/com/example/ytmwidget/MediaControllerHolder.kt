package com.example.ytmwidget

import android.media.session.MediaController

object MediaControllerHolder {

    @Volatile
    private var controller: MediaController? = null

    fun set(c: MediaController?) {
        controller = c
    }

    fun get(): MediaController? = controller
}
