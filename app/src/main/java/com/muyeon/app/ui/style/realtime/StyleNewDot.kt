package com.muyeon.app.ui.style.realtime

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.muyeon.domain.common.SessionEvents
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.usecase.style.StyleNewDotUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-06 하단 [스타일] 칸 빨간 점(앱에 하나).
 *   · 앱이 앞에 있는 동안(ProcessLifecycleOwner ON_START~ON_STOP) `/style` 소켓을 [OWNER] 이름으로 잡고 `style:new` 를 듣는다.
 *     스타일 탭 화면도 같은 소켓을 따로 잡으므로(StyleFeedViewModel.REALTIME_OWNER) 탭 화면이 놓아도 여기는 끊기지 않는다.
 *   · 새 글(내가 쓴 글 빼고) → 0.5초 모아서 `GET /style/has-new?since=마지막으로 본 시각` — hasNew 일 때만 점(서버 숨김 규칙을 따른다).
 *   · 앱이 앞으로 올 때(처음 켤 때 포함) 한 번 물어 꺼져 있던 동안 올라온 글도 잡는다.
 *   · 스타일 탭이 보이면 점을 끄고 본 시각을 맞춘다. 로그아웃·계정 바뀜이면 점을 끈다.
 */
class StyleNewDot(
    private val realtime: StyleRealtimeSource,
    private val useCase: StyleNewDotUseCase,
    private val tokens: TokenStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _dot = MutableStateFlow(false)
    /** 점을 켤지 — 탭바가 그린다. */
    val dot: StateFlow<Boolean> = _dot.asStateFlow()

    @Volatile private var styleVisible = false
    private var checkJob: Job? = null
    private var installed = false

    /** 앱 시작 때 한 번(MuyeonApplication). */
    fun install() {
        if (installed) return
        installed = true
        scope.launch {
            realtime.events.collect { e ->
                if (e !is StyleRealtimeEvent.New) return@collect
                val me = tokens.myUserId()
                if (me != null && e.authorId == me) return@collect
                scheduleCheck(DEBOUNCE_MS)
            }
        }
        scope.launch {
            SessionEvents.state.drop(1).collect {
                checkJob?.cancel()
                _dot.value = false
                // 소켓 인증 토큰도 새 계정 것으로.
                realtime.restart()
            }
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                realtime.start(OWNER)
                scheduleCheck(0)
            }

            override fun onStop(owner: LifecycleOwner) {
                checkJob?.cancel()
                realtime.stop(OWNER)
            }
        })
    }

    /** 스타일 탭 보임·숨김(StyleFeedViewModel.onVisible·onHidden). 보이면 점을 끄고 본 것으로. */
    fun onStyleVisible(visible: Boolean) {
        styleVisible = visible
        if (!visible) return
        checkJob?.cancel()
        _dot.value = false
        markSeen()
    }

    /** 스타일 탭을 보는 중 새로 받았다 — 그때 최신 글 시각을 본 것으로. */
    fun markSeen() {
        scope.launch { runCatching { useCase.markSeen() } }
    }

    private fun scheduleCheck(delayMs: Long) {
        checkJob?.cancel()
        checkJob = scope.launch {
            if (delayMs > 0) delay(delayMs)
            val epoch = SessionEvents.state.value.epoch
            val dot = runCatching { useCase.check(onTab = styleVisible) }.getOrNull() ?: return@launch
            if (epoch != SessionEvents.state.value.epoch) return@launch
            // 보는 사이 스타일 탭으로 왔으면 점 없음(목록이 새 글을 넣는다).
            _dot.value = dot && !styleVisible
        }
    }

    companion object {
        /** 소켓을 잡는 이름 — 스타일 탭 화면과 따로. */
        const val OWNER = "styleNewDot"
        /** 새 글이 몰려 와도 has-new 는 한 번만. */
        const val DEBOUNCE_MS = 500L
    }
}
