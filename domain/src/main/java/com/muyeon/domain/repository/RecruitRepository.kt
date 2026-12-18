package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.model.recruit.JobCard
import com.muyeon.domain.model.recruit.JobQuery
import com.muyeon.domain.model.recruit.RecruitCategory
import com.muyeon.domain.model.recruit.SubFilter
import com.muyeon.domain.model.recruit.SubRow
import com.muyeon.domain.model.region.ActiveRegion

/** 채용 탭 목록(채용 · 대타). */
interface RecruitRepository {
    /** ★ 12-11 카테고리·지역·필터를 함께 거른 공고(지역을 고르면 그 지역 + 지역무관). */
    suspend fun jobsPage(query: JobQuery, cursor: String?): ApiResult<CursorPage<JobCard>>
    /** 채용 카테고리 — 관리자가 정한 순서. '전체'는 앱이 붙인다. */
    suspend fun jobCategories(): ApiResult<List<RecruitCategory>>
    suspend fun jobsForMe(): ApiResult<List<JobCard>>
    /** ★ 12-18 지금 켜진 파워 공고(최대 10 · 서버가 섞음). 스위치 꺼짐이면 404 오류. 모든 항목에 [JobCard.power]. */
    suspend fun jobsPower(): ApiResult<List<JobCard>>
    suspend fun subs(region: ActiveRegion?, filter: SubFilter): ApiResult<List<SubRow>>
    /** 대타공고 등록 — 만든 공고 id. 권한(강사·학원·무용수·공연팀 인증)은 서버가 본다(403 이면 서버 문구). */
    suspend fun subPrefill(id: String): ApiResult<com.muyeon.domain.model.recruit.SubPrefill>
    suspend fun createSub(draft: com.muyeon.domain.model.recruit.SubDraft): ApiResult<Long>
}
