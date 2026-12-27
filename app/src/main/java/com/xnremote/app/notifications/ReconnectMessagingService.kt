package com.xnremote.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.xnremote.app.PairingActivity

/**
 * Receives reconnect-request notifications only.
 * It never accepts remote-control commands or silently starts a session.
 * The device owner must open the app and approve each request.
 */
class ReconnectMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        // Upload is deferred until authenticated device enrollment exists.
        getSharedPreferences("xn_remote_fcm", Context.MODE_PRIVATE)
            .edit().putString("pending_fcm_token", token).apply()
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["type"] != "reconnect_request") return
        val requestId = message.data["request_id"] ?: return
        showReconnectNotification(requestId)
    }

    private fun showReconnectNotification(requestId: String) {
        val manager = getSystemService(NotificationManager::class.java)
        val channelId = "xn_remote_reconnect"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Reconnect requests", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val intent = Intent(this, PairingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("reconnect_request_id", requestId)
        }
        val pendingIntent = PendingIntent.getActivity(
            this, requestId.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("XN Remote connection request")
            .setContentText("A trusted device is requesting help. Open XN Remote to review.")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        manager.notify(requestId.hashCode(), notification)
    }
}
