package com.muyeon.app.ui.postingai

import android.content.Context
import com.muyeon.app.ui.common.NativeHttp
import java.net.URLEncoder

/** ★ 2026-12-24 공고 AI 서버 호출 — 시험에서 가짜로 바꿀 수 있게 나눠 둔다. */
interface PostingAiSource {
    suspend fun info(kind: PostingAiKind, context: PostingAiContext, clientKey: String): Result<PostingAiInfo>
    suspend fun make(kind: PostingAiKind, request: PostingAiMakeRequest): Result<PostingAiResult?>
    suspend fun inserted(runId: Int): Result<Unit>
}

class PostingAiApi(context: Context) : PostingAiSource {
    private val http = NativeHttp(context)
    private fun q(s: String) = URLEncoder.encode(s, "UTF-8")

    override suspend fun info(kind: PostingAiKind, context: PostingAiContext, clientKey: String): Result<PostingAiInfo> =
        http.get("/posting-ai/${kind.path}?genre=${q(context.genre.orEmpty())}&codes=${q(context.codes.joinToString(","))}&clientKey=${q(clientKey)}")
            .map(PostingAi::readInfo)

    /** 서버가 최대 두 번 만들 수 있어 2분까지 기다린다. */
    override suspend fun make(kind: PostingAiKind, request: PostingAiMakeRequest): Result<PostingAiResult?> =
        http.call("/posting-ai/${kind.path}", "POST", PostingAi.body(request), readTimeoutSec = 120).map { PostingAi.readResult(it, request.tone) }

    override suspend fun inserted(runId: Int): Result<Unit> = http.call("/posting-ai/runs/$runId/inserted", "POST").map { }
}
