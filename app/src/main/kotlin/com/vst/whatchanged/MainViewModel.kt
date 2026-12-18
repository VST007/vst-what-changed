package com.vst.whatchanged

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Duration

/** What lies on top of the first screen. Back takes the last one away. */
sealed interface Place {
    data object Now : Place
    class Result(val report: Report) : Place
    /** One group of the phone, with what changed in it when there is a [report]. */
    class Part(val section: Section, val report: Report?, val open: Change?) : Place
    /** The picture and the files for others. Without a [report] it is about the phone as it is now. */
    class Share(val report: Report?) : Place
    class Surprises(val report: Report, val group: Group, val open: Change?) : Place
}

/** What the app is doing while the person waits. */
class Busy(val title: String, val step: String)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)

    /** Null until the files were read, so the start screen doesn't flash up first. */
    var ready by mutableStateOf(false)
        private set
    var busy by mutableStateOf<Busy?>(null)
        private set
    var message by mutableStateOf<String?>(null)
    var phone by mutableStateOf<PhoneNow?>(null)
        private set
    /** The result of this phone's own update, or else of an opened file. */
    var result by mutableStateOf<Report?>(null)
        private set
    /** Set once after a snapshot that the person asked for: the moment to ask about the notification. */
    var askToNotify by mutableStateOf(false)
    val places = mutableStateListOf<Place>()

    private val turn = Mutex()

    /** Runs every time the app comes to the front. */
    fun start() = work(null) {
        if (store.updateWaiting()) {
            if (!store.hasSnapshot()) show("Your phone was updated", "")
            runCatching { store.lookAtUpdate { show("Your phone was updated", it) } }.onFailure(::failed)
        }
        load()
        // Nothing to look at yet, so this can stay quiet. It makes sure the "before" is from just before the update.
        if (result == null && phone != null) viewModelScope.launch(Dispatchers.IO) {
            runCatching { if (store.refreshIfOlderThan(Duration.ofDays(1))) phone = store.phone() }
        }
    }

    fun scan() {
        val first = phone == null
        work("Taking a snapshot") {
            store.scan(compare = true) { show("Taking a snapshot", it) }
            load()
            places.clear()
            if (first && result == null) askToNotify = true
        }
    }

    fun saveTo(target: Uri) = work(null) {
        store.saveTo(target)
        message = "Saved. Your own apps are not in the file."
    }

    fun open(source: Uri) = work("Opening the file") {
        val report = store.open(source) { show("Opening the file", it) }
        load()
        places.clear()
        // With an own result, the file's result lies on top of it. Otherwise it is the first screen.
        if (result?.fromFile == false) places += Place.Result(report)
    }

    /** What the share screen shows. Drawn again only when the screen is opened again. */
    suspend fun picture(phone: PhoneNow, report: Report?) = withContext(Dispatchers.Default) { SharePicture(getApplication()).draw(phone, report) }

    fun sharePicture(picture: Bitmap, name: String) = work(null) { sendPicture(getApplication(), picture, "$name.png") }

    fun savePicture(picture: Bitmap, name: String) = work(null) {
        savePicture(getApplication(), picture, "$name.png")
        message = "Saved to your gallery, in the album “VST What Changed”."
    }

    fun shareReport(phone: PhoneNow, report: Report) = work(null) { sendReport(getApplication(), htmlReport(getApplication(), phone, report), shareName(report) + ".html") }

    private fun load() {
        phone = store.phone()
        result = store.result() ?: store.resultFromFile()
        ready = true
    }

    private fun show(title: String, step: String) {
        busy = Busy(title, step)
    }

    private fun failed(e: Throwable) {
        Log.w("WhatChanged", "failed", e)
        message = (e as? Notice)?.message ?: "That didn't work. Please try again. (${e.javaClass.simpleName})"
    }

    /** One thing at a time, in order. Without a [title] the screen stays as it is. */
    private fun work(title: String?, job: suspend () -> Unit) {
        if (title != null) {
            if (busy != null) return
            show(title, "")
        }
        viewModelScope.launch {
            turn.withLock {
                if (title != null) show(title, "")
                withContext(Dispatchers.IO) { runCatching { job() }.onFailure(::failed) }
                ready = true
                busy = null
            }
        }
    }
}
