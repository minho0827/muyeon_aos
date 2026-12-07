package com.muyeon.app.auth

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 보낼지 판단 → 보내기 → 성공했을 때만 기억(실패하면 다음 계기에 다시 보낸다).
 *  여러 계기(앞으로 나옴·권한 결과·새 토큰)가 한꺼번에 와도 Mutex 로 차례로 — 뒤엣것은 같은 상태면 건너뛴다.
 *
 *  ★ 2026-12-07 로그인 동기화(loginYn=Y)는 성공할 때까지 기억한다(loginPending) — 로그인 직후 보내기가 실패해도
 *   다음 계기(앱 복귀 등)에 loginYn=Y 로 다시 보내, 서버가 다른 기기 토큰을 꼭 지우게 한다. 로그아웃([clear]) 때 잊는다.
 *   로그아웃 때 서버 토큰 지우기([exclusive])도 같은 Mutex 로 — 바로 다시 로그인해도 지우기가 새 저장을 덮지 않는다.
 */
class DeviceSyncRunner(private val store: DeviceSyncStore) {
    private val mutex = Mutex()

    @Volatile private var loginPending = false

    /**
     * @param login 로그인 직후 — 같은 상태여도 보내고, 성공할 때까지 loginYn=Y 로 보낸다.
     * @param send 인자 = loginYn=Y 로 보낼지.
     * @return 보냈고 성공했으면 true.
     */
    suspend fun run(
        current: DeviceFingerprint?,
        force: Boolean,
        login: Boolean = false,
        send: suspend (login: Boolean) -> Boolean,
    ): Boolean =
        mutex.withLock {
            if (login) loginPending = true
            val asLogin = loginPending
            if (!DeviceSyncPolicy.shouldSend(current, store.load(), force || asLogin)) return@withLock false
            val ok = runCatching { send(asLogin) }.getOrDefault(false)
            if (ok && current != null) {
                store.save(current)
                if (asLogin) loginPending = false
            }
            ok
        }

    /** ★ 2026-12-07 보내기와 겹치지 않게 차례로 실행(로그아웃 때 서버 토큰 지우기). 실패는 삼킨다. */
    suspend fun exclusive(block: suspend () -> Unit) {
        mutex.withLock { runCatching { block() } }
    }

    fun clear() {
        loginPending = false
        store.clear()
    }
}
