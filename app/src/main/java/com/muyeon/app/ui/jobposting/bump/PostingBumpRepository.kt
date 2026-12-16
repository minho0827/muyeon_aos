package com.muyeon.app.ui.jobposting.bump

import com.muyeon.app.ui.common.NativeHttp
import org.json.JSONObject

/**
 * ★ 2026-12-17 공고 끌어올리기 서버 — 화면·ViewModel 은 이 인터페이스만 본다(기기 시험은 디버그 가짜 서버 PointsStub).
 *   실패는 [com.muyeon.app.ui.common.ApiMessageError](status · code · data · 402 shortage) 그대로.
 */
interface PostingBumpRepository {
    suspend fun bump(target: BumpTarget): Result<BumpResult>
}

class PostingBumpApi(private val http: NativeHttp) : PostingBumpRepository {
    override suspend fun bump(target: BumpTarget): Result<BumpResult> =
        http.call("/me/postings/${target.pathKind}/${target.id}/bump", "POST").mapCatching { text ->
            val o = JSONObject(text.ifBlank { "{}" })
            BumpResult(
                PostingBump.instant(o, "bumpedAt"), PostingBump.instant(o, "highlightUntil"), PostingBump.instant(o, "nextBumpAt"),
                o.optLong("charged", 0), if (o.has("balance")) o.optLong("balance") else null,
            )
        }
}
