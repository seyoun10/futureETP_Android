package io.github.seyoon.futureetp.spike

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.seyoon.futureetp.core.chart.CandleChart
import io.github.seyoon.futureetp.core.chart.CandleSeries
import io.github.seyoon.futureetp.core.chart.ChartGesture
import io.github.seyoon.futureetp.core.chart.ChartLine
import io.github.seyoon.futureetp.core.chart.ChartViewportState
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.ChartColors
import io.github.seyoon.futureetp.core.theme.FutureEtpTheme
import io.github.seyoon.futureetp.core.theme.LocalUpDownPalette
import io.github.seyoon.futureetp.core.util.formatPrice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.exp
import kotlin.math.pow
import kotlin.random.Random

// C-a 차트 스파이크(TODO 4단계 첫 항목, dev 변형만). 시드 고정 합성 일봉 + 이평선 + rare-level 선 10개 + 롤 음영.
// 가장 과거 봉이 보이면 400ms 뒤 이전 3년(756봉)을 앞에 붙인다. C-a 본 구현 뒤 삭제한다.
// adb shell am start -n io.github.seyoon.futureetp.dev/io.github.seyoon.futureetp.spike.ChartSpikeActivity --ei bars 756

private const val TAG = "ChartSpike"
private const val PAGE = 756
private const val MA_PERIOD = 60
private val LEVELS = listOf(5.0, 10.0, 15.0, 20.0, 25.0)

class ChartSpikeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = intent.getIntExtra("bars", PAGE)
        val maxBars = intent.getIntExtra("maxBars", PAGE * 6)
        setContent { FutureEtpTheme { SpikeScreen(bars, maxBars) } }
    }
}

/** 시드 고정 랜덤 워크. 마지막 봉이 같고 앞쪽만 길어지게 뒤에서부터 만든다 */
private fun synthetic(count: Int): SpikeData {
    val rnd = Random(42)
    val close = DoubleArray(count)
    var p = 80.0
    for (i in count - 1 downTo 0) {
        close[i] = p
        p *= exp(rnd.nextDouble(-0.025, 0.025))
    }
    val open = DoubleArray(count) { if (it == 0) close[0] else close[it - 1] * exp(rnd.nextDouble(-0.004, 0.004)) }
    val high = DoubleArray(count) { maxOf(open[it], close[it]) * (1 + rnd.nextDouble(0.0, 0.015)) }
    val low = DoubleArray(count) { minOf(open[it], close[it]) * (1 - rnd.nextDouble(0.0, 0.015)) }
    val ma = movingAverage(close)
    val bands =
        LEVELS
            .flatMap { level -> listOf(level, -level) }
            .map { d -> DoubleArray(count) { ma[it] * (1 + d / 100) } }
    val hi = DoubleArray(count) { i -> bands.fold(high[i]) { acc, b -> if (b[i].isNaN()) acc else maxOf(acc, b[i]) } }
    val lo = DoubleArray(count) { i -> bands.fold(low[i]) { acc, b -> if (b[i].isNaN()) acc else minOf(acc, b[i]) } }
    // 롤은 분기(63봉)마다 5봉, 마지막 봉 기준으로 같은 자리
    val roll = (0 until count).filter { (count - 1 - it) % 63 < 5 }
    val segments =
        roll.fold(mutableListOf<IntRange>()) { acc, i ->
            val last = acc.lastOrNull()
            if (last != null && last.last == i - 1) acc[acc.size - 1] = last.first..i else acc += i..i
            acc
        }
    return SpikeData(CandleSeries(open, high, low, close, hi, lo), ma, bands, segments)
}

private fun movingAverage(close: DoubleArray): DoubleArray {
    val ma = DoubleArray(close.size) { Double.NaN }
    var sum = 0.0
    for (i in close.indices) {
        sum += close[i]
        if (i >= MA_PERIOD) sum -= close[i - MA_PERIOD]
        if (i >= MA_PERIOD - 1) ma[i] = sum / MA_PERIOD
    }
    return ma
}

private class SpikeData(
    val series: CandleSeries,
    val ma: DoubleArray,
    val bands: List<DoubleArray>,
    val roll: List<IntRange>,
)

@Composable
private fun SpikeScreen(
    initialBars: Int,
    maxBars: Int,
) {
    val state = remember { ChartViewportState() }
    var count by remember { mutableStateOf(initialBars) }
    var data by remember { mutableStateOf(synthetic(initialBars)) }
    var report by remember { mutableStateOf("") }
    var range by remember { mutableStateOf("") }
    var period by remember { mutableStateOf<Int?>(252) }
    var snaps by remember { mutableStateOf(0) }
    var measuring by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        state.showPeriod(252)
        state.setData(count)
    }
    state.onSnap = {
        snaps++
        haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    state.onViewChange = { gesture ->
        Log.i(TAG, "away=$gesture")
        if (gesture == ChartGesture.ZOOM) period = null
    }
    state.onVisibleRange = { r ->
        range = "${r.first}..${r.last}"
        if (r.first == 0 && count < maxBars && !state.locked && !measuring) {
            state.locked = true
            scope.launch {
                val started = System.nanoTime()
                val next = minOf(count + PAGE, maxBars)
                val generated = async(Dispatchers.Default) { synthetic(next) }
                delay(400)
                data = generated.await()
                val shift = next - count
                count = next
                state.setData(next, prepended = shift)
                state.locked = false
                Log.i(TAG, "prepended $shift bars in ${(System.nanoTime() - started) / 1_000_000}ms")
            }
        }
    }

    val lines =
        remember(data) {
            data.bands.mapIndexed { i, b ->
                ChartLine(b, ChartColors.rareLevels[ChartColors.rareLevels.size - 1 - i / 2])
            } + ChartLine(data.ma, ChartColors.movingAverage, 1.5f)
        }

    Column(Modifier.fillMaxSize().background(AppColors.background).safeDrawingPadding()) {
        Text(
            "bars $count · visible $range · snaps $snaps${if (state.locked) " · loading" else ""}\n$report",
            color = AppColors.text,
            fontSize = 12.sp,
            maxLines = 3,
            // 보고 줄 길이가 바뀌어도 아래 버튼 위치가 그대로이게(adb 탭 측정)
            modifier = Modifier.padding(8.dp).height(56.dp),
        )
        Chips(listOf(21, 63, 126, 252, 756, 0), period ?: -1) { bars ->
            period = bars
            state.showPeriod(if (bars == 0) count else bars)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("auto zoom", false) {
                scope.launch {
                    measuring = true
                    report = measure("zoom $count") { autoZoom(state) }
                    measuring = false
                }
            }
            Chip("auto pan", false) {
                scope.launch {
                    measuring = true
                    report = measure("pan $count") { autoPan(state) }
                    measuring = false
                }
            }
            Chip("4000", false) {
                data = synthetic(PAGE * 5 + 220)
                count = PAGE * 5 + 220
                state.setData(count)
            }
        }
        CandleChart(
            state = state,
            series = data.series,
            lines = lines,
            rollSegments = data.roll,
            palette = LocalUpDownPalette.current,
            priceText = { formatPrice(it, 2) },
            modifier = Modifier.fillMaxWidth().weight(1f).padding(8.dp),
        )
    }
}

@Composable
private fun Chips(
    values: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { v -> Chip(if (v == 0) "all" else "$v", v == selected) { onSelect(v) } }
    }
}

@Composable
private fun Chip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        label,
        color = AppColors.text,
        fontSize = 13.sp,
        modifier =
            Modifier
                .background(if (selected) AppColors.surfaceSelected else AppColors.surface)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

/** 자동 동작 중 프레임 간격을 모아 평균 FPS·느린 프레임 수를 낸다 */
private suspend fun measure(
    name: String,
    action: suspend () -> Unit,
): String {
    val frames = mutableListOf<Long>()
    var last = withFrameNanos { it }
    var running = true
    kotlinx.coroutines.coroutineScope {
        launch {
            while (running) {
                val now = withFrameNanos { it }
                frames += now - last
                last = now
            }
        }
        action()
        running = false
    }
    val ms = frames.map { it / 1e6 }
    val avg = ms.average()
    val text =
        "$name: ${frames.size} frames, avg %.1fms (%.0f fps), max %.1fms, >17ms %d, >34ms %d".format(
            avg,
            1000 / avg,
            ms.max(),
            ms.count { it > 17 },
            ms.count { it > 34 },
        )
    Log.i(TAG, text)
    return text
}

private const val AUTO_FRAMES = 120

/** '전체'에서 최소 봉 수까지 확대했다가 되돌린다(핀치와 같은 경로: 손가락 가운데 고정) */
private suspend fun autoZoom(state: ChartViewportState) {
    state.showPeriod(state.count)
    state.beginGesture(ChartGesture.ZOOM)
    val x = state.plotWidth * 0.8f
    val factor = (state.count / 20.0).pow(1.0 / AUTO_FRAMES).toFloat()
    repeat(AUTO_FRAMES) {
        withFrameNanos { }
        state.pinch(factor, x, x)
    }
    repeat(AUTO_FRAMES) {
        withFrameNanos { }
        state.pinch(1 / factor, x, x)
    }
    state.endGesture()
}

/** 1년(252봉) 창으로 과거 쪽으로 끌었다가 되돌린다 */
private suspend fun autoPan(state: ChartViewportState) {
    state.showPeriod(252)
    state.beginGesture(ChartGesture.PAN)
    val step = state.plotWidth / 40
    repeat(AUTO_FRAMES) {
        withFrameNanos { }
        state.pan(step)
    }
    repeat(AUTO_FRAMES) {
        withFrameNanos { }
        state.pan(-step)
    }
    state.endGesture()
}
