package com.vst.whatchanged

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import java.time.Duration
import kotlin.concurrent.thread

/** After a restart: was the system updated? Then look at it in the background and say so once. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (Store(context).updateWaiting()) BackgroundJob.lookNow(context)
    }
}

class BackgroundJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        thread {
            if (params.jobId == WEEKLY) runCatching { News(applicationContext).notifyIfPlanned() }.onFailure { Log.w("WhatChanged", "no reminder", it) }
            val done = runCatching {
                val store = Store(applicationContext)
                if (store.updateWaiting()) {
                    if (store.lookAtUpdate {} != null && !MainActivity.visible) notifyResult(this)
                } else {
                    store.refreshIfOlderThan(Duration.ofDays(1))
                }
            }.onFailure { Log.w("WhatChanged", "background scan failed", it) }
            // Opening the app does the same work, so a failure is not tried again here.
            jobFinished(params, false)
            done.getOrNull()
        }
        return true
    }

    /** Stopped by the system: start over later. A snapshot is only kept when it is complete. */
    override fun onStopJob(params: JobParameters) = true

    companion object {
        private const val NOW = 1
        private const val WEEKLY = 2

        fun lookNow(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            val service = ComponentName(context, BackgroundJob::class.java)
            val quick = scheduler.schedule(JobInfo.Builder(NOW, service).setExpedited(true).build())
            if (quick != JobScheduler.RESULT_SUCCESS) scheduler.schedule(JobInfo.Builder(NOW, service).setOverrideDeadline(60_000).build())
        }

        /** Keeps the "before" fresh about once a week, only while the phone charges and nobody uses it. */
        fun keepFresh(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            if (scheduler.getPendingJob(WEEKLY) != null) return
            scheduler.schedule(
                JobInfo.Builder(WEEKLY, ComponentName(context, BackgroundJob::class.java)).setPeriodic(Duration.ofDays(7).toMillis())
                    .setRequiresCharging(true).setRequiresDeviceIdle(true).setPersisted(true).build(),
            )
        }
    }
}

private const val CHANNEL = "result"
private const val RESULT = 1

fun canNotify(context: Context) = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun notifyResult(context: Context) {
    if (!canNotify(context)) return
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(CHANNEL, "Result after an update", NotificationManager.IMPORTANCE_DEFAULT))
    val open = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    manager.notify(
        RESULT,
        Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notification).setColor(0xFFF2B84B.toInt())
            .setContentTitle("Your phone was updated").setContentText("See what changed.").setContentIntent(open).setAutoCancel(true).build(),
    )
}

fun clearResultNotification(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(RESULT)
