package com.muyeon.app.ui.performance.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.domain.model.performance.BookingSite
import kotlinx.coroutines.delay

/** 안내를 읽을 시간을 주고 나간다. */
private const val BOOKING_LEAVE_MS = 1_500L

/** ★ 12-11 예매하러 나갈 주소 — 누르면 안내를 먼저 띄운다. 기다리는 동안 또 눌러도 한 번만. */
class BookingLeaveState {
    var url by mutableStateOf<String?>(null)
        private set
    var seq by mutableLongStateOf(0L)
        private set

    fun start(target: String) {
        if (url != null) return
        seq++
        url = target
    }

    fun done() { url = null }
}

/** "○○ 사이트로 이동합니다. 예매·결제는 …" 알림을 띄우고 잠시 뒤 [onOpen]. 그 전에 화면을 나가면 열지 않는다. */
@Composable
fun BookingLeaveToast(state: BookingLeaveState, onOpen: (String) -> Unit, modifier: Modifier = Modifier, bottomPadding: Dp) {
    val open by rememberUpdatedState(onOpen)
    val url = state.url
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    val site = url?.let { BookingSite.name(it) }
    val message = stringResource(R.string.performance_booking_notice, site?.let { stringResource(R.string.performance_booking_site, it) } ?: stringResource(R.string.performance_booking_site_unknown))
    LaunchedEffect(url) {
        url ?: return@LaunchedEffect
        toast = MuyeonToastData(state.seq, message)
        delay(BOOKING_LEAVE_MS)
        open(url)
        state.done()
    }
    MuyeonToastHost(toast, modifier, bottomPadding)
}
