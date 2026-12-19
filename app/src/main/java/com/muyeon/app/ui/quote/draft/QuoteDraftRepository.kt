package com.muyeon.app.ui.quote.draft

import android.util.Log
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.common.NativeHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/**
 * ★ 2026-12-19 레슨 견적 요청 쓰던 내용(서버 저장) — 화면은 이 인터페이스만 본다.
 *   옛 서버(404)는 초안 없음으로 본다(마법사는 예전처럼 처음부터).
 */
interface QuoteDraftRepository {
    suspend fun get(): Result<LessonQuoteDraft?>
    suspend fun put(draft: LessonQuoteDraft): Result<Unit>
    suspend fun delete(): Result<Unit>
}

class QuoteDraftApi(private val http: NativeHttp) : QuoteDraftRepository {
    override suspend fun get(): Result<LessonQuoteDraft?> {
        if (!http.isLoggedIn) return Result.success(null)
        return http.get(PATH).map { LessonQuoteDraft.parse(it) }
            .recoverCatching { e -> if ((e as? ApiMessageError)?.status == 404) null else throw e }
    }

    override suspend fun put(draft: LessonQuoteDraft): Result<Unit> =
        if (!http.isLoggedIn) Result.success(Unit) else http.call(PATH, "PUT", draft.toJson()).map { }

    override suspend fun delete(): Result<Unit> =
        if (!http.isLoggedIn) Result.success(Unit) else http.call(PATH, "DELETE").map { }

    private companion object { const val PATH = "/quote-drafts/lesson" }
}

/**
 * 저장 묶기 — 단계가 바뀔 때마다 0.8초 묶어서 PUT, 나갈 때 · 앱이 뒤로 갈 때는 바로 PUT.
 *   마법사 화면이 닫혀도 저장이 끝나도록 앱 범위에서 돈다(Koin single). 로그아웃 · 회원 바뀜이면 [clear].
 */
class QuoteDraftSaver(private val repo: QuoteDraftRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pending: Job? = null

    fun schedule(draft: LessonQuoteDraft) {
        pending?.cancel()
        pending = scope.launch { delay(DEBOUNCE_MS); save(draft) }
    }

    fun flush(draft: LessonQuoteDraft) {
        pending?.cancel()
        pending = scope.launch { save(draft) }
    }

    /** 요청을 보냄 · 새로 쓰기 — 기다리던 저장을 버리고 서버 초안을 지운다. */
    fun discard() {
        val prev = pending
        pending = null
        prev?.cancel()
        // 이미 나가던 저장이 있으면 끝난 뒤에 지운다(지운 뒤에 옛 저장이 도착하지 않게).
        scope.launch { prev?.join(); repo.delete().onFailure { Log.w(TAG, "초안 지우기 실패: ${it.message}") } }
    }

    /** 로그아웃 · 회원 바뀜 — 앱이 들고 있던 저장 예약만 버린다(서버 초안은 그 회원 것). */
    fun clear() { pending?.cancel(); pending = null }

    private suspend fun save(draft: LessonQuoteDraft) {
        repo.put(draft).onFailure { Log.w(TAG, "초안 저장 실패: ${it.message}") }
    }

    private companion object {
        const val TAG = "QuoteDraft"
        const val DEBOUNCE_MS = 800L
    }
}

/** ★ 2026-12-19 Koin 모듈(기능별 파일) — MuyeonApplication 이 같이 올린다. */
val quoteDraftModule = module {
    single<QuoteDraftRepository> { QuoteDraftApi(NativeHttp(androidContext())) }
    single { QuoteDraftSaver(get()) }
}
