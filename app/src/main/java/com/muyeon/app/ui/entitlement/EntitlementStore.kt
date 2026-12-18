package com.muyeon.app.ui.entitlement

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.muyeon.domain.common.SessionEvents
import com.muyeon.domain.common.TokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * ★ 2026-12-16 무료 횟수·유료 판정 — 앱에 하나(Koin single). 화면은 이 값만 본다(판단을 화면에 두지 않는다).
 *   · [snapshot]: GET /me/entitlements 마지막 값. 비회원·로그아웃이면 null.
 *   · 새로고침: 앱 시작([install]) · 앞으로 나옴 · 로그인(계정 바뀜) · 결제 완료([payments]) · 레슨 요청/공고 만든 뒤 · 403 받은 뒤([paywallFor]).
 *   · 실패해도 막지 않는다 — 들고 있던 값 그대로(없으면 null = 막지 않음). 제출 때 서버가 판정한다.
 *   · 로그아웃·다른 계정이면 즉시 비우고(옛 계정 값이 남지 않게) 로그인이면 다시 받는다.
 */
class EntitlementStore(
    private val repo: EntitlementRepository,
    private val tokens: TokenStore,
    /** 결제 반영 신호(MembershipBilling.changes). */
    private val payments: Flow<Any?> = emptyFlow(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val _snapshot = MutableStateFlow<EntitlementSnapshot?>(null)
    val snapshot: StateFlow<EntitlementSnapshot?> = _snapshot.asStateFlow()

    private var loading: Deferred<EntitlementSnapshot?>? = null
    private var installed = false

    /** 앱 시작 때 한 번(MuyeonApplication) — 앞으로 나올 때마다 받는다(콜드 스타트 포함). */
    fun install() {
        if (installed) return
        installed = true
        listen()
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = refresh()
        })
    }

    /** 계정 바뀜 · 결제 반영 신호를 듣는다(시험은 [install] 대신 이것만). */
    internal fun listen() {
        scope.launch { SessionEvents.state.drop(1).collect { onAccountChanged() } }
        scope.launch { payments.collect { refresh() } }
    }

    /** 다시 받기 — 이미 받는 중이면 그것을 쓴다. 비회원이면 비운다. */
    fun refresh() {
        scope.launch { load() }
    }

    /** 값을 기다려 받는다 — 들고 있으면 그것, 없으면 한 번 받아 본다(실패 = null = 막지 않음). */
    suspend fun current(): EntitlementSnapshot? = _snapshot.value ?: load()

    /** 비회원·로그아웃. */
    fun clear() {
        loading?.cancel()
        loading = null
        _snapshot.value = null
    }

    /** 미리 막을지 — 막히면 시트, 아니면(허용·모름·실패) null. */
    suspend fun gate(metric: String): PaywallSheet? = PaywallRouter.fromItem(current()?.item(metric))

    /** "이번 달 남은 n회" — 한도가 있는 항목만. */
    fun remaining(metric: String): Int? = _snapshot.value?.remaining(metric)

    /** 403 → 안내 시트. 판정 막힘이면 값을 다시 받는다(남은 횟수 줄도 맞춘다). */
    fun paywallFor(code: String?, message: String?, data: JSONObject?, entitlement: JSONObject?): PaywallSheet? =
        PaywallRouter.fromError(code, message, data, entitlement)?.also { refresh() }

    private suspend fun load(): EntitlementSnapshot? {
        if (!tokens.isLoggedIn) { clear(); return null }
        loading?.takeIf { it.isActive }?.let { return it.await() }
        val job = scope.async {
            val epoch = SessionEvents.state.value.epoch
            val r = repo.fetch().getOrNull()
            if (r != null && epoch == SessionEvents.state.value.epoch && tokens.isLoggedIn) _snapshot.value = r
            _snapshot.value
        }
        loading = job
        return runCatching { job.await() }.getOrNull()
    }

    private fun onAccountChanged() {
        clear()
        if (tokens.isLoggedIn) refresh()
    }
}
