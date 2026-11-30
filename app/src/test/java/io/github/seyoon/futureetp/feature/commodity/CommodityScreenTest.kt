package io.github.seyoon.futureetp.feature.commodity

import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.seyoon.futureetp.core.api.model.CommodityCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

// C 화면 [⟲]와 가로 모드(screens.md C 가로 모드, D-076, D-103)
@RunWith(RobolectricTestRunner::class)
class CommodityScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var rotations = 0

    private fun show(tab: CommodityTab) {
        compose.setContent {
            CommodityScreen(
                CommodityCode.NG,
                CommodityTitleState(),
                tab,
                onSelectTab = {},
                footer = TabFooter.Collected(Instant.parse("2026-10-28T10:56:05Z")),
                busy = false,
                nav = CommodityNav(onBack = {}, onOpenSettings = {}, onOpenEtp = {}),
                onRotate = if (tab == CommodityTab.ETPS) null else ({ rotations++ }),
            ) { Text("내용") }
        }
    }

    @Test
    @Config(qualifiers = "ko-w400dp-h800dp")
    fun portraitShowsTabBarFooterAndRotateButton() {
        show(CommodityTab.DISPARITY)
        compose.onNodeWithText("월물커브").assertIsDisplayed()
        compose.onNodeWithText("기준", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("가로/세로 전환").performClick()
        assertEquals(1, rotations)
    }

    @Test
    @Config(qualifiers = "ko-w400dp-h800dp")
    fun etpTabHasNoRotateButton() {
        show(CommodityTab.ETPS)
        compose.onNodeWithContentDescription("가로/세로 전환").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ko-w800dp-h400dp")
    fun landscapeKeepsOnlyTitleBarAndContent() {
        show(CommodityTab.CURVE)
        compose.onNodeWithText("내용").assertIsDisplayed()
        compose.onNodeWithContentDescription("가로/세로 전환").assertIsDisplayed()
        compose.onNodeWithText("월물커브").assertDoesNotExist()
        compose.onNodeWithText("기준", substring = true).assertDoesNotExist()
    }

    @Test
    fun rotateLocksLandscapeAndEtpTabReturnsToPortrait() {
        var tab by mutableStateOf(CommodityTab.CONTRACTS)
        var rotate: (() -> Unit)? = null
        compose.setContent { rotate = rememberRotate(tab) }
        compose.runOnIdle { rotate!!() }
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, compose.activity.requestedOrientation)

        tab = CommodityTab.ETPS
        compose.waitForIdle()
        assertNull(rotate)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, compose.activity.requestedOrientation)
    }
}
