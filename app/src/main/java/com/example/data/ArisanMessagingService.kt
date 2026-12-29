package com.example.data

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

object FcmTopicHelper {
    private const val TAG = "ArisanFCM"

    fun topicForWorkspace(workspaceId: String): String {
        val clean = workspaceId.replace(Regex("[^a-zA-Z0-9\\-_.]"), "_").take(80)
        return "arisan_ws_$clean"
    }

    fun subscribeToWorkspace(workspaceId: String) {
        if (workspaceId.isBlank()) return
        val topic = topicForWorkspace(workspaceId)
        try {
            FirebaseMessaging.getInstance()
                .subscribeToTopic(topic)
                .addOnSuccessListener {
                    Log.d(TAG, "Subscribed to FCM topic: $topic")
                }
                .addOnFailureListener { err ->
                    Log.w(TAG, "Failed to subscribe to FCM topic $topic: ${err.message}")
                }
        } catch (e: Exception) {
            Log.w(TAG, "FCM topic subscription unavailable: ${e.message}")
        }
    }
}

class ArisanMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("ArisanFCM", "FCM registration token refreshed (length=${token.length})")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "Pengumuman ArisanKita"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: message.data["message"]
            ?: return
        LocalNotificationHelper.showAnnouncementNotification(
            context = applicationContext,
            title = title.take(120),
            body = body.take(1000),
        )
    }
}
