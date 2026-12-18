package com.vst.whatchanged

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import com.vst.whatchanged.ui.AppRoot
import com.vst.whatchanged.ui.WhatChangedTheme

class MainActivity : ComponentActivity() {
    private val model by viewModels<MainViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent {
            val busy = model.busy != null
            LaunchedEffect(busy) {
                if (busy) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            WhatChangedTheme { AppRoot(model) }
        }
    }

    override fun onStart() {
        super.onStart()
        visible = true
        clearResultNotification(this)
        BackgroundJob.keepFresh(this)
        model.start()
    }

    override fun onStop() {
        visible = false
        super.onStop()
    }

    companion object {
        /** No notification about a result that is already on the screen. */
        @Volatile
        var visible = false
            private set
    }
}
