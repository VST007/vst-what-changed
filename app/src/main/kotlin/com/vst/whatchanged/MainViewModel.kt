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
    /** One group of the phone, with what changed in it when there is a [report]. [show] is the name of a part to scroll to. An [older] one shows nothing from today. */
    class Part(val section: Section, val report: Report?, val open: Change?, val show: String? = null, val older: Boolean = false) : Place
    /** The picture and the files for others. Without a [report] it is about the phone as it is now. */
    class Share(val report: Report?) : Place
    class Surprises(val report: Report, val group: Group, val open: Change?, val older: Boolean = false) : Place
    class Search(val report: Report?) : Place
    /** Everything that a search found inside one app. */
    class Hidden(val app: HiddenApp, val query: String) : Place
    /** A list of apps inside the system. */
    class Apps(val title: String, val name: String, val list: List<Listed>) : Place
    class App(val app: PhoneApp, val report: Report?) : Place
    data object History : Place
    /** An older update. Its page is made only from what was kept. */
    class Older(val kept: Kept) : Place
}

/** A window with one thing to say. With [page] it also offers our page about new versions. */
class Message(val text: String, val page: Boolean = false)

/** The question which snapshot to save. */
class SaveChoice(val now: Facts, val older: Older)

/** What the app is doing while the person waits. */
class Busy(val title: String, val step: String)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)

    /** Null until the files were read, so the start screen doesn't flash up first. */
    var ready by mutableStateOf(false)
        private set
    var busy by mutableStateOf<Busy?>(null)
        private set
    var message by mutableStateOf<Message?>(null)
    var saveChoice by mutableStateOf<SaveChoice?>(null)
    /** The one quiet line about new versions of the app, if it is time for it. */
    var news by mutableStateOf<String?>(null)
        private set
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
        store.keepLastResult()
        if (store.updateWaiting()) {
            if (!store.hasSnapshot()) show("Your phone was updated", "")
            runCatching { store.lookAtUpdate { show("Your phone was updated", it) } }.onFailure(::failed)
        }
        load()
        // This can stay quiet: the result doesn't change. It makes sure the "before" is from just before the update, with all that this version can read.
        if (phone != null && (result == null || store.scanOutdated())) viewModelScope.launch(Dispatchers.IO) {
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

    /** Asks which snapshot, when there are two. Otherwise [direct] goes straight on. */
    fun askWhatToSave(direct: () -> Unit) = work(null) {
        val older = store.olderSnapshot()
        val now = phone?.facts
        if (older != null && now != null) saveChoice = SaveChoice(now, older) else withContext(Dispatchers.Main) { direct() }
    }

    fun saveTo(target: Uri, older: String?) = work(null) {
        store.saveTo(target, older)
        message = Message("Saved. Your own apps are not in the file.")
    }

    fun newsDone() {
        news?.let { News(getApplication()).done(it, result) }
        news = null
    }

    fun open(source: Uri) = work("Opening the file") {
        val (report, newer) = store.open(source) { show("Opening the file", it) }
        load()
        places.clear()
        // With an own result, the file's result lies on top of it. Otherwise it is the first screen.
        if (result?.fromFile == false) places += Place.Result(report)
        if (newer) message = Message("This file says that it was made by a newer version of the app. Take a look at our page.", page = true)
    }

    /** What the share screen shows. Drawn again only when the screen is opened again. */
    suspend fun picture(phone: PhoneNow, report: Report?) = withContext(Dispatchers.Default) { SharePicture(getApplication()).draw(phone, report) }

    fun sharePicture(picture: Bitmap, name: String) = work(null) { sendPicture(getApplication(), picture, "$name.png") }

    fun savePicture(picture: Bitmap, name: String) = work(null) {
        savePicture(getApplication(), picture, "$name.png")
        message = Message("Saved to your gallery, in the album “VST What Changed”.")
    }

    fun shareReport(phone: PhoneNow, report: Report?) =
        work(null) { sendReport(getApplication(), htmlReport(getApplication(), phone, report), (if (report == null) shareName(phone) else shareName(report)) + ".html") }

    /** What is inside the key apps. Only in memory while a search is open, because it is big. */
    var hidden by mutableStateOf<List<HiddenApp>?>(null)
        private set

    suspend fun loadHidden(searching: Boolean) {
        hidden = if (!searching) null else hidden ?: withContext(Dispatchers.IO) { store.hidden() }
    }

    suspend fun history(): List<Kept> = withContext(Dispatchers.IO) { store.history() }

    private fun load() {
        phone = store.phone()
        result = store.result() ?: store.resultFromFile()
        news = if (phone == null) null else News(getApplication()).line(result)
        ready = true
    }

    private fun show(title: String, step: String) {
        busy = Busy(title, step)
    }

    private fun failed(e: Throwable) {
        Log.w("WhatChanged", "failed", e)
        message = Message((e as? Notice)?.message ?: "That didn't work. Please try again. (${e.javaClass.simpleName})", (e as? Notice)?.page == true)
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
