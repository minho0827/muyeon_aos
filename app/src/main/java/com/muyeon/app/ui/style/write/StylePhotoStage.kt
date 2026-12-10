package com.muyeon.app.ui.style.write

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** ★ 2026-12-10 사진 자리(화면 폭 정사각형) — 고르기·태그 단계가 같은 자리·같은 크기로 쓴다. */
@Composable
fun StylePhotoStage(background: Color, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxWidth().aspectRatio(1f).background(background), contentAlignment = Alignment.Center, content = content)
}

/** 사진 자리 안에 [aspect](폭/높이) 사진을 통째로 맞춘 크기 — 자리에 대한 (폭, 높이) 비율. */
fun styleStageFraction(aspect: Float): Pair<Float, Float> = if (aspect >= 1f) 1f to 1f / aspect else aspect to 1f

/** [styleStageFraction] 크기로 — 부모가 가운데로 놓는다. */
fun Modifier.styleStageFrame(aspect: Float): Modifier =
    styleStageFraction(aspect).let { (w, h) -> fillMaxWidth(w).fillMaxHeight(h) }
