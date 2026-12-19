package com.vst.whatchanged

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.time.LocalDate

/** Remembers what was already said about new versions of this app. Nothing here goes online. */
class News(private val context: Context) {
    private val saved = context.getSharedPreferences("news", Context.MODE_PRIVATE)

    init {
        // A new version has its own planned date, so it starts from the beginning.
        if (saved.getString(VERSION, null) != BuildConfig.VERSION_NAME) {
            saved.edit().putString(VERSION, BuildConfig.VERSION_NAME).remove(NOTIFIED).remove(SHOWN).remove(CLOSED).apply()
        }
    }

    private fun day(key: String) = saved.getString(key, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    private fun reminder(today: LocalDate) = Reminder(BuildConfig.NEXT_VERSION, today, day(NOTIFIED), day(SHOWN))

    private fun allowed(): Boolean {
        val channel = context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)
        return canNotify(context) && channel?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Once for each version, around the planned date. */
    fun notifyIfPlanned() {
        val today = LocalDate.now()
        if (!reminder(today).notifyNow() || !allowed() || MainActivity.visible) return
        val manager = context.getSystemService(NotificationManager::class.java)
        // Its own channel, so switching it off leaves "Your phone was updated" alone.
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Planned new versions", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            context, 1, Intent(Intent.ACTION_VIEW, Uri.parse(updatePage(BuildConfig.VERSION_NAME))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        manager.notify(
            ID,
            Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notification).setColor(0xFFF2B84B.toInt())
                .setContentTitle("VST What Changed").setContentText(PLANNED).setStyle(Notification.BigTextStyle().bigText(PLANNED))
                .setContentIntent(open).setAutoCancel(true).build(),
        )
        saved.edit().putString(NOTIFIED, today.toString()).apply()
    }

    /** The one quiet line for the first page, or null. [result] is the phone's own result, if there is one. */
    fun line(result: Report?): String? {
        if (result != null && !result.fromFile && saved.getString(UPDATE_DONE, null) != result.to.incremental) return AFTER_SYSTEM_UPDATE
        val today = LocalDate.now()
        if (day(CLOSED) == today || !reminder(today).lineNow(allowed())) return null
        saved.edit().putString(SHOWN, today.toString()).apply()
        return PLANNED
    }

    /** After a tap on the line or on its cross. */
    fun done(line: String, result: Report?) {
        if (line == AFTER_SYSTEM_UPDATE) saved.edit().putString(UPDATE_DONE, result?.to?.incremental).apply()
        else saved.edit().putString(CLOSED, LocalDate.now().toString()).apply()
    }

    private companion object {
        const val CHANNEL = "news"
        const val ID = 2
        const val VERSION = "version"
        const val NOTIFIED = "notified"
        const val SHOWN = "shown"
        const val CLOSED = "closed"
        const val UPDATE_DONE = "updateDone"
    }
}
