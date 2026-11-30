package io.github.seyoon.futureetp.core.push

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** 기기의 FCM 토큰(D-037). 받지 못하면 null */
fun interface PushTokenSource {
    suspend fun token(): String?
}

/**
 * Firebase 구현. `google-services.json` 없이 빌드했거나(CI, AOS-023) 토큰 받기가 실패하면 null이라
 * 기기는 토큰 없이 등록된다(RN `registerPushDevice`는 실패를 던지지만 서버 기기 행은 D-120대로 토큰 없이도 만든다)
 */
class FirebasePushTokenSource(
    private val context: Context,
) : PushTokenSource {
    override suspend fun token(): String? {
        if (FirebaseApp.getApps(context).isEmpty()) return null
        return suspendCancellableCoroutine { cont ->
            // FID 등록(register)이 아니라 등록 토큰을 쓴다. 서버·RN이 토큰 기준이라서다(D-146, AOS-023)
            @Suppress("DEPRECATION")
            FirebaseMessaging
                .getInstance()
                .token
                .addOnCompleteListener { task ->
                    val token = if (task.isSuccessful) task.result else null
                    if (!task.isSuccessful) Log.w(TAG, "failed to get push token", task.exception)
                    cont.resume(token?.takeIf { it.isNotBlank() })
                }
        }
    }

    private companion object {
        const val TAG = "PushTokenSource"
    }
}
