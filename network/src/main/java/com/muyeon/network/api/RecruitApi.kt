package com.muyeon.network.api

import com.muyeon.network.dto.common.CursorPageDto
import com.muyeon.network.dto.recruit.JobCardDto
import com.muyeon.network.dto.recruit.JobCategoriesDto
import com.muyeon.network.dto.recruit.SubRowDto
import retrofit2.Response
import com.muyeon.network.dto.recruit.CreatedIdDto
import com.muyeon.network.dto.recruit.SubCreateBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/** 출처: ApiEndpoints.Recruit. 여러 개 고르는 필터는 쉼표로 이어 보낸다(웹 JobBoard). */
interface RecruitApi {
    @GET(ApiEndpoints.Recruit.JOBS_PAGE)
    suspend fun jobsPage(
        @Query("regionCode") regionCode: String?, @Query("sido") sido: String?,
        @Query("career") career: String?, @Query("salary") salary: String?,
        @Query("cursor") cursor: String?, @Query("limit") limit: Int,
        @Query("regions") regions: String? = null, // 지역 코드(시군구 5자리·시도 2자리) — 있으면 그 지역 + 지역무관 공고만
        @Query("category") category: String? = null,
    ): Response<CursorPageDto<JobCardDto>>

    @GET(ApiEndpoints.Recruit.JOBS_FOR_ME)
    suspend fun jobsForMe(@Query("limit") limit: Int): Response<List<JobCardDto>>

    /** ★ 12-18 파워 공고 — 본문은 { items } 또는 배열이라 원문으로 받아 저장소에서 가른다. */
    @GET(ApiEndpoints.Recruit.JOBS_POWER)
    suspend fun jobsPower(): Response<okhttp3.ResponseBody>

    @GET(ApiEndpoints.Recruit.JOB_CATEGORIES)
    suspend fun jobCategories(): Response<JobCategoriesDto>

    @GET(ApiEndpoints.Recruit.SUBS)
    suspend fun subs(
        @Query("regionCode") regionCode: String?, @Query("sido") sido: String?,
        @Query("field") field: String?, @Query("target") target: String?, @Query("salary") salary: String?,
        @Query("scheduleType") scheduleType: String?, @Query("minClassCount") minClassCount: Int?,
    ): Response<List<SubRowDto>>

    @GET(ApiEndpoints.Recruit.RECRUIT_PREFILL)
    suspend fun recruitPrefill(@retrofit2.http.Path("id") id: String): Response<com.muyeon.network.dto.recruit.RecruitPrefillDto>

    @POST(ApiEndpoints.Recruit.SUBS)
    suspend fun createSub(@Body body: SubCreateBody): Response<CreatedIdDto>
}
