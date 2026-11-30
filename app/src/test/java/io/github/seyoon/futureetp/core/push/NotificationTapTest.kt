package io.github.seyoon.futureetp.core.push

import io.github.seyoon.futureetp.core.api.model.CommodityCode
import org.junit.Assert.assertEquals
import org.junit.Test

// RN `notificationHref.test.ts`와 같은 경우를 본다
class NotificationTapTest {
    @Test
    fun rareLevelWithKnownCommodityOpensThatCommodity() {
        assertEquals(
            PushTarget.Commodity(CommodityCode.NG),
            notificationTarget(mapOf("type" to "RARE_LEVEL", "commodity" to "NG")),
        )
    }

    @Test
    fun everythingElseOpensTheList() {
        listOf(
            mapOf("type" to "RARE_LEVEL", "commodity" to "XX"),
            mapOf("type" to "RARE_LEVEL", "commodity" to null),
            mapOf("type" to "JOB_FAILED", "job" to "settlement"),
            mapOf("type" to "ETP_CANDIDATES"),
            mapOf("type" to "UNKNOWN", "commodity" to "GC"),
            emptyMap(),
        ).forEach { assertEquals(it.toString(), PushTarget.CommodityList, notificationTarget(it)) }
    }
}
