package com.muyeon.app.ui.common

import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * ★ 2026-12-20 바뀌는 투명도는 이것만 쓴다 — `Modifier.alpha(값)` 대신.
 *   Compose 1.7(BOM 2024.12.01)에서 `clip(...)` 등 다른 층 뒤에 붙은 `Modifier.alpha(값)` 의 값이 1 로 바뀌면
 *   앞 층(바탕색 · 글자)이 통째로 안 그려진다(실기기 갤럭시 · 시트 안팎 모두 재현, SheetAlphaProbe).
 *   [닫기][적용] 의 [적용] 처럼 "고르면 켜지는" 버튼이 켜지는 순간 사라지던 원인.
 *   그리는 단계에서 값을 읽는 graphicsLayer { } 는 이 문제가 없다.
 */
@Stable
fun Modifier.fadeAlpha(value: Float): Modifier = graphicsLayer { alpha = value }
