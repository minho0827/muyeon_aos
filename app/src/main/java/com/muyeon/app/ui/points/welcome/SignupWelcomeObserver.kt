package com.muyeon.app.ui.points.welcome

import android.content.Context
import com.muyeon.app.ui.common.NativeHttp
import com.muyeon.domain.common.SessionEvents
import com.muyeon.domain.common.TokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

interface SignupWelcomeRepository {
    /** 읽지 못하면 null. */
    suspend fun get(): SignupWelcome?
    suspend fun seen()
}

class SignupWelcomeApi(context: Context) : SignupWelcomeRepository {
    private val http = NativeHttp(context)
    override suspend fun get(): SignupWelcome? = http.get("/points/signup-welcome").getOrNull()?.let(SignupWelcome::parse)
    override suspend fun seen() { http.call("/points/signup-welcome/seen", "POST") }
}

/** 시트 상태 — [Open] 이면 띄운다. */
sealed interface SignupWelcomeUiState {
    data object Hidden : SignupWelcomeUiState
    data class Open(val amount: Long, val quoteCost: Long) : SignupWelcomeUiState
}

/**
 * ★ 2026-12-20 가입 축하 시트 — 앱에 하나(Koin single). 메인 화면이 앞으로 올 때(로그인하고 돌아옴 포함) [check].
 *  한 회원은 앱이 켜져 있는 동안 한 번만 묻는다(답을 받았으면 — 실패면 다음에 다시). 띄우면 바로 seen(다시 안 뜸).
 */
class SignupWelcomeObserver(
    private val repo: SignupWelcomeRepository,
    private val tokens: TokenStore,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val _state = MutableStateFlow<SignupWelcomeUiState>(SignupWelcomeUiState.Hidden)
    val state: StateFlow<SignupWelcomeUiState> = _state.asStateFlow()

    private var job: Job? = null
    private var askedFor: Long? = null

    fun check() {
        if (!tokens.isLoggedIn) return
        val me = tokens.myUserId() ?: return
        if (askedFor == me || job?.isActive == true || _state.value is SignupWelcomeUiState.Open) return
        job = scope.launch {
            val epoch = SessionEvents.state.value.epoch
            val w = repo.get() ?: return@launch
            if (epoch != SessionEvents.state.value.epoch || tokens.myUserId() != me) return@launch
            askedFor = me
            if (!SignupWelcome.shows(w)) return@launch
            _state.value = SignupWelcomeUiState.Open(w.amount, w.quoteCost)
            repo.seen()
        }
    }

    fun close() { _state.value = SignupWelcomeUiState.Hidden }

    /** 디버그 빌드 기기 시험 전용 — 서버 없이 띄운다. */
    fun debugShow(amount: Long, quoteCost: Long) {
        job?.cancel()
        _state.value = SignupWelcomeUiState.Open(amount, quoteCost)
    }
}
