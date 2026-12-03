package com.muyeon.network.api

import com.muyeon.network.dto.region.RegionDto
import com.muyeon.network.dto.region.UiFlagsDto
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.PUT
import retrofit2.http.Query

/** 출처: regions.controller.ts(nearest) · auth.controller.ts(ui-flags). */
interface RegionApi {
    /** 서버가 null 을 주면 본문이 비어 온다 — 원문으로 받아 저장소가 읽는다. */
    @GET(ApiEndpoints.Regions.NEAREST)
    suspend fun nearest(@Query("lat") lat: Double, @Query("lng") lng: Double): Response<ResponseBody>

    /** ★ (b4) 시군구 전체 — 관심 지역 추가·관심 조건 지역. */
    @GET(ApiEndpoints.Regions.LIST)
    suspend fun regions(): Response<List<com.muyeon.network.dto.region.RegionRowDto>>

    /** ★ 2026-12-03 관심 지역 코드 통째로 저장 { regionCodes: ["11","41135"] }. */
    @PUT(ApiEndpoints.Regions.INTEREST)
    suspend fun putInterest(@Body body: Map<String, @JvmSuppressWildcards List<String>>): Response<ResponseBody>

    @GET(ApiEndpoints.Auth.UI_FLAGS)
    suspend fun uiFlags(): Response<UiFlagsDto>

    @PATCH(ApiEndpoints.Auth.UI_FLAGS)
    suspend fun setUiFlags(@Body flags: Map<String, Boolean>): Response<ResponseBody>
}
