package com.muyeon.app.ui.gift

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.main.tabBarBottomPadding
import org.koin.compose.koinInject

/**
 * ★ 2026-12-08 앱 루트(MainActivity)에 한 번 — 달성 팝업과 요청 결과 알림을 어느 화면 위에든 그린다.
 *   값은 앱 하나짜리 [GiftGoalObserver] 의 StateFlow 를 그대로 본다.
 */
@Composable
fun GiftGoalHost(observer: GiftGoalObserver = koinInject()) {
    val popup by observer.popup.collectAsStateWithLifecycle()
    val toast by observer.toast.collectAsStateWithLifecycle()
    when (val p = popup) {
        GiftPopupUiState.Hidden -> Unit
        is GiftPopupUiState.Open -> GiftGoalDialog(p, onLater = observer::dismiss, onRequest = observer::request)
    }
    val t = toast
    val data = t?.let {
        val text = when (it.kind) {
            GiftToast.Kind.REQUESTED -> stringResource(R.string.gift_request_done)
            GiftToast.Kind.PHONE_REQUIRED -> stringResource(R.string.gift_phone_required)
            GiftToast.Kind.CLOSED -> stringResource(R.string.benefits_event_closed)
            GiftToast.Kind.FAILED -> it.message ?: stringResource(R.string.common_error_server)
        }
        MuyeonToastData(it.seq, text)
    }
    Box(Modifier.fillMaxSize()) {
        MuyeonToastHost(data, Modifier.align(Alignment.BottomCenter), bottomPadding = tabBarBottomPadding())
    }
}
