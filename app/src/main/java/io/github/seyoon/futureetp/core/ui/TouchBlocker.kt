package io.github.seyoon.futureetp.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * 감싼 화면 위에 겹쳐 모든 터치를 막는 투명 덮개(A 당겨서 새로고침 D-138, C 차트 과거 데이터 받기 D-139).
 * 투명이라 아래 로딩 표시는 보인다. Android 시스템 뒤로 버튼은 OS 동작이라 막지 않는다
 */
@Composable
fun TouchBlocker(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
    )
}
