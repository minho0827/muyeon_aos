package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.account.MySubManner
import com.muyeon.domain.model.account.SubRatingForm

/** ★ 2026-12-21 대타 매너 온도 · 서로 평가(서버 sub-rating.controller.ts). */
interface SubRatingRepository {
    /** GET /subs/ratings/me — 내 온도 · 남길 평가 · 받은 평가. */
    suspend fun mine(): ApiResult<MySubManner>
    /** GET /subs/applications/:id/rating — 평가 화면. */
    suspend fun form(applicationId: Long): ApiResult<SubRatingForm>
    /** POST /subs/applications/:id/rating — 남기기·고치기. [paid] 는 대타 강사만(아니면 null). */
    suspend fun submit(applicationId: Long, mood: String, goodTags: List<String>, badTags: List<String>, paid: String?): ApiResult<SubRatingForm>
    /** POST /subs/applications/:id/rating/paid — 평가 기간이 지난 뒤 페이 답만 고치기. */
    suspend fun answerPaid(applicationId: Long, paid: String): ApiResult<SubRatingForm>
}
