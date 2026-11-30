package io.github.seyoon.futureetp.core.push

import io.github.seyoon.futureetp.core.api.AppError
import io.github.seyoon.futureetp.core.api.AppErrorCode
import io.github.seyoon.futureetp.core.api.model.DeviceRegistration
import io.github.seyoon.futureetp.core.api.model.Platform
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// RN `PushRegistration.test.tsx`·`registerPushDevice.test.ts`와 같은 경우를 본다. 실패 로그(android.util.Log) 때문에 Robolectric
@RunWith(RobolectricTestRunner::class)
class DeviceRegistrarTest {
    private class Fixture(
        var token: String? = "token-1",
        var error: AppError? = null,
    ) {
        val sent = mutableListOf<DeviceRegistration>()
        val registrar =
            DeviceRegistrar(
                tokenSource = { token },
                register = { body ->
                    sent += body
                    error?.let { throw it }
                },
                appVersion = "aos-1.0.0",
            )
    }

    private val network = AppError(AppErrorCode.NETWORK, "offline")

    @Test
    fun registersOncePerProcessWithAndroidPlatformAndAosVersion() =
        runTest {
            val f = Fixture()
            f.registrar.registerOnce()
            f.registrar.registerOnce()
            assertEquals(listOf(DeviceRegistration("token-1", Platform.ANDROID, "aos-1.0.0")), f.sent)
        }

    @Test
    fun registersWithoutTokenWhenNoneIsAvailable() =
        runTest {
            val f = Fixture(token = null)
            f.registrar.registerOnce()
            assertEquals(listOf<String?>(null), f.sent.map { it.pushToken })
        }

    @Test
    fun retriesOnNextCallAfterFailure() =
        runTest {
            val f = Fixture(error = network)
            f.registrar.registerOnce()
            f.error = null
            f.registrar.registerOnce()
            f.registrar.registerOnce()
            assertEquals(2, f.sent.size)
        }

    @Test
    fun registersAgainAfterNewKeyIsSaved() =
        runTest {
            val f = Fixture()
            f.registrar.registerOnce()
            f.registrar.onKeySaved()
            assertEquals(2, f.sent.size)
        }

    @Test
    fun newTokenIsSentOnlyWhenDifferentFromLastSent() =
        runTest {
            val f = Fixture()
            f.registrar.registerOnce()
            f.registrar.onNewToken("token-1")
            f.registrar.onNewToken("")
            f.registrar.onNewToken("token-2")
            f.registrar.onNewToken("token-2")
            assertEquals(listOf("token-1", "token-2"), f.sent.map { it.pushToken })
        }

    @Test
    fun failedNewTokenIsSentAgainNextTime() =
        runTest {
            val f = Fixture(error = network)
            f.registrar.onNewToken("token-2")
            f.error = null
            f.registrar.onNewToken("token-2")
            assertEquals(listOf("token-2", "token-2"), f.sent.map { it.pushToken })
        }
}
