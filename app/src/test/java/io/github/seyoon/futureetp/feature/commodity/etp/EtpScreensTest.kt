package io.github.seyoon.futureetp.feature.commodity.etp

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.seyoon.futureetp.core.api.model.AppLanguage
import io.github.seyoon.futureetp.core.api.model.CommodityCode
import io.github.seyoon.futureetp.core.api.model.EtpDetail
import io.github.seyoon.futureetp.core.api.model.EtpList
import io.github.seyoon.futureetp.core.api.model.EtpMarket
import io.github.seyoon.futureetp.core.api.model.EtpSeries
import io.github.seyoon.futureetp.core.api.model.EtpType
import io.github.seyoon.futureetp.core.api.model.FxHedge
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

// RN `EtpListScreen.test.tsx`·`EtpDetailScreen.test.tsx`와 같은 사례. 필터 5줄과 행이 모두 보이게 화면을 길게 둔다
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "ko-w411dp-h1600dp")
class EtpScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<String>()

    private fun showList(data: EtpList = NG_ETPS) {
        val vm = EtpListViewModel(fetch = { data })
        compose.setContent { EtpListTab(vm, onOpenEtp = { opened += it }) }
        compose.waitForIdle()
    }

    private fun assertOrder(vararg titles: String) {
        val tops = titles.map { compose.onNodeWithText(it).getBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
    }

    /** 이름이 [group]인 세그먼트 묶음 안의 [label] 선택지 */
    private fun segment(
        group: String,
        label: String,
    ) = compose.onNode(hasText(label) and hasAncestorDescription(group))

    private fun hasAncestorDescription(label: String) = hasAnyAncestor(hasContentDescription(label))

    @Test
    fun defaultSortShowsRowsAndAttributes() {
        showList()
        assertOrder("KODEX 천연가스선물(H)", "삼성 레버리지 천연가스 선물 ETN", "UNG  United States Natural Gas")
        compose.onNodeWithText("KRX · ETF · 1x · 환헤지").assertIsDisplayed()
        compose.onNodeWithText("KRX · ETN · 2x · 환노출").assertIsDisplayed()
        compose.onNodeWithText("US · ETF · 1x · 해당 없음").assertIsDisplayed()
    }

    @Test
    fun valueSortsAppendTheValue() {
        showList()
        segment("정렬", "순자산").performClick()
        assertOrder("삼성 레버리지 천연가스 선물 ETN", "KODEX 천연가스선물(H)")
        compose.onNodeWithText("KRX · ETN · 2x · 환노출 · 순자산 1,555억 원").assertIsDisplayed()
        compose.onNodeWithText("US · ETF · 1x · 해당 없음 · 순자산 $1.2B").assertIsDisplayed()

        segment("정렬", "거래대금").performClick()
        assertOrder("KODEX 천연가스선물(H)", "삼성 레버리지 천연가스 선물 ETN")
        compose.onNodeWithText("KRX · ETF · 1x · 환헤지 · 거래대금 9억 원").assertIsDisplayed()
        compose.onNodeWithText("KRX · ETN · 2x · 환노출 · 거래대금 —").assertIsDisplayed()
        compose.onNodeWithText("US · ETF · 1x · 해당 없음 · 거래대금 $12.3M").assertIsDisplayed()
    }

    @Test
    fun filtersNarrowRowsAndShowNoMatch() {
        showList()
        segment("시장", "US").performClick()
        compose.onNodeWithText("UNG  United States Natural Gas").assertIsDisplayed()
        compose.onNodeWithText("KODEX 천연가스선물(H)").assertDoesNotExist()

        segment("배수", "2x").performClick()
        compose.onNodeWithText("조건에 맞는 상품이 없습니다.").assertIsDisplayed()

        segment("시장", "전체").performClick()
        compose.onNodeWithText("삼성 레버리지 천연가스 선물 ETN").assertIsDisplayed()
        compose.onNodeWithText("UNG  United States Natural Gas").assertDoesNotExist()
    }

    @Test
    fun tappingRowOpensDetail() {
        showList()
        compose.onNodeWithText("KODEX 천연가스선물(H)").performClick()
        assertEquals(listOf("kodex"), opened)
    }

    @Test
    fun emptyListShowsMessage() {
        showList(EtpList(asOf = null, etps = emptyList()))
        compose.onNodeWithText("이 원자재의 ETP가 없습니다.").assertIsDisplayed()
    }

    private val detail =
        EtpDetail(
            id = "etn",
            market = EtpMarket.KRX,
            type = EtpType.ETN,
            leverage = 2.0,
            fxHedge = FxHedge.UNHEDGED,
            name = "삼성 레버리지 천연가스 선물 ETN",
            tickers = listOf("530031", "530032"),
            aum = null,
            avgTradingValue = null,
            commodityCode = CommodityCode.NG,
            nameLang = AppLanguage.KO,
            issuer = "삼성증권",
            underlyingIndex = null,
            expenseRatio = 0.5,
            issuerUrl = "https://example.com/etn",
            listedDate = LocalDate.of(2021, 3, 16),
            series =
                listOf(
                    EtpSeries("530031", "A", LocalDate.of(2027, 3, 15)),
                    EtpSeries("530032", "B", LocalDate.of(2031, 3, 15)),
                ),
            collectedAt = Instant.parse("2026-10-28T10:56:05Z"),
        )

    private fun showDetail(etp: EtpDetail): MutableList<String> {
        val uris = mutableListOf<String>()
        val handler =
            object : UriHandler {
                override fun openUri(uri: String) {
                    uris += uri
                }
            }
        val vm = EtpDetailViewModel(fetch = { etp })
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides handler) {
                EtpDetailRoute(vm, onBack = {})
            }
        }
        compose.waitForIdle()
        return uris
    }

    @Test
    fun detailShowsFieldsAndSeriesLines() {
        showDetail(detail)
        compose.onNodeWithText("삼성 레버리지 천연가스 선물 ETN").assertIsDisplayed()
        compose.onNodeWithText("천연가스").assertIsDisplayed()
        compose.onNodeWithText("2x").assertIsDisplayed()
        compose.onNodeWithText("0.5%").assertIsDisplayed()
        compose.onNodeWithText("2021-03-16").assertIsDisplayed()
        compose.onNodeWithText("A 시리즈 · 530031 · 만기 2027-03-15\nB 시리즈 · 530032 · 만기 2031-03-15").assertIsDisplayed()
    }

    @Test
    fun detailOpensIssuerPageAndDashesMissingValues() {
        val uris = showDetail(detail)
        compose.onNodeWithText("—").assertIsDisplayed()
        compose.onNodeWithText("운용사 페이지 열기 ↗").performClick()
        assertEquals(listOf("https://example.com/etn"), uris)
    }

    @Test
    fun detailHidesNonWebIssuerUrl() {
        showDetail(detail.copy(issuerUrl = "javascript:alert(1)"))
        compose.onNodeWithText("운용사 페이지 열기 ↗").assertDoesNotExist()
    }
}
