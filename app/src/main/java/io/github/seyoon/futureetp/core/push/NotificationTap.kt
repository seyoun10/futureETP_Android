package io.github.seyoon.futureetp.core.push

import io.github.seyoon.futureetp.core.api.model.CommodityCode

/** 알림을 눌렀을 때 갈 곳(RN `notificationHref`, D-029, screens.md X) */
sealed interface PushTarget {
    /** A 원자재 목록 */
    data object CommodityList : PushTarget

    /** 그 원자재의 C(C-a 탭). 백스택은 A → C */
    data class Commodity(
        val code: CommodityCode,
    ) : PushTarget
}

/** 서버 알림 `data` 키(RN `packages/shared/src/push.ts`) */
object PushData {
    const val TYPE = "type"
    const val COMMODITY = "commodity"
    const val RARE_LEVEL = "RARE_LEVEL"
}

/** rare-level 알림이고 원자재 코드가 맞으면 C, 그 밖(운영 알림·모르는 type)은 A */
fun notificationTarget(data: Map<String, String?>): PushTarget {
    if (data[PushData.TYPE] != PushData.RARE_LEVEL) return PushTarget.CommodityList
    val code = CommodityCode.entries.firstOrNull { it.name == data[PushData.COMMODITY] }
    return code?.let(PushTarget::Commodity) ?: PushTarget.CommodityList
}
