package com.doubleangels.nextdnsmanagement.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.doubleangels.nextdnsmanagement.MainActivity
import com.doubleangels.nextdnsmanagement.R

/**
 * Local notifications. Nothing is pushed from a server: the app posts these itself,
 * on this device, and only after the user allowed them.
 */
class Notifier(context: Context) {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(NotificationManager::class.java)

    /** Creating a channel that exists already does nothing, so this is safe at every start. */
    fun createChannels() {
        val channel = NotificationChannel(CHANNEL_ALERTS, appContext.getString(R.string.notification_channel), NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = appContext.getString(R.string.notification_channel_description)
        manager.createNotificationChannel(channel)
    }

    /** The permission is granted and the user has not turned the app's notifications off. */
    val allowed: Boolean
        get() = appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            manager.areNotificationsEnabled()

    /** Shows [text] under [title], opening the app when tapped. Returns false when notifications are not allowed. */
    fun show(id: Int, title: String, text: String): Boolean {
        if (!allowed) return false
        val open = PendingIntent.getActivity(
            appContext,
            id,
            Intent(appContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = android.app.Notification.Builder(appContext, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(android.app.Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        return runCatching { manager.notify(id, notification) }.isSuccess
    }

    fun cancelAll() = manager.cancelAll()

    companion object {
        const val CHANNEL_ALERTS = "alerts"
    }
}
