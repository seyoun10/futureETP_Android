package io.github.seyoon.futureetp.feature.commodity.etp

import io.github.seyoon.futureetp.core.api.model.EtpList
import io.github.seyoon.futureetp.core.api.model.EtpMarket
import io.github.seyoon.futureetp.core.api.model.EtpSummary
import io.github.seyoon.futureetp.core.api.model.EtpType
import io.github.seyoon.futureetp.core.api.model.FxHedge
import java.time.Instant

fun etp(
    name: String,
    market: EtpMarket = EtpMarket.KRX,
    type: EtpType = EtpType.ETF,
    leverage: Double = 1.0,
    fxHedge: FxHedge = FxHedge.HEDGED,
    tickers: List<String> = emptyList(),
    aum: Double? = null,
    avgTradingValue: Double? = null,
    id: String = name,
): EtpSummary = EtpSummary(id, market, type, leverage, fxHedge, name, tickers, aum, avgTradingValue)

/** RN `EtpListScreen.test.tsx`의 천연가스 목록 */
val NG_ETPS =
    EtpList(
        asOf = Instant.parse("2026-10-28T10:56:05Z"),
        etps =
            listOf(
                etp(
                    "United States Natural Gas",
                    market = EtpMarket.US,
                    fxHedge = FxHedge.NA,
                    tickers = listOf("UNG"),
                    aum = 1_234_567_890.0,
                    avgTradingValue = 12_345_678.0,
                    id = "ung",
                ),
                etp(
                    "삼성 레버리지 천연가스 선물 ETN",
                    type = EtpType.ETN,
                    leverage = 2.0,
                    fxHedge = FxHedge.UNHEDGED,
                    tickers = listOf("530031", "530032"),
                    aum = 155_501_500_000.0,
                    id = "etn",
                ),
                etp(
                    "KODEX 천연가스선물(H)",
                    tickers = listOf("271060"),
                    aum = 35_893_665_344.0,
                    avgTradingValue = 867_291_785.0,
                    id = "kodex",
                ),
            ),
    )
