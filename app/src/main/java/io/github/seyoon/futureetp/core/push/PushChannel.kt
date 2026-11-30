package io.github.seyoon.futureetp.core.push

import android.content.Context
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import io.github.seyoon.futureetp.R

/** 서버가 보내는 Android 알림 채널 ID(RN `packages/shared/src/push.ts` `ANDROID_CHANNELS`, D-045) */
object PushChannel {
    /** rare-level 도달 알림 */
    const val ALERTS = "alerts"

    /** 운영 알림(작업 실패·ETP 후보·과반 규칙 변경). 따로 끌 수 있게 나눈다 */
    const val OPS = "ops"
}

/**
 * 두 채널을 만들거나 이름만 앱 언어로 다시 맞춘다(RN `setupAndroidChannels`). 중요도는 처음 만들 때만 정해지고,
 * 사용자가 OS에서 바꾼 값이 이긴다. Android 13+는 채널이 있어야 권한 창이 뜨므로 권한을 묻기 전에 부른다.
 * 앱 언어가 적용된 [context](Activity)를 넘긴다
 */
fun ensurePushChannels(context: Context) {
    val channels =
        listOf(
            NotificationChannelCompat
                .Builder(PushChannel.ALERTS, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(context.getString(R.string.push_channel_alerts))
                .build(),
            NotificationChannelCompat
                .Builder(PushChannel.OPS, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.push_channel_ops))
                .build(),
        )
    NotificationManagerCompat.from(context).createNotificationChannelsCompat(channels)
}
