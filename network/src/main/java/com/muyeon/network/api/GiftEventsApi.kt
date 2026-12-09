package com.muyeon.network.api

import com.muyeon.network.dto.gift.GiftEventInfoDto
import com.muyeon.network.dto.gift.GiftEventListDto
import com.muyeon.network.dto.gift.GiftEventOkDto
import com.muyeon.network.dto.gift.GiftEventRequestDto
import com.muyeon.network.dto.gift.GiftEventStatusDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST

/** ★ 2026-12-08 스타일탭 오픈 이벤트(좋아요 10개 → 기프티콘) — muyeon-backend gift-events 모듈. [info] 만 로그인 없이. */
interface GiftEventsApi {
    @GET(ApiEndpoints.GiftEvents.STYLE_OPEN)
    suspend fun styleOpen(): Response<GiftEventStatusDto>

    @GET(ApiEndpoints.GiftEvents.STYLE_OPEN_INFO)
    suspend fun styleOpenInfo(): Response<GiftEventInfoDto>

    /** ★ 2026-12-08 친구 초대 이벤트 정보(로그인 없이). */
    @GET(ApiEndpoints.GiftEvents.FRIEND_INVITE_INFO)
    suspend fun friendInviteInfo(): Response<GiftEventInfoDto>

    @POST(ApiEndpoints.GiftEvents.STYLE_OPEN_REQUEST)
    suspend fun request(): Response<GiftEventRequestDto>

    @POST(ApiEndpoints.GiftEvents.STYLE_OPEN_POPUP_SEEN)
    suspend fun popupSeen(): Response<GiftEventOkDto>

    /** ★ 2026-12-09 스타일 탭 '이벤트' 칩 카드 목록(로그인 없이). */
    @GET(ApiEndpoints.GiftEvents.LIST)
    suspend fun list(): Response<GiftEventListDto>
}
