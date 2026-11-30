package io.github.seyoon.futureetp

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import io.github.seyoon.futureetp.core.push.PushChannel

/**
 * FCM 수신(D-037, AOS-023). 백그라운드의 알림 메시지는 OS가 띄우고 탭하면 `data`를 extras로 담아 [MainActivity]를 연다.
 * 앱 사용 중에는 여기로 와서 직접 띄운다(RN `foregroundNotifications`: 배너·목록·소리)
 */
class PushMessagingService : FirebaseMessagingService() {
    private val container get() = (application as FutureEtpApplication).container

    // firebase-messaging 25.1+는 FID 등록(onRegistered)을 권하지만 서버가 `token`으로 보내고 RN도 토큰을 쓴다(D-146, AOS-023)
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        container.onPushTokenChanged(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val notification = message.notification ?: return
        if (!canNotify()) return
        val intent =
            Intent(this, MainActivity::class.java).apply {
                message.data.forEach { (key, value) -> putExtra(key, value) }
            }
        val requestCode = message.messageId?.hashCode() ?: System.currentTimeMillis().toInt()
        val pendingIntent =
            PendingIntent.getActivity(
                this,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val built =
            NotificationCompat
                .Builder(this, notification.channelId ?: PushChannel.ALERTS)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(notification.title)
                .setContentText(notification.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(notification.body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(this).notify(requestCode, built)
        }
    }

    private fun canNotify() = NotificationManagerCompat.from(this).areNotificationsEnabled()
}
