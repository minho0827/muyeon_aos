package com.muyeon.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors

/**
 * ★ 2026-11-08 컬리 방식 흰 위 바 — 왼쪽 DANCE 로고 · 가운데 [center](알약 토글) · 오른쪽 [actions].
 *   홈([강사 | 레슨])과 캐스팅 탭([캐스팅 | 공연])이 같이 쓴다. 흰 바라 상태바 아이콘은 검정.
 */
@Composable
fun BrandTopBar(modifier: Modifier = Modifier, center: @Composable () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val view = LocalView.current
    if (!view.isInEditMode) DisposableEffect(Unit) {
        (view.context as? android.app.Activity)?.window?.let { w ->
            androidx.core.view.WindowCompat.getInsetsController(w, view).isAppearanceLightStatusBars = true
        }
        onDispose { }
    }
    Box(modifier.fillMaxWidth().background(AppColors.Surface).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            // DANCE 로고 — 웹 앱 아이콘(muyeon-front public/logo512.png)의 글자 부분을 잘라 넣었다(사용자 요청 2026-11-08).
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(R.drawable.logo_dance), stringResource(R.string.home_logo),
                modifier = Modifier.height(24.dp),
            )
            // ★ 12-18 가운데 칸과 오른쪽 아이콘 사이 최소 12dp(왼쪽 로고와는 8dp) — 폭 360 화면에서 토글이 P 동전에 붙어 보였다.
            Box(Modifier.weight(1f).padding(start = 8.dp, end = 12.dp), contentAlignment = Alignment.Center) { center() }
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

