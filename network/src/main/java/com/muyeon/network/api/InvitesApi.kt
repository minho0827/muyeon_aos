package com.muyeon.network.api

import com.muyeon.network.dto.invite.MyInviteDto
import retrofit2.Response
import retrofit2.http.GET

/** ★ 2026-12-09 무용인 친구 초대 — muyeon-backend invites 모듈. */
interface InvitesApi {
    /** 내 초대 현황(JWT). */
    @GET(ApiEndpoints.Invites.ME)
    suspend fun me(): Response<MyInviteDto>
}
