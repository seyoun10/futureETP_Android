package io.github.seyoon.futureetp.core.push

import androidx.core.app.NotificationManagerCompat
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "ko")
class PushChannelsTest {
    @Test
    fun createsAlertsAndOpsChannelsWithRnIdsAndImportance() {
        val context = RuntimeEnvironment.getApplication()
        ensurePushChannels(context)
        val manager = NotificationManagerCompat.from(context)
        val alerts = requireNotNull(manager.getNotificationChannelCompat(PushChannel.ALERTS))
        val ops = requireNotNull(manager.getNotificationChannelCompat(PushChannel.OPS))
        assertEquals("시세 알림", alerts.name)
        assertEquals(NotificationManagerCompat.IMPORTANCE_HIGH, alerts.importance)
        assertEquals("운영 알림", ops.name)
        assertEquals(NotificationManagerCompat.IMPORTANCE_DEFAULT, ops.importance)
    }
}
