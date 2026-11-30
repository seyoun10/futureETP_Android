package io.github.seyoon.futureetp.core.push

import android.util.Log
import io.github.seyoon.futureetp.core.api.AppError
import io.github.seyoon.futureetp.core.api.model.DeviceRegistration
import io.github.seyoon.futureetp.core.api.model.Platform
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 푸시 토큰·플랫폼·앱 버전을 `PUT /v1/devices`로 등록한다(product.md 푸시, D-037, D-120. RN `PushRegistration.tsx`).
 * - [registerOnce]: 키가 있는 동안 프로세스당 한 번. 실패하면 다음에 부를 때 다시 한다. 새 키를 저장하면 [onKeySaved]로 다시 등록하게 한다
 * - [onNewToken]: FCM 토큰이 바뀌면 마지막으로 보낸 토큰과 다를 때만 보낸다
 * 실패는 로그만 남긴다(변경 요청이라 자동 재시도 없음, D-072)
 */
class DeviceRegistrar(
    private val tokenSource: PushTokenSource,
    private val register: suspend (DeviceRegistration) -> Unit,
    /** `aos-<버전>`(AOS-002) */
    private val appVersion: String,
) {
    private val mutex = Mutex()
    private var registered = false
    private var lastToken: String? = null

    suspend fun registerOnce() {
        mutex.withLock {
            if (registered) return
            val token = tokenSource.token()
            if (send(token)) {
                registered = true
                lastToken = token
            }
        }
    }

    /** 새 키로 다시 등록하게 한다(RN은 접근 키가 바뀌면 다시 등록) */
    suspend fun onKeySaved() {
        mutex.withLock { registered = false }
        registerOnce()
    }

    suspend fun onNewToken(token: String) {
        mutex.withLock {
            if (token.isBlank() || token == lastToken) return
            lastToken = token
            if (!send(token)) lastToken = null
        }
    }

    private suspend fun send(token: String?): Boolean =
        try {
            register(DeviceRegistration(pushToken = token, platform = Platform.ANDROID, appVersion = appVersion))
            true
        } catch (e: AppError) {
            Log.w(TAG, "device registration failed: ${e.code}")
            false
        }

    private companion object {
        const val TAG = "DeviceRegistrar"
    }
}
