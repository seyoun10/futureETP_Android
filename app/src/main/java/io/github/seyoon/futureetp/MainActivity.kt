package io.github.seyoon.futureetp

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.seyoon.futureetp.core.push.PushData
import io.github.seyoon.futureetp.core.push.ensurePushChannels
import io.github.seyoon.futureetp.core.push.notificationTarget
import io.github.seyoon.futureetp.core.settings.DisplaySettings
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.FutureEtpTheme
import io.github.seyoon.futureetp.core.ui.lockPortrait
import io.github.seyoon.futureetp.navigation.AppNavigation

/** AppCompatActivity라야 Android 12 이하에서도 앱 안 언어가 적용된다(AOS-015) */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 시작할 때 세로로 잠근다(RN 루트 _layout, D-076)
        lockPortrait()
        val container = (application as FutureEtpApplication).container
        // 처음 실행이면 기기 언어로 앱 언어를 정해 둔다. 바뀌면 Activity가 한 번 다시 만들어진다(AOS-015)
        container.appLocale.ensureDefault()
        // 알림 채널 이름을 앱 언어로 맞춘다. 권한을 묻기 전에 채널이 있어야 한다(RN PushRegistration)
        ensurePushChannels(this)
        // 다시 만들어진 Activity(회전·언어)나 최근 앱에서 연 것은 예전 알림 탭을 다시 처리하지 않는다
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
            handlePushTap(intent)
        }
        setContent {
            // 표시 설정을 읽기 전에는 빈 배경이다. 기본값으로 먼저 그렸다가 색이 바뀌며 깜빡이지 않게 한다(AOS-014)
            val display: DisplaySettings? by container.displaySettings.settings
                .collectAsStateWithLifecycle(initialValue = null)
            val current = display
            if (current == null) {
                Box(Modifier.fillMaxSize().background(AppColors.background))
            } else {
                FutureEtpTheme(upDownStyle = current.upDownStyle) {
                    AppNavigation(container)
                }
            }
        }
    }

    /** singleTask라 앱이 떠 있을 때 알림을 누르면 여기로 온다 */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handlePushTap(intent)
    }

    /** 알림 탭이면(서버 알림은 모두 `type`이 있다) 갈 곳을 넘기고 extras를 지운다 */
    private fun handlePushTap(intent: Intent) {
        val extras = intent.extras ?: return
        if (!extras.containsKey(PushData.TYPE)) return
        val data = extras.keySet().associateWith { extras.getString(it) }
        (application as FutureEtpApplication).container.pushTaps.value = notificationTarget(data)
        intent.removeExtra(PushData.TYPE)
        setIntent(intent)
    }
}
