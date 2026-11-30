package io.github.seyoon.futureetp.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import io.github.seyoon.futureetp.AppContainer
import io.github.seyoon.futureetp.core.push.PushTarget
import io.github.seyoon.futureetp.core.push.rememberNotificationPermission

/**
 * 키가 있으면 앱을 열 때 기기를 등록하고 알림 권한을 아직 안 받았으면 한 번 묻는다. 거부돼도 등록한다(RN `PushRegistration`).
 * 새 키를 저장하면 다시 등록한다
 */
@Composable
internal fun PushRegistration(container: AppContainer) {
    val permission = rememberNotificationPermission()
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(permission.status) {
        val status = permission.status ?: return@LaunchedEffect
        if (asked) return@LaunchedEffect
        asked = true
        if (!status.granted && status.canAsk) permission.request()
    }
    LaunchedEffect(Unit) {
        container.deviceRegistrar.registerOnce()
        container.credentials.keySaves.collect { container.deviceRegistrar.onKeySaved() }
    }
}

/** 알림을 누르면 rare-level은 A → C(C-a), 그 밖은 A로 백스택을 바꾼다(screens.md X). 키가 거절돼 B-b면 키를 넣은 뒤 간다 */
@Composable
internal fun PushTapHandler(
    container: AppContainer,
    backStack: NavBackStack<NavKey>,
    rejected: Boolean,
) {
    val target by container.pushTaps.collectAsStateWithLifecycle()
    LaunchedEffect(target, rejected) {
        val current = target ?: return@LaunchedEffect
        if (rejected) return@LaunchedEffect
        container.pushTaps.value = null
        while (backStack.size > 1) backStack.removeLastOrNull()
        if (current is PushTarget.Commodity) backStack.add(AppKey.Commodity(current.code))
    }
}
