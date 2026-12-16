package com.muyeon.app.ui.cover

import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.common.NativeHttp

/**
 * ★ 2026-12-17 기본 이미지 목록 — 화면 · ViewModel 은 이 인터페이스만 본다(기기 시험은 디버그 가짜 서버 CoverStub).
 *   Result 값 null = 꺼짐(enabled:false · 404). 같은 앱 실행 안에서는 10분 동안 받아 둔 것을 쓴다.
 */
interface DefaultCoverRepository {
    suspend fun catalog(force: Boolean = false): Result<CoverCatalog?>
    /** 받아 둔 것 버리기(로그아웃 · 시험). */
    fun clearCache() {}
}

class DefaultCoverApi(private val http: NativeHttp) : DefaultCoverRepository {
    @Volatile private var cached: Pair<Long, CoverCatalog?>? = null

    override suspend fun catalog(force: Boolean): Result<CoverCatalog?> {
        val c = cached
        if (!force && c != null && System.currentTimeMillis() - c.first < TTL_MS) return Result.success(c.second)
        val r = http.get("/default-covers").mapCatching { CoverCatalog.parse(it) }
            .recoverCatching { e -> if ((e as? ApiMessageError)?.status == 404) null else throw e }
        r.onSuccess { cached = System.currentTimeMillis() to it }
        return r
    }

    override fun clearCache() { cached = null }

    private companion object { const val TTL_MS = 10 * 60 * 1000L }
}
