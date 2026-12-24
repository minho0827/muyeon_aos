package com.muyeon.app.ui.bitconsult.room

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.muyeon.app.R
import com.muyeon.app.navigation.NativeRoutes
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.result.ResultKeys
import com.muyeon.app.theme.MuyeonTheme
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.main.MainActivity
import com.muyeon.app.webview.NativeActionRouter
import org.json.JSONObject
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-25 비트 상담 방 — [BitConsultContract] 로 연다(완료 화면 · 요청 상세).
 *   견적서 정리가 바뀔 수 있으므로 닫히면 늘 QUOTES 를 돌려준다. [견적서 보기]면 결과에 표시하고 닫는다(여는 쪽이 요청 상세로 간다).
 *   대화가 시스템 바 뒤까지 지나가야 해서 setEdgeContent 대신 직접 여백을 준다(ResultActivity 가 edge-to-edge 를 켠다).
 */
class BitConsultActivity : ResultActivity() {
    override val defaultResultKeys = setOf(ResultKeys.QUOTES)

    private var toast by mutableStateOf<MuyeonToastData?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MuyeonTheme {
                val vm: BitConsultRoomViewModel = koinViewModel()
                LaunchedEffect(vm) {
                    lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.events.collect { handle(it, sheetOpen = (vm.state.value as? RoomUiState.Content)?.sheet != null) } }
                }
                Box(Modifier.fillMaxSize()) {
                    BitConsultRoomScreen(vm, onBack = ::finish, onProfile = ::openProfile)
                    MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding(), bottomPadding = TOAST_BOTTOM)
                }
            }
        }
    }

    private fun handle(e: RoomEvent, sheetOpen: Boolean) = when (e) {
        is RoomEvent.Message -> show(e.text ?: getString(R.string.common_error_network), sheetOpen)
        RoomEvent.NoteAdded -> show(getString(R.string.bitc_note_added), sheetOpen)
        RoomEvent.OpenQuote -> { putResultFlag(BitConsultContract.FLAG_OPEN_QUOTE); finish() }
    }

    /** 입력칸 위 알림 — 창(다른 윈도우)이 떠 있으면 가려지므로 그때만 시스템 알림. */
    private fun show(text: String, sheetOpen: Boolean) {
        if (sheetOpen) Toast.makeText(this, text, Toast.LENGTH_SHORT).show() else toast = MuyeonToastData(System.nanoTime(), text)
    }

    /** 앱에 있는 강사 · 학원 상세를 이 화면 위에 연다. 앱 화면 표에 없는 주소만 셸로 넘긴다. */
    private fun openProfile(path: String) {
        val target = NativeRoutes.resolve(path) as? NativeRoutes.Target.Action
        if (target != null && NativeActionRouter.open(this, target.action, JSONObject(target.data))) return
        MainActivity.openPath(this, path)
    }
}

/** 입력칸과 답 아래 칩 한 줄을 가리지 않는 높이. */
private val TOAST_BOTTOM = 148.dp
